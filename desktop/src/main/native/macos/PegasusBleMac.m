/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

/*
 * macOS CoreBluetooth backend for MacosPegasusBleTransport (see that class's
 * Javadoc). Which characteristics to write to and subscribe to comes from the
 * Java side as a profile (write service/characteristic plus a list of notify
 * service/characteristic pairs - one pair for the DGT Pegasus, two for the
 * Chessnut Air); CONNECTED is reported once every subscription is enabled.
 * Raw bytes only - no message interpretation here, mirroring
 * app/src/main/java/de/schliweb/pegasus/bluetooth/AndroidPegasusBleTransport.java's
 * own phase-1 boundary; pegasus-core's PegasusGameBridge-equivalent owns
 * everything above that.
 *
 * Threading: CBCentralManager is created with dispatch_get_main_queue() as
 * its delegate queue rather than a private GCD queue. On macOS, JavaFX's
 * Application Thread *is* the process's real main thread (Cocoa requires UI
 * on the actual main thread, so Glass pins it there) and keeps the Cocoa run
 * loop pumping for the whole time the app is alive - so every delegate
 * callback below already lands on that same thread, which is also the
 * thread the JVM itself launched on and therefore already attached. See
 * currentEnv() below for the (defensive, rarely-taken) fallback path in case
 * that assumption is ever violated.
 */

#import <CoreBluetooth/CoreBluetooth.h>
#import <Foundation/Foundation.h>
#import <jni.h>

@interface PegasusBleBridge : NSObject <CBCentralManagerDelegate, CBPeripheralDelegate>

@property(nonatomic, strong) CBCentralManager *central;
@property(nonatomic, strong) NSMutableDictionary<NSString *, CBPeripheral *> *peripheralsById;
@property(nonatomic, strong) CBPeripheral *connectedPeripheral;
@property(nonatomic, strong) CBCharacteristic *writeCharacteristic;
/* Resolved notify characteristics, in profile order; subscribed one by one. */
@property(nonatomic, strong) NSMutableArray<CBCharacteristic *> *notifyCharacteristics;
@property(nonatomic, strong) CBUUID *writeServiceUuid;
@property(nonatomic, strong) CBUUID *writeCharUuid;
/* Parallel arrays: notifyServiceUuids[i] is the service that holds notifyCharUuids[i]. */
@property(nonatomic, strong) NSArray<CBUUID *> *notifyServiceUuids;
@property(nonatomic, strong) NSArray<CBUUID *> *notifyCharUuids;
@property(nonatomic, assign) NSUInteger pendingCharacteristicDiscoveries;
@property(nonatomic, assign) NSUInteger subscribedCount;
/* See BleProfile.withWriteTypeFromProperties()/withMisplacedCccds(). */
@property(nonatomic, assign) BOOL writeTypeFromProperties;
@property(nonatomic, assign) BOOL misplacedCccds;
/* Characteristics switched on in place of a subscribed one whose CCCD is listed under them. */
@property(nonatomic, strong) NSMutableSet<CBCharacteristic *> *standIns;
/* startScan was called before CoreBluetooth reported its power state; run it once it does. */
@property(nonatomic, assign) BOOL scanPending;
/* Device a connect was requested for before the central reported its first state, see
 * connectToDeviceId:. */
@property(nonatomic, strong) NSString *pendingConnectDeviceId;
@property(nonatomic, assign) JavaVM *jvm;
@property(nonatomic, assign) jobject javaTransport;

- (instancetype)initWithEnv:(JNIEnv *)env
                        thiz:(jobject)thiz
            writeServiceUuid:(NSString *)writeServiceUuid
               writeCharUuid:(NSString *)writeCharUuid
          notifyServiceUuids:(NSArray<NSString *> *)notifyServiceUuids
             notifyCharUuids:(NSArray<NSString *> *)notifyCharUuids;

- (JNIEnv *)currentEnv;
- (void)startScan;
- (void)stopScan;
- (void)connectToDeviceId:(NSString *)deviceId;
- (void)disconnect;
- (void)writeData:(NSData *)data;

@end

// ---- Java callback dispatch --------------------------------------------

static void reportDeviceFound(PegasusBleBridge *bridge, NSString *address, NSString *name, int rssi) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid =
            (*env)->GetMethodID(env, cls, "onNativeDeviceFound", "(Ljava/lang/String;Ljava/lang/String;I)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jstring jAddress = (*env)->NewStringUTF(env, address.UTF8String);
    jstring jName = name != nil ? (*env)->NewStringUTF(env, name.UTF8String) : NULL;
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, jAddress, jName, (jint)rssi);
    (*env)->DeleteLocalRef(env, jAddress);
    if (jName != NULL) (*env)->DeleteLocalRef(env, jName);
}

static void reportConnectionState(PegasusBleBridge *bridge, NSString *state) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid =
            (*env)->GetMethodID(env, cls, "onNativeConnectionStateChanged", "(Ljava/lang/String;)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jstring jState = (*env)->NewStringUTF(env, state.UTF8String);
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, jState);
    (*env)->DeleteLocalRef(env, jState);
}

static void reportError(PegasusBleBridge *bridge, NSString *code, NSString *detail) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid =
            (*env)->GetMethodID(env, cls, "onNativeError", "(Ljava/lang/String;Ljava/lang/String;)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jstring jCode = (*env)->NewStringUTF(env, code.UTF8String);
    jstring jDetail = (*env)->NewStringUTF(env, (detail ?: @"").UTF8String);
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, jCode, jDetail);
    (*env)->DeleteLocalRef(env, jCode);
    (*env)->DeleteLocalRef(env, jDetail);
}

static void reportScanFailed(PegasusBleBridge *bridge, NSString *code, NSString *detail) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid =
            (*env)->GetMethodID(env, cls, "onNativeScanFailed", "(Ljava/lang/String;Ljava/lang/String;)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jstring jCode = (*env)->NewStringUTF(env, code.UTF8String);
    jstring jDetail = (*env)->NewStringUTF(env, (detail ?: @"").UTF8String);
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, jCode, jDetail);
    (*env)->DeleteLocalRef(env, jCode);
    (*env)->DeleteLocalRef(env, jDetail);
}

static void reportDataReceived(PegasusBleBridge *bridge, NSString *characteristicUuid, NSData *data) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid = (*env)->GetMethodID(env, cls, "onNativeDataReceived", "(Ljava/lang/String;[B)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jstring jUuid = (*env)->NewStringUTF(env, characteristicUuid.UTF8String);
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)data.length);
    (*env)->SetByteArrayRegion(env, arr, 0, (jsize)data.length, (const jbyte *)data.bytes);
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, jUuid, arr);
    (*env)->DeleteLocalRef(env, jUuid);
    (*env)->DeleteLocalRef(env, arr);
}

static void reportDataSent(PegasusBleBridge *bridge, NSData *data) {
    JNIEnv *env = [bridge currentEnv];
    if (env == NULL) return;
    jclass cls = (*env)->GetObjectClass(env, bridge.javaTransport);
    jmethodID mid = (*env)->GetMethodID(env, cls, "onNativeDataSent", "([B)V");
    (*env)->DeleteLocalRef(env, cls);
    if (mid == NULL) {
        (*env)->ExceptionClear(env);
        return;
    }
    jbyteArray arr = (*env)->NewByteArray(env, (jsize)data.length);
    (*env)->SetByteArrayRegion(env, arr, 0, (jsize)data.length, (const jbyte *)data.bytes);
    (*env)->CallVoidMethod(env, bridge.javaTransport, mid, arr);
    (*env)->DeleteLocalRef(env, arr);
}

// ---- PegasusBleBridge ---------------------------------------------------

@implementation PegasusBleBridge

- (instancetype)initWithEnv:(JNIEnv *)env
                        thiz:(jobject)thiz
            writeServiceUuid:(NSString *)writeServiceUuid
               writeCharUuid:(NSString *)writeCharUuid
          notifyServiceUuids:(NSArray<NSString *> *)notifyServiceUuids
             notifyCharUuids:(NSArray<NSString *> *)notifyCharUuids {
    self = [super init];
    if (self != nil) {
        (*env)->GetJavaVM(env, &_jvm);
        _javaTransport = (*env)->NewGlobalRef(env, thiz);
        _peripheralsById = [NSMutableDictionary dictionary];
        _writeServiceUuid = [CBUUID UUIDWithString:writeServiceUuid];
        _writeCharUuid = [CBUUID UUIDWithString:writeCharUuid];
        NSMutableArray<CBUUID *> *services = [NSMutableArray array];
        NSMutableArray<CBUUID *> *chars = [NSMutableArray array];
        for (NSUInteger i = 0; i < notifyCharUuids.count; i++) {
            [services addObject:[CBUUID UUIDWithString:notifyServiceUuids[i]]];
            [chars addObject:[CBUUID UUIDWithString:notifyCharUuids[i]]];
        }
        _notifyServiceUuids = services;
        _notifyCharUuids = chars;
        _notifyCharacteristics = [NSMutableArray array];
        _central = [[CBCentralManager alloc] initWithDelegate:self queue:dispatch_get_main_queue()];
    }
    return self;
}

/* Distinct services the profile needs: the write service plus every notify service. */
- (NSArray<CBUUID *> *)requiredServiceUuids {
    NSMutableArray<CBUUID *> *result = [NSMutableArray arrayWithObject:self.writeServiceUuid];
    for (CBUUID *uuid in self.notifyServiceUuids) {
        if (![result containsObject:uuid]) {
            [result addObject:uuid];
        }
    }
    return result;
}

/* Characteristics the profile needs from one particular service. */
- (NSArray<CBUUID *> *)requiredCharacteristicUuidsForService:(CBUUID *)serviceUuid {
    if (self.misplacedCccds) {
        return nil; /* all of them: a stand-in may be needed */
    }
    NSMutableArray<CBUUID *> *result = [NSMutableArray array];
    if ([serviceUuid isEqual:self.writeServiceUuid]) {
        [result addObject:self.writeCharUuid];
    }
    for (NSUInteger i = 0; i < self.notifyCharUuids.count; i++) {
        if ([self.notifyServiceUuids[i] isEqual:serviceUuid]) {
            [result addObject:self.notifyCharUuids[i]];
        }
    }
    return result;
}

- (void)dealloc {
    if (_jvm != NULL && _javaTransport != NULL) {
        JNIEnv *env = NULL;
        if ((*_jvm)->GetEnv(_jvm, (void **)&env, JNI_VERSION_1_6) == JNI_OK) {
            (*env)->DeleteGlobalRef(env, _javaTransport);
        }
    }
}

- (JNIEnv *)currentEnv {
    JNIEnv *env = NULL;
    jint result = (*_jvm)->GetEnv(_jvm, (void **)&env, JNI_VERSION_1_6);
    if (result == JNI_EDETACHED) {
        // Defensive fallback only - see the threading note at the top of this
        // file for why every real callback is expected to already be
        // attached (it runs on the JVM's own launch/main thread). Never
        // detached again: this may be a GCD worker thread CoreBluetooth
        // reuses across calls, and repeated attach/detach churn is wasted
        // work for a callback rate this low (board writes/notifications).
        if ((*_jvm)->AttachCurrentThreadAsDaemon(_jvm, (void **)&env, NULL) != JNI_OK) {
            return NULL;
        }
    } else if (result != JNI_OK) {
        return NULL;
    }
    return env;
}

// Maps a CBCentralManager state other than poweredOn to the TransportError name and a detail
// that says what the user can actually do about it: "unauthorized" (Bluetooth privacy setting
// off for this app, or the system prompt dismissed) is a different problem from a powered-off
// adapter, and macOS reports both through the same state property.
static NSString *stateErrorCode(CBManagerState state) {
    return state == CBManagerStateUnauthorized ? @"PERMISSION_DENIED" : @"BLUETOOTH_DISABLED";
}

static NSString *stateErrorDetail(CBManagerState state) {
    switch (state) {
        case CBManagerStateUnauthorized:
            return @"Bluetooth access is not allowed for this app (System Settings > Privacy & "
                   @"Security > Bluetooth)";
        case CBManagerStateUnsupported:
            return @"Bluetooth Low Energy is not supported on this machine";
        case CBManagerStatePoweredOff:
            return @"Bluetooth is powered off";
        default:
            return [NSString stringWithFormat:@"Bluetooth is not available (CoreBluetooth state %ld)",
                                              (long) state];
    }
}

- (void)startScan {
    if (self.central.state == CBManagerStateUnknown || self.central.state == CBManagerStateResetting) {
        // A freshly created CBCentralManager reports its state asynchronously; a scan
        // requested before that (e.g. right after switching the board type) must wait
        // for centralManagerDidUpdateState: rather than being refused as "powered off".
        self.scanPending = YES;
        return;
    }
    if (self.central.state != CBManagerStatePoweredOn) {
        reportScanFailed(self, stateErrorCode(self.central.state), stateErrorDetail(self.central.state));
        return;
    }
    [self.peripheralsById removeAllObjects];
    // No service filter: unknown Pegasus units may not advertise the UART
    // service UUID directly - same rationale as AndroidPegasusBleTransport's
    // unfiltered scan; the user picks the device, GATT verifies it after
    // connect.
    [self.central scanForPeripheralsWithServices:nil
                                          options:@{CBCentralManagerScanOptionAllowDuplicatesKey : @NO}];
}

- (void)stopScan {
    self.scanPending = NO;
    [self.central stopScan];
}

- (void)connectToDeviceId:(NSString *)deviceId {
    if (self.central.state == CBManagerStateUnknown || self.central.state == CBManagerStateResetting) {
        // Same situation as in startScan: a transport created a moment ago (the app switched the
        // board type and connects with the new type's transport right away) has a central whose
        // state is still pending. Defer to centralManagerDidUpdateState: instead of refusing.
        self.pendingConnectDeviceId = deviceId;
        return;
    }
    if (self.central.state != CBManagerStatePoweredOn) {
        reportError(self, stateErrorCode(self.central.state), stateErrorDetail(self.central.state));
        return;
    }
    CBPeripheral *peripheral = self.peripheralsById[deviceId];
    if (peripheral == nil) {
        // Not discovered by this central: the scan ran on another transport instance (board type
        // switched between scan and connect). CoreBluetooth keeps peripherals the process has
        // seen, so look it up by identifier instead of demanding a rescan.
        NSUUID *uuid = [[NSUUID alloc] initWithUUIDString:deviceId];
        if (uuid != nil) {
            peripheral = [self.central retrievePeripheralsWithIdentifiers:@[ uuid ]].firstObject;
        }
        if (peripheral != nil) {
            self.peripheralsById[deviceId] = peripheral;
        }
    }
    if (peripheral == nil) {
        reportError(self, @"CONNECT_FAILED", @"Device not found - rescan required");
        return;
    }
    [self.central stopScan];
    peripheral.delegate = self;
    self.connectedPeripheral = peripheral;
    self.writeCharacteristic = nil;
    [self.notifyCharacteristics removeAllObjects];
    self.pendingCharacteristicDiscoveries = 0;
    self.subscribedCount = 0;
    reportConnectionState(self, @"CONNECTING");
    [self.central connectPeripheral:peripheral options:nil];
}

- (void)disconnect {
    self.pendingConnectDeviceId = nil;
    if (self.connectedPeripheral != nil) {
        [self.central cancelPeripheralConnection:self.connectedPeripheral];
    }
}

- (void)writeData:(NSData *)data {
    CBPeripheral *peripheral = self.connectedPeripheral;
    CBCharacteristic *characteristic = self.writeCharacteristic;
    if (peripheral == nil || characteristic == nil) {
        reportError(self, @"WRITE_FAILED", @"Not connected");
        return;
    }
    // WRITE_TYPE_NO_RESPONSE: same choice as AndroidPegasusBleTransport.write()
    // (captured from the official DGT app via HCI snoop on real hardware).
    // CoreBluetooth never calls back for this write type (unlike Android's
    // onCharacteristicWrite, which fires for both types) - report success
    // immediately; the reply, if any, arrives separately as a notification.
    // A device whose characteristic takes acknowledged writes only (the
    // Chessconnect Adapter) gets those; didWriteValueForCharacteristic
    // reports a failure.
    CBCharacteristicWriteType type = CBCharacteristicWriteWithoutResponse;
    if (self.writeTypeFromProperties
        && (characteristic.properties & CBCharacteristicPropertyWriteWithoutResponse) == 0) {
        type = CBCharacteristicWriteWithResponse;
    }
    [peripheral writeValue:data forCharacteristic:characteristic type:type];
    reportDataSent(self, data);
}

#pragma mark - CBCentralManagerDelegate

- (void)centralManagerDidUpdateState:(CBCentralManager *)central {
    // startScan/connectToDeviceId check central.state synchronously themselves;
    // only a scan requested before the first state report is deferred to here.
    if (central.state == CBManagerStateUnknown || central.state == CBManagerStateResetting) {
        return;
    }
    if (self.scanPending) {
        self.scanPending = NO;
        [self startScan];
    }
    if (self.pendingConnectDeviceId != nil) {
        NSString *deviceId = self.pendingConnectDeviceId;
        self.pendingConnectDeviceId = nil;
        [self connectToDeviceId:deviceId];
    }
}

- (void)centralManager:(CBCentralManager *)central
    didDiscoverPeripheral:(CBPeripheral *)peripheral
        advertisementData:(NSDictionary<NSString *, id> *)advertisementData
                     RSSI:(NSNumber *)RSSI {
    NSString *deviceId = peripheral.identifier.UUIDString;
    self.peripheralsById[deviceId] = peripheral;
    NSString *name = advertisementData[CBAdvertisementDataLocalNameKey];
    if (name == nil) {
        name = peripheral.name;
    }
    reportDeviceFound(self, deviceId, name, RSSI.intValue);
}

- (void)centralManager:(CBCentralManager *)central didConnectPeripheral:(CBPeripheral *)peripheral {
    reportConnectionState(self, @"DISCOVERING_SERVICES");
    [peripheral discoverServices:[self requiredServiceUuids]];
}

- (void)centralManager:(CBCentralManager *)central
    didFailToConnectPeripheral:(CBPeripheral *)peripheral
                          error:(NSError *)error {
    reportError(self, @"CONNECT_FAILED", error.localizedDescription ?: @"connect failed");
    reportConnectionState(self, @"DISCONNECTED");
}

- (void)centralManager:(CBCentralManager *)central
    didDisconnectPeripheral:(CBPeripheral *)peripheral
                       error:(NSError *)error {
    self.writeCharacteristic = nil;
    [self.notifyCharacteristics removeAllObjects];
    reportConnectionState(self, @"DISCONNECTED");
}

#pragma mark - CBPeripheralDelegate

- (void)peripheral:(CBPeripheral *)peripheral didDiscoverServices:(NSError *)error {
    if (error != nil) {
        reportError(self, @"SERVICE_NOT_FOUND", error.localizedDescription);
        [self.central cancelPeripheralConnection:peripheral];
        return;
    }
    NSArray<CBUUID *> *required = [self requiredServiceUuids];
    NSMutableArray<CBService *> *found = [NSMutableArray array];
    for (CBService *service in peripheral.services) {
        if ([required containsObject:service.UUID]) {
            [found addObject:service];
        }
    }
    if (found.count != required.count) {
        reportError(self, @"SERVICE_NOT_FOUND",
                    [NSString stringWithFormat:@"%lu of %lu required services present on this device",
                                               (unsigned long)found.count, (unsigned long)required.count]);
        [self.central cancelPeripheralConnection:peripheral];
        return;
    }
    self.pendingCharacteristicDiscoveries = found.count;
    for (CBService *service in found) {
        [peripheral discoverCharacteristics:[self requiredCharacteristicUuidsForService:service.UUID]
                                 forService:service];
    }
}

- (void)peripheral:(CBPeripheral *)peripheral
    didDiscoverCharacteristicsForService:(CBService *)service
                                   error:(NSError *)error {
    if (error != nil) {
        reportError(self, @"CHARACTERISTIC_NOT_FOUND", error.localizedDescription);
        [self.central cancelPeripheralConnection:peripheral];
        return;
    }
    for (CBCharacteristic *characteristic in service.characteristics) {
        if ([service.UUID isEqual:self.writeServiceUuid] && [characteristic.UUID isEqual:self.writeCharUuid]) {
            self.writeCharacteristic = characteristic;
        }
        for (NSUInteger i = 0; i < self.notifyCharUuids.count; i++) {
            if ([self.notifyServiceUuids[i] isEqual:service.UUID]
                && [self.notifyCharUuids[i] isEqual:characteristic.UUID]
                && ![self.notifyCharacteristics containsObject:characteristic]) {
                [self.notifyCharacteristics addObject:characteristic];
            }
        }
    }
    if (self.pendingCharacteristicDiscoveries > 0) {
        self.pendingCharacteristicDiscoveries--;
    }
    if (self.pendingCharacteristicDiscoveries > 0) {
        return; /* other services still being discovered */
    }
    if (self.writeCharacteristic == nil || self.notifyCharacteristics.count != self.notifyCharUuids.count) {
        reportError(self, @"CHARACTERISTIC_NOT_FOUND",
                    [NSString stringWithFormat:@"write=%d notify=%lu/%lu", self.writeCharacteristic != nil,
                                               (unsigned long)self.notifyCharacteristics.count,
                                               (unsigned long)self.notifyCharUuids.count]);
        [self.central cancelPeripheralConnection:peripheral];
        return;
    }
    reportConnectionState(self, @"SUBSCRIBING");
    self.subscribedCount = 0;
    self.standIns = [NSMutableSet set];
    for (CBCharacteristic *characteristic in self.notifyCharacteristics) {
        [peripheral setNotifyValue:YES forCharacteristic:characteristic];
    }
}

- (void)peripheral:(CBPeripheral *)peripheral
    didUpdateNotificationStateForCharacteristic:(CBCharacteristic *)characteristic
                                           error:(NSError *)error {
    if (error != nil && self.misplacedCccds && [self.notifyCharacteristics containsObject:characteristic]) {
        // No CCCD of its own (the Chessconnect Adapter lists both of its CCCDs
        // under its log characteristic): CoreBluetooth writes no CCCD as a
        // plain descriptor, so the other notifying characteristics of the
        // service are switched on instead, which writes the CCCD under them.
        NSUInteger before = self.standIns.count;
        for (CBCharacteristic *other in characteristic.service.characteristics) {
            if (other != characteristic && (other.properties & CBCharacteristicPropertyNotify) != 0
                && ![self.standIns containsObject:other]) {
                [self.standIns addObject:other];
                [peripheral setNotifyValue:YES forCharacteristic:other];
            }
        }
        if (self.standIns.count > before) {
            return; /* counted when the stand-in is on */
        }
    }
    if (error != nil) {
        reportError(self, @"NOTIFICATION_SETUP_FAILED", error.localizedDescription);
        [self.central cancelPeripheralConnection:peripheral];
        return;
    }
    if (!characteristic.isNotifying) {
        return; /* unsubscribe confirmation during disconnect */
    }
    self.subscribedCount++;
    if (self.subscribedCount >= self.notifyCharacteristics.count) {
        reportConnectionState(self, @"CONNECTED");
    }
}

- (void)peripheral:(CBPeripheral *)peripheral
    didUpdateValueForCharacteristic:(CBCharacteristic *)characteristic
                               error:(NSError *)error {
    if (error != nil || characteristic.value == nil) {
        return;
    }
    if ([self.notifyCharUuids containsObject:characteristic.UUID]) {
        reportDataReceived(self, characteristic.UUID.UUIDString.lowercaseString, characteristic.value);
    }
}

- (void)peripheral:(CBPeripheral *)peripheral
    didWriteValueForCharacteristic:(CBCharacteristic *)characteristic
                               error:(NSError *)error {
    // Only fires for CBCharacteristicWriteWithResponse; writeData: above
    // always uses WriteWithoutResponse, so this is not expected to be
    // called - kept only so a future write-with-response path (none today)
    // wouldn't silently go unhandled.
    if (error != nil) {
        reportError(self, @"WRITE_FAILED", error.localizedDescription);
    }
}

@end

// ---- JNI exports ---------------------------------------------------------

static NSString *toNSString(JNIEnv *env, jstring s) {
    const char *c = (*env)->GetStringUTFChars(env, s, NULL);
    NSString *result = [NSString stringWithUTF8String:c];
    (*env)->ReleaseStringUTFChars(env, s, c);
    return result;
}

static NSArray<NSString *> *toNSStringArray(JNIEnv *env, jobjectArray array) {
    NSMutableArray<NSString *> *result = [NSMutableArray array];
    jsize n = (*env)->GetArrayLength(env, array);
    for (jsize i = 0; i < n; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, array, i);
        [result addObject:toNSString(env, s)];
        (*env)->DeleteLocalRef(env, s);
    }
    return result;
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeConfigure(
        JNIEnv *env, jclass clazz, jlong handle, jboolean writeTypeFromProperties, jboolean misplacedCccds) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    bridge.writeTypeFromProperties = writeTypeFromProperties == JNI_TRUE;
    bridge.misplacedCccds = misplacedCccds == JNI_TRUE;
}

JNIEXPORT jlong JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeCreate(
        JNIEnv *env, jobject thiz, jstring writeServiceUuid, jstring writeCharUuid,
        jobjectArray notifyServiceUuids, jobjectArray notifyCharUuids) {
    PegasusBleBridge *bridge;
    @autoreleasepool {
        bridge = [[PegasusBleBridge alloc] initWithEnv:env
                                                   thiz:thiz
                                       writeServiceUuid:toNSString(env, writeServiceUuid)
                                          writeCharUuid:toNSString(env, writeCharUuid)
                                     notifyServiceUuids:toNSStringArray(env, notifyServiceUuids)
                                        notifyCharUuids:toNSStringArray(env, notifyCharUuids)];
    }
    return (jlong)(intptr_t)(__bridge_retained void *)bridge;
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeDestroy(
        JNIEnv *env, jclass clazz, jlong handle) {
    @autoreleasepool {
        PegasusBleBridge *bridge = (__bridge_transfer PegasusBleBridge *)(void *)handle;
        (void)bridge;
    }
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeStartScan(
        JNIEnv *env, jclass clazz, jlong handle) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    [bridge startScan];
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeStopScan(
        JNIEnv *env, jclass clazz, jlong handle) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    [bridge stopScan];
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeConnect(
        JNIEnv *env, jclass clazz, jlong handle, jstring deviceId) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    const char *idC = (*env)->GetStringUTFChars(env, deviceId, NULL);
    NSString *idStr = [NSString stringWithUTF8String:idC];
    (*env)->ReleaseStringUTFChars(env, deviceId, idC);
    [bridge connectToDeviceId:idStr];
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeDisconnect(
        JNIEnv *env, jclass clazz, jlong handle) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    [bridge disconnect];
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_desktop_pegasus_MacosPegasusBleTransport_nativeWrite(
        JNIEnv *env, jclass clazz, jlong handle, jbyteArray data) {
    PegasusBleBridge *bridge = (__bridge PegasusBleBridge *)(void *)handle;
    jsize len = (*env)->GetArrayLength(env, data);
    jbyte *bytes = (*env)->GetByteArrayElements(env, data, NULL);
    NSData *nsData = [NSData dataWithBytes:bytes length:(NSUInteger)len];
    (*env)->ReleaseByteArrayElements(env, data, bytes, JNI_ABORT);
    [bridge writeData:nsData];
}
