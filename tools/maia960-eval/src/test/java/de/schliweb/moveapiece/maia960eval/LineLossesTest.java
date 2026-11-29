/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import static org.junit.Assert.assertEquals;

import de.schliweb.moveapiece.maia960eval.LineLosses.End;
import de.schliweb.moveapiece.maia960eval.LineLosses.Loss;
import java.util.List;
import org.junit.Test;

public class LineLossesTest {

    @Test
    public void largest_countsAMoveSharedByLinesOnce_underTheFirstLine() {
        List<Loss> losses =
                List.of(
                        new Loss(71, "2. f2f4", "kings_gambit", "e2e4 e7e5 f2f4"),
                        new Loss(93, "5. e1g1", "kings_gambit:hanstein", "e2e4 e7e5 f2f4 x y"),
                        new Loss(71, "2. f2f4", "kings_gambit:modern", "e2e4 e7e5 f2f4"),
                        new Loss(58, "6... e7e5", "kings_indian:saemisch", "d2d4 z e7e5"));

        List<Loss> largest = LineLosses.largest(losses, 6);

        assertEquals(
                List.of("kings_gambit:hanstein", "kings_gambit", "kings_indian:saemisch"),
                largest.stream().map(Loss::lineId).toList());
    }

    @Test
    public void largest_keepsTheSameLabelInAnotherOpeningApart() {
        // "3. d2d4" in two openings is two moves.
        List<Loss> losses =
                List.of(
                        new Loss(40, "3. d2d4", "scotch", "e2e4 e7e5 g1f3 b8c6 d2d4"),
                        new Loss(30, "3. d2d4", "sicilian", "e2e4 c7c5 g1f3 d7d6 d2d4"));

        assertEquals(2, LineLosses.largest(losses, 6).size());
    }

    @Test
    public void largest_stopsAtTheLimit() {
        List<Loss> losses =
                List.of(
                        new Loss(10, "1. a", "a", "a"),
                        new Loss(30, "1. b", "b", "b"),
                        new Loss(20, "1. c", "c", "c"));

        assertEquals(
                List.of("b", "c"),
                LineLosses.largest(losses, 2).stream().map(Loss::lineId).toList());
    }

    @Test
    public void extremes_areTheTwoLowestAndTheTwoHighest() {
        List<End> ends =
                List.of(
                        new End(20, "a"),
                        new End(-165, "hanstein"),
                        new End(85, "modern"),
                        new End(-86, "kings_gambit"),
                        new End(80, "taimanov"),
                        new End(0, "b"));

        assertEquals(
                List.of("hanstein", "kings_gambit", "taimanov", "modern"),
                LineLosses.extremes(ends).stream().map(End::lineId).toList());
        assertEquals(2, LineLosses.extremes(ends.subList(0, 2)).size());
    }
}
