/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import de.schliweb.pegasus.core.chess.ChessPosition;
import de.schliweb.pegasus.core.chess.OccupancyProjection;
import de.schliweb.pegasus.core.chess.PieceType;
import de.schliweb.pegasus.core.protocol.BatteryStatus;
import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.protocol.PegasusCommands;
import de.schliweb.pegasus.core.protocol.PegasusLedController;
import de.schliweb.pegasus.core.protocol.PegasusMessageType;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.TransportError;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Test;

/**
 * Drives {@link PegasusGameBridge} through a hand-written fake {@link PegasusTransport} (no real
 * BLE needed) using real protocol-level frame bytes built with core's own {@code
 * PegasusCommands}/frame encoding. Covers the connect/init sequence (incl. DevKey), a confirmed
 * physical move, and engine-move LED guidance to completion.
 *
 * <p>{@link PegasusGameBridge} documents itself as main-thread-confined, so every call to its
 * public API here goes through {@link TestMainThread#runSync}; only simulated incoming transport
 * data is fed from the test thread, mirroring a real BLE callback thread.
 */
public class PegasusGameBridgeTest {

    private final TestMainThread main = new TestMainThread();

    @After
    public void stopMainThread() {
        main.close();
    }

    private static final long TIMEOUT_SECONDS = 5;
    private static final String DEVICE_ADDRESS = "AA:BB:CC:DD:EE:FF";

    /** Same encoding as core's own PegasusFrameParserTest. */
    private static byte[] frame(int type, byte[] payload) {
        int totalLen = payload.length + 3;
        byte[] out = new byte[totalLen];
        out[0] = (byte) type;
        out[1] = (byte) ((totalLen >> 7) & 0x7F);
        out[2] = (byte) (totalLen & 0x7F);
        System.arraycopy(payload, 0, out, 3, payload.length);
        return out;
    }

    private static byte[] startingBoardDumpFrame() {
        BoardState occupancy = OccupancyProjection.occupancyOf(ChessPosition.starting());
        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        for (int i = 0; i < BoardState.SQUARE_COUNT; i++) {
            payload[i] = (byte) occupancy.pieceCodeAt(i);
        }
        return frame(PegasusMessageType.BOARD_DUMP, payload);
    }

    private static byte[] fieldUpdateFrame(String square, int code) {
        return frame(
                PegasusMessageType.FIELD_UPDATE,
                new byte[] {(byte) BoardState.squareIndex(square), (byte) code});
    }

    private static class RecordingListener implements PegasusGameBridge.Listener {
        final CountDownLatch connected = new CountDownLatch(1);
        final CountDownLatch synced = new CountDownLatch(1);
        final CountDownLatch moveConfirmed = new CountDownLatch(1);
        final CountDownLatch guidanceComplete = new CountDownLatch(1);
        final CountDownLatch mismatchDetected = new CountDownLatch(1);
        final CountDownLatch mismatchResolved = new CountDownLatch(1);
        final CountDownLatch promotionRequired = new CountDownLatch(1);
        final CountDownLatch guideDeviated = new CountDownLatch(1);
        final AtomicReference<String> confirmedUci = new AtomicReference<>();

        @Override
        public void onConnectionStateChanged(ConnectionState state) {
            if (state == ConnectionState.CONNECTED) {
                connected.countDown();
            }
        }

        @Override
        public void onPhysicalMoveConfirmed(String uci) {
            confirmedUci.set(uci);
            moveConfirmed.countDown();
        }

        @Override
        public void onBoardMismatch(boolean mismatched) {
            if (mismatched) {
                mismatchDetected.countDown();
            } else {
                synced.countDown();
                mismatchResolved.countDown();
            }
        }

        @Override
        public void onEngineMoveGuidanceComplete() {
            guidanceComplete.countDown();
        }

        @Override
        public void onGuideDeviation(boolean deviating) {
            if (deviating) {
                guideDeviated.countDown();
            }
        }

        @Override
        public void onPromotionRequired() {
            promotionRequired.countDown();
        }

        @Override
        public void onAmbiguousMove(java.util.List<String> candidateUcis) {
            // Not exercised by these tests (see class javadoc on the fix).
        }

        @Override
        public void onTransportError(TransportError error, String detail) {
            // Not exercised by these tests.
        }

        final java.util.concurrent.LinkedBlockingQueue<String> batteryReports =
                new java.util.concurrent.LinkedBlockingQueue<>();

        @Override
        public void onBatteryStatus(int percent, BatteryLevel level) {
            batteryReports.add(percent + ":" + level);
        }
    }

    private PegasusGameBridge newBridgeOnMainThread(
            FakeTransport transport, RecordingListener listener) {
        AtomicReference<PegasusGameBridge> ref = new AtomicReference<>();
        main.runSync(() -> ref.set(new PegasusGameBridge(transport, main, listener)));
        return ref.get();
    }

    /** Connects and feeds the starting-position board dump; waits for both to settle. */
    private void connectAndSyncStartingPosition(
            PegasusGameBridge bridge, FakeTransport transport, RecordingListener listener)
            throws InterruptedException {
        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(
                "expected CONNECTED within " + TIMEOUT_SECONDS + "s",
                listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        transport.feed(startingBoardDumpFrame());
        assertTrue(
                "expected the initial board dump to synchronize within " + TIMEOUT_SECONDS + "s",
                listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    @Test
    public void connect_sendsDevKeyDuringInitSequence() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        byte[] devKey = PegasusCommands.encodeDevKey();
        boolean found = false;
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(2 * TIMEOUT_SECONDS);
        while (!found && System.currentTimeMillis() < deadline) {
            byte[] sent = transport.written.poll(500, TimeUnit.MILLISECONDS);
            if (sent != null && Arrays.equals(sent, devKey)) {
                found = true;
            }
        }
        assertTrue("expected the DevKey command among the init sequence writes", found);
    }

    /**
     * The board reports changes by itself only once update mode is on; a piece lifted between the
     * first board-state request and that point is never reported. The burst therefore asks for the
     * board once more after switching update mode on.
     */
    @Test
    public void connect_asksForTheBoardAgainOnceUpdateModeIsOn() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        byte[] updateMode = PegasusCommands.encodeUpdateMode();
        byte[] boardRequest = PegasusCommands.encodeBoardStateRequest();
        boolean updateModeSeen = false;
        boolean askedAgain = false;
        // Nine commands, 1.5 s apart.
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(20);
        while (!askedAgain && System.currentTimeMillis() < deadline) {
            byte[] sent = transport.written.poll(500, TimeUnit.MILLISECONDS);
            if (sent == null) {
                continue;
            }
            if (Arrays.equals(sent, updateMode)) {
                updateModeSeen = true;
            } else if (updateModeSeen && Arrays.equals(sent, boardRequest)) {
                askedAgain = true;
            }
        }
        assertTrue("expected a board-state request after the update-mode command", askedAgain);
    }

    /** The starting position after the knight went from g1 to f3, as a board dump. */
    private static byte[] boardDumpAfterKnightToF3() {
        BoardState occupancy = OccupancyProjection.occupancyOf(ChessPosition.starting());
        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        for (int i = 0; i < BoardState.SQUARE_COUNT; i++) {
            payload[i] = (byte) occupancy.pieceCodeAt(i);
        }
        payload[BoardState.squareIndex("f3")] = payload[BoardState.squareIndex("g1")];
        payload[BoardState.squareIndex("g1")] = 0;
        return frame(PegasusMessageType.BOARD_DUMP, payload);
    }

    /**
     * What that second request is for, as seen on hardware: a guided move begun before update mode
     * was on. The knight's lift from g1 was never reported, only its arrival on f3, and the guide
     * kept waiting. The board dump answering the second request shows g1 empty and completes it.
     */
    @Test
    public void guidedMove_aLiftMissedBeforeUpdateModeIsPickedUpFromTheNextBoardDump()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);
        main.runSync(() -> bridge.guideEngineMove("g1f3"));

        transport.feed(fieldUpdateFrame("f3", 1));
        assertFalse(
                "f3 occupied with g1 still taken for occupied is not the move",
                listener.guidanceComplete.await(300, TimeUnit.MILLISECONDS));

        transport.feed(boardDumpAfterKnightToF3());

        assertTrue(listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /** A whole move played before update mode was on reaches the app with that board dump. */
    @Test
    public void physicalMove_playedBeforeUpdateModeIsPickedUpFromTheNextBoardDump()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);

        transport.feed(boardDumpAfterKnightToF3());

        assertTrue(listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("g1f3", listener.confirmedUci.get());
    }

    /**
     * The desktop shows its game-over dialog modally from the move callback; the king must already
     * be pulsing on the board by then, not only once the dialog is gone.
     */
    @Test
    public void physicalCheck_lightsTheKingBeforeTheHostHearsOfTheMove()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        List<byte[]> writtenAtCallback = new ArrayList<>();
        RecordingListener listener =
                new RecordingListener() {
                    @Override
                    public void onPhysicalMoveConfirmed(String uci) {
                        writtenAtCallback.addAll(transport.written);
                        super.onPhysicalMoveConfirmed(uci);
                    }
                };
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // White queen h5 to e5 checks the black king on e8 along the open e-file.
        String fen = "4k3/8/8/7Q/8/8/8/4K3 w - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(fen));
        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("e8")] = 1;
        payload[BoardState.squareIndex("h5")] = 1;
        payload[BoardState.squareIndex("e1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        transport.written.clear();

        transport.feed(fieldUpdateFrame("h5", 0));
        transport.feed(fieldUpdateFrame("e5", 1));
        assertTrue(listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("h5e5", listener.confirmedUci.get());

        byte[] kingPulsing =
                PegasusCommands.encodeLeds(
                        PegasusLedController.SPEED_PULSE,
                        PegasusLedController.MODE_STEADY,
                        PegasusLedController.DEFAULT_INTENSITY,
                        BoardState.squareIndex("e8"));
        boolean lit = false;
        for (byte[] command : writtenAtCallback) {
            lit |= Arrays.equals(kingPulsing, command);
        }
        assertTrue("expected the king on e8 to pulse before onPhysicalMoveConfirmed", lit);
    }

    private static byte[] batteryFrame(int percent, int statusBits) {
        byte[] payload = new byte[BatteryStatus.PAYLOAD_LENGTH];
        payload[0] = (byte) percent;
        payload[8] = (byte) statusBits;
        return frame(PegasusMessageType.BATTERY_STATUS, payload);
    }

    /**
     * The board pushes a reading at every 1 % change; the host hears the first one, then only each
     * step to a worse level. Status bits as seen on real hardware on 2026-10-07: 0x02 while fine,
     * 0x06 once "low" came on at 10 %, 0x0A from 6 % ("empty" on, "low" off again).
     */
    @Test
    public void battery_isReportedOnConnectAndWheneverItGetsWorse() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);

        transport.feed(batteryFrame(37, 0x02));
        transport.feed(batteryFrame(36, 0x02));
        transport.feed(batteryFrame(10, 0x06));
        transport.feed(batteryFrame(9, 0x06));
        transport.feed(batteryFrame(6, 0x0A));
        transport.feed(batteryFrame(5, 0x0A));

        assertEquals("37:OK", listener.batteryReports.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("10:LOW", listener.batteryReports.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("6:CRITICAL", listener.batteryReports.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals(null, listener.batteryReports.poll(300, TimeUnit.MILLISECONDS));
    }

    @Test
    public void physicalPawnPush_isConfirmedWithCorrectUci() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);

        byte[] combined = new byte[0];
        for (byte[] frame : new byte[][] {fieldUpdateFrame("e2", 0), fieldUpdateFrame("e4", 1)}) {
            byte[] next = new byte[combined.length + frame.length];
            System.arraycopy(combined, 0, next, 0, combined.length);
            System.arraycopy(frame, 0, next, combined.length, frame.length);
            combined = next;
        }
        transport.feed(combined);

        assertTrue(
                "expected a confirmed physical move within " + TIMEOUT_SECONDS + "s",
                listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("e2e4", listener.confirmedUci.get());
    }

    @Test
    public void guideEngineMove_completesOnceThePhysicalMoveIsReproduced()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);
        transport.written.clear();

        main.runSync(() -> bridge.guideEngineMove("e2e4"));
        byte[] ledCommand = transport.written.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertTrue("expected an LED command as soon as guidance starts", ledCommand != null);

        transport.feed(fieldUpdateFrame("e2", 0));
        transport.feed(fieldUpdateFrame("e4", 1));

        assertTrue(
                "expected guidance to complete once the physical board matches the target",
                listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * Simulates resuming after a reconnect where on-screen play (which the bridge never observes)
     * has left the physical board behind: pushing a FEN that the untouched physical board no longer
     * matches must surface a mismatch, and reproducing it physically must resolve it - this is the
     * mechanism MainActivity relies on to let the player continue on the physical board after a
     * connection drop.
     */
    @Test
    public void syncBoardToPosition_lightsMismatchThenResolvesOnceBoardMatches()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        connectAndSyncStartingPosition(bridge, transport, listener);

        String fenAfterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(fenAfterE4));

        assertTrue(
                "expected a mismatch as soon as the target diverges from the untouched board",
                listener.mismatchDetected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        transport.feed(fieldUpdateFrame("e2", 0));
        transport.feed(fieldUpdateFrame("e4", 1));

        assertTrue(
                "expected the mismatch to resolve once the physical board matches the target",
                listener.mismatchResolved.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * A host that does not take a move made on the board - the opponent's move in a position looked
     * at again, where only the reply played then counts - puts its own position back from inside
     * the callback. The squares to put right must stay lit: the confirmed move must not switch them
     * off and report the board as in sync again.
     */
    @Test
    public void moveTheHostPutsBackInTheCallback_staysLitAsAMismatch() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        AtomicReference<PegasusGameBridge> bridgeRef = new AtomicReference<>();
        AtomicReference<Boolean> lastMismatch = new AtomicReference<>();
        String startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        RecordingListener listener =
                new RecordingListener() {
                    @Override
                    public void onPhysicalMoveConfirmed(String uci) {
                        bridgeRef.get().syncBoardToPosition(startFen);
                        super.onPhysicalMoveConfirmed(uci);
                    }

                    @Override
                    public void onBoardMismatch(boolean mismatched) {
                        lastMismatch.set(mismatched);
                        super.onBoardMismatch(mismatched);
                    }
                };
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);
        bridgeRef.set(bridge);
        connectAndSyncStartingPosition(bridge, transport, listener);

        transport.feed(fieldUpdateFrame("e2", 0));
        transport.feed(fieldUpdateFrame("e4", 1));
        assertTrue(listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        main.runSync(() -> {});

        assertEquals(true, lastMismatch.get());
        boolean[] mismatched = new boolean[1];
        main.runSync(() -> mismatched[0] = bridge.isBoardMismatched());
        assertTrue(mismatched[0]);
    }

    /**
     * The board is occupancy-only and can never tell which piece a promoted pawn should become, so
     * it must ask the UI - and must not silently drop the move (regression coverage for a real bug:
     * routing PROMOTION_REQUIRED through the generic mismatch path turned the LEDs off and reported
     * "back in sync" for a move that was never applied).
     */
    @Test
    public void physicalPromotion_requiresUiChoiceThenAppliesConfirmedMove()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // Minimal legal position with a white pawn one push away from
        // promoting: white king e1, white pawn e7, black king a8.
        String promotionFen = "k7/4P3/8/8/8/8/8/4K3 w - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(promotionFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("a8")] = 1;
        payload[BoardState.squareIndex("e7")] = 1;
        payload[BoardState.squareIndex("e1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(
                "expected the synthetic position to synchronize first",
                listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // Push the pawn to e8; occupancy alone can't reveal which piece it
        // became.
        transport.feed(fieldUpdateFrame("e7", 0));
        transport.feed(fieldUpdateFrame("e8", 1));

        assertTrue(
                "expected a promotion prompt instead of a silently stuck detector",
                listener.promotionRequired.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.selectPromotion(PieceType.QUEEN));

        assertTrue(
                "expected the move to confirm once the promotion is resolved",
                listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("e7e8q", listener.confirmedUci.get());
    }

    /**
     * Regression coverage for a fixed design bug: a capture only ever changes its origin square
     * (the destination was already occupied by the captured piece, and stays occupied by the
     * capturing one), so merely lifting a piece with a legal capture available produces occupancy
     * identical to "the capture already happened". The system must never auto-apply that guess -
     * and, since a UI prompt asking the player to confirm turned out to have an unreliably narrow
     * window in practice (see git history: essentially any further physical event moves the
     * detector on before a person reliably notices and taps a prompt in time, and once that happens
     * the prompt is a no-op anyway), there no longer is one. It just stays pending: resolved later
     * either by positive proof (the destination independently observed vacated, see {@link
     * #executingARealCapture_confirmsImmediatelyWithoutAsking}) or by a subsequent,
     * otherwise-unexplained physical event proving it by itself (the opponent's reply only making
     * sense once this capture is treated as finished).
     */
    @Test
    public void liftingACapturingPieceAlone_staysPendingWithoutAutoApplying()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // White pawn e4 can capture the black pawn on d5; kings elsewhere,
        // out of the way.
        String captureFen = "k7/8/8/3p4/4P3/8/8/4K3 w - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("a8")] = 1;
        payload[BoardState.squareIndex("d5")] = 1;
        payload[BoardState.squareIndex("e4")] = 1;
        payload[BoardState.squareIndex("e1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(
                "expected the synthetic position to synchronize first",
                listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // Lift the e4 pawn only; d5 (the piece it could capture) is
        // untouched, so occupancy alone already matches "exd5 completed".
        transport.feed(fieldUpdateFrame("e4", 0));

        assertFalse(
                "must not auto-apply a capture just because it was lifted",
                listener.moveConfirmed.await(1500, TimeUnit.MILLISECONDS));
    }

    /**
     * The normal, hands-on way to execute a capture: lift the attacker, explicitly remove the
     * captured piece (briefly vacating its square too), then place the attacker down. That sequence
     * is positive proof of a deliberate capture and must apply immediately - unlike the ambiguous
     * case covered by {@link #liftingACapturingPieceAlone_staysPendingWithoutAutoApplying} where
     * the destination is never touched at all.
     */
    @Test
    public void executingARealCapture_confirmsImmediatelyWithoutAsking()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        String captureFen = "k7/8/8/3p4/4P3/8/8/4K3 w - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("a8")] = 1;
        payload[BoardState.squareIndex("d5")] = 1;
        payload[BoardState.squareIndex("e4")] = 1;
        payload[BoardState.squareIndex("e1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        transport.feed(fieldUpdateFrame("e4", 0)); // lift the attacker
        transport.feed(fieldUpdateFrame("d5", 0)); // remove the captured piece
        transport.feed(fieldUpdateFrame("d5", 1)); // place the attacker down

        assertTrue(
                "expected the capture to confirm right away",
                listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("e4d5", listener.confirmedUci.get());
    }

    /**
     * Regression coverage for a fixed bug in engine-move LED guidance ({@link
     * PegasusGameBridge#guideEngineMove}): same root ambiguity as {@link
     * #liftingACapturingPieceAlone_staysPendingWithoutAutoApplying}, but on the guidance path
     * instead of move detection. A capture's destination square is occupied both before and after
     * the move (by the captured piece, then the attacker), so merely lifting the attacker off its
     * origin already matches the guide's target occupancy - the LEDs must keep indicating the
     * destination instead of declaring guidance complete before the captured piece was actually
     * removed and replaced.
     */
    @Test
    public void guideEngineCaptureMove_completesOnlyAfterTheCapturedPieceIsActuallyReplaced()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // Black queen a5 can capture the white knight on a4; kings elsewhere.
        String captureFen = "7k/8/8/q7/N7/8/8/7K b - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("h8")] = 1;
        payload[BoardState.squareIndex("a5")] = 1;
        payload[BoardState.squareIndex("a4")] = 1;
        payload[BoardState.squareIndex("h1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.guideEngineMove("a5a4"));

        // Lift the queen only; a4 (the knight it captures) is untouched, so
        // occupancy alone already matches "Qxa4 completed".
        transport.feed(fieldUpdateFrame("a5", 0));
        assertFalse(
                "must not declare guidance complete just because the attacker was lifted",
                listener.guidanceComplete.await(300, TimeUnit.MILLISECONDS));

        transport.feed(fieldUpdateFrame("a4", 0)); // remove the captured knight
        transport.feed(fieldUpdateFrame("a4", 1)); // place the queen down

        assertTrue(
                "expected guidance to complete once the capture was actually reproduced",
                listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    private static void drain(FakeTransport transport) throws InterruptedException {
        while (transport.written.poll(300, TimeUnit.MILLISECONDS) != null) {
            // discard
        }
    }

    /**
     * Regression coverage for a hardware-verified UX gap (real DGT Pegasus): occupancy-only diffing
     * sees a capture's destination as already "correct" (still occupied by the piece about to be
     * captured), so the guide's own automatic diff only lit the origin square when a capture guide
     * started - the player had no visual cue a piece also had to be removed from the destination
     * until they'd already lifted the attacker. {@link PegasusGameBridge#guideEngineMove} must show
     * both squares immediately.
     */
    @Test
    public void guideEngineCaptureMove_lightsBothSquaresImmediately() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        // Black queen a5 can capture the white knight on a4; kings elsewhere.
        String captureFen = "7k/8/8/q7/N7/8/8/7K b - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("h8")] = 1;
        payload[BoardState.squareIndex("a5")] = 1;
        payload[BoardState.squareIndex("a4")] = 1;
        payload[BoardState.squareIndex("h1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        transport.written.clear();

        main.runSync(() -> bridge.guideEngineMove("a5a4"));

        byte[] expected =
                PegasusCommands.encodeLeds(
                        PegasusLedController.DEFAULT_SPEED,
                        PegasusLedController.MODE_STEADY,
                        PegasusLedController.DEFAULT_INTENSITY,
                        BoardState.squareIndex("a5"),
                        BoardState.squareIndex("a4"));
        byte[] lastCommand = transport.written.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertTrue(
                "expected at least one LED command as soon as guidance starts",
                lastCommand != null);
        byte[] next;
        while ((next = transport.written.poll(300, TimeUnit.MILLISECONDS)) != null) {
            lastCommand = next;
        }
        assertTrue(
                "expected the final LED command at guide start to light both a5 (origin) "
                        + "and a4 (capture destination), not just the origin",
                Arrays.equals(expected, lastCommand));
    }

    /**
     * Regression coverage for a hardware-verified gap (real DGT Pegasus): real hardware clears an
     * already-lit LED pattern on its own whenever a physical square's occupancy changes, even when
     * the app never sent an off/overwrite command and even when the newly computed indication
     * happens to be identical to what was already shown (both {@link
     * de.schliweb.pegasus.core.movedetect.BoardSyncGuide}'s own and {@link PegasusLedController}'s
     * dedupe would otherwise silently skip re-sending). Every physical event during an active
     * capture guide must force a fresh send - purely event-driven, not on a timer, so it holds no
     * matter how fast or slowly the player acts.
     */
    @Test
    public void guideEngineCaptureMove_resendsLedsOnEveryPhysicalEventDuringAmbiguity()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        String captureFen = "7k/8/8/q7/N7/8/8/7K b - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("h8")] = 1;
        payload[BoardState.squareIndex("a5")] = 1;
        payload[BoardState.squareIndex("a4")] = 1;
        payload[BoardState.squareIndex("h1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.guideEngineMove("a5a4"));
        drain(transport); // discard the initial guide-start commands

        transport.feed(fieldUpdateFrame("a5", 0)); // lift the attacker
        assertTrue(
                "expected an LED re-assertion right after lifting the attacker",
                transport.written.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS) != null);
        drain(transport);

        transport.feed(fieldUpdateFrame("a4", 0)); // remove the captured knight
        assertTrue(
                "expected an LED re-assertion after removing the captured piece, even "
                        + "though the indicated square set is unchanged (the hardware-observed gap)",
                transport.written.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS) != null);

        transport.feed(fieldUpdateFrame("a4", 1)); // place the queen down
        assertTrue(
                "expected guidance to complete once the capture was actually reproduced",
                listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * Complement to {@link
     * #guideEngineCaptureMove_completesOnlyAfterTheCapturedPieceIsActuallyReplaced}: swapping the
     * captured piece for the attacker can be faster than the board's scan, so the destination is
     * never reported empty at all. The proof the guide waits for then can never arrive, and without
     * a way out every later move would be silently ignored (observed on hardware 2026-09-25). Once
     * the board has been at rest in that state for {@code GUIDED_CAPTURE_SETTLE_MS}, guidance must
     * complete on its own.
     */
    @Test
    public void guideEngineCaptureMove_completesAfterSettleWindowWhenDestinationNeverSeenEmpty()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        String captureFen = "7k/8/8/q7/N7/8/8/7K b - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("h8")] = 1;
        payload[BoardState.squareIndex("a5")] = 1;
        payload[BoardState.squareIndex("a4")] = 1;
        payload[BoardState.squareIndex("h1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.guideEngineMove("a5a4"));

        // Only the origin ever changes: the knight on a4 was swapped for the
        // queen without a4 ever being reported empty in between.
        transport.feed(fieldUpdateFrame("a5", 0));
        assertFalse(
                "must not complete before the settle window has elapsed",
                listener.guidanceComplete.await(300, TimeUnit.MILLISECONDS));
        assertTrue(
                "expected guidance to complete once the board stayed at rest",
                listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * The other way out of the never-seen-empty case: the player simply plays on. Lifting a piece
     * of the side to move from the resulting position proves the capture at once - no settle window
     * - and that very event must then reach move detection as the start of the next move.
     */
    @Test
    public void guideEngineCaptureMove_completesAtOnceWhenPlayContinuesFromTheResult()
            throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        String captureFen = "7k/8/8/q7/N7/8/8/7K b - - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(captureFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        payload[BoardState.squareIndex("h8")] = 1;
        payload[BoardState.squareIndex("a5")] = 1;
        payload[BoardState.squareIndex("a4")] = 1;
        payload[BoardState.squareIndex("h1")] = 1;
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.guideEngineMove("a5a4"));

        transport.feed(fieldUpdateFrame("a5", 0)); // a4 swapped without ever reading empty
        transport.feed(fieldUpdateFrame("h1", 0)); // White already lifts the king
        assertTrue(
                "expected the lifted king to prove the capture without waiting for the settle window",
                listener.guidanceComplete.await(300, TimeUnit.MILLISECONDS));

        transport.feed(fieldUpdateFrame("g1", 1)); // ... and plays Kg1
        assertTrue(listener.moveConfirmed.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertEquals("h1g1", listener.confirmedUci.get());
    }

    /**
     * A piece already in hand when guidance is requested - typically the very piece about to be
     * moved, picked up before the line was started (hardware, 2026-09-25) - must not make the guide
     * refuse: the board is the current position minus a lifted piece, nothing stands anywhere it
     * shouldn't, so the guide can indicate the remaining difference (here just e4) and complete
     * once the piece lands there.
     */
    @Test
    public void guideEngineMove_startsWithThePieceAlreadyInHand() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        transport.feed(startingBoardDumpFrame());
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        transport.feed(fieldUpdateFrame("e2", 0)); // pawn picked up before the line starts
        main.runSync(() -> bridge.guideEngineMove("e2e4"));

        transport.feed(fieldUpdateFrame("e4", 1));
        assertTrue(
                "expected guidance to start despite the lifted pawn and complete on e4",
                listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * Castling moves two pieces: the board legitimately differs from the guide's target on the
     * rook's squares as well, not just on the king's origin/destination. Those must never be
     * reported as a deviation (the on-screen mismatch banner) - observed on hardware 2026-09-25
     * with the Ruy Lopez trainer line, where the banner listed f1 and h1 the moment 5. O-O was
     * requested.
     */
    @Test
    public void guideCastling_doesNotReportRookSquaresAsDeviation() throws InterruptedException {
        FakeTransport transport = new FakeTransport();
        RecordingListener listener = new RecordingListener();
        PegasusGameBridge bridge = newBridgeOnMainThread(transport, listener);

        main.runSync(() -> bridge.connect(DEVICE_ADDRESS));
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        String castlingFen = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";
        main.runSync(() -> bridge.syncBoardToPosition(castlingFen));

        byte[] payload = new byte[BoardState.SQUARE_COUNT];
        for (String square : new String[] {"a8", "e8", "h8", "a1", "e1", "h1"}) {
            payload[BoardState.squareIndex(square)] = 1;
        }
        transport.feed(frame(PegasusMessageType.BOARD_DUMP, payload));
        assertTrue(listener.synced.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        main.runSync(() -> bridge.guideEngineMove("e1g1"));
        transport.feed(fieldUpdateFrame("e1", 0));
        transport.feed(fieldUpdateFrame("g1", 1));
        transport.feed(fieldUpdateFrame("h1", 0));
        assertFalse(
                "rook squares of a castling guide must not count as a deviation",
                listener.guideDeviated.await(300, TimeUnit.MILLISECONDS));

        transport.feed(fieldUpdateFrame("f1", 1));
        assertTrue(listener.guidanceComplete.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        assertFalse(listener.guideDeviated.await(100, TimeUnit.MILLISECONDS));
    }
}
