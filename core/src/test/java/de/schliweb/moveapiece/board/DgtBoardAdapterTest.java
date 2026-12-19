/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertEquals;

import de.schliweb.moveapiece.logic.BoardType;
import org.junit.Test;

public class DgtBoardAdapterTest {

    @Test
    public void aBoardOnUsb_byDefault() {
        assertEquals(BoardType.DGT_USB, new DgtBoardAdapter(null).type());
    }

    @Test
    public void aBoardOnClassicBluetooth_saysSo() {
        assertEquals(
                BoardType.DGT_BLUETOOTH, new DgtBoardAdapter(null, BoardType.DGT_BLUETOOTH).type());
    }

    @Test
    public void aBoardBehindABluetoothLeAdapter_saysSo() {
        assertEquals(BoardType.DGT_BLE, new DgtBoardAdapter(null, BoardType.DGT_BLE).type());
    }

    @Test(expected = IllegalArgumentException.class)
    public void notForTheOtherBoards() {
        new DgtBoardAdapter(null, BoardType.PEGASUS);
    }
}
