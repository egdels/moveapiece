/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;

/**
 * Maia on the book side of a trainer line: it leaves the line only for a move it plays often
 * enough, the line's move counts {@link MaiaLineDeviation#BOOK_WEIGHT} times, and the draw is
 * reproducible with a fixed seed.
 */
public class MaiaLineDeviationTest {

    /** Probabilities 0.5, 0.3, 0.15, 0.05 as logits. */
    private static final float[] LOGITS = logits(0.5, 0.3, 0.15, 0.05);

    @Test
    public void rareMove_isNeverPlayedUnlessItIsTheLinesMove() {
        Random random = new Random(1);
        for (int i = 0; i < 10_000; i++) {
            assertFalse(MaiaLineDeviation.choose(LOGITS, 0, random) == 3);
        }
        // As the line's move even the 5 % move comes up.
        boolean played = false;
        for (int i = 0; i < 10_000 && !played; i++) {
            played = MaiaLineDeviation.choose(LOGITS, 3, random) == 3;
        }
        assertTrue(played);
    }

    @Test
    public void linesMove_countsThreeTimes() {
        // Book 0.3 * 3 against 0.5 and 0.15.
        assertEquals(0.9 / 1.55, MaiaLineDeviation.bookProbability(LOGITS, 1), 1e-6);
        Random random = new Random(7);
        int[] counts = new int[LOGITS.length];
        int draws = 200_000;
        for (int i = 0; i < draws; i++) {
            counts[MaiaLineDeviation.choose(LOGITS, 1, random)]++;
        }
        assertEquals(0.9 / 1.55, counts[1] / (double) draws, 0.01);
        assertEquals(0.5 / 1.55, counts[0] / (double) draws, 0.01);
        assertEquals(0.15 / 1.55, counts[2] / (double) draws, 0.01);
        assertEquals(0, counts[3]);
    }

    @Test
    public void noOtherCommonMove_staysInTheLine() {
        float[] forced = logits(0.93, 0.04, 0.03);
        assertEquals(1.0, MaiaLineDeviation.bookProbability(forced, 0), 0);
        // The line's move stays in the draw however rare it is.
        float[] scattered = logits(0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.2);
        assertEquals(0.24 / 0.44, MaiaLineDeviation.bookProbability(scattered, 0), 1e-6);
        Random random = new Random(3);
        for (int i = 0; i < 1000; i++) {
            assertEquals(0, MaiaLineDeviation.choose(forced, 0, random));
        }
    }

    @Test
    public void linesMoveNotLegal_givesTheTopMove() {
        assertEquals(0, MaiaLineDeviation.choose(LOGITS, -1, new Random(5)));
    }

    @Test
    public void fixedSeed_choosesTheSameMoves() {
        Random a = new Random(42);
        Random b = new Random(42);
        for (int i = 0; i < 100; i++) {
            assertEquals(
                    MaiaLineDeviation.choose(LOGITS, 2, a), MaiaLineDeviation.choose(LOGITS, 2, b));
        }
    }

    private static float[] logits(double... probabilities) {
        float[] logits = new float[probabilities.length];
        for (int i = 0; i < logits.length; i++) {
            logits[i] = (float) Math.log(probabilities[i]);
        }
        return logits;
    }
}
