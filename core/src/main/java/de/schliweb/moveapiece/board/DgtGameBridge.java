/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.chessnut.core.game.ChessnutGameFlow;
import de.schliweb.chessnut.core.game.InvalidPositionException;
import de.schliweb.chessnut.core.protocol.ChessnutLedController;
import de.schliweb.pegasus.core.chess.PieceColor;
import de.schliweb.pegasus.core.protocol.BatteryStatus;
import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.protocol.FieldUpdate;
import de.schliweb.pegasus.core.protocol.PegasusCommands;
import de.schliweb.pegasus.core.protocol.PegasusDevice;
import de.schliweb.pegasus.core.protocol.PegasusDeviceListener;
import de.schliweb.pegasus.core.protocol.PegasusFrame;
import de.schliweb.pegasus.core.protocol.PieceCodes;
import de.schliweb.pegasus.core.record.SessionRecorder;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bridges a DGT e-Board on USB (classic DGT serial protocol over a {@link PegasusTransport} that
 * carries the serial bytes) to MoveAPiece's game state, on Android and desktop alike.
 *
 * <p>The protocol is the Pegasus's (frames, board dump, field updates, piece codes and square
 * numbering are the same), so {@link PegasusDevice} reads it. Unlike the Pegasus the e-Board knows
 * each piece, so the game logic is the Chessnut's {@link ChessnutGameFlow}, which works on exactly
 * such reports; the e-Board has no LEDs, so its light commands go nowhere and an engine move is
 * shown on the screen only. No developer key, no battery, no button.
 *
 * <p>The board can stand either way round: a board dump that shows the starting position from
 * Black's side turns every square number around from then on (until the next connect).
 *
 * <p>Runs entirely on the main thread of the given {@link BoardScheduler}.
 */
public class DgtGameBridge {

    private static final Logger LOG = Logger.getLogger(DgtGameBridge.class.getName());

    /** The serial "characteristic" a USB transport reports its bytes under. */
    public static final String SERIAL = "serial";

    private final PegasusTransport transport;
    private final BoardScheduler scheduler;
    private final PegasusDevice device;
    private final ChessnutLedController ledController;
    private final ChessnutGameFlow flow;
    private final DgtClock clock;
    private volatile ChessnutGameBridge.Listener listener;
    private SessionRecorder sessionRecorder;

    /** What stands on the board, as the board numbers its squares; null before the first dump. */
    private BoardState rawBoard;

    /** The board stands the other way round: White's pieces start on its "rank 8" side. */
    private boolean turned;

    /** The orientation was decided by a dump showing the starting position one way or the other. */
    private boolean orientationKnown;

    // Not in use (puzzles): no position asked for; the newest report is checked once the board is
    // in use again. Main thread only, like the flow.
    private boolean resting;

    public DgtGameBridge(
            PegasusTransport transport,
            BoardScheduler scheduler,
            ChessnutGameBridge.Listener listener) {
        this.transport = transport;
        this.scheduler = scheduler;
        this.listener = listener;
        // The e-Board has no lights: what the flow would light goes nowhere.
        this.ledController = new ChessnutLedController(command -> {});
        this.flow =
                new ChessnutGameFlow(
                        ledController,
                        new ChessnutGameFlow.Listener() {
                            @Override
                            public void onPhysicalMoveConfirmed(String uci) {
                                ChessnutGameBridge.Listener l = listener();
                                if (l != null) {
                                    l.onPhysicalMoveConfirmed(uci);
                                }
                            }

                            @Override
                            public void onBoardMismatch(boolean mismatched) {
                                ChessnutGameBridge.Listener l = listener();
                                if (l != null) {
                                    l.onBoardMismatch(mismatched);
                                }
                            }

                            @Override
                            public void onEngineMoveGuidanceComplete() {
                                ChessnutGameBridge.Listener l = listener();
                                if (l != null) {
                                    l.onEngineMoveGuidanceComplete();
                                }
                            }

                            @Override
                            public void onGuideDeviation(boolean deviating) {
                                ChessnutGameBridge.Listener l = listener();
                                if (l != null) {
                                    l.onGuideDeviation(deviating);
                                }
                            }

                            @Override
                            public void onIllegalPlacement() {
                                // No speaker to say so; the mismatch shows on the screen.
                            }
                        });
        this.clock = new DgtClock(this::write, scheduler);
        this.device =
                new PegasusDevice(
                        command -> {
                            if (transport.getConnectionState() == ConnectionState.CONNECTED) {
                                transport.write(command);
                            }
                        },
                        new PegasusDeviceListener() {
                            @Override
                            public void onBoardState(BoardState state) {
                                onDump(state);
                            }

                            @Override
                            public void onFieldUpdate(FieldUpdate update) {
                                onField(update);
                            }

                            @Override
                            public void onBatteryStatus(BatteryStatus status) {}

                            @Override
                            public void onDevKeyState(boolean accepted) {}

                            @Override
                            public void onIdentity(int messageType, String text) {
                                LOG.info(String.format("identity 0x%02X: %s", messageType, text));
                            }

                            @Override
                            public void onVersion(int messageType, int major, int minor) {
                                LOG.info(
                                        String.format(
                                                "version 0x%02X: %d.%d",
                                                messageType, major, minor));
                            }

                            @Override
                            public void onUnknownFrame(PegasusFrame frame) {
                                if (!clock.onFrame(frame)) {
                                    LOG.fine("frame not used: " + frame);
                                }
                            }
                        });
        transport.setListener(
                new TransportListener() {
                    @Override
                    public void onConnectionStateChanged(ConnectionState state) {
                        scheduler.post(() -> onTransportState(state));
                    }

                    @Override
                    public void onDataReceived(String characteristicUuid, byte[] data) {
                        byte[] copy = data.clone();
                        recordIfActive(SessionRecorder.Direction.RX, characteristicUuid, copy);
                        scheduler.post(() -> device.onDataReceived(copy));
                    }

                    @Override
                    public void onDataSent(String characteristicUuid, byte[] data) {
                        recordIfActive(SessionRecorder.Direction.TX, characteristicUuid, data);
                    }

                    @Override
                    public void onError(TransportError error, String detail) {
                        scheduler.post(
                                () -> {
                                    ChessnutGameBridge.Listener l = listener();
                                    if (l != null) {
                                        l.onTransportError(error, detail);
                                    }
                                });
                    }
                });
    }

    private void onTransportState(ConnectionState state) {
        if (state == ConnectionState.CONNECTED) {
            // Partial frames and what the board showed belong to the connection before; the
            // logical position stays, the first dump re-syncs it.
            device.resetParser();
            flow.onConnected();
            rawBoard = null;
            turned = false;
            orientationKnown = false;
            clockAsked = false;
            initialize();
        } else {
            clock.onDisconnected();
        }
        ChessnutGameBridge.Listener l = listener();
        if (l != null) {
            l.onConnectionStateChanged(state);
        }
    }

    /**
     * The classic start: reset (the board then sends nothing until asked), the whole board once,
     * then a field update for every change.
     */
    private void initialize() {
        write(PegasusCommands.encodeReset());
        write(PegasusCommands.encodeTrademarkRequest());
        write(PegasusCommands.encodeBoardStateRequest());
        write(PegasusCommands.encodeUpdateMode());
        // The clock once the board has answered, see onDump.
    }

    /** Whether the clock was asked for since the connection was made, see {@link #onDump}. */
    private boolean clockAsked;

    /** The clock on the board's cable, if one answers: see {@link BoardClock#name}. */
    public BoardClock clock() {
        return clock;
    }

    private void write(byte[] command) {
        if (transport.getConnectionState() == ConnectionState.CONNECTED) {
            transport.write(command);
        }
    }

    private void onDump(BoardState state) {
        if (!clockAsked) {
            // The board is up and answering: now the clock on its cable, see DgtClock#onConnected.
            clockAsked = true;
            clock.onConnected();
        }
        BoardState board = state;
        for (int i = 0; i < BoardState.SQUARE_COUNT; i++) {
            if (!isPiece(board.pieceCodeAt(i))) {
                board = board.withSquare(i, PieceCodes.EMPTY);
            }
        }
        rawBoard = board;
        LOG.info("board dump: " + board.occupiedCount() + " pieces");
        if (!orientationKnown) {
            if (DgtBoardOrientation.isStart(state)) {
                orientationKnown = true;
                turned = false;
            } else if (DgtBoardOrientation.isStart(DgtBoardOrientation.turned(state))) {
                orientationKnown = true;
                turned = true;
                LOG.info("the board stands the other way round");
            }
        }
        report();
    }

    private void onField(FieldUpdate update) {
        if (rawBoard == null) {
            // A change before the first dump: ask for the whole board instead.
            device.requestBoardState();
            return;
        }
        if (update.squareIndex() >= BoardState.SQUARE_COUNT) {
            return;
        }
        int code = isPiece(update.pieceCode()) ? update.pieceCode() : PieceCodes.EMPTY;
        rawBoard = rawBoard.withSquare(update.squareIndex(), code);
        report();
    }

    /** What stands on the board, the right way round, to the flow (unless resting). */
    private void report() {
        BoardState board = shownBoard();
        LOG.fine("board:\n" + board);
        if (!resting && board != null) {
            flow.onPhysicalBoard(board);
        }
    }

    private BoardState shownBoard() {
        if (rawBoard == null) {
            return null;
        }
        return turned ? DgtBoardOrientation.turned(rawBoard) : rawBoard;
    }

    public void setListener(ChessnutGameBridge.Listener listener) {
        this.listener = listener;
    }

    private ChessnutGameBridge.Listener listener() {
        return listener;
    }

    // ------------------------------------------------------------ transport

    public void startScan(ScanListener scanListener, long timeoutMs) {
        transport.startScan(scanListener, timeoutMs);
    }

    public void stopScan() {
        transport.stopScan();
    }

    public void connect(String deviceAddress) {
        transport.connect(deviceAddress);
    }

    public void disconnect() {
        transport.disconnect();
    }

    public void shutdown() {
        scheduler.shutdown();
        transport.disconnect();
        stopRecording();
    }

    public ConnectionState getConnectionState() {
        return transport.getConnectionState();
    }

    // ------------------------------------------------------------ recording

    /** Starts recording the raw serial traffic as NDJSON to {@code file}. */
    public void startRecording(File file) throws IOException {
        stopRecording();
        sessionRecorder =
                new SessionRecorder(Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8));
    }

    /** Stops and flushes the current recording, if any. Safe to call repeatedly. */
    public void stopRecording() {
        SessionRecorder recorder = sessionRecorder;
        sessionRecorder = null;
        if (recorder != null) {
            try {
                recorder.close();
            } catch (IOException e) {
                LOG.log(Level.WARNING, "stopRecording: close failed", e);
            }
        }
    }

    private void recordIfActive(
            SessionRecorder.Direction dir, String characteristicUuid, byte[] data) {
        SessionRecorder recorder = sessionRecorder;
        if (recorder == null) {
            return;
        }
        try {
            recorder.record(dir, characteristicUuid, data);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "recording: write failed, stopping", e);
            stopRecording();
        }
    }

    // ------------------------------------------------------------ game flow

    public void guideEngineMove(String uciMove) {
        flow.guideEngineMove(uciMove);
    }

    public void guideEngineMove(String uciMove, boolean showLed) {
        flow.guideEngineMove(uciMove, showLed);
    }

    public boolean isGuideActive() {
        return flow.isGuideActive();
    }

    public String trackedFen() {
        return flow.trackedFen();
    }

    public boolean isBoardInSync() {
        return flow.isBoardInSync();
    }

    public boolean isBoardMismatched() {
        return flow.isBoardMismatched();
    }

    /** Squares the board currently disagrees on, as {@link BoardState} indices. */
    public List<Integer> mismatchSquares() {
        return flow.mismatchSquares();
    }

    public int promotionSquareAwaitingPiece() {
        return flow.promotionSquareAwaitingPiece();
    }

    public String physicalPositionFen(PieceColor sideToMove) throws InvalidPositionException {
        return flow.physicalPositionFen(sideToMove);
    }

    public void resetForNewGame() {
        flow.resetForNewGame();
        clock.onNewGame();
    }

    public void resetForNewGame(String startFen) {
        flow.resetForNewGame(startFen);
        clock.onNewGame();
    }

    public void syncBoardToPosition(String fen) {
        flow.syncBoardToPosition(fen);
        clock.endMove(); // a move waiting to be made there is no more
    }

    /** See {@link PhysicalBoardBridge#setResting}. */
    public void setResting(boolean rest) {
        if (rest == resting) {
            return;
        }
        resting = rest;
        LOG.info("resting " + rest);
        if (!rest) {
            // In use again: what stands on the board now is checked against the position it was
            // reset or synced to meantime.
            ledController.resetTracking();
            report();
        }
    }

    /**
     * Whether a piece code is one of the twelve pieces. Some boards know extra pieces (markers for
     * the side to move, a draw piece); those count as nothing, so a glitch or a marker can never be
     * mistaken for a chess piece.
     */
    static boolean isPiece(int code) {
        return code >= PieceCodes.WPAWN && code <= PieceCodes.BQUEEN;
    }
}
