/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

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
import de.schliweb.moveapiece.training.TrainingProgress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Persists user-adjustable settings (engine strength, Maia rating, evaluation display, physical
 * board type, last game setup), the puzzle rating and the game in progress across app restarts.
 */
final class Settings {

    // The player's own preferences, or in a trial run a file in the trial's folder (see Trial).
    private static final Preferences PREFS = Trial.preferences(Settings.class);
    private static final String KEY_ENGINE_ELO = "engineElo";
    private static final String KEY_EVALUATION_ENABLED = "evaluationEnabled";
    private static final String KEY_MAIA_RATING = "maiaRating";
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
    private static final String KEY_TRAINING_PROGRESS = "trainingProgress";
    private static final String KEY_TIME_CONTROL = "timeControl";
    private static final int DEFAULT_ENGINE_ELO = 2200;
    private static final boolean DEFAULT_EVALUATION_ENABLED = false;
    private static final int DEFAULT_MAIA_RATING = 1500;

    private Settings() {}

    static int getEngineElo() {
        return PREFS.getInt(KEY_ENGINE_ELO, DEFAULT_ENGINE_ELO);
    }

    static void setEngineElo(int elo) {
        PREFS.putInt(KEY_ENGINE_ELO, elo);
    }

    /**
     * Last-chosen Maia rating (one of {@link MaiaRatings#ALL}), remembered across app restarts.
     * Passed through {@link MaiaRatings#nearest} so a value persisted by an earlier, buggier build
     * of the rating slider's snapping logic self-heals to a loadable rating instead of failing
     * forever.
     */
    static int getMaiaRating() {
        return MaiaRatings.nearest(PREFS.getInt(KEY_MAIA_RATING, DEFAULT_MAIA_RATING));
    }

    static void setMaiaRating(int rating) {
        PREFS.putInt(KEY_MAIA_RATING, rating);
    }

    /**
     * The time for a game against Stockfish or Maia, as last chosen in the New Game dialog; null
     * for no clock, which is also where it starts. The same in the Android app.
     */
    static TimeControl getTimeControl() {
        return TimeControl.fromKey(PREFS.get(KEY_TIME_CONTROL, null));
    }

    static void setTimeControl(TimeControl control) {
        if (control == null) {
            PREFS.remove(KEY_TIME_CONTROL);
        } else {
            PREFS.put(KEY_TIME_CONTROL, control.key());
        }
    }

    private static final String KEY_TRAINING_LINE_OPEN = "trainingLineOpen";

    /**
     * Whether the drill last started shows its line openly from the first move (a variation picked
     * by name, a repeated line, or no variations), so that it does so again when it is taken up
     * after a restart.
     */
    static boolean isTrainingLineOpen() {
        return PREFS.getBoolean(KEY_TRAINING_LINE_OPEN, false);
    }

    static void setTrainingLineOpen(boolean open) {
        PREFS.putBoolean(KEY_TRAINING_LINE_OPEN, open);
    }

    static boolean isEvaluationDisplayEnabled() {
        return PREFS.getBoolean(KEY_EVALUATION_ENABLED, DEFAULT_EVALUATION_ENABLED);
    }

    static void setEvaluationDisplayEnabled(boolean enabled) {
        PREFS.putBoolean(KEY_EVALUATION_ENABLED, enabled);
    }

    /** Which physical board the connect button talks to; {@link BoardType#PEGASUS} until chosen. */
    static BoardType getBoardType() {
        return BoardType.fromKey(PREFS.get(KEY_BOARD_TYPE, null));
    }

    static void setBoardType(BoardType type) {
        PREFS.put(KEY_BOARD_TYPE, type.key());
    }

    /**
     * What the "New Game" dialog last started (see {@link GameSetup}): pre-fills that dialog and is
     * what a physical board's NEW GAME button repeats right after launch. Read defensively via
     * {@link GameSetup#fromKeys}; {@link GameSetup#DEFAULT} until anything was chosen.
     */
    static GameSetup getLastGameSetup() {
        return GameSetup.fromKeys(
                        PREFS.get(KEY_LAST_OPPONENT, null),
                        PREFS.get(KEY_LAST_SIDE, null),
                        PREFS.get(KEY_LAST_OPENING, null),
                        PREFS.getBoolean(KEY_LAST_TRAINING_HINTS, GameSetup.DEFAULT.hintsEnabled()),
                        PREFS.getBoolean(KEY_LAST_CHESS960, false),
                        PREFS.get(KEY_LAST_PUZZLE_DIFFICULTY, null),
                        PREFS.getBoolean(KEY_LAST_OPPONENT_DEVIATES, false))
                .withVariations(PREFS.getBoolean(KEY_LAST_VARIATIONS, false));
    }

    static void setLastGameSetup(GameSetup setup) {
        PREFS.put(KEY_LAST_OPPONENT, setup.opponent().key());
        PREFS.put(KEY_LAST_SIDE, setup.side().name());
        if (setup.openingId() == null) {
            PREFS.remove(KEY_LAST_OPENING);
        } else {
            PREFS.put(KEY_LAST_OPENING, setup.openingId());
        }
        PREFS.putBoolean(KEY_LAST_TRAINING_HINTS, setup.hintsEnabled());
        PREFS.putBoolean(KEY_LAST_CHESS960, setup.chess960());
        PREFS.put(KEY_LAST_PUZZLE_DIFFICULTY, setup.puzzleDifficulty().key());
        PREFS.putBoolean(KEY_LAST_OPPONENT_DEVIATES, setup.opponentDeviates());
        PREFS.putBoolean(KEY_LAST_VARIATIONS, setup.variations());
    }

    // ---- Puzzles ----------------------------------------------------------------------------

    /** The trainee's puzzle rating; {@link PuzzleRating#START} until the first puzzle. */
    static PuzzleRating getPuzzleRating() {
        return PuzzleRating.fromKey(PREFS.get(KEY_PUZZLE_RATING, null));
    }

    static void setPuzzleRating(PuzzleRating rating) {
        PREFS.put(KEY_PUZZLE_RATING, rating.toKey());
    }

    /**
     * Which opening lines the trainee has drilled cleanly, see {@link TrainingProgress}: at most
     * some 130 entries of a few dozen characters, within a preference value's 8192.
     */
    static TrainingProgress getTrainingProgress() {
        return TrainingProgress.fromKey(PREFS.get(KEY_TRAINING_PROGRESS, null));
    }

    static void setTrainingProgress(TrainingProgress progress) {
        if (progress.isEmpty()) {
            PREFS.remove(KEY_TRAINING_PROGRESS);
        } else {
            PREFS.put(KEY_TRAINING_PROGRESS, progress.toKey());
        }
    }

    /** The puzzles played last, so they are not handed out again soon. */
    static RecentPuzzles getRecentPuzzles() {
        return RecentPuzzles.fromKey(PREFS.get(KEY_RECENT_PUZZLES, null));
    }

    /** At most {@link RecentPuzzles#CAPACITY} ids of five characters: within a value's 8192. */
    static void setRecentPuzzles(RecentPuzzles recent) {
        PREFS.put(KEY_RECENT_PUZZLES, recent.toKey());
    }

    // ---- Endgames ---------------------------------------------------------------------------

    private static final String KEY_LAST_ENDGAME = "lastEndgame";
    private static final String KEY_ENDGAME_PROGRESS = "endgameProgress";
    private static final String NODE_ENDGAME_RUN = "endgameRun";
    private static final String KEY_ENDGAME_RUN_ENDGAME = "endgame";
    private static final String KEY_ENDGAME_RUN_HINTED = "hinted";

    /** The endgame trained last; the first of the catalogue until one is chosen. */
    static Endgame getLastEndgame() {
        Endgame endgame = Endgame.fromKey(PREFS.get(KEY_LAST_ENDGAME, null));
        return endgame == null ? Endgame.values()[0] : endgame;
    }

    static void setLastEndgame(Endgame endgame) {
        PREFS.put(KEY_LAST_ENDGAME, endgame.key());
    }

    /** The endgames done at least once. */
    static EndgameProgress getEndgameProgress() {
        return EndgameProgress.fromKey(PREFS.get(KEY_ENDGAME_PROGRESS, null));
    }

    static void setEndgameProgress(EndgameProgress progress) {
        if (progress.isEmpty()) {
            PREFS.remove(KEY_ENDGAME_PROGRESS);
        } else {
            PREFS.put(KEY_ENDGAME_PROGRESS, progress.key());
        }
    }

    /** The endgame on the board when endgame training was last left: which one, and its game. */
    record SavedEndgame(Endgame endgame, ChessGame.Snapshot game, boolean hinted) {}

    /** Null if no endgame was kept, or what was kept cannot be read. */
    static SavedEndgame getSavedEndgame() {
        Preferences node = PREFS.node(NODE_ENDGAME_RUN);
        Endgame endgame = Endgame.fromKey(node.get(KEY_ENDGAME_RUN_ENDGAME, null));
        String startFen = node.get(KEY_GAME_START_FEN, null);
        String uciMoves = PreferenceParts.get(node, KEY_GAME_UCI_MOVES);
        if (endgame == null || startFen == null || uciMoves == null) {
            return null;
        }
        return new SavedEndgame(
                endgame,
                new ChessGame.Snapshot(
                        startFen, false, uciMoves, node.getInt(KEY_GAME_PLY, 0), Map.of()),
                node.getBoolean(KEY_ENDGAME_RUN_HINTED, false));
    }

    /** Keeps the endgame on the board, replacing the one kept before. */
    static void setSavedEndgame(SavedEndgame saved) {
        Preferences node = PREFS.node(NODE_ENDGAME_RUN);
        node.put(KEY_ENDGAME_RUN_ENDGAME, saved.endgame().key());
        node.put(KEY_GAME_START_FEN, saved.game().startFen());
        PreferenceParts.put(node, KEY_GAME_UCI_MOVES, saved.game().uciMoves());
        node.putInt(KEY_GAME_PLY, saved.game().ply());
        node.putBoolean(KEY_ENDGAME_RUN_HINTED, saved.hinted());
    }

    private static final String KEY_WAITING_PUZZLE = "waitingPuzzle";

    /** The puzzle left unsolved for another mode, where it was; null if there is none. */
    static PuzzleFlow.Progress getWaitingPuzzle() {
        return PuzzleFlow.Progress.fromKey(PREFS.get(KEY_WAITING_PUZZLE, null));
    }

    /** Keeps {@code progress} as the waiting puzzle; null forgets it. */
    static void setWaitingPuzzle(PuzzleFlow.Progress progress) {
        if (progress == null || progress.puzzleId() == null) {
            PREFS.remove(KEY_WAITING_PUZZLE);
        } else {
            PREFS.put(KEY_WAITING_PUZZLE, progress.toKey());
        }
    }

    // ---- The game in progress ---------------------------------------------------------------

    /**
     * The game in progress, kept across a restart of the app (see {@code GameController#saveGame}).
     * In training only the training fields are set and {@code snapshot} is null, in a puzzle only
     * the puzzle fields; otherwise the game is the snapshot and the other fields are unused. {@code
     * clock} is the game's clock ({@link de.schliweb.moveapiece.logic.GameClock#toKey}), null for a
     * game without one.
     */
    record SavedGame(
            String mode,
            String humanSide,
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

    private static final String NODE_SAVED_GAME = "savedGame";
    private static final String KEY_GAME_MODE = "mode";
    private static final String KEY_GAME_HUMAN_SIDE = "humanSide";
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
    static SavedGame getSavedGame() {
        Preferences node = PREFS.node(NODE_SAVED_GAME);
        String mode = node.get(KEY_GAME_MODE, null);
        if (mode == null) {
            return null;
        }
        String startFen = node.get(KEY_GAME_START_FEN, null);
        String uciMoves = PreferenceParts.get(node, KEY_GAME_UCI_MOVES);
        ChessGame.Snapshot snapshot =
                startFen == null || uciMoves == null
                        ? null
                        : new ChessGame.Snapshot(
                                startFen,
                                node.getBoolean(KEY_GAME_CHESS960, false),
                                uciMoves,
                                node.getInt(KEY_GAME_PLY, 0),
                                getPgnTags(node));
        return new SavedGame(
                mode,
                node.get(KEY_GAME_HUMAN_SIDE, null),
                node.getBoolean(KEY_GAME_FLIPPED, false),
                node.getInt(KEY_GAME_MAIA_RATING, DEFAULT_MAIA_RATING),
                snapshot,
                node.get(KEY_GAME_TRAINING_LINE, null),
                node.getBoolean(KEY_GAME_TRAINING_HINTS, true),
                node.getInt(KEY_GAME_TRAINING_PLY, 0),
                node.get(KEY_GAME_TRAINING_COUNTS, null) == null
                        ? null // kept by an older version: not known
                        : node.getBoolean(KEY_GAME_TRAINING_COUNTS, false),
                node.get(KEY_GAME_PUZZLE_ID, null),
                node.getInt(KEY_GAME_PUZZLE_PLY, 0),
                node.getBoolean(KEY_GAME_PUZZLE_FAILED, false),
                node.get(KEY_GAME_CLOCK, null));
    }

    /**
     * Keeps {@code game} for the next launch, replacing what was kept before. The moves of a game
     * of any length are kept, in parts if a preference value cannot hold them ({@link
     * PreferenceParts#put}).
     */
    static void setSavedGame(SavedGame game) {
        Preferences node = PREFS.node(NODE_SAVED_GAME);
        ChessGame.Snapshot snapshot = game.snapshot();
        if (snapshot != null && snapshot.startFen().length() > Preferences.MAX_VALUE_LENGTH) {
            clearSavedGame(); // no FEN is that long
            return;
        }
        node.put(KEY_GAME_MODE, game.mode());
        node.put(KEY_GAME_HUMAN_SIDE, game.humanSide());
        node.putBoolean(KEY_GAME_FLIPPED, game.flipped());
        node.putInt(KEY_GAME_MAIA_RATING, game.maiaRating());
        if (snapshot == null) {
            node.remove(KEY_GAME_START_FEN);
            node.remove(KEY_GAME_CHESS960);
            PreferenceParts.remove(node, KEY_GAME_UCI_MOVES);
            node.remove(KEY_GAME_PLY);
            setPgnTags(node, Map.of());
        } else {
            node.put(KEY_GAME_START_FEN, snapshot.startFen());
            node.putBoolean(KEY_GAME_CHESS960, snapshot.chess960());
            PreferenceParts.put(node, KEY_GAME_UCI_MOVES, snapshot.uciMoves());
            node.putInt(KEY_GAME_PLY, snapshot.ply());
            setPgnTags(node, snapshot.pgnTags());
        }
        if (game.trainingLine() == null) {
            node.remove(KEY_GAME_TRAINING_LINE);
        } else {
            node.put(KEY_GAME_TRAINING_LINE, game.trainingLine());
        }
        node.putBoolean(KEY_GAME_TRAINING_HINTS, game.trainingHints());
        node.putInt(KEY_GAME_TRAINING_PLY, game.trainingPly());
        if (game.trainingCounts() == null) {
            node.remove(KEY_GAME_TRAINING_COUNTS);
        } else {
            node.putBoolean(KEY_GAME_TRAINING_COUNTS, game.trainingCounts());
        }
        if (game.puzzleId() == null) {
            node.remove(KEY_GAME_PUZZLE_ID);
        } else {
            node.put(KEY_GAME_PUZZLE_ID, game.puzzleId());
        }
        node.putInt(KEY_GAME_PUZZLE_PLY, game.puzzlePly());
        node.putBoolean(KEY_GAME_PUZZLE_FAILED, game.puzzleFailed());
        if (game.clock() == null) {
            node.remove(KEY_GAME_CLOCK);
        } else {
            node.put(KEY_GAME_CLOCK, game.clock());
        }
    }

    /**
     * The tags of an imported game ({@link ChessGame#pgnTags}), one key each in a node of their
     * own, so its export after a restart still names the players, the event and the result.
     */
    private static final String NODE_PGN_TAGS = "pgnTags";

    private static Map<String, String> getPgnTags(Preferences savedGame) {
        Preferences node = savedGame.node(NODE_PGN_TAGS);
        Map<String, String> tags = new LinkedHashMap<>();
        try {
            for (String key : node.keys()) {
                // A long value is kept in parts ("Name.0", "Name.parts"); a tag name has no dot.
                String name =
                        key.endsWith(".parts")
                                ? key.substring(0, key.length() - ".parts".length())
                                : key;
                if (name.indexOf('.') >= 0) {
                    continue;
                }
                String value = PreferenceParts.get(node, name);
                if (value != null) {
                    tags.put(name, value);
                }
            }
        } catch (BackingStoreException e) {
            return Map.of();
        }
        return tags;
    }

    private static void setPgnTags(Preferences savedGame, Map<String, String> tags) {
        Preferences node = savedGame.node(NODE_PGN_TAGS);
        try {
            node.clear();
        } catch (BackingStoreException e) {
            return;
        }
        for (Map.Entry<String, String> tag : tags.entrySet()) {
            // A value too long for one preference (the moves of a very long imported game, which
            // keep its result) is kept in parts; a name too long for a key is left out.
            String name = tag.getKey();
            if (name.length() + ".parts".length() <= Preferences.MAX_KEY_LENGTH
                    && name.indexOf('.') < 0) {
                PreferenceParts.put(node, name, tag.getValue());
            }
        }
    }

    /** Forgets the kept game: {@link #getSavedGame} returns null until the next save. */
    static void clearSavedGame() {
        PREFS.node(NODE_SAVED_GAME).remove(KEY_GAME_MODE);
    }
}
