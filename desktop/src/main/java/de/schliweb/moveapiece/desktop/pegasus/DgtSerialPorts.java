/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import de.schliweb.moveapiece.board.UsbSerialChip;
import de.schliweb.moveapiece.logic.BoardType;
import java.util.Locale;

/**
 * Which of the computer's serial ports may be a DGT e-Board, and on which link. On a desktop both
 * kinds of classic DGT board show up as a serial port of the operating system: one on USB through
 * its USB-serial chip's driver, one on classic Bluetooth once it is paired (macOS names the port
 * after the board, "DGT_BT_..."; Windows calls it a serial link over Bluetooth; Linux needs an
 * {@code rfcomm} binding). Kept apart from the serial library so that it can be tested.
 */
public final class DgtSerialPorts {

    private DgtSerialPorts() {}

    /**
     * The board type a serial port would be, or null for a port that is no candidate.
     *
     * @param path the port's system path ("/dev/cu.usbserial-A1", "COM3")
     * @param description the port's description as the system gives it; may be null
     * @param vendorId the USB vendor id, or -1 when the port is no USB device
     * @param productId the USB product id, or -1
     */
    public static BoardType classify(String path, String description, int vendorId, int productId) {
        String p = path == null ? "" : path;
        String lowerPath = p.toLowerCase(Locale.ROOT);
        String d = description == null ? "" : description.toLowerCase(Locale.ROOT);
        // macOS lists each port twice; the "tty." twin is for incoming calls and blocks on open.
        if (lowerPath.startsWith("/dev/tty.")) {
            return null;
        }
        if (lowerPath.contains("dgt_bt") || d.contains("dgt_bt")) {
            return BoardType.DGT_BLUETOOTH;
        }
        if (vendorId >= 0 && UsbSerialChip.of(vendorId, productId, new int[0]) != null) {
            return BoardType.DGT_USB;
        }
        // A device of the standard USB serial class, which has no ids to know it by.
        if (lowerPath.contains("usbmodem")
                || lowerPath.contains("ttyacm")
                || d.contains("usb serial device")) {
            return BoardType.DGT_USB;
        }
        // A paired Bluetooth serial device that does not say what it is.
        if (lowerPath.startsWith("/dev/rfcomm") || d.contains("serial over bluetooth")) {
            return BoardType.DGT_BLUETOOTH;
        }
        return null;
    }

    /**
     * The name a port is listed under: the board and its link, then the port so that two of them
     * can be told apart ("DGT e-Board – USB (cu.usbserial-A1)").
     */
    public static String label(BoardType type, String portName) {
        String link = type == BoardType.DGT_BLUETOOTH ? "Bluetooth" : "USB";
        return type.displayName() + " – " + link + " (" + portName + ")";
    }
}
