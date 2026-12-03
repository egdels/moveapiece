/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class MoveTableTest {

    @Test
    public void emptyMovetextHasNoRows() {
        assertTrue(MoveTable.rows("").isEmpty());
    }

    @Test
    public void pairsWhiteAndBlackPerMoveNumber() {
        List<MoveTable.Row> rows = MoveTable.rows("1. e4 e5 2. Nf3 Nc6 3. Bb5");

        assertEquals(
                List.of(
                        new MoveTable.Row(1, "e4", "e5", 1, 2),
                        new MoveTable.Row(2, "Nf3", "Nc6", 3, 4),
                        new MoveTable.Row(3, "Bb5", null, 5, 0)),
                rows);
    }

    @Test
    public void gameOpenedByBlackLeavesWhiteEmptyInTheFirstRow() {
        List<MoveTable.Row> rows = MoveTable.rows("4... c6 5. Nf3 d6");

        assertEquals(
                List.of(
                        new MoveTable.Row(4, null, "c6", 0, 1),
                        new MoveTable.Row(5, "Nf3", "d6", 2, 3)),
                rows);
    }
}
