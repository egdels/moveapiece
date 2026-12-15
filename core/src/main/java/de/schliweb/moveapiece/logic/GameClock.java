/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import com.github.bhlangonijr.chesslib.Side;

/**
 * The clock of a game, against Stockfish or Maia as in the Mac app, or between two players. Against
 * an engine it runs for the side to move once the player has made a first move: the player's
 * whenever the player can move, also at an earlier position of the game (after Undo, or a move
 * clicked in the history) - thinking time is never free. It stands at an earlier position with the
 * opponent to move, while the app is not in front and once the game is over - also when an earlier
 * position of a finished game is looked at, until a new move leaves its line. The opponent takes
 * the time it takes anyway; the clock is there to put the player's own thinking under time. Who
 * runs out of time has lost, unless the other side cannot mate by any series of moves: then it is a
 * draw (FIDE 6.9).
 *
 * <p>Between two players there is no "the player" ({@link #player} is null): it runs for the side
 * to move at the end of the game's line from White's first move on, and stands at any earlier
 * position until a move is made there or the line's end is back.
 *
 * <p>With a physical board the player makes the opponent's move there. Both clocks stand while that
 * is done, for up to {@link #CARRY_OUT_GRACE_MS}: enough to make a move, not to think about the
 * answer, which can be seen by then. After that the player's time runs, the move made or not.
 *
 * <p>It learns of moves by looking at the game ({@link #update}): one move more than last time, at
 * the end of a line that changed with it, is a move made, and gets the increment. Anything else (a
 * move taken back or redone, a jump through the moves) only brings it up to date; no time is given
 * back, and none is won by going back and forth.
 */
public final class GameClock {

    private final ChessClock clock;

    /** The player's side against an engine; null between two players. */
    private final Side player;

    /** The game's {@link ChessGame#moveCount()} at the last update; -1 before the first. */
    private int seenPly = -1;

    /** The game's whole line ({@link ChessGame#toFullUciMoveList()}) at the last update. */
    private String seenLine;

    /** The line {@link #lineOver} was worked out for; null before the first. */
    private String judgedLine;

    private boolean lineOver;

    /** Whether the opponent's last move still has to be made on the physical board. */
    private boolean carryingOut;

    /** When the opponent's move to be made on the board was counted, see {@link #carryingOut}. */
    private long carryingOutSince;

    /** The {@code now} and {@code going} of the last update, to start the player's time in time. */
    private long lastNow;

    private boolean lastGoing;

    /** How long both clocks stand at most while the opponent's move is made on the board. */
    public static final long CARRY_OUT_GRACE_MS = 5_000;

    /**
     * How far back the player's time may be started once the grace is over: as far as the clock was
     * looked at shortly before, not across a gap such as the computer's sleep.
     */
    private static final long BACKDATE_MAX_MS = 2_000;

    /** Whether the game was over at the last update. */
    private boolean over;

    /** Whether the flag fell with the other side unable to mate, see {@link #drawnOnTime}. */
    private boolean drawn;

    public GameClock(TimeControl control, Side player) {
        this(new ChessClock(control), player);
    }

    private GameClock(ChessClock clock, Side player) {
        this.clock = clock;
        this.player = player;
    }

    /**
     * The clock kept as {@link #toKey}, standing; null if there is none to read. {@code player} is
     * null for a game between two players.
     */
    public static GameClock fromKey(String key, Side player) {
        if (key == null) {
            return null;
        }
        boolean drawn = key.endsWith(DRAWN);
        ChessClock clock =
                ChessClock.fromKey(drawn ? key.substring(0, key.length() - DRAWN.length()) : key);
        if (clock == null) {
            return null;
        }
        GameClock gameClock = new GameClock(clock, player);
        gameClock.drawn = drawn && clock.flagged() != null;
        return gameClock;
    }

    private static final String DRAWN = ";draw";

    /** What is written down of it ({@link ChessClock#toKey}, then whether the flag fall drew). */
    public String toKey(long now) {
        return clock.toKey(now) + (drawn ? DRAWN : "");
    }

    public TimeControl control() {
        return clock.control();
    }

    /** The player's side, the opponent has the other; null between two players. */
    public Side player() {
        return player;
    }

    /** The side whose clock is shown first: the player's own, White's between two players. */
    public Side firstShown() {
        return player == null ? Side.WHITE : player;
    }

    public long remaining(Side side, long now) {
        return clock.remaining(side, now);
    }

    public Side running() {
        return clock.running();
    }

    /** The side whose time ran out, or null. */
    public Side flagged() {
        return clock.flagged();
    }

    /**
     * Whether the player - either one, between two - has made a move in {@code game}: before that
     * (the opponent's first move as White aside) the clock does not run.
     */
    static boolean begun(ChessGame game, Side player) {
        if (player == null) {
            return game.totalPlyCount() > 0;
        }
        Side first = game.startPly() % 2 == 0 ? Side.WHITE : Side.BLACK;
        return game.totalPlyCount() > (first == player ? 0 : 1);
    }

    /**
     * {@link #update(ChessGame, boolean, boolean, long)} without a move still to be carried out.
     */
    public boolean update(ChessGame game, boolean going, long now) {
        return update(game, going, false, now);
    }

    /**
     * Brings the clock up to {@code game} at {@code now}: counts a move just made, lets the side to
     * move's time run if {@code going} (the game is in front and played on) and stops it otherwise.
     * While {@code onBoardPending}, the opponent's move just made in the game is not yet on the
     * physical board: neither side's time runs until it is. Returns true when a side ran out of
     * time just now.
     */
    public boolean update(ChessGame game, boolean going, boolean onBoardPending, long now) {
        if (clock.flagged() != null) {
            carryingOut = false; // nothing runs any more, nothing to wait for
            return false;
        }
        int ply = game.moveCount();
        boolean atEnd = !game.canRedo();
        String line = game.toFullUciMoveList();
        // A move redone leaves the line as it was: no move made.
        if (seenPly >= 0 && ply == seenPly + 1 && atEnd && !line.equals(seenLine)) {
            clock.moved(game.sideToMove().flip(), now);
            carryingOut = onBoardPending && game.sideToMove() == player;
            carryingOutSince = now;
        } else if (!onBoardPending || ply != seenPly) {
            carryingOut = false;
        }
        seenPly = ply;
        seenLine = line;
        long previousNow = lastNow;
        boolean previousGoing = lastGoing;
        lastNow = now;
        lastGoing = going;
        if (clock.flagged() != null) {
            carryingOut = false;
            return flagFell(game);
        }
        over = isOver(game, atEnd, line);
        long graceEnd = carryingOutSince + CARRY_OUT_GRACE_MS;
        boolean standing = carryingOut && now < graceEnd;
        Side wanted =
                going
                                && (atEnd || game.sideToMove() == player)
                                && !standing
                                && !over
                                && begun(game, player)
                        ? game.sideToMove()
                        : null;
        if (begun(game, player)) {
            long from = now;
            if (wanted != null
                    && carryingOut
                    && clock.running() != wanted
                    && previousGoing
                    && now - previousNow <= BACKDATE_MAX_MS) {
                // The time ran out while the clock was looked at less often than every moment:
                // the player's starts when it ran out, not at this look.
                from = Math.min(now, Math.max(graceEnd, previousNow));
            }
            run(wanted, from);
            if (from != now) {
                clock.settle(now);
            }
        } else {
            clock.stop(now);
        }
        if (clock.flagged() != null) {
            carryingOut = false;
            return flagFell(game);
        }
        return false;
    }

    /**
     * Whether the opponent's move is still to be made on the physical board: both clocks stand for
     * up to {@link #CARRY_OUT_GRACE_MS}, and the clock has to be looked at as if it was running, to
     * go on in time.
     */
    public boolean isCarryingOut() {
        return carryingOut && !over && clock.flagged() == null;
    }

    /** Lets {@code side}'s clock run, or go on running; null for neither. */
    private void run(Side side, long now) {
        if (side == null) {
            clock.pause(now);
        } else if (clock.running() != side) {
            clock.start(side, now);
        } else {
            clock.settle(now);
        }
    }

    /** Whether the game on the board has ended, at the end of its line if not where it stands. */
    private boolean isOver(ChessGame game, boolean atEnd, String line) {
        if (atEnd) {
            return game.isGameOver();
        }
        if (!line.equals(judgedLine)) {
            judgedLine = line;
            lineOver = game.lineEnd().isGameOver();
        }
        return lineOver;
    }

    /**
     * Stops the clock as of {@code at}, the last time it was looked at: the time since then does
     * not count, such as the computer's sleep. {@link #update} lets it go on.
     */
    public void pause(long at) {
        clock.pause(at);
        lastGoing = false; // the time since is not to be charged by starting it earlier
    }

    /**
     * Notes whether the flag fall is a draw. The material at the end of the game's line counts, not
     * that of an earlier position just looked at: that line is the game, also in its PGN.
     */
    private boolean flagFell(ChessGame game) {
        drawn = game.lineEnd().cannotMate(clock.flagged().flip());
        return true;
    }

    /**
     * Whether the side with time left had nothing to mate with when the flag fell, which makes it a
     * draw. False while no side is out of time.
     */
    public boolean drawnOnTime() {
        return clock.flagged() != null && drawn;
    }

    /** The game's PGN result once a side is out of time; null while none is. */
    public String forfeitResult() {
        Side loser = clock.flagged();
        if (loser == null) {
            return null;
        }
        return drawn ? "1/2-1/2" : loser == Side.WHITE ? "0-1" : "1-0";
    }

    /** "4:07"; a started second counts as there until it is used up. */
    public static String text(long milliseconds) {
        long seconds = (milliseconds + 999) / 1000;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
