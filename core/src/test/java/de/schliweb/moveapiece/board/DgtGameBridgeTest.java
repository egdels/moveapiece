/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.pegasus.core.protocol.PegasusCommands;
import de.schliweb.pegasus.core.protocol.PieceCodes;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.TransportError;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;

/**
 * Drives {@link DgtGameBridge} and its {@link DgtBoardAdapter} through a {@link FakeTransport} with
 * the classic DGT serial messages: the start sequence, the board dump and field updates read into
 * moves, a board standing the other way round, and an engine move that the board cannot light.
 */
public class DgtGameBridgeTest {

    private static final long TIMEOUT_SECONDS = 5;
    private static final int BOARD_DUMP = 0x86;
    private static final int FIELD_UPDATE = 0x8E;

    private final TestMainThread main = new TestMainThread();
    private final FakeTransport transport = new FakeTransport();
    private final RecordingListener listener = new RecordingListener();

    @After
    public void stopMainThread() {
        main.close();
    }

    private static class RecordingListener implements ChessnutGameBridge.Listener {
        final CountDownLatch connected = new CountDownLatch(1);
        final LinkedBlockingQueue<String> events = new LinkedBlockingQueue<>();

        @Override
        public void onConnectionStateChanged(ConnectionState state) {
            if (state == ConnectionState.CONNECTED) {
                connected.countDown();
            }
        }

        @Override
        public void onTransportError(TransportError error, String detail) {}

        @Override
        public void onBatteryStatus(int percent, BatteryLevel level) {
            events.add("battery");
        }

        @Override
        public void onNewGameButton() {
            events.add("newGame");
        }

        @Override
        public void onPhysicalMoveConfirmed(String uci) {
            events.add("move:" + uci);
        }

        @Override
        public void onBoardMismatch(boolean mismatched) {
            events.add("mismatch:" + mismatched);
        }

        @Override
        public void onEngineMoveGuidanceComplete() {
            events.add("guidanceComplete");
        }

        @Override
        public void onGuideDeviation(boolean deviating) {}

        @Override
        public void onIllegalPlacement() {}
    }

    /** The 64 squares of the starting position in the board's numbering (a8 first). */
    private static byte[] startSquares() {
        byte[] squares = new byte[64];
        byte[] back = {
            PieceCodes.WROOK,
            PieceCodes.WKNIGHT,
            PieceCodes.WBISHOP,
            PieceCodes.WQUEEN,
            PieceCodes.WKING,
            PieceCodes.WBISHOP,
            PieceCodes.WKNIGHT,
            PieceCodes.WROOK
        };
        for (int file = 0; file < 8; file++) {
            squares[file] = (byte) (back[file] + 6);
            squares[8 + file] = PieceCodes.BPAWN;
            squares[48 + file] = PieceCodes.WPAWN;
            squares[56 + file] = back[file];
        }
        return squares;
    }

    private static byte[] reversed(byte[] squares) {
        byte[] out = new byte[64];
        for (int i = 0; i < 64; i++) {
            out[63 - i] = squares[i];
        }
        return out;
    }

    private static byte[] dump(byte[] squares) {
        byte[] frame = new byte[67];
        frame[0] = (byte) BOARD_DUMP;
        frame[1] = 0;
        frame[2] = 67;
        System.arraycopy(squares, 0, frame, 3, 64);
        return frame;
    }

    private static byte[] field(int square, int piece) {
        return new byte[] {(byte) FIELD_UPDATE, 0, 5, (byte) square, (byte) piece};
    }

    private static int index(String square) {
        return (7 - (square.charAt(1) - '1')) * 8 + (square.charAt(0) - 'a');
    }

    private DgtGameBridge connectedBridge() throws InterruptedException {
        DgtGameBridge[] ref = new DgtGameBridge[1];
        main.runSync(
                () -> {
                    ref[0] = new DgtGameBridge(transport, main, listener);
                    ref[0].connect("/dev/bus/usb/001/002");
                });
        assertTrue(listener.connected.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        return ref[0];
    }

    private byte[] nextWrite() throws InterruptedException {
        return transport.written.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    private String nextMove() throws InterruptedException {
        String event = listener.events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        while (event != null && !event.startsWith("move:")) {
            event = listener.events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
        return event;
    }

    @Test
    public void connect_resetsAsksForTheBoardThenForEveryChange() throws InterruptedException {
        connectedBridge();

        assertArrayEquals(PegasusCommands.encodeReset(), nextWrite());
        assertArrayEquals(PegasusCommands.encodeTrademarkRequest(), nextWrite());
        assertArrayEquals(PegasusCommands.encodeBoardStateRequest(), nextWrite());
        assertArrayEquals(PegasusCommands.encodeUpdateMode(), nextWrite());
    }

    @Test
    public void aDgt3000OnTheBoardsCable_answersAndShowsTheTimes() throws InterruptedException {
        DgtGameBridge bridge = connectedBridge();
        main.runSync(() -> bridge.clock().setOnFound(() -> {}));
        for (int i = 0; i < 4; i++) {
            nextWrite(); // the start sequence
        }
        // Once the board has answered, whether a clock hangs on its cable.
        transport.feed(DgtGameBridge.SERIAL, dump(startSquares()));
        assertArrayEquals(DgtClock.command(0x09), nextWrite());
        // The clock's answer to the question for its version, 2.1, as the board passes it on.
        transport.feed(
                DgtGameBridge.SERIAL,
                new byte[] {(byte) 0x8D, 0, 10, 0x0A, 0x10, 0x09, 0x0A, 0x21, 0, 0});
        String[] name = new String[1];
        for (int tries = 0; tries < 50 && name[0] == null; tries++) {
            main.runSync(() -> name[0] = bridge.clock().name());
            Thread.sleep(20);
        }
        assertEquals("DGT3000", name[0]);
        main.runSync(
                () ->
                        bridge.clock()
                                .showTimes(
                                        300_000,
                                        300_000,
                                        de.schliweb.pegasus.core.chess.PieceColor.WHITE));
        assertArrayEquals(DgtClock.command(0x0A, 0, 5, 0, 0, 5, 0, 0x01), nextWrite());
    }

    @Test
    public void aMovePlayedOnTheBoard_isConfirmedWithItsUci() throws InterruptedException {
        DgtGameBridge bridge = connectedBridge();
        main.runSync(bridge::resetForNewGame);

        // The dump in two pieces, as a serial line may deliver it.
        byte[] dump = dump(startSquares());
        transport.feed(DgtGameBridge.SERIAL, Arrays.copyOfRange(dump, 0, 20));
        transport.feed(DgtGameBridge.SERIAL, Arrays.copyOfRange(dump, 20, dump.length));
        transport.feed(DgtGameBridge.SERIAL, field(index("e2"), PieceCodes.EMPTY));
        transport.feed(DgtGameBridge.SERIAL, field(index("e4"), PieceCodes.WPAWN));

        assertEquals("move:e2e4", nextMove());
        boolean[] inSync = new boolean[1];
        main.runSync(() -> inSync[0] = bridge.isBoardInSync());
        assertTrue(inSync[0]);
    }

    @Test
    public void aBoardStandingTheOtherWayRound_isReadTheRightWayRound()
            throws InterruptedException {
        DgtGameBridge bridge = connectedBridge();
        main.runSync(bridge::resetForNewGame);

        transport.feed(DgtGameBridge.SERIAL, dump(reversed(startSquares())));
        transport.feed(DgtGameBridge.SERIAL, field(63 - index("g1"), PieceCodes.EMPTY));
        transport.feed(DgtGameBridge.SERIAL, field(63 - index("f3"), PieceCodes.WKNIGHT));

        assertEquals("move:g1f3", nextMove());
    }

    @Test
    public void piecesTheGameDoesNotKnow_countAsEmptySquares() throws InterruptedException {
        DgtGameBridge bridge = connectedBridge();
        main.runSync(bridge::resetForNewGame);

        byte[] squares = startSquares();
        squares[index("e4")] = 0x0D; // a marker piece some boards know
        transport.feed(DgtGameBridge.SERIAL, dump(squares));
        transport.feed(DgtGameBridge.SERIAL, field(index("d2"), PieceCodes.EMPTY));
        transport.feed(DgtGameBridge.SERIAL, field(index("d4"), PieceCodes.WPAWN));

        assertEquals("move:d2d4", nextMove());
    }

    @Test
    public void anEngineMove_isWaitedForOnTheBoardWithoutAnyLightCommand()
            throws InterruptedException {
        DgtGameBridge bridge = connectedBridge();
        DgtBoardAdapter adapter = new DgtBoardAdapter(bridge);
        main.runSync(bridge::resetForNewGame);
        transport.feed(DgtGameBridge.SERIAL, dump(startSquares()));
        transport.feed(DgtGameBridge.SERIAL, field(index("e2"), PieceCodes.EMPTY));
        transport.feed(DgtGameBridge.SERIAL, field(index("e4"), PieceCodes.WPAWN));
        assertEquals("move:e2e4", nextMove());
        for (int i = 0; i < 4; i++) {
            nextWrite(); // the start sequence; no clock is looked for where none is used
        }
        assertNull(transport.written.poll());

        boolean[] active = new boolean[1];
        main.runSync(
                () -> {
                    adapter.guideEngineMove("e7e5");
                    active[0] = adapter.isGuideActive();
                });
        assertTrue(active[0]);
        transport.feed(DgtGameBridge.SERIAL, field(index("e7"), PieceCodes.EMPTY));
        transport.feed(DgtGameBridge.SERIAL, field(index("e5"), PieceCodes.BPAWN));

        String event = listener.events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        while (event != null && !event.equals("guidanceComplete")) {
            event = listener.events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
        assertEquals("guidanceComplete", event);
        main.runSync(() -> active[0] = adapter.isGuideActive());
        assertFalse(active[0]);
        // Nothing was sent to light a square: the board has no lights.
        assertNull(transport.written.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    public void theAdapter_isTheUsbBoardWithoutSoundsOrPendingChoices() {
        DgtBoardAdapter adapter = new DgtBoardAdapter(new DgtGameBridge(transport, main, listener));
        assertEquals(BoardType.DGT_USB, adapter.type());
        assertFalse(adapter.playMoveSound(true, true, true));
        assertTrue(adapter.canLoadPhysicalPosition());
        assertEquals(-1, adapter.pendingCaptureSquare());
        assertFalse(BoardType.DGT_USB.isBluetooth());
    }
}
