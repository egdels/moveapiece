/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

/** How bad a move was, graded by the centipawns it lost against the engine's evaluation. */
public enum MoveQuality {
    INACCURACY(50),
    MISTAKE(150),
    BLUNDER(300);

    private final int minCpLoss;

    MoveQuality(int minCpLoss) {
        this.minCpLoss = minCpLoss;
    }

    /** The grade for a centipawn loss, or {@code null} if it is not notable enough to flag. */
    public static MoveQuality of(int cpLoss) {
        if (cpLoss >= BLUNDER.minCpLoss) {
            return BLUNDER;
        }
        if (cpLoss >= MISTAKE.minCpLoss) {
            return MISTAKE;
        }
        if (cpLoss >= INACCURACY.minCpLoss) {
            return INACCURACY;
        }
        return null;
    }

    /**
     * The largest score, in centipawns either way, a move's loss is computed from: ten pawns. A
     * position that is won (or lost) by more, a forced mate included, counts as exactly that much,
     * so that a mate score ({@link #mateToCp}, about 100000) never turns into a loss of hundreds of
     * pawns, and a move that keeps a won position won - a slower mate, a missed mate that still
     * leaves a decisive advantage - loses nothing.
     */
    public static final int EVAL_CAP_CP = 1000;

    /** {@code cp} limited to {@link #EVAL_CAP_CP} either way. */
    public static int clampEval(int cp) {
        return Math.max(-EVAL_CAP_CP, Math.min(EVAL_CAP_CP, cp));
    }

    /**
     * The centipawns a move lost: the score before it, for the side that made it, minus the score
     * after it for that side - {@code opponentAfter} is the next position's score for the opponent,
     * who is to move there, so it is added. Both are first limited to {@link #EVAL_CAP_CP}; never
     * negative, and never more than that cap itself: a move that turns a won game (a mate included)
     * into a lost one loses the game, not twice the decisive ten pawns.
     */
    public static int cpLoss(int moverBefore, int opponentAfter) {
        return Math.min(
                EVAL_CAP_CP, Math.max(0, clampEval(moverBefore) + clampEval(opponentAfter)));
    }

    /**
     * Converts a "mate in N" score to a centipawn-scale value that still dominates normal evals.
     */
    public static int mateToCp(int mateIn) {
        int magnitude = 100000 - Math.min(Math.abs(mateIn), 100) * 100;
        return mateIn >= 0 ? magnitude : -magnitude;
    }
}
