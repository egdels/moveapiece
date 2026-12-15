/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.pegasus.core.chess.PieceColor;

/**
 * A chess clock that came with a physical board, such as a DGT3000 on a DGT e-Board. The app's own
 * clock stays the one that counts: this one shows its times next to the board, and the opponent's
 * move, so that the screen need not be looked at.
 *
 * <p>Main thread only, like the board's bridge.
 */
public interface BoardClock {

    /** The clock's name to show, such as "DGT3000"; null while no clock has answered. */
    String name();

    /**
     * Runs {@code onFound} when a clock answers: the times are to be shown there from then on.
     * Until this is set, no clock is looked for.
     */
    void setOnFound(Runnable onFound);

    /**
     * Sets both times, rounded up to the second, and lets {@code running}'s time run there; null
     * for neither. A move shown stays in sight until {@link #endMove}: it waits to be made on the
     * board, whoever's time runs meanwhile.
     */
    void showTimes(long whiteMs, long blackMs, PieceColor running);

    /**
     * Shows the opponent's move, made by {@code side} in the game's {@code moveNumber}th move, in
     * standard notation ("Nf3") and as squares ("g1f3"), whichever the clock can show.
     */
    void showMove(String san, String uci, int moveNumber, PieceColor side);

    /** Back to showing the times, after {@link #showMove}. */
    void endMove();

    /**
     * Stops the time running there where it stands, as when the game is left for one without a
     * clock or the app is not in front; a move shown stays.
     */
    void stop();
}
