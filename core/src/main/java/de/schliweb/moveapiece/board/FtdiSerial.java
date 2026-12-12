/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import java.io.ByteArrayOutputStream;

/**
 * What it takes to speak to the FTDI USB-serial chip in a DGT e-Board, without a driver of the
 * operating system: the vendor requests that set the line up, and the two status bytes that begin
 * every packet the chip sends. Only the parts the e-Board needs (one port, 9600 baud, 8N1, no flow
 * control); the values are the chip's publicly documented ones, as in the Linux ftdi_sio driver.
 * Platform-independent so that it can be tested; the Android transport sends what it says.
 */
public final class FtdiSerial {

    /** FTDI's USB vendor id. */
    public static final int VENDOR_ID = 0x0403;

    /** The FT232R/FT232BM single-port chip, the one DGT puts into its USB boards. */
    public static final int PRODUCT_ID_FT232 = 0x6001;

    /** The FT-X series (FT230X, FT231X), with the same baud rate generator as the FT232R. */
    public static final int PRODUCT_ID_FT_X = 0x6015;

    /** bmRequestType of every request: vendor, to the device. */
    public static final int REQUEST_TYPE_OUT = 0x40;

    public static final int SIO_RESET = 0;
    public static final int SIO_MODEM_CTRL = 1;
    public static final int SIO_SET_FLOW_CTRL = 2;
    public static final int SIO_SET_BAUD_RATE = 3;
    public static final int SIO_SET_DATA = 4;
    public static final int SIO_SET_LATENCY_TIMER = 9;

    /** wValue of SIO_RESET: purge nothing, reset the port. */
    public static final int RESET_SIO = 0;

    /** wValue of SIO_MODEM_CTRL: DTR and RTS on (the mask bits in the high byte say which). */
    public static final int MODEM_DTR_RTS_ON = 0x0303;

    /** wValue of SIO_SET_DATA: 8 data bits, no parity, one stop bit. */
    public static final int DATA_8N1 = 0x0008;

    /** wValue of SIO_SET_FLOW_CTRL with wIndex's high byte 0: none. */
    public static final int FLOW_NONE = 0;

    /** Milliseconds the chip waits before it sends a packet that is not full. */
    public static final int LATENCY_MS = 16;

    /** wIndex for the requests of a single-port chip: port A. */
    public static final int PORT_A = 1;

    /** The DGT boards' line speed. */
    public static final int DGT_BAUD = 9600;

    /** The status bytes at the head of every packet from the chip. */
    public static final int STATUS_BYTES = 2;

    private FtdiSerial() {}

    /**
     * wValue and wIndex of SIO_SET_BAUD_RATE for {@code baud} on a chip with the 3 MHz base clock
     * (FT232BM/R): the divisor 3,000,000 / baud in eighths, the fraction encoded in the top bits.
     * 9600 baud gives {@code 0x4138, 0}.
     */
    public static int[] baudRateValueAndIndex(int baud) {
        if (baud <= 0) {
            throw new IllegalArgumentException("baud must be positive: " + baud);
        }
        // Divisor in eighths, rounded to the nearest.
        int eighths = (int) ((3_000_000L * 8 + baud / 2) / baud);
        int whole = eighths >> 3;
        int fraction = eighths & 7;
        // The chip's codes for 0, 1/8, ..., 7/8.
        int[] fractionCode = {0, 3, 2, 4, 1, 5, 6, 7};
        int encoded = whole | (fractionCode[fraction] << 14);
        // Two special cases of the chip.
        if (eighths == 8) {
            encoded = 0; // 3 Mbaud
        } else if (eighths == 12) {
            encoded = 1; // 2 Mbaud
        }
        return new int[] {encoded & 0xFFFF, (encoded >> 16) & 0xFFFF};
    }

    /**
     * The serial bytes of a bulk read of {@code length} bytes: the chip starts every packet of
     * {@code packetSize} bytes with two status bytes, which are dropped.
     */
    public static byte[] payload(byte[] read, int length, int packetSize) {
        if (packetSize <= STATUS_BYTES) {
            throw new IllegalArgumentException("packet size too small: " + packetSize);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(length);
        for (int start = 0; start < length; start += packetSize) {
            int end = Math.min(start + packetSize, length);
            int from = start + STATUS_BYTES;
            if (from < end) {
                out.write(read, from, end - from);
            }
        }
        return out.toByteArray();
    }

    /** Whether a USB device with these ids is an FTDI chip this class can set up. */
    public static boolean isSupported(int vendorId, int productId) {
        return vendorId == VENDOR_ID
                && (productId == PRODUCT_ID_FT232 || productId == PRODUCT_ID_FT_X);
    }
}
