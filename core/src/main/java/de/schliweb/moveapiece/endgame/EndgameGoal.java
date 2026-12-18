/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

/** What the trainee has to do in an endgame. */
public enum EndgameGoal {
    /**
     * Checkmate the lone king. Nothing less counts: the opponent has only the king at the start.
     */
    MATE,
    /**
     * Win: checkmate, or leave the opponent with the bare king while keeping a queen or a rook;
     * from there the mate is a basic endgame of its own.
     */
    WIN,
    /**
     * Hold the draw: a draw by the rules, or {@link Endgame#HOLD_MOVES} own moves without losing.
     */
    HOLD
}
