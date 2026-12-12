/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import com.github.bhlangonijr.chesslib.Side;

/**
 * A chess clock that keeps no time itself: every call says what time it is ({@code now}, in
 * milliseconds from any fixed point). At most one side's clock runs. A side whose time runs out is
 * {@link #flagged()}, and the clock stands from then on.
 */
public final class ChessClock {

    private final TimeControl control;

    /** Milliseconds left as of {@link #since}, White's and Black's. */
    private final long[] left = new long[2];

    private Side running;

    /** The side whose time ran when the clock was paused; null once it runs again. */
    private Side paused;

    private long since;
    private Side flagged;

    public ChessClock(TimeControl control) {
        this.control = control;
        left[0] = control.minutes() * 60_000L;
        left[1] = left[0];
    }

    private static int index(Side side) {
        return side == Side.WHITE ? 0 : 1;
    }

    public TimeControl control() {
        return control;
    }

    /** The side whose time runs, or null. */
    public Side running() {
        return running;
    }

    /** The side whose time ran out, or null. */
    public Side flagged() {
        return flagged;
    }

    /** Milliseconds {@code side} has left at {@code now}, never less than none. */
    public long remaining(Side side, long now) {
        long time = left[index(side)];
        if (running == side) {
            time -= now - since;
        }
        return Math.max(0, time);
    }

    /** Brings the books up to {@code now}; a side out of time is flagged. */
    public void settle(long now) {
        if (running == null) {
            return;
        }
        long time = remaining(running, now);
        left[index(running)] = time;
        since = now;
        if (time == 0) {
            flagged = running;
            running = null;
        }
    }

    /** Lets {@code side}'s clock run, and only it. */
    public void start(Side side, long now) {
        settle(now);
        if (flagged != null) {
            return;
        }
        running = side;
        paused = null;
        since = now;
    }

    public void pause(long now) {
        settle(now);
        if (running != null) {
            paused = running;
        }
        running = null;
    }

    /** As {@link #pause}, but no side's thinking was interrupted: nobody's did run yet. */
    void stop(long now) {
        pause(now);
        paused = null;
    }

    /**
     * {@code side} has moved: its clock stops, with the increment added if it was running (or only
     * paused, as when the opponent moves while the app is not in front), and the other side's
     * starts.
     */
    public void moved(Side side, long now) {
        boolean wasRunning = running == side || (running == null && paused == side);
        settle(now);
        if (flagged != null) {
            return;
        }
        if (wasRunning) {
            left[index(side)] += control.increment() * 1000L;
        }
        running = side.flip();
        paused = null;
        since = now;
    }

    /**
     * What is written down of the clock, "10+0;600000;598000;" with the side out of time ("w" or
     * "b") at the end: it comes back standing.
     */
    public String toKey(long now) {
        String flag = flagged == null ? "" : flagged == Side.WHITE ? "w" : "b";
        return control.key()
                + ";"
                + remaining(Side.WHITE, now)
                + ";"
                + remaining(Side.BLACK, now)
                + ";"
                + flag;
    }

    /** More time than this is nothing the app ever wrote: a day. */
    private static final long MAX_KEPT = 24 * 60 * 60_000L;

    /** The clock kept as {@link #toKey}, standing; null if the key cannot be read. */
    public static ChessClock fromKey(String key) {
        if (key == null) {
            return null;
        }
        String[] parts = key.split(";", -1);
        if (parts.length != 4) {
            return null;
        }
        TimeControl control = TimeControl.fromKey(parts[0]);
        if (control == null) {
            return null;
        }
        try {
            long white = Long.parseLong(parts[1]);
            long black = Long.parseLong(parts[2]);
            if (white < 0 || black < 0 || white > MAX_KEPT || black > MAX_KEPT) {
                return null;
            }
            ChessClock clock = new ChessClock(control);
            clock.left[0] = white;
            clock.left[1] = black;
            clock.flagged =
                    switch (parts[3]) {
                        case "w" -> Side.WHITE;
                        case "b" -> Side.BLACK;
                        case "" -> null;
                        default -> throw new NumberFormatException(parts[3]);
                    };
            return clock;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
