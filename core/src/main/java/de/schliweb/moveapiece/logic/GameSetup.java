/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.puzzle.PuzzleDifficulty;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.Objects;

/**
 * Everything the "New Game" dialog asks for: the opponent, which colour the human plays (for the
 * trainer: the side being drilled), and - for the opening trainer only - the line and whether the
 * trainee's next move is highlighted. {@code opening} is never null for {@link Opponent#TRAINER};
 * for any other opponent it is the opening last drilled, kept like the other trainer choices so
 * that the dialog offers it again (null if there is none).
 *
 * <p>Both front ends remember the last setup across restarts so the dialog opens pre-filled with
 * it, and so a physical board's NEW GAME button can repeat it even right after an app start. It is
 * deliberately <em>not</em> auto-started on launch: the app still comes up in its plain default
 * (Human vs Stockfish as White) - loading a Maia model or a training line unasked would be a
 * surprise, pre-selecting it in a dialog is not.
 *
 * @param opponent who the human plays against
 * @param side the human's colour; for the trainer, the side being trained
 * @param opening the line to drill; for another opponent than {@link Opponent#TRAINER} the opening
 *     last drilled, or null - kept for every opponent, like {@code hintsEnabled}
 * @param hintsEnabled trainer only: whether the expected next move is highlighted
 * @param chess960 whether each game starts from a random Chess960 starting position; always false
 *     for the trainer, whose lines start from the standard position, and for puzzles, which start
 *     from their own position
 * @param puzzleDifficulty puzzles only: easier, normal or harder than the trainee's rating; kept
 *     for every opponent, like {@code side}, so that the dialog remembers it
 * @param opponentDeviates trainer only: whether the book side may leave the line the way a human
 *     opponent would (Maia at the remembered rating), after which the game goes on against Maia;
 *     kept for every opponent, like {@code hintsEnabled}
 * @param variations trainer only: whether each drill takes one of the opening's variations ({@code
 *     OpeningVariations}) instead of always its main line; kept for every opponent, like {@code
 *     hintsEnabled}
 */
public record GameSetup(
        Opponent opponent,
        Side side,
        OpeningLine opening,
        boolean hintsEnabled,
        boolean chess960,
        PuzzleDifficulty puzzleDifficulty,
        boolean opponentDeviates,
        boolean variations) {

    /**
     * What both front ends start in: Human vs Stockfish, human as White. The trainer's move hints
     * start off, so that drills count towards the progress.
     */
    public static final GameSetup DEFAULT =
            new GameSetup(Opponent.STOCKFISH, Side.WHITE, null, false);

    public GameSetup {
        Objects.requireNonNull(opponent, "opponent");
        Objects.requireNonNull(side, "side");
        if (opponent == Opponent.TRAINER) {
            Objects.requireNonNull(opening, "opening is required for the trainer");
        }
        if (opening != null) {
            // A setup names the opening; which of its variations is drilled is decided per drill.
            opening = OpeningVariations.openingOf(opening);
        }
        if (!supportsChess960(opponent)) {
            chess960 = false;
        }
        if (puzzleDifficulty == null) {
            puzzleDifficulty = PuzzleDifficulty.NORMAL;
        }
    }

    /** A setup whose trainer drills the opening's main line. */
    public GameSetup(
            Opponent opponent,
            Side side,
            OpeningLine opening,
            boolean hintsEnabled,
            boolean chess960,
            PuzzleDifficulty puzzleDifficulty,
            boolean opponentDeviates) {
        this(
                opponent,
                side,
                opening,
                hintsEnabled,
                chess960,
                puzzleDifficulty,
                opponentDeviates,
                false);
    }

    /** A setup whose trainer opponent keeps to the line. */
    public GameSetup(
            Opponent opponent,
            Side side,
            OpeningLine opening,
            boolean hintsEnabled,
            boolean chess960,
            PuzzleDifficulty puzzleDifficulty) {
        this(opponent, side, opening, hintsEnabled, chess960, puzzleDifficulty, false);
    }

    /** A setup with the normal puzzle difficulty. */
    public GameSetup(
            Opponent opponent,
            Side side,
            OpeningLine opening,
            boolean hintsEnabled,
            boolean chess960) {
        this(opponent, side, opening, hintsEnabled, chess960, PuzzleDifficulty.NORMAL);
    }

    /** A standard-chess setup. */
    public GameSetup(Opponent opponent, Side side, OpeningLine opening, boolean hintsEnabled) {
        this(opponent, side, opening, hintsEnabled, false);
    }

    /**
     * Whether games against {@code opponent} can be played as Chess960. Maia learnt from standard
     * games only, but measured on human Chess960 games it still predicts the player's move almost
     * half the time (48 %, against 54 % in standard chess), lower mainly in the first moves.
     */
    public static boolean supportsChess960(Opponent opponent) {
        return opponent != Opponent.TRAINER
                && opponent != Opponent.PUZZLE
                && opponent != Opponent.ENDGAME;
    }

    /** A non-trainer setup; {@code side} is the human's colour. */
    public static GameSetup of(Opponent opponent, Side side) {
        return new GameSetup(opponent, side, null, true);
    }

    /**
     * Tactics puzzles. Each puzzle decides the colour the trainee plays; {@code side} is kept only
     * so that switching back to another opponent in the dialog keeps the colour chosen there.
     */
    public static GameSetup puzzles(Side side, PuzzleDifficulty difficulty) {
        return new GameSetup(Opponent.PUZZLE, side, null, true, false, difficulty);
    }

    /** This setup with the trainer's opponent free to leave the line, or not. */
    public GameSetup withOpponentDeviates(boolean deviates) {
        return new GameSetup(
                opponent,
                side,
                opening,
                hintsEnabled,
                chess960,
                puzzleDifficulty,
                deviates,
                variations);
    }

    /** This setup with the trainer drilling the opening's variations, or only its main line. */
    public GameSetup withVariations(boolean drillVariations) {
        return new GameSetup(
                opponent,
                side,
                opening,
                hintsEnabled,
                chess960,
                puzzleDifficulty,
                opponentDeviates,
                drillVariations);
    }

    /**
     * This setup, with {@code previous}'s opening if it names none itself: for remembering a game
     * against another opponent without forgetting the opening drilled before.
     */
    public GameSetup keepingOpeningOf(GameSetup previous) {
        if (opening != null || previous == null || previous.opening() == null) {
            return this;
        }
        return new GameSetup(
                opponent,
                side,
                previous.opening(),
                hintsEnabled,
                chess960,
                puzzleDifficulty,
                opponentDeviates,
                variations);
    }

    /** A trainer setup drilling {@code opening} as {@code side}. */
    public static GameSetup training(OpeningLine opening, Side side, boolean hintsEnabled) {
        return new GameSetup(Opponent.TRAINER, side, opening, hintsEnabled);
    }

    /**
     * Rebuilds a setup from persisted keys, forgiving anything that no longer parses: an unknown
     * opponent key falls back to Stockfish, an unknown side to White, and a trainer setup whose
     * opening id has since been removed or renamed from {@link OpeningRepository} drills the first
     * line in the repository instead of failing forever (another opponent's setup then keeps no
     * opening) - the same self-healing idea as {@code MaiaRatings.nearest} for a persisted rating.
     */
    public static GameSetup fromKeys(
            String opponentKey, String sideKey, String openingId, boolean hintsEnabled) {
        return fromKeys(opponentKey, sideKey, openingId, hintsEnabled, false);
    }

    /** {@link #fromKeys(String, String, String, boolean)} with the persisted Chess960 choice. */
    public static GameSetup fromKeys(
            String opponentKey,
            String sideKey,
            String openingId,
            boolean hintsEnabled,
            boolean chess960) {
        return fromKeys(opponentKey, sideKey, openingId, hintsEnabled, chess960, null);
    }

    /**
     * {@link #fromKeys(String, String, String, boolean, boolean)} with the persisted puzzle
     * difficulty; an unknown or missing key is {@link PuzzleDifficulty#NORMAL}.
     */
    public static GameSetup fromKeys(
            String opponentKey,
            String sideKey,
            String openingId,
            boolean hintsEnabled,
            boolean chess960,
            String puzzleDifficultyKey) {
        return fromKeys(
                opponentKey,
                sideKey,
                openingId,
                hintsEnabled,
                chess960,
                puzzleDifficultyKey,
                false);
    }

    /**
     * {@link #fromKeys(String, String, String, boolean, boolean, String)} with the persisted choice
     * of a trainer opponent that may leave the line.
     */
    public static GameSetup fromKeys(
            String opponentKey,
            String sideKey,
            String openingId,
            boolean hintsEnabled,
            boolean chess960,
            String puzzleDifficultyKey,
            boolean opponentDeviates) {
        Opponent opponent = Opponent.fromKey(opponentKey);
        Side side = Side.BLACK.name().equals(sideKey) ? Side.BLACK : Side.WHITE;
        PuzzleDifficulty difficulty = PuzzleDifficulty.fromKey(puzzleDifficultyKey);
        OpeningLine opening = openingId == null ? null : OpeningRepository.byId(openingId);
        if (opponent != Opponent.TRAINER) {
            return new GameSetup(
                    opponent, side, opening, hintsEnabled, chess960, difficulty, opponentDeviates);
        }
        if (opening == null) {
            opening = OpeningRepository.ALL.get(0);
        }
        return new GameSetup(
                opponent, side, opening, hintsEnabled, false, difficulty, opponentDeviates);
    }

    /** The persisted form of {@link #opening()}: its id, or null when there is none. */
    public String openingId() {
        return opening == null ? null : opening.id();
    }
}
