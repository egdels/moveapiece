/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import org.junit.Test;

public class GameClockTest {

    private static final TimeControl TEN = new TimeControl(10, 0);
    private static final TimeControl WITH_INCREMENT = new TimeControl(15, 10);

    @Test
    public void timeControl_keyRoundTripsAndRejectsNonsense() {
        assertEquals("15+10", WITH_INCREMENT.key());
        assertEquals(WITH_INCREMENT, TimeControl.fromKey("15+10"));
        assertEquals("900+10", WITH_INCREMENT.pgnTag());
        assertNull(TimeControl.fromKey(null));
        assertNull(TimeControl.fromKey(""));
        assertNull(TimeControl.fromKey("0+0"));
        assertNull(TimeControl.fromKey("5+-1"));
        assertNull(TimeControl.fromKey("x+1"));
        assertNull(TimeControl.fromKey("5"));
    }

    @Test
    public void timeControl_choicesStartWithNoClock() {
        assertEquals(0, TimeControl.choiceIndex(null));
        assertEquals(0, TimeControl.choiceIndex(new TimeControl(7, 0)));
        assertEquals(2, TimeControl.choiceIndex(TEN));
        assertNull(TimeControl.ofChoice(0));
        assertEquals(TEN, TimeControl.ofChoice(2));
        assertNull(TimeControl.ofChoice(TimeControl.PRESETS.size() + 1));
        assertNull(TimeControl.ofChoice(-1));
    }

    @Test
    public void chessClock_runsForOneSideAndAddsIncrementOnItsMove() {
        ChessClock clock = new ChessClock(WITH_INCREMENT);
        clock.start(Side.WHITE, 0);
        assertEquals(900_000 - 4_000, clock.remaining(Side.WHITE, 4_000));
        assertEquals(900_000, clock.remaining(Side.BLACK, 4_000));
        clock.moved(Side.WHITE, 4_000);
        assertEquals(900_000 - 4_000 + 10_000, clock.remaining(Side.WHITE, 9_000));
        assertEquals(Side.BLACK, clock.running());
        assertEquals(900_000 - 5_000, clock.remaining(Side.BLACK, 9_000));
    }

    @Test
    public void chessClock_noIncrementForAMoveMadeWhileStanding() {
        ChessClock clock = new ChessClock(WITH_INCREMENT);
        clock.moved(Side.WHITE, 1_000);
        assertEquals(900_000, clock.remaining(Side.WHITE, 1_000));
        assertEquals(Side.BLACK, clock.running());
    }

    @Test
    public void chessClock_flagsTheSideOutOfTimeAndStands() {
        ChessClock clock = new ChessClock(new TimeControl(5, 0));
        clock.start(Side.BLACK, 0);
        clock.settle(300_001);
        assertEquals(Side.BLACK, clock.flagged());
        assertNull(clock.running());
        assertEquals(0, clock.remaining(Side.BLACK, 400_000));
        clock.start(Side.WHITE, 400_000);
        assertNull(clock.running());
    }

    @Test
    public void chessClock_keyComesBackStanding() {
        ChessClock clock = new ChessClock(TEN);
        clock.start(Side.WHITE, 0);
        String key = clock.toKey(2_500);
        assertEquals("10+0;597500;600000;", key);
        ChessClock back = ChessClock.fromKey(key);
        assertNull(back.running());
        assertEquals(597_500, back.remaining(Side.WHITE, 99_999));
        assertEquals(Side.BLACK, ChessClock.fromKey("5+0;100;0;b").flagged());
        assertNull(ChessClock.fromKey("10+0;1;2"));
        assertNull(ChessClock.fromKey("10+0;-1;2;"));
        assertNull(ChessClock.fromKey("10+0;1;2;x"));
        assertNull(ChessClock.fromKey("nope;1;2;"));
    }

    @Test
    public void gameClock_startsWithThePlayersFirstMove() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.BLACK); // Stockfish plays White
        clock.update(game, true, 0);
        assertNull(clock.running());
        game.applyUciMove("e2e4"); // the opponent's first move starts nothing
        clock.update(game, true, 1_000);
        assertNull(clock.running());
        game.applyUciMove("e7e5");
        clock.update(game, true, 5_000);
        assertEquals(Side.WHITE, clock.running());
        assertEquals(600_000, clock.remaining(Side.BLACK, 5_000));
        assertEquals(600_000 - 2_000, clock.remaining(Side.WHITE, 7_000));
    }

    @Test
    public void gameClock_countsEachMoveWithItsIncrement() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        assertEquals(Side.BLACK, clock.running());
        game.applyUciMove("e7e5");
        clock.update(game, true, 3_000);
        assertEquals(900_000 - 3_000 + 10_000, clock.remaining(Side.BLACK, 3_000));
        game.applyUciMove("g1f3");
        clock.update(game, true, 7_000);
        assertEquals(900_000 - 4_000 + 10_000, clock.remaining(Side.WHITE, 7_000));
        assertEquals(900_000 - 3_000 + 10_000, clock.remaining(Side.BLACK, 7_000));
    }

    @Test
    public void gameClock_standsAtAnEarlierPositionAndWhenNotGoing() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        clock.update(game, true, 0);
        clock.update(game, true, 1_000);
        assertEquals(Side.WHITE, clock.running());
        game.undoLastMove();
        clock.update(game, true, 2_000);
        assertNull(clock.running());
        game.redoMove();
        clock.update(game, true, 10_000);
        // Back at the end: the move redone was no move made, and the time looked away was free.
        assertEquals(Side.WHITE, clock.running());
        assertEquals(600_000 - 2_000, clock.remaining(Side.WHITE, 10_000));
        clock.update(game, false, 11_000);
        assertNull(clock.running());
        assertEquals(600_000 - 3_000, clock.remaining(Side.WHITE, 60_000));
    }

    @Test
    public void gameClock_runsForThePlayerAtAnEarlierPositionToo() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        clock.update(game, true, 0);
        for (String uci : new String[] {"e2e4", "e7e5", "g1f3", "b8c6"}) {
            game.applyUciMove(uci);
            clock.update(game, true, 0);
        }
        long before = clock.remaining(Side.WHITE, 0);
        game.undoLastMove();
        game.undoLastMove(); // back to White to move after 1. e4 e5, as Undo against an engine
        clock.update(game, true, 1_000);
        assertEquals(Side.WHITE, clock.running());
        clock.update(game, true, 4_000);
        // It never stopped: White was to move before Undo and after it.
        assertEquals(before - 4_000, clock.remaining(Side.WHITE, 4_000));
        // Redoing the player's own move is no move made: no increment for it.
        game.redoMove();
        clock.update(game, true, 4_000);
        assertNull(clock.running()); // the opponent to move at an earlier position
        game.redoMove();
        clock.update(game, true, 4_000);
        assertEquals(before - 4_000, clock.remaining(Side.WHITE, 4_000));
        assertEquals(Side.WHITE, clock.running());
    }

    @Test
    public void gameClock_aMoveAtAnEarlierPositionCountsWithItsIncrement() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        clock.update(game, true, 0);
        for (String uci : new String[] {"e2e4", "e7e5", "g1f3", "b8c6"}) {
            game.applyUciMove(uci);
            clock.update(game, true, 0);
        }
        long before = clock.remaining(Side.WHITE, 0);
        game.undoLastMove();
        game.undoLastMove();
        clock.update(game, true, 0);
        game.applyUciMove("d2d4"); // another move: the line after it is dropped
        clock.update(game, true, 2_000);
        assertEquals(before - 2_000 + 10_000, clock.remaining(Side.WHITE, 2_000));
        assertEquals(Side.BLACK, clock.running());
    }

    @Test
    public void gameClock_redoneMoveAtTheEndGetsNoIncrement() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        game.applyUciMove("e7e5");
        clock.update(game, true, 0);
        game.applyUciMove("g1f3"); // Black to move at the end, the engine thinking
        clock.update(game, true, 1_000);
        long white = clock.remaining(Side.WHITE, 1_000);
        game.undoLastMove();
        clock.update(game, true, 1_000);
        game.redoMove();
        clock.update(game, true, 1_000);
        assertEquals(white, clock.remaining(Side.WHITE, 1_000));
        assertEquals(Side.BLACK, clock.running());
    }

    @Test
    public void gameClock_reportsTheFlagFallOnce() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(new TimeControl(5, 0), Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        assertFalse(clock.update(game, true, 299_999));
        assertTrue(clock.update(game, true, 300_000));
        assertEquals(Side.BLACK, clock.flagged());
        assertFalse(clock.update(game, true, 400_000));
        GameClock back = GameClock.fromKey(clock.toKey(500_000), Side.WHITE);
        assertEquals(Side.BLACK, back.flagged());
        assertNull(GameClock.fromKey(null, Side.WHITE));
    }

    @Test
    public void gameClock_standsOnceTheGameIsOver() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.BLACK);
        clock.update(game, true, 0);
        for (String uci : new String[] {"f2f3", "e7e5", "g2g4"}) {
            game.applyUciMove(uci);
            clock.update(game, true, 0);
        }
        game.applyUciMove("d8h4"); // mate
        clock.update(game, true, 1_000);
        assertNull(clock.running());
        assertNull(clock.flagged());
    }

    @Test
    public void cannotMate_clearCasesOnly() {
        ChessGame game = new ChessGame();
        game.loadFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1");
        assertTrue(game.cannotMate(Side.WHITE));
        game.loadFen("4k3/8/8/8/8/8/8/3NK3 w - - 0 1");
        assertTrue(game.cannotMate(Side.WHITE));
        game.loadFen("4k3/8/8/8/8/8/3r4/3NK3 w - - 0 1");
        assertFalse(game.cannotMate(Side.WHITE)); // the rook can block its own king
        game.loadFen("4k3/8/8/8/8/8/8/2B1KB2 w - - 0 1");
        assertFalse(game.cannotMate(Side.WHITE)); // bishops on both colours
        game.loadFen("4k3/8/8/8/8/8/8/2B1K1B1 w - - 0 1");
        assertTrue(game.cannotMate(Side.WHITE)); // c1 and g1: both dark
        game.loadFen("4k3/8/8/8/8/8/8/4KR2 w - - 0 1");
        assertFalse(game.cannotMate(Side.WHITE));
        assertTrue(game.cannotMate(Side.BLACK));
    }

    @Test
    public void drawnOnTime_whenTheOtherSideCannotMate() {
        assertEquals("1/2-1/2", flagFallAfter("4k3/4p3/8/8/8/8/8/4K3 w - - 0 1"));
        assertEquals("1-0", flagFallAfter("4k3/4p3/8/8/8/8/4P3/4K3 w - - 0 1"));
    }

    /** White plays Kd2 in {@code fen}, then Black's time runs out: the result. */
    private static String flagFallAfter(String fen) {
        ChessGame game = new ChessGame();
        game.loadFen(fen);
        GameClock clock = new GameClock(new TimeControl(5, 0), Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e1d2");
        clock.update(game, true, 0);
        assertTrue(clock.update(game, true, 300_000));
        GameClock back = GameClock.fromKey(clock.toKey(300_000), Side.WHITE);
        assertEquals(clock.drawnOnTime(), back.drawnOnTime());
        assertEquals(clock.forfeitResult(), back.forfeitResult());
        return clock.forfeitResult();
    }

    @Test
    public void text_countsAStartedSecond() {
        assertEquals("10:00", GameClock.text(600_000));
        assertEquals("4:07", GameClock.text(246_001));
        assertEquals("0:01", GameClock.text(1));
        assertEquals("0:00", GameClock.text(0));
    }

    @Test
    public void pgn_namesTheTimeControlAndAForfeit() {
        ChessGame game = new ChessGame();
        game.applyUciMove("e2e4");
        String pgn = game.toFullPgn("?", "Maia 1500", WITH_INCREMENT, "0-1");
        assertTrue(pgn.contains("[Result \"0-1\"]\n[TimeControl \"900+10\"]\n"));
        assertTrue(pgn.contains("[Termination \"time forfeit\"]"));
        assertTrue(pgn.trim().endsWith("1. e4 0-1"));
        pgn = game.toFullPgn("?", "Maia 1500", WITH_INCREMENT, null);
        assertTrue(pgn.contains("[Result \"*\"]"));
        assertFalse(pgn.contains("Termination"));
    }

    @Test
    public void gameClock_standsAtAnEarlierPositionOfAFinishedGame() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.WHITE);
        clock.update(game, true, 0);
        for (String uci : "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7".split(" ")) {
            assertTrue(game.applyUciMove(uci));
            clock.update(game, true, 1_000);
        }
        assertTrue(game.isCheckmate());
        game.jumpToPly(4); // White to move, before the mate
        clock.update(game, true, 1_000);
        assertNull(clock.running());
        assertFalse(clock.update(game, true, 5_000_000));
        // Another move leaves the finished line: the game goes on, and so does the clock.
        assertTrue(game.applyUciMove("g1f3"));
        clock.update(game, true, 5_000_000);
        assertEquals(Side.BLACK, clock.running());
    }

    @Test
    public void drawnOnTime_judgesTheEndOfTheLineNotTheEarlierPositionShown() {
        // Black's last pawn is taken: at the end a bare king, two moves earlier not.
        ChessGame game = new ChessGame();
        game.loadFen("4k3/8/8/8/8/3p4/4P3/4K3 w - - 0 1");
        GameClock clock = new GameClock(new TimeControl(5, 0), Side.WHITE);
        clock.update(game, true, 0);
        for (String uci : "e2d3 e8e7".split(" ")) {
            assertTrue(game.applyUciMove(uci));
            clock.update(game, true, 0);
        }
        game.jumpToPly(0);
        clock.update(game, true, 0);
        assertEquals(Side.WHITE, clock.running());
        assertTrue(clock.update(game, true, 300_000));
        assertEquals("1/2-1/2", clock.forfeitResult());
        assertTrue(game.canRedo()); // looking back cost the game nothing
    }

    @Test
    public void gameClock_opponentsMoveWhileStandingKeepsItsIncrement() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        clock.update(game, false, 3_000); // the app goes to the background
        game.applyUciMove("e7e5");
        clock.update(game, false, 60_000);
        assertNull(clock.running());
        assertEquals(900_000 - 3_000 + 10_000, clock.remaining(Side.BLACK, 60_000));
        assertEquals(900_000, clock.remaining(Side.WHITE, 60_000));
    }

    @Test
    public void gameClock_timeSinceAPauseInThePastDoesNotCount() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.BLACK);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        clock.update(game, true, 0);
        clock.update(game, true, 2_000);
        clock.pause(2_000);
        assertFalse(clock.update(game, true, 3_600_000));
        assertEquals(598_000, clock.remaining(Side.WHITE, 3_600_000));
        assertEquals(Side.WHITE, clock.running());
    }

    @Test
    public void keysBeyondReasonAreNotRead() {
        assertNull(TimeControl.fromKey("40000000+0"));
        assertNull(TimeControl.fromKey("5+40000000"));
        assertNull(ChessClock.fromKey("5+0;" + Long.MAX_VALUE + ";1;"));
    }

    /** A game with a move of each side, the opponent's still to be made on the board. */
    private static ChessGame answered(GameClock clock) {
        ChessGame game = new ChessGame();
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        game.applyUciMove("e7e5");
        clock.update(game, true, true, 1_000);
        return game;
    }

    @Test
    public void gameClock_bothStandWhileTheOpponentsMoveIsMadeOnTheBoard() {
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        ChessGame game = answered(clock);
        assertNull(clock.running());
        assertTrue(clock.isCarryingOut());
        clock.update(game, true, true, 4_000);
        assertNull(clock.running());
        clock.update(game, true, false, 4_500); // now it stands there
        assertFalse(clock.isCarryingOut());
        assertEquals(Side.WHITE, clock.running());
        // The opponent's thought and its increment, nothing of the player's.
        assertEquals(900_000 - 1_000 + 10_000, clock.remaining(Side.BLACK, 4_500));
        assertEquals(900_000, clock.remaining(Side.WHITE, 4_500));
        // Once on the board, the player's time runs on whatever happens there.
        clock.update(game, true, true, 5_500);
        assertEquals(Side.WHITE, clock.running());
        // The player's own move earns its increment as ever.
        game.applyUciMove("g1f3");
        clock.update(game, true, false, 6_500);
        assertEquals(900_000 - 2_000 + 10_000, clock.remaining(Side.WHITE, 6_500));
        assertEquals(Side.BLACK, clock.running());
    }

    @Test
    public void gameClock_thePlayersTimeRunsOnceTheGraceIsOver() {
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        ChessGame game = answered(clock); // counted at 1 s
        clock.update(game, true, true, 5_000);
        assertNull(clock.running());
        // Looked at a little late: the time runs from when the grace was over, at 6 s.
        clock.update(game, true, true, 6_400);
        assertTrue(clock.isCarryingOut());
        assertEquals(Side.WHITE, clock.running());
        assertEquals(900_000 - 400, clock.remaining(Side.WHITE, 6_400));
        // Thinking with the move not made, then answering on the screen, costs that time.
        clock.update(game, true, true, 60_000);
        clock.update(game, true, false, 61_000);
        game.applyUciMove("g1f3");
        clock.update(game, true, false, 61_000);
        assertEquals(900_000 - 55_000 + 10_000, clock.remaining(Side.WHITE, 61_000));
    }

    @Test
    public void gameClock_timeAwayDuringTheGraceIsNotCharged() {
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        ChessGame game = answered(clock); // counted at 1 s
        clock.update(game, false, true, 2_000); // away
        clock.update(game, true, true, 30_000); // back long after the grace
        assertEquals(Side.WHITE, clock.running());
        assertEquals(900_000, clock.remaining(Side.WHITE, 30_000));
    }

    @Test
    public void gameClock_aLongGapIsNotChargedOnceTheGraceIsOver() {
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        ChessGame game = answered(clock); // counted at 1 s
        clock.update(game, true, true, 3_000);
        // The computer sleeps, the next look is an hour later.
        clock.update(game, true, true, 3_603_000);
        assertEquals(Side.WHITE, clock.running());
        assertEquals(900_000, clock.remaining(Side.WHITE, 3_603_000));
    }

    @Test
    public void gameClock_aPauseIsNotChargedOnceTheGraceIsOver() {
        GameClock clock = new GameClock(WITH_INCREMENT, Side.WHITE);
        ChessGame game = answered(clock); // counted at 1 s
        clock.update(game, true, true, 5_900);
        clock.pause(5_900); // the sleep, noticed
        clock.update(game, true, true, 6_500);
        assertEquals(900_000, clock.remaining(Side.WHITE, 6_500));
    }

    @Test
    public void gameClock_noWaitForTheBoardOnceTheFlagFell() {
        GameClock clock = new GameClock(TEN, Side.WHITE);
        ChessGame game = answered(clock); // counted at 1 s
        assertTrue(clock.isCarryingOut());
        clock.update(game, true, true, 5_000);
        clock.update(game, true, true, 6_500); // the player's time runs
        clock.update(game, true, true, 10 * 60_000 + 7_000); // out of time while not making it
        assertNotNull(clock.flagged());
        assertFalse(clock.isCarryingOut());
    }

    @Test
    public void gameClock_aMoveTakenBackEndsTheWaitForTheBoard() {
        GameClock clock = new GameClock(TEN, Side.WHITE);
        ChessGame game = answered(clock);
        game.undoLastMove();
        game.undoLastMove();
        clock.update(game, true, true, 2_000);
        assertFalse(clock.isCarryingOut());
        assertEquals(Side.WHITE, clock.running());
    }

    @Test
    public void gameClock_matingMoveCountsBeforeItIsOnTheBoard() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(TEN, Side.WHITE);
        clock.update(game, true, 0);
        for (String uci : "f2f3 e7e5 g2g4 d8h4".split(" ")) {
            assertTrue(game.applyUciMove(uci));
            clock.update(game, true, game.isGameOver(), 0);
        }
        assertTrue(game.isCheckmate());
        assertNull(clock.running());
        assertFalse(clock.update(game, true, true, 5_000_000));
    }

    @Test
    public void gameClock_firstMoveAsBlackEarnsNoIncrementForAClockNotYetRunning() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, Side.BLACK);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, true, 1_000);
        assertNull(clock.running());
        clock.update(game, true, false, 2_000);
        assertNull(clock.running());
        game.applyUciMove("e7e5");
        clock.update(game, true, 30_000);
        assertEquals(900_000, clock.remaining(Side.BLACK, 30_000));
        assertEquals(Side.WHITE, clock.running());
    }

    @Test
    public void gameClock_betweenTwoPlayersRunsForTheSideToMoveAtTheEnd() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(WITH_INCREMENT, null);
        assertEquals(Side.WHITE, clock.firstShown());
        clock.update(game, true, 0);
        assertNull(clock.running()); // nobody has moved yet
        game.applyUciMove("e2e4");
        clock.update(game, true, 5_000);
        assertEquals(900_000, clock.remaining(Side.WHITE, 5_000));
        assertEquals(Side.BLACK, clock.running());
        game.applyUciMove("e7e5");
        clock.update(game, true, 9_000);
        assertEquals(900_000 - 4_000 + 10_000, clock.remaining(Side.BLACK, 9_000));
        assertEquals(Side.WHITE, clock.running());
        // Looking back stands, whoever is to move there.
        game.undoLastMove();
        clock.update(game, true, 10_000);
        assertNull(clock.running());
        game.undoLastMove();
        clock.update(game, true, 20_000);
        assertNull(clock.running());
        // A new move from there goes on for the other side.
        game.applyUciMove("d2d4");
        clock.update(game, true, 30_000);
        assertEquals(Side.BLACK, clock.running());
        assertEquals(900_000 - 1_000 + 10_000, clock.remaining(Side.WHITE, 30_000));
        // Taking a move back and making another earns no second increment.
        game.undoLastMove();
        clock.update(game, true, 30_000);
        game.applyUciMove("c2c4");
        clock.update(game, true, 30_000);
        assertEquals(900_000 - 1_000 + 10_000, clock.remaining(Side.WHITE, 30_000));
    }

    @Test
    public void gameClock_betweenTwoPlayersFlagsEitherSideAndComesBack() {
        ChessGame game = new ChessGame();
        GameClock clock = new GameClock(new TimeControl(5, 0), null);
        clock.update(game, true, 0);
        game.applyUciMove("e2e4");
        clock.update(game, true, 0);
        GameClock back = GameClock.fromKey(clock.toKey(1_000), null);
        assertEquals(299_000, back.remaining(Side.BLACK, 1_000));
        back.update(game, true, 1_000);
        assertEquals(Side.BLACK, back.running());
        assertTrue(back.update(game, true, 300_000));
        assertEquals("1-0", back.forfeitResult());
    }
}
