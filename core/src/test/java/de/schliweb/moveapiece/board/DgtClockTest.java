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

import de.schliweb.pegasus.core.chess.PieceColor;
import de.schliweb.pegasus.core.protocol.PegasusFrame;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class DgtClockTest {

    /** Delayed actions wait until {@link #fire} runs them. */
    private static final class Later implements BoardScheduler {
        final List<Runnable> waiting = new ArrayList<>();

        @Override
        public void post(Runnable action) {
            action.run();
        }

        @Override
        public Task postDelayed(Runnable action, long delayMs) {
            waiting.add(action);
            return () -> waiting.remove(action);
        }

        @Override
        public void shutdown() {
            waiting.clear();
        }

        void fire() {
            for (Runnable action : new ArrayList<>(waiting)) {
                waiting.remove(action);
                action.run();
            }
        }
    }

    private final List<byte[]> sent = new ArrayList<>();
    private final Later later = new Later();
    private final long[] now = {0};
    private final DgtClock clock = new DgtClock(sent::add, later, () -> now[0]);

    @org.junit.Before
    public void lookForIt() {
        clock.setOnFound(() -> {});
    }

    /** The board's message with the clock's answer to {@code command}, the other way round. */
    private static PegasusFrame answer(int command, int data) {
        byte[] m = new byte[7];
        m[0] = (byte) (0x0A | ((data & 0x80) >> 3));
        m[1] = 0x10;
        m[2] = (byte) (command & 0x7F);
        m[3] = (byte) (0x0A | ((command & 0x80) >> 2));
        m[4] = (byte) (data & 0x7F);
        return new PegasusFrame(DgtClock.BWTIME, m);
    }

    private static PegasusFrame garbled() {
        byte[] m = {0x0A, 0x11, 0x0A, 0x0A, 0, 0, 0};
        return new PegasusFrame(DgtClock.BWTIME, m);
    }

    private void found(int version) {
        clock.onConnected();
        assertArrayEquals(DgtClock.command(0x09), sent.get(sent.size() - 1));
        clock.onFrame(answer(0x09, version));
    }

    @Test
    public void aDgt3000AnswersWithVersionTwo() {
        int[] calls = {0};
        clock.setOnFound(() -> calls[0]++);
        found(0x21);
        assertEquals("DGT3000", clock.name());
        assertEquals(1, calls[0]);
    }

    @Test
    public void anOlderVersionIsADgtXl() {
        found(0x12);
        assertEquals("DGT XL", clock.name());
    }

    @Test
    public void withoutAnAnswerTheClocksMessagesAreTriedThenTheBoardGoesBack() {
        clock.onConnected();
        assertEquals(1, sent.size());
        later.fire();
        assertArrayEquals(DgtClock.UPDATE_WITH_CLOCK, sent.get(1));
        assertArrayEquals(DgtClock.command(0x09), sent.get(2));
        later.fire();
        assertArrayEquals(DgtClock.UPDATE_BOARD, sent.get(3));
        assertEquals(4, sent.size());
        later.fire();
        assertEquals(4, sent.size());
        assertNull(clock.name());
    }

    @Test
    public void aClockAnsweringOnlyWithItsMessagesOnKeepsThatMode() {
        clock.onConnected();
        later.fire();
        clock.onFrame(answer(0x09, 0x21));
        assertEquals("DGT3000", clock.name());
        later.fire();
        assertEquals(3, sent.size()); // never back to the usual mode
    }

    @Test
    public void withoutAnAnswerThereIsNoClockAndNothingIsSent() {
        clock.onConnected();
        later.fire();
        later.fire();
        sent.clear();
        clock.showTimes(60_000, 60_000, PieceColor.WHITE);
        clock.showMove("Nf3", "g1f3", 1, PieceColor.WHITE);
        assertNull(clock.name());
        assertTrue(sent.isEmpty());
    }

    @Test
    public void timesGoOutWhiteOnTheLeftAndOneCommandAtATime() {
        found(0x21);
        sent.clear();
        clock.showTimes(3_725_001, 59_000, PieceColor.BLACK);
        // 1:02:06 (a started second counts) on the left, 0:00:59 on the right, which runs.
        assertEquals(1, sent.size());
        assertArrayEquals(DgtClock.command(0x0A, 1, 2, 6, 0, 0, 59, 0x02), sent.get(0));
        clock.onFrame(answer(0x0A, 0));
        assertEquals(2, sent.size());
        assertArrayEquals(DgtClock.command(0x03), sent.get(1));
    }

    @Test
    public void blackOnTheLeftIfSoPlaced() {
        found(0x21);
        clock.setWhiteLeft(false);
        sent.clear();
        clock.showTimes(10_000, 20_000, PieceColor.WHITE);
        assertArrayEquals(DgtClock.command(0x0A, 0, 0, 20, 0, 0, 10, 0x02), sent.get(0));
    }

    @Test
    public void aMoveStaysInSightUntilItIsMadeOnTheBoard() {
        found(0x21);
        sent.clear();
        clock.showMove("Nf3", "g1f3", 1, PieceColor.WHITE);
        assertArrayEquals(DgtClock.asciiText("1.Nf3"), sent.get(0));
        clock.onFrame(answer(0x0C, 0));
        clock.showTimes(600_000, 600_000, null);
        clock.onFrame(answer(0x0A, 0));
        // The player's time starts while the move is still to be made: set, but the text stays.
        clock.showTimes(600_000, 600_000, PieceColor.BLACK);
        clock.onFrame(answer(0x0A, 0));
        assertEquals(3, sent.size());
        clock.endMove();
        assertArrayEquals(DgtClock.command(0x03), sent.get(3));
    }

    @Test
    public void endMoveOnlyAfterAMove() {
        found(0x21);
        sent.clear();
        clock.endMove();
        assertTrue(sent.isEmpty());
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        clock.onFrame(answer(0x0C, 0));
        clock.endMove();
        assertArrayEquals(DgtClock.command(0x03), sent.get(sent.size() - 1));
    }

    @Test
    public void aCommandWithoutAnswerDoesNotHoldUpTheNext() {
        found(0x21);
        sent.clear();
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        clock.endMove();
        assertEquals(1, sent.size());
        later.fire();
        assertEquals(2, sent.size());
    }

    @Test
    public void aGarbledCommandIsSentOnceMore() {
        found(0x21);
        sent.clear();
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        clock.onFrame(garbled());
        assertEquals(2, sent.size());
        assertArrayEquals(sent.get(0), sent.get(1));
        clock.onFrame(garbled()); // not a third time
        assertEquals(2, sent.size());
    }

    /** A DGT3000's answer to a set-and-run, as one through a Chessconnect Adapter gives it. */
    private static PegasusFrame setAndRunTaken() {
        byte[] m = {0x0A, 0x40, 0x00, 0x0A, 0, 0, 0};
        return new PegasusFrame(DgtClock.BWTIME, m);
    }

    @Test
    public void aSetAndRunAnsweredWith0x40IsTakenAndTheNextGoesAtOnce() {
        found(0x22);
        sent.clear();
        clock.showTimes(60_000, 30_000, PieceColor.WHITE);
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        assertEquals(1, sent.size());
        clock.onFrame(setAndRunTaken());
        // Not sent once more: the next command follows.
        assertEquals(2, sent.size());
        assertEquals(0x0A, sent.get(0)[3] & 0xFF);
        assertFalse(java.util.Arrays.equals(sent.get(0), sent.get(1)));
    }

    @Test
    public void anotherCommandAnsweredWith0x40IsStillSentOnceMore() {
        found(0x22);
        sent.clear();
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        clock.onFrame(setAndRunTaken());
        assertEquals(2, sent.size());
        assertArrayEquals(sent.get(0), sent.get(1));
    }

    @Test
    public void theXlShowsTheSquares() {
        found(0x12);
        sent.clear();
        clock.showMove("Nf3", "g1f3", 1, PieceColor.WHITE);
        // "g1 f3 ": right to left in each half of three places.
        assertArrayEquals(
                DgtClock.command(0x01, 0x00, 0x06, 0x3D, 0x00, 0x4F, 0x71, 0, 0), sent.get(0));
    }

    @Test
    public void moveTexts() {
        assertEquals("12.Nf3", DgtClock.moveText("Nf3", 12, PieceColor.WHITE));
        assertEquals("12...Nf3", DgtClock.moveText("Nf3", 12, PieceColor.BLACK));
        assertEquals("12..Nxe4", DgtClock.moveText("Nxe4", 12, PieceColor.BLACK));
        assertEquals("exd8=Q+", DgtClock.moveText("exd8=Q+", 40, PieceColor.WHITE));
    }

    @Test
    public void timesAreCapped() {
        assertArrayEquals(new int[] {9, 59, 59}, DgtClock.hms(50L * 3600_000));
        assertArrayEquals(new int[] {0, 0, 0}, DgtClock.hms(-5));
    }

    @Test
    public void nobodyLooksForAClockWhereItIsNotUsed() {
        DgtClock unused = new DgtClock(sent::add, later);
        unused.onConnected();
        unused.onNewGame();
        assertTrue(sent.isEmpty());
    }

    @Test
    public void notInTheModeForComputersCountsAsNoAnswer() {
        clock.onConnected();
        clock.onFrame(answer(0x90, 0));
        assertArrayEquals(DgtClock.UPDATE_WITH_CLOCK, sent.get(1));
        assertArrayEquals(DgtClock.command(0x09), sent.get(2));
        clock.onFrame(answer(0x90, 0));
        assertArrayEquals(DgtClock.UPDATE_BOARD, sent.get(3));
        assertEquals(4, sent.size());
        assertTrue(later.waiting.isEmpty());
    }

    @Test
    public void garbledTwiceDuringTheSearchGoesOn() {
        clock.onConnected();
        clock.onFrame(garbled());
        clock.onFrame(garbled());
        assertArrayEquals(DgtClock.UPDATE_WITH_CLOCK, sent.get(2));
    }

    @Test
    public void aNewGameLooksAgainForAClockNotFound() {
        clock.onConnected();
        later.fire();
        later.fire();
        sent.clear();
        clock.onNewGame();
        assertArrayEquals(DgtClock.command(0x09), sent.get(0));
        clock.onFrame(answer(0x09, 0x21));
        assertEquals("DGT3000", clock.name());
    }

    @Test
    public void aNewGameTakesAMoveShownAway() {
        found(0x21);
        clock.showMove("Qxf2", "d4f2", 23, PieceColor.BLACK);
        clock.onFrame(answer(0x0C, 0));
        sent.clear();
        clock.onNewGame();
        assertArrayEquals(DgtClock.command(0x03), sent.get(0));
    }

    @Test
    public void anAnswerToAnotherCommandDoesNotLetTheNextOneGo() {
        found(0x21);
        sent.clear();
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        clock.endMove();
        clock.onFrame(answer(0x88, 0)); // a button pressed on the clock
        assertEquals(1, sent.size());
        clock.onFrame(answer(0x0C, 0));
        assertEquals(2, sent.size());
    }

    @Test
    public void timesAreWorkedOutWhenTheyGoOut() {
        found(0x21);
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        sent.clear();
        clock.showTimes(60_000, 30_000, PieceColor.WHITE); // at 0 s, waits for the move's answer
        now[0] = 1_500;
        later.fire(); // no answer to the move
        assertArrayEquals(DgtClock.command(0x0A, 0, 0, 59, 0, 0, 30, 0x01), sent.get(0));
    }

    @Test
    public void newerTimesReplaceThoseNotYetSent() {
        found(0x21);
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK);
        sent.clear();
        clock.showTimes(60_000, 30_000, PieceColor.WHITE);
        clock.showTimes(50_000, 30_000, PieceColor.BLACK);
        clock.onFrame(answer(0x0C, 0));
        assertArrayEquals(DgtClock.command(0x0A, 0, 0, 50, 0, 0, 30, 0x02), sent.get(0));
        clock.onFrame(answer(0x0A, 0));
        assertEquals(1, sent.size()); // the move stays in sight: no end of the message
    }

    @Test
    public void stopHoldsTheTimesWhereTheyAre() {
        found(0x21);
        clock.showTimes(60_000, 30_000, PieceColor.WHITE);
        clock.onFrame(answer(0x0A, 0));
        clock.onFrame(answer(0x03, 0));
        sent.clear();
        now[0] = 10_000;
        clock.stop();
        assertArrayEquals(DgtClock.command(0x0A, 0, 0, 50, 0, 0, 30, 0x04), sent.get(0));
    }

    @Test
    public void anAnswerAfterTheSearchGaveUpTurnsTheClocksMessagesBackOn() {
        clock.onConnected();
        later.fire();
        later.fire();
        assertArrayEquals(DgtClock.UPDATE_BOARD, sent.get(sent.size() - 1));
        clock.onFrame(answer(0x09, 0x21));
        assertEquals("DGT3000", clock.name());
        assertArrayEquals(DgtClock.UPDATE_WITH_CLOCK, sent.get(sent.size() - 1));
    }

    @Test
    public void endsOfMessagesDoNotPileUpWithoutAnswers() {
        found(0x21);
        clock.showMove("e5", "e7e5", 1, PieceColor.BLACK); // goes out, no answer comes
        sent.clear();
        clock.endMove();
        for (int i = 0; i < 5; i++) {
            clock.showTimes(60_000 - i, 60_000, PieceColor.WHITE);
        }
        later.fire();
        later.fire();
        later.fire();
        // The newest times and one end; then nothing is left.
        assertEquals(2, sent.size());
        assertArrayEquals(DgtClock.command(0x03), sent.get(1));
    }

    @Test
    public void otherMessagesAreNotTheClocks() {
        assertFalse(clock.onFrame(new PegasusFrame(0x8E, new byte[] {0, 5})));
        assertTrue(
                clock.onFrame(new PegasusFrame(DgtClock.BWTIME, new byte[] {1, 2, 3, 4, 5, 6, 7})));
    }
}
