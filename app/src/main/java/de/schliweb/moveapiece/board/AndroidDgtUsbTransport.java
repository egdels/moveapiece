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
 * A DGT e-Board on USB (an FTDI USB-serial chip) as a {@link PegasusTransport}: the "scan" lists
 * the boards plugged in, {@code connect} takes a device name ({@link UsbDevice#getDeviceName()}),
 * asks the system for permission if need be, sets the chip up for 9600 baud 8N1 ({@link
 * FtdiSerial}) and reads in a thread of its own. Bytes go to the listener under {@link
 * DgtGameBridge#SERIAL}.
 *
 * <p>No driver library: the chip's few vendor requests are sent directly.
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
        StringBuilder text =
                new StringBuilder(
                        String.format(
                                java.util.Locale.ROOT,
                                "%04x:%04x %s, %s %s, %d interface(s)",
                                device.getVendorId(),
                                device.getProductId(),
                                device.getDeviceName(),
                                device.getManufacturerName(),
                                device.getProductName(),
                                device.getInterfaceCount()));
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

    /** The first DGT USB board plugged in, or null. */
    public static UsbDevice attachedBoard(Context context) {
        UsbManager manager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        if (manager == null) {
            return null;
        }
        for (UsbDevice device : manager.getDeviceList().values()) {
            if (FtdiSerial.isSupported(device.getVendorId(), device.getProductId())) {
                return device;
            }
        }
        return null;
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
        UsbDeviceConnection opened = usbManager.openDevice(device);
        if (opened == null || device.getInterfaceCount() == 0) {
            if (opened != null) {
                opened.close();
            }
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "could not open the USB device");
            return;
        }
        UsbInterface usbInterface = device.getInterface(0);
        UsbEndpoint bulkIn = null;
        UsbEndpoint bulkOut = null;
        for (int i = 0; i < usbInterface.getEndpointCount(); i++) {
            UsbEndpoint endpoint = usbInterface.getEndpoint(i);
            if (endpoint.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) {
                continue;
            }
            if (endpoint.getDirection() == UsbConstants.USB_DIR_IN) {
                bulkIn = endpoint;
            } else {
                bulkOut = endpoint;
            }
        }
        if (bulkIn == null || bulkOut == null || !opened.claimInterface(usbInterface, true)) {
            opened.close();
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "no serial endpoints");
            return;
        }
        int[] baud = FtdiSerial.baudRateValueAndIndex(FtdiSerial.DGT_BAUD);
        boolean ok =
                control(opened, FtdiSerial.SIO_RESET, FtdiSerial.RESET_SIO, FtdiSerial.PORT_A)
                        && control(opened, FtdiSerial.SIO_SET_BAUD_RATE, baud[0], baud[1])
                        && control(
                                opened,
                                FtdiSerial.SIO_SET_DATA,
                                FtdiSerial.DATA_8N1,
                                FtdiSerial.PORT_A)
                        && control(
                                opened,
                                FtdiSerial.SIO_SET_FLOW_CTRL,
                                FtdiSerial.FLOW_NONE,
                                FtdiSerial.PORT_A)
                        && control(
                                opened,
                                FtdiSerial.SIO_MODEM_CTRL,
                                FtdiSerial.MODEM_DTR_RTS_ON,
                                FtdiSerial.PORT_A)
                        && control(
                                opened,
                                FtdiSerial.SIO_SET_LATENCY_TIMER,
                                FtdiSerial.LATENCY_MS,
                                FtdiSerial.PORT_A);
        if (!ok) {
            opened.releaseInterface(usbInterface);
            opened.close();
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, "the USB-serial chip did not take its settings");
            return;
        }
        connection = opened;
        claimed = usbInterface;
        out = bulkOut;
        openDeviceName = device.getDeviceName();
        ContextCompat.registerReceiver(
                context,
                detachReceiver,
                new IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED),
                ContextCompat.RECEIVER_NOT_EXPORTED);
        startReader(opened, bulkIn);
        Log.i(TAG, "board open: " + device.getDeviceName());
        setState(ConnectionState.CONNECTED);
    }

    private static boolean control(UsbDeviceConnection c, int request, int value, int index) {
        int result =
                c.controlTransfer(
                        FtdiSerial.REQUEST_TYPE_OUT, request, value, index, null, 0, TIMEOUT_MS);
        if (result < 0) {
            Log.w(TAG, "control request " + request + " failed");
            return false;
        }
        Log.i(
                TAG,
                String.format(
                        java.util.Locale.ROOT,
                        "control %d value 0x%04x index %d ok",
                        request,
                        value,
                        index));
        return true;
    }

    private void startReader(UsbDeviceConnection c, UsbEndpoint endpoint) {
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
                                byte[] data = FtdiSerial.payload(buffer, n, packet);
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
            if (claimed != null) {
                connection.releaseInterface(claimed);
            }
            connection.close();
        }
        connection = null;
        claimed = null;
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
