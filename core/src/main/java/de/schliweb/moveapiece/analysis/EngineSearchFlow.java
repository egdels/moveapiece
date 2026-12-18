/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.engine.StockfishEngine;
import de.schliweb.moveapiece.engine.UciInfoParser;
import de.schliweb.moveapiece.logic.ChessGame;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Everything the one shared Stockfish process is asked to search, and what becomes of its answers:
 * the engine's own reply move, the evaluation display with its move-quality grading, the hint and
 * the post-game analysis. Shared by the Android and the desktop app, which implement {@link Host}
 * and forward the engine's "bestmove" and "info" lines here.
 *
 * <p>Runs entirely on the main thread, like the engine's own callbacks.
 */
public final class EngineSearchFlow {

    private static final int ANALYSIS_MOVETIME_MS = 1500;
    private static final int EVAL_BEFORE_MOVE_MOVETIME_MS = 400;
    private static final int HINT_MOVETIME_MS = 1500;
    private static final int HINT_MULTI_PV_LINES = 3;
    private static final int POST_GAME_MOVETIME_MS = 400;

    /**
     * Lines searched again, after the evals, in each position where a {@link MoveQuality#MISTAKE}
     * or {@link MoveQuality#BLUNDER} was played: the best move and its two runners-up, so that
     * practising the mistake can accept a move nearly as good as the best (see {@link
     * #postGameCandidates()}). The evals themselves - and so every grade in the report - come from
     * one line per position, which a search of several lines in the same time would make shallower
     * and noisier.
     */
    static final int POST_GAME_MULTI_PV_LINES = 3;

    /** Time for such a second search: as long per line as the first search had for its one. */
    static final int POST_GAME_REFINE_MOVETIME_MS =
            POST_GAME_MOVETIME_MS * POST_GAME_MULTI_PV_LINES;

    private static final String NO_MOVE = "(none)";

    /** What the flow needs to know from the app, and what it reports back. */
    public interface Host {

        /** Whether Stockfish has answered "readyok" and can be searched with. */
        boolean isEngineReady();

        /** The opening trainer never shows evaluations, hints or move grades. */
        boolean isTrainingMode();

        /**
         * Whether a hint may be asked for. As a rule not where {@link #isTrainingMode} holds;
         * endgame training is the exception: it offers the hint, and then does not count the
         * endgame as done.
         */
        default boolean offersHint() {
            return !isTrainingMode();
        }

        boolean isEvaluationEnabled();

        /** Whether the player could move a piece right now; a hint is only given then. */
        boolean isBoardInteractive();

        /**
         * Whether Stockfish is the opponent and about to search its move: {@link
         * #startEngineMoveSearch} then evaluates the position itself, and a separate analysis
         * search would be redundant. Not so on an earlier position of the game the player looks at
         * again, where its reply is already known and no search follows.
         */
        boolean isEngineAboutToMove();

        /**
         * The side that moves by itself (Stockfish or Maia as the opponent), or {@code null} when
         * both sides are played by hand. Only the player's own moves are graded against such an
         * opponent.
         */
        Side autoMoveSide();

        /**
         * Sets the engine to the opponent's strength, right before it searches for its own move.
         * Every other search (evaluation, hint, post-game analysis) runs at full strength.
         */
        void restoreEngineStrength();

        /** The engine's reply from {@link #startEngineMoveSearch}; {@code null} if it has none. */
        void onEngineMove(String uci);

        /**
         * A hint search has finished: the best move ({@code null} if there is none) and, in {@link
         * #hintCandidates()}, the lines after it.
         */
        void onHint(String bestMoveUci);

        /** {@link #isWaitingForHint()} or {@link #isPostGameAnalysisRunning()} changed. */
        void onHintAvailabilityChanged();

        /** A fresh evaluation of the position on the board, in centipawns for White. */
        void onEvaluation(int whiteRelativeCp);

        /** Same for a forced mate: positive when White mates, in that many moves. */
        void onEvaluationMate(int whiteRelativeMateIn);

        /**
         * A move has been graded, or - with {@code quality == null} - an earlier grade no longer
         * applies (the move was fine, or the next move is being made). Against an opponent that
         * moves by itself the grade is the player's and outlasts the opponent's reply.
         */
        void onMoveQuality(MoveQuality quality, int cpLoss);

        /** The post-game analysis started, advanced one position, or ended. */
        void onPostGameProgress();

        /**
         * The post-game analysis is complete. The live searches it cancelled are the host's to
         * resume.
         */
        void onPostGameReport(List<String> uciMoves, List<Integer> evals);

        /**
         * Every outstanding search was given up ({@link #abandonPendingSearches}); whatever the
         * host was waiting for will not arrive.
         */
        void onSearchesAbandoned();
    }

    /**
     * Analysis and real-move searches share one Stockfish process, so a "go" for one can still be
     * in flight when the other wants to search. Every search stops whatever is running first and
     * records its purpose; Stockfish answers a stopped search with its own "bestmove" too, so
     * replies arrive in exactly the order the searches were started in - {@link #onBestMove} pops
     * this queue instead of relying on a single "am I waiting for a move" flag, which cannot tell a
     * stale analysis reply from the real one.
     */
    private enum SearchPurpose {
        REAL_MOVE,
        EVAL_BEFORE_MOVE,
        ANALYSIS,
        HINT,
        POST_GAME
    }

    private static final class PendingSearch {
        final SearchPurpose purpose;
        final int generation;

        /** The position searched: its ply and who is to move there. */
        final int moveCount;

        final Side sideToMove;

        /** A hint search given up for a newer search; its answer is no longer a hint. */
        boolean superseded;

        /** For {@link SearchPurpose#HINT}: the position searched, to drop a hint for another. */
        String fen;

        /** For {@link SearchPurpose#EVAL_BEFORE_MOVE}: how long the move search after it gets. */
        int engineMovetimeMs;

        PendingSearch(SearchPurpose purpose, int generation, int moveCount, Side sideToMove) {
            this.purpose = purpose;
            this.generation = generation;
            this.moveCount = moveCount;
            this.sideToMove = sideToMove;
        }
    }

    private final ChessGame game;
    private final Host host;
    private StockfishEngine engine;

    private final ArrayDeque<PendingSearch> pendingSearches = new ArrayDeque<>();

    /**
     * Bumped whenever outstanding searches are deliberately abandoned (new game, PGN import) so a
     * cancelled search's eventual reply - still in {@link #pendingSearches} since it was stopped,
     * not un-queued - is recognized as belonging to a position since left, even though its queue
     * slot and purpose look otherwise valid.
     */
    private int generation;

    /**
     * The hint search in flight, or null. It runs with MultiPV raised, which has to be taken back
     * before any other search starts: none of them wants a non-PV-1 line's score.
     */
    private PendingSearch hintSearch;

    private final MultiPvCandidates hintCandidates = new MultiPvCandidates(HINT_MULTI_PV_LINES);

    /**
     * Freshest known eval of the position on the board, from the side to move's own perspective
     * (the raw UCI score), pinned to a ply by {@link #lastPositionEvalMoveCount}; -1 there means
     * "none yet".
     */
    private int lastPositionEvalCp;

    private int lastPositionEvalMoveCount = -1;

    /**
     * Snapshot of the eval above taken right before a graded move is applied, compared against the
     * eval of the resulting position once that comes in. -1 as the move count means "not currently
     * grading a move".
     */
    private int moveQualityBaselineCp;

    private int moveQualityBaselineMoveCount = -1;

    /** The game's moves while a post-game analysis is replaying them; null when idle. */
    private List<String> postGameUciMoves;

    /** Raw (side-to-move-relative) evals collected so far, one per position. */
    private List<Integer> postGamePositionEvals;

    /** Latest raw score seen for the position the post-game analysis is searching right now. */
    private int postGameLiveScoreCp;

    /** The current post-game position's best moves, as they arrive. */
    private final MultiPvCandidates postGameLines = new MultiPvCandidates(POST_GAME_MULTI_PV_LINES);

    /** Per replayed position so far, its best moves; null while no analysis runs. */
    private List<List<MoveCandidate>> postGameCandidates;

    /** {@link #postGameCandidates} of the last analysis that finished; empty before. */
    private List<List<MoveCandidate>> lastPostGameCandidates = List.of();

    /**
     * Once every position has its eval: the positions searched again for several lines (see {@link
     * #POST_GAME_MULTI_PV_LINES}), in order; null before.
     */
    private List<Integer> postGameRefinePositions;

    /** How many of {@link #postGameRefinePositions} are done. */
    private int postGameRefinedCount;

    /** The sides whose mistakes the running analysis searches again; see startPostGameAnalysis. */
    private Set<Side> postGameRefineSides;

    /** Whether the last position of the analysed line is checkmate, or stalemate. */
    private boolean postGameEndsInCheckmate;

    private boolean postGameEndsInDraw;

    public EngineSearchFlow(ChessGame game, Host host) {
        this.game = game;
        this.host = host;
    }

    /** The engine to search with; until one is set, nothing is searched. */
    public void setEngine(StockfishEngine engine) {
        this.engine = engine;
    }

    // ------------------------------------------------------------ state

    /**
     * Identifies the current run of searches; changes with every {@link #abandonPendingSearches}.
     */
    public int generation() {
        return generation;
    }

    public boolean isWaitingForHint() {
        return hintSearch != null;
    }

    public boolean isPostGameAnalysisRunning() {
        return postGameUciMoves != null;
    }

    /**
     * Searches done so far by the running post-game analysis: one per position, then one more per
     * mistake (see {@link #POST_GAME_MULTI_PV_LINES}).
     */
    public int postGamePositionsDone() {
        return postGamePositionEvals.size() + postGameRefinedCount;
    }

    /**
     * Searches the running post-game analysis makes in total; grows by the mistakes found once
     * every position has its eval.
     */
    public int postGamePositionsTotal() {
        return postGameUciMoves.size()
                + 1
                + (postGameRefinePositions == null ? 0 : postGameRefinePositions.size());
    }

    /**
     * The best moves the last finished post-game analysis found in each position, best first, one
     * list per position (the same positions as its evals); a position that was not searched (a
     * final checkmate or stalemate) has an empty list. Up to {@link #POST_GAME_MULTI_PV_LINES}
     * moves where a mistake or blunder was played, only the best move elsewhere. Valid from {@link
     * Host#onPostGameReport} on, until the next analysis finishes.
     */
    public List<List<MoveCandidate>> postGameCandidates() {
        return lastPostGameCandidates;
    }

    /**
     * The lines of the last hint search; rank 0 is the hint itself, the others are alternatives.
     */
    public MultiPvCandidates hintCandidates() {
        return hintCandidates;
    }

    // ------------------------------------------------------------ searches

    /**
     * Searches the current position for the engine's own reply; see {@link Host#onEngineMove}.
     *
     * <p>With the evaluation switched on, a short search at full strength comes first. The move
     * search runs at the opponent's limited strength, and what it reports is no evaluation: its
     * last line is the score of the weaker move Stockfish picked on purpose. The number shown and
     * the grade of the player's move both come from the search before it, so the engine answers
     * that much later.
     */
    public void startEngineMoveSearch(int movetimeMs) {
        PendingSearch newest = pendingSearches.peekLast();
        if (newest != null
                && (newest.purpose == SearchPurpose.REAL_MOVE
                        || newest.purpose == SearchPurpose.EVAL_BEFORE_MOVE)
                && newest.generation == generation
                && newest.moveCount == game.moveCount()) {
            // Already searching for this very move: a new game asks for it once itself and once
            // more when the engine reports ready. A second search would cut the first one short,
            // and both answers would arrive as the engine's move.
            return;
        }
        if (host.isEvaluationEnabled() && !host.isTrainingMode()) {
            PendingSearch evaluation =
                    startSearch(SearchPurpose.EVAL_BEFORE_MOVE, EVAL_BEFORE_MOVE_MOVETIME_MS);
            evaluation.engineMovetimeMs = movetimeMs;
            return;
        }
        startSearch(SearchPurpose.REAL_MOVE, movetimeMs);
    }

    private PendingSearch newSearch(SearchPurpose purpose) {
        return new PendingSearch(purpose, generation, game.moveCount(), game.sideToMove());
    }

    /**
     * The strength a search runs at is set anew for every search: the opponent's for its own move,
     * full strength for everything that judges a position. An evaluation computed at a limited Elo
     * is the score of a deliberately weakened search and can be off by a piece or more.
     */
    private void setStrengthFor(SearchPurpose purpose) {
        if (purpose == SearchPurpose.REAL_MOVE) {
            host.restoreEngineStrength();
        } else {
            engine.setFullStrength();
        }
    }

    /**
     * Starts a dedicated evaluation search when the evaluation is wanted and nothing else is
     * already searching the current position.
     */
    public void maybeStartAnalysis() {
        if (!host.isEvaluationEnabled() || host.isTrainingMode() || game.isGameOver()) {
            return;
        }
        if (postGameUciMoves != null) {
            // The post-game analysis has the engine to itself: a live search would cut its current
            // position short. The host resumes the live searches once the report is in.
            return;
        }
        if (!host.isEngineReady() || host.isEngineAboutToMove()) {
            return;
        }
        if (hintSearch != null && hintSearch.moveCount == game.moveCount()) {
            // A hint is being searched for this very position; it is not cut short for a number.
            return;
        }
        startSearch(SearchPurpose.ANALYSIS, ANALYSIS_MOVETIME_MS);
    }

    /**
     * Stops whatever the engine is currently doing, queues the purpose of the search being started
     * and kicks it off from the current position, so that neither a real-move nor an analysis
     * search can silently run into the other's still-active "go".
     */
    private PendingSearch startSearch(SearchPurpose purpose, int movetimeMs) {
        engine.stop();
        supersedeHint();
        PendingSearch search = newSearch(purpose);
        pendingSearches.add(search);
        if (purpose == SearchPurpose.REAL_MOVE) {
            realMoveScoreCp = OptionalInt.empty();
        }
        setStrengthFor(purpose);
        engine.setChess960(game.isChess960());
        engine.setPosition(game.startFen(), game.toUciMoveList());
        engine.go(movetimeMs);
        return search;
    }

    /**
     * A hint still being searched when another search starts is given up: the position has moved
     * on, so its answer would be an arrow for a position no longer on the board. MultiPV goes back
     * to 1 before the new search's "go", or that search would report three lines as well.
     */
    private void supersedeHint() {
        if (hintSearch == null) {
            return;
        }
        hintSearch.superseded = true;
        hintSearch = null;
        engine.setMultiPv(1);
        host.onHintAvailabilityChanged();
    }

    /**
     * Asks Stockfish for the best move in the current position without applying it - the player
     * decides whether to play it. Searches at full strength, so a low-Elo opponent does not leak
     * into the hint.
     */
    public void requestHint() {
        if (!host.isEngineReady()
                || !host.offersHint()
                || hintSearch != null
                || postGameUciMoves != null
                || !host.isBoardInteractive()) {
            return;
        }
        engine.stop();
        hintSearch = newSearch(SearchPurpose.HINT);
        hintSearch.fen = game.toFen();
        pendingSearches.add(hintSearch);
        host.onHintAvailabilityChanged();
        hintCandidates.clear();
        setStrengthFor(SearchPurpose.HINT);
        engine.setMultiPv(HINT_MULTI_PV_LINES);
        engine.setChess960(game.isChess960());
        engine.setPosition(game.startFen(), game.toUciMoveList());
        engine.go(HINT_MOVETIME_MS);
    }

    /**
     * Cancels any outstanding search and marks its eventual reply (and any other already-queued
     * one) as belonging to a position since left - wherever the game is reset or rewound out from
     * under a possibly in-flight search (new game, undo, PGN import).
     */
    public void abandonPendingSearches() {
        abandonPendingSearches(false);
    }

    /**
     * {@link #abandonPendingSearches()} for a Stockfish started again in the same position: the
     * move waiting for its grade keeps its baseline, and is graded once the new Stockfish has
     * evaluated the position it left.
     */
    public void abandonPendingSearchesForRestart() {
        abandonPendingSearches(true);
    }

    private void abandonPendingSearches(boolean keepGrade) {
        if (engine != null) {
            engine.stop();
        }
        generation++;
        if (hintSearch != null) {
            // A hint search was interrupted mid-flight - restore MultiPV so the next (unrelated)
            // search does not report three lines as well.
            hintSearch = null;
            if (engine != null) {
                engine.setMultiPv(1);
            }
        }
        lastPositionEvalMoveCount = -1;
        if (!keepGrade) {
            moveQualityBaselineMoveCount = -1;
        }
        if (postGameRefinePositions != null && engine != null) {
            engine.setMultiPv(1); // an analysis was interrupted; see POST_GAME_MULTI_PV_LINES
        }
        clearPostGameState();
        host.onSearchesAbandoned();
    }

    // ------------------------------------------------------------ move quality

    /**
     * Snapshots the eval of the position about to be left, so the move can be graded once a fresh
     * eval for the resulting position comes in. To be called right before any move is committed to
     * the game; silently skips grading this move in training mode or when no eval is known for
     * exactly the current position - e.g. right after the evaluation was switched on, or on the
     * game's very first ply before any search has finished.
     *
     * <p>The reply of an opponent that moves by itself ({@link Host#autoMoveSide}) is not graded,
     * and the grade of the player's move stays up through it. Should that grade still be
     * outstanding - Maia answers before the search of the position is through - this is the last
     * moment the position is on the board, and the move is graded from what the search has found so
     * far.
     */
    public void recordMoveQualityBaseline() {
        if (game.sideToMove() == host.autoMoveSide()) {
            maybeFinalizeMoveQuality();
            moveQualityBaselineMoveCount = -1;
            return;
        }
        host.onMoveQuality(null, 0);
        if (host.isTrainingMode() || lastPositionEvalMoveCount != game.moveCount()) {
            moveQualityBaselineMoveCount = -1;
            return;
        }
        moveQualityBaselineCp = lastPositionEvalCp;
        moveQualityBaselineMoveCount = game.moveCount();
    }

    /**
     * The game just ended with the move being graded (mate, stalemate, a draw): no search follows a
     * position that is over, so the game's verdict stands in for its eval and the move is graded
     * live as the analysis grades it - stalemating instead of mating is a blunder.
     */
    public void gradeFinishingMove() {
        if (!game.isGameOver() || !host.isEvaluationEnabled() || host.isTrainingMode()) {
            return;
        }
        // From the side to move's point of view, as a search would give it.
        lastPositionEvalCp = game.isCheckmate() ? -MoveQuality.mateToCp(0) : 0;
        lastPositionEvalMoveCount = game.moveCount();
        maybeFinalizeMoveQuality();
    }

    /**
     * If a move is being graded and an eval of the resulting position is known, reports the move's
     * centipawn loss: baseline eval minus the resulting position's eval, both from the mover's
     * perspective - the latter is the raw score of the position with the opponent to move, so
     * adding rather than subtracting it does the flip.
     */
    private void maybeFinalizeMoveQuality() {
        if (moveQualityBaselineMoveCount < 0
                || lastPositionEvalMoveCount != moveQualityBaselineMoveCount + 1) {
            return;
        }
        int cpLoss = MoveQuality.cpLoss(moveQualityBaselineCp, lastPositionEvalCp);
        moveQualityBaselineMoveCount = -1;
        host.onMoveQuality(MoveQuality.of(cpLoss), cpLoss);
    }

    // ------------------------------------------------------------ post-game analysis

    /** {@link #startPostGameAnalysis(Set)} searching the mistakes of both sides again. */
    public void startPostGameAnalysis() {
        startPostGameAnalysis(EnumSet.allOf(Side.class));
    }

    /**
     * Replays the whole known game from the start, one ply at a time, and reports every position's
     * eval once done ({@link Host#onPostGameReport}). The whole line: the moves still to be redone
     * when the board shows an earlier position count too ({@link ChessGame#toFullUciMoveList()}),
     * and the report's moves are those - the host takes their SAN from {@link
     * ChessGame#toFullSan()}. Works whether the game has ended or is still in progress - there only
     * has to be something to replay. Searches at full strength.
     *
     * <p>The positions in which one of {@code refineSides} played a mistake or blunder are searched
     * a second time for several lines ({@link #POST_GAME_MULTI_PV_LINES}), which only practising
     * those mistakes needs; the other side's mistakes keep their single line.
     *
     * <p>Unlike every other search, this does not send "ucinewgame" before replaying (its "readyok"
     * would, in a still-live game, fire off an unwanted real move). The live searches cancelled
     * here are therefore the host's to restart once the report is in. The host must also keep the
     * board from being played on meanwhile: a move made mid-replay would go through the same engine
     * without this flow noticing.
     */
    public void startPostGameAnalysis(Set<Side> refineSides) {
        if (!host.isEngineReady()
                || host.isTrainingMode()
                || game.totalPlyCount() == 0
                || postGameUciMoves != null) {
            return;
        }
        abandonPendingSearches();
        postGameUciMoves = Arrays.asList(game.toFullUciMoveList().split(" "));
        postGameRefineSides =
                refineSides.isEmpty() ? EnumSet.noneOf(Side.class) : EnumSet.copyOf(refineSides);
        // The line's last position, wherever the board stands.
        ChessGame end = new ChessGame();
        end.restore(game.snapshot());
        end.jumpToPly(end.totalPlyCount());
        postGameEndsInCheckmate = end.isCheckmate();
        // Stalemate, repetition, fifty moves, too little material: the game's verdict, not a
        // search of a position that is over.
        postGameEndsInDraw = end.isStalemate() || end.isDraw();
        postGamePositionEvals = new ArrayList<>(postGameUciMoves.size() + 1);
        postGameCandidates = new ArrayList<>(postGameUciMoves.size() + 1);
        host.onHintAvailabilityChanged();
        host.onPostGameProgress();
        setStrengthFor(SearchPurpose.POST_GAME);
        requestPostGameEvalFor(0);
    }

    /**
     * The final replayed position is the end of the known line - if it is checkmate or stalemate,
     * there is nothing for Stockfish to search (no "info score" line ever arrives, which would
     * leave {@link #postGameLiveScoreCp} on the previous position's stale value and badly mis-grade
     * the final move). Score it from the game's own verdict instead: very bad for whoever is mated,
     * neutral for a stalemate.
     */
    private void requestPostGameEvalFor(int positionIndex) {
        postGameLines.clear();
        if (positionIndex == postGameUciMoves.size()
                && (postGameEndsInCheckmate || postGameEndsInDraw)) {
            recordPostGameEval(postGameEndsInCheckmate ? -MoveQuality.mateToCp(0) : 0);
            return;
        }
        searchPostGamePosition(positionIndex, POST_GAME_MOVETIME_MS);
    }

    private void searchPostGamePosition(int positionIndex, int movetimeMs) {
        pendingSearches.add(newSearch(SearchPurpose.POST_GAME));
        engine.setChess960(game.isChess960());
        engine.setPosition(
                game.startFen(), String.join(" ", postGameUciMoves.subList(0, positionIndex)));
        engine.go(movetimeMs);
    }

    /**
     * The score {@code cp} of the position just searched, unless the move into it was the one the
     * search of the position before found best and this score makes it look worse: two short
     * searches differ by more than an inaccuracy's worth now and then, and the best move then lost
     * nothing - the position is worth what the search before gave its best line. A difference too
     * small for a grade is left as it is.
     */
    private int afterBestMove(int cp) {
        int position = postGamePositionEvals.size();
        if (position == 0) {
            return cp;
        }
        List<MoveCandidate> before = postGameCandidates.get(position - 1);
        int beforeCp = postGamePositionEvals.get(position - 1);
        if (!before.isEmpty()
                && before.get(0).uci().equals(postGameUciMoves.get(position - 1))
                && MoveQuality.of(MoveQuality.cpLoss(beforeCp, cp)) != null) {
            return -beforeCp;
        }
        return cp;
    }

    private void recordPostGameEval(int cp) {
        postGamePositionEvals.add(cp);
        postGameCandidates.add(List.copyOf(postGameLines.candidates()));
        int nextPositionIndex = postGamePositionEvals.size();
        host.onPostGameProgress();
        if (nextPositionIndex <= postGameUciMoves.size()) {
            requestPostGameEvalFor(nextPositionIndex);
            return;
        }
        postGameRefinePositions =
                mistakePositions(postGamePositionEvals, game.startPly(), postGameRefineSides);
        postGameRefinedCount = 0;
        if (postGameRefinePositions.isEmpty()) {
            finishPostGameAnalysis();
            return;
        }
        host.onPostGameProgress();
        engine.setMultiPv(POST_GAME_MULTI_PV_LINES);
        refineNextPostGamePosition();
    }

    /**
     * The positions in which a {@link MoveQuality#MISTAKE} or {@link MoveQuality#BLUNDER} was
     * played, graded as the report grades it.
     */
    static List<Integer> mistakePositions(List<Integer> evals) {
        return mistakePositions(evals, 0, EnumSet.allOf(Side.class));
    }

    /**
     * {@link #mistakePositions(List)}, only of moves one of {@code sides} made; {@code startPly} as
     * for {@link PostGameReport#of}, odd when Black made the first move.
     */
    static List<Integer> mistakePositions(List<Integer> evals, int startPly, Set<Side> sides) {
        List<Integer> positions = new ArrayList<>();
        for (int ply = 0; ply + 1 < evals.size(); ply++) {
            Side mover = (startPly + ply) % 2 == 0 ? Side.WHITE : Side.BLACK;
            if (!sides.contains(mover)) {
                continue;
            }
            MoveQuality quality =
                    MoveQuality.of(MoveQuality.cpLoss(evals.get(ply), evals.get(ply + 1)));
            if (quality == MoveQuality.MISTAKE || quality == MoveQuality.BLUNDER) {
                positions.add(ply);
            }
        }
        return positions;
    }

    private void refineNextPostGamePosition() {
        postGameLines.clear();
        searchPostGamePosition(
                postGameRefinePositions.get(postGameRefinedCount), POST_GAME_REFINE_MOVETIME_MS);
    }

    /** A second search came in: its lines replace the position's best move alone. */
    private void recordPostGameRefinement() {
        List<MoveCandidate> candidates = postGameLines.candidates();
        if (!candidates.isEmpty()) {
            postGameCandidates.set(
                    postGameRefinePositions.get(postGameRefinedCount), List.copyOf(candidates));
        }
        postGameRefinedCount++;
        host.onPostGameProgress();
        if (postGameRefinedCount < postGameRefinePositions.size()) {
            refineNextPostGamePosition();
            return;
        }
        engine.setMultiPv(1);
        finishPostGameAnalysis();
    }

    private void finishPostGameAnalysis() {
        List<String> uciMoves = postGameUciMoves;
        List<Integer> evals = postGamePositionEvals;
        lastPostGameCandidates = List.copyOf(postGameCandidates);
        clearPostGameState();
        host.onHintAvailabilityChanged();
        host.onPostGameProgress();
        host.onPostGameReport(uciMoves, evals);
    }

    private void clearPostGameState() {
        postGameUciMoves = null;
        postGamePositionEvals = null;
        postGameCandidates = null;
        postGameRefinePositions = null;
        postGameRefinedCount = 0;
        postGameRefineSides = null;
    }

    // ------------------------------------------------------------ engine callbacks

    /** To be called with every "bestmove" the engine reports. */
    public void onBestMove(String bestMoveUci) {
        PendingSearch search = pendingSearches.poll();
        if (search == null || search.generation != generation) {
            // Either unexpected (defensive only - every go() sent queues an entry), or a reply for
            // a search given up by abandonPendingSearches(); discard it.
            return;
        }
        maybeFinalizeMoveQuality();
        String move = bestMoveUci == null || NO_MOVE.equals(bestMoveUci) ? null : bestMoveUci;
        switch (search.purpose) {
            case ANALYSIS:
                // onInfo() already streamed the evaluation for it.
                return;
            case EVAL_BEFORE_MOVE:
                startSearch(SearchPurpose.REAL_MOVE, search.engineMovetimeMs);
                return;
            case HINT:
                if (search.superseded) {
                    return;
                }
                hintSearch = null;
                engine.setMultiPv(1);
                host.onHintAvailabilityChanged();
                if (search.moveCount != game.moveCount() || !game.toFen().equals(search.fen)) {
                    // A move was made while the hint was searched (no other search followed to
                    // supersede it): the arrow would be for a position no longer on the board.
                    hintCandidates.clear();
                    return;
                }
                host.onHint(move);
                return;
            case POST_GAME:
                if (postGameRefinePositions != null) {
                    recordPostGameRefinement();
                } else {
                    recordPostGameEval(afterBestMove(postGameLiveScoreCp));
                }
                return;
            default:
                engineMoveScoreCp = realMoveScoreCp;
                engineMoveScoreMoveCount = search.moveCount + 1;
                host.onEngineMove(move);
        }
    }

    /** What a forced mate counts as in {@link #engineMoveScoreCp()}. */
    public static final int MATE_SCORE_CP = 100_000;

    /** The score the search for the engine's own move last reported, for the engine's side. */
    private OptionalInt realMoveScoreCp = OptionalInt.empty();

    private OptionalInt engineMoveScoreCp = OptionalInt.empty();
    private int engineMoveScoreMoveCount = -1;

    /**
     * What the engine thought of the position when it chose the move that was played last, in
     * centipawns for the engine's side ({@link #MATE_SCORE_CP} for a mate it sees); empty if the
     * last move is not one it has just searched for (a move taken back and redone, a game taken up
     * again).
     */
    public OptionalInt engineMoveScoreCp() {
        return game.moveCount() == engineMoveScoreMoveCount && !game.canRedo()
                ? engineMoveScoreCp
                : OptionalInt.empty();
    }

    /** To be called with every "info" line the engine reports. */
    public void onInfo(String infoLine) {
        // Stockfish answers its searches in the order they were started in, so a line always
        // belongs to the oldest search still unanswered.
        PendingSearch search = pendingSearches.peek();
        if (search == null || search.generation != generation) {
            return;
        }
        if (search.purpose == SearchPurpose.HINT) {
            if (!search.superseded) {
                hintCandidates.capture(infoLine);
            }
            return;
        }
        if (search.purpose == SearchPurpose.REAL_MOVE) {
            // The score of a search at the opponent's strength, which may be limited (see
            // startEngineMoveSearch): not an evaluation to show, only kept for the opponent's own
            // view of its move (see engineMoveScoreCp).
            if (UciInfoParser.parseMultiPv(infoLine).orElse(1) == 1) {
                OptionalInt moveMate = UciInfoParser.parseScoreMate(infoLine);
                OptionalInt moveCp = UciInfoParser.parseScoreCp(infoLine);
                if (moveMate.isPresent()) {
                    realMoveScoreCp =
                            OptionalInt.of(
                                    moveMate.getAsInt() > 0 ? MATE_SCORE_CP : -MATE_SCORE_CP);
                } else if (moveCp.isPresent()) {
                    realMoveScoreCp = moveCp;
                }
            }
            return;
        }
        OptionalInt mate = UciInfoParser.parseScoreMate(infoLine);
        OptionalInt cp =
                mate.isPresent() ? OptionalInt.empty() : UciInfoParser.parseScoreCp(infoLine);
        if (mate.isEmpty() && cp.isEmpty()) {
            return;
        }
        int rawCp = mate.isPresent() ? MoveQuality.mateToCp(mate.getAsInt()) : cp.getAsInt();
        if (search.purpose == SearchPurpose.POST_GAME) {
            // Post-game analysis replays past positions - never the live eval/move-quality state.
            // Of several lines (a mistake's second search), only the best one would be the
            // position's eval; a line without a rank is the only one.
            if (UciInfoParser.parseMultiPv(infoLine).orElse(1) == 1) {
                postGameLiveScoreCp = rawCp;
            }
            postGameLines.capture(infoLine);
            return;
        }
        // engine.stop() is fire-and-forget - Stockfish can still emit a few more "info" lines for
        // a search before it finally replies with "bestmove". Once a newer search is queued behind
        // it, or a move was made without one (the last of a game), such a line is about a position
        // no longer on the board and must be neither shown nor graded as the current one's.
        if (pendingSearches.size() > 1 || search.moveCount != game.moveCount()) {
            return;
        }
        if (!host.isEvaluationEnabled() || host.isTrainingMode()) {
            return;
        }
        lastPositionEvalCp = rawCp;
        lastPositionEvalMoveCount = search.moveCount;
        int sign = search.sideToMove == Side.BLACK ? -1 : 1;
        if (mate.isPresent()) {
            host.onEvaluationMate(sign * mate.getAsInt());
        } else {
            host.onEvaluation(sign * cp.getAsInt());
        }
    }

    /** The engine process failed: nothing queued will be answered any more. */
    public void onEngineError() {
        pendingSearches.clear();
        hintSearch = null;
        clearPostGameState();
    }
}
