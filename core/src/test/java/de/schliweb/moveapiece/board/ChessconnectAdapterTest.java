/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import de.schliweb.pegasus.core.transport.BleProfile;
import java.util.List;
import org.junit.Test;

public class ChessconnectAdapterTest {

    @Test
    public void knownByItsName() {
        assertTrue(ChessconnectAdapter.isAdvertisedBy("Chessconnect Adapter", null));
        assertTrue(ChessconnectAdapter.isAdvertisedBy(" chessconnect adapter\n", List.of()));
        // A name cut short in the advertisement.
        assertTrue(ChessconnectAdapter.isAdvertisedBy("Chessconnect", null));
    }

    @Test
    public void knownByItsServiceWhateverTheName() {
        List<String> service = List.of("4019BF5B-5FB6-458D-9ECC-0D07056D04BC");
        assertTrue(ChessconnectAdapter.isAdvertisedBy(null, service));
        assertTrue(ChessconnectAdapter.isAdvertisedBy("ESP32", service));
    }

    @Test
    public void otherDevicesAreNotTheAdapter() {
        assertFalse(ChessconnectAdapter.isAdvertisedBy(null, null));
        assertFalse(ChessconnectAdapter.isAdvertisedBy("Chessnut Air", List.of()));
        assertFalse(
                ChessconnectAdapter.isAdvertisedBy(
                        "DGT_PEGASUS_12345", List.of("6e400001-b5a3-f393-e0a9-e50e24dcca9e")));
    }

    @Test
    public void oneCharacteristicCarriesBothDirections() {
        BleProfile profile = ChessconnectAdapter.PROFILE;
        assertEquals(ChessconnectAdapter.SERVICE, profile.writeServiceUuid());
        assertEquals(ChessconnectAdapter.DATA_CHARACTERISTIC, profile.writeCharacteristicUuid());
        assertEquals(1, profile.subscriptions().size());
        assertEquals(
                ChessconnectAdapter.DATA_CHARACTERISTIC,
                profile.subscriptions().get(0).characteristicUuid());
        assertTrue(profile.writeTypeFromProperties());
        assertTrue(profile.misplacedCccds());
        assertEquals(100, profile.pauseMs());
    }

    @Test
    public void theOtherBoardsKeepWritingWithoutAResponse() {
        assertFalse(BleProfile.PEGASUS.writeTypeFromProperties());
        assertFalse(BleProfile.PEGASUS.misplacedCccds());
        assertEquals(0, BleProfile.PEGASUS.pauseMs());
        assertEquals(0, de.schliweb.chessnut.core.protocol.ChessnutUuids.PROFILE.pauseMs());
        assertFalse(de.schliweb.chessnut.core.protocol.ChessnutUuids.PROFILE.misplacedCccds());
        assertFalse(
                de.schliweb.chessnut.core.protocol.ChessnutUuids.PROFILE.writeTypeFromProperties());
    }
}
