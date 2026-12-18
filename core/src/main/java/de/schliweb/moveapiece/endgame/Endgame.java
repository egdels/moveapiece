/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The endgames to train, the easiest first. Every theory position and every shift allowed for it
 * was checked with Stockfish: the goal can be reached from it. That no first move reaches it alone
 * is checked by a test.
 */
public enum Endgame {
    /** King and queen against king. */
    QUEEN_MATE("kq-k", EndgameGoal.MATE),
    /** King and rook against king. */
    ROOK_MATE("kr-k", EndgameGoal.MATE),
    /** King and pawn against king, the stronger king on a key square. */
    PAWN_WIN(
            "kp-k-win",
            EndgameGoal.WIN,
            new Theory("4k3/8/4K3/8/4P3/8/8/8 w - - 0 1", -3, 2),
            new Theory("4k3/8/3K4/4P3/8/8/8/8 w - - 0 1", -3, 2),
            new Theory("8/4k3/8/4K3/8/4P3/8/8 w - - 0 1", -3, 2)),
    /** King against king and pawn, the lone king in front of the pawn. */
    PAWN_HOLD(
            "kp-k-hold",
            EndgameGoal.HOLD,
            new Theory("8/8/8/4k3/4P3/4K3/8/8 b - - 0 1", -3, 2),
            new Theory("4k3/8/8/4P3/4K3/8/8/8 b - - 0 1", -3, 2)),
    /** Queen against a knight or centre pawn on its seventh rank. */
    QUEEN_VS_PAWN_WIN(
            "kq-kp-win",
            EndgameGoal.WIN,
            new Theory("K7/6Q1/8/8/8/8/2kp4/8 w - - 0 1", 0, 0),
            new Theory("K7/6Q1/8/8/8/8/1pk5/8 w - - 0 1", 0, 0)),
    /** A rook or bishop pawn on its seventh rank against the queen. */
    QUEEN_VS_PAWN_HOLD(
            "kq-kp-hold",
            EndgameGoal.HOLD,
            new Theory("K7/8/8/8/8/3Q4/2p5/1k6 b - - 0 1", 0, 0),
            new Theory("K7/8/8/4Q3/8/8/p7/2k5 b - - 0 1", 0, 0)),
    /** The Lucena position, rook and pawn against rook: build a bridge. */
    LUCENA("lucena", EndgameGoal.WIN, new Theory("1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", 0, 3)),
    /** The Philidor position, rook against rook and pawn: the rook on the sixth rank. */
    PHILIDOR(
            "philidor",
            EndgameGoal.HOLD,
            new Theory("4k3/7R/r7/3KP3/8/8/8/8 b - - 0 1", 0, 0),
            new Theory("4k3/1R6/7r/3KP3/8/8/8/8 b - - 0 1", 0, 0),
            new Theory("3k4/7R/r7/2KP4/8/8/8/8 b - - 0 1", 0, 0),
            new Theory("2k5/7R/r7/1KP5/8/8/8/8 b - - 0 1", 0, 0)),
    /** King and two bishops against king. */
    BISHOPS_MATE("kbb-k", EndgameGoal.MATE),
    /** King, bishop and knight against king, the hardest basic mate. */
    BISHOP_KNIGHT_MATE("kbn-k", EndgameGoal.MATE);

    /** Own moves that count as holding a draw. */
    public static final int HOLD_MOVES = 30;

    /**
     * A theory position with the trainee to move, and the shifts along the files that keep its
     * meaning.
     */
    record Theory(String fen, int firstShift, int lastShift) {}

    private final String key;
    private final EndgameGoal goal;

    // Made with List.of and holding records of a text and two numbers: it never changes.
    @SuppressWarnings("ImmutableEnumChecker")
    private final List<Theory> theory;

    Endgame(String key, EndgameGoal goal, Theory... theory) {
        this.key = key;
        this.goal = goal;
        this.theory = List.of(theory);
    }

    /** The name the endgame is kept under; it does not change. */
    public String key() {
        return key;
    }

    public EndgameGoal goal() {
        return goal;
    }

    List<Theory> theory() {
        return theory;
    }

    /** The endgame kept under {@code key}, or null if there is none. */
    public static Endgame fromKey(String key) {
        for (Endgame endgame : values()) {
            if (endgame.key.equals(key)) {
                return endgame;
            }
        }
        return null;
    }

    /** A new starting position as FEN, the trainee to move, with White or Black at random. */
    public String randomFen(Random random) {
        return switch (this) {
            case QUEEN_MATE -> EndgameBoard.randomMate("Q", random);
            case ROOK_MATE -> EndgameBoard.randomMate("R", random);
            case BISHOPS_MATE -> EndgameBoard.randomMate("BB", random);
            case BISHOP_KNIGHT_MATE -> EndgameBoard.randomMate("BN", random);
            default -> EndgameBoard.fromTheory(theory, random);
        };
    }

    /**
     * The endgame to offer after {@code current} (which may be null): the first one after it that
     * is not mastered yet, going round; if all are, the one after it.
     */
    public static Endgame next(Endgame current, Set<Endgame> mastered) {
        Endgame[] all = values();
        int from = current == null ? -1 : current.ordinal();
        for (int step = 1; step <= all.length; step++) {
            Endgame candidate = all[(from + step) % all.length];
            if (!mastered.contains(candidate)) {
                return candidate;
            }
        }
        return all[(from + 1) % all.length];
    }
}
