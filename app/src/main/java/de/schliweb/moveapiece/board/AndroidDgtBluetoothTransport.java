/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.util.Log;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * A DGT e-Board on classic Bluetooth (a serial port profile link, "RFCOMM") as a {@link
 * PegasusTransport}: the same serial bytes as on USB, so {@link DgtGameBridge} reads them
 * unchanged. The board is paired once in the system's Bluetooth settings; the "scan" lists the
 * paired DGT boards, {@code connect} takes the board's address and reads in a thread of its own.
 * Bytes go to the listener under {@link DgtGameBridge#SERIAL}.
 *
 * <p>The caller holds the Bluetooth permissions (BLUETOOTH_CONNECT from Android 12 on).
 */
@SuppressLint("MissingPermission") // checked by the caller before any board is connected
public final class AndroidDgtBluetoothTransport implements PegasusTransport {

    private static final String TAG = "DgtBtTransport";

    /** The serial port profile's well-known service id. */
    private static final UUID SERIAL_PORT = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    /** DGT names its Bluetooth e-Boards "DGT_BT_" and the serial number. */
    private static final String NAME_PREFIX = "DGT_BT";

    private final BluetoothAdapter adapter;

    private volatile TransportListener listener;
    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private BluetoothSocket socket;
    private OutputStream output;
    private Thread worker;

    public AndroidDgtBluetoothTransport(Context context) {
        BluetoothManager manager =
                context.getApplicationContext().getSystemService(BluetoothManager.class);
        this.adapter = manager == null ? null : manager.getAdapter();
    }

    /** Whether a paired device is a DGT e-Board on classic Bluetooth, going by its name. */
    public static boolean isDgtBoard(String name) {
        return name != null && name.toUpperCase(Locale.ROOT).startsWith(NAME_PREFIX);
    }

    /** The paired DGT Bluetooth e-Boards; empty without Bluetooth or its permission. */
    public static List<BluetoothDevice> pairedBoards(Context context) {
        List<BluetoothDevice> boards = new ArrayList<>();
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            return boards;
        }
        try {
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                if (isDgtBoard(device.getName())) {
                    boards.add(device);
                }
            }
        } catch (SecurityException e) {
            Log.w(TAG, "no permission to list paired devices", e);
        }
        return boards;
    }

    /**
     * Every paired device, one per line (name, address, class), for a tester's log: a board named
     * otherwise than expected shows up here.
     */
    public static String describePairedDevices(Context context) {
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null) {
            return "no Bluetooth\n";
        }
        if (!adapter.isEnabled()) {
            return "Bluetooth off\n";
        }
        StringBuilder text = new StringBuilder();
        try {
            for (BluetoothDevice device : adapter.getBondedDevices()) {
                text.append(device.getName())
                        .append(", ")
                        .append(device.getAddress())
                        .append(", class ")
                        .append(
                                device.getBluetoothClass() == null
                                        ? "?"
                                        : Integer.toHexString(
                                                device.getBluetoothClass().getDeviceClass()))
                        .append(isDgtBoard(device.getName()) ? " (DGT e-Board)" : "")
                        .append('\n');
            }
        } catch (SecurityException e) {
            return "no permission to list paired devices\n";
        }
        return text.length() == 0 ? "no paired device\n" : text.toString();
    }

    @Override
    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    @Override
    public void startScan(ScanListener scanListener, long timeoutMs) {
        if (adapter != null && adapter.isEnabled()) {
            try {
                for (BluetoothDevice device : adapter.getBondedDevices()) {
                    if (isDgtBoard(device.getName())) {
                        scanListener.onDeviceFound(
                                new DiscoveredDevice(
                                        device.getName(), device.getAddress(), 0, null));
                    }
                }
            } catch (SecurityException e) {
                Log.w(TAG, "no permission to list paired devices", e);
            }
        }
        scanListener.onScanFinished();
    }

    @Override
    public void stopScan() {}

    @Override
    public synchronized void connect(String address) {
        if (state != ConnectionState.DISCONNECTED) {
            return;
        }
        if (adapter == null || !adapter.isEnabled()) {
            error(TransportError.BLUETOOTH_DISABLED, "Bluetooth is off");
            return;
        }
        BluetoothDevice device;
        try {
            device = adapter.getRemoteDevice(address);
        } catch (IllegalArgumentException e) {
            error(TransportError.CONNECT_FAILED, "no Bluetooth address " + address);
            return;
        }
        setState(ConnectionState.CONNECTING);
        Log.i(TAG, "connecting: " + device.getName() + ", " + address);
        Thread thread = new Thread(() -> run(device), "dgt-bt-link");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    /** Opens the link (blocking) and then reads until it ends or is closed. */
    private void run(BluetoothDevice device) {
        BluetoothSocket opened;
        try {
            opened = open(device);
        } catch (IOException | SecurityException e) {
            Log.w(TAG, "could not connect", e);
            synchronized (this) {
                if (state == ConnectionState.CONNECTING) {
                    setState(ConnectionState.DISCONNECTED);
                    error(TransportError.CONNECT_FAILED, String.valueOf(e.getMessage()));
                }
            }
            return;
        }
        InputStream input;
        synchronized (this) {
            if (state != ConnectionState.CONNECTING || Thread.currentThread() != worker) {
                closeQuietly(opened); // disconnected meanwhile
                return;
            }
            try {
                input = opened.getInputStream();
                output = opened.getOutputStream();
            } catch (IOException e) {
                closeQuietly(opened);
                setState(ConnectionState.DISCONNECTED);
                error(TransportError.CONNECT_FAILED, String.valueOf(e.getMessage()));
                return;
            }
            socket = opened;
            Log.i(TAG, "board open: " + device.getAddress());
            setState(ConnectionState.CONNECTED);
        }
        byte[] buffer = new byte[256];
        try {
            while (!Thread.currentThread().isInterrupted()) {
                int n = input.read(buffer);
                if (n < 0) {
                    break;
                }
                TransportListener l = listener;
                if (n > 0 && l != null) {
                    l.onDataReceived(DgtGameBridge.SERIAL, Arrays.copyOf(buffer, n));
                }
            }
        } catch (IOException e) {
            Log.i(TAG, "link ended: " + e.getMessage());
        }
        synchronized (this) {
            // A disconnect closed the socket on purpose; anything else is a lost board.
            if (socket == opened) {
                close();
                setState(ConnectionState.DISCONNECTED);
                error(TransportError.DISCONNECTED_UNEXPECTEDLY, "the board's link ended");
            }
        }
    }

    /**
     * The serial link: the regular way first, then the insecure one some older boards and phones
     * need, then the classic channel 1 that works where the service record cannot be read.
     */
    private BluetoothSocket open(BluetoothDevice device) throws IOException {
        adapter.cancelDiscovery(); // a running discovery slows a connect down badly
        IOException last;
        try {
            return connected(device.createRfcommSocketToServiceRecord(SERIAL_PORT));
        } catch (IOException e) {
            Log.i(TAG, "secure link failed: " + e.getMessage());
            last = e;
        }
        try {
            return connected(device.createInsecureRfcommSocketToServiceRecord(SERIAL_PORT));
        } catch (IOException e) {
            Log.i(TAG, "insecure link failed: " + e.getMessage());
            last = e;
        }
        try {
            BluetoothSocket channelOne =
                    (BluetoothSocket)
                            device.getClass()
                                    .getMethod("createRfcommSocket", int.class)
                                    .invoke(device, 1);
            return connected(channelOne);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.i(TAG, "channel 1 link failed: " + e);
        } catch (IOException e) {
            Log.i(TAG, "channel 1 link failed: " + e.getMessage());
            last = e;
        }
        throw last;
    }

    private static BluetoothSocket connected(BluetoothSocket candidate) throws IOException {
        if (candidate == null) {
            throw new IOException("no socket");
        }
        try {
            candidate.connect();
            return candidate;
        } catch (IOException e) {
            closeQuietly(candidate);
            throw e;
        }
    }

    @Override
    public synchronized void disconnect() {
        if (state == ConnectionState.DISCONNECTED) {
            return;
        }
        close();
        setState(ConnectionState.DISCONNECTED);
    }

    private synchronized void close() {
        Thread thread = worker;
        worker = null;
        BluetoothSocket open = socket;
        socket = null;
        output = null;
        if (open != null) {
            closeQuietly(open); // ends a blocking read
        }
        if (thread != null && thread != Thread.currentThread()) {
            thread.interrupt();
        }
    }

    private static void closeQuietly(BluetoothSocket s) {
        try {
            s.close();
        } catch (IOException ignored) {
            // nothing to do
        }
    }

    @Override
    public void write(byte[] data) {
        OutputStream out;
        synchronized (this) {
            out = output;
        }
        if (out == null) {
            return;
        }
        try {
            out.write(data);
            out.flush();
        } catch (IOException e) {
            error(TransportError.WRITE_FAILED, String.valueOf(e.getMessage()));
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
