/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import org.junit.Test;

public class MultiPvCandidatesTest {

    private final MultiPvCandidates candidates = new MultiPvCandidates(3);

    @Test
    public void capture_keepsTheLatestLinePerRank_whileNoRoundIsWhole() {
        candidates.capture("info depth 10 multipv 1 score cp 35 nodes 1 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 2 score cp 20 nodes 1 pv d2d4 d7d5");

        assertEquals("e2e4", candidates.move(0));
        assertEquals(35, candidates.cp(0));
        assertEquals("d2d4", candidates.move(1));
        assertEquals(20, candidates.cp(1));
        assertNull(candidates.move(2));
    }

    @Test
    public void capture_handsOutOnlyAWholeRoundOfOneDepth() {
        candidates.capture("info depth 10 multipv 1 score cp 35 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 2 score cp 20 pv d2d4 d7d5");
        candidates.capture("info depth 10 multipv 3 score cp 10 pv c2c4 e7e5");
        // Stopped in the middle of depth 11: rank 1 searched again, the others from depth 10.
        candidates.capture("info depth 11 multipv 1 score cp 15 pv g1f3 d7d5");
        candidates.capture("info depth 10 multipv 2 score cp 35 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 3 score cp 20 pv d2d4 d7d5");

        assertEquals(
                List.of(
                        new MoveCandidate("e2e4", 35),
                        new MoveCandidate("d2d4", 20),
                        new MoveCandidate("c2c4", 10)),
                candidates.candidates());
    }

    @Test
    public void capture_takesTheNextRoundOnceItIsWhole() {
        candidates.capture("info depth 10 multipv 1 score cp 35 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 2 score cp 20 pv d2d4 d7d5");
        candidates.capture("info depth 10 multipv 3 score cp 10 pv c2c4 e7e5");
        candidates.capture("info depth 11 multipv 1 score cp 30 pv d2d4 d7d5");
        candidates.capture("info depth 11 multipv 2 score cp 28 pv e2e4 e7e5");

        assertEquals("e2e4", candidates.move(0)); // depth 11 is not whole yet

        candidates.capture("info depth 11 multipv 3 score cp 5 pv g1f3 d7d5");

        assertEquals("d2d4", candidates.move(0));
        assertEquals("g1f3", candidates.move(2));
    }

    @Test
    public void capture_leavesBoundScoresOutOfARound() {
        candidates.capture("info depth 10 multipv 1 score cp 35 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 2 score cp 20 pv d2d4 d7d5");
        candidates.capture("info depth 10 multipv 3 score cp 10 pv c2c4 e7e5");
        candidates.capture("info depth 11 multipv 1 score cp 90 lowerbound pv g1f3 d7d5");
        candidates.capture("info depth 11 multipv 2 score cp 20 pv d2d4 d7d5");
        candidates.capture("info depth 11 multipv 3 score cp 10 pv c2c4 e7e5");

        assertEquals("e2e4", candidates.move(0));
    }

    @Test
    public void capture_acceptsShorterRoundsWhenThePositionHasFewerMoves() {
        candidates.capture("info depth 10 multipv 1 score cp 35 pv e2e4 e7e5");
        candidates.capture("info depth 10 multipv 2 score cp 20 pv d2d4 d7d5");
        candidates.capture("info depth 11 multipv 1 score cp 30 pv d2d4 d7d5");
        candidates.capture("info depth 11 multipv 2 score cp 28 pv e2e4 e7e5");

        assertEquals("d2d4", candidates.move(0));
        assertEquals("e2e4", candidates.move(1));
    }

    @Test
    public void capture_turnsAMateScoreIntoCentipawns() {
        candidates.capture("info depth 12 multipv 1 score mate 2 nodes 1 pv d1h5 g6h5");

        assertEquals("d1h5", candidates.move(0));
        assertEquals(MoveQuality.mateToCp(2), candidates.cp(0));
    }

    @Test
    public void capture_takesALineWithoutRankAsTheOnlyOne() {
        candidates.capture("info depth 10 score cp 35 pv e2e4");

        assertEquals("e2e4", candidates.move(0));
        assertEquals(35, candidates.cp(0));
        assertEquals(List.of(new MoveCandidate("e2e4", 35)), candidates.candidates());
    }

    @Test
    public void candidates_listsReportedLinesBestFirst() {
        candidates.capture("info depth 10 multipv 3 score cp -10 pv g1f3");
        candidates.capture("info depth 10 multipv 1 score cp 30 pv e2e4");

        assertEquals(
                List.of(new MoveCandidate("e2e4", 30), new MoveCandidate("g1f3", -10)),
                candidates.candidates());
        candidates.clear();
        assertEquals(List.of(), candidates.candidates());
    }

    @Test
    public void capture_skipsLinesWithoutMoveOrScoreAndRanksOutOfRange() {
        candidates.capture("info depth 10 multipv 1 score cp 35");
        candidates.capture("info depth 10 multipv 1 pv e2e4");
        candidates.capture("info depth 10 multipv 4 score cp 35 pv e2e4");
        candidates.capture("info string hello");

        assertNull(candidates.move(0));
        assertNull(candidates.move(1));
        assertNull(candidates.move(2));
    }

    @Test
    public void clear_forgetsEveryLine() {
        candidates.capture("info depth 10 multipv 1 score cp 35 pv e2e4");

        candidates.clear();

        assertNull(candidates.move(0));
        assertEquals(3, candidates.lines());
    }
}
