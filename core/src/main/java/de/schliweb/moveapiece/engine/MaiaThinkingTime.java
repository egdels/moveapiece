/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import java.util.random.RandomGenerator;

/**
 * How long Maia takes for a move in a game with a clock: short where players agree on the move, and
 * longer where they do not - as people do, see MAIA_PROVENANCE.md ("Thinking time"). The network
 * itself answers at once and knows nothing of clocks.
 */
public final class MaiaThinkingTime {

    /** Nobody wants to wait longer, however hard the move. */
    private static final long MAX_MS = 15_000;

    /** Quicker looks like no thought at all. */
    private static final long MIN_MS = 600;

    /** The game length the times are for; a shorter one shortens them, a longer one does not. */
    private static final double FULL_GAME_MS = 600_000;

    /** In a game of that length: the usual time for a move all agree on, and what doubt adds. */
    private static final double SURE_MS = 2_000;

    private static final double DOUBT_MS = 8_000;

    /** How far the times for equally hard moves lie apart (of their logarithm). */
    private static final double SPREAD = 0.7;

    /** Before this move of its own Maia is still in the opening, which goes faster. */
    private static final double OPENING_MOVES = 8;

    /** No move takes more than this part of the time left, so Maia speeds up as it runs out. */
    private static final int PART_OF_TIME_LEFT = 20;

    private MaiaThinkingTime() {}

    /** A ply far past the opening: no move goes faster for it. */
    static final int PAST_THE_OPENING = 1_000;

    /**
     * The ply to pass to {@link #millis} for the next move: counted from the game's start position
     * by its move number. A game set up from a position without all 32 pieces is past the opening,
     * whatever move number it was given.
     */
    public static int openingPly(String startFen, int startPly, int movesPlayed) {
        String placement = startFen == null ? "" : startFen.trim().split("\\s+")[0];
        int pieces = 0;
        for (int i = 0; i < placement.length(); i++) {
            if (Character.isLetter(placement.charAt(i))) {
                pieces++;
            }
        }
        return pieces < 32 ? PAST_THE_OPENING : startPly + movesPlayed;
    }

    /**
     * @param topProbability how likely the likeliest move is, from 0 to 1
     * @param ply the half-moves played before this one
     * @param gameMs the time each side has for the game
     * @param leftMs the time Maia has left
     * @return the time from being asked until the move, in milliseconds
     */
    public static long millis(
            double topProbability, int ply, long gameMs, long leftMs, RandomGenerator random) {
        double usual = SURE_MS + DOUBT_MS * (1 - Math.max(0, Math.min(1, topProbability)));
        usual *= Math.min(1, gameMs / FULL_GAME_MS);
        usual *= Math.min(1, (ply / 2 + 1) / OPENING_MOVES);
        double time = usual * Math.exp(SPREAD * random.nextGaussian());
        long most = Math.min(MAX_MS, Math.max(0, leftMs) / PART_OF_TIME_LEFT);
        return Math.min(most, Math.max(MIN_MS, Math.round(time)));
    }
}
