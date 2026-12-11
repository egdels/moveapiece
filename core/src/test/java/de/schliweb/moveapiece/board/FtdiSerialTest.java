/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FtdiSerialTest {

    @Test
    public void baudRate_isTheChipsDivisorWithItsFractionCode() {
        // The well-known values of the FT232BM/R for the usual speeds.
        assertArrayEquals(new int[] {0x4138, 0}, FtdiSerial.baudRateValueAndIndex(9600));
        assertArrayEquals(new int[] {0x0271, 0}, FtdiSerial.baudRateValueAndIndex(4800));
        assertArrayEquals(new int[] {0x001A, 0}, FtdiSerial.baudRateValueAndIndex(115200));
        assertArrayEquals(new int[] {0, 0}, FtdiSerial.baudRateValueAndIndex(3_000_000));
    }

    @Test
    public void payload_dropsTheTwoStatusBytesOfEveryPacket() {
        byte[] read = {0x01, 0x60, 1, 2, 3, 0x01, 0x60, 4, 5};
        // Packets of five bytes: two status bytes, then up to three serial bytes.
        assertArrayEquals(new byte[] {1, 2, 3, 4, 5}, FtdiSerial.payload(read, read.length, 5));
        // A read of only status bytes carries nothing.
        assertArrayEquals(new byte[0], FtdiSerial.payload(read, 2, 64));
    }

    @Test
    public void onlyFtdiChipsWithTheBoardsBaudGeneratorAreOpened() {
        assertTrue(FtdiSerial.isSupported(0x0403, 0x6001));
        assertTrue(FtdiSerial.isSupported(0x0403, 0x6015));
        assertFalse(FtdiSerial.isSupported(0x0403, 0x6014)); // FT232H: another baud generator
        assertFalse(FtdiSerial.isSupported(0x2341, 0x6001));
    }
}
