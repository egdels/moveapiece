/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import com.github.bhlangonijr.chesslib.Side;

/**
 * Tracks progress through a fixed {@link OpeningLine} for one side. Assumes the line starts from
 * the standard starting position (White to move first), true for every line in {@link
 * OpeningRepository}.
 */
public class TrainingSession {

    private final OpeningLine line;
    private final Side humanSide;
    private final boolean hintsEnabled;
    private final boolean opponentDeviates;
    private final boolean concealed;
    private int plyIndex = 0;

    public TrainingSession(OpeningLine line, Side humanSide, boolean hintsEnabled) {
        this(line, humanSide, hintsEnabled, false);
    }

    public TrainingSession(
            OpeningLine line, Side humanSide, boolean hintsEnabled, boolean opponentDeviates) {
        this(line, humanSide, hintsEnabled, opponentDeviates, false);
    }

    /**
     * @param concealed whether the line was picked from several of its opening, so that the trainee
     *     is not to know which it is before the board shows it
     */
    public TrainingSession(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean concealed) {
        this.concealed = concealed;
        this.line = line;
        this.humanSide = humanSide;
        this.hintsEnabled = hintsEnabled;
        this.opponentDeviates = opponentDeviates;
    }

    public OpeningLine line() {
        return line;
    }

    public Side humanSide() {
        return humanSide;
    }

    /** Whether the trainee's own moves get a visible hint (LEDs / on-screen highlight). */
    public boolean hintsEnabled() {
        return hintsEnabled;
    }

    /**
     * Whether the book side may leave the line after its {@link OpeningLine#definingPlies()}, the
     * way a human opponent would; see {@link TrainingFlow}.
     */
    public boolean opponentDeviates() {
        return opponentDeviates;
    }

    /**
     * The line to name on screen: the line itself, or - if it was picked from several - the opening
     * alone until the book side's choice of variation has shown itself on the board.
     */
    public OpeningLine shownLine() {
        return concealed && plyIndex < OpeningVariations.revealPly(line)
                ? OpeningVariations.openingOf(line)
                : line;
    }

    /**
     * Whether the board already shows which of its opening's lines this is. Until then the line's
     * length is not to be shown either: the lines of an opening differ in it.
     */
    public boolean isLineRevealed() {
        return !concealed || plyIndex >= OpeningVariations.revealPly(line, humanSide);
    }

    public int plyIndex() {
        return plyIndex;
    }

    public int totalPlies() {
        return line.uciMoves().size();
    }

    public boolean isComplete() {
        return plyIndex >= totalPlies();
    }

    public String currentExpectedUci() {
        return isComplete() ? null : line.uciMoves().get(plyIndex);
    }

    public boolean isHumanTurnNow() {
        Side sideToMove = plyIndex % 2 == 0 ? Side.WHITE : Side.BLACK;
        return sideToMove == humanSide;
    }

    public void advance() {
        plyIndex++;
    }

    /** Steps back one ply, for undo. No-op if already at the start of the line. */
    public void retreat() {
        if (plyIndex > 0) {
            plyIndex--;
        }
    }
}
