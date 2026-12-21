/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import de.schliweb.pegasus.core.transport.BleProfile;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ReconnectPolicy;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;

/**
 * macOS implementation of {@link PegasusTransport} on top of CoreBluetooth, via a small JNI bridge
 * ({@code desktop/src/main/native/macos/PegasusBleMac.m}). Raw bytes only - no DGT message
 * interpretation (phase 1 boundary), matching {@code AndroidPegasusBleTransport}.
 *
 * <p>The native layer only reports raw CoreBluetooth state transitions and errors; this class owns
 * all policy - connect-timeout and reconnect-on-unexpected-disconnect - reusing {@code
 * pegasus-core}'s {@link ReconnectPolicy} exactly as {@code AndroidPegasusBleTransport} does,
 * keeping the platform-specific native code as thin as possible.
 *
 * <p>Every native callback is expected to already arrive on the JavaFX Application Thread (see
 * {@code PegasusBleMac.m}'s header comment: CoreBluetooth's delegate queue is {@code
 * dispatch_get_main_queue()}, which on macOS is the same thread JavaFX pins its Application Thread
 * to). Callback bodies are still wrapped in {@link Platform#runLater} defensively and for
 * consistency with {@code PegasusGameBridge}'s single-thread contract - a cheap no-op hop when
 * already on that thread.
 */
public final class MacosPegasusBleTransport implements PegasusTransport {

    private static final Logger LOG = Logger.getLogger(MacosPegasusBleTransport.class.getName());
    private static final long CONNECT_TIMEOUT_MS = 15000;

    static {
        try {
            PegasusBleMacLibrary.loadIfNeeded();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // The native side's CoreBluetooth central, made on the first scan or connect: creating it
    // makes macOS ask for the Bluetooth permission, which must not happen at the app's start for
    // someone who never connects a board. 0 until then; JavaFX Application Thread only.
    private long handle;

    /** Writes, with the pause the profile asks for after each. */
    private final WritePacer pacer;

    private final String[] notifyServices;
    private final String[] notifyChars;
    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(
                    r -> {
                        Thread t = new Thread(r, "pegasus-ble-mac-timer");
                        t.setDaemon(true);
                        return t;
                    });
    private final ReconnectPolicy reconnectPolicy = new ReconnectPolicy();

    private volatile TransportListener listener;
    private volatile ScanListener scanListener;
    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private String currentAddress;
    private ScheduledFuture<?> scanTimeoutTask;
    private ScheduledFuture<?> connectTimeoutTask;
    private ScheduledFuture<?> reconnectTask;

    private final BleProfile profile;

    /** Transport for a DGT Pegasus ({@link BleProfile#PEGASUS}). */
    public MacosPegasusBleTransport() {
        this(BleProfile.PEGASUS);
    }

    /** Transport for whichever board {@code profile} describes; CONNECTED once all subscribed. */
    public MacosPegasusBleTransport(BleProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("profile must not be null");
        }
        this.profile = profile;
        this.pacer =
                new WritePacer(
                        profile.pauseMs(),
                        (task, delayMs) ->
                                scheduler.schedule(
                                        () -> Platform.runLater(task),
                                        delayMs,
                                        TimeUnit.MILLISECONDS),
                        data -> {
                            if (handle != 0 && state == ConnectionState.CONNECTED) {
                                nativeWrite(handle, data);
                            }
                        });
        notifyServices = new String[profile.subscriptions().size()];
        notifyChars = new String[profile.subscriptions().size()];
        for (int i = 0; i < notifyServices.length; i++) {
            notifyServices[i] = profile.subscriptions().get(i).serviceUuid();
            notifyChars[i] = profile.subscriptions().get(i).characteristicUuid();
        }
    }

    /** The native central, made now if it is not there yet (the permission prompt comes here). */
    private long central() {
        if (handle == 0) {
            handle =
                    nativeCreate(
                            profile.writeServiceUuid(),
                            profile.writeCharacteristicUuid(),
                            notifyServices,
                            notifyChars);
            nativeConfigure(handle, profile.writeTypeFromProperties(), profile.misplacedCccds());
        }
        return handle;
    }

    @Override
    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    @Override
    public void startScan(ScanListener listener, long timeoutMs) {
        this.scanListener = listener;
        cancelScanTimeout();
        nativeStartScan(central());
        scanTimeoutTask =
                scheduler.schedule(
                        () -> Platform.runLater(() -> stopScanInternal(true)),
                        timeoutMs,
                        TimeUnit.MILLISECONDS);
    }

    @Override
    public void stopScan() {
        stopScanInternal(true);
    }

    private void stopScanInternal(boolean notifyFinished) {
        cancelScanTimeout();
        if (handle != 0) {
            nativeStopScan(handle);
        }
        if (notifyFinished) {
            ScanListener l = scanListener;
            if (l != null) {
                l.onScanFinished();
            }
        }
    }

    private void cancelScanTimeout() {
        if (scanTimeoutTask != null) {
            scanTimeoutTask.cancel(false);
            scanTimeoutTask = null;
        }
    }

    @Override
    public void connect(String deviceAddress) {
        reconnectPolicy.onConnectRequested();
        connectInternal(deviceAddress);
    }

    private void connectInternal(String deviceAddress) {
        cancelScanTimeout();
        cancelConnectTimeout();
        currentAddress = deviceAddress;
        nativeConnect(central(), deviceAddress);
        connectTimeoutTask =
                scheduler.schedule(
                        () -> Platform.runLater(this::onConnectTimeout),
                        CONNECT_TIMEOUT_MS,
                        TimeUnit.MILLISECONDS);
    }

    private void onConnectTimeout() {
        if (state == ConnectionState.CONNECTING
                || state == ConnectionState.DISCOVERING_SERVICES
                || state == ConnectionState.SUBSCRIBING) {
            LOG.log(Level.WARNING, "Connect timeout");
            emitError(
                    TransportError.CONNECT_TIMEOUT,
                    "No connection within " + CONNECT_TIMEOUT_MS + " ms");
            // Quiet cleanup, not a manual disconnect: the resulting native
            // "DISCONNECTED" callback (see nativeOnConnectionStateChanged)
            // finds state != DISCONNECTED and runs handleUnexpectedDisconnect()
            // itself, exactly like AndroidPegasusBleTransport's own
            // connectTimeoutRunnable.
            if (handle != 0) {
                nativeDisconnect(handle);
            }
        }
    }

    @Override
    public void disconnect() {
        pacer.clear();
        reconnectPolicy.onManualDisconnect();
        cancelConnectTimeout();
        cancelReconnectTask();
        if (handle != 0) {
            nativeDisconnect(handle);
        }
        setState(ConnectionState.DISCONNECTED);
    }

    /** Call when the owning component is destroyed for good. */
    public void shutdown() {
        disconnect();
        stopScanInternal(false);
        scheduler.shutdownNow();
        if (handle != 0) {
            nativeDestroy(handle);
            handle = 0;
        }
    }

    @Override
    public void write(byte[] data) {
        if (state != ConnectionState.CONNECTED) {
            emitError(TransportError.WRITE_FAILED, "Not connected");
            return;
        }
        pacer.write(data);
    }

    @Override
    public ConnectionState getConnectionState() {
        return state;
    }

    // ---- native callbacks, invoked from PegasusBleMac.m --------------------

    private void onNativeDeviceFound(String address, String name, int rssi) {
        Platform.runLater(
                () -> {
                    ScanListener l = scanListener;
                    if (l != null) {
                        l.onDeviceFound(new DiscoveredDevice(name, address, rssi, List.of()));
                    }
                });
    }

    private void onNativeScanFailed(String errorName, String detail) {
        Platform.runLater(
                () -> {
                    ScanListener l = scanListener;
                    if (l != null) {
                        l.onScanFailed(mapError(errorName), detail);
                    }
                });
    }

    private void onNativeConnectionStateChanged(String stateName) {
        Platform.runLater(
                () -> {
                    ConnectionState newState = mapState(stateName);
                    if (newState == null) {
                        return;
                    }
                    if (newState == ConnectionState.DISCONNECTED) {
                        handleNativeDisconnected();
                        return;
                    }
                    setState(newState);
                });
    }

    /**
     * CoreBluetooth reports every disconnect (manual or unexpected) the same way - like Android's
     * {@code onConnectionStateChange(STATE_DISCONNECTED)}, distinguishing the two requires checking
     * whether {@link #state} was already set to {@code DISCONNECTED} by our own {@link
     * #disconnect()} before this callback arrived.
     */
    private void handleNativeDisconnected() {
        cancelConnectTimeout();
        boolean wasManual = state == ConnectionState.DISCONNECTED;
        if (wasManual) {
            return;
        }
        emitError(TransportError.DISCONNECTED_UNEXPECTEDLY, "state=" + state);
        if (currentAddress != null && reconnectPolicy.shouldReconnect()) {
            setState(ConnectionState.RECONNECTING);
            // Keep in step with WindowsPegasusBleTransport: a second
            // DISCONNECTED while already RECONNECTING must not leave two
            // timers racing to reconnect the same address.
            cancelReconnectTask();
            reconnectTask =
                    scheduler.schedule(
                            () ->
                                    Platform.runLater(
                                            () -> {
                                                if (state == ConnectionState.RECONNECTING) {
                                                    connectInternal(currentAddress);
                                                }
                                            }),
                            reconnectPolicy.getDelayMs(),
                            TimeUnit.MILLISECONDS);
        } else {
            if (reconnectPolicy.getAttemptsMade() > 0) {
                emitError(
                        TransportError.RECONNECT_GIVEN_UP,
                        "after " + reconnectPolicy.getAttemptsMade() + " attempts");
            }
            setState(ConnectionState.DISCONNECTED);
        }
    }

    private void onNativeDataReceived(String characteristicUuid, byte[] data) {
        Platform.runLater(
                () -> {
                    TransportListener l = listener;
                    if (l != null) {
                        l.onDataReceived(characteristicUuid, data);
                    }
                });
    }

    private void onNativeDataSent(byte[] data) {
        Platform.runLater(
                () -> {
                    TransportListener l = listener;
                    if (l != null) {
                        l.onDataSent(profile.writeCharacteristicUuid(), data);
                    }
                });
    }

    private void onNativeError(String errorName, String detail) {
        Platform.runLater(() -> emitError(mapError(errorName), detail));
    }

    private static ConnectionState mapState(String name) {
        try {
            return ConnectionState.valueOf(name);
        } catch (IllegalArgumentException e) {
            LOG.log(Level.WARNING, "Unknown native connection state: {0}", name);
            return null;
        }
    }

    private static TransportError mapError(String name) {
        try {
            return TransportError.valueOf(name);
        } catch (IllegalArgumentException e) {
            return TransportError.CONNECT_FAILED;
        }
    }

    private void setState(ConnectionState newState) {
        if (state != newState) {
            state = newState;
            LOG.log(Level.INFO, "Connection state: {0}", newState);
            if (newState == ConnectionState.CONNECTED) {
                cancelConnectTimeout();
                reconnectPolicy.onConnected();
            }
            TransportListener l = listener;
            if (l != null) {
                l.onConnectionStateChanged(newState);
            }
        }
    }

    private void emitError(TransportError error, String detail) {
        LOG.log(Level.WARNING, "Error {0}: {1}", new Object[] {error, detail});
        TransportListener l = listener;
        if (l != null) {
            l.onError(error, detail);
        }
    }

    private void cancelConnectTimeout() {
        if (connectTimeoutTask != null) {
            connectTimeoutTask.cancel(false);
            connectTimeoutTask = null;
        }
    }

    private void cancelReconnectTask() {
        if (reconnectTask != null) {
            reconnectTask.cancel(false);
            reconnectTask = null;
        }
    }

    // ---- native methods, implemented in PegasusBleMac.m --------------------

    private native long nativeCreate(
            String writeServiceUuid,
            String writeCharUuid,
            String[] notifyServiceUuids,
            String[] notifyCharUuids);

    private static native void nativeDestroy(long handle);

    private static native void nativeStartScan(long handle);

    private static native void nativeStopScan(long handle);

    private static native void nativeConnect(long handle, String deviceId);

    private static native void nativeDisconnect(long handle);

    private static native void nativeWrite(long handle, byte[] data);

    private static native void nativeConfigure(
            long handle, boolean writeTypeFromProperties, boolean misplacedCccds);
}
