/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.util.Log;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.util.Arrays;

/**
 * A DGT e-Board on USB as a {@link PegasusTransport}: the "scan" lists the boards plugged in,
 * {@code connect} takes a device name ({@link UsbDevice#getDeviceName()}), asks the system for
 * permission if need be, sets the board's USB-serial chip up for 9600 baud 8N1 ({@link
 * UsbSerialChip}: FTDI, the standard serial class, CH34x or CP210x) and reads in a thread of its
 * own. Bytes go to the listener under {@link DgtGameBridge#SERIAL}.
 *
 * <p>No driver library: each chip's few setup requests are sent directly.
 */
public final class AndroidDgtUsbTransport implements PegasusTransport {

    private static final String TAG = "DgtUsbTransport";
    private static final int TIMEOUT_MS = 1000;
    private static final int READ_TIMEOUT_MS = 200;

    private final Context context;
    private final UsbManager usbManager;
    private final String permissionAction;

    private volatile TransportListener listener;
    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private UsbDeviceConnection connection;
    private UsbInterface claimed;
    // A CDC device's communication interface, claimed besides the data interface; else null.
    private UsbInterface claimedControl;
    private UsbEndpoint out;
    private Thread reader;
    private BroadcastReceiver permissionReceiver;
    private final BroadcastReceiver detachReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    UsbDevice device =
                            IntentCompat.getParcelableExtra(
                                    intent, UsbManager.EXTRA_DEVICE, UsbDevice.class);
                    String open = openDeviceName;
                    if (device != null && device.getDeviceName().equals(open)) {
                        Log.i(TAG, "board unplugged");
                        close();
                        setState(ConnectionState.DISCONNECTED);
                    }
                }
            };
    private volatile String openDeviceName;

    public AndroidDgtUsbTransport(Context context) {
        this.context = context.getApplicationContext();
        this.usbManager = (UsbManager) this.context.getSystemService(Context.USB_SERVICE);
        this.permissionAction = this.context.getPackageName() + ".USB_PERMISSION";
    }

    /**
     * Every USB device plugged in, one per line (ids, names, interfaces), for a tester's log: a
     * board with other ids than the ones looked for shows up here.
     */
    public static String describeAttachedDevices(Context context) {
        UsbManager manager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        if (manager == null) {
            return "no USB host support\n";
        }
        StringBuilder text = new StringBuilder();
        for (UsbDevice device : manager.getDeviceList().values()) {
            text.append(describe(device)).append('\n');
        }
        return text.length() == 0 ? "no USB device\n" : text.toString();
    }

    private static String describe(UsbDevice device) {
        UsbSerialChip chip = chipOf(device);
        StringBuilder text =
                new StringBuilder(
                        String.format(
                                java.util.Locale.ROOT,
                                "%04x:%04x %s, %s %s, %d interface(s), %s",
                                device.getVendorId(),
                                device.getProductId(),
                                device.getDeviceName(),
                                device.getManufacturerName(),
                                device.getProductName(),
                                device.getInterfaceCount(),
                                chip == null ? "no serial port" : chip));
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface usbInterface = device.getInterface(i);
            text.append(" | if")
                    .append(i)
                    .append(" class ")
                    .append(usbInterface.getInterfaceClass());
            for (int e = 0; e < usbInterface.getEndpointCount(); e++) {
                UsbEndpoint endpoint = usbInterface.getEndpoint(e);
                text.append(
                        String.format(
                                java.util.Locale.ROOT,
                                " ep%02x type %d max %d",
                                endpoint.getAddress(),
                                endpoint.getType(),
                                endpoint.getMaxPacketSize()));
            }
        }
        return text.toString();
    }

    /** The USB-serial chip of a device, or null for a device that is no serial port. */
    static UsbSerialChip chipOf(UsbDevice device) {
        int[] classes = new int[device.getInterfaceCount()];
        for (int i = 0; i < classes.length; i++) {
            classes[i] = device.getInterface(i).getInterfaceClass();
        }
        return UsbSerialChip.of(device.getVendorId(), device.getProductId(), classes);
    }

    /**
     * The first DGT USB board plugged in, or null: a device with a USB-serial chip the app can set
     * up. The board does not tell itself apart from another serial device by its ids; one with a
     * known chip goes first.
     */
    public static UsbDevice attachedBoard(Context context) {
        UsbManager manager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        if (manager == null) {
            return null;
        }
        UsbDevice classDevice = null;
        for (UsbDevice device : manager.getDeviceList().values()) {
            UsbSerialChip chip = chipOf(device);
            if (chip == UsbSerialChip.CDC_ACM) {
                if (classDevice == null) {
                    classDevice = device;
                }
            } else if (chip != null) {
                return device;
            }
        }
        return classDevice;
    }

    @Override
    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    @Override
    public void startScan(ScanListener scanListener, long timeoutMs) {
        UsbDevice device = attachedBoard(context);
        if (device != null) {
            scanListener.onDeviceFound(
                    new DiscoveredDevice("DGT e-Board", device.getDeviceName(), 0, null));
        }
        scanListener.onScanFinished();
    }

    @Override
    public void stopScan() {}

    @Override
    public synchronized void connect(String deviceName) {
        if (state != ConnectionState.DISCONNECTED) {
            return;
        }
        UsbDevice device = usbManager == null ? null : usbManager.getDeviceList().get(deviceName);
        if (device == null) {
            error(TransportError.CONNECT_FAILED, "no USB device " + deviceName);
            return;
        }
        setState(ConnectionState.CONNECTING);
        Log.i(TAG, "connecting: " + describe(device));
        if (usbManager.hasPermission(device)) {
            open(device);
            return;
        }
        Log.i(TAG, "asking for USB permission");
        askPermission(device);
    }

    private void askPermission(UsbDevice device) {
        unregisterPermissionReceiver();
        permissionReceiver =
                new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent intent) {
                        unregisterPermissionReceiver();
                        boolean granted =
                                intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
                        Log.i(TAG, "USB permission " + (granted ? "granted" : "refused"));
                        synchronized (AndroidDgtUsbTransport.this) {
                            if (state != ConnectionState.CONNECTING) {
                                return;
                            }
                            if (granted && usbManager.hasPermission(device)) {
                                open(device);
                            } else {
                                setState(ConnectionState.DISCONNECTED);
                                error(TransportError.PERMISSION_DENIED, "USB permission refused");
                            }
                        }
                    }
                };
        ContextCompat.registerReceiver(
                context,
                permissionReceiver,
                new IntentFilter(permissionAction),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        Intent intent = new Intent(permissionAction).setPackage(context.getPackageName());
        // The system adds the device and the answer to the intent: it has to stay mutable.
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
        usbManager.requestPermission(device, PendingIntent.getBroadcast(context, 0, intent, flags));
    }

    private void unregisterPermissionReceiver() {
        if (permissionReceiver != null) {
            try {
                context.unregisterReceiver(permissionReceiver);
            } catch (IllegalArgumentException ignored) {
                // already gone
            }
            permissionReceiver = null;
        }
    }

    /** Opens the chip and sets the line up; CONNECTED once the reader runs. */
    private void open(UsbDevice device) {
        UsbSerialChip chip = chipOf(device);
        UsbDeviceConnection opened = usbManager.openDevice(device);
        if (opened == null || chip == null) {
            if (opened != null) {
                opened.close();
            }
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "could not open the USB device");
            return;
        }
        // The serial interface: the CDC data interface, else the first one with bulk endpoints.
        UsbInterface serial = null;
        UsbInterface control = null;
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface candidate = device.getInterface(i);
            int c = candidate.getInterfaceClass();
            if (chip == UsbSerialChip.CDC_ACM && c == UsbSerialChip.CLASS_COMM && control == null) {
                control = candidate;
            }
            boolean wanted = chip != UsbSerialChip.CDC_ACM || c == UsbSerialChip.CLASS_CDC_DATA;
            if (wanted && serial == null && bulk(candidate, UsbConstants.USB_DIR_IN) != null) {
                serial = candidate;
            }
        }
        UsbEndpoint bulkIn = serial == null ? null : bulk(serial, UsbConstants.USB_DIR_IN);
        UsbEndpoint bulkOut = serial == null ? null : bulk(serial, UsbConstants.USB_DIR_OUT);
        if (bulkIn == null || bulkOut == null || !opened.claimInterface(serial, true)) {
            opened.close();
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "no serial endpoints");
            return;
        }
        if (control != null && !opened.claimInterface(control, true)) {
            Log.w(TAG, "could not claim the communication interface; going on without");
            control = null;
        }
        int controlIndex = (control != null ? control : serial).getId();
        boolean ok = true;
        for (UsbSerialChip.ControlRequest request : chip.setup(FtdiSerial.DGT_BAUD, controlIndex)) {
            if (!control(opened, request)) {
                ok = false;
                break;
            }
        }
        if (!ok) {
            if (control != null) {
                opened.releaseInterface(control);
            }
            opened.releaseInterface(serial);
            opened.close();
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "the USB-serial chip did not take its settings");
            return;
        }
        connection = opened;
        claimed = serial;
        claimedControl = control;
        out = bulkOut;
        openDeviceName = device.getDeviceName();
        ContextCompat.registerReceiver(
                context,
                detachReceiver,
                new IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        startReader(opened, bulkIn, chip);
        Log.i(TAG, "board open: " + device.getDeviceName() + " (" + chip + ")");
        setState(ConnectionState.CONNECTED);
    }

    /** The interface's bulk endpoint in the given direction, or null. */
    private static UsbEndpoint bulk(UsbInterface usbInterface, int direction) {
        for (int i = 0; i < usbInterface.getEndpointCount(); i++) {
            UsbEndpoint endpoint = usbInterface.getEndpoint(i);
            if (endpoint.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK
                    && endpoint.getDirection() == direction) {
                return endpoint;
            }
        }
        return null;
    }

    private static boolean control(UsbDeviceConnection c, UsbSerialChip.ControlRequest r) {
        byte[] data = r.data();
        int result =
                c.controlTransfer(
                        r.requestType(),
                        r.request(),
                        r.value(),
                        r.index(),
                        data,
                        data == null ? 0 : data.length,
                        TIMEOUT_MS);
        String what =
                String.format(
                        java.util.Locale.ROOT,
                        "control type 0x%02x request 0x%02x value 0x%04x index %d",
                        r.requestType(),
                        r.request(),
                        r.value(),
                        r.index());
        if (result < 0) {
            Log.w(TAG, what + " failed");
            return false;
        }
        Log.i(TAG, what + " ok");
        return true;
    }

    private void startReader(UsbDeviceConnection c, UsbEndpoint endpoint, UsbSerialChip chip) {
        Thread thread =
                new Thread(
                        () -> {
                            int packet = endpoint.getMaxPacketSize();
                            byte[] buffer = new byte[Math.max(packet, 64) * 4];
                            while (!Thread.currentThread().isInterrupted()) {
                                int n =
                                        c.bulkTransfer(
                                                endpoint, buffer, buffer.length, READ_TIMEOUT_MS);
                                if (n < 0) {
                                    // A timeout with nothing to read also gives -1; an unplugged
                                    // board is reported by the detach broadcast.
                                    continue;
                                }
                                byte[] data = chip.payload(buffer, n, packet);
                                TransportListener l = listener;
                                if (data.length > 0 && l != null) {
                                    l.onDataReceived(DgtGameBridge.SERIAL, data);
                                }
                            }
                        },
                        "dgt-usb-reader");
        thread.setDaemon(true);
        reader = thread;
        thread.start();
    }

    @Override
    public synchronized void disconnect() {
        unregisterPermissionReceiver();
        if (state == ConnectionState.DISCONNECTED) {
            return;
        }
        close();
        setState(ConnectionState.DISCONNECTED);
    }

    private synchronized void close() {
        Thread thread = reader;
        reader = null;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(READ_TIMEOUT_MS * 2L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (openDeviceName != null) {
            try {
                context.unregisterReceiver(detachReceiver);
            } catch (IllegalArgumentException ignored) {
                // not registered
            }
        }
        openDeviceName = null;
        if (connection != null) {
            if (claimedControl != null) {
                connection.releaseInterface(claimedControl);
            }
            if (claimed != null) {
                connection.releaseInterface(claimed);
            }
            connection.close();
        }
        connection = null;
        claimed = null;
        claimedControl = null;
        out = null;
    }

    @Override
    public void write(byte[] data) {
        UsbDeviceConnection c;
        UsbEndpoint endpoint;
        synchronized (this) {
            c = connection;
            endpoint = out;
        }
        if (c == null || endpoint == null) {
            return;
        }
        int written = c.bulkTransfer(endpoint, data, data.length, TIMEOUT_MS);
        if (written != data.length) {
            error(TransportError.WRITE_FAILED, "wrote " + written + " of " + data.length);
            return;
        }
        TransportListener l = listener;
        if (l != null) {
            l.onDataSent(DgtGameBridge.SERIAL, Arrays.copyOf(data, data.length));
        }
    }

    @Override
    public ConnectionState getConnectionState() {
        return state;
    }

    private void setState(ConnectionState newState) {
        if (state == newState) {
            return;
        }
        state = newState;
        TransportListener l = listener;
        if (l != null) {
            l.onConnectionStateChanged(newState);
        }
    }

    private void error(TransportError error, String detail) {
        Log.w(TAG, error + ": " + detail);
        TransportListener l = listener;
        if (l != null) {
            l.onError(error, detail);
        }
    }
}
