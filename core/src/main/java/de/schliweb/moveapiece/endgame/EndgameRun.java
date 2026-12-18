/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.logic.ChessGame;

/**
 * One endgame being played: which one, the position it started from (to try it again) and the side
 * the trainee plays. The game itself stays with the app; the verdict on it comes from the position
 * and the rules alone, without asking an engine, so that it is plain to see:
 *
 * <ul>
 *   <li>Mate: achieved by checkmate; missed by any draw.
 *   <li>Win: as mate, and also achieved once the opponent has the bare king while the trainee keeps
 *       a queen or a rook.
 *   <li>Hold: achieved by any draw, or after {@link Endgame#HOLD_MOVES} own moves; missed by being
 *       mated.
 * </ul>
 *
 * <p>Every goal is also missed when the trainee is left with the bare king against a queen or a
 * rook.
 */
public final class EndgameRun {

    /** How the endgame stands. */
    public enum Result {
        IN_PROGRESS,
        ACHIEVED_MATE,
        ACHIEVED_BARE_KING,
        ACHIEVED_DRAW,
        ACHIEVED_HELD,
        MISSED_DRAW,
        MISSED_MATED,
        MISSED_BARE_KING;

        public boolean isOver() {
            return this != IN_PROGRESS;
        }

        public boolean isAchieved() {
            return this == ACHIEVED_MATE
                    || this == ACHIEVED_BARE_KING
                    || this == ACHIEVED_DRAW
                    || this == ACHIEVED_HELD;
        }
    }

    private final Endgame endgame;
    private final String startFen;
    private final Side trainee;

    /**
     * @param startFen the position the endgame starts from, the trainee to move
     * @throws IllegalArgumentException if {@code startFen} is no position to play from
     */
    public EndgameRun(Endgame endgame, String startFen) {
        if (!ChessGame.isPlayable(startFen)) {
            throw new IllegalArgumentException("Not a position to play from: " + startFen);
        }
        this.endgame = endgame;
        this.startFen = startFen;
        this.trainee = startFen.split(" ")[1].equals("b") ? Side.BLACK : Side.WHITE;
    }

    public Endgame endgame() {
        return endgame;
    }

    public String startFen() {
        return startFen;
    }

    /** The side the trainee plays: the one to move at the start. */
    public Side trainee() {
        return trainee;
    }

    /** Whether the endgame is still open and it is the trainee's turn in {@code game}. */
    public boolean traineeToMove(ChessGame game) {
        return result(game) == Result.IN_PROGRESS && game.sideToMove() == trainee;
    }

    /** Own moves made since the start. */
    public int traineeMoves(ChessGame game) {
        return (game.moveCount() + 1) / 2;
    }

    /** Own moves still to make to hold the draw; 0 once held. */
    public int movesLeftToHold(ChessGame game) {
        return Math.max(0, Endgame.HOLD_MOVES - traineeMoves(game));
    }

    /** The verdict on {@code game}, which was played from {@link #startFen()}. */
    public Result result(ChessGame game) {
        if (game.isCheckmate()) {
            // The side to move is the one mated.
            return game.sideToMove() == trainee ? Result.MISSED_MATED : Result.ACHIEVED_MATE;
        }
        EndgameGoal goal = endgame.goal();
        if (game.isDraw()) {
            return goal == EndgameGoal.HOLD ? Result.ACHIEVED_DRAW : Result.MISSED_DRAW;
        }
        Side opponent = trainee.flip();
        if (pieces(game, trainee) == 1 && hasQueenOrRook(game, opponent)) {
            return Result.MISSED_BARE_KING;
        }
        if (goal == EndgameGoal.WIN
                && pieces(game, opponent) == 1
                && hasQueenOrRook(game, trainee)) {
            return Result.ACHIEVED_BARE_KING;
        }
        if (goal == EndgameGoal.HOLD && traineeMoves(game) >= Endgame.HOLD_MOVES) {
            return Result.ACHIEVED_HELD;
        }
        return Result.IN_PROGRESS;
    }

    private static int pieces(ChessGame game, Side side) {
        int count = 0;
        for (Square square : Square.values()) {
            if (square != Square.NONE && pieceOf(game, square, side) != null) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasQueenOrRook(ChessGame game, Side side) {
        for (Square square : Square.values()) {
            PieceType type = square == Square.NONE ? null : pieceOf(game, square, side);
            if (type == PieceType.QUEEN || type == PieceType.ROOK) {
                return true;
            }
        }
        return false;
    }

    /** The kind of {@code side}'s piece on {@code square}, or null if it has none there. */
    private static PieceType pieceOf(ChessGame game, Square square, Side side) {
        Piece piece = game.pieceAt(square);
        return piece != Piece.NONE && piece.getPieceSide() == side ? piece.getPieceType() : null;
    }
}
