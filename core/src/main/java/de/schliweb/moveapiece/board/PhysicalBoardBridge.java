/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.chessnut.core.game.InvalidPositionException;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.pegasus.core.chess.PieceType;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.ScanListener;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * What the main screen ({@code MainActivity} on Android, {@code GameController} on desktop) needs
 * from a physical board, whichever one is selected. Implemented by thin adapters around the
 * board-specific bridges; see {@link PegasusBoardAdapter} and {@link ChessnutBoardAdapter}.
 */
public interface PhysicalBoardBridge {

    BoardType type();

    void startScan(ScanListener listener, long timeoutMs);

    void stopScan();

    void connect(String deviceAddress);

    void disconnect();

    /** Stops delivering events to the main screen, e.g. before {@link #shutdown()} on a switch. */
    void detachListener();

    void shutdown();

    ConnectionState getConnectionState();

    void startRecording(File file) throws IOException;

    void stopRecording();

    void guideEngineMove(String uciMove);

    void guideEngineMove(String uciMove, boolean showLed);

    boolean isGuideActive();

    String trackedFen();

    boolean isBoardInSync();

    boolean isBoardMismatched();

    List<Integer> mismatchSquares();

    /**
     * Square on which a pawn stands that should be replaced by the promotion piece, or -1. Only
     * boards that identify pieces can need this; the others always return -1.
     */
    int promotionSquareAwaitingPiece();

    /**
     * Destination of a capture the board may have executed but cannot prove (occupancy-only
     * boards), or -1. Boards that identify pieces always return -1.
     */
    int pendingCaptureSquare();

    /**
     * Square a single piece is currently lifted from, or -1. Only occupancy-only boards need the
     * hint built from this and the two methods below; others always return -1.
     */
    int liftedPieceSquare();

    /** Legal destinations of the lifted piece, empty if none (pinned, check, wrong side). */
    List<Integer> liftedPieceDestinations();

    /** Whether the lifted piece belongs to the side not to move. */
    boolean liftedPieceBelongsToOpponent();

    void resetForNewGame();

    /**
     * Like {@link #resetForNewGame()}, for a game starting from {@code startFen} instead of the
     * standard starting position, e.g. a Chess960 one.
     */
    void resetForNewGame(String startFen);

    void syncBoardToPosition(String fen);

    /**
     * Lets a connected board with a speaker answer for the move instead of the host's own sound.
     * Returns {@code true} when the board took care of it (which may mean staying silent, see the
     * Chessnut adapter), {@code false} when the caller should play its own sound.
     */
    boolean playMoveSound(boolean capture, boolean check, boolean checkmate);

    /**
     * Signals on the board that its NEW GAME button was pressed once during a game and a second
     * press is needed. Boards without a speaker or such a button do nothing.
     */
    default void playNewGameArmedSound() {}

    /** A chess clock that came with the board, see {@link BoardClock}; null if it can have none. */
    default BoardClock clock() {
        return null;
    }

    /**
     * Keeps the board's lights dark while a photo of it is taken, and brings back afterwards what
     * they should show by then. Boards whose lights do not get into the picture do nothing.
     */
    default void setLedsDark(boolean dark) {}

    /**
     * Lets the board rest while the app does not use it (puzzles, practising mistakes): its lights
     * stay dark and it asks for no position, whatever stands on it. Moves made on it meanwhile are
     * not reported as such; at the end the board is checked against the position it is then reset
     * or synced to, as after a reconnect. Called again with the same value it does nothing.
     */
    default void setResting(boolean resting) {
        setLedsDark(resting);
    }

    /** Whether {@link #physicalPositionFen} can work at all: only boards that identify pieces. */
    boolean canLoadPhysicalPosition();

    /**
     * Which squares the board currently reports as occupied, {@code [rank][file]} with rank 0 the
     * first rank and file 0 the a-file, or {@code null} if the board has not reported yet. For
     * boards that sense occupancy only, this is what a photo of the board is combined with to read
     * the position (see {@code BoardPhotoRecognizer}).
     */
    default boolean[][] physicalOccupancy() {
        return null;
    }

    /**
     * FEN of the pieces currently on the board with the given side to move, for taking a position
     * over from the board. Throws for boards that cannot ({@link #canLoadPhysicalPosition}) and for
     * unplayable positions.
     */
    String physicalPositionFen(boolean whiteToMove) throws InvalidPositionException;

    /** Resolves a pending promotion prompt; a no-op on boards that identify pieces themselves. */
    void selectPromotion(PieceType promotion);

    /** Resolves a pending ambiguous-move prompt; a no-op on boards that identify pieces. */
    void selectCandidate(String uci);
}
