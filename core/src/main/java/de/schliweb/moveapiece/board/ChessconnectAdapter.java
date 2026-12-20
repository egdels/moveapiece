/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.pegasus.core.transport.BleProfile;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The Chessconnect Adapter: a small board on a DGT e-Board's USB port that passes the board's
 * serial bytes on over Bluetooth LE, unchanged and in both directions. To the app it is a DGT
 * e-Board ({@link DgtGameBridge}) whose bytes travel through one GATT characteristic.
 *
 * <p>The ids are the adapter's own, used with its author's consent, who calls them stable. The
 * layout below was read off a real adapter; a game through one has not been played yet.
 */
public final class ChessconnectAdapter {

    /** The adapter's one service. Seen only once connected: the adapter does not advertise it. */
    public static final String SERVICE = "4019bf5b-5fb6-458d-9ecc-0d07056d04bc";

    /** Written to for bytes to the board, notifies the bytes from the board. */
    public static final String DATA_CHARACTERISTIC = "4019bf5b-5fb6-458d-9ecc-0d07056d04bd";

    /** The name the adapter advertises. */
    public static final String NAME_PREFIX = "Chessconnect";

    /**
     * Transport wiring. The adapter's third characteristic carries readable log text and is left
     * alone. The data characteristic only takes acknowledged writes, unlike the other boards', so
     * the transport goes by what the characteristic offers. The adapter lists the CCCDs of both
     * characteristics under the log one, so the data characteristic seems to have none. The
     * Chessconnect app leaves at least 100 ms between two writes, so the transport does too.
     */
    public static final BleProfile PROFILE =
            new BleProfile(
                            "Chessconnect Adapter",
                            SERVICE,
                            DATA_CHARACTERISTIC,
                            Collections.singletonList(
                                    new BleProfile.Subscription(SERVICE, DATA_CHARACTERISTIC)))
                    .withWriteTypeFromProperties()
                    .withMisplacedCccds()
                    .withPauseMs(100);

    private ChessconnectAdapter() {}

    /**
     * Whether a device found by a Bluetooth LE scan is the adapter, by its advertised name or
     * service. Today's adapters advertise the name only; the service is there for one that does.
     */
    public static boolean isAdvertisedBy(String deviceName, List<String> advertisedServiceUuids) {
        if (deviceName != null
                && deviceName
                        .trim()
                        .toLowerCase(Locale.ROOT)
                        .startsWith(NAME_PREFIX.toLowerCase(Locale.ROOT))) {
            return true;
        }
        if (advertisedServiceUuids != null) {
            for (String uuid : advertisedServiceUuids) {
                if (SERVICE.equalsIgnoreCase(uuid)) {
                    return true;
                }
            }
        }
        return false;
    }
}
