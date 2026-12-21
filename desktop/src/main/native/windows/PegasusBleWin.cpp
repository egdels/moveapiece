/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

/*
 * Windows Runtime backend for WindowsPegasusBleTransport (see that class's
 * Javadoc). Which characteristics to write to and subscribe to comes from the
 * Java side as a profile (write service/characteristic plus a list of notify
 * service/characteristic pairs - one for the DGT Pegasus, two for the Chessnut
 * Air); CONNECTED is reported once every subscription is enabled.
 * Raw bytes only - no message interpretation here, mirroring
 * app/src/main/java/de/schliweb/pegasus/bluetooth/AndroidPegasusBleTransport.java's
 * own phase-1 boundary and desktop/src/main/native/macos/PegasusBleMac.m's
 * equivalent macOS boundary; pegasus-core's PegasusGameBridge-equivalent
 * owns everything above that.
 *
 * Threading: unlike CoreBluetooth (one delegate queue, coinciding with
 * JavaFX's Application Thread on macOS), Windows Runtime async completions
 * and events (BluetoothLEAdvertisementWatcher::Received,
 * BluetoothLEDevice::ConnectionStatusChanged, GattCharacteristic::
 * ValueChanged, and every awaited IAsyncOperation continuation below) can
 * land on *any* WinRT thread-pool thread - there is no single queue to lean
 * on. Every JNI callback below therefore attaches its own thread to the JVM
 * per call (see CurrentEnv()) rather than assuming an already-attached
 * thread the way the macOS bridge does.
 *
 * winrt::init_apartment() is called once, in nativeCreate, on whatever
 * thread constructs the bridge (the JavaFX Application Thread) - WinRT's
 * own thread pool manages apartment state for the threads it resumes
 * coroutines on, so no further init_apartment() calls are needed elsewhere.
 *
 * Async control flow uses C++/WinRT coroutines (co_await / fire_and_forget)
 * rather than nested .Completed() callbacks - the standard, Microsoft-
 * documented pattern for driving Windows Runtime async APIs from a
 * non-coroutine caller (here, a JNI-invoked function).
 */

#include <windows.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Foundation.Collections.h>
#include <winrt/Windows.Devices.Bluetooth.h>
#include <winrt/Windows.Devices.Bluetooth.Advertisement.h>
#include <winrt/Windows.Devices.Bluetooth.GenericAttributeProfile.h>
#include <winrt/Windows.Storage.Streams.h>
#include <jni.h>
#include <atomic>
#include <string>
#include <unordered_map>
#include <vector>
#include <cwchar>

using namespace winrt;
using namespace winrt::Windows::Devices::Bluetooth;
using namespace winrt::Windows::Devices::Bluetooth::Advertisement;
using namespace winrt::Windows::Devices::Bluetooth::GenericAttributeProfile;
using namespace winrt::Windows::Storage::Streams;

namespace {

std::string ToUtf8(std::wstring_view w) {
    if (w.empty()) {
        return {};
    }
    int size = WideCharToMultiByte(CP_UTF8, 0, w.data(), static_cast<int>(w.size()), nullptr, 0, nullptr, nullptr);
    std::string result(size, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.data(), static_cast<int>(w.size()), result.data(), size, nullptr, nullptr);
    return result;
}

std::wstring JStringToWString(JNIEnv* env, jstring s) {
    const jchar* chars = env->GetStringChars(s, nullptr);
    jsize len = env->GetStringLength(s);
    std::wstring result(reinterpret_cast<const wchar_t*>(chars), len);
    env->ReleaseStringChars(s, chars);
    return result;
}

winrt::guid ParseGuid(std::wstring const& uuid) {
    // Standard 8-4-4-4-12 hex grouping, e.g. "6e400001-b5a3-f393-e0a9-e50e24dcca9e".
    unsigned long data1 = 0;
    unsigned int data2 = 0, data3 = 0;
    unsigned int d[8] = {0, 0, 0, 0, 0, 0, 0, 0};
    swscanf_s(
            uuid.c_str(),
            L"%8lx-%4x-%4x-%2x%2x-%2x%2x%2x%2x%2x%2x",
            &data1, &data2, &data3, &d[0], &d[1], &d[2], &d[3], &d[4], &d[5], &d[6], &d[7]);
    GUID g{};
    g.Data1 = data1;
    g.Data2 = static_cast<unsigned short>(data2);
    g.Data3 = static_cast<unsigned short>(data3);
    for (int i = 0; i < 8; i++) {
        g.Data4[i] = static_cast<unsigned char>(d[i]);
    }
    return winrt::guid(g);
}

std::wstring FormatAddress(uint64_t address) {
    wchar_t buf[18];
    swprintf_s(
            buf,
            L"%02X:%02X:%02X:%02X:%02X:%02X",
            static_cast<unsigned>((address >> 40) & 0xFF),
            static_cast<unsigned>((address >> 32) & 0xFF),
            static_cast<unsigned>((address >> 24) & 0xFF),
            static_cast<unsigned>((address >> 16) & 0xFF),
            static_cast<unsigned>((address >> 8) & 0xFF),
            static_cast<unsigned>(address & 0xFF));
    return buf;
}

uint64_t ParseAddress(std::wstring const& s) {
    unsigned int b[6] = {0, 0, 0, 0, 0, 0};
    swscanf_s(s.c_str(), L"%2x:%2x:%2x:%2x:%2x:%2x", &b[0], &b[1], &b[2], &b[3], &b[4], &b[5]);
    uint64_t addr = 0;
    for (unsigned int i : b) {
        addr = (addr << 8) | (i & 0xFF);
    }
    return addr;
}

std::vector<uint8_t> ToVector(IBuffer const& buffer) {
    std::vector<uint8_t> data(buffer.Length());
    if (!data.empty()) {
        auto reader = DataReader::FromBuffer(buffer);
        reader.ReadBytes(data);
    }
    return data;
}

IBuffer ToBuffer(std::vector<uint8_t> const& data) {
    DataWriter writer;
    writer.WriteBytes(data);
    return writer.DetachBuffer();
}

wchar_t const* StatusName(GattCommunicationStatus status) {
    switch (status) {
        case GattCommunicationStatus::Success: return L"Success";
        case GattCommunicationStatus::Unreachable: return L"Unreachable";
        case GattCommunicationStatus::ProtocolError: return L"ProtocolError";
        case GattCommunicationStatus::AccessDenied: return L"AccessDenied";
        default: return L"Unknown";
    }
}

}  // namespace

/* One notify subscription of the profile: the characteristic and the service holding it. */
struct NotifySubscription {
    winrt::guid serviceUuid;
    winrt::guid charUuid;
    std::wstring charUuidText;  // as given by Java (lower-case), echoed back with every notification
};

class PegasusBleBridge {
   public:
    PegasusBleBridge(JNIEnv* env, jobject thiz, std::wstring const& writeServiceUuid,
                      std::wstring const& writeCharUuid, std::vector<std::wstring> const& notifyServiceUuids,
                      std::vector<std::wstring> const& notifyCharUuids)
        : writeServiceUuid_(ParseGuid(writeServiceUuid)), writeCharUuid_(ParseGuid(writeCharUuid)) {
        for (size_t i = 0; i < notifyCharUuids.size(); i++) {
            subscriptions_.push_back(
                    {ParseGuid(notifyServiceUuids[i]), ParseGuid(notifyCharUuids[i]), notifyCharUuids[i]});
        }
        env->GetJavaVM(&jvm_);
        javaTransport_ = env->NewGlobalRef(thiz);
    }

    /* See BleProfile.withWriteTypeFromProperties()/withMisplacedCccds(). */
    void Configure(bool writeTypeFromProperties, bool misplacedCccds) {
        writeTypeFromProperties_ = writeTypeFromProperties;
        misplacedCccds_ = misplacedCccds;
    }

    ~PegasusBleBridge() {
        JNIEnv* env = CurrentEnv();
        if (env != nullptr && javaTransport_ != nullptr) {
            env->DeleteGlobalRef(javaTransport_);
        }
    }

    void StartScan() {
        StopScan();
        knownNames_.clear();
        watcher_ = BluetoothLEAdvertisementWatcher();
        watcher_.ScanningMode(BluetoothLEScanningMode::Active);
        // No service filter: unknown Pegasus units may not advertise the
        // UART service UUID directly - same rationale as
        // AndroidPegasusBleTransport/PegasusBleMac.m's unfiltered scans;
        // the user picks the device, GATT verifies it after connect.
        receivedToken_ = watcher_.Received({this, &PegasusBleBridge::OnAdvertisementReceived});
        try {
            watcher_.Start();
        } catch (winrt::hresult_error const& e) {
            ReportScanFailed(L"BLUETOOTH_DISABLED", e.message().c_str());
        }
    }

    void StopScan() {
        if (watcher_) {
            watcher_.Received(receivedToken_);
            if (watcher_.Status() == BluetoothLEAdvertisementWatcherStatus::Started) {
                watcher_.Stop();
            }
            watcher_ = nullptr;
        }
    }

    void Connect(std::wstring const& deviceId) {
        // Supersede whatever attempt may still be in flight (see
        // connectGeneration_) and drop its device without reporting
        // DISCONNECTED for it: Java has already moved on to a fresh
        // CONNECTING, so the old attempt's outcome is of no interest.
        uint32_t generation = ++connectGeneration_;
        Teardown();
        ReportConnectionState(L"CONNECTING");
        ConnectAsync(ParseAddress(deviceId), generation);
    }

    void Disconnect() {
        ++connectGeneration_;
        Teardown();
        // Reported explicitly rather than relying solely on
        // ConnectionStatusChanged, which is not guaranteed to fire from a
        // disconnect we ourselves initiated by closing our own reference -
        // see this file's header comment. Harmless if it also fires
        // natively afterward: WindowsPegasusBleTransport.handleNativeDisconnected()
        // already tolerates a duplicate DISCONNECTED report.
        ReportConnectionState(L"DISCONNECTED");
    }

    void Write(std::vector<uint8_t> const& data) { WriteAsync(data); }

   private:
    // Releases the current device and everything hung off it, silently.
    void Teardown() {
        if (connectionStatusToken_ && device_) {
            device_.ConnectionStatusChanged(connectionStatusToken_);
            connectionStatusToken_ = {};
        }
        for (size_t i = 0; i < notifyChars_.size(); i++) {
            if (notifyTokens_[i]) {
                notifyChars_[i].ValueChanged(notifyTokens_[i]);
            }
        }
        notifyChars_.clear();
        notifyTokens_.clear();
        writeChar_ = nullptr;
        if (device_) {
            device_.Close();
            device_ = nullptr;
        }
    }

    // Every co_await below resumes on some thread-pool thread at an
    // unpredictable later time, by which point Java may already have given
    // up on this attempt (connect timeout, native disconnect event ->
    // RECONNECTING -> a second nativeConnect 2 s later, or a manual
    // disconnect). Without this check the stale coroutine would carry on
    // against a device_ that now belongs to the *next* attempt - tearing
    // that one down on its own failure path, which surfaced as a cascade of
    // SERVICE_NOT_FOUND / CONNECT_FAILED ("operation aborted") reports and
    // RECONNECT_GIVEN_UP. A superseded attempt just silently ends instead.
    winrt::fire_and_forget ConnectAsync(uint64_t address, uint32_t generation) {
        auto lifetime = shared_from_this_workaround();
        auto superseded = [this, generation] { return generation != connectGeneration_.load(); };
        try {
            // Pass the address type seen in the advertisement when we have
            // it: peripherals with a random (static) address cannot be
            // connected as a public one, and the single-argument overload
            // leaves that to whatever the OS happens to have cached.
            BluetoothLEDevice dev{nullptr};
            auto typeIt = knownAddressTypes_.find(address);
            if (typeIt != knownAddressTypes_.end()) {
                dev = co_await BluetoothLEDevice::FromBluetoothAddressAsync(address, typeIt->second);
            } else {
                dev = co_await BluetoothLEDevice::FromBluetoothAddressAsync(address);
            }
            if (superseded()) co_return;
            if (!dev) {
                ReportError(L"CONNECT_FAILED", L"Device not found - rescan required");
                ReportConnectionState(L"DISCONNECTED");
                co_return;
            }
            device_ = dev;
            connectionStatusToken_ = device_.ConnectionStatusChanged(
                    [this, generation](BluetoothLEDevice const& sender, winrt::Windows::Foundation::IInspectable const&) {
                        if (generation != connectGeneration_.load()) {
                            return;  // event from a device we have already let go of
                        }
                        OnConnectionStatusChanged(sender);
                    });

            ReportConnectionState(L"DISCOVERING_SERVICES");
            auto writeServiceResult = co_await device_.GetGattServicesForUuidAsync(
                    writeServiceUuid_, BluetoothCacheMode::Uncached);
            if (superseded()) co_return;
            if (writeServiceResult.Status() == GattCommunicationStatus::Unreachable) {
                // The link itself failed or dropped before/while discovering,
                // not a device lacking the service - a different remedy
                // (board still connected elsewhere, out of range, ...).
                ReportError(L"CONNECT_FAILED", L"Device unreachable during service discovery");
                Disconnect();
                co_return;
            }
            if (writeServiceResult.Status() != GattCommunicationStatus::Success
                || writeServiceResult.Services().Size() == 0) {
                std::wstring detail = L"Write service not present on this device (status=";
                detail += StatusName(writeServiceResult.Status());
                detail += L")";
                ReportError(L"SERVICE_NOT_FOUND", detail.c_str());
                Disconnect();
                co_return;
            }
            auto writeService = writeServiceResult.Services().GetAt(0);
            auto writeCharsResult = co_await writeService.GetCharacteristicsForUuidAsync(
                    writeCharUuid_, BluetoothCacheMode::Uncached);
            if (superseded()) co_return;
            bool haveWrite = writeCharsResult.Status() == GattCommunicationStatus::Success
                              && writeCharsResult.Characteristics().Size() > 0;

            std::vector<GattCharacteristic> notifies;
            for (auto const& sub : subscriptions_) {
                auto serviceResult = co_await device_.GetGattServicesForUuidAsync(
                        sub.serviceUuid, BluetoothCacheMode::Uncached);
                if (superseded()) co_return;
                if (serviceResult.Status() != GattCommunicationStatus::Success
                    || serviceResult.Services().Size() == 0) {
                    continue;
                }
                auto charsResult = co_await serviceResult.Services().GetAt(0).GetCharacteristicsForUuidAsync(
                        sub.charUuid, BluetoothCacheMode::Uncached);
                if (superseded()) co_return;
                if (charsResult.Status() == GattCommunicationStatus::Success
                    && charsResult.Characteristics().Size() > 0) {
                    notifies.push_back(charsResult.Characteristics().GetAt(0));
                }
            }
            if (!haveWrite || notifies.size() != subscriptions_.size()) {
                wchar_t detail[64];
                swprintf_s(detail, L"write=%d notify=%zu/%zu", haveWrite, notifies.size(), subscriptions_.size());
                ReportError(L"CHARACTERISTIC_NOT_FOUND", detail);
                Disconnect();
                co_return;
            }
            writeChar_ = writeCharsResult.Characteristics().GetAt(0);

            ReportConnectionState(L"SUBSCRIBING");
            for (size_t i = 0; i < notifies.size(); i++) {
                GattCommunicationStatus notifyStatus = GattCommunicationStatus::ProtocolError;
                try {
                    notifyStatus = co_await notifies[i].WriteClientCharacteristicConfigurationDescriptorAsync(
                            GattClientCharacteristicConfigurationDescriptorValue::Notify);
                } catch (winrt::hresult_error const&) {
                    // No CCCD of its own: an error rather than a status.
                }
                if (superseded()) co_return;
                if (notifyStatus != GattCommunicationStatus::Success && misplacedCccds_) {
                    notifyStatus = co_await EnableMisplacedCccds(notifies[i]);
                    if (superseded()) co_return;
                }
                if (notifyStatus != GattCommunicationStatus::Success) {
                    std::wstring detail = L"CCCD write failed (status=";
                    detail += StatusName(notifyStatus);
                    detail += L")";
                    ReportError(L"NOTIFICATION_SETUP_FAILED", detail.c_str());
                    Disconnect();
                    co_return;
                }
                std::wstring uuidText = subscriptions_[i].charUuidText;
                auto token = notifies[i].ValueChanged(
                        [this, uuidText](GattCharacteristic const&, GattValueChangedEventArgs const& args) {
                            ReportDataReceived(uuidText, ToVector(args.CharacteristicValue()));
                        });
                notifyChars_.push_back(notifies[i]);
                notifyTokens_.push_back(token);
            }

            ReportConnectionState(L"CONNECTED");
        } catch (winrt::hresult_error const& e) {
            if (superseded()) co_return;  // typically E_ABORT from our own Teardown() closing the device
            ReportError(L"CONNECT_FAILED", e.message().c_str());
            Disconnect();
        }
    }

    /*
     * For a device that lists the CCCD of `subscribed` under another
     * characteristic of its service (the Chessconnect Adapter puts both of
     * its CCCDs under its log characteristic): switches on every CCCD of a
     * characteristic there that has more than one, as the Android transport
     * does. Where Windows refuses a CCCD written as a plain descriptor, that
     * characteristic's notifications are switched on the usual way instead.
     */
    winrt::Windows::Foundation::IAsyncOperation<GattCommunicationStatus> EnableMisplacedCccds(
            GattCharacteristic subscribed) {
        GattCommunicationStatus result = GattCommunicationStatus::ProtocolError;
        try {
            auto charsResult = co_await subscribed.Service().GetCharacteristicsAsync(BluetoothCacheMode::Uncached);
            if (charsResult.Status() != GattCommunicationStatus::Success) co_return result;
            for (auto const& other : charsResult.Characteristics()) {
                if (other.Uuid() == subscribed.Uuid()) continue;
                auto descriptors = co_await other.GetDescriptorsForUuidAsync(
                        GattDescriptorUuids::ClientCharacteristicConfiguration(), BluetoothCacheMode::Uncached);
                if (descriptors.Status() != GattCommunicationStatus::Success || descriptors.Descriptors().Size() < 2) {
                    continue;
                }
                bool written = false;
                for (auto const& descriptor : descriptors.Descriptors()) {
                    std::vector<uint8_t> on{0x01, 0x00};
                    try {
                        if (co_await descriptor.WriteValueAsync(ToBuffer(on)) == GattCommunicationStatus::Success) {
                            written = true;
                        }
                    } catch (winrt::hresult_error const&) {
                        // Refused as a plain descriptor write.
                    }
                }
                if (!written) {
                    try {
                        if (co_await other.WriteClientCharacteristicConfigurationDescriptorAsync(
                                    GattClientCharacteristicConfigurationDescriptorValue::Notify)
                            == GattCommunicationStatus::Success) {
                            written = true;
                        }
                    } catch (winrt::hresult_error const&) {
                    }
                }
                if (written) result = GattCommunicationStatus::Success;
            }
        } catch (winrt::hresult_error const&) {
        }
        co_return result;
    }

    winrt::fire_and_forget WriteAsync(std::vector<uint8_t> data) {
        auto lifetime = shared_from_this_workaround();
        auto ch = writeChar_;
        if (!ch) {
            ReportError(L"WRITE_FAILED", L"Not connected");
            co_return;
        }
        try {
            // WRITE_TYPE_NO_RESPONSE: same choice as AndroidPegasusBleTransport.write()/
            // PegasusBleMac.m's writeData: (captured from the official DGT app via HCI
            // snoop on real hardware).
            // A device whose characteristic takes acknowledged writes only (the
            // Chessconnect Adapter) gets those.
            auto option = GattWriteOption::WriteWithoutResponse;
            if (writeTypeFromProperties_
                && (ch.CharacteristicProperties() & GattCharacteristicProperties::WriteWithoutResponse)
                           == GattCharacteristicProperties::None) {
                option = GattWriteOption::WriteWithResponse;
            }
            auto status = co_await ch.WriteValueAsync(ToBuffer(data), option);
            if (status == GattCommunicationStatus::Success) {
                ReportDataSent(data);
            } else {
                ReportError(L"WRITE_FAILED", L"WriteValueAsync failed");
            }
        } catch (winrt::hresult_error const& e) {
            ReportError(L"WRITE_FAILED", e.message().c_str());
        }
    }

    // fire_and_forget coroutines don't keep 'this' alive on their own; the
    // bridge itself is kept alive by MacosPegasusBleTransport-equivalent
    // Java-side ownership (one bridge per WindowsPegasusBleTransport
    // instance, destroyed only via nativeDestroy), so no extra lifetime
    // management is needed here - this helper exists purely as a
    // documentation anchor for that assumption.
    PegasusBleBridge* shared_from_this_workaround() { return this; }

    void OnAdvertisementReceived(BluetoothLEAdvertisementWatcher const&,
                                  BluetoothLEAdvertisementReceivedEventArgs const& args) {
        // BluetoothLEAdvertisementWatcher.Received fires once per received
        // packet, not once per device: in Active scanning mode (see
        // StartScan) the primary advertisement and its scan response arrive
        // as two separate events, and args.Advertisement().LocalName() only
        // reflects whichever single packet triggered *this* call. Many
        // peripherals - apparently including the Pegasus board - only carry
        // their name in the scan response, so the primary-advertisement
        // event alone would report an empty name and get silently dropped
        // by PegasusConnectDialog's "unnamed devices are never the Pegasus
        // board" filter before the named event ever arrives. Cache the last
        // known name per address and report that instead of just this
        // packet's, mirroring PegasusBleMac.m's
        // `name ?: peripheral.name` fallback (CoreBluetooth keeps that cache
        // for us; WinRT does not, so it's kept here).
        uint64_t address = args.BluetoothAddress();
        // Remembered for ConnectAsync's FromBluetoothAddressAsync (see there).
        knownAddressTypes_[address] = args.BluetoothAddressType();
        winrt::hstring packetName = args.Advertisement().LocalName();
        std::wstring name(packetName.c_str(), packetName.size());
        if (!name.empty()) {
            knownNames_[address] = name;
        } else {
            auto it = knownNames_.find(address);
            if (it != knownNames_.end()) {
                name = it->second;
            }
        }
        ReportDeviceFound(FormatAddress(address), name, args.RawSignalStrengthInDBm());
    }

    void OnConnectionStatusChanged(BluetoothLEDevice const& sender) {
        if (sender.ConnectionStatus() == BluetoothConnectionStatus::Disconnected) {
            ReportConnectionState(L"DISCONNECTED");
        }
    }

    // ---- JNI callback dispatch --------------------------------------------

    JNIEnv* CurrentEnv() {
        JNIEnv* env = nullptr;
        jint result = jvm_->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
        if (result == JNI_EDETACHED) {
            if (jvm_->AttachCurrentThreadAsDaemon(reinterpret_cast<void**>(&env), nullptr) != JNI_OK) {
                return nullptr;
            }
        } else if (result != JNI_OK) {
            return nullptr;
        }
        return env;
    }

    void ReportDeviceFound(std::wstring const& address, std::wstring const& name, int rssi) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid =
                env->GetMethodID(cls, "onNativeDeviceFound", "(Ljava/lang/String;Ljava/lang/String;I)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jstring jAddress = env->NewStringUTF(ToUtf8(address).c_str());
        jstring jName = name.empty() ? nullptr : env->NewStringUTF(ToUtf8(name).c_str());
        env->CallVoidMethod(javaTransport_, mid, jAddress, jName, static_cast<jint>(rssi));
        env->DeleteLocalRef(jAddress);
        if (jName != nullptr) {
            env->DeleteLocalRef(jName);
        }
    }

    void ReportConnectionState(std::wstring const& state) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid = env->GetMethodID(cls, "onNativeConnectionStateChanged", "(Ljava/lang/String;)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jstring jState = env->NewStringUTF(ToUtf8(state).c_str());
        env->CallVoidMethod(javaTransport_, mid, jState);
        env->DeleteLocalRef(jState);
    }

    void ReportError(std::wstring const& code, std::wstring const& detail) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid = env->GetMethodID(cls, "onNativeError", "(Ljava/lang/String;Ljava/lang/String;)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jstring jCode = env->NewStringUTF(ToUtf8(code).c_str());
        jstring jDetail = env->NewStringUTF(ToUtf8(detail).c_str());
        env->CallVoidMethod(javaTransport_, mid, jCode, jDetail);
        env->DeleteLocalRef(jCode);
        env->DeleteLocalRef(jDetail);
    }

    void ReportScanFailed(std::wstring const& code, std::wstring const& detail) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid = env->GetMethodID(cls, "onNativeScanFailed", "(Ljava/lang/String;Ljava/lang/String;)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jstring jCode = env->NewStringUTF(ToUtf8(code).c_str());
        jstring jDetail = env->NewStringUTF(ToUtf8(detail).c_str());
        env->CallVoidMethod(javaTransport_, mid, jCode, jDetail);
        env->DeleteLocalRef(jCode);
        env->DeleteLocalRef(jDetail);
    }

    void ReportDataReceived(std::wstring const& characteristicUuid, std::vector<uint8_t> const& data) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid = env->GetMethodID(cls, "onNativeDataReceived", "(Ljava/lang/String;[B)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jstring jUuid = env->NewStringUTF(ToUtf8(characteristicUuid).c_str());
        jbyteArray arr = env->NewByteArray(static_cast<jsize>(data.size()));
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(data.size()), reinterpret_cast<const jbyte*>(data.data()));
        env->CallVoidMethod(javaTransport_, mid, jUuid, arr);
        env->DeleteLocalRef(jUuid);
        env->DeleteLocalRef(arr);
    }

    void ReportDataSent(std::vector<uint8_t> const& data) {
        JNIEnv* env = CurrentEnv();
        if (env == nullptr) {
            return;
        }
        jclass cls = env->GetObjectClass(javaTransport_);
        jmethodID mid = env->GetMethodID(cls, "onNativeDataSent", "([B)V");
        env->DeleteLocalRef(cls);
        if (mid == nullptr) {
            env->ExceptionClear();
            return;
        }
        jbyteArray arr = env->NewByteArray(static_cast<jsize>(data.size()));
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(data.size()), reinterpret_cast<const jbyte*>(data.data()));
        env->CallVoidMethod(javaTransport_, mid, arr);
        env->DeleteLocalRef(arr);
    }

    JavaVM* jvm_ = nullptr;
    jobject javaTransport_ = nullptr;
    winrt::guid writeServiceUuid_;
    winrt::guid writeCharUuid_;
    std::vector<NotifySubscription> subscriptions_;
    BluetoothLEAdvertisementWatcher watcher_{nullptr};
    winrt::event_token receivedToken_{};
    std::unordered_map<uint64_t, std::wstring> knownNames_;
    // Address type per advertised address, kept across scans so a reconnect
    // by address alone (no scan in between) still has it.
    std::unordered_map<uint64_t, BluetoothAddressType> knownAddressTypes_;
    // Bumped by every Connect()/Disconnect(); a ConnectAsync coroutine (and
    // the ConnectionStatusChanged handler it registers) only acts while its
    // captured generation is still the current one - see ConnectAsync.
    std::atomic<uint32_t> connectGeneration_{0};
    BluetoothLEDevice device_{nullptr};
    winrt::event_token connectionStatusToken_{};
    GattCharacteristic writeChar_{nullptr};
    bool writeTypeFromProperties_ = false;
    bool misplacedCccds_ = false;
    std::vector<GattCharacteristic> notifyChars_;
    std::vector<winrt::event_token> notifyTokens_;
};

namespace {

std::vector<std::wstring> JStringArrayToVector(JNIEnv* env, jobjectArray array) {
    std::vector<std::wstring> result;
    jsize n = env->GetArrayLength(array);
    for (jsize i = 0; i < n; i++) {
        jstring s = static_cast<jstring>(env->GetObjectArrayElement(array, i));
        result.push_back(JStringToWString(env, s));
        env->DeleteLocalRef(s);
    }
    return result;
}

}  // namespace

// ---- JNI exports ---------------------------------------------------------

extern "C" JNIEXPORT jlong JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeCreate(
        JNIEnv* env, jobject thiz, jstring writeServiceUuid, jstring writeCharUuid,
        jobjectArray notifyServiceUuids, jobjectArray notifyCharUuids) {
    static bool apartmentInitialized = false;
    if (!apartmentInitialized) {
        try {
            winrt::init_apartment(winrt::apartment_type::multi_threaded);
        } catch (winrt::hresult_error const&) {
            // Most commonly RPC_E_CHANGED_MODE: JavaFX/Glass already
            // initializes COM as STA on this same thread (drag-and-drop,
            // clipboard, media), so asking for MTA here fails - but COM is
            // already usable, just not in the mode we asked for. An
            // uncaught winrt::hresult_error here crosses the JNI boundary as
            // an uncaught C++ exception, which fatally crashes the whole JVM
            // rather than just this feature, so swallow any init_apartment
            // failure: the WinRT calls that actually need a live apartment
            // (StartScan/Connect/...) each already catch and report their
            // own hresult_error individually.
        }
        apartmentInitialized = true;
    }
    auto* bridge = new PegasusBleBridge(env, thiz, JStringToWString(env, writeServiceUuid),
                                         JStringToWString(env, writeCharUuid),
                                         JStringArrayToVector(env, notifyServiceUuids),
                                         JStringArrayToVector(env, notifyCharUuids));
    return reinterpret_cast<jlong>(bridge);
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeConfigure(
        JNIEnv*, jclass, jlong handle, jboolean writeTypeFromProperties, jboolean misplacedCccds) {
    reinterpret_cast<PegasusBleBridge*>(handle)->Configure(writeTypeFromProperties == JNI_TRUE,
                                                            misplacedCccds == JNI_TRUE);
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeDestroy(
        JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<PegasusBleBridge*>(handle);
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeStartScan(
        JNIEnv*, jclass, jlong handle) {
    reinterpret_cast<PegasusBleBridge*>(handle)->StartScan();
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeStopScan(
        JNIEnv*, jclass, jlong handle) {
    reinterpret_cast<PegasusBleBridge*>(handle)->StopScan();
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeConnect(
        JNIEnv* env, jclass, jlong handle, jstring deviceId) {
    reinterpret_cast<PegasusBleBridge*>(handle)->Connect(JStringToWString(env, deviceId));
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeDisconnect(
        JNIEnv*, jclass, jlong handle) {
    reinterpret_cast<PegasusBleBridge*>(handle)->Disconnect();
}

extern "C" JNIEXPORT void JNICALL
Java_de_schliweb_moveapiece_desktop_pegasus_WindowsPegasusBleTransport_nativeWrite(
        JNIEnv* env, jclass, jlong handle, jbyteArray data) {
    jsize len = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    std::vector<uint8_t> vec(reinterpret_cast<uint8_t*>(bytes), reinterpret_cast<uint8_t*>(bytes) + len);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    reinterpret_cast<PegasusBleBridge*>(handle)->Write(vec);
}
