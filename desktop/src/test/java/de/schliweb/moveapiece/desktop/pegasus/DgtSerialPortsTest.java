/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import de.schliweb.moveapiece.logic.BoardType;
import org.junit.Test;

public class DgtSerialPortsTest {

    @Test
    public void knownUsbSerialChips_areUsbBoards() {
        assertEquals(
                BoardType.DGT_USB,
                DgtSerialPorts.classify("/dev/cu.usbserial-A1", "FT232R", 0x0403, 0x6001));
        assertEquals(BoardType.DGT_USB, DgtSerialPorts.classify("COM3", "CH340", 0x1a86, 0x7523));
        assertEquals(
                BoardType.DGT_USB,
                DgtSerialPorts.classify("/dev/ttyUSB0", "CP2102", 0x10c4, 0xea60));
    }

    @Test
    public void standardUsbSerialDevices_areUsbBoards() {
        assertEquals(
                BoardType.DGT_USB,
                DgtSerialPorts.classify("/dev/cu.usbmodem1101", null, 0x2341, 0x0043));
        assertEquals(BoardType.DGT_USB, DgtSerialPorts.classify("/dev/ttyACM0", "ttyACM0", -1, -1));
        assertEquals(
                BoardType.DGT_USB,
                DgtSerialPorts.classify("COM5", "USB Serial Device (COM5)", 0x1234, 0x5678));
    }

    @Test
    public void pairedDgtBoards_areBluetoothBoards() {
        assertEquals(
                BoardType.DGT_BLUETOOTH,
                DgtSerialPorts.classify("/dev/cu.DGT_BT_12345-SPPDev", "DGT_BT_12345", -1, -1));
        assertEquals(
                BoardType.DGT_BLUETOOTH,
                DgtSerialPorts.classify(
                        "COM7", "Standard Serial over Bluetooth link (COM7)", -1, -1));
        assertEquals(BoardType.DGT_BLUETOOTH, DgtSerialPorts.classify("/dev/rfcomm0", "", -1, -1));
    }

    @Test
    public void otherPorts_areNoCandidates() {
        assertNull(DgtSerialPorts.classify("/dev/cu.Bluetooth-Incoming-Port", "", -1, -1));
        assertNull(DgtSerialPorts.classify("/dev/cu.debug-console", "", -1, -1));
        assertNull(DgtSerialPorts.classify("/dev/ttyS0", "Physical Port S0", -1, -1));
        // macOS' call-in twin of a board port: only the "cu." one is listed.
        assertNull(DgtSerialPorts.classify("/dev/tty.usbserial-A1", "FT232R", 0x0403, 0x6001));
    }

    @Test
    public void label_namesTheLinkAndThePort() {
        assertEquals(
                "DGT e-Board – USB (cu.usbserial-A1)",
                DgtSerialPorts.label(BoardType.DGT_USB, "cu.usbserial-A1"));
        assertEquals(
                "DGT e-Board – Bluetooth (COM7)",
                DgtSerialPorts.label(BoardType.DGT_BLUETOOTH, "COM7"));
    }
}
