/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import com.fazecast.jSerialComm.SerialPort;
import de.schliweb.moveapiece.board.DgtGameBridge;
import de.schliweb.moveapiece.board.FtdiSerial;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A DGT e-Board on a serial port of the computer (USB, or classic Bluetooth once paired) as a
 * {@link PegasusTransport}, through jSerialComm: the "scan" lists the ports that may be a board
 * ({@link DgtSerialPorts}), {@code connect} takes a port's system path, opens it at 9600 baud 8N1
 * and reads in a thread of its own. Bytes go to the listener under {@link DgtGameBridge#SERIAL};
 * the bridge moves them to its own thread.
 */
public final class DesktopDgtSerialTransport implements PegasusTransport {

    private static final Logger LOG = Logger.getLogger(DesktopDgtSerialTransport.class.getName());
    private static final int READ_TIMEOUT_MS = 200;

    /** A port that may be a board: what to list it as, where it is, and which link it is. */
    public record Candidate(DiscoveredDevice device, BoardType type) {}

    private volatile TransportListener listener;
    private volatile ConnectionState state = ConnectionState.DISCONNECTED;
    private SerialPort port;
    private Thread worker;

    /** The serial ports that may be a DGT e-Board, known chips and named boards first. */
    public static List<Candidate> candidates() {
        List<Candidate> found = new ArrayList<>();
        SerialPort[] ports;
        try {
            ports = SerialPort.getCommPorts();
        } catch (RuntimeException | LinkageError e) {
            LOG.log(Level.WARNING, "serial ports could not be listed", e);
            return found;
        }
        for (SerialPort p : ports) {
            BoardType type =
                    DgtSerialPorts.classify(
                            p.getSystemPortPath(),
                            p.getPortDescription(),
                            p.getVendorID(),
                            p.getProductID());
            LOG.log(
                    Level.FINE,
                    "serial port {0} ({1}, {2}:{3}): {4}",
                    new Object[] {
                        p.getSystemPortPath(),
                        p.getPortDescription(),
                        Integer.toHexString(p.getVendorID()),
                        Integer.toHexString(p.getProductID()),
                        type
                    });
            if (type != null) {
                found.add(
                        new Candidate(
                                new DiscoveredDevice(
                                        DgtSerialPorts.label(type, p.getSystemPortName()),
                                        p.getSystemPortPath(),
                                        0,
                                        null),
                                type));
            }
        }
        return found;
    }

    @Override
    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    @Override
    public void startScan(ScanListener scanListener, long timeoutMs) {
        for (Candidate c : candidates()) {
            scanListener.onDeviceFound(c.device());
        }
        scanListener.onScanFinished();
    }

    @Override
    public void stopScan() {}

    @Override
    public synchronized void connect(String path) {
        if (state != ConnectionState.DISCONNECTED) {
            return;
        }
        setState(ConnectionState.CONNECTING);
        LOG.log(Level.INFO, "opening serial port {0}", path);
        Thread thread = new Thread(() -> run(path), "dgt-serial-link");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    /** Opens the port (which may take a while for a Bluetooth link) and reads until it ends. */
    private void run(String path) {
        SerialPort opened;
        try {
            opened = SerialPort.getCommPort(path);
            opened.setComPortParameters(
                    FtdiSerial.DGT_BAUD, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            opened.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
            opened.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, READ_TIMEOUT_MS, 0);
        } catch (RuntimeException | LinkageError e) {
            failConnect("serial port unusable: " + e);
            return;
        }
        if (!opened.openPort()) {
            failConnect("could not open " + path + " (error " + opened.getLastErrorCode() + ")");
            return;
        }
        opened.setDTR();
        opened.setRTS();
        synchronized (this) {
            if (state != ConnectionState.CONNECTING || Thread.currentThread() != worker) {
                opened.closePort(); // disconnected meanwhile
                return;
            }
            port = opened;
            LOG.log(Level.INFO, "serial port open: {0}", path);
            setState(ConnectionState.CONNECTED);
        }
        byte[] buffer = new byte[256];
        while (!Thread.currentThread().isInterrupted()) {
            int n = opened.readBytes(buffer, buffer.length);
            if (n < 0) {
                break; // the port went away (unplugged, link lost)
            }
            TransportListener l = listener;
            if (n > 0 && l != null) {
                l.onDataReceived(DgtGameBridge.SERIAL, Arrays.copyOf(buffer, n));
            }
        }
        synchronized (this) {
            // A disconnect closed the port on purpose; anything else is a lost board.
            if (port == opened) {
                close();
                setState(ConnectionState.DISCONNECTED);
                error(TransportError.DISCONNECTED_UNEXPECTEDLY, "the serial port went away");
            }
        }
    }

    private synchronized void failConnect(String detail) {
        // Only this attempt's own failure: one cancelled meanwhile must not end a newer one.
        if (state == ConnectionState.CONNECTING && Thread.currentThread() == worker) {
            worker = null;
            setState(ConnectionState.DISCONNECTED);
            error(TransportError.CONNECT_FAILED, detail);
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
        SerialPort open = port;
        port = null;
        if (open != null) {
            open.closePort(); // ends a waiting read
        }
        if (thread != null && thread != Thread.currentThread()) {
            thread.interrupt();
        }
    }

    @Override
    public void write(byte[] data) {
        SerialPort p;
        synchronized (this) {
            p = port;
        }
        if (p == null) {
            return;
        }
        int written = p.writeBytes(data, data.length);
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
        LOG.log(Level.WARNING, "{0}: {1}", new Object[] {error, detail});
        TransportListener l = listener;
        if (l != null) {
            l.onError(error, detail);
        }
    }
}
