/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.logic.UciMoves;
import java.util.Random;

/**
 * The opening trainer's move flow, shared by the desktop and Android controllers: which side is to
 * play the line's next move, how the book side's move gets onto the game (applied right away and
 * guided on a connected Pegasus board, or auto-played after a short pause without one), how the
 * trainee's own move is accepted (guided on the board, tapped on screen, or detected by the board),
 * and every transition in between that the physical board can trigger - board back in sync, guide
 * finished, guide skipped because the board was mid-move.
 *
 * <p>If the session lets the opponent deviate ({@link TrainingSession#opponentDeviates()}), the
 * book side asks the host's human-like opponent before each of its moves after the line's defining
 * ones ({@link Host#requestOpponentMove}). The line's move is played as before. Any other move ends
 * the training: the flow stops and hands that move to the host ({@link Host#lineLeft}), which plays
 * it as that opponent's move of an ordinary game - so on a board it takes the engine move's path,
 * not this flow's.
 *
 * <p>No UI and no threading of its own: the two hosts feed it their events on their main thread and
 * implement {@link Host} (screen effects) and {@link Board} (the Pegasus bridge). Everything that
 * was observed to go wrong on real hardware on 2026-09-25 lives here as a testable transition - see
 * {@code TrainingFlowTest}.
 */
public final class TrainingFlow {

    /** The physical board as the trainer sees it (the Pegasus bridge, or a fake in tests). */
    public interface Board {
        boolean isConnected();

        /**
         * Synchronized, or merely with pieces lifted; false before the first dump or mismatched.
         */
        boolean isInSync();

        boolean isGuideActive();

        /** FEN of the position the bridge tracks - can lag the game after an on-screen move. */
        String trackedFen();

        void guideMove(String uci, boolean showLeds);

        void syncToPosition(String fen);
    }

    /** Screen-side effects; every call happens on the caller's thread. */
    public interface Host {
        /**
         * The flow just applied {@code uci} to the game: update the last-move highlight, scroll the
         * history and, only if {@code withSound}, play the move sound. A guided book move is
         * applied silently; its sound follows via {@link #playMoveSound} once the board confirms
         * it.
         */
        void moveApplied(String uci, boolean wasCapture, boolean withSound);

        void playMoveSound(boolean wasCapture);

        /** Moves were undone/redone: clear the last-move highlight. */
        void historyRewritten();

        void refresh();

        void showTrainingComplete();

        /** Without a board, the book side's move is auto-played after this delay. */
        void scheduleBookMove(Runnable action, long delayMs);

        void cancelScheduledBookMove();

        /**
         * What the trainee has learnt changed ({@link TrainingFlow#progress()}): the host keeps it
         * for the next launch.
         */
        void progressChanged(TrainingProgress progress);

        /**
         * Asks the human-like opponent for the book side's move in the game's current position,
         * where the line plays {@code bookUci}. The answer comes back, at once or later, through
         * {@link TrainingFlow#onOpponentMove} with the same {@code requestId}. Returns false if
         * there is nobody to ask (not loaded yet, failed to load); the line's move is played then.
         */
        boolean requestOpponentMove(int requestId, String bookUci);

        /**
         * The opponent played {@code uci} instead of the line's move. Training has stopped and the
         * move is not on the game yet: the host goes on as a game against that opponent and plays
         * the move as its reply.
         */
        void lineLeft(String uci);

        void log(String message);
    }

    public static final long AUTO_MOVE_DELAY_MS = 600;

    /** How long a wrong move tapped on the screen stays on it before it is taken back. */
    public static final long WRONG_MOVE_MS = 800;

    /**
     * How long {@link #isWrongMoveShown()} tells of a wrong move, counted from the move: longer
     * than the move stays on the screen, so the reason is still there to read once it has gone
     * back. The trainee can move again meanwhile.
     */
    public static final long WRONG_MOVE_NOTICE_MS = 2000;

    /** How often a line that is not solid yet is picked compared with one that is. */
    static final int UNLEARNT_WEIGHT = 3;

    /** How the drill that just ended counts for {@link TrainingProgress}. */
    public enum Result {
        /** Played to the end without a mistake and without move hints. */
        CLEAN,
        /** A wrong move, or a move the trainer played for the trainee (Redo). */
        MISTAKES,
        /** Drilled with move hints: practice, which does not count. */
        HINTS,
        /**
         * Taken up from a saved drill - what happened before is not known - or gone over again
         * after it was finished and counted.
         */
        UNRATED
    }

    private final ChessGame game;
    private final Board board;
    private final Host host;
    private final Random random;

    private TrainingSession session;

    /** The line drilled last, so that the next drill of its opening takes another variation. */
    private String lastLineId;

    private TrainingProgress progress = TrainingProgress.EMPTY;

    /** Whether this drill counts for the progress: not one taken up from a saved drill. */
    private boolean rated;

    /** A mistake was made in this drill. */
    private boolean spoiled;

    /** How the drill counted, once it is complete; null before. */
    private Result result;

    /** A wrong move is on the screen, to be taken back by the timer of the book move. */
    private boolean wrongMoveShown;

    /** The wrong move has gone back; the notice about it still stands (WRONG_MOVE_NOTICE_MS). */
    private boolean wrongMoveNotice;

    /** Identifies the latest notice, so that an older notice's timer ends nothing. */
    private int wrongMoveNoticeId;

    /**
     * The book side's move has been applied to the game (so the screen updates at once) but the
     * board has not confirmed it yet; {@link TrainingSession#advance()} waits for that. Undo must
     * roll the optimistic apply back too.
     */
    private boolean bookMovePending;

    private boolean bookMoveWasCapture;

    /** The trainee's own move is being guided on the board and has not been applied yet. */
    private boolean guidingHumanMove;

    /** A disconnected book move is queued via {@link Host#scheduleBookMove}. */
    private boolean bookMoveScheduled;

    /** The opponent has been asked for the book side's move and has not answered yet. */
    private boolean awaitingOpponent;

    /** Identifies the latest question to the opponent; an answer to an older one is ignored. */
    private int opponentRequestId;

    /** The ply at which the opponent chose the line's move (or could not be asked), or -1. */
    private int opponentStaysAtPly = -1;

    public TrainingFlow(ChessGame game, Board board, Host host) {
        this(game, board, host, new Random());
    }

    /**
     * @param random picks the variation of an opening - exposed for tests
     */
    public TrainingFlow(ChessGame game, Board board, Host host, Random random) {
        this.game = game;
        this.board = board;
        this.host = host;
        this.random = random;
    }

    // ------------------------------------------------------------------ lifecycle

    /**
     * Starts a drill of an opening: resets the game and this flow's state. The host then does its
     * own screen reset (and resets the board's tracking) and calls {@link #advance()}.
     *
     * <p>If {@code opening} is one of the trainer's openings, one of its variations for {@code
     * humanSide} is drilled ({@link OpeningVariations}) - another one than last time where there is
     * a choice; {@link #session()} tells which. Any other line is drilled as it is.
     */
    public void start(OpeningLine opening, Side humanSide, boolean hintsEnabled) {
        start(opening, humanSide, hintsEnabled, false);
    }

    /**
     * {@link #start(OpeningLine, Side, boolean)}, with the book side free to leave the line after
     * its defining moves if {@code opponentDeviates}.
     */
    public void start(
            OpeningLine opening, Side humanSide, boolean hintsEnabled, boolean opponentDeviates) {
        java.util.List<OpeningLine> lines = OpeningVariations.of(opening, humanSide);
        // Lines the trainee does not know yet come up more often than those that sit.
        begin(
                OpeningVariations.pick(
                        lines,
                        lastLineId,
                        random,
                        line ->
                                progress.status(line, humanSide) == TrainingProgress.Status.SOLID
                                        ? 1
                                        : UNLEARNT_WEIGHT),
                humanSide,
                hintsEnabled,
                opponentDeviates,
                lines.size() > 1);
    }

    /**
     * Starts a drill of exactly {@code line}, with no choice of variation: an opening's main line
     * for a trainee who does not want variations, the line just drilled again, or a saved one. The
     * line is named from its first move, as there is nothing to find out.
     */
    public void startLine(
            OpeningLine line, Side humanSide, boolean hintsEnabled, boolean opponentDeviates) {
        begin(line, humanSide, hintsEnabled, opponentDeviates, false);
    }

    private void begin(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean concealed) {
        cancelScheduledBookMove();
        rated = true;
        spoiled = false;
        result = null;
        wrongMoveShown = false;
        wrongMoveNotice = false;
        lastLineId = line.id();
        session = new TrainingSession(line, humanSide, hintsEnabled, opponentDeviates, concealed);
        bookMovePending = false;
        bookMoveWasCapture = false;
        guidingHumanMove = false;
        awaitingOpponent = false;
        opponentStaysAtPly = -1;
        game.reset();
    }

    /**
     * Like {@link #start}, but picks the line up at {@code plyIndex}, e.g. after the app's screen
     * was rebuilt: the line's first {@code plyIndex} moves are played onto the game silently, with
     * no host callbacks. A book move that was applied but not yet confirmed by the board does not
     * count; {@link #advance()} plays it again. The host then does its screen reset and calls
     * {@link #advance()}, as after {@link #start}. Returns false, with training stopped and the
     * game reset, if {@code plyIndex} lies outside the line.
     */
    public boolean resume(OpeningLine line, Side humanSide, boolean hintsEnabled, int plyIndex) {
        return resume(line, humanSide, hintsEnabled, false, plyIndex);
    }

    /** {@link #resume(OpeningLine, Side, boolean, int)} for a session started the same way. */
    public boolean resume(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            int plyIndex) {
        return resume(line, humanSide, hintsEnabled, opponentDeviates, false, plyIndex);
    }

    /**
     * {@link #resume(OpeningLine, Side, boolean, boolean, int)} for a drill that was started with
     * variations ({@code variations}): if the line was picked from several of its opening, it is
     * named only once the board shows which it is, as before the drill was saved.
     */
    public boolean resume(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean variations,
            int plyIndex) {
        return resumeAt(
                line, humanSide, hintsEnabled, opponentDeviates, variations, null, plyIndex);
    }

    /**
     * {@link #resume(OpeningLine, Side, boolean, boolean, boolean, int)} that knows whether the
     * drill still counted when it was saved ({@code countedSoFar}, from {@link
     * #countsIfTakenUp()}): a drill saved before the trainee's first move, with no mistake made,
     * counts again, as every move that counts is then played from here; one saved there after a
     * wrong move (taken back, so still before the first move) ends as one with mistakes, which it
     * is. {@code countedSoFar} null: not known (kept by an older version), the drill does not
     * count.
     */
    public boolean resume(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean variations,
            Boolean countedSoFar,
            int plyIndex) {
        return resumeAt(
                line,
                humanSide,
                hintsEnabled,
                opponentDeviates,
                variations,
                countedSoFar,
                plyIndex);
    }

    /** {@code countedSoFar} null: not known, the drill does not count. */
    private boolean resumeAt(
            OpeningLine line,
            Side humanSide,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean variations,
            Boolean countedSoFar,
            int plyIndex) {
        boolean concealed =
                variations
                        && OpeningVariations.of(OpeningVariations.openingOf(line), humanSide).size()
                                > 1;
        begin(line, humanSide, hintsEnabled, opponentDeviates, concealed);
        // What happened in the drill before it was saved is not known: it does not count, unless
        // it still counted when it was saved before the trainee's first move (a wrong first move is
        // taken back, so the ply alone does not tell).
        int firstTraineePly = humanSide == Side.WHITE ? 0 : 1;
        rated = countedSoFar != null && plyIndex <= firstTraineePly;
        // The mistake was counted when it was made; the end of the drill says so again.
        spoiled = rated && !countedSoFar;
        if (plyIndex < 0 || plyIndex > session.totalPlies()) {
            stop();
            return false;
        }
        while (session.plyIndex() < plyIndex) {
            if (!game.applyUciMove(session.currentExpectedUci())) {
                stop();
                game.reset();
                return false;
            }
            session.advance();
        }
        return true;
    }

    /** Leaves training (new game, free play, PGN import): drops the session and any timer. */
    public void stop() {
        cancelScheduledBookMove();
        wrongMoveNotice = false;
        if (wrongMoveShown) {
            wrongMoveShown = false;
            game.undoLastMove();
        }
        session = null;
        bookMovePending = false;
        guidingHumanMove = false;
        awaitingOpponent = false;
    }

    // ------------------------------------------------------------------ queries

    /**
     * Whether the drill under way would still count if it were saved now and taken up again before
     * the trainee's first move: true while it counts, has no mistake and is not over; false once a
     * mistake spoiled it; null when it does not count anyway (so it stays so). Kept with a saved
     * drill for {@link #resume(OpeningLine, Side, boolean, boolean, boolean, Boolean, int)}.
     */
    public Boolean countsIfTakenUp() {
        if (session == null || !rated || result != null) {
            return null; // does not count either way: kept as not known, so it stays so
        }
        return !spoiled;
    }

    /** What the trainee has learnt so far; {@link TrainingProgress#EMPTY} until set. */
    public TrainingProgress progress() {
        return progress;
    }

    /** Sets the progress kept from earlier launches, or reset by the trainee. */
    public void setProgress(TrainingProgress progress) {
        this.progress = progress;
    }

    /** How the drill counted, once it is complete; null while it is under way. */
    public Result result() {
        return result;
    }

    /** The current session, or {@code null} outside training. */
    public TrainingSession session() {
        return session;
    }

    public boolean isActive() {
        return session != null;
    }

    public boolean isBookMovePending() {
        return bookMovePending;
    }

    public boolean isBookMoveScheduled() {
        return bookMoveScheduled;
    }

    /**
     * Whether the trainee is to be told that the move tapped was not the line's: while it is on the
     * screen, and after it went back until {@link #WRONG_MOVE_NOTICE_MS} after the move or the
     * trainee's next action, whichever comes first.
     */
    public boolean isWrongMoveShown() {
        return wrongMoveShown || wrongMoveNotice;
    }

    /** The opponent has been asked whether it plays the line's move and has not answered yet. */
    public boolean isAwaitingOpponent() {
        return awaitingOpponent;
    }

    /**
     * The book side is to move but its move is being held back because the connected board is out
     * of sync - what the mismatch banner reports as "the app's move is waiting".
     */
    public boolean isAutoMoveHeld() {
        return session != null
                && !session.isComplete()
                && !session.isHumanTurnNow()
                && !bookMovePending
                && board.isConnected()
                && !board.isInSync();
    }

    // ------------------------------------------------------------------ transitions

    /**
     * Drives the line forward from the current ply: guides the trainee's next move on a connected
     * board (the screen stays interactive either way), or plays the book side's move - applied at
     * once and guided when a board is connected and in sync, held back while it is not, or
     * auto-played after a pause without a board. An opponent that may deviate is asked first, once
     * the board can follow.
     */
    public void advance() {
        if (session == null || game.isGameOver()) {
            return;
        }
        if (session.isComplete()) {
            recordCompletion();
            host.showTrainingComplete();
            return;
        }
        boolean connected = board.isConnected();
        if (session.isHumanTurnNow()) {
            if (connected && !board.isGuideActive()) {
                guidingHumanMove = true;
                board.guideMove(session.currentExpectedUci(), session.hintsEnabled());
            }
            host.refresh();
            return;
        }
        if (connected) {
            if (bookMovePending && board.isGuideActive()) {
                return; // already applied and being guided
            }
            if (!board.isInSync()) {
                // Never run ahead of a board that can't follow: onBoardInSync() comes back here.
                host.log(
                        "holding book move "
                                + session.currentExpectedUci()
                                + ": board not in sync");
                host.refresh();
                return;
            }
            if (askOpponent()) {
                return;
            }
            String uci = session.currentExpectedUci();
            boolean wasCapture = isCapture(uci);
            if (applyToGame(uci, false)) { // sound follows on physical confirmation
                bookMoveWasCapture = wasCapture;
            }
            bookMovePending = true;
            host.refresh();
            board.guideMove(uci, true);
            // session.advance() happens in onGuidanceComplete(), once physically confirmed.
            return;
        }
        if (askOpponent()) {
            return;
        }
        host.refresh();
        bookMoveScheduled = true;
        host.scheduleBookMove(
                () -> {
                    bookMoveScheduled = false;
                    if (session != null && !session.isComplete()) {
                        applyTrainingMove(session.currentExpectedUci());
                    }
                },
                AUTO_MOVE_DELAY_MS);
    }

    /**
     * The opponent's answer to {@link Host#requestOpponentMove}: {@code uci} is the move it plays,
     * or null if it could not answer. The line's move (or no answer) lets the line go on; any other
     * move ends the training and goes to {@link Host#lineLeft}. An answer nobody waits for any more
     * - after an undo, a stop or a newer question - is ignored.
     */
    public void onOpponentMove(int requestId, String uci) {
        if (session == null || !awaitingOpponent || requestId != opponentRequestId) {
            return;
        }
        awaitingOpponent = false;
        if (uci == null || uci.equals(session.currentExpectedUci())) {
            host.log(
                    "opponent stays in the line at ply "
                            + session.plyIndex()
                            + (uci == null ? " (no answer)" : ": " + uci));
            opponentStaysAtPly = session.plyIndex();
            advance();
            return;
        }
        host.log(
                "opponent leaves the line at ply "
                        + session.plyIndex()
                        + ": "
                        + uci
                        + " instead of "
                        + session.currentExpectedUci());
        // The trainee played the line correctly up to where the opponent left it: that counts,
        // as a drill played to its end would (see result()).
        if (traineeHasMoved()) {
            recordCompletion();
        }
        stop();
        host.lineLeft(uci);
    }

    /**
     * The board confirmed the move it was guiding. Returns {@code false} outside training (the host
     * then handles its engine move's own follow-up).
     */
    public boolean onGuidanceComplete() {
        if (session == null) {
            return false;
        }
        if (guidingHumanMove) {
            // The trainee's own move was only guided, never applied - now it was played.
            guidingHumanMove = false;
            applyToGame(session.currentExpectedUci(), true);
        } else if (bookMovePending) {
            host.playMoveSound(bookMoveWasCapture);
        }
        bookMovePending = false;
        session.advance();
        host.refresh();
        advance();
        return true;
    }

    /**
     * The connected board is back in sync after a mismatch (or reported in sync for the first
     * time). Retries whatever the mismatch had blocked: the trainee's guide, a held-back book move,
     * or a book move whose guide was skipped - the latter is either guided now (board shows the
     * position before it) or already on the board (board shows the position with it).
     */
    public void onBoardInSync() {
        if (session == null || session.isComplete()) {
            return;
        }
        if (session.isHumanTurnNow() || !bookMovePending) {
            advance();
            return;
        }
        if (samePosition(board.trackedFen(), game.toFen())) {
            guidingHumanMove = false;
            onGuidanceComplete();
        } else {
            advance();
        }
    }

    /**
     * A move confirmed by plain move detection rather than by a guide - possible when the board was
     * already mid-move as the trainee's guide would have started. Accepted if it is the line's
     * expected move; otherwise the board is pulled back onto the game's position so the wrong move
     * lights up as a mismatch until undone.
     */
    public void onPhysicalMoveConfirmed(String uci) {
        guidingHumanMove = false;
        if (session != null
                && !session.isComplete()
                && session.isHumanTurnNow()
                && uci.equals(session.currentExpectedUci())) {
            applyTrainingMove(uci);
            return;
        }
        if (session != null && !session.isComplete() && session.isHumanTurnNow()) {
            markMistake();
        }
        syncBoard();
    }

    /**
     * The trainee played on screen. Only the line's expected move is accepted; returns whether it
     * was. Any other legal move is a mistake: without a board it is shown for {@link
     * #WRONG_MOVE_MS} and taken back, with a board connected - where the pieces are what counts -
     * it is only not made.
     */
    public boolean onUserMove(String uci) {
        if (session == null
                || session.isComplete()
                || !session.isHumanTurnNow()
                || wrongMoveShown) {
            return false;
        }
        wrongMoveNotice = false;
        if (uci.equals(session.currentExpectedUci())) {
            applyTrainingMove(uci);
            return true;
        }
        // The board's legal destinations, not applyUciMove's check alone, which only looks at the
        // resulting position.
        if (uci.length() < 4
                || !game.legalDestinationsFrom(UciMoves.from(uci)).contains(UciMoves.to(uci))) {
            return false;
        }
        markMistake();
        if (!board.isConnected() && applyToGame(uci, true)) {
            wrongMoveShown = true;
            bookMoveScheduled = true;
            host.refresh();
            host.scheduleBookMove(this::takeBackWrongMove, WRONG_MOVE_MS);
        }
        return false;
    }

    private void takeBackWrongMove() {
        bookMoveScheduled = false;
        if (!wrongMoveShown) {
            return;
        }
        wrongMoveShown = false;
        game.undoLastMove();
        host.historyRewritten();
        wrongMoveNotice = true;
        int noticeId = ++wrongMoveNoticeId;
        host.refresh();
        // Through the book move's timer, which has nothing else to do while it is the trainee's
        // turn; not counted as a scheduled book move, so the board stays playable.
        host.scheduleBookMove(
                () -> {
                    if (wrongMoveNotice && noticeId == wrongMoveNoticeId) {
                        wrongMoveNotice = false;
                        host.refresh();
                    }
                },
                WRONG_MOVE_NOTICE_MS - WRONG_MOVE_MS);
    }

    /**
     * Undoes the trainee's last move together with the book reply that followed it (a pending,
     * optimistically applied book move first); a wrong move still on the screen is what is taken
     * back instead. Returns {@code false} if there is nothing to undo - before the trainee's first
     * move there is nothing of theirs to take back.
     *
     * <p>Taking a move back is no mistake for {@link TrainingProgress}: it shows the trainee
     * nothing of the line, and a wrong move was already counted when it was played. Only letting
     * the trainer play the trainee's move ({@link #redo()}) is.
     */
    public boolean undo() {
        if (session == null) {
            return false;
        }
        wrongMoveNotice = false;
        if (wrongMoveShown) {
            cancelScheduledBookMove();
            wrongMoveShown = false;
            game.undoLastMove();
            host.historyRewritten();
            host.refresh();
            return true;
        }
        if (!bookMovePending && !traineeHasMoved()) {
            return false;
        }
        cancelScheduledBookMove();
        guidingHumanMove = false;
        awaitingOpponent = false;
        opponentStaysAtPly = -1;
        if (bookMovePending) {
            game.undoLastMove();
            bookMovePending = false;
        }
        if (traineeHasMoved()) {
            game.undoLastMove();
            session.retreat();
            if (!session.isHumanTurnNow() && session.plyIndex() > 0) {
                game.undoLastMove();
                session.retreat();
            }
        }
        if (result != null) {
            // The drill is finished and counted. Whatever is played from here is a look back over
            // it: it changes nothing, and reaching the end again makes no claim about this pass.
            result = Result.UNRATED;
        }
        host.historyRewritten();
        host.refresh();
        syncBoard();
        return true;
    }

    /** Whether one of the plies played so far was the trainee's. */
    private boolean traineeHasMoved() {
        int firstOwnPly = session.humanSide() == Side.WHITE ? 0 : 1;
        return session.plyIndex() > firstOwnPly;
    }

    /**
     * Replays the trainee's next expected move plus the book reply, mirroring {@link #undo()}'s
     * pairing. Returns {@code false} if there is nothing to redo, and while a wrong move is shown
     * or the opponent is being asked - both pass by themselves in a moment.
     *
     * <p>Letting the trainer play the trainee's move is a mistake for {@link TrainingProgress}.
     */
    public boolean redo() {
        if (session == null
                || bookMovePending
                || session.isComplete()
                || wrongMoveShown
                || awaitingOpponent) {
            return false;
        }
        cancelScheduledBookMove();
        wrongMoveNotice = false;
        guidingHumanMove = false;
        boolean ownMove = session.isHumanTurnNow();
        String nextUci = session.currentExpectedUci();
        if (nextUci == null || !game.applyUciMove(nextUci)) {
            return false;
        }
        if (ownMove) {
            markMistake();
        }
        session.advance();
        if (!session.isComplete() && !session.isHumanTurnNow()) {
            String replyUci = session.currentExpectedUci();
            if (replyUci != null && game.applyUciMove(replyUci)) {
                session.advance();
            }
        }
        host.historyRewritten();
        host.refresh();
        syncBoard();
        if (session.isComplete() && (!board.isConnected() || board.isInSync())) {
            // The line's last move was replayed: the drill ends as if it had been played. Not
            // with a board that still has to follow - there the pieces come first.
            advance();
        }
        return true;
    }

    // ------------------------------------------------------------------ internals

    /** Applies a move the trainee played (tap, detection, auto-play) and moves the line on. */
    private void applyTrainingMove(String uci) {
        wrongMoveNotice = false;
        if (!applyToGame(uci, true)) {
            host.refresh();
            return;
        }
        session.advance();
        host.refresh();
        syncBoard();
        advance();
    }

    /** A mistake in a drill that counts and has no move hints: the line's count starts again. */
    private void markMistake() {
        // A drill already counted is not counted again, whatever is looked at afterwards.
        if (session == null || !rated || spoiled || result != null || session.hintsEnabled()) {
            return;
        }
        spoiled = true;
        setAndReport(progress.afterMistake(session.line(), session.humanSide()));
    }

    /** Counts the drill that has just been played to its end, once. */
    private void recordCompletion() {
        if (result != null) {
            return;
        }
        if (!rated) {
            result = Result.UNRATED;
        } else if (session.hintsEnabled()) {
            result = Result.HINTS;
            setAndReport(progress.afterPractice(session.line(), session.humanSide()));
        } else if (spoiled) {
            result = Result.MISTAKES;
        } else {
            result = Result.CLEAN;
            setAndReport(progress.afterCleanRun(session.line(), session.humanSide()));
        }
    }

    private void setAndReport(TrainingProgress changed) {
        if (!changed.equals(progress)) {
            progress = changed;
            host.progressChanged(progress);
        }
    }

    /**
     * Asks the opponent for the book side's move if this session lets it deviate, the line's
     * defining moves are played and it has not answered for this ply yet. Returns true while the
     * answer is outstanding - the book move must wait for {@link #onOpponentMove}.
     */
    private boolean askOpponent() {
        if (awaitingOpponent) {
            return true;
        }
        int ply = session.plyIndex();
        if (!session.opponentDeviates()
                || bookMovePending
                || ply < session.line().definingPlies()
                || opponentStaysAtPly == ply) {
            return false;
        }
        TrainingSession asked = session;
        int requestId = ++opponentRequestId;
        awaitingOpponent = true;
        if (!host.requestOpponentMove(requestId, session.currentExpectedUci())) {
            host.log("nobody to ask at ply " + ply + ": the line's move is played");
            awaitingOpponent = false;
            opponentStaysAtPly = ply;
            return false;
        }
        // The host may have answered inside the call; then everything has already happened.
        if (awaitingOpponent && session == asked) {
            host.refresh();
        }
        return true;
    }

    private boolean applyToGame(String uci, boolean withSound) {
        boolean wasCapture = isCapture(uci);
        if (!game.applyUciMove(uci)) {
            return false;
        }
        host.moveApplied(uci, wasCapture, withSound);
        return true;
    }

    private boolean isCapture(String uci) {
        return game.isCapture(UciMoves.from(uci), UciMoves.to(uci));
    }

    private void syncBoard() {
        if (board.isConnected()) {
            board.syncToPosition(game.toFen());
        }
    }

    private void cancelScheduledBookMove() {
        if (bookMoveScheduled) {
            bookMoveScheduled = false;
            host.cancelScheduledBookMove();
        }
    }

    /** Piece placement and side to move only - the bridge's FEN and chesslib's differ elsewhere. */
    static boolean samePosition(String fenA, String fenB) {
        String[] a = fenA.split(" ");
        String[] b = fenB.split(" ");
        return a.length >= 2 && b.length >= 2 && a[0].equals(b[0]) && a[1].equals(b[1]);
    }
}
