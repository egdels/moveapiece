/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.logic.ChessGame;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * The trainer/board transitions, each one a case that was reached on real hardware on 2026-09-25 or
 * is its mirror image. Drives {@link TrainingFlow} with a real {@link ChessGame} and fakes for the
 * board and the screen.
 */
public class TrainingFlowTest {

    private static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    /** 1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 - the Ruy Lopez line of the trainer. */
    private static final OpeningLine RUY_LOPEZ =
            new OpeningLine(
                    "ruy_lopez",
                    List.of(
                            "e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5a4", "g8f6", "e1g1",
                            "f8e7"));

    /** 1. e4 d5 2. exd5 - the book side captures on its second move. */
    private static final OpeningLine SCANDINAVIAN =
            new OpeningLine("scandinavian", List.of("e2e4", "d7d5", "e4d5"));

    /** A two-ply line: complete after the trainee's first move. */
    private static final OpeningLine SHORT = new OpeningLine("short", List.of("e2e4", "e7e5"));

    /**
     * 1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Be7 - the Queen's Gambit Declined, which it is after its
     * first four plies: an opponent that may deviate plays those in any case.
     */
    private static final OpeningLine QGD =
            new OpeningLine(
                    "queens_gambit_declined",
                    List.of("d2d4", "d7d5", "c2c4", "e7e6", "b1c3", "g8f6", "c1g5", "f8e7"),
                    4);

    private static final class FakeBoard implements TrainingFlow.Board {
        boolean connected = true;
        boolean inSync = true;
        boolean guideActive;

        /** Whether guideMove() actually starts a guide (false = the bridge ignored it). */
        boolean guidesStart = true;

        String trackedFen = START_FEN;
        final List<String> guided = new ArrayList<>();
        final List<Boolean> guidedWithLeds = new ArrayList<>();
        final List<String> synced = new ArrayList<>();

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public boolean isInSync() {
            return inSync;
        }

        @Override
        public boolean isGuideActive() {
            return guideActive;
        }

        @Override
        public String trackedFen() {
            return trackedFen;
        }

        @Override
        public void guideMove(String uci, boolean showLeds) {
            guided.add(uci);
            guidedWithLeds.add(showLeds);
            if (guidesStart) {
                guideActive = true;
            }
        }

        @Override
        public void syncToPosition(String fen) {
            synced.add(fen);
            trackedFen = fen;
        }

        /** The board finished the active guide: the bridge tracks the resulting position now. */
        void finishGuide(String resultingFen) {
            guideActive = false;
            trackedFen = resultingFen;
        }
    }

    private static final class FakeHost implements TrainingFlow.Host {
        final List<String> applied = new ArrayList<>(); // "uci/capture/sound"
        final List<Boolean> sounds = new ArrayList<>();
        int rewrites;
        boolean completeShown;
        Runnable scheduled;
        long scheduledDelayMs;
        int cancelled;
        final List<String> logs = new ArrayList<>();

        /** Whether there is an opponent to ask (false = Maia not loaded). */
        boolean opponentAvailable = true;

        final List<String> asked = new ArrayList<>(); // the line's move, per question
        int lastRequestId;

        /** If set, the opponent answers inside the question with this move. */
        String answersAtOnce;

        TrainingFlow answerTo;
        final List<String> lineLeft = new ArrayList<>();

        @Override
        public boolean requestOpponentMove(int requestId, String bookUci) {
            if (!opponentAvailable) {
                return false;
            }
            asked.add(bookUci);
            lastRequestId = requestId;
            if (answersAtOnce != null) {
                answerTo.onOpponentMove(requestId, answersAtOnce);
            }
            return true;
        }

        @Override
        public void lineLeft(String uci) {
            lineLeft.add(uci);
        }

        final List<TrainingProgress> progressReports = new ArrayList<>();

        @Override
        public void progressChanged(TrainingProgress progress) {
            progressReports.add(progress);
        }

        @Override
        public void moveApplied(String uci, boolean wasCapture, boolean withSound) {
            applied.add(uci + "/" + wasCapture + "/" + withSound);
        }

        @Override
        public void playMoveSound(boolean wasCapture) {
            sounds.add(wasCapture);
        }

        @Override
        public void historyRewritten() {
            rewrites++;
        }

        @Override
        public void refresh() {}

        @Override
        public void showTrainingComplete() {
            completeShown = true;
        }

        @Override
        public void scheduleBookMove(Runnable action, long delayMs) {
            scheduled = action;
            scheduledDelayMs = delayMs;
        }

        @Override
        public void cancelScheduledBookMove() {
            cancelled++;
            scheduled = null;
        }

        @Override
        public void log(String message) {
            logs.add(message);
        }
    }

    private final ChessGame game = new ChessGame();
    private final FakeBoard board = new FakeBoard();
    private final FakeHost host = new FakeHost();
    private final TrainingFlow flow = new TrainingFlow(game, board, host);

    private void start(OpeningLine line, Side side) {
        flow.start(line, side, true);
        flow.advance();
    }

    // ------------------------------------------------------------ connected board

    @Test
    public void bookMove_appliedSilentlyGuidedAndSoundedOnConfirmation() {
        start(RUY_LOPEZ, Side.BLACK);

        assertEquals(List.of("e2e4/false/false"), host.applied);
        assertEquals(List.of("e2e4"), board.guided);
        assertEquals(List.of(true), board.guidedWithLeds);
        assertTrue(flow.isBookMovePending());
        assertTrue(host.sounds.isEmpty());
        assertEquals(0, flow.session().plyIndex());

        board.finishGuide(game.toFen());
        assertTrue(flow.onGuidanceComplete());

        assertEquals(List.of(false), host.sounds);
        assertFalse(flow.isBookMovePending());
        assertEquals(1, flow.session().plyIndex());
        // ... and the trainee's own move is guided right away, hints on.
        assertEquals(List.of("e2e4", "e7e5"), board.guided);
        assertEquals(List.of(true, true), board.guidedWithLeds);
    }

    @Test
    public void humanGuidedMove_appliedWithSoundOnConfirmationThenNextBookMove() {
        start(RUY_LOPEZ, Side.BLACK);
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // e4 confirmed, e7e5 guided

        board.finishGuide(null);
        flow.onGuidanceComplete(); // e5 played on the board

        assertEquals(
                List.of("e2e4/false/false", "e7e5/false/true", "g1f3/false/false"), host.applied);
        assertEquals(2, flow.session().plyIndex());
        assertEquals("g1f3", board.guided.get(2));
    }

    @Test
    public void quizMode_guidesHumanMoveWithoutLeds() {
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        assertEquals(List.of("e2e4"), board.guided);
        assertEquals(List.of(false), board.guidedWithLeds);
        assertTrue(host.applied.isEmpty());
    }

    @Test
    public void bookCapture_soundsAsCaptureOnConfirmation() {
        start(SCANDINAVIAN, Side.BLACK);
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // e4 confirmed, d7d5 guided
        board.finishGuide(null);
        flow.onGuidanceComplete(); // d5 played; book's e4d5 applied and guided

        assertEquals("e4d5/true/false", host.applied.get(2));
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete();
        assertEquals(List.of(false, true), host.sounds);
    }

    @Test
    public void advance_doesNotRestartAnActiveGuide() {
        start(RUY_LOPEZ, Side.BLACK);
        flow.advance();
        flow.advance();
        assertEquals(List.of("e2e4"), board.guided);
        assertEquals(List.of("e2e4/false/false"), host.applied);

        board.finishGuide(game.toFen());
        flow.onGuidanceComplete();
        flow.advance();
        assertEquals(List.of("e2e4", "e7e5"), board.guided);
    }

    // ------------------------------------------------------------ board out of sync

    @Test
    public void bookMove_heldWhileBoardOutOfSync_playedOnResync() {
        board.inSync = false;
        start(RUY_LOPEZ, Side.BLACK);

        assertTrue(host.applied.isEmpty());
        assertTrue(board.guided.isEmpty());
        assertFalse(flow.isBookMovePending());
        assertTrue(flow.isAutoMoveHeld());
        assertEquals(1, host.logs.size());

        board.inSync = true;
        flow.onBoardInSync();

        assertEquals(List.of("e2e4/false/false"), host.applied);
        assertEquals(List.of("e2e4"), board.guided);
        assertTrue(flow.isBookMovePending());
        assertFalse(flow.isAutoMoveHeld());
    }

    @Test
    public void skippedGuide_isGuidedAgainOnceTheBoardShowsThePositionBeforeIt() {
        board.guidesStart = false; // e.g. a piece in hand: the bridge ignored the request
        start(RUY_LOPEZ, Side.BLACK);
        assertEquals(List.of("e2e4/false/false"), host.applied);
        assertTrue(flow.isBookMovePending());
        assertFalse(board.isGuideActive());

        board.guidesStart = true;
        board.trackedFen = START_FEN; // the board is back at the starting position
        flow.onBoardInSync();

        assertEquals(List.of("e2e4", "e2e4"), board.guided);
        assertTrue(board.isGuideActive());
        assertEquals(1, host.applied.size()); // not applied twice
        assertEquals(0, flow.session().plyIndex());
    }

    @Test
    public void skippedGuide_bookMoveAlreadyOnTheBoard_countsAsConfirmed() {
        board.guidesStart = false;
        start(RUY_LOPEZ, Side.BLACK);

        board.guidesStart = true;
        board.trackedFen = game.toFen(); // the board was set up to the position on screen
        flow.onBoardInSync();

        assertEquals(1, flow.session().plyIndex());
        assertEquals(List.of(false), host.sounds);
        assertFalse(flow.isBookMovePending());
        assertEquals(List.of("e2e4", "e7e5"), board.guided);
    }

    @Test
    public void humanGuideRetried_onResync() {
        start(RUY_LOPEZ, Side.WHITE); // trainee moves first
        assertEquals(List.of("e2e4"), board.guided);
        board.guideActive = false; // the bridge dropped it (board not in sync at the time)

        flow.onBoardInSync();
        assertEquals(List.of("e2e4", "e2e4"), board.guided);
    }

    // ------------------------------------------------------------ detection instead of guide

    @Test
    public void detectedExpectedMove_isAcceptedAndLineContinues() {
        start(RUY_LOPEZ, Side.WHITE);
        board.guideActive = false; // guide never started; the move arrives via detection

        flow.onPhysicalMoveConfirmed("e2e4");

        assertEquals("e2e4/false/true", host.applied.get(0));
        assertEquals(1, flow.session().plyIndex());
        assertEquals(List.of(game.toFen()).get(0).split(" ")[1], "w"); // book's e7e5 applied too
        assertEquals("e7e5/false/false", host.applied.get(1));
        assertEquals("e7e5", board.guided.get(1));
    }

    @Test
    public void detectedWrongMove_pullsBoardBackOntoTheGame() {
        start(RUY_LOPEZ, Side.WHITE);
        board.guideActive = false;

        flow.onPhysicalMoveConfirmed("d2d4");

        assertTrue(host.applied.isEmpty());
        assertEquals(0, flow.session().plyIndex());
        assertEquals(List.of(START_FEN), board.synced);
    }

    // ------------------------------------------------------------ no board

    @Test
    public void disconnected_bookMoveAutoPlaysAfterPauseAndTapAdvances() {
        board.connected = false;
        start(RUY_LOPEZ, Side.BLACK);

        assertTrue(host.applied.isEmpty());
        assertNotNull(host.scheduled);
        assertEquals(TrainingFlow.AUTO_MOVE_DELAY_MS, host.scheduledDelayMs);
        assertTrue(flow.isBookMoveScheduled());

        host.scheduled.run();
        assertEquals(List.of("e2e4/false/true"), host.applied);
        assertFalse(flow.isBookMoveScheduled());
        assertEquals(1, flow.session().plyIndex());
        assertTrue(board.guided.isEmpty());

        assertFalse(flow.onUserMove("e7e4")); // no legal move: nothing happens
        assertEquals(1, host.applied.size());
        assertTrue(flow.onUserMove("e7e5"));
        assertEquals("e7e5/false/true", host.applied.get(1));
        assertEquals(2, flow.session().plyIndex());
        assertNotNull(host.scheduled); // book reply queued again
    }

    @Test
    public void disconnected_undoCancelsTheQueuedBookMove() {
        board.connected = false;
        start(RUY_LOPEZ, Side.BLACK);
        host.scheduled.run(); // 1. e4
        flow.onUserMove("e7e5"); // queues 2. Nf3

        assertTrue(flow.undo());
        assertEquals(1, host.cancelled);
        assertNull(host.scheduled);
        // Undo lands on the trainee's turn: e5 is taken back, the book's 1. e4 stays.
        assertEquals(1, flow.session().plyIndex());
        assertEquals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR", game.toFen().split(" ")[0]);
    }

    // ------------------------------------------------------------ undo / completion

    @Test
    public void undo_rollsBackAPendingBookMoveToo() {
        start(RUY_LOPEZ, Side.BLACK);
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // e4 confirmed
        board.finishGuide(null);
        flow.onGuidanceComplete(); // e5 confirmed, Nf3 applied + pending

        assertTrue(flow.isBookMovePending());
        assertTrue(flow.undo());

        assertFalse(flow.isBookMovePending());
        // The pending Nf3 and the trainee's e5 are both taken back; 1. e4 stays (trainee's turn).
        assertEquals(1, flow.session().plyIndex());
        assertEquals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR", game.toFen().split(" ")[0]);
        assertEquals(1, host.rewrites);
        assertEquals(game.toFen(), board.synced.get(board.synced.size() - 1));
    }

    @Test
    public void completion_showsTheDialogOnce() {
        start(SHORT, Side.BLACK);
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // e4 confirmed, e7e5 guided
        board.finishGuide(null);
        flow.onGuidanceComplete(); // e5 played: line complete

        assertTrue(flow.session().isComplete());
        assertTrue(host.completeShown);
        assertEquals(2, host.applied.size());
    }

    @Test
    public void stop_dropsSessionAndTimer() {
        board.connected = false;
        start(RUY_LOPEZ, Side.BLACK);
        flow.stop();
        assertNull(flow.session());
        assertFalse(flow.isActive());
        assertEquals(1, host.cancelled);
        assertFalse(flow.onGuidanceComplete());
    }

    @Test
    public void resume_replaysTheLineSilentlyUpToThePly() {
        assertTrue(flow.resume(RUY_LOPEZ, Side.BLACK, false, 4));

        assertEquals(4, flow.session().plyIndex());
        assertEquals(Side.BLACK, flow.session().humanSide());
        assertFalse(flow.session().hintsEnabled());
        assertEquals("e2e4 e7e5 g1f3 b8c6", game.toUciMoveList());
        assertTrue(host.applied.isEmpty());
        assertEquals(0, host.rewrites);
    }

    // ------------------------------------------------------------ opponent may deviate

    /** Starts QGD with an opponent that may deviate; the trainee has Black, no board. */
    private void startDeviatingWithoutBoard() {
        board.connected = false;
        flow.start(QGD, Side.BLACK, true, true);
        flow.advance();
        host.scheduled.run(); // 1. d4
        flow.onUserMove("d7d5");
        host.scheduled.run(); // 2. c4
        host.scheduled = null;
    }

    @Test
    public void plainSession_neverAsksTheOpponent() {
        board.connected = false;
        flow.start(QGD, Side.BLACK, true);
        flow.advance();
        host.scheduled.run();
        flow.onUserMove("d7d5");
        host.scheduled.run();
        flow.onUserMove("e7e6");

        assertTrue(host.asked.isEmpty());
        assertNotNull(host.scheduled); // 3. Nc3 queued as ever
        assertFalse(flow.isAwaitingOpponent());
    }

    @Test
    public void definingMoves_arePlayedWithoutAsking_thenTheOpponentIsAsked() {
        startDeviatingWithoutBoard();
        assertTrue(host.asked.isEmpty());

        flow.onUserMove("e7e6");

        assertEquals(List.of("b1c3"), host.asked);
        assertTrue(flow.isAwaitingOpponent());
        assertNull(host.scheduled); // the book move waits for the answer
        assertEquals("d2d4 d7d5 c2c4 e7e6", game.toUciMoveList());
    }

    @Test
    public void opponentPlaysTheLinesMove_lineGoesOnAndItIsAskedAgainNextTime() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");

        flow.onOpponentMove(host.lastRequestId, "b1c3");

        assertFalse(flow.isAwaitingOpponent());
        assertEquals(TrainingFlow.AUTO_MOVE_DELAY_MS, host.scheduledDelayMs);
        host.scheduled.run();
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());
        assertEquals(1, host.asked.size()); // not asked twice for the same move

        flow.onUserMove("g8f6");
        assertEquals(List.of("b1c3", "c1g5"), host.asked);
        assertTrue(host.lineLeft.isEmpty());
    }

    @Test
    public void opponentPlaysAnotherMove_trainingStopsAndTheMoveGoesToTheHost() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");
        int appliedBefore = host.applied.size();

        flow.onOpponentMove(host.lastRequestId, "g1f3");

        assertEquals(List.of("g1f3"), host.lineLeft);
        assertFalse(flow.isActive());
        assertNull(flow.session());
        assertFalse(flow.isAwaitingOpponent());
        // The move is the host's to play: neither applied nor queued here.
        assertEquals(appliedBefore, host.applied.size());
        assertNull(host.scheduled);
        assertEquals("d2d4 d7d5 c2c4 e7e6", game.toUciMoveList());
        assertFalse(host.completeShown);
    }

    @Test
    public void opponentWithoutAnAnswer_playsTheLinesMove() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");

        flow.onOpponentMove(host.lastRequestId, null); // the engine failed

        assertTrue(host.lineLeft.isEmpty());
        host.scheduled.run();
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());
    }

    @Test
    public void nobodyToAsk_playsTheLinesMove() {
        host.opponentAvailable = false;
        startDeviatingWithoutBoard();

        flow.onUserMove("e7e6");

        assertFalse(flow.isAwaitingOpponent());
        assertNotNull(host.scheduled);
        host.scheduled.run();
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());
    }

    @Test
    public void answerInsideTheQuestion_isHandledLikeALaterOne() {
        host.answerTo = flow;
        host.answersAtOnce = "b1c3";
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");

        assertFalse(flow.isAwaitingOpponent());
        host.scheduled.run();
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());

        host.answersAtOnce = "h2h3";
        flow.onUserMove("g8f6");
        assertEquals(List.of("h2h3"), host.lineLeft);
        assertFalse(flow.isActive());
    }

    @Test
    public void undoWhileTheOpponentIsAsked_dropsItsAnswer_andAsksAgainLater() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");
        int staleRequest = host.lastRequestId;

        assertTrue(flow.undo()); // takes e6 back
        assertFalse(flow.isAwaitingOpponent());
        flow.onOpponentMove(staleRequest, "g1f3");

        assertTrue(flow.isActive());
        assertTrue(host.lineLeft.isEmpty());
        assertEquals("d2d4 d7d5 c2c4", game.toUciMoveList());

        flow.onUserMove("e7e6");
        assertEquals(List.of("b1c3", "b1c3"), host.asked);
        // The old answer still does not count; the new one does.
        flow.onOpponentMove(staleRequest, "g1f3");
        assertTrue(flow.isActive());
        flow.onOpponentMove(host.lastRequestId, "g1f3");
        assertEquals(List.of("g1f3"), host.lineLeft);
    }

    @Test
    public void undoAfterTheOpponentStayed_asksAgainForThatMove() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");
        flow.onOpponentMove(host.lastRequestId, "b1c3");
        host.scheduled.run(); // 3. Nc3

        assertTrue(flow.undo()); // Nc3 and e6
        flow.onUserMove("e7e6");

        assertEquals(List.of("b1c3", "b1c3"), host.asked);
        assertTrue(flow.isAwaitingOpponent());
    }

    @Test
    public void stopWhileTheOpponentIsAsked_dropsItsAnswer() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");

        flow.stop();
        flow.onOpponentMove(host.lastRequestId, "g1f3");

        assertTrue(host.lineLeft.isEmpty());
    }

    @Test
    public void traineeWithWhite_opponentIsAskedForBlacksMoves() {
        board.connected = false;
        flow.start(QGD, Side.WHITE, true, true);
        flow.advance();
        flow.onUserMove("d2d4");
        host.scheduled.run(); // 1... d5
        flow.onUserMove("c2c4");
        host.scheduled.run(); // 2... e6
        assertTrue(host.asked.isEmpty());

        flow.onUserMove("b1c3");
        assertEquals(List.of("g8f6"), host.asked);

        flow.onOpponentMove(host.lastRequestId, "c7c6");
        assertEquals(List.of("c7c6"), host.lineLeft);
    }

    @Test
    public void onTheBoard_opponentIsAskedOnceTheBoardCanFollow_thenTheLinesMoveIsGuided() {
        flow.start(QGD, Side.BLACK, true, true);
        flow.advance(); // 1. d4 applied and guided
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // guides the trainee's d5
        board.finishGuide(fenAfter("d2d4", "d7d5"));
        flow.onGuidanceComplete(); // d5 applied, 2. c4 applied and guided
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // guides e6
        board.finishGuide(fenAfter("d2d4", "d7d5", "c2c4", "e7e6"));
        board.inSync = false; // the trainee's hand is still on the board
        flow.onGuidanceComplete(); // e6 applied; 3. Nc3 is next

        assertTrue(host.asked.isEmpty()); // nobody is asked while the board cannot follow
        assertTrue(flow.isAutoMoveHeld());

        board.inSync = true;
        flow.onBoardInSync();
        assertEquals(List.of("b1c3"), host.asked);
        assertTrue(flow.isAwaitingOpponent());
        assertEquals(List.of("d2d4", "d7d5", "c2c4", "e7e6"), board.guided);

        flow.onBoardInSync(); // a second report while waiting changes nothing
        assertEquals(1, host.asked.size());

        flow.onOpponentMove(host.lastRequestId, "b1c3");
        assertEquals("b1c3", board.guided.get(4));
        assertTrue(flow.isBookMovePending());
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());
    }

    @Test
    public void onTheBoard_anotherMoveIsNeitherAppliedNorGuidedHere() {
        flow.start(QGD, Side.BLACK, true, true);
        assertTrue(flow.resume(QGD, Side.BLACK, true, true, 4));
        board.trackedFen = game.toFen();
        flow.advance();
        assertEquals(List.of("b1c3"), host.asked);

        flow.onOpponentMove(host.lastRequestId, "g1f3");

        assertEquals(List.of("g1f3"), host.lineLeft);
        assertTrue(board.guided.isEmpty());
        assertFalse(flow.isBookMovePending());
        assertEquals("d2d4 d7d5 c2c4 e7e6", game.toUciMoveList());
        // What the board reports from here on is no longer this flow's business.
        assertFalse(flow.onGuidanceComplete());
    }

    @Test
    public void resume_keepsTheOpponentFreeToDeviate() {
        board.connected = false;
        assertTrue(flow.resume(QGD, Side.BLACK, true, true, 4));
        assertTrue(flow.session().opponentDeviates());

        flow.advance();
        assertEquals(List.of("b1c3"), host.asked);

        assertTrue(flow.resume(QGD, Side.BLACK, true, 4));
        assertFalse(flow.session().opponentDeviates());
    }

    private static String fenAfter(String... moves) {
        ChessGame replay = new ChessGame();
        for (String move : moves) {
            replay.applyUciMove(move);
        }
        return replay.toFen();
    }

    // ------------------------------------------------------------ mistakes and progress

    /** Plays SHORT (1. e4 e5) with White to its end on the screen, without a board. */
    private void playShortClean(boolean hints) {
        board.connected = false;
        flow.startLine(SHORT, Side.WHITE, hints, false);
        flow.advance();
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run(); // 1... e5
    }

    @Test
    public void cleanDrillWithoutHints_countsOneRun_andThreeMakeTheLineSolid() {
        for (int run = 1; run <= 3; run++) {
            playShortClean(false);
            assertEquals(TrainingFlow.Result.CLEAN, flow.result());
            assertEquals(run, flow.progress().cleanRuns(SHORT, Side.WHITE));
            assertEquals(run, host.progressReports.size());
        }
        assertEquals(TrainingProgress.Status.SOLID, flow.progress().status(SHORT, Side.WHITE));

        // A fourth clean drill changes nothing and reports nothing.
        playShortClean(false);
        assertEquals(TrainingFlow.Result.CLEAN, flow.result());
        assertEquals(3, host.progressReports.size());
        // Showing the completion again does not count again either.
        flow.advance();
        assertEquals(3, host.progressReports.size());
    }

    @Test
    public void wrongTap_isShownAndTakenBack_andStartsTheCountAgain() {
        playShortClean(false);
        playShortClean(false);
        assertEquals(2, flow.progress().cleanRuns(SHORT, Side.WHITE));

        flow.startLine(SHORT, Side.WHITE, false, false);
        flow.advance();
        assertFalse(flow.onUserMove("d2d4"));

        // The mistake counts at once, not only when the line is finished.
        assertEquals(0, flow.progress().cleanRuns(SHORT, Side.WHITE));
        assertEquals(TrainingProgress.Status.SHAKY, flow.progress().status(SHORT, Side.WHITE));
        // The wrong move is on the screen; nothing can be played until it is taken back.
        assertEquals("d2d4", game.toUciMoveList());
        assertEquals("d2d4/false/true", host.applied.get(host.applied.size() - 1));
        assertEquals(TrainingFlow.WRONG_MOVE_MS, host.scheduledDelayMs);
        assertTrue(flow.isBookMoveScheduled());
        assertTrue(flow.isWrongMoveShown());
        assertFalse(flow.onUserMove("e2e4"));
        assertEquals(0, flow.session().plyIndex());

        int rewrites = host.rewrites;
        host.scheduled.run();
        assertEquals("", game.toUciMoveList());
        assertEquals(rewrites + 1, host.rewrites);
        assertFalse(flow.isBookMoveScheduled());
        // The notice stays a while longer, with the board playable again.
        assertTrue(flow.isWrongMoveShown());
        assertEquals(
                TrainingFlow.WRONG_MOVE_NOTICE_MS - TrainingFlow.WRONG_MOVE_MS,
                host.scheduledDelayMs);
        host.scheduled.run();
        assertFalse(flow.isWrongMoveShown());

        // The line can be finished, but the drill no longer counts as clean.
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run();
        assertEquals(TrainingFlow.Result.MISTAKES, flow.result());
        assertEquals(0, flow.progress().cleanRuns(SHORT, Side.WHITE));
    }

    @Test
    public void undoWhileAWrongMoveIsShown_takesThatMoveBack() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.BLACK, false);
        flow.advance();
        host.scheduled.run(); // 1. e4
        assertFalse(flow.onUserMove("d7d5"));
        assertEquals("e2e4 d7d5", game.toUciMoveList());

        assertTrue(flow.undo());

        assertEquals("e2e4", game.toUciMoveList());
        assertEquals(1, flow.session().plyIndex());
        assertFalse(flow.isBookMoveScheduled());
        assertTrue(flow.onUserMove("e7e5"));
    }

    @Test
    public void stopWhileAWrongMoveIsShown_leavesNoMoveBehind() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        assertFalse(flow.onUserMove("d2d4"));

        flow.stop();

        assertEquals("", game.toUciMoveList());
    }

    @Test
    public void wrongTapWithABoardConnected_countsButIsNotPutOnTheScreen() {
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance(); // guides 1. e4 on the board
        int applied = host.applied.size();

        assertFalse(flow.onUserMove("d2d4"));

        assertEquals(applied, host.applied.size());
        assertEquals("", game.toUciMoveList());
        assertNull(host.scheduled);
        assertEquals(TrainingProgress.Status.SHAKY, flow.progress().status(RUY_LOPEZ, Side.WHITE));
    }

    @Test
    public void wrongMoveOnTheBoard_startsTheCountAgain() {
        flow.start(RUY_LOPEZ, Side.BLACK, false);
        flow.advance();
        board.finishGuide(game.toFen());
        flow.onGuidanceComplete(); // 1. e4 confirmed; Black to move

        flow.onPhysicalMoveConfirmed("d7d5");

        assertEquals(TrainingProgress.Status.SHAKY, flow.progress().status(RUY_LOPEZ, Side.BLACK));
        assertEquals(1, host.progressReports.size());
    }

    @Test
    public void takingAMoveBackIsNoMistake_replayingItIs() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        flow.onUserMove("e2e4");
        host.scheduled.run(); // 1... e5
        assertTrue(host.progressReports.isEmpty());

        // Undo shows nothing of the line: the move played again by the trainee still counts.
        assertTrue(flow.undo());
        assertTrue(host.progressReports.isEmpty());
        assertTrue(flow.onUserMove("e2e4"));
        assertTrue(host.progressReports.isEmpty());

        // Redo alone spoils a drill as well: it plays the trainee's move for them.
        flow.setProgress(TrainingProgress.EMPTY);
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        assertTrue(flow.redo());
        assertEquals(TrainingProgress.Status.SHAKY, flow.progress().status(RUY_LOPEZ, Side.WHITE));
    }

    @Test
    public void redoWhileAWrongMoveIsShown_doesNothing_andTheMoveIsStillTakenBack() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        assertFalse(flow.onUserMove("d2d4"));

        assertFalse(flow.redo());

        // Still shown, still to be taken back by its timer.
        assertTrue(flow.isWrongMoveShown());
        assertNotNull(host.scheduled);
        host.scheduled.run();
        assertEquals("", game.toUciMoveList());
        assertTrue(flow.onUserMove("e2e4"));
    }

    @Test
    public void undoOfAWrongFirstMove_takesItBack() {
        // At ply 0 there is no move of the line to undo, but the wrong move is on the screen.
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.WHITE, false);
        flow.advance();
        assertFalse(flow.onUserMove("d2d4"));

        assertTrue(flow.undo());

        assertFalse(flow.isWrongMoveShown());
        assertFalse(flow.isBookMoveScheduled());
        assertEquals("", game.toUciMoveList());
        assertTrue(flow.onUserMove("e2e4"));
    }

    @Test
    public void redoWhileTheOpponentIsAsked_doesNothing() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");
        assertTrue(flow.isAwaitingOpponent());

        assertFalse(flow.redo());

        assertTrue(flow.isAwaitingOpponent());
        assertEquals("d2d4 d7d5 c2c4 e7e6", game.toUciMoveList());
        // The answer still belongs to this position: the line's move lets the line go on.
        flow.onOpponentMove(host.lastRequestId, "b1c3");
        assertTrue(host.lineLeft.isEmpty());
        host.scheduled.run();
        assertEquals("d2d4 d7d5 c2c4 e7e6 b1c3", game.toUciMoveList());
    }

    @Test
    public void lookingBackOverAFinishedCleanDrill_keepsWhatItEarned() {
        playShortClean(false);
        playShortClean(false);
        playShortClean(false);
        assertEquals(TrainingProgress.Status.SOLID, flow.progress().status(SHORT, Side.WHITE));
        int reports = host.progressReports.size();

        assertTrue(flow.undo());

        assertEquals(TrainingProgress.Status.SOLID, flow.progress().status(SHORT, Side.WHITE));
        assertEquals(reports, host.progressReports.size());
        // Played to the end once more, the same drill does not count a second time - and the
        // second pass, whatever happened in it, is not called clean.
        assertEquals(TrainingFlow.Result.UNRATED, flow.result());
        assertFalse(flow.onUserMove("a2a3"));
        if (flow.isWrongMoveShown()) {
            host.scheduled.run(); // the wrong move is taken back
        }
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run();
        assertEquals(TrainingFlow.Result.UNRATED, flow.result());
        assertEquals(reports, host.progressReports.size());
        assertEquals(3, flow.progress().cleanRuns(SHORT, Side.WHITE));
    }

    @Test
    public void redoThatPlaysTheLinesLastMoves_endsTheDrill() {
        board.connected = false;
        flow.startLine(SHORT, Side.WHITE, false, false);
        flow.advance();
        assertFalse(host.completeShown);

        assertTrue(flow.redo()); // 1. e4 e5, played for the trainee: the line is over

        assertTrue(flow.session().isComplete());
        assertTrue(host.completeShown);
        assertEquals(TrainingFlow.Result.MISTAKES, flow.result());
        assertEquals(0, flow.progress().cleanRuns(SHORT, Side.WHITE));
    }

    @Test
    public void undoBeforeTheTraineeHasMoved_isNothingToUndoAndNoMistake() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.BLACK, false);
        flow.advance();
        host.scheduled.run(); // 1. e4: the book's move, none of the trainee's yet

        assertFalse(flow.undo());

        assertEquals("e2e4", game.toUciMoveList());
        assertEquals(1, flow.session().plyIndex());
        assertTrue(flow.progress().isEmpty());
        assertTrue(flow.onUserMove("e7e5"));
    }

    @Test
    public void redoThatPlaysOnlyTheBooksMove_isNoMistake_andOneThatDoesNothingNeither() {
        board.connected = false;
        flow.start(RUY_LOPEZ, Side.BLACK, false);
        flow.advance(); // 1. e4 is queued
        // Redo plays the queued book move at once; that is not the trainee's move.
        assertTrue(flow.redo());
        assertEquals("e2e4", game.toUciMoveList());
        assertTrue(flow.progress().isEmpty());

        // At the end of the line there is nothing to redo.
        playShortClean(false);
        int reports = host.progressReports.size();
        assertFalse(flow.redo());
        assertEquals(reports, host.progressReports.size());
    }

    @Test
    public void drillWithMoveHints_isPractice_whateverHappensInIt() {
        playShortClean(true);
        assertEquals(TrainingFlow.Result.HINTS, flow.result());
        // The line has been seen, so it is no longer new; no clean run is counted.
        assertEquals(TrainingProgress.Status.SHAKY, flow.progress().status(SHORT, Side.WHITE));
        assertEquals(0, flow.progress().cleanRuns(SHORT, Side.WHITE));

        // Two clean runs are not lost by a wrong tap in a drill with hints.
        playShortClean(false);
        playShortClean(false);
        flow.startLine(SHORT, Side.WHITE, true, false);
        flow.advance();
        assertFalse(flow.onUserMove("d2d4"));
        host.scheduled.run();
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run();
        assertEquals(TrainingFlow.Result.HINTS, flow.result());
        assertEquals(2, flow.progress().cleanRuns(SHORT, Side.WHITE));
    }

    @Test
    public void drillTakenUpFromASavedOne_doesNotCount() {
        board.connected = false;
        assertTrue(flow.resume(SHORT, Side.WHITE, false, 1)); // 1. e4 was played before
        flow.advance();
        host.scheduled.run(); // 1... e5

        assertEquals(TrainingFlow.Result.UNRATED, flow.result());
        assertTrue(flow.progress().isEmpty());
        assertTrue(host.progressReports.isEmpty());
    }

    @Test
    public void drillSavedBeforeTheTraineesFirstMove_countsWhenTakenUp() {
        board.connected = false;
        assertTrue(flow.resume(SHORT, Side.WHITE, false, false, false, true, 0));
        flow.advance();
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run(); // 1... e5

        assertEquals(TrainingFlow.Result.CLEAN, flow.result());
        assertEquals(1, flow.progress().cleanRuns(SHORT, Side.WHITE));
    }

    @Test
    public void drillSavedAfterAWrongFirstMove_endsWithItsMistakeWhenTakenUp() {
        board.connected = false;
        flow.start(SHORT, Side.WHITE, false);
        flow.advance();
        assertEquals(Boolean.TRUE, flow.countsIfTakenUp());
        assertFalse(flow.onUserMove("d2d4"));
        host.scheduled.run(); // the wrong move is taken back: still at ply 0
        assertEquals(0, flow.session().plyIndex());
        assertEquals(Boolean.FALSE, flow.countsIfTakenUp());
        TrainingProgress afterMistake = flow.progress();

        assertTrue(flow.resume(SHORT, Side.WHITE, false, false, false, false, 0));
        flow.advance();
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run(); // 1... e5

        // It ends as a drill with a mistake, which it was; the count started again back then.
        assertEquals(TrainingFlow.Result.MISTAKES, flow.result());
        assertEquals(afterMistake, flow.progress()); // no clean run counted, nothing counted twice
    }

    @Test
    public void drillSavedBeforeTheFirstMoveByAnOlderVersion_doesNotCountAndClaimsNoMistake() {
        board.connected = false;
        assertTrue(flow.resume(SHORT, Side.WHITE, false, false, false, null, 0));
        flow.advance();
        assertTrue(flow.onUserMove("e2e4"));
        host.scheduled.run(); // 1... e5

        assertEquals(TrainingFlow.Result.UNRATED, flow.result());
        assertTrue(flow.progress().isEmpty());
    }

    @Test
    public void drillThatDoesNotCount_isKeptAsNotKnown_soItStaysUncounted() {
        board.connected = false;
        assertTrue(flow.resume(SHORT, Side.WHITE, false, false, false, null, 0));
        flow.advance();

        assertNull(flow.countsIfTakenUp()); // saved again before any move: still not counted
    }

    @Test
    public void lineLeftByTheOpponent_countsWhatTheTraineePlayedUpToThere() {
        startDeviatingWithoutBoard();
        flow.onUserMove("e7e6");
        flow.onOpponentMove(host.lastRequestId, "g1f3");

        // Drilled with move hints here: it counts as practice, as a drill played to its end would.
        assertEquals(TrainingFlow.Result.HINTS, flow.result());
        assertFalse(flow.progress().isEmpty());

        flow.setProgress(TrainingProgress.EMPTY);
        board.connected = false;
        flow.start(QGD, Side.BLACK, false, true);
        flow.advance();
        host.scheduled.run(); // 1. d4
        flow.onUserMove("d7d5");
        host.scheduled.run(); // 2. c4
        flow.onUserMove("e7e6");
        flow.onOpponentMove(host.lastRequestId, "g1f3");
        assertEquals(TrainingFlow.Result.CLEAN, flow.result());
        assertEquals(1, flow.progress().cleanRuns(QGD, Side.BLACK));
    }

    @Test
    public void linesNotYetSolid_arePickedThreeTimesAsOftenAsSolidOnes() {
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");
        TrainingFlow picking = new TrainingFlow(game, board, host, new java.util.Random(3));
        TrainingProgress progress = TrainingProgress.EMPTY;
        for (int i = 0; i < 3; i++) {
            progress = progress.afterCleanRun(twoKnights, Side.WHITE);
        }
        picking.setProgress(progress);

        // Three lines; never the same twice in a row. Counted over the drills that follow one
        // of the main line, where the Two Knights (solid, weight 1) competes with one other
        // line (weight 3).
        int afterMain = 0;
        int twoKnightsAfterMain = 0;
        String last = null;
        for (int i = 0; i < 4000; i++) {
            picking.start(italian, Side.WHITE, true);
            String id = picking.session().line().id();
            if ("italian".equals(last)) {
                afterMain++;
                twoKnightsAfterMain += id.equals(twoKnights.id()) ? 1 : 0;
            }
            last = id;
        }
        assertEquals(0.25, twoKnightsAfterMain / (double) afterMain, 0.04);
    }

    // ------------------------------------------------------------ variations

    @Test
    public void openingOfTheTrainer_isDrilledInOneOfItsVariations_anotherOneEachTime() {
        OpeningLine italian = OpeningRepository.byId("italian");
        List<OpeningLine> lines = OpeningVariations.of(italian, Side.WHITE);
        TrainingFlow picking = new TrainingFlow(game, board, host, new java.util.Random(5));
        java.util.Set<String> drilled = new java.util.HashSet<>();
        String last = null;
        for (int i = 0; i < 30; i++) {
            picking.start(italian, Side.WHITE, true);
            OpeningLine line = picking.session().line();
            assertTrue(lines.contains(line));
            assertFalse(line.id().equals(last));
            last = line.id();
            drilled.add(last);
        }
        assertEquals(lines.size(), drilled.size());
    }

    @Test
    public void startLine_drillsExactlyThatLine() {
        OpeningLine evans = OpeningRepository.byId("italian:evans");
        for (int i = 0; i < 5; i++) {
            flow.startLine(evans, Side.BLACK, true, false);
            assertTrue(flow.session().line() == evans);
        }
        // A variation handed to start() is its own only choice as well.
        flow.start(evans, Side.BLACK, true);
        assertTrue(flow.session().line() == evans);
    }

    @Test
    public void variation_isNamedOnceTheBookSideHasChosenIt() {
        board.connected = false;
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");
        startPicking(italian, Side.WHITE, twoKnights);

        // 1. e4 e5 2. Nf3 Nc6 3. Bc4: still any Italian Game.
        for (String white : new String[] {"e2e4", "g1f3", "f1c4"}) {
            assertTrue(flow.session().shownLine() == italian);
            assertFalse(flow.session().isLineRevealed());
            assertTrue(flow.onUserMove(white));
            assertTrue(flow.session().shownLine() == italian);
            host.scheduled.run();
        }
        // 3... Nf6 is on the board.
        assertEquals("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6", game.toUciMoveList());
        assertTrue(flow.session().shownLine() == twoKnights);
        assertTrue(flow.session().isLineRevealed());

        // Undo takes it back, and its name with it.
        assertTrue(flow.undo());
        assertTrue(flow.session().shownLine() == italian);
    }

    @Test
    public void mainLineDrilledNextToVariations_keepsItsLengthToItselfUntilItShows() {
        board.connected = false;
        OpeningLine italian = OpeningRepository.byId("italian");
        startPicking(italian, Side.WHITE, italian);
        // With White the Italian parts from its last variation at Black's fifth move, ply 9.
        assertEquals(10, OpeningVariations.revealPly(italian, Side.WHITE));
        for (String white : new String[] {"e2e4", "g1f3", "f1c4", "c2c3", "d2d3"}) {
            assertFalse(flow.session().isLineRevealed());
            assertTrue(flow.onUserMove(white));
            host.scheduled.run();
        }
        assertTrue(flow.session().isLineRevealed());
        // A line of its own, like every test line here, has nothing to hide.
        flow.start(RUY_LOPEZ, Side.WHITE, true);
        assertTrue(flow.session().isLineRevealed());
    }

    @Test
    public void lineStartedAsItIs_isNamedAndMeasuredFromItsFirstMove() {
        board.connected = false;
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");
        // The main line, for a trainee who does not want variations.
        for (int i = 0; i < 5; i++) {
            flow.startLine(italian, Side.WHITE, true, false);
            assertTrue(flow.session().line() == italian);
            assertTrue(flow.session().isLineRevealed());
        }
        // A variation that is repeated: the trainee knows what is coming.
        flow.startLine(twoKnights, Side.WHITE, true, false);
        assertTrue(flow.session().shownLine() == twoKnights);
        assertTrue(flow.session().isLineRevealed());
    }

    /** Starts drills of {@code opening} until the trainer happens to pick {@code wanted}. */
    private void startPicking(OpeningLine opening, Side side, OpeningLine wanted) {
        for (int i = 0; i < 1000; i++) {
            flow.start(opening, side, true);
            if (flow.session().line() == wanted) {
                flow.advance();
                return;
            }
        }
        throw new AssertionError(wanted.id() + " was never picked");
    }

    @Test
    public void resume_takesUpTheSavedVariation() {
        OpeningLine berlin = OpeningRepository.byId("ruy_lopez:berlin");
        assertTrue(flow.resume(berlin, Side.WHITE, true, false, 6));
        assertTrue(flow.session().line() == berlin);
        assertEquals("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6", game.toUciMoveList());
    }

    @Test
    public void resumeOfADrillWithVariations_keepsTheVariationToItselfUntilItShows() {
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");
        // Saved after 1. e4 e5 2. Nf3: the Two Knights has not shown itself yet.
        assertTrue(flow.resume(twoKnights, Side.WHITE, true, false, true, 3));
        assertTrue(flow.session().shownLine() == italian);
        assertFalse(flow.session().isLineRevealed());

        // Saved after 3... Nf6, it is named at once.
        assertTrue(flow.resume(twoKnights, Side.WHITE, true, false, true, 6));
        assertTrue(flow.session().shownLine() == twoKnights);

        // Without variations the line is what it is from its first move.
        assertTrue(flow.resume(italian, Side.WHITE, true, false, false, 3));
        assertTrue(flow.session().isLineRevealed());
        assertTrue(flow.resume(twoKnights, Side.WHITE, true, false, 3));
        assertTrue(flow.session().shownLine() == twoKnights);
    }

    @Test
    public void resume_atTheEndOfTheLineIsComplete() {
        assertTrue(flow.resume(SHORT, Side.WHITE, true, 2));
        assertTrue(flow.session().isComplete());
        assertEquals("e2e4 e7e5", game.toUciMoveList());
    }

    @Test
    public void resume_outsideTheLineStopsAndResets() {
        assertFalse(flow.resume(SHORT, Side.WHITE, true, 3));
        assertNull(flow.session());
        assertEquals(START_FEN, game.toFen());

        assertFalse(flow.resume(SHORT, Side.WHITE, true, -1));
        assertNull(flow.session());
    }
}
