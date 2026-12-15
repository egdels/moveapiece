/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.puzzle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.analysis.MoveCandidate;
import de.schliweb.moveapiece.analysis.MoveQuality;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.puzzle.MistakePractice.Mistake;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

/** {@link MistakePractice}, and its puzzles played through {@link PuzzleFlow}. */
public class MistakePracticeTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    /** 1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6?? 4. Qxf7# - Black's third move is the blunder. */
    private static final List<String> SCHOLARS_MATE =
            List.of("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6", "h5f7");

    private static final List<String> SCHOLARS_MATE_SAN =
            List.of("e4", "e5", "Qh5", "Nc6", "Bc4", "Nf6", "Qxf7#");

    /** Every move but 3...Nf6 loses under 50 cp; that one loses 850. */
    private static final List<Integer> SCHOLARS_MATE_EVALS =
            List.of(30, -30, 40, -40, 40, -50, 900, -MoveQuality.mateToCp(0));

    /** g6 is best, Qe7 nearly as good (20 cp), Qf6 not (90 cp). */
    private static List<List<MoveCandidate>> scholarsMateCandidates() {
        List<List<MoveCandidate>> candidates = new ArrayList<>();
        for (int i = 0; i < SCHOLARS_MATE_EVALS.size(); i++) {
            candidates.add(List.of(new MoveCandidate("a2a3", 0)));
        }
        candidates.set(
                5,
                List.of(
                        new MoveCandidate("g7g6", -60),
                        new MoveCandidate("d8e7", -80),
                        new MoveCandidate("d8f6", -150)));
        candidates.set(7, List.of()); // the final checkmate is not searched
        return candidates;
    }

    private static List<Mistake> scholarsMateMistakes(Set<Side> sides) {
        return MistakePractice.find(
                START,
                false,
                SCHOLARS_MATE,
                SCHOLARS_MATE_EVALS,
                scholarsMateCandidates(),
                SCHOLARS_MATE_SAN,
                sides);
    }

    /** The blunder with Maia giving g6, Qe7 (both good) and the rest these chances. */
    private static Mistake judged(float g6, float qe7, List<Integer> evals) {
        List<Map<String, Float>> chances = new ArrayList<>();
        for (int i = 0; i < SCHOLARS_MATE.size(); i++) {
            chances.add(Map.of());
        }
        chances.set(5, Map.of("g7g6", g6, "d8e7", qe7, "g8f6", 1 - g6 - qe7, "a7a6", 0f));
        List<List<MoveCandidate>> candidates = scholarsMateCandidates();
        candidates.set(
                5,
                List.of(
                        new MoveCandidate("g7g6", -60),
                        new MoveCandidate("d8e7", -80),
                        new MoveCandidate("d8f6", -250)));
        return MistakeInsight.judge(
                        scholarsMateMistakes(Set.of(Side.BLACK)), evals, candidates, chances, 1500)
                .get(0);
    }

    @Test
    public void judge_addsUpTheChancesOfAllGoodMoves() {
        MistakeInsight insight = judged(0.5f, 0.3f, SCHOLARS_MATE_EVALS).insight();
        assertEquals(0.8, insight.chance(), 1e-6);
        assertEquals(8, insight.outOfTen());
        assertEquals(1500, insight.rating());
        assertEquals(MistakeInsight.Verdict.AVOIDABLE, insight.verdict());
        assertEquals(
                MistakeInsight.Verdict.HARD,
                judged(0.1f, 0.05f, SCHOLARS_MATE_EVALS).insight().verdict());
        assertNull(judged(0.3f, 0.1f, SCHOLARS_MATE_EVALS).insight().verdict());
    }

    @Test
    public void judge_takesTheLimitsExactly() {
        assertEquals(MistakeInsight.Verdict.AVOIDABLE, verdict(0.6f, 0f));
        assertNull(verdict(0.59f, 0f));
        assertNull(verdict(0.2f, 0f));
        assertEquals(MistakeInsight.Verdict.HARD, verdict(0.19f, 0f));
    }

    private static MistakeInsight.Verdict verdict(float g6, float qe7) {
        return judged(g6, qe7, SCHOLARS_MATE_EVALS).insight().verdict();
    }

    /** The insight for a mistake in a position with these engine lines and Maia's chances. */
    private static MistakeInsight insight(
            List<MoveCandidate> candidates, Map<String, Float> chances) {
        Mistake mistake =
                new Mistake(
                        scholarsMateMistakes(Set.of(Side.BLACK)).get(0).puzzle(),
                        0,
                        "1.",
                        "x",
                        MoveQuality.MISTAKE,
                        null);
        return MistakeInsight.judge(
                        List.of(mistake),
                        List.of(0, 0),
                        List.of(candidates),
                        List.of(chances),
                        1500)
                .get(0)
                .insight();
    }

    @Test
    public void judge_callsNothingHardWhereManyPlayAnotherSoundMove() {
        // 60 cp below the best: not the solution, but no mistake either.
        assertNull(
                insight(
                        List.of(
                                new MoveCandidate("a", 120),
                                new MoveCandidate("b", 60),
                                new MoveCandidate("c", -60)),
                        Map.of("a", 0.1f, "b", 0.7f, "c", 0.1f, "d", 0.1f)));
        // A won position instead of the mate.
        assertNull(
                insight(
                        List.of(
                                new MoveCandidate("a", MoveQuality.mateToCp(6)),
                                new MoveCandidate("b", 900),
                                new MoveCandidate("c", 100)),
                        Map.of("a", 0.05f, "b", 0.8f, "c", 0.1f, "d", 0.05f)));
        // Three sound moves: a fourth one may be what everybody plays.
        List<MoveCandidate> sound =
                List.of(
                        new MoveCandidate("a", 120),
                        new MoveCandidate("b", 60),
                        new MoveCandidate("c", 50));
        assertNull(insight(sound, Map.of("a", 0.05f, "b", 0.05f, "c", 0.05f, "d", 0.85f)));
        // 150 below is a mistake, so nobody's way out.
        assertEquals(
                MistakeInsight.Verdict.HARD,
                insight(
                                List.of(new MoveCandidate("a", 120), new MoveCandidate("b", -30)),
                                Map.of("a", 0.1f, "b", 0.8f, "c", 0.1f))
                        .verdict());
    }

    @Test
    public void judge_saysAtLeastWhereMoreMovesMayBeGood() {
        List<MoveCandidate> good = List.of(new MoveCandidate("a", 20), new MoveCandidate("b", 0));
        MistakeInsight atLeast = insight(good, Map.of("a", 0.6f, "b", 0.19f, "c", 0.21f));
        assertTrue(atLeast.atLeast());
        assertEquals(7, atLeast.outOfTen());
        // With every legal move looked at, the number is exact.
        MistakeInsight exact = insight(good, Map.of("a", 0.6f, "b", 0.19f));
        assertTrue(!exact.atLeast());
        // Rounded down, as 0.79 is not yet eight in ten.
        assertEquals(7, exact.outOfTen());
    }

    @Test
    public void judge_followsThePliesOfAGameBlackBegins() {
        List<Mistake> mistakes =
                MistakePractice.find(
                        "4k3/8/8/8/8/8/8/R3K3 b - - 0 1",
                        false,
                        List.of("e8d8", "a1a8"),
                        List.of(0, 300, 0),
                        List.of(
                                List.of(
                                        new MoveCandidate("e8e7", 0),
                                        new MoveCandidate("e8d8", -300)),
                                List.of(
                                        new MoveCandidate("e1e2", 300),
                                        new MoveCandidate("a1a8", 0)),
                                List.of()),
                        List.of("Kd8", "Ra8+"),
                        Set.of(Side.WHITE, Side.BLACK));
        List<Mistake> judged =
                MistakeInsight.judge(
                        mistakes,
                        List.of(0, 300, 0),
                        List.of(
                                List.of(
                                        new MoveCandidate("e8e7", 0),
                                        new MoveCandidate("e8d8", -300)),
                                List.of(
                                        new MoveCandidate("e1e2", 300),
                                        new MoveCandidate("a1a8", 0)),
                                List.of()),
                        List.of(
                                Map.of("e8e7", 0.1f, "e8d8", 0.8f, "e8f7", 0.1f),
                                Map.of("e1e2", 0.9f, "a1a8", 0.1f)),
                        1500);
        assertEquals(List.of(1, 0), judged.stream().map(Mistake::ply).toList());
        assertEquals("1...", judged.get(1).moveLabel());
        assertEquals(MistakeInsight.Verdict.HARD, judged.get(1).insight().verdict());
    }

    @Test
    public void judge_knowsNothingWhereMoreMovesMayBeGood() {
        List<List<MoveCandidate>> allGood = scholarsMateCandidates();
        allGood.set(5, List.of(new MoveCandidate("g7g6", -60), new MoveCandidate("d8e7", -80)));
        List<Map<String, Float>> chances =
                new ArrayList<>(Collections.nCopies(SCHOLARS_MATE.size(), Map.of()));
        chances.set(5, Map.of("g7g6", 0.1f, "d8e7", 0.1f, "d8f6", 0.8f));
        List<Mistake> mistakes = scholarsMateMistakes(Set.of(Side.BLACK));
        assertNull(
                MistakeInsight.judge(mistakes, SCHOLARS_MATE_EVALS, allGood, chances, 1500)
                        .get(0)
                        .insight());
        chances.set(5, Map.of("g7g6", 0.7f, "d8e7", 0.1f, "d8f6", 0.2f));
        assertEquals(
                MistakeInsight.Verdict.AVOIDABLE,
                MistakeInsight.judge(mistakes, SCHOLARS_MATE_EVALS, allGood, chances, 1500)
                        .get(0)
                        .insight()
                        .verdict());
    }

    @Test
    public void judge_putsTheAvoidableFirstAndEachGroupsFarAheadOnesLast() {
        Mistake one = scholarsMateMistakes(Set.of(Side.BLACK)).get(0);
        List<Mistake> mistakes = new ArrayList<>();
        for (int ply = 0; ply < 5; ply++) {
            mistakes.add(new Mistake(one.puzzle(), ply, ply + ".", "x", MoveQuality.MISTAKE, null));
        }
        // Lost before ply 0, won before and after ply 1, so lost before ply 2.
        List<Integer> evals = List.of(-600, 900, -500, 0, 0, 0);
        List<List<MoveCandidate>> candidates =
                Collections.nCopies(
                        5, List.of(new MoveCandidate("a", 0), new MoveCandidate("b", -200)));
        List<Map<String, Float>> chances =
                List.of(
                        Map.of("a", 0.9f, "b", 0.1f),
                        Map.of("a", 0.1f, "b", 0.9f),
                        Map.of("a", 0.7f, "b", 0.3f),
                        Map.of("a", 0.4f, "b", 0.6f),
                        Map.of("a", 0.8f, "b", 0.2f));
        List<Mistake> judged = MistakeInsight.judge(mistakes, evals, candidates, chances, 1200);
        assertEquals(List.of(4, 0, 2, 3, 1), judged.stream().map(Mistake::ply).toList());
        assertEquals(3, MistakeInsight.avoidable(judged));
        // Only ply 1 is hard to see.
        assertEquals(0, MistakeInsight.allHard(judged, List.of(0, 1)));
        assertEquals(1, MistakeInsight.allHard(judged, List.of(1)));
        assertEquals(0, MistakeInsight.allHard(judged, List.of()));
        // A listed mistake that is not among those judged, such as one in a lost position.
        assertEquals(0, MistakeInsight.allHard(judged.subList(4, 5), List.of(1, 7)));
    }

    @Test
    public void outOfTen_agreesWithTheVerdict() {
        assertEquals(
                1, new MistakeInsight(0.19, false, 1500, MistakeInsight.Verdict.HARD).outOfTen());
        assertEquals(5, new MistakeInsight(0.59, false, 1500, null).outOfTen());
        assertEquals(
                6,
                new MistakeInsight(0.6, false, 1500, MistakeInsight.Verdict.AVOIDABLE).outOfTen());
    }

    @Test
    public void judge_thePlayedMoveIsNoOtherSoundMove() {
        Mistake one = scholarsMateMistakes(Set.of(Side.BLACK)).get(0);
        List<Mistake> mistakes =
                List.of(new Mistake(one.puzzle(), 0, "1.", "b", MoveQuality.MISTAKE, null));
        // A deeper search finds b only 140 centipawns behind, and most play it.
        List<List<MoveCandidate>> candidates =
                List.of(List.of(new MoveCandidate("a", 120), new MoveCandidate("b", -20)));
        List<Map<String, Float>> chances = List.of(Map.of("a", 0.1f, "b", 0.9f));
        assertEquals(
                MistakeInsight.Verdict.HARD,
                MistakeInsight.judge(
                                mistakes, List.of("b"), List.of(0, 0), candidates, chances, 1500)
                        .get(0)
                        .insight()
                        .verdict());
        // Without the move played, b counts as another sound move: no word on it.
        assertNull(
                MistakeInsight.judge(mistakes, List.of(0, 0), candidates, chances, 1500)
                        .get(0)
                        .insight());
    }

    @Test
    public void judge_thePlayedMoveDoesNotHideThatTheOthersAreSound() {
        Mistake one = scholarsMateMistakes(Set.of(Side.BLACK)).get(0);
        List<Mistake> mistakes =
                List.of(new Mistake(one.puzzle(), 0, "1.", "c", MoveQuality.MISTAKE, null));
        // Best a, b a little worse but sound, c played; more legal moves not searched.
        List<List<MoveCandidate>> candidates =
                List.of(
                        List.of(
                                new MoveCandidate("a", 120),
                                new MoveCandidate("b", 20),
                                new MoveCandidate("c", 20)));
        List<Map<String, Float>> chances =
                List.of(Map.of("a", 0.1f, "b", 0.05f, "c", 0.7f, "d", 0.15f));
        assertNull(
                MistakeInsight.judge(
                                mistakes, List.of("c"), List.of(0, 0), candidates, chances, 1500)
                        .get(0)
                        .insight());
    }

    @Test
    public void find_turnsTheBlunderIntoAPuzzleFromThePreviousMove() {
        List<Mistake> mistakes = scholarsMateMistakes(Set.of(Side.BLACK));

        assertEquals(1, mistakes.size());
        Mistake mistake = mistakes.get(0);
        assertEquals("3...", mistake.moveLabel());
        assertEquals("Nf6", mistake.playedSan());
        assertEquals(MoveQuality.BLUNDER, mistake.quality());

        Puzzle puzzle = mistake.puzzle();
        ChessGame beforeBc4 = new ChessGame();
        for (String uci : SCHOLARS_MATE.subList(0, 4)) {
            beforeBc4.applyUciMove(uci);
        }
        assertEquals(beforeBc4.toFen(), puzzle.fen());
        assertEquals(List.of("f1c4", "g7g6"), puzzle.moves());
        assertEquals(Side.BLACK, puzzle.humanSide());
        assertEquals(Set.of("d8e7"), puzzle.alsoAccepted());
        assertEquals("mistake-5", puzzle.id());
    }

    @Test
    public void find_leavesOutAMistakeAmongTheBookMoves() {
        // 3... Nf6 is ply 5: a book move if the line is six plies long, not if it is five.
        for (int bookPlies : new int[] {5, 6}) {
            List<Mistake> mistakes =
                    MistakePractice.find(
                            START,
                            false,
                            SCHOLARS_MATE,
                            SCHOLARS_MATE_EVALS,
                            scholarsMateCandidates(),
                            SCHOLARS_MATE_SAN,
                            Set.of(Side.BLACK),
                            bookPlies);
            assertEquals("book plies " + bookPlies, bookPlies == 5 ? 1 : 0, mistakes.size());
        }
    }

    @Test
    public void find_leavesOutTheOtherSidesMistakes() {
        assertTrue(scholarsMateMistakes(Set.of(Side.WHITE)).isEmpty());
        assertEquals(1, scholarsMateMistakes(Set.of(Side.WHITE, Side.BLACK)).size());
    }

    @Test
    public void find_leavesOutInaccuracies() {
        List<Integer> evals = new ArrayList<>(SCHOLARS_MATE_EVALS);
        evals.set(6, 70); // 3...Nf6 now loses 120 cp: an inaccuracy only

        assertTrue(
                MistakePractice.find(
                                START,
                                false,
                                SCHOLARS_MATE,
                                evals,
                                scholarsMateCandidates(),
                                SCHOLARS_MATE_SAN,
                                Set.of(Side.BLACK))
                        .isEmpty());
    }

    /** 1. e4 "loses" 330 cp, d4 is best: the puzzle is White's first move alone. */
    private static Puzzle firstMoveMistake() {
        List<Integer> evals = new ArrayList<>(SCHOLARS_MATE_EVALS);
        evals.set(1, 300);
        List<List<MoveCandidate>> candidates = scholarsMateCandidates();
        candidates.set(0, List.of(new MoveCandidate("d2d4", 30)));

        List<Mistake> mistakes =
                MistakePractice.find(
                        START,
                        false,
                        SCHOLARS_MATE,
                        evals,
                        candidates,
                        SCHOLARS_MATE_SAN,
                        Set.of(Side.WHITE));
        assertEquals(1, mistakes.size());
        assertEquals("1.", mistakes.get(0).moveLabel());
        return mistakes.get(0).puzzle();
    }

    @Test
    public void find_turnsAMistakeOnTheFirstMoveIntoTheTraineesMoveAlone() {
        Puzzle puzzle = firstMoveMistake();

        assertEquals("mistake-0", puzzle.id());
        assertEquals(START, puzzle.fen());
        assertEquals(List.of("d2d4"), puzzle.moves());
        assertTrue(puzzle.humanMovesFirst());
        assertEquals(Side.WHITE, puzzle.humanSide());
    }

    @Test
    public void flow_letsTheTraineeBeginAFirstMovePuzzle() {
        Puzzle puzzle = firstMoveMistake();
        SilentHost host = new SilentHost();
        PuzzleFlow flow = new PuzzleFlow(new ChessGame(), host);

        flow.start(puzzle);

        assertTrue(flow.isHumanTurn());
        assertEquals(null, host.scheduled); // no opponent's move to wait for
        assertTrue(flow.canShowSolution());
        assertEquals(PuzzleFlow.MoveResult.CORRECT, flow.onUserMove("d2d4"));
        assertEquals(List.of("mistake-0/true"), host.completed);
    }

    @Test
    public void flow_resumesAFirstMovePuzzleWithTheTraineeToMove() {
        PuzzleFlow flow = new PuzzleFlow(new ChessGame(), new SilentHost());

        assertTrue(flow.resume(firstMoveMistake(), 0, false));
        assertTrue(flow.isHumanTurn());
    }

    @Test
    public void find_leavesOutAMistakeWhoseBestMoveIsTheOnePlayed() {
        List<List<MoveCandidate>> candidates = scholarsMateCandidates();
        candidates.set(5, List.of(new MoveCandidate("g8f6", -60)));

        assertTrue(
                MistakePractice.find(
                                START,
                                false,
                                SCHOLARS_MATE,
                                SCHOLARS_MATE_EVALS,
                                candidates,
                                SCHOLARS_MATE_SAN,
                                Set.of(Side.BLACK))
                        .isEmpty());
    }

    @Test
    public void find_leavesOutAMistakeWhosePlayedMoveIsNearlyAsGoodAsTheBest() {
        List<List<MoveCandidate>> candidates = scholarsMateCandidates();
        candidates.set(5, List.of(new MoveCandidate("g7g6", -60), new MoveCandidate("g8f6", -90)));

        assertTrue(
                MistakePractice.find(
                                START,
                                false,
                                SCHOLARS_MATE,
                                SCHOLARS_MATE_EVALS,
                                candidates,
                                SCHOLARS_MATE_SAN,
                                Set.of(Side.BLACK))
                        .isEmpty());
    }

    @Test
    public void isAccepted_withinHalfAPawnOrAnotherForcedMate() {
        MoveCandidate best = new MoveCandidate("a", 100);
        assertTrue(MistakePractice.isAccepted(best, new MoveCandidate("b", 50)));
        assertTrue(!MistakePractice.isAccepted(best, new MoveCandidate("c", 49)));

        MoveCandidate mateInTwo = new MoveCandidate("a", MoveQuality.mateToCp(2));
        assertTrue(
                MistakePractice.isAccepted(
                        mateInTwo, new MoveCandidate("b", MoveQuality.mateToCp(5))));
        assertTrue(!MistakePractice.isAccepted(mateInTwo, new MoveCandidate("c", 900)));
    }

    /** KQ vs K: a winning detour (mate in 8 instead of 5) is no mistake to practise. */
    @Test
    public void find_leavesOutALongerWayToMate() {
        String start = "7k/8/8/8/8/8/8/K5Q1 b - - 0 1";
        List<String> moves = List.of("h8h7", "a1b1");
        List<Integer> evals =
                List.of(
                        -MoveQuality.mateToCp(6),
                        MoveQuality.mateToCp(5),
                        -MoveQuality.mateToCp(8));
        List<List<MoveCandidate>> candidates =
                List.of(
                        List.of(new MoveCandidate("h8h7", -MoveQuality.mateToCp(6))),
                        List.of(new MoveCandidate("g1g5", MoveQuality.mateToCp(5))),
                        List.of(new MoveCandidate("h7h8", -MoveQuality.mateToCp(8))));

        assertTrue(
                MistakePractice.find(
                                start,
                                false,
                                moves,
                                evals,
                                candidates,
                                List.of(),
                                Set.of(Side.WHITE, Side.BLACK))
                        .isEmpty());
    }

    @Test
    public void decidedByMate_onlyWhenTheMateIsKeptOrTheGameWasLostAnyway() {
        int mateIn3 = MoveQuality.mateToCp(3);
        assertTrue(MistakePractice.decidedByMate(mateIn3, -MoveQuality.mateToCp(6)));
        assertTrue(MistakePractice.decidedByMate(-mateIn3, MoveQuality.mateToCp(1)));
        // Throwing a forced mate away is a mistake worth practising.
        assertTrue(!MistakePractice.decidedByMate(mateIn3, -200));
        assertTrue(!MistakePractice.decidedByMate(300, -100));
    }

    @Test
    public void find_withMismatchedLists_findsNothing() {
        assertTrue(
                MistakePractice.find(
                                START,
                                false,
                                SCHOLARS_MATE,
                                SCHOLARS_MATE_EVALS.subList(0, 5),
                                scholarsMateCandidates(),
                                SCHOLARS_MATE_SAN,
                                Set.of(Side.BLACK))
                        .isEmpty());
    }

    // ------------------------------------------------------------ played through PuzzleFlow

    private static final class SilentHost implements PuzzleFlow.Host {
        final List<String> completed = new ArrayList<>();
        Runnable scheduled;

        @Override
        public void moveApplied(String uci, boolean wasCapture) {}

        @Override
        public void historyRewritten() {}

        @Override
        public void refresh() {}

        @Override
        public void schedule(Runnable action, long delayMs) {
            scheduled = action;
        }

        @Override
        public void cancelScheduled() {
            scheduled = null;
        }

        @Override
        public void wrongMove(String uci) {}

        @Override
        public void puzzleRated(Puzzle puzzle, boolean solved) {}

        @Override
        public void puzzleComplete(Puzzle puzzle, boolean solved) {
            completed.add(puzzle.id() + "/" + solved);
        }

        void runScheduled() {
            Runnable action = scheduled;
            scheduled = null;
            action.run();
        }
    }

    private static PuzzleFlow started(Puzzle puzzle, ChessGame game, SilentHost host) {
        PuzzleFlow flow = new PuzzleFlow(game, host);
        flow.start(puzzle);
        host.runScheduled(); // the opponent's previous move
        return flow;
    }

    @Test
    public void flow_acceptsAMoveNearlyAsGoodAsTheBest() {
        Puzzle puzzle = scholarsMateMistakes(Set.of(Side.BLACK)).get(0).puzzle();
        SilentHost host = new SilentHost();

        PuzzleFlow flow = started(puzzle, new ChessGame(), host);

        assertEquals(PuzzleFlow.MoveResult.CORRECT, flow.onUserMove("d8e7"));
        assertEquals(List.of("mistake-5/true"), host.completed);
    }

    @Test
    public void flow_rejectsAMoveClearlyWorseThanTheBest() {
        Puzzle puzzle = scholarsMateMistakes(Set.of(Side.BLACK)).get(0).puzzle();

        PuzzleFlow flow = started(puzzle, new ChessGame(), new SilentHost());

        assertEquals(PuzzleFlow.MoveResult.WRONG, flow.onUserMove("d8f6"));
    }

    /**
     * A Chess960 game whose best reply was to castle: the trainee puts the king on its castling
     * square, as on the board, which solves the puzzle stored in the engine's notation (the king
     * onto its rook).
     */
    @Test
    public void flow_acceptsAChess960CastleMadeAsOnTheBoard() {
        String start = "r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w HAha - 0 1";
        List<String> moves = List.of("a2a3", "h7h6");
        List<Integer> evals = List.of(10, -10, 200); // ...h6 loses 190 cp
        List<List<MoveCandidate>> candidates =
                List.of(
                        List.of(new MoveCandidate("a2a4", 10)),
                        List.of(new MoveCandidate("e8h8", -5)),
                        List.of(new MoveCandidate("a3a4", 200)));
        List<Mistake> mistakes =
                MistakePractice.find(
                        start, true, moves, evals, candidates, List.of(), Set.of(Side.BLACK));
        assertEquals(1, mistakes.size());
        Puzzle puzzle = mistakes.get(0).puzzle();
        assertTrue(puzzle.chess960());
        assertEquals("h7h6", mistakes.get(0).playedSan()); // no SAN given: shown in UCI

        ChessGame game = new ChessGame();
        SilentHost host = new SilentHost();
        PuzzleFlow flow = started(puzzle, game, host);

        assertEquals(PuzzleFlow.MoveResult.CORRECT, flow.onUserMove("e8g8"));
        assertEquals(List.of("mistake-1/true"), host.completed);
        assertEquals("e8h8", game.lastMoveUci());
        assertTrue(game.toFen().startsWith("r4rk1"));
    }
}
