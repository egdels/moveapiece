/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.engine.StockfishEngine;
import de.schliweb.moveapiece.logic.ChessGame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

/**
 * Drives {@link EngineSearchFlow} with a fake engine that records every command, and plays the
 * engine's answers by hand: which search a "bestmove" belongs to, what is discarded as stale, and
 * what the host is told.
 */
public class EngineSearchFlowTest {

    /** Records the commands instead of talking to a process. */
    private static final class FakeEngine extends StockfishEngine {
        final List<String> commands = new ArrayList<>();
        private boolean chess960;

        FakeEngine() {
            super("unused", Runnable::run);
        }

        @Override
        public void stop() {
            commands.add("stop");
        }

        /** Recorded only when it changes, as the real engine only sends it then. */
        @Override
        public void setChess960(boolean on) {
            if (on != chess960) {
                chess960 = on;
                commands.add("chess960 " + on);
            }
        }

        @Override
        public void setPosition(String startFen, String movesUci) {
            commands.add("position " + movesUci);
        }

        @Override
        public void go(int movetimeMs) {
            commands.add("go " + movetimeMs);
        }

        @Override
        public void setFullStrength() {
            commands.add("fullStrength");
        }

        @Override
        public void setMultiPv(int lines) {
            commands.add("multipv " + lines);
        }

        int count(String prefix) {
            int n = 0;
            for (String command : commands) {
                if (command.startsWith(prefix)) {
                    n++;
                }
            }
            return n;
        }
    }

    private static final class FakeHost implements EngineSearchFlow.Host {
        final List<String> events = new ArrayList<>();
        boolean engineReady = true;
        boolean training;
        boolean evaluationEnabled = true;
        boolean boardInteractive = true;
        boolean engineAboutToMove;
        Side autoSide;
        List<String> reportMoves;
        List<Integer> reportEvals;

        @Override
        public boolean isEngineReady() {
            return engineReady;
        }

        @Override
        public boolean isTrainingMode() {
            return training;
        }

        @Override
        public boolean isEvaluationEnabled() {
            return evaluationEnabled;
        }

        @Override
        public boolean isBoardInteractive() {
            return boardInteractive;
        }

        @Override
        public boolean isEngineAboutToMove() {
            return engineAboutToMove;
        }

        @Override
        public Side autoMoveSide() {
            return autoSide;
        }

        @Override
        public void restoreEngineStrength() {
            events.add("restoreStrength");
        }

        @Override
        public void onEngineMove(String uci) {
            events.add("engineMove:" + uci);
        }

        @Override
        public void onHint(String bestMoveUci) {
            events.add("hint:" + bestMoveUci);
        }

        @Override
        public void onHintAvailabilityChanged() {}

        @Override
        public void onEvaluation(int whiteRelativeCp) {
            events.add("eval:" + whiteRelativeCp);
        }

        @Override
        public void onEvaluationMate(int whiteRelativeMateIn) {
            events.add("mate:" + whiteRelativeMateIn);
        }

        @Override
        public void onMoveQuality(MoveQuality quality, int cpLoss) {
            events.add("quality:" + quality + ":" + cpLoss);
        }

        @Override
        public void onPostGameProgress() {}

        @Override
        public void onPostGameReport(List<String> uciMoves, List<Integer> evals) {
            reportMoves = uciMoves;
            reportEvals = evals;
            events.add("report");
        }

        @Override
        public void onSearchesAbandoned() {
            events.add("abandoned");
        }
    }

    private final ChessGame game = new ChessGame();
    private final FakeEngine engine = new FakeEngine();
    private final FakeHost host = new FakeHost();
    private final EngineSearchFlow flow = new EngineSearchFlow(game, host);

    @Before
    public void attachEngine() {
        flow.setEngine(engine);
    }

    @Test
    public void engineMoveSearch_reportsTheBestMove() {
        host.evaluationEnabled = false;
        game.applyUciMove("e2e4");

        flow.startEngineMoveSearch(1200);
        flow.onBestMove("e7e5");

        assertEquals(Arrays.asList("stop", "position e2e4", "go 1200"), engine.commands);
        // Its own move is the one search that runs at the opponent's strength.
        assertEquals(Arrays.asList("restoreStrength", "engineMove:e7e5"), host.events);
    }

    @Test
    public void engineMoveSearch_switchesChess960RulesWithTheGame() {
        host.evaluationEnabled = false;
        game.resetChess960(0);
        flow.startEngineMoveSearch(1200);
        flow.onBestMove("g1h1");
        game.reset();
        flow.startEngineMoveSearch(1200);

        assertEquals(
                Arrays.asList(
                        "stop",
                        "chess960 true",
                        "position ",
                        "go 1200",
                        "stop",
                        "chess960 false",
                        "position ",
                        "go 1200"),
                engine.commands);
    }

    @Test
    public void engineMoveSearch_reportsNullWhenTheEngineHasNoMove() {
        host.evaluationEnabled = false;
        flow.startEngineMoveSearch(1200);
        flow.onBestMove("(none)");

        assertEquals(Arrays.asList("restoreStrength", "engineMove:null"), host.events);
    }

    @Test
    public void analysis_isSkippedWhenNotWantedOrRedundant() {
        host.evaluationEnabled = false;
        flow.maybeStartAnalysis();
        host.evaluationEnabled = true;
        host.training = true;
        flow.maybeStartAnalysis();
        host.training = false;
        host.engineReady = false;
        flow.maybeStartAnalysis();
        host.engineReady = true;
        host.engineAboutToMove = true;
        flow.maybeStartAnalysis();

        assertTrue(engine.commands.isEmpty());

        host.engineAboutToMove = false;
        flow.maybeStartAnalysis();

        assertEquals(1, engine.count("go"));
    }

    @Test
    public void evaluation_isSearchedAtFullStrengthWhateverTheOpponentsElo() {
        host.evaluationEnabled = false;
        flow.startEngineMoveSearch(1200);
        flow.onBestMove("e2e4");
        game.applyUciMove("e2e4");

        host.evaluationEnabled = true;
        flow.maybeStartAnalysis();

        assertEquals(
                Arrays.asList(
                        "stop",
                        "position ",
                        "go 1200",
                        "stop",
                        "fullStrength",
                        "position e2e4",
                        "go 1500"),
                engine.commands);
        assertEquals(1, java.util.Collections.frequency(host.events, "restoreStrength"));
    }

    @Test
    public void evaluation_isReportedForWhiteWhicheverSideIsToMove() {
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        game.applyUciMove("e2e4");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp -25 pv e7e5");
        flow.onInfo("info depth 11 score mate 3 pv e7e5");

        assertEquals(Arrays.asList("eval:30", "eval:25", "mate:-3"), host.events);
    }

    @Test
    public void aReplyToAnAbandonedSearchIsDiscarded() {
        flow.startEngineMoveSearch(1200);
        flow.abandonPendingSearches();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");

        // Neither an evaluation nor the move search that would have followed it.
        assertEquals(Arrays.asList("abandoned"), host.events);
        assertEquals(1, engine.count("go"));
    }

    @Test
    public void repliesArriveInTheOrderTheSearchesWereStarted() {
        // An analysis search is still running when the engine's own move is asked for: Stockfish
        // answers the stopped one first, and that answer must not be taken for the move.
        flow.maybeStartAnalysis();
        host.evaluationEnabled = false;
        flow.startEngineMoveSearch(1200);

        flow.onBestMove("g1f3");
        assertEquals(Arrays.asList("restoreStrength"), host.events);
        flow.onBestMove("e2e4");

        assertEquals(Arrays.asList("restoreStrength", "engineMove:e2e4"), host.events);
    }

    @Test
    public void engineMoveSearch_evaluatesThePositionAtFullStrengthFirst() {
        game.applyUciMove("e2e4");

        flow.startEngineMoveSearch(1200);

        assertEquals(
                Arrays.asList("stop", "fullStrength", "position e2e4", "go 400"), engine.commands);
        flow.onInfo("info depth 12 score cp -20 pv e7e5");
        flow.onBestMove("e7e5");

        // Only now the move search, at the opponent's strength.
        assertEquals(Arrays.asList("eval:20", "restoreStrength"), host.events);
        assertEquals(
                Arrays.asList("stop", "position e2e4", "go 1200"),
                engine.commands.subList(4, engine.commands.size()));

        // Its last line is the score of the weaker move picked on purpose: no evaluation.
        flow.onInfo("info depth 9 score cp -700 pv a7a6");
        flow.onBestMove("a7a6");

        assertEquals(Arrays.asList("eval:20", "restoreStrength", "engineMove:a7a6"), host.events);
    }

    @Test
    public void engineMoveSearch_runsOncePerPosition() {
        // A new game asks for the engine's move itself and again when the engine reports ready.
        flow.startEngineMoveSearch(1200);
        flow.startEngineMoveSearch(1200);

        assertEquals(1, engine.count("go"));
        flow.onBestMove("e2e4"); // the evaluation before the move search
        flow.startEngineMoveSearch(1200);
        assertEquals(2, engine.count("go"));
        flow.onBestMove("e2e4");
        assertEquals(Arrays.asList("restoreStrength", "engineMove:e2e4"), host.events);

        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        flow.startEngineMoveSearch(1200);
        assertEquals(3, engine.count("go"));
    }

    @Test
    public void evaluation_ignoresLinesOfASearchReplacedByANewerOne() {
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 200 pv e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("e2e4");
        flow.maybeStartAnalysis();
        // Stockfish has not got round to the "stop" yet: one more line about the position before
        // e4. It is neither Black's evaluation nor the result of White's move.
        flow.onInfo("info depth 12 score cp 200 pv e2e4");
        flow.onBestMove("e2e4");

        assertEquals(Arrays.asList("eval:200", "quality:null:0"), host.events);

        flow.onInfo("info depth 10 score cp -190 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals(
                Arrays.asList("eval:200", "quality:null:0", "eval:190", "quality:null:10"),
                host.events);
    }

    @Test
    public void evaluation_ignoresALineArrivingAfterTheLastMoveOfTheGame() {
        for (String uci : new String[] {"f2f3", "e7e5", "g2g4"}) {
            game.applyUciMove(uci);
        }
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate 1 pv d8h4");
        game.applyUciMove("d8h4");
        flow.maybeStartAnalysis(); // game over: nothing left to search

        flow.onInfo("info depth 11 score mate 1 pv d8h4");

        assertEquals(Arrays.asList("mate:-1"), host.events);
    }

    @Test
    public void moveQuality_gradesTheMoveOnceTheResultingPositionIsEvaluated() {
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");

        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.maybeStartAnalysis();
        // Black, now to move, is 130 ahead: White went from +30 to -130.
        flow.onInfo("info depth 10 score cp 130 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals(
                Arrays.asList("eval:30", "quality:null:0", "eval:-130", "quality:MISTAKE:160"),
                host.events);
    }

    @Test
    public void moveQuality_isNotGradedWithoutAnEvalOfThePositionLeft() {
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 130 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals(Arrays.asList("quality:null:0", "eval:-130"), host.events);
    }

    @Test
    public void moveQuality_gradesThePlayersMoveWhenTheOpponentRepliesBeforeTheSearchIsThrough() {
        // Maia answers within 1.4 s, the search of the position takes 1.5 s.
        host.autoSide = Side.BLACK;
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 130 pv e7e5");

        flow.recordMoveQualityBaseline();
        game.applyUciMove("e7e5");
        flow.maybeStartAnalysis();
        flow.onBestMove("e7e5");
        flow.onInfo("info depth 10 score cp -140 pv d2d4");
        flow.onBestMove("d2d4");

        // The grade is White's; Black's reply is neither graded nor does it take the grade down.
        assertEquals(
                Arrays.asList(
                        "eval:30",
                        "quality:null:0",
                        "eval:-130",
                        "quality:MISTAKE:160",
                        "eval:-140"),
                host.events);
    }

    @Test
    public void moveQuality_thePlayersGradeOutlastsTheEnginesOwnReply() {
        host.autoSide = Side.BLACK;
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.startEngineMoveSearch(1200);
        flow.onInfo("info depth 10 score cp 130 pv e7e5");
        flow.onBestMove("e7e5");
        // The weakened engine is about to play a move that does not punish f3; the grade has
        // been taken from the full-strength evaluation before.
        flow.onInfo("info depth 9 score cp -20 pv a7a6");
        flow.onBestMove("a7a6");
        // What the host does with the engine's move:
        flow.recordMoveQualityBaseline();
        game.applyUciMove("a7a6");

        assertEquals(
                Arrays.asList(
                        "eval:30",
                        "quality:null:0",
                        "eval:-130",
                        "quality:MISTAKE:160",
                        "restoreStrength",
                        "engineMove:a7a6"),
                host.events);

        // The player's next move takes it down.
        flow.recordMoveQualityBaseline();
        assertEquals("quality:null:0", host.events.get(host.events.size() - 1));
    }

    @Test
    public void hint_searchesAtFullStrengthAndCollectsTheAlternatives() {
        flow.requestHint();
        assertTrue(flow.isWaitingForHint());
        flow.requestHint(); // a second press while waiting changes nothing

        assertEquals(
                Arrays.asList("stop", "fullStrength", "multipv 3", "position ", "go 1500"),
                engine.commands);

        flow.onInfo("info depth 10 multipv 1 score cp 40 pv e2e4 e7e5");
        flow.onInfo("info depth 10 multipv 2 score cp 30 pv d2d4 d7d5");
        flow.onBestMove("e2e4");

        assertFalse(flow.isWaitingForHint());
        assertEquals(Arrays.asList("hint:e2e4"), host.events);
        assertEquals("d2d4", flow.hintCandidates().move(1));
        assertEquals("multipv 1", engine.commands.get(engine.commands.size() - 1));
    }

    @Test
    public void hint_isGivenUpWhenThePositionMovesOn() {
        flow.requestHint();
        flow.onInfo("info depth 10 multipv 1 score cp 40 pv e2e4 e7e5");
        game.applyUciMove("d2d4");
        flow.maybeStartAnalysis();

        assertFalse(flow.isWaitingForHint());
        // MultiPV is back to 1 before the new search's "go".
        assertEquals(
                Arrays.asList(
                        "stop",
                        "fullStrength",
                        "multipv 3",
                        "position ",
                        "go 1500",
                        "stop",
                        "multipv 1",
                        "fullStrength",
                        "position d2d4",
                        "go 1500"),
                engine.commands);

        flow.onInfo("info depth 11 multipv 2 score cp 10 pv d2d4 d7d5");
        flow.onBestMove("e2e4");
        flow.onInfo("info depth 10 multipv 1 score cp -20 pv d7d5");

        // No arrow for the position left, and the stopped search's lines are no evaluation.
        assertEquals(Arrays.asList("eval:20"), host.events);
    }

    @Test
    public void hint_isNotCutShortByAnEvaluationOfTheSamePosition() {
        flow.requestHint();
        flow.maybeStartAnalysis();

        assertTrue(flow.isWaitingForHint());
        assertEquals(1, engine.count("go"));
    }

    @Test
    public void hint_isRefusedWhileTheBoardCannotBePlayedOn() {
        host.boardInteractive = false;

        flow.requestHint();

        assertFalse(flow.isWaitingForHint());
        assertTrue(engine.commands.isEmpty());
    }

    @Test
    public void abandoningAHintSearchRestoresMultiPv() {
        flow.requestHint();

        flow.abandonPendingSearches();

        assertFalse(flow.isWaitingForHint());
        assertEquals("multipv 1", engine.commands.get(engine.commands.size() - 1));
        // Once the stopped hint search has answered, the next search's info lines are an
        // evaluation again, not hint candidates.
        flow.maybeStartAnalysis();
        flow.onBestMove("e2e4");
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        assertEquals(Arrays.asList("abandoned", "eval:30"), host.events);
    }

    @Test
    public void postGameAnalysis_replaysEveryPositionAndReportsTheEvals() {
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        int generationBefore = flow.generation();

        flow.startPostGameAnalysis();

        assertTrue(flow.isPostGameAnalysisRunning());
        assertTrue(flow.generation() != generationBefore);
        assertEquals(3, flow.postGamePositionsTotal());
        int[] scores = {20, -35, 30};
        for (int i = 0; i < scores.length; i++) {
            assertEquals(i, flow.postGamePositionsDone());
            flow.onInfo("info depth 8 score cp " + scores[i] + " pv a2a3");
            flow.onBestMove("a2a3");
        }

        assertFalse(flow.isPostGameAnalysisRunning());
        assertEquals(Arrays.asList("e2e4", "e7e5"), host.reportMoves);
        assertEquals(Arrays.asList(20, -35, 30), host.reportEvals);
        assertEquals(Arrays.asList("abandoned", "report"), host.events);
        assertTrue(
                engine.commands.containsAll(
                        Arrays.asList("position ", "position e2e4", "position e2e4 e7e5")));
        assertEquals(3, engine.count("go 400"));
    }

    @Test
    public void postGameAnalysis_gradesFromOneLineAndSearchesOnlyMistakesForThree() {
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        game.applyUciMove("g1f3");

        flow.startPostGameAnalysis();
        // First pass: one line per position, as for any eval.
        assertFalse(engine.commands.contains("multipv 3"));
        int[] scores = {20, -20, 280, -30};
        String[] best = {"e2e4", "d7d5", "d2d4", "b8c6"};
        for (int i = 0; i < scores.length; i++) {
            flow.onInfo("info depth 8 score cp " + scores[i] + " pv " + best[i]);
            flow.onBestMove(best[i]);
        }
        // 1...e5 lost 260 cp (a mistake), 2.Nf3 lost 250 (a mistake too): both searched again.
        assertTrue(flow.isPostGameAnalysisRunning());
        assertEquals(4, flow.postGamePositionsDone());
        assertEquals(6, flow.postGamePositionsTotal());
        assertEquals(
                Arrays.asList(
                        "multipv 3",
                        "position e2e4",
                        "go " + EngineSearchFlow.POST_GAME_REFINE_MOVETIME_MS),
                engine.commands.subList(engine.commands.size() - 3, engine.commands.size()));
        flow.onInfo("info depth 12 multipv 1 score cp -15 pv d7d5 e4d5");
        flow.onInfo("info depth 12 multipv 2 score cp -25 pv c7c5 g1f3");
        flow.onInfo("info depth 12 multipv 3 score cp -60 pv e7e6 d2d4");
        flow.onBestMove("d7d5");
        assertEquals(5, flow.postGamePositionsDone());
        assertEquals("position e2e4 e7e5", engine.commands.get(engine.commands.size() - 2));
        flow.onInfo("info depth 12 multipv 1 score mate 3 pv d2d4");
        flow.onBestMove("d2d4");

        assertFalse(flow.isPostGameAnalysisRunning());
        // The grades' evals are the first pass's, untouched by the second searches.
        assertEquals(Arrays.asList(20, -20, 280, -30), host.reportEvals);
        List<List<MoveCandidate>> candidates = flow.postGameCandidates();
        assertEquals(4, candidates.size());
        assertEquals(List.of(new MoveCandidate("e2e4", 20)), candidates.get(0));
        // (Position 1's first-pass line, d7d5, was replaced by the second search's three.)
        assertEquals(
                List.of(
                        new MoveCandidate("d7d5", -15),
                        new MoveCandidate("c7c5", -25),
                        new MoveCandidate("e7e6", -60)),
                candidates.get(1));
        assertEquals(
                List.of(new MoveCandidate("d2d4", MoveQuality.mateToCp(3))), candidates.get(2));
        assertEquals(List.of(new MoveCandidate("b8c6", -30)), candidates.get(3));
        assertEquals("multipv 1", engine.commands.get(engine.commands.size() - 1));
        assertEquals(4, engine.count("go 400"));
    }

    @Test
    public void postGameAnalysis_theBestMovePlayed_losesNothing() {
        game.applyUciMove("e2e4");
        game.applyUciMove("d7d5");

        flow.startPostGameAnalysis();
        // 1.e4 is the best move, but the next, separate search scores the position 90 cp worse.
        flow.onInfo("info depth 8 score cp 40 pv e2e4");
        flow.onBestMove("e2e4");
        flow.onInfo("info depth 8 score cp 50 pv d7d5");
        flow.onBestMove("d7d5");
        flow.onInfo("info depth 8 score cp 30 pv e4d5");
        flow.onBestMove("e4d5");

        assertFalse(flow.isPostGameAnalysisRunning());
        // After 1.e4 the position is worth what the search before gave it: no loss, no grade.
        // 1...d5 was best as well, and its next score (30) is no worse for Black: kept.
        assertEquals(Arrays.asList(40, -40, 30), host.reportEvals);
    }

    @Test
    public void postGameAnalysis_aGameEndingInRepetition_endsAtZero() {
        for (String move :
                List.of("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1", "f6g8")) {
            game.applyUciMove(move);
        }
        flow.startPostGameAnalysis();
        String[] best = {"e2e4", "e7e5", "d2d4", "d7d5", "e2e4", "e7e5", "d2d4", "d7d5"};
        for (String move : best) {
            flow.onInfo("info depth 8 score cp 20 pv " + move);
            flow.onBestMove(move);
        }
        assertFalse(flow.isPostGameAnalysisRunning());
        assertEquals(9, host.reportEvals.size());
        assertEquals(Integer.valueOf(0), host.reportEvals.get(8));
    }

    @Test
    public void postGameAnalysis_withoutMistakes_searchesEachPositionOnce() {
        game.applyUciMove("e2e4");

        flow.startPostGameAnalysis();
        flow.onInfo("info depth 8 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        flow.onInfo("info depth 8 score cp -25 pv e7e5");
        flow.onBestMove("e7e5");

        assertFalse(flow.isPostGameAnalysisRunning());
        assertEquals(Arrays.asList(30, -25), host.reportEvals);
        assertFalse(engine.commands.contains("multipv 3"));
    }

    @Test
    public void mistakePositions_includesTheFirstMoveButNoInaccuracies() {
        // ply 0 loses 400, ply 1 loses 100 (inaccuracy), ply 2 loses 150.
        assertEquals(
                List.of(0, 2), EngineSearchFlow.mistakePositions(Arrays.asList(0, 400, -300, 450)));
        assertEquals(List.of(), EngineSearchFlow.mistakePositions(List.of(20)));
    }

    @Test
    public void abandoningASecondPostGameSearchRestoresMultiPv() {
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        flow.startPostGameAnalysis();
        int[] scores = {20, -20, 300};
        for (int score : scores) {
            flow.onInfo("info depth 8 score cp " + score + " pv a2a3");
            flow.onBestMove("a2a3");
        }
        assertTrue(engine.commands.contains("multipv 3"));

        flow.abandonPendingSearches();

        assertFalse(flow.isPostGameAnalysisRunning());
        assertEquals("multipv 1", engine.commands.get(engine.commands.size() - 1));
    }

    @Test
    public void postGameAnalysis_lineWithoutRankCountsAsTheBest() {
        game.applyUciMove("e2e4");

        flow.startPostGameAnalysis();
        flow.onInfo("info depth 8 score cp 20 pv e2e4");
        flow.onBestMove("e2e4");
        flow.onInfo("info depth 8 score cp -20 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals(Arrays.asList(20, -20), host.reportEvals);
        assertEquals(List.of(new MoveCandidate("e2e4", 20)), flow.postGameCandidates().get(0));
    }

    @Test
    public void abandoningAPostGameAnalysis_dropsIt() {
        game.applyUciMove("e2e4");
        flow.startPostGameAnalysis();

        flow.abandonPendingSearches();

        assertFalse(flow.isPostGameAnalysisRunning());
        assertFalse(engine.commands.contains("multipv 3"));
        assertTrue(flow.postGameCandidates().isEmpty());
    }

    @Test
    public void postGameAnalysis_replaysAChess960GameUnderChess960Rules() {
        game.loadFen("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w HAha - 0 1", true);
        game.applyUciMove("e1h1"); // O-O
        game.applyUciMove("e8a8"); // O-O-O

        flow.startPostGameAnalysis();
        for (int i = 0; i < 3; i++) {
            flow.onInfo("info depth 8 score cp 10 pv a2a3");
            flow.onBestMove("a2a3");
        }

        assertEquals(Arrays.asList("e1h1", "e8a8"), host.reportMoves);
        int chess960 = engine.commands.indexOf("chess960 true");
        assertTrue(chess960 >= 0);
        assertTrue(chess960 < engine.commands.indexOf("position "));
        assertTrue(engine.commands.contains("position e1h1 e8a8"));
    }

    @Test
    public void postGameAnalysis_scoresAFinalCheckmateWithoutSearchingIt() {
        for (String uci : new String[] {"f2f3", "e7e5", "g2g4", "d8h4"}) {
            game.applyUciMove(uci);
        }
        assertTrue(game.isCheckmate());

        flow.startPostGameAnalysis();
        for (int i = 0; i < 4; i++) {
            flow.onInfo("info depth 8 score cp 0 pv a2a3");
            flow.onBestMove("a2a3");
        }

        assertEquals(4, engine.count("go"));
        // White, to move in the final position, is mated.
        assertEquals(Integer.valueOf(-MoveQuality.mateToCp(0)), host.reportEvals.get(4));
    }

    @Test
    public void postGameAnalysis_needsMovesToReplay() {
        flow.startPostGameAnalysis();

        assertFalse(flow.isPostGameAnalysisRunning());
        assertTrue(engine.commands.isEmpty());
    }

    @Test
    public void engineError_dropsEverythingQueued() {
        flow.requestHint();

        flow.onEngineError();
        flow.onBestMove("e2e4");

        assertFalse(flow.isWaitingForHint());
        assertTrue(host.events.isEmpty());
        assertNull(flow.hintCandidates().move(0));
    }

    @Test
    public void abandoningBeforeAnEngineExistsIsHarmless() {
        EngineSearchFlow withoutEngine = new EngineSearchFlow(game, host);

        withoutEngine.abandonPendingSearches();

        assertEquals(Arrays.asList("abandoned"), host.events);
    }

    @Test
    public void moveQuality_stalematingInsteadOfMating_isGradedFromTheVerdict() {
        game.loadFen("7k/8/6K1/5Q2/8/8/8/8 w - - 0 1");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate 1 pv f5f8");
        flow.onBestMove("f5f8");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f5f7"); // stalemate

        flow.gradeFinishingMove();

        assertEquals("quality:BLUNDER:1000", host.events.get(host.events.size() - 1));
    }

    @Test
    public void moveQuality_theMatingMove_losesNothing() {
        game.loadFen("7k/8/6K1/5Q2/8/8/8/8 w - - 0 1");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate 1 pv f5f8");
        flow.onBestMove("f5f8");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f5f8");

        flow.gradeFinishingMove();

        assertEquals("quality:null:0", host.events.get(host.events.size() - 1));
    }

    @Test
    public void moveQuality_aMoveMadeWhileStockfishHung_isGradedByTheRestartedOne() {
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.onEngineError();
        flow.abandonPendingSearchesForRestart();

        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 130 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals("quality:MISTAKE:160", host.events.get(host.events.size() - 1));
    }

    @Test
    public void moveQuality_aSlowerMateIsNoLoss() {
        // White mates in 3, then Black is mated in 5: still mating.
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate 3 pv e2e4");
        flow.onBestMove("e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("e2e4");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate -5 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals("quality:null:0", host.events.get(host.events.size() - 1));
    }

    @Test
    public void moveQuality_allowingAMateCostsTheCappedLoss() {
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score cp 30 pv e2e4");
        flow.onBestMove("e2e4");
        flow.recordMoveQualityBaseline();
        game.applyUciMove("f2f3");
        flow.maybeStartAnalysis();
        flow.onInfo("info depth 10 score mate 1 pv e7e5");
        flow.onBestMove("e7e5");

        assertEquals("quality:BLUNDER:1000", host.events.get(host.events.size() - 1));
    }

    @Test
    public void liveAnalysis_doesNotStartWhileThePostGameAnalysisRuns() {
        game.applyUciMove("e2e4");
        flow.startPostGameAnalysis();
        int commands = engine.commands.size();

        flow.maybeStartAnalysis();

        assertEquals(commands, engine.commands.size());
    }

    @Test
    public void aHintSearchedBeforeAMove_isNotShownOnTheNewPosition() {
        host.evaluationEnabled = false;
        flow.requestHint();
        game.applyUciMove("e2e4"); // no search follows, e.g. against Maia or a human

        flow.onBestMove("e2e4");

        assertFalse(flow.isWaitingForHint());
        assertTrue(host.events.isEmpty());
        assertEquals("multipv 1", engine.commands.get(engine.commands.size() - 1));
    }

    @Test
    public void postGameAnalysis_fromAnEarlierPosition_analysesTheWholeLine() {
        for (String uci : new String[] {"f2f3", "e7e5", "g2g4", "d8h4"}) {
            game.applyUciMove(uci);
        }
        game.jumpToPly(1);

        flow.startPostGameAnalysis();
        assertEquals(5, flow.postGamePositionsTotal());
        for (int i = 0; i < 4; i++) {
            flow.onInfo("info depth 8 score cp 0 pv a2a3");
            flow.onBestMove("a2a3");
        }

        assertEquals(Arrays.asList("f2f3", "e7e5", "g2g4", "d8h4"), host.reportMoves);
        assertEquals(4, engine.count("go"));
        // The line ends in mate, although the board shows the position after 1. f3.
        assertEquals(Integer.valueOf(-MoveQuality.mateToCp(0)), host.reportEvals.get(4));
        assertEquals(1, game.moveCount());
    }

    @Test
    public void postGameAnalysis_atTheStartOfAKnownLine_stillAnalysesIt() {
        game.applyUciMove("e2e4");
        game.jumpToPly(0);

        flow.startPostGameAnalysis();

        assertTrue(flow.isPostGameAnalysisRunning());
        assertEquals(2, flow.postGamePositionsTotal());
    }

    @Test
    public void postGameAnalysis_searchesAgainOnlyTheMistakesOfTheSidesGiven() {
        game.applyUciMove("e2e4");
        game.applyUciMove("e7e5");
        game.applyUciMove("g1f3");

        flow.startPostGameAnalysis(EnumSet.of(Side.WHITE));
        int[] scores = {20, -20, 280, -30};
        for (int score : scores) {
            flow.onInfo("info depth 8 score cp " + score + " pv a2a3");
            flow.onBestMove("a2a3");
        }
        // 1...e5 (Black) and 2.Nf3 (White) are mistakes; only White's is searched again.
        assertEquals(5, flow.postGamePositionsTotal());
        assertEquals("position e2e4 e7e5", engine.commands.get(engine.commands.size() - 2));
        flow.onBestMove("d2d4");
        assertFalse(flow.isPostGameAnalysisRunning());
    }

    @Test
    public void mistakePositions_capsMateScores() {
        // Ply 0 walks into a mate. Ply 1: mate in 2 for the mover, then mated in 5 for the
        // opponent: still mating, no mistake.
        assertEquals(
                List.of(0),
                EngineSearchFlow.mistakePositions(
                        Arrays.asList(0, MoveQuality.mateToCp(2), -MoveQuality.mateToCp(5))));
    }
}
