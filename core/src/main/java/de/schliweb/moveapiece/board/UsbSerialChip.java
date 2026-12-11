/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import java.util.ArrayList;
import java.util.List;

/**
 * The USB-serial chips a DGT e-Board may carry, and what it takes to set each up for the board's
 * line (9600 baud, 8N1, no flow control) without a driver of the operating system. DGT's boards of
 * 2016 carry an FTDI FT232R; newer ones may carry another chip or speak the standard USB serial
 * class (CDC-ACM) directly, so the common ones are known. The values are the chips' publicly
 * documented ones, as in the Linux drivers (ftdi_sio, cdc-acm, ch341, cp210x).
 *
 * <p>Platform-independent so that it can be tested; the Android transport sends the {@link #setup}
 * requests and reads through {@link #payload}.
 */
public enum UsbSerialChip {
    /** FTDI FT232R and FT-X: vendor requests, two status bytes at the head of every packet. */
    FTDI,
    /** The standard USB serial class: line coding and control lines by class requests. */
    CDC_ACM,
    /** WCH CH340/CH341: vendor requests. */
    CH34X,
    /** Silicon Labs CP210x: vendor requests to the interface. */
    CP210X;

    /** The USB interface class of a CDC communication interface. */
    public static final int CLASS_COMM = 0x02;

    /** The USB interface class of a CDC data interface. */
    public static final int CLASS_CDC_DATA = 0x0A;

    static final int WCH_VENDOR = 0x1A86;
    static final int SILABS_VENDOR = 0x10C4;

    /** One control transfer to the device. */
    public static final class ControlRequest {
        private final int requestType;
        private final int request;
        private final int value;
        private final int index;
        private final byte[] data;

        ControlRequest(int requestType, int request, int value, int index) {
            this(requestType, request, value, index, null);
        }

        ControlRequest(int requestType, int request, int value, int index, byte[] data) {
            this.requestType = requestType;
            this.request = request;
            this.value = value;
            this.index = index;
            this.data = data == null ? null : data.clone();
        }

        public int requestType() {
            return requestType;
        }

        public int request() {
            return request;
        }

        public int value() {
            return value;
        }

        public int index() {
            return index;
        }

        /** The bytes sent with the request, or null for none; a copy. */
        public byte[] data() {
            return data == null ? null : data.clone();
        }
    }

    /**
     * The chip of a USB device, from its ids and the classes of its interfaces; null for a device
     * that is no serial port this app can open. A device of the CDC serial class counts whatever
     * its ids: that is how a board without a chip of its own shows itself.
     */
    public static UsbSerialChip of(int vendorId, int productId, int[] interfaceClasses) {
        if (vendorId == FtdiSerial.VENDOR_ID
                && (productId == FtdiSerial.PRODUCT_ID_FT232
                        || productId == FtdiSerial.PRODUCT_ID_FT_X)) {
            return FTDI;
        }
        if (vendorId == WCH_VENDOR && (productId == 0x7523 || productId == 0x5523)) {
            return CH34X;
        }
        if (vendorId == SILABS_VENDOR && (productId == 0xEA60 || productId == 0xEA70)) {
            return CP210X;
        }
        boolean comm = false;
        boolean data = false;
        for (int c : interfaceClasses) {
            comm |= c == CLASS_COMM;
            data |= c == CLASS_CDC_DATA;
        }
        return comm && data ? CDC_ACM : null;
    }

    /**
     * The control transfers that set the line up for {@code baud}, 8N1, no flow control, with DTR
     * and RTS on. {@code controlInterface} is the number of the interface the class requests go to
     * (the communication interface of a CDC device, else the serial interface).
     */
    public List<ControlRequest> setup(int baud, int controlInterface) {
        List<ControlRequest> requests = new ArrayList<>();
        switch (this) {
            case FTDI -> {
                int[] rate = FtdiSerial.baudRateValueAndIndex(baud);
                int out = FtdiSerial.REQUEST_TYPE_OUT;
                int port = FtdiSerial.PORT_A;
                requests.add(
                        new ControlRequest(out, FtdiSerial.SIO_RESET, FtdiSerial.RESET_SIO, port));
                requests.add(
                        new ControlRequest(out, FtdiSerial.SIO_SET_BAUD_RATE, rate[0], rate[1]));
                requests.add(
                        new ControlRequest(
                                out, FtdiSerial.SIO_SET_DATA, FtdiSerial.DATA_8N1, port));
                requests.add(
                        new ControlRequest(
                                out, FtdiSerial.SIO_SET_FLOW_CTRL, FtdiSerial.FLOW_NONE, port));
                requests.add(
                        new ControlRequest(
                                out, FtdiSerial.SIO_MODEM_CTRL, FtdiSerial.MODEM_DTR_RTS_ON, port));
                requests.add(
                        new ControlRequest(
                                out,
                                FtdiSerial.SIO_SET_LATENCY_TIMER,
                                FtdiSerial.LATENCY_MS,
                                port));
            }
            case CDC_ACM -> {
                // Class requests to the communication interface.
                int out = 0x21;
                // SET_LINE_CODING: rate (4 bytes, little endian), 1 stop bit, no parity, 8 bits.
                byte[] coding = {
                    (byte) baud,
                    (byte) (baud >> 8),
                    (byte) (baud >> 16),
                    (byte) (baud >> 24),
                    0,
                    0,
                    8
                };
                requests.add(new ControlRequest(out, 0x20, 0, controlInterface, coding));
                // SET_CONTROL_LINE_STATE: DTR and RTS on.
                requests.add(new ControlRequest(out, 0x22, 0x03, controlInterface));
            }
            case CH34X -> {
                int out = 0x40;
                int[] rate = ch34xBaud(baud);
                requests.add(new ControlRequest(out, 0xA1, 0, 0)); // serial init
                requests.add(new ControlRequest(out, 0x9A, 0x1312, rate[0]));
                requests.add(new ControlRequest(out, 0x9A, 0x0F2C, rate[1]));
                // Line control: receive and send on, 8 data bits, no parity, one stop bit.
                requests.add(new ControlRequest(out, 0x9A, 0x2518, 0x00C3));
                requests.add(new ControlRequest(out, 0xA1, 0x501F, 0xD90A));
                requests.add(new ControlRequest(out, 0x9A, 0x1312, rate[0]));
                requests.add(new ControlRequest(out, 0x9A, 0x0F2C, rate[1]));
                // Modem lines, low active: DTR (bit 5) and RTS (bit 6) on.
                requests.add(new ControlRequest(out, 0xA4, ~0x60 & 0xFFFF, 0));
            }
            case CP210X -> {
                // Vendor requests to the interface.
                int out = 0x41;
                requests.add(new ControlRequest(out, 0x00, 0x0001, controlInterface)); // enable
                byte[] rate = {
                    (byte) baud, (byte) (baud >> 8), (byte) (baud >> 16), (byte) (baud >> 24)
                };
                requests.add(new ControlRequest(out, 0x1E, 0, controlInterface, rate));
                requests.add(new ControlRequest(out, 0x03, 0x0800, controlInterface)); // 8N1
                requests.add(new ControlRequest(out, 0x07, 0x0303, controlInterface)); // DTR, RTS
            }
        }
        return requests;
    }

    /**
     * The two values of the CH34x rate requests: the chip's clock divided by a prescaler and a
     * factor, the factor stored as 0x10000 minus it, as in the Linux ch341 driver. 9600 baud gives
     * {@code 0xB282, 0x000C}.
     */
    static int[] ch34xBaud(int baud) {
        if (baud <= 0) {
            throw new IllegalArgumentException("baud must be positive: " + baud);
        }
        long factor = 1_532_620_800L / baud;
        int divisor = 3;
        while (factor > 0xFFF0 && divisor > 0) {
            factor >>= 3;
            divisor--;
        }
        factor = 0x10000 - factor;
        // Bit 7: send what came in at once, without waiting for a full buffer.
        divisor |= 0x80;
        return new int[] {(int) ((factor & 0xFF00) | divisor), (int) (factor & 0xFF)};
    }

    /**
     * The serial bytes of a bulk read of {@code length} bytes in packets of {@code packetSize}: the
     * FTDI chip's status bytes dropped, the others' bytes as they are.
     */
    public byte[] payload(byte[] read, int length, int packetSize) {
        if (this == FTDI) {
            return FtdiSerial.payload(read, length, packetSize);
        }
        byte[] copy = new byte[length];
        System.arraycopy(read, 0, copy, 0, length);
        return copy;
    }
}
