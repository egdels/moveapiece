/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import de.schliweb.moveapiece.board.UsbSerialChip.ControlRequest;
import java.util.List;
import org.junit.Test;

public class UsbSerialChipTest {

    private static final int[] NONE = {};

    @Test
    public void theChipIsKnownByItsIds() {
        assertEquals(UsbSerialChip.FTDI, UsbSerialChip.of(0x0403, 0x6001, NONE));
        assertEquals(UsbSerialChip.FTDI, UsbSerialChip.of(0x0403, 0x6015, NONE));
        assertEquals(UsbSerialChip.CH34X, UsbSerialChip.of(0x1A86, 0x7523, NONE));
        assertEquals(UsbSerialChip.CH34X, UsbSerialChip.of(0x1A86, 0x5523, NONE));
        assertEquals(UsbSerialChip.CP210X, UsbSerialChip.of(0x10C4, 0xEA60, NONE));
    }

    @Test
    public void aDeviceOfTheSerialClass_countsWhateverItsIds() {
        int[] cdc = {UsbSerialChip.CLASS_COMM, UsbSerialChip.CLASS_CDC_DATA};
        assertEquals(UsbSerialChip.CDC_ACM, UsbSerialChip.of(0x1234, 0x5678, cdc));
    }

    @Test
    public void otherDevices_areNoSerialPort() {
        assertNull(UsbSerialChip.of(0x1234, 0x5678, new int[] {3})); // a keyboard
        assertNull(UsbSerialChip.of(0x1234, 0x5678, new int[] {UsbSerialChip.CLASS_COMM}));
        assertNull(UsbSerialChip.of(0x0403, 0x6014, NONE)); // FT232H
    }

    @Test
    public void ftdi_setsTheLineUpAsBefore() {
        List<ControlRequest> setup = UsbSerialChip.FTDI.setup(9600, 0);
        assertEquals(6, setup.size());
        ControlRequest rate = setup.get(1);
        assertEquals(FtdiSerial.SIO_SET_BAUD_RATE, rate.request());
        assertEquals(0x4138, rate.value());
        assertEquals(0x40, rate.requestType());
    }

    @Test
    public void cdc_setsTheLineCodingOnTheCommunicationInterface() {
        List<ControlRequest> setup = UsbSerialChip.CDC_ACM.setup(9600, 2);
        ControlRequest coding = setup.get(0);
        assertEquals(0x21, coding.requestType());
        assertEquals(0x20, coding.request());
        assertEquals(2, coding.index());
        // 9600 = 0x2580, little endian; one stop bit, no parity, eight data bits.
        assertArrayEquals(new byte[] {(byte) 0x80, 0x25, 0, 0, 0, 0, 8}, coding.data());
        ControlRequest lines = setup.get(1);
        assertEquals(0x22, lines.request());
        assertEquals(0x03, lines.value());
    }

    @Test
    public void ch34x_rate_isTheLinuxDriversValue() {
        assertArrayEquals(new int[] {0xB282, 0x0C}, UsbSerialChip.ch34xBaud(9600));
        List<ControlRequest> setup = UsbSerialChip.CH34X.setup(9600, 0);
        assertEquals(0x9A, setup.get(1).request());
        assertEquals(0x1312, setup.get(1).value());
        assertEquals(0xB282, setup.get(1).index());
        // DTR and RTS on: the low-active bits 5 and 6 cleared.
        ControlRequest lines = setup.get(setup.size() - 1);
        assertEquals(0xA4, lines.request());
        assertEquals(0xFF9F, lines.value());
    }

    @Test
    public void cp210x_enablesTheInterfaceAndSetsTheRate() {
        List<ControlRequest> setup = UsbSerialChip.CP210X.setup(9600, 0);
        assertEquals(0x41, setup.get(0).requestType());
        assertEquals(0x00, setup.get(0).request());
        assertEquals(1, setup.get(0).value());
        assertEquals(0x1E, setup.get(1).request());
        assertArrayEquals(new byte[] {(byte) 0x80, 0x25, 0, 0}, setup.get(1).data());
        assertEquals(0x0800, setup.get(2).value());
    }

    @Test
    public void onlyFtdi_dropsStatusBytes() {
        byte[] read = {0x01, 0x60, 7, 8};
        assertArrayEquals(new byte[] {7, 8}, UsbSerialChip.FTDI.payload(read, 4, 64));
        assertArrayEquals(read, UsbSerialChip.CDC_ACM.payload(read, 4, 64));
        assertArrayEquals(new byte[] {0x01, 0x60}, UsbSerialChip.CH34X.payload(read, 2, 64));
    }
}
