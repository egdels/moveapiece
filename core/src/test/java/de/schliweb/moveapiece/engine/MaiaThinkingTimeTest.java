/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;
import org.junit.Test;

public class MaiaThinkingTimeTest {

    private static final long MINUTE = 60_000;

    /** The middle of many draws, in milliseconds. */
    private static double usual(double top, int ply, long gameMs, long leftMs, boolean onBoard) {
        Random random = new Random(1);
        long[] times = new long[2001];
        for (int i = 0; i < times.length; i++) {
            times[i] = MaiaThinkingTime.millis(top, ply, gameMs, leftMs, onBoard, random);
        }
        java.util.Arrays.sort(times);
        return times[1000];
    }

    @Test
    public void hardMovesTakeLongerThanClearOnes() {
        assertEquals(2400, usual(0.95, 40, 10 * MINUTE, 6 * MINUTE, false), 200);
        assertEquals(5200, usual(0.6, 40, 10 * MINUTE, 6 * MINUTE, false), 400);
        assertEquals(8400, usual(0.2, 40, 10 * MINUTE, 6 * MINUTE, false), 600);
    }

    @Test
    public void aShortGameIsFasterButALongOneNotSlower() {
        assertEquals(2600, usual(0.6, 40, 5 * MINUTE, 3 * MINUTE, false), 300);
        assertEquals(
                usual(0.6, 40, 10 * MINUTE, 9 * MINUTE, false),
                usual(0.6, 40, 30 * MINUTE, 25 * MINUTE, false),
                0.0);
    }

    @Test
    public void theFirstMovesComeQuickly() {
        assertTrue(usual(0.4, 1, 10 * MINUTE, 10 * MINUTE, false) < 1200);
    }

    @Test
    public void neverQuickerThanAGlanceNorLongerThanAWait() {
        Random random = new Random(2);
        for (int i = 0; i < 10_000; i++) {
            long time =
                    MaiaThinkingTime.millis(
                            random.nextDouble(), 60, 30 * MINUTE, 20 * MINUTE, false, random);
            assertTrue("" + time, time >= 600 && time <= 15_000);
        }
    }

    @Test
    public void onABoardTheTimeToMakeTheMoveIsTakenOff() {
        assertEquals(0, usual(0.95, 40, 10 * MINUTE, 6 * MINUTE, true), 0.0);
        assertEquals(5400, usual(0.2, 40, 10 * MINUTE, 6 * MINUTE, true), 600);
    }

    /** Even a very long game of hard moves is not lost on time by thinking. */
    @Test
    public void speedsUpAsTheTimeRunsOut() {
        Random random = new Random(3);
        long left = 5 * MINUTE;
        for (int move = 0; move < 120; move++) {
            long time = MaiaThinkingTime.millis(0.1, 2 * move, 5 * MINUTE, left, false, random);
            assertTrue(time <= left / 20);
            left -= time;
        }
        assertTrue("" + left, left > 1000);
        assertEquals(0, MaiaThinkingTime.millis(0.5, 40, MINUTE, 0, false, random));
        assertEquals(0, MaiaThinkingTime.millis(0.5, 40, MINUTE, -5, false, random));
    }
}
