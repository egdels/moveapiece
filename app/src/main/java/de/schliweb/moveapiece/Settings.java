/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece;

import android.content.Context;
import android.content.SharedPreferences;
import de.schliweb.moveapiece.endgame.Endgame;
import de.schliweb.moveapiece.endgame.EndgameProgress;
import de.schliweb.moveapiece.engine.MaiaRatings;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.logic.GameSetup;
import de.schliweb.moveapiece.logic.TimeControl;
import de.schliweb.moveapiece.puzzle.PuzzleFlow;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.puzzle.RecentPuzzles;
import de.schliweb.moveapiece.support.RatingHint;
import de.schliweb.moveapiece.training.TrainingProgress;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persists user-adjustable settings (engine strength, Maia rating, evaluation display, physical
 * board type, last game setup), the puzzle rating and the game in progress across app restarts.
 */
final class Settings {

    private static final String PREFS_NAME = "settings";
    private static final String KEY_ENGINE_ELO = "engineElo";
    private static final String KEY_MAIA_RATING = "maiaRating";
    private static final String KEY_EVALUATION_ENABLED = "evaluationEnabled";
    private static final String KEY_BOARD_TYPE = "boardType";
    private static final String KEY_LAST_OPPONENT = "lastOpponent";
    private static final String KEY_LAST_SIDE = "lastSide";
    private static final String KEY_LAST_OPENING = "lastOpening";
    private static final String KEY_LAST_TRAINING_HINTS = "lastTrainingHints";
    private static final String KEY_LAST_CHESS960 = "lastChess960";
    private static final String KEY_LAST_OPPONENT_DEVIATES = "lastOpponentDeviates";
    private static final String KEY_LAST_VARIATIONS = "lastVariations";
    private static final String KEY_LAST_PUZZLE_DIFFICULTY = "lastPuzzleDifficulty";
    private static final String KEY_PUZZLE_RATING = "puzzleRating";
    private static final String KEY_RECENT_PUZZLES = "recentPuzzles";
    private static final String KEY_WAITING_PUZZLE = "waitingPuzzle";
    private static final String KEY_TRAINING_PROGRESS = "trainingProgress";
    private static final String KEY_TIME_CONTROL = "timeControl";
    private static final String KEY_SUCCESSES = "successes";
    private static final String KEY_RATING_HINT_SHOWN = "ratingHintShown";
    private static final int DEFAULT_MAIA_RATING = 1500;

    /** The game in progress lives in a file of its own, so forgetting it is a plain clear(). */
    private static final String GAME_PREFS_NAME = "savedGame";

    private final SharedPreferences prefs;
    private final SharedPreferences gamePrefs;

    Settings(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        gamePrefs = context.getSharedPreferences(GAME_PREFS_NAME, Context.MODE_PRIVATE);
    }

    int getEngineElo(int defaultValue) {
        return prefs.getInt(KEY_ENGINE_ELO, defaultValue);
    }

    void setEngineElo(int elo) {
        prefs.edit().putInt(KEY_ENGINE_ELO, elo).apply();
    }

    /** Games won, puzzles solved and so on, counted up to what {@link RatingHint} asks for. */
    int getSuccesses() {
        return prefs.getInt(KEY_SUCCESSES, 0);
    }

    void addSuccess() {
        int successes = getSuccesses();
        if (successes < RatingHint.REQUIRED_SUCCESSES) {
            prefs.edit().putInt(KEY_SUCCESSES, successes + 1).apply();
        }
    }

    /** Whether the question for a rating was asked (or answered unasked): it comes only once. */
    boolean isRatingHintShown() {
        return prefs.getBoolean(KEY_RATING_HINT_SHOWN, false);
    }

    void setRatingHintShown() {
        prefs.edit().putBoolean(KEY_RATING_HINT_SHOWN, true).apply();
    }

    /**
     * Last-chosen Maia rating (one of {@link MaiaRatings#ALL}), remembered across app restarts and
     * pre-selected the next time the "New Game" dialog's Maia option is picked. Passed through
     * {@link MaiaRatings#nearest} so a value written by some earlier, buggier build self-heals to a
     * loadable rating instead of failing forever - see that method's Javadoc.
     */
    int getMaiaRating() {
        return MaiaRatings.nearest(prefs.getInt(KEY_MAIA_RATING, DEFAULT_MAIA_RATING));
    }

    void setMaiaRating(int rating) {
        prefs.edit().putInt(KEY_MAIA_RATING, rating).apply();
    }

    boolean isEvaluationDisplayEnabled(boolean defaultValue) {
        return prefs.getBoolean(KEY_EVALUATION_ENABLED, defaultValue);
    }

    void setEvaluationDisplayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_EVALUATION_ENABLED, enabled).apply();
    }

    /**
     * The time for a game against Stockfish or Maia, as last chosen in the New Game dialog; null
     * for no clock, which is also where it starts.
     */
    TimeControl getTimeControl() {
        return TimeControl.fromKey(prefs.getString(KEY_TIME_CONTROL, null));
    }

    void setTimeControl(TimeControl control) {
        if (control == null) {
            prefs.edit().remove(KEY_TIME_CONTROL).apply();
        } else {
            prefs.edit().putString(KEY_TIME_CONTROL, control.key()).apply();
        }
    }

    /** Which physical board the connect button talks to; {@link BoardType#PEGASUS} until chosen. */
    BoardType getBoardType() {
        return BoardType.fromKey(prefs.getString(KEY_BOARD_TYPE, null));
    }

    void setBoardType(BoardType type) {
        prefs.edit().putString(KEY_BOARD_TYPE, type.key()).apply();
    }

    /**
     * What the "New Game" dialog last started (see {@link GameSetup}): pre-fills that dialog and is
     * what a physical board's NEW GAME button repeats right after launch. Read defensively via
     * {@link GameSetup#fromKeys}; {@link GameSetup#DEFAULT} until anything was chosen.
     */
    GameSetup getLastGameSetup() {
        return GameSetup.fromKeys(
                        prefs.getString(KEY_LAST_OPPONENT, null),
                        prefs.getString(KEY_LAST_SIDE, null),
                        prefs.getString(KEY_LAST_OPENING, null),
                        prefs.getBoolean(KEY_LAST_TRAINING_HINTS, false),
                        prefs.getBoolean(KEY_LAST_CHESS960, false),
                        prefs.getString(KEY_LAST_PUZZLE_DIFFICULTY, null),
                        prefs.getBoolean(KEY_LAST_OPPONENT_DEVIATES, false))
                .withVariations(prefs.getBoolean(KEY_LAST_VARIATIONS, false));
    }

    void setLastGameSetup(GameSetup setup) {
        prefs.edit()
                .putString(KEY_LAST_OPPONENT, setup.opponent().key())
                .putString(KEY_LAST_SIDE, setup.side().name())
                .putString(KEY_LAST_OPENING, setup.openingId())
                .putBoolean(KEY_LAST_TRAINING_HINTS, setup.hintsEnabled())
                .putBoolean(KEY_LAST_CHESS960, setup.chess960())
                .putString(KEY_LAST_PUZZLE_DIFFICULTY, setup.puzzleDifficulty().key())
                .putBoolean(KEY_LAST_OPPONENT_DEVIATES, setup.opponentDeviates())
                .putBoolean(KEY_LAST_VARIATIONS, setup.variations())
                .apply();
    }

    // ---- Puzzles ----------------------------------------------------------------------------

    /** The trainee's puzzle rating; {@link PuzzleRating#START} until the first puzzle. */
    PuzzleRating getPuzzleRating() {
        return PuzzleRating.fromKey(prefs.getString(KEY_PUZZLE_RATING, null));
    }

    void setPuzzleRating(PuzzleRating rating) {
        prefs.edit().putString(KEY_PUZZLE_RATING, rating.toKey()).apply();
    }

    /** Which opening lines the trainee has drilled cleanly, see {@link TrainingProgress}. */
    TrainingProgress getTrainingProgress() {
        return TrainingProgress.fromKey(prefs.getString(KEY_TRAINING_PROGRESS, null));
    }

    void setTrainingProgress(TrainingProgress progress) {
        if (progress.isEmpty()) {
            prefs.edit().remove(KEY_TRAINING_PROGRESS).apply();
        } else {
            prefs.edit().putString(KEY_TRAINING_PROGRESS, progress.toKey()).apply();
        }
    }

    /** The puzzles played last, so they are not handed out again soon. */
    RecentPuzzles getRecentPuzzles() {
        return RecentPuzzles.fromKey(prefs.getString(KEY_RECENT_PUZZLES, null));
    }

    void setRecentPuzzles(RecentPuzzles recent) {
        prefs.edit().putString(KEY_RECENT_PUZZLES, recent.toKey()).apply();
    }

    /** The puzzle left unsolved for another mode, where it was; null if there is none. */
    PuzzleFlow.Progress getWaitingPuzzle() {
        return PuzzleFlow.Progress.fromKey(prefs.getString(KEY_WAITING_PUZZLE, null));
    }

    /** Keeps {@code progress} as the waiting puzzle; null forgets it. */
    void setWaitingPuzzle(PuzzleFlow.Progress progress) {
        if (progress == null || progress.puzzleId() == null) {
            prefs.edit().remove(KEY_WAITING_PUZZLE).apply();
        } else {
            prefs.edit().putString(KEY_WAITING_PUZZLE, progress.toKey()).apply();
        }
    }

    // ---- Endgames ---------------------------------------------------------------------------

    private static final String KEY_LAST_ENDGAME = "lastEndgame";
    private static final String KEY_ENDGAME_PROGRESS = "endgameProgress";
    private static final String KEY_ENDGAME_RUN_ENDGAME = "endgameRunEndgame";
    private static final String KEY_ENDGAME_RUN_START_FEN = "endgameRunStartFen";
    private static final String KEY_ENDGAME_RUN_UCI_MOVES = "endgameRunUciMoves";
    private static final String KEY_ENDGAME_RUN_PLY = "endgameRunPly";
    private static final String KEY_ENDGAME_RUN_HINTED = "endgameRunHinted";

    /** The endgame trained last; the first of the catalogue until one is chosen. */
    Endgame getLastEndgame() {
        Endgame endgame = Endgame.fromKey(prefs.getString(KEY_LAST_ENDGAME, null));
        return endgame == null ? Endgame.values()[0] : endgame;
    }

    void setLastEndgame(Endgame endgame) {
        prefs.edit().putString(KEY_LAST_ENDGAME, endgame.key()).apply();
    }

    /** The endgames done at least once. */
    EndgameProgress getEndgameProgress() {
        return EndgameProgress.fromKey(prefs.getString(KEY_ENDGAME_PROGRESS, null));
    }

    void setEndgameProgress(EndgameProgress progress) {
        if (progress.isEmpty()) {
            prefs.edit().remove(KEY_ENDGAME_PROGRESS).apply();
        } else {
            prefs.edit().putString(KEY_ENDGAME_PROGRESS, progress.key()).apply();
        }
    }

    /** The endgame on the board when endgame training was last left: which one, and its game. */
    record SavedEndgame(Endgame endgame, ChessGame.Snapshot game, boolean hinted) {}

    /** Null if no endgame was kept, or what was kept cannot be read. */
    SavedEndgame getSavedEndgame() {
        Endgame endgame = Endgame.fromKey(prefs.getString(KEY_ENDGAME_RUN_ENDGAME, null));
        String startFen = prefs.getString(KEY_ENDGAME_RUN_START_FEN, null);
        String uciMoves = prefs.getString(KEY_ENDGAME_RUN_UCI_MOVES, null);
        if (endgame == null || startFen == null || uciMoves == null) {
            return null;
        }
        return new SavedEndgame(
                endgame,
                new ChessGame.Snapshot(
                        startFen,
                        false,
                        uciMoves,
                        prefs.getInt(KEY_ENDGAME_RUN_PLY, 0),
                        java.util.Collections.emptyMap()),
                prefs.getBoolean(KEY_ENDGAME_RUN_HINTED, false));
    }

    /** Keeps the endgame on the board, replacing the one kept before. */
    void setSavedEndgame(SavedEndgame saved) {
        prefs.edit()
                .putString(KEY_ENDGAME_RUN_ENDGAME, saved.endgame().key())
                .putString(KEY_ENDGAME_RUN_START_FEN, saved.game().startFen())
                .putString(KEY_ENDGAME_RUN_UCI_MOVES, saved.game().uciMoves())
                .putInt(KEY_ENDGAME_RUN_PLY, saved.game().ply())
                .putBoolean(KEY_ENDGAME_RUN_HINTED, saved.hinted())
                .apply();
    }

    // ---- The game in progress ---------------------------------------------------------------

    /**
     * The game in progress, kept across a restart of the app (see {@code MainActivity#saveGame}).
     * {@code side} is the engine's side outside training and the trainee's in training and puzzles.
     * In training only the training fields are set and {@code snapshot} is null, in puzzle mode
     * only the puzzle fields ({@code puzzleId} null after a finished puzzle); otherwise the game is
     * the snapshot and the other fields are unused. {@code clock} is the game's clock ({@link
     * de.schliweb.moveapiece.logic.GameClock#toKey}), null for a game without one.
     */
    record SavedGame(
            String mode,
            String side,
            boolean flipped,
            int maiaRating,
            ChessGame.Snapshot snapshot,
            String trainingLine,
            boolean trainingHints,
            int trainingPly,
            Boolean trainingCounts,
            String puzzleId,
            int puzzlePly,
            boolean puzzleFailed,
            String clock) {}

    private static final String KEY_GAME_MODE = "mode";
    private static final String KEY_GAME_SIDE = "side";
    private static final String KEY_GAME_FLIPPED = "flipped";
    private static final String KEY_GAME_MAIA_RATING = "maiaRating";
    private static final String KEY_GAME_START_FEN = "startFen";
    private static final String KEY_GAME_CHESS960 = "chess960";
    private static final String KEY_GAME_UCI_MOVES = "uciMoves";
    private static final String KEY_GAME_PLY = "ply";
    private static final String KEY_GAME_TRAINING_LINE = "trainingLine";
    private static final String KEY_GAME_TRAINING_HINTS = "trainingHints";
    private static final String KEY_GAME_TRAINING_PLY = "trainingPly";
    private static final String KEY_GAME_TRAINING_COUNTS = "trainingCounts";
    private static final String KEY_GAME_PUZZLE_ID = "puzzleId";
    private static final String KEY_GAME_PUZZLE_PLY = "puzzlePly";
    private static final String KEY_GAME_PUZZLE_FAILED = "puzzleFailed";
    private static final String KEY_GAME_CLOCK = "clock";

    /** Null when no game was kept, see {@link #setSavedGame}. */
    SavedGame getSavedGame() {
        String mode = gamePrefs.getString(KEY_GAME_MODE, null);
        if (mode == null) {
            return null;
        }
        String startFen = gamePrefs.getString(KEY_GAME_START_FEN, null);
        String uciMoves = gamePrefs.getString(KEY_GAME_UCI_MOVES, null);
        ChessGame.Snapshot snapshot =
                startFen == null || uciMoves == null
                        ? null
                        : new ChessGame.Snapshot(
                                startFen,
                                gamePrefs.getBoolean(KEY_GAME_CHESS960, false),
                                uciMoves,
                                gamePrefs.getInt(KEY_GAME_PLY, 0),
                                getPgnTags());
        return new SavedGame(
                mode,
                gamePrefs.getString(KEY_GAME_SIDE, null),
                gamePrefs.getBoolean(KEY_GAME_FLIPPED, false),
                gamePrefs.getInt(KEY_GAME_MAIA_RATING, DEFAULT_MAIA_RATING),
                snapshot,
                gamePrefs.getString(KEY_GAME_TRAINING_LINE, null),
                gamePrefs.getBoolean(KEY_GAME_TRAINING_HINTS, true),
                gamePrefs.getInt(KEY_GAME_TRAINING_PLY, 0),
                gamePrefs.contains(KEY_GAME_TRAINING_COUNTS)
                        ? gamePrefs.getBoolean(KEY_GAME_TRAINING_COUNTS, false)
                        : null, // kept by an older version: not known
                gamePrefs.getString(KEY_GAME_PUZZLE_ID, null),
                gamePrefs.getInt(KEY_GAME_PUZZLE_PLY, 0),
                gamePrefs.getBoolean(KEY_GAME_PUZZLE_FAILED, false),
                gamePrefs.getString(KEY_GAME_CLOCK, null));
    }

    /** Keeps {@code game} for the next launch, replacing what was kept before. */
    void setSavedGame(SavedGame game) {
        SharedPreferences.Editor editor =
                gamePrefs
                        .edit()
                        .clear()
                        .putString(KEY_GAME_MODE, game.mode())
                        .putString(KEY_GAME_SIDE, game.side())
                        .putBoolean(KEY_GAME_FLIPPED, game.flipped())
                        .putInt(KEY_GAME_MAIA_RATING, game.maiaRating())
                        .putBoolean(KEY_GAME_TRAINING_HINTS, game.trainingHints())
                        .putInt(KEY_GAME_TRAINING_PLY, game.trainingPly())
                        .putInt(KEY_GAME_PUZZLE_PLY, game.puzzlePly())
                        .putBoolean(KEY_GAME_PUZZLE_FAILED, game.puzzleFailed());
        ChessGame.Snapshot snapshot = game.snapshot();
        if (snapshot != null) {
            editor.putString(KEY_GAME_START_FEN, snapshot.startFen())
                    .putBoolean(KEY_GAME_CHESS960, snapshot.chess960())
                    .putString(KEY_GAME_UCI_MOVES, snapshot.uciMoves())
                    .putInt(KEY_GAME_PLY, snapshot.ply());
            for (Map.Entry<String, String> tag : snapshot.pgnTags().entrySet()) {
                editor.putString(KEY_GAME_PGN_TAG_PREFIX + tag.getKey(), tag.getValue());
            }
        }
        if (game.trainingLine() != null) {
            editor.putString(KEY_GAME_TRAINING_LINE, game.trainingLine());
        }
        if (game.trainingCounts() != null) {
            // Absent (cleared above) for a drill that does not count anyway.
            editor.putBoolean(KEY_GAME_TRAINING_COUNTS, game.trainingCounts());
        }
        if (game.puzzleId() != null) {
            editor.putString(KEY_GAME_PUZZLE_ID, game.puzzleId());
        }
        if (game.clock() != null) {
            editor.putString(KEY_GAME_CLOCK, game.clock());
        }
        editor.apply();
    }

    /**
     * The tags of an imported game ({@link ChessGame#pgnTags}), one key each with this prefix, so
     * its export after a restart still names the players, the event and the result.
     */
    private static final String KEY_GAME_PGN_TAG_PREFIX = "pgnTag.";

    private Map<String, String> getPgnTags() {
        Map<String, String> tags = new LinkedHashMap<>();
        for (Map.Entry<String, ?> entry : gamePrefs.getAll().entrySet()) {
            if (entry.getKey().startsWith(KEY_GAME_PGN_TAG_PREFIX)
                    && entry.getValue() instanceof String value) {
                tags.put(entry.getKey().substring(KEY_GAME_PGN_TAG_PREFIX.length()), value);
            }
        }
        return tags;
    }

    /** Forgets the kept game: {@link #getSavedGame} returns null until the next save. */
    void clearSavedGame() {
        gamePrefs.edit().clear().apply();
    }

    private static final String KEY_TRAINING_LINE_OPEN = "trainingLineOpen";

    /**
     * Whether the drill last started shows its line openly from the first move (a repeated line, or
     * no variations), so that it does so again when it is taken up after a restart.
     */
    boolean isTrainingLineOpen() {
        return prefs.getBoolean(KEY_TRAINING_LINE_OPEN, false);
    }

    void setTrainingLineOpen(boolean open) {
        prefs.edit().putBoolean(KEY_TRAINING_LINE_OPEN, open).apply();
    }
}
