/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.chessnut.core.game.InvalidPositionException;
import de.schliweb.chessnut.core.protocol.ChessnutTones;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.pegasus.core.chess.PieceColor;
import de.schliweb.pegasus.core.chess.PieceType;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.ScanListener;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * {@link PhysicalBoardBridge} over the {@link ChessnutGameBridge}; promotion and ambiguity never
 * arise there, so those two resolvers are no-ops.
 */
public final class ChessnutBoardAdapter implements PhysicalBoardBridge {

    private final ChessnutGameBridge bridge;

    public ChessnutBoardAdapter(ChessnutGameBridge bridge) {
        this.bridge = bridge;
    }

    @Override
    public BoardType type() {
        return BoardType.CHESSNUT;
    }

    @Override
    public void startScan(ScanListener listener, long timeoutMs) {
        bridge.startScan(listener, timeoutMs);
    }

    @Override
    public void stopScan() {
        bridge.stopScan();
    }

    @Override
    public void connect(String deviceAddress) {
        bridge.connect(deviceAddress);
    }

    @Override
    public void disconnect() {
        bridge.disconnect();
    }

    @Override
    public void detachListener() {
        bridge.setListener(null);
    }

    @Override
    public void shutdown() {
        bridge.shutdown();
    }

    @Override
    public ConnectionState getConnectionState() {
        return bridge.getConnectionState();
    }

    @Override
    public void startRecording(File file) throws IOException {
        bridge.startRecording(file);
    }

    @Override
    public void stopRecording() {
        bridge.stopRecording();
    }

    @Override
    public void guideEngineMove(String uciMove) {
        bridge.guideEngineMove(uciMove);
    }

    @Override
    public void guideEngineMove(String uciMove, boolean showLed) {
        bridge.guideEngineMove(uciMove, showLed);
    }

    @Override
    public boolean isGuideActive() {
        return bridge.isGuideActive();
    }

    @Override
    public String trackedFen() {
        return bridge.trackedFen();
    }

    @Override
    public boolean isBoardInSync() {
        return bridge.isBoardInSync();
    }

    @Override
    public boolean isBoardMismatched() {
        return bridge.isBoardMismatched();
    }

    @Override
    public List<Integer> mismatchSquares() {
        return bridge.mismatchSquares();
    }

    @Override
    public int liftedPieceSquare() {
        return -1; // an illegal placement shows up as a mismatch right away
    }

    @Override
    public List<Integer> liftedPieceDestinations() {
        return List.of();
    }

    @Override
    public boolean liftedPieceBelongsToOpponent() {
        return false;
    }

    @Override
    public int pendingCaptureSquare() {
        return -1; // piece identity proves every capture
    }

    @Override
    public int promotionSquareAwaitingPiece() {
        return bridge.promotionSquareAwaitingPiece();
    }

    @Override
    public void resetForNewGame() {
        bridge.resetForNewGame();
    }

    @Override
    public void resetForNewGame(String startFen) {
        bridge.resetForNewGame(startFen);
    }

    @Override
    public void syncBoardToPosition(String fen) {
        bridge.syncBoardToPosition(fen);
    }

    @Override
    public void setResting(boolean resting) {
        bridge.setResting(resting);
    }

    /**
     * A connected board speaks for itself, see {@link ChessnutTones}: a tone for check, two for
     * checkmate, nothing for an ordinary move or capture - the LEDs show those.
     */
    @Override
    public boolean playMoveSound(boolean capture, boolean check, boolean checkmate) {
        if (bridge.getConnectionState() != ConnectionState.CONNECTED) {
            return false;
        }
        bridge.playTones(ChessnutTones.forMove(check, checkmate));
        return true;
    }

    @Override
    public void playNewGameArmedSound() {
        if (bridge.getConnectionState() == ConnectionState.CONNECTED) {
            bridge.playTones(ChessnutTones.NEW_GAME_ARMED);
        }
    }

    @Override
    public boolean canLoadPhysicalPosition() {
        return true;
    }

    @Override
    public String physicalPositionFen(boolean whiteToMove) throws InvalidPositionException {
        return bridge.physicalPositionFen(whiteToMove ? PieceColor.WHITE : PieceColor.BLACK);
    }

    @Override
    public void selectPromotion(PieceType promotion) {
        // The Chessnut reads the promotion piece off the board; nothing is ever pending.
    }

    @Override
    public void selectCandidate(String uci) {
        // Piece identity makes every completed move unique; nothing is ever pending.
    }
}
