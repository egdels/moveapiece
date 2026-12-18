/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.chessnut.core.game.InvalidPositionException;
import de.schliweb.chessnut.core.game.NewGamePressGate;
import de.schliweb.chessnut.core.protocol.ChessnutUuids;
import de.schliweb.moveapiece.analysis.EngineSearchFlow;
import de.schliweb.moveapiece.analysis.MoveNotes;
import de.schliweb.moveapiece.analysis.MoveQuality;
import de.schliweb.moveapiece.analysis.MultiPvCandidates;
import de.schliweb.moveapiece.analysis.OpeningDebrief;
import de.schliweb.moveapiece.analysis.PostGameReport;
import de.schliweb.moveapiece.board.BatteryLevel;
import de.schliweb.moveapiece.board.ChessnutBoardAdapter;
import de.schliweb.moveapiece.board.ChessnutGameBridge;
import de.schliweb.moveapiece.board.DgtBoardAdapter;
import de.schliweb.moveapiece.board.DgtGameBridge;
import de.schliweb.moveapiece.board.PegasusBoardAdapter;
import de.schliweb.moveapiece.board.PegasusGameBridge;
import de.schliweb.moveapiece.board.PhysicalBoardBridge;
import de.schliweb.moveapiece.desktop.pegasus.DesktopDgtSerialTransport;
import de.schliweb.moveapiece.desktop.pegasus.LinuxPegasusBleTransport;
import de.schliweb.moveapiece.desktop.pegasus.MacosPegasusBleTransport;
import de.schliweb.moveapiece.desktop.pegasus.WindowsPegasusBleTransport;
import de.schliweb.moveapiece.endgame.Endgame;
import de.schliweb.moveapiece.endgame.EndgameProgress;
import de.schliweb.moveapiece.endgame.EndgameRun;
import de.schliweb.moveapiece.engine.EngineListener;
import de.schliweb.moveapiece.engine.MaiaEngine;
import de.schliweb.moveapiece.engine.MaiaEngineListener;
import de.schliweb.moveapiece.engine.MaiaOpeningSampling;
import de.schliweb.moveapiece.engine.MaiaRatings;
import de.schliweb.moveapiece.engine.MaiaThinkingTime;
import de.schliweb.moveapiece.engine.NnueAssets;
import de.schliweb.moveapiece.engine.StockfishEngine;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.moveapiece.logic.BoardTypeDetection;
import de.schliweb.moveapiece.logic.Chess960;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.logic.GameClock;
import de.schliweb.moveapiece.logic.GameSetup;
import de.schliweb.moveapiece.logic.MoveTable;
import de.schliweb.moveapiece.logic.Opponent;
import de.schliweb.moveapiece.logic.PgnGames;
import de.schliweb.moveapiece.logic.PgnText;
import de.schliweb.moveapiece.logic.TimeControl;
import de.schliweb.moveapiece.logic.UciMoves;
import de.schliweb.moveapiece.ncnn.NcnnMaiaNetwork;
import de.schliweb.moveapiece.puzzle.MistakeInsight;
import de.schliweb.moveapiece.puzzle.MistakePractice;
import de.schliweb.moveapiece.puzzle.Puzzle;
import de.schliweb.moveapiece.puzzle.PuzzleFlow;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.puzzle.PuzzleRepository;
import de.schliweb.moveapiece.puzzle.PuzzleSession;
import de.schliweb.moveapiece.puzzle.RecentPuzzles;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningMatch;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.TrainingFlow;
import de.schliweb.moveapiece.training.TrainingProgress;
import de.schliweb.moveapiece.training.TrainingSession;
import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.transport.BleProfile;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.TransportError;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

/**
 * Wires a {@link ChessGame}, a {@link StockfishEngine}, a {@link MaiaEngine} and a {@link
 * BoardCanvas} together into a playable window: human-vs-human, human-vs-Stockfish (adjustable
 * playing strength), human-vs-Maia (a human-like opponent at a fixed rating - see {@link
 * #startMaiaGame}), an in-game opening trainer that drills a fixed line from {@code core}'s opening
 * library, tactics puzzles from the bundled Lichess set, undo, and PGN import/export. Mirrors the
 * Android app's {@code MainActivity} orchestration at a much smaller scope (Maia is desktop-only
 * for now).
 *
 * <p>Stockfish and Maia coexist rather than one replacing the other during a Maia game: only
 * generating the opponent's own reply move goes through {@link #maiaEngine} - the live evaluation
 * display, hints, post-game analysis, and live move-quality/blunder-check all still go through the
 * same always-running {@link #engine} (Stockfish) regardless of {@link #mode}, since none of them
 * care who played the last move (see {@link #isPairedEngineMode} and {@link
 * #maybeTriggerAnalysis}).
 */
final class GameController
        implements BoardCanvas.MoveSource,
                EngineListener,
                PegasusGameBridge.Listener,
                ChessnutGameBridge.Listener,
                EngineSearchFlow.Host {

    private static final Logger LOG = Logger.getLogger(GameController.class.getName());

    private enum Mode {
        HUMAN_VS_HUMAN,
        HUMAN_VS_STOCKFISH,
        HUMAN_VS_MAIA,
        TRAINING,
        PUZZLE,
        /**
         * Endgame training: a position of the chosen endgame against Stockfish at full strength.
         */
        ENDGAME
    }

    private static final int MOVETIME_MS = 800;
    // Maia's own forward pass is near-instant (no search - see MaiaEngine's Javadoc), which reads
    // as inhumanly fast next to Stockfish's fixed MOVETIME_MS think time. #scheduleMaiaMove fills
    // the gap up to a randomized target somewhere in this range (never adds it on top of whatever
    // the forward pass itself took), so a slow device's own inference time doesn't stack with the
    // pause.
    private static final int MAIA_MOVE_MIN_DELAY_MS = 600;
    private static final int MAIA_MOVE_MAX_DELAY_MS = 1400;

    private final Stage stage;
    private final ChessGame game = new ChessGame();
    private final EngineSearchFlow searchFlow = new EngineSearchFlow(game, this);
    private final BoardCanvas boardCanvas = new BoardCanvas();
    private final Label statusLabel = new Label();
    private final Label pegasusMismatchLabel = new Label();
    private final GridPane moveListGrid = new GridPane();
    private final ScrollPane moveListScroll = new ScrollPane(moveListGrid);
    private final Slider strengthSlider = new Slider(1320, 3190, Settings.getEngineElo());
    private final Label strengthLabel = new Label();
    // Live-adjustable counterpart to strengthSlider/strengthLabel for HUMAN_VS_MAIA: picking a new
    // value here swaps in a fresh MaiaEngine set to that rating mid-game (see #switchMaiaRating) -
    // the two pairs are shown one at a time, never together (see
    // #updateStrengthControlsVisibility). Bounds match MaiaRatings.ALL (800-2400 in steps of
    // 100); snapToTicks/majorTickUnit/blockIncrement below keep the slider on those values.
    private final Label maiaRatingLabel = new Label();
    private final Slider maiaRatingSlider =
            new Slider(
                    MaiaRatings.ALL.get(0),
                    MaiaRatings.ALL.get(MaiaRatings.ALL.size() - 1),
                    Settings.getMaiaRating());
    // Same Material icon glyphs as the Android app's ic_undo.xml/ic_flip_board.xml
    // (SVG path data reused verbatim - both use the same path-string syntax).
    private static final String NEW_GAME_ICON_PATH = "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z";
    private static final String UNDO_ICON_PATH =
            "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 "
                    + "3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z";
    // Same Material "redo" glyph as the Android app's ic_redo.xml (mirror of UNDO_ICON_PATH).
    private static final String REDO_ICON_PATH =
            "M18.4,10.6C16.55,8.99 14.15,8 11.5,8c-4.65,0 -8.58,3.03 -9.96,7.22L3.9,16c1.05,-3.19 "
                    + "4.05,-5.5 7.6,-5.5 1.95,0 3.73,0.72 5.12,1.88L13,16h9v-9L18.4,10.6z";
    private static final String FLIP_BOARD_ICON_PATH =
            "M16,17.01V10h-2v7.01h-3L15,21l4,-3.99h-3zM9,3L5,6.99h3V14h2V6.99h3L9,3z";
    // Same Material "lightbulb" glyph as the Android app's ic_hint.xml.
    private static final String HINT_ICON_PATH =
            "M9,21c0,0.55 0.45,1 1,1h4c0.55,0 1,-0.45 1,-1v-1H9V21zM12,2C8.14,2 5,5.14 5,9c0,2.38 "
                    + "1.19,4.47 3,5.74V17c0,0.55 0.45,1 1,1h6c0.55,0 1,-0.45 1,-1v-2.26c1.81,-1.27 "
                    + "3,-3.36 3,-5.74C19,5.14 15.86,2 12,2z";
    // Same Material "more vert" glyph as the Android app's ic_more_vert.xml.
    private static final String MORE_ICON_PATH =
            "M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM12,10c-1.1,0 -2,0.9 -2,2"
                    + "s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 "
                    + "2,-2 -0.9,-2 -2,-2z";
    // Same Material "bluetooth" glyph as the Android app's ic_pegasus.xml/ic_pegasus_connected.xml.
    private static final String PEGASUS_ICON_PATH =
            "M17.71,7.71L12,2h-1v7.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L11,14.41V22h1l5.71,-5.71"
                    + "l-4.3,-4.29L17.71,7.71zM13,5.83l1.88,1.88L13,9.59V5.83zM14.88,16.29L13,18.17v-3.76"
                    + "L14.88,16.29z";

    private final Button undoButton = iconButton(UNDO_ICON_PATH, Messages.get("menu_undo"));
    private final Button redoButton = iconButton(REDO_ICON_PATH, Messages.get("menu_redo"));
    private final Button newGameButton =
            iconButton(NEW_GAME_ICON_PATH, Messages.get("menu_new_game"));
    // Everything a player needs rarely enough that it would only crowd the button row lives in
    // the overflow menu behind moreButton; see updateOverflowMenuState for the enabled state.
    private final MenuItem openingLibraryItem = new MenuItem(Messages.get("menu_opening_library"));
    private final MenuItem importItem = new MenuItem(Messages.get("action_import_pgn"));
    private final MenuItem exportItem = new MenuItem(Messages.get("action_export_pgn"));
    private final MenuItem analyzeGameItem = new MenuItem(Messages.get("action_analyze_game"));
    private final MenuItem progressItem = new MenuItem(Messages.get("menu_progress"));
    private final MenuItem helpItem = new MenuItem(Messages.get("menu_help"));
    private final MenuItem privacyPolicyItem = new MenuItem(Messages.get("menu_privacy_policy"));
    private final MenuItem licensesItem = new MenuItem(Messages.get("menu_licenses"));
    // A plain icon button that pops a ContextMenu rather than a MenuButton: a MenuButton's
    // arrow region keeps its space even when hidden and pushes the glyph off-centre.
    private final Button moreButton = iconButton(MORE_ICON_PATH, Messages.get("menu_more"));
    private final ContextMenu moreMenu = new ContextMenu();
    private final Button flipBoardButton =
            iconButton(FLIP_BOARD_ICON_PATH, Messages.get("menu_flip_board"));
    private final Button hintButton = iconButton(HINT_ICON_PATH, Messages.get("menu_hint"));
    private final Button pegasusButton =
            iconButton(PEGASUS_ICON_PATH, Messages.get("menu_board_connect"));
    private final CheckBox evaluationCheckbox =
            new CheckBox(Messages.get("evaluation_toggle_label"));
    private final Label evaluationLabel = new Label();

    /**
     * The single line under the status: the training line and how far along it is, or - briefly,
     * until the next move - how good the move just played was ({@link #moveQualityNote}). One line
     * instead of two optional ones; see {@link #updateInfoLabel}.
     */
    private final Label infoLabel = new Label();

    /**
     * The clock of the game, if it is played with one (see {@link GameClock}); null otherwise. Set
     * by {@link #newGame} from the time last chosen in the New Game dialog ({@link
     * Settings#getTimeControl}), dropped when another game takes its place.
     */
    private GameClock gameClock;

    /** The player's clock and the opponent's, under the status; hidden without a clock. */
    private final Label clockPlayer = new Label();

    private final Label clockOpponent = new Label();
    private final HBox clockBox = new HBox(8, clockPlayer, clockOpponent);

    /** Looks at a running clock four times a second; the time shown changes once a second. */
    private final javafx.animation.Timeline clockTicker =
            new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(Duration.millis(250), e -> onClockTick()));

    /** When a running clock was last kept ({@link #saveGame}), in milliseconds. */
    private long clockSavedAt;

    /** How often a running clock is kept, in case the app is ended without a goodbye. */
    private static final long CLOCK_SAVE_MS = 2_000;

    /** When the clock was last looked at ({@link #updateClock}), in milliseconds. */
    private long clockSeenAt;

    /** A running clock not looked at for longer than this: the computer slept. */
    private static final long CLOCK_SLEEP_MS = 10_000;

    /**
     * Figures of equal width keep the time from jittering. Chosen here: a JavaFX style sheet takes
     * only the first family of a list, whether it is installed or not.
     */
    private static final String CLOCK_FONT =
            List.of("Menlo", "Consolas", "DejaVu Sans Mono", "Liberation Mono").stream()
                    .filter(javafx.scene.text.Font.getFamilies()::contains)
                    .findFirst()
                    .map(family -> "-fx-font-family: \"" + family + "\";")
                    .orElse("");

    /** Below this a running clock turns red. */
    private static final long CLOCK_LOW_MS = 20_000;

    /**
     * The one optional line under the buttons: progress while a post-game analysis runs, otherwise
     * the alternatives from the last hint ({@link #hintAlternativesNote}); see {@link
     * #updateNoteLabel}.
     */
    private final Label noteLabel = new Label();

    private String moveQualityNote;
    private String hintAlternativesNote;
    private final MoveSoundPlayer soundPlayer = new MoveSoundPlayer();

    private StockfishEngine engine;
    private StockfishLocator.Location engineLocation;
    private boolean engineReady = false;

    /**
     * Stockfish or Maia could not be started or stopped answering. Said in the status line for as
     * long as the game needs it (not only until the next refresh); New Game tries again.
     */
    private boolean engineFailed;

    private boolean maiaFailed;

    /** {@link #buildView} has run: the first {@link #refresh} is behind us. */
    private boolean viewBuilt;

    // Loaded fresh per Maia game (see #startMaiaGame) and again on every mid-game rating change
    // (see #switchMaiaRating), unlike engine/engineLocation above which are started once in the
    // constructor and live for the app's whole lifetime - a different rating is a different
    // bundled model file, not a UCI option to change on a running instance.
    private MaiaEngine maiaEngine;
    // Whether the game began with New Game, so Maia may sample its first moves (see
    // MaiaOpeningSampling); false for a game taken over from training, the board, an import or a
    // restore.
    private boolean newGameStarted;
    private final NewGamePressGate newGameGate = new NewGamePressGate();
    private boolean maiaReady = false;
    private int currentMaiaRating;
    // Bridges a #maybeStartEngineMove call's searchFlow.generation() snapshot and go()-start time
    // across
    // to the Maia listener's onBestMove and #finishMaiaMove, which run later and can't otherwise
    // tell a fresh reply from one that's since been left behind by an undo/new game/PGN import -
    // see #scheduleMaiaMove.
    private int maiaSearchGeneration = -1;
    // The opening trainer's questions to Maia that are still unanswered (TrainingFlow's request
    // ids), oldest first. Maia answers in the order it was asked, so its next reply answers the
    // oldest; a question the trainer has dropped meanwhile (undo, new drill) still gets its reply,
    // which the flow then ignores by its id.
    private final java.util.ArrayDeque<Integer> pendingTrainerRequests =
            new java.util.ArrayDeque<>();
    // The rating the current maiaEngine was loaded for, or -1 if none is loaded or loading failed.
    private int loadedMaiaRating = -1;
    private long maiaRequestStartNanos;

    /** How sure Maia was of the move it last answered with, see {@link MaiaThinkingTime}. */
    private float maiaTopProbability;

    private PauseTransition pendingMaiaMove;
    private boolean waitingForEngineMove = false;
    private boolean boardFlipped = false;
    private boolean evaluationEnabled = Settings.isEvaluationDisplayEnabled();

    // ---- Move-quality (blunder check) state ------------------------------------

    private Mode mode = Mode.HUMAN_VS_STOCKFISH;
    private Side humanSide = Side.WHITE;

    /**
     * The setup the user last explicitly started - via the "New Game" dialog or the
     * training-complete "Continue free play" choice - remembered across restarts (see {@link
     * Settings#getLastGameSetup}). Pre-fills the dialog and is what {@link #restartLastActivity}
     * repeats; it is deliberately never auto-started on launch, so right after start-up {@link
     * #mode} (the default Human vs Stockfish) and this can differ until the first explicit start.
     */
    private GameSetup lastSetup = Settings.getLastGameSetup();

    private TrainingSession trainingSession;
    // Closes the modal dialog currently blocking in showAndWait (see #showTracked), so the
    // board's NEW GAME button can dismiss it - the desktop counterpart of the Android app's
    // currentDialog. Null while no tracked modal is open.
    private Runnable closeCurrentModal;

    /**
     * The opening trainer's move flow (shared with Android, tested in core's TrainingFlowTest);
     * {@link #trainingSession} mirrors {@link TrainingFlow#session()} for the many read-only uses
     * below.
     */
    private final TrainingFlow trainingFlow =
            new TrainingFlow(game, new TrainingBoardAdapter(), new TrainingHostAdapter());

    {
        trainingFlow.setProgress(Settings.getTrainingProgress());
    }

    // ---- Puzzles ----------------------------------------------------------------------------
    /** The puzzle's move flow (shared with Android, tested in core's PuzzleFlowTest). */
    private final PuzzleFlow puzzleFlow = new PuzzleFlow(game, new PuzzleHostAdapter());

    /** The bundled puzzle set, read on first use; see {@link #puzzleRepository}. */
    private PuzzleRepository puzzles;

    /** Rating, recent puzzles, what comes next and practice (shared with Android, see core). */
    private final PuzzleSession<Mode> puzzleSession =
            new PuzzleSession<>(
                    Settings.getPuzzleRating(),
                    Settings.getRecentPuzzles(),
                    new PuzzleSession.Store() {
                        @Override
                        public void savePuzzleRating(PuzzleRating rating) {
                            Settings.setPuzzleRating(rating);
                        }

                        @Override
                        public void saveRecentPuzzles(RecentPuzzles recent) {
                            Settings.setRecentPuzzles(recent);
                        }
                    });

    /** The piece a puzzle hint points at, until the next move; null without a hint. */
    private Square puzzleHintSquare;

    /** Starts the next puzzle a moment after a clean solve; null while none is due. */
    private PauseTransition nextPuzzleTimer;

    private static final Duration NEXT_PUZZLE_DELAY = Duration.millis(1500);

    /** Longer after a practised mistake with a sentence on how many players find the move. */
    private static final Duration NEXT_MISTAKE_DELAY = Duration.seconds(5);

    private final Button showSolutionButton = new Button(Messages.get("action_show_solution"));
    private final Button nextPuzzleButton = new Button(Messages.get("action_next_puzzle"));
    private final HBox puzzleBox = new HBox(8, showSolutionButton, nextPuzzleButton);

    // ---- Endgame training -------------------------------------------------------------------
    /** The endgame on the board; only read in {@link Mode#ENDGAME}. */
    private EndgameRun endgameRun;

    /** Which endgame is trained. A change puts a new position up (see {@link #chooseEndgame}). */
    private Endgame endgameChoice = Settings.getLastEndgame();

    private EndgameProgress endgameProgress = Settings.getEndgameProgress();
    private final ComboBox<Endgame> endgameChoiceBox = new ComboBox<>();
    private final Button retryEndgameButton = new Button(Messages.get("action_endgame_retry"));
    private final Button nextEndgameButton = new Button(Messages.get("action_endgame_next"));
    private final Label endgameMasteredLabel = new Label();
    // One below the other: side by side the buttons do not fit in every language.
    private final VBox endgameBox =
            new VBox(
                    8,
                    endgameChoiceBox,
                    retryEndgameButton,
                    nextEndgameButton,
                    endgameMasteredLabel);

    /** What {@link #saveGame} last kept of the endgame, so that it is not written again. */
    private Settings.SavedEndgame lastSavedEndgame;

    // ---- Physical board (DGT Pegasus or Chessnut) --------------------------------
    /** The selected board's bridge; null on hosts without a transport (see createBoardBridge). */
    private PhysicalBoardBridge pegasusBridge;

    /** The board said it is about to shut down; shown in the board line while connected. */
    private boolean batteryCritical;

    /** A board connection came about, so its end is worth a word ({@link #showToast}). */
    private boolean boardWasConnected;

    private int lastBatteryPercent;

    private BoardType boardType;

    /**
     * In progress while a device picked from the scan list is being probed for its type, see {@link
     * #connectWithDetection}; null otherwise.
     */
    private BoardTypeDetection detection;

    /**
     * Advertised name of the board last picked from the scan list, so messages can name a Chessnut
     * by model ({@link BoardType#displayNameFor}); null until a board was picked this session.
     */
    private String boardDeviceName;

    /**
     * Whether an engine reply applied to the game still owes its move sound: with a Pegasus board
     * connected the reply is applied silently and sounds once the guide reports it executed on the
     * board (same reasoning as the trainer's deferred book-move sound); {@code
     * engineMoveWasCapture} remembers which sound. Cleared when the game is reset/undone.
     */
    private boolean engineMoveSoundPending;

    private boolean engineMoveWasCapture;

    /**
     * An engine reply that arrived while the physical board was out of sync (mismatched, or no
     * board dump received yet). Automatic moves are never applied onto a board that cannot follow
     * them; the reply is applied and guided as soon as {@link #onBoardMismatch} reports the board
     * back in sync, and dropped whenever the game is reset/undone ({@link
     * #abandonPendingSearches}).
     */
    private String heldEngineMoveUci;

    /** Outlined, circular icon-only button (Material "icon button" look) from raw SVG path data. */
    private static Button iconButton(String svgPathData, String tooltipText) {
        SVGPath icon = new SVGPath();
        icon.setContent(svgPathData);
        icon.getStyleClass().add("icon-shape");
        Button button = new Button();
        button.setGraphic(icon);
        button.getStyleClass().add("icon-button");
        button.setTooltip(new Tooltip(tooltipText));
        // A screen reader reads the name, not the tooltip.
        button.setAccessibleText(tooltipText);
        return button;
    }

    GameController(Stage stage) {
        this.stage = stage;
        boardType = Settings.getBoardType();
        pegasusBridge = createBoardBridge(boardType);
        startEngine();
    }

    /**
     * All three desktop OSes now have a {@link de.schliweb.pegasus.core.transport.PegasusTransport}
     * implementation: macOS ({@link MacosPegasusBleTransport}), Windows ({@link
     * WindowsPegasusBleTransport}) and Linux ({@link LinuxPegasusBleTransport}). Every {@code
     * pegasusBridge}-dependent call site below is still null-guarded, exactly like the Android app
     * guards every Pegasus call site on whether the board is currently connected - useful should a
     * transport's own constructor ever need to signal "not actually usable on this host" by some
     * other means later (e.g. no D-Bus session reachable), not just by OS name.
     */
    private PhysicalBoardBridge createBoardBridge(BoardType type) {
        if (type.isDgtSerial()) {
            PhysicalBoardBridge bridge =
                    new DgtBoardAdapter(
                            new DgtGameBridge(
                                    new DesktopDgtSerialTransport(),
                                    new FxBoardScheduler("dgt-bridge-timer"),
                                    this),
                            type);
            maybeStartBoardRecording(bridge, type);
            return bridge;
        }
        BleProfile profile =
                type == BoardType.CHESSNUT ? ChessnutUuids.PROFILE : BleProfile.PEGASUS;
        PegasusTransport transport;
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (osName.contains("mac")) {
            transport = new MacosPegasusBleTransport(profile);
        } else if (osName.contains("win")) {
            transport = new WindowsPegasusBleTransport(profile);
        } else if (osName.contains("nux")) {
            transport = new LinuxPegasusBleTransport(profile);
        } else {
            return null;
        }
        PhysicalBoardBridge bridge =
                type == BoardType.CHESSNUT
                        ? new ChessnutBoardAdapter(
                                new ChessnutGameBridge(
                                        transport,
                                        new FxBoardScheduler("chessnut-bridge-timer"),
                                        this))
                        : new PegasusBoardAdapter(
                                new PegasusGameBridge(
                                        transport,
                                        new FxBoardScheduler("pegasus-bridge-timer"),
                                        this));
        maybeStartBoardRecording(bridge, type);
        return bridge;
    }

    /**
     * Raw BLE traffic recording for hardware-verification sessions, the desktop counterpart of the
     * Android debug build's automatic recording: set the environment variable {@code
     * MOVEAPIECE_BOARD_RECORDING} to a directory and every bridge writes its session there as
     * NDJSON. Non-critical if it fails.
     */
    private static void maybeStartBoardRecording(PhysicalBoardBridge bridge, BoardType type) {
        String dir = System.getenv("MOVEAPIECE_BOARD_RECORDING");
        if (dir == null || dir.isBlank()) {
            return;
        }
        java.io.File folder = new java.io.File(dir);
        if (!folder.isDirectory() && !folder.mkdirs()) {
            return;
        }
        try {
            bridge.startRecording(
                    new java.io.File(
                            folder,
                            type.key() + "-session-" + System.currentTimeMillis() + ".ndjson"));
        } catch (java.io.IOException e) {
            LOG.log(Level.WARNING, "board recording could not be started", e);
        }
    }

    /**
     * Swaps the bridge for {@code type} (driven by {@link #connectWithDetection} and {@link
     * #onTransportError} while the type is being worked out): the old one is detached and shut
     * down, the type persisted. Returns the bridge now in use, which may be the unchanged current
     * one.
     */
    private PhysicalBoardBridge switchBoardType(BoardType type) {
        if (type == boardType) {
            return pegasusBridge;
        }
        if (pegasusBridge != null) {
            // Detach first: a late callback from the old bridge must not be attributed to the
            // new board (tooltips and messages use boardType).
            pegasusBridge.detachListener();
            pegasusBridge.shutdown();
        }
        boardType = type;
        Settings.setBoardType(type);
        pegasusBridge = createBoardBridge(type);
        updatePegasusButtonState(
                pegasusBridge == null
                        ? ConnectionState.DISCONNECTED
                        : pegasusBridge.getConnectionState());
        updatePegasusMismatchLabel();
        return pegasusBridge;
    }

    private static final double BOARD_HOLDER_PADDING = 14;

    BorderPane buildView() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(16));

        StackPane boardHolder = new StackPane(boardCanvas);
        boardHolder.getStyleClass().addAll("card", "board-holder");
        boardHolder.setMinSize(240, 240);
        boardHolder.widthProperty().addListener((obs, old, val) -> resizeBoard(boardHolder));
        boardHolder.heightProperty().addListener((obs, old, val) -> resizeBoard(boardHolder));
        BorderPane.setMargin(boardHolder, new Insets(0, 16, 0, 0));
        root.setCenter(boardHolder);

        root.setRight(buildSidebar());

        boardCanvas.setMoveSource(this);
        boardCanvas.setOnMoveListener(this::onMoveChosen);
        boolean restored = restoreSavedGame();
        viewBuilt = true;
        refresh();
        if (restored) {
            resumeRestoredGame();
        } else {
            startRememberedGame();
        }
        return root;
    }

    // ---- Keeping the game across a restart ----------------------------------------------------

    /**
     * With no game to take up (none kept, or the last game or drill was over), the start follows
     * the last New Game setup - the same opponent and side, or a drill or puzzles - as the board's
     * NEW GAME button does; the same in the Android app.
     */
    private void startRememberedGame() {
        restartLastActivity();
    }

    /** What {@link #saveGame} last wrote, so an unchanged game is not written again. */
    private Settings.SavedGame lastSavedGame;

    /**
     * Keeps the game in progress for the next launch ({@link Settings#setSavedGame}); called from
     * every {@link #refresh} and on {@link #shutdown}, so it also survives an app that is killed
     * rather than closed. A finished game is not kept, nor is a training line played to its end:
     * there is nothing left to play, and restoring it would open the game-over or training-complete
     * dialog before the window is even shown. Engines and the board connection are not part of it:
     * Stockfish and Maia pick the game up by themselves, the board is reconnected by the player and
     * synced on connect.
     */
    private void saveGame() {
        PuzzleSession.Practice<Mode> practice = puzzleSession.practice();
        if (practice != null) {
            // Practising a game's mistakes is not kept; the game itself is, as it was - unless it
            // was over, which, like any finished game, is not kept either.
            if (practice.gameOver()) {
                forgetSavedGame();
                return;
            }
            storeSavedGame(
                    new Settings.SavedGame(
                            practice.mode().name(),
                            practice.side().name(),
                            practice.flipped(),
                            currentMaiaRating,
                            practice.game(),
                            null,
                            true,
                            0,
                            false,
                            null,
                            0,
                            false,
                            clockKey()));
            return;
        }
        if (mode == Mode.ENDGAME && endgameRun != null) {
            // Kept apart from the game, also when it is over: it comes back as it was.
            Settings.SavedEndgame kept =
                    new Settings.SavedEndgame(endgameRun.endgame(), game.snapshot());
            if (!kept.equals(lastSavedEndgame)) {
                Settings.setSavedEndgame(kept);
                lastSavedEndgame = kept;
            }
            storeSavedGame(
                    new Settings.SavedGame(
                            mode.name(),
                            humanSide.name(),
                            boardFlipped,
                            currentMaiaRating,
                            null,
                            null,
                            true,
                            0,
                            false,
                            null,
                            0,
                            false,
                            null));
            return;
        }
        if (mode == Mode.PUZZLE) {
            // A finished puzzle is kept as puzzle mode without a puzzle: the next start goes on
            // with a new one (see restorePuzzles).
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            if (progress == null) {
                progress = new PuzzleFlow.Progress(null, 0, false);
            }
            storeSavedGame(
                    new Settings.SavedGame(
                            mode.name(),
                            humanSide.name(),
                            boardFlipped,
                            currentMaiaRating,
                            null,
                            null,
                            true,
                            0,
                            false,
                            progress.puzzleId(),
                            progress.ply(),
                            progress.failed(),
                            null));
            return;
        }
        TrainingSession session = trainingFlow.session();
        boolean trainingComplete = mode == Mode.TRAINING && session != null && session.isComplete();
        if (isGameOver() || trainingComplete) {
            forgetSavedGame();
            return;
        }
        Settings.SavedGame saved =
                mode == Mode.TRAINING && session != null
                        // The game is exactly the line's moves so far; a book move applied but not
                        // yet confirmed by the board is left out and played again on resume.
                        ? new Settings.SavedGame(
                                mode.name(),
                                session.humanSide().name(),
                                boardFlipped,
                                currentMaiaRating,
                                null,
                                session.line().id(),
                                session.hintsEnabled(),
                                session.plyIndex(),
                                trainingFlow.countsIfTakenUp(),
                                null,
                                0,
                                false,
                                null)
                        : new Settings.SavedGame(
                                mode.name(),
                                humanSide.name(),
                                boardFlipped,
                                currentMaiaRating,
                                game.snapshot(),
                                null,
                                true,
                                0,
                                false,
                                null,
                                0,
                                false,
                                clockKey());
        storeSavedGame(saved);
    }

    private void storeSavedGame(Settings.SavedGame saved) {
        if (!saved.equals(lastSavedGame)) {
            Settings.setSavedGame(saved);
            lastSavedGame = saved;
        }
    }

    private void forgetSavedGame() {
        if (lastSavedGame != null || Settings.getSavedGame() != null) {
            Settings.clearSavedGame();
            lastSavedGame = null;
        }
    }

    /**
     * Puts back the game {@link #saveGame} kept at the last launch, before the first {@link
     * #refresh}. Returns false, leaving the fresh start alone, if nothing usable was kept.
     */
    private boolean restoreSavedGame() {
        Settings.SavedGame saved = Settings.getSavedGame();
        if (saved == null || saved.humanSide() == null) {
            return false;
        }
        Mode savedMode;
        Side savedSide;
        try {
            savedMode = Mode.valueOf(saved.mode());
            savedSide = Side.valueOf(saved.humanSide());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (savedMode == Mode.PUZZLE) {
            return restorePuzzles(saved);
        }
        if (savedMode == Mode.ENDGAME) {
            Settings.SavedEndgame kept = Settings.getSavedEndgame();
            if (kept == null || !setUpEndgame(kept, saved.flipped())) {
                setUpEndgame(newEndgameRun(), null, false);
            }
            return true;
        }
        if (savedMode == Mode.TRAINING) {
            OpeningLine line =
                    saved.trainingLine() == null
                            ? null
                            : OpeningRepository.byId(saved.trainingLine());
            if (line == null
                    || !trainingFlow.resume(
                            line,
                            savedSide,
                            saved.trainingHints(),
                            // A drill in progress was started from the remembered setup.
                            lastSetup.opponent() == Opponent.TRAINER
                                    && lastSetup.opponentDeviates(),
                            // Hidden only as it was before: a line picked or repeated is shown
                            // openly.
                            lastSetup.opponent() == Opponent.TRAINER
                                    && lastSetup.variations()
                                    && !Settings.isTrainingLineOpen(),
                            saved.trainingCounts(),
                            saved.trainingPly())) {
                return false;
            }
            trainingSession = trainingFlow.session();
        } else if (saved.snapshot() == null || !game.restore(saved.snapshot())) {
            return false;
        }
        if (game.isGameOver()) {
            trainingFlow.stop();
            trainingSession = null;
            game.reset();
            return false;
        }
        mode = savedMode;
        humanSide = savedSide;
        gameClock =
                offersClock(savedMode)
                        ? GameClock.fromKey(
                                saved.clock(), savedMode == Mode.HUMAN_VS_HUMAN ? null : savedSide)
                        : null;
        boardFlipped = saved.flipped();
        boardCanvas.setFlipped(boardFlipped);
        if (mode == Mode.HUMAN_VS_MAIA) {
            currentMaiaRating = saved.maiaRating();
        }
        strengthSlider.setDisable(mode != Mode.HUMAN_VS_STOCKFISH);
        updateStrengthControlsVisibility();
        String lastMove = game.lastMoveUci();
        if (lastMove != null) {
            boardCanvas.setLastMove(UciMoves.from(lastMove), UciMoves.to(lastMove));
        }
        scrollMoveHistoryToEnd = true;
        return true;
    }

    /**
     * {@link #restoreSavedGame} for puzzle mode: the puzzle in progress where it was, or - after a
     * finished puzzle, or one no longer in the set - a new one. Returns false only if the puzzle
     * set cannot be read.
     */
    private boolean restorePuzzles(Settings.SavedGame saved) {
        PuzzleRepository repository = puzzleRepository();
        if (repository == null) {
            return false;
        }
        // Set before the flow refreshes the screen, which reads them.
        mode = Mode.PUZZLE;
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        Puzzle puzzle = repository.byId(saved.puzzleId());
        if (puzzle != null) {
            humanSide = puzzle.humanSide();
            boardFlipped = saved.flipped();
            boardCanvas.setFlipped(boardFlipped);
            if (puzzleFlow.resume(puzzle, saved.puzzlePly(), saved.puzzleFailed())) {
                scrollMoveHistoryToEnd = true;
                return true;
            }
        }
        nextPuzzle();
        return true;
    }

    /**
     * Second half of a restore, after the first {@link #refresh}: the board bridge learns the start
     * position (as {@link #newGame} tells it), and the opponent takes up its turn. Stockfish does
     * that by itself once it is ready ({@link #onReadyOk}); Maia is loaded here, the trainer moves
     * on from where it was. A puzzle has already scheduled its move in {@link #restoreSavedGame},
     * and leaves the board alone (puzzles do not use it yet).
     */
    private void resumeRestoredGame() {
        if (pegasusBridge != null && mode != Mode.PUZZLE) {
            pegasusBridge.resetForNewGame(game.startFen());
        }
        if (mode == Mode.HUMAN_VS_MAIA) {
            loadMaiaEngine(currentMaiaRating);
        } else if (mode == Mode.TRAINING) {
            loadTrainingOpponent();
            trainingFlow.advance();
        }
    }

    private void resizeBoard(StackPane holder) {
        double size =
                Math.max(
                        0,
                        Math.min(holder.getWidth(), holder.getHeight()) - 2 * BOARD_HOLDER_PADDING);
        boardCanvas.setSize(size);
    }

    private VBox buildSidebar() {
        flipBoardButton.setOnAction(
                e -> {
                    boardFlipped = !boardFlipped;
                    boardCanvas.setFlipped(boardFlipped);
                });

        evaluationCheckbox.setSelected(evaluationEnabled);
        evaluationCheckbox.setOnAction(
                e -> {
                    evaluationEnabled = evaluationCheckbox.isSelected();
                    Settings.setEvaluationDisplayEnabled(evaluationEnabled);
                    if (!evaluationEnabled) {
                        evaluationLabel.setText("");
                        moveNotes.forgetLive();
                        updateMoveHistory();
                    } else {
                        maybeTriggerAnalysis();
                    }
                });
        evaluationLabel.managedProperty().bind(evaluationLabel.visibleProperty());
        evaluationCheckbox.managedProperty().bind(evaluationCheckbox.visibleProperty());

        infoLabel.setWrapText(true);
        infoLabel.getStyleClass().add("training-progress-label");
        infoLabel.setVisible(false);
        infoLabel.managedProperty().bind(infoLabel.visibleProperty());

        strengthSlider.setShowTickLabels(false);
        // The arrow keys step by 50 Elo; a screen reader names the slider by its label's text.
        strengthSlider.setBlockIncrement(50);
        strengthSlider.accessibleTextProperty().bind(strengthLabel.textProperty());
        strengthLabel.setLabelFor(strengthSlider);
        maiaRatingSlider.accessibleTextProperty().bind(maiaRatingLabel.textProperty());
        maiaRatingLabel.setLabelFor(maiaRatingSlider);
        strengthSlider
                .valueProperty()
                .addListener(
                        (obs, old, val) -> {
                            strengthLabel.setText(
                                    Messages.get("dialog_strength_format", val.intValue()));
                            // Only kept: Stockfish's next move of its own takes it up (see
                            // restoreEngineStrength). Sent now, it would weaken a search that
                            // runs at full strength - the evaluation, a hint, the game analysis.
                            Settings.setEngineElo(val.intValue());
                        });
        strengthLabel.setText(
                Messages.get("dialog_strength_format", (int) strengthSlider.getValue()));
        strengthLabel.managedProperty().bind(strengthLabel.visibleProperty());
        strengthSlider.managedProperty().bind(strengthSlider.visibleProperty());
        maiaRatingLabel.managedProperty().bind(maiaRatingLabel.visibleProperty());
        maiaRatingLabel.setVisible(false);

        maiaRatingSlider.setShowTickLabels(false);
        maiaRatingSlider.setSnapToTicks(true);
        maiaRatingSlider.setMajorTickUnit(100);
        maiaRatingSlider.setMinorTickCount(0);
        maiaRatingSlider.setBlockIncrement(100);
        // Label text tracks every tick while dragging for live feedback, but the actual (expensive
        // -
        // a full model reload) engine swap only fires once the drag ends, via the valueChanging
        // listener below - not on every intermediate tick a fast drag passes through.
        //
        // Both listeners snap the reported value themselves via MaiaRatings.nearest rather than
        // trusting the Slider's own snapToTicks to have already landed on an exact multiple of 100
        // -
        // see that method's Javadoc for why relying on it directly once failed to load a rating the
        // user had, visually, already dragged onto.
        maiaRatingSlider
                .valueProperty()
                .addListener(
                        (obs, old, val) -> {
                            int rating = MaiaRatings.nearest(val.doubleValue());
                            maiaRatingLabel.setText(
                                    Messages.get("dialog_maia_rating_format", rating));
                            if (!maiaRatingSlider.isValueChanging()) {
                                switchMaiaRating(rating);
                            }
                        });
        maiaRatingSlider
                .valueChangingProperty()
                .addListener(
                        (obs, wasChanging, isChanging) -> {
                            if (!isChanging) {
                                switchMaiaRating(MaiaRatings.nearest(maiaRatingSlider.getValue()));
                            }
                        });
        maiaRatingSlider.managedProperty().bind(maiaRatingSlider.visibleProperty());
        maiaRatingSlider.setVisible(false);

        moveListGrid.getStyleClass().add("move-table");
        // No gaps: every point of a row belongs to one of its cells and takes the click.
        moveListGrid.setVgap(0);
        moveListGrid.setHgap(0);
        moveListScroll.getStyleClass().add("move-scroll");
        // Narrow number column, White and Black share most of the rest, the scores stand last.
        moveListGrid.getColumnConstraints().setAll(column(12), column(34), column(34), column(20));
        moveListGrid
                .sceneProperty()
                .addListener(
                        (observable, before, scene) -> {
                            if (scene != null) {
                                stepThroughMovesWithArrowKeys(scene);
                                addShortcuts(scene);
                                keepFocusOffConnectButton(scene);
                                cancelAnalysisWithEscape(scene);
                                // The board has the keyboard at the start and after a click on
                                // it, not the strength slider, which would take the arrows.
                                boardCanvas.setFocusTraversable(true);
                                boardCanvas.addEventHandler(
                                        javafx.scene.input.MouseEvent.MOUSE_PRESSED,
                                        event -> boardCanvas.requestFocus());
                                javafx.application.Platform.runLater(boardCanvas::requestFocus);
                            }
                        });
        moveListScroll.setFitToWidth(true);
        moveListScroll.setPrefHeight(180);
        VBox.setVgrow(moveListScroll, Priority.ALWAYS);

        statusLabel.getStyleClass().add("status-label");
        // The sidebar does not grow with the window: a long status takes a second line.
        statusLabel.setWrapText(true);
        pegasusMismatchLabel.getStyleClass().add("mismatch-label");
        pegasusMismatchLabel.setWrapText(true);
        pegasusMismatchLabel.setVisible(false);
        pegasusMismatchLabel.managedProperty().bind(pegasusMismatchLabel.visibleProperty());
        pegasusMismatchLabel.setOnMouseClicked(e -> onMismatchLabelClicked());

        newGameButton.setOnAction(e -> openGameSetupDialog());
        undoButton.setOnAction(e -> undo());
        redoButton.setOnAction(e -> redo());
        importItem.setOnAction(e -> importPgn());
        exportItem.setOnAction(e -> exportPgn());
        // Only the mistakes that can be practised afterwards are searched for several lines.
        analyzeGameItem.setOnAction(e -> startGameAnalysis());
        openingLibraryItem.setOnAction(e -> OpeningLibraryWindow.show(stage));
        progressItem.setOnAction(e -> showProgress());
        helpItem.setOnAction(e -> DocumentWindow.show(stage, Messages.get("help_file")));
        privacyPolicyItem.setOnAction(
                e -> DocumentWindow.show(stage, DocumentWindow.PRIVACY_POLICY));
        licensesItem.setOnAction(e -> DocumentWindow.show(stage, DocumentWindow.LICENSES));
        moreMenu.getItems()
                .addAll(
                        openingLibraryItem,
                        importItem,
                        exportItem,
                        analyzeGameItem,
                        progressItem,
                        helpItem,
                        privacyPolicyItem,
                        licensesItem);
        moreMenu.setOnShowing(e -> updateOverflowMenuState());
        moreButton.setOnAction(
                e -> {
                    if (moreMenu.isShowing()) {
                        moreMenu.hide();
                    } else {
                        moreMenu.show(moreButton, javafx.geometry.Side.BOTTOM, 0, 4);
                    }
                });
        hintButton.setOnAction(
                e -> {
                    if (mode == Mode.PUZZLE) {
                        showPuzzleHint();
                    } else {
                        // The player did something: a failure from here on gets a restart again.
                        stockfishRestartedByItself = false;
                        searchFlow.requestHint();
                    }
                });
        showSolutionButton.setOnAction(e -> puzzleFlow.showSolution());
        nextPuzzleButton.setOnAction(e -> nextPuzzle());
        puzzleBox.setAlignment(Pos.CENTER_LEFT);
        puzzleBox.setVisible(false);
        puzzleBox.managedProperty().bind(puzzleBox.visibleProperty());
        endgameChoiceBox.getItems().setAll(Endgame.values());
        endgameChoiceBox.setCellFactory(list -> new EndgameCell());
        endgameChoiceBox.setButtonCell(new EndgameCell());
        // The name also for what reads the value itself (a screen reader, a trial).
        endgameChoiceBox.setConverter(
                new StringConverter<>() {
                    @Override
                    public String toString(Endgame endgame) {
                        return endgame == null ? "" : endgameName(endgame);
                    }

                    @Override
                    public Endgame fromString(String name) {
                        for (Endgame endgame : Endgame.values()) {
                            if (endgameName(endgame).equals(name)) {
                                return endgame;
                            }
                        }
                        return null;
                    }
                });
        endgameChoiceBox.setMaxWidth(Double.MAX_VALUE);
        endgameChoiceBox.setAccessibleText(Messages.get("mode_endgames"));
        endgameChoiceBox.getSelectionModel().select(endgameChoice);
        endgameChoiceBox
                .getSelectionModel()
                .selectedItemProperty()
                .addListener(
                        (obs, old, chosen) -> {
                            if (chosen != null) {
                                chooseEndgame(chosen);
                                // Not left on the list: there every arrow key would put up
                                // another endgame.
                                boardCanvas.requestFocus();
                            }
                        });
        retryEndgameButton.setOnAction(e -> retryEndgame());
        nextEndgameButton.setOnAction(e -> nextEndgame());
        retryEndgameButton.setMaxWidth(Double.MAX_VALUE);
        nextEndgameButton.setMaxWidth(Double.MAX_VALUE);
        endgameMasteredLabel.getStyleClass().add("secondary-label");
        endgameBox.setVisible(false);
        endgameBox.managedProperty().bind(endgameBox.visibleProperty());
        pegasusButton.setOnAction(e -> onPegasusButtonClicked());
        pegasusButton.setVisible(pegasusBridge != null);
        pegasusButton.setManaged(pegasusBridge != null);
        if (pegasusBridge != null) {
            updatePegasusButtonState(pegasusBridge.getConnectionState());
        }
        noteLabel.getStyleClass().add("training-progress-label");
        noteLabel.setWrapText(true);
        noteLabel.setVisible(false);
        noteLabel.managedProperty().bind(noteLabel.visibleProperty());
        noteLabel.setOnMouseClicked(e -> cancelGameAnalysis());
        // While the analysis runs, the note is a button to stop it, also from the keyboard.
        noteLabel.setOnKeyPressed(
                e -> {
                    if (e.getCode() == javafx.scene.input.KeyCode.SPACE
                            || e.getCode() == javafx.scene.input.KeyCode.ENTER) {
                        e.consume();
                        cancelGameAnalysis();
                    }
                });

        // The six everyday actions plus the overflow menu; everything else is in that menu.
        HBox actionBox =
                new HBox(
                        8,
                        newGameButton,
                        undoButton,
                        redoButton,
                        flipBoardButton,
                        hintButton,
                        pegasusButton,
                        moreButton);
        actionBox.setAlignment(Pos.CENTER_LEFT);
        // Each button whole: the side panel, and with it the window, is never narrower than the
        // row.
        actionBox.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox evalBox = new HBox(8, evaluationCheckbox, evaluationLabel);
        evalBox.setAlignment(Pos.CENTER_LEFT);

        Label movesHeading = new Label(Messages.get("move_history_title"));
        movesHeading.getStyleClass().add("section-label");

        clockBox.setAlignment(Pos.CENTER_LEFT);
        clockBox.setVisible(false);
        clockBox.managedProperty().bind(clockBox.visibleProperty());
        for (Label face : List.of(clockPlayer, clockOpponent)) {
            face.getStyleClass().add("clock-face");
            face.setStyle(CLOCK_FONT);
        }
        clockTicker.setCycleCount(javafx.animation.Animation.INDEFINITE);
        // The clock stands while the window is minimized, as on Android while the app is away.
        // Maia's move waits too: her thinking stands with her clock.
        stage.iconifiedProperty()
                .addListener(
                        (obs, was, is) -> {
                            if (pendingMaiaMove != null) {
                                if (is) {
                                    pendingMaiaMove.pause();
                                } else {
                                    pendingMaiaMove.play();
                                }
                            }
                            refresh();
                        });

        VBox sidebar =
                new VBox(
                        10,
                        statusLabel,
                        pegasusMismatchLabel,
                        infoLabel,
                        clockBox,
                        strengthLabel,
                        strengthSlider,
                        maiaRatingLabel,
                        maiaRatingSlider,
                        actionBox,
                        puzzleBox,
                        endgameBox,
                        evalBox,
                        noteLabel,
                        movesHeading,
                        moveListScroll);
        // A wrapped text keeps all its lines; the move list gives way, down to a few rows, and
        // below that the window grows (see DesktopApp).
        for (Label label : List.of(statusLabel, pegasusMismatchLabel, infoLabel, noteLabel)) {
            label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        }
        moveListScroll.setMinHeight(72);
        sidebar.getStyleClass().addAll("card", "sidebar");
        sidebar.setPrefWidth(260);
        return sidebar;
    }

    // ---- BoardCanvas.MoveSource ------------------------------------------------

    @Override
    public java.util.List<Square> legalDestinationsFrom(Square from) {
        return game.legalDestinationsFrom(from);
    }

    @Override
    public boolean hasOwnPieceOn(Square square) {
        return game.hasSideToMovePieceOn(square);
    }

    @Override
    public boolean isCapture(Square from, Square to) {
        return game.isCapture(from, to);
    }

    // ---- move handling ----------------------------------------------------------

    private void onMoveChosen(Square from, Square to) {
        if (mode == Mode.TRAINING) {
            onTrainingMoveChosen(from, to);
            return;
        }
        if (mode == Mode.PUZZLE) {
            onPuzzleMoveChosen(from, to);
            return;
        }
        checkClockMoveMade(); // played on the screen: nobody waits for the board
        if (searchFlow.isPostGameAnalysisRunning() || lostOnTime()) {
            // The board may not have heard yet that the analysis, or the end, locks it.
            refresh();
            return;
        }
        Piece promotion = null;
        if (game.isPromotion(from, to)) {
            promotion = askPromotionPiece(game.sideToMove());
            checkClock(); // it ran on while the dialog was open
            if (promotion == null || lostOnTime()) {
                refresh();
                return;
            }
        }
        boolean wasCapture = game.isCapture(from, to);
        retryStockfishForPlayer();
        searchFlow.recordMoveQualityBaseline();
        if (!game.applyMove(from, to, promotion)) {
            refresh();
            return;
        }
        boardCanvas.setLastMove(from, to);
        playMoveSound(wasCapture);
        scrollMoveHistoryToEnd = true;
        refresh();
        syncPegasusPosition();
        maybeStartEngineMove();
    }

    /** Check sound takes priority over move/capture, matching common chess-app UX. */
    private void playMoveSound(boolean wasCapture) {
        // A connected board with a speaker (Chessnut) answers for the move itself - and stays
        // silent for an ordinary move.
        // Puzzles leave the board alone, its speaker included.
        if (pegasusBridge != null
                && mode != Mode.PUZZLE
                && pegasusBridge.playMoveSound(wasCapture, game.isCheck(), game.isCheckmate())) {
            return;
        }
        if (game.isCheck()) {
            soundPlayer.playCheck();
        } else if (wasCapture) {
            soundPlayer.playCapture();
        } else {
            soundPlayer.playMove();
        }
    }

    /**
     * Promotion picker shown as the four promotion pieces' own board artwork
     * (queen/rook/bishop/knight, in that order) in the color of the promoting side, rather than a
     * plain text list - ported from the Android app's {@code
     * MainActivity.showPromotionPickerDialog}.
     */
    private Piece askPromotionPiece(Side side) {
        boolean white = side == Side.WHITE;
        String colorPrefix = white ? "w" : "b";
        Piece[] result = new Piece[1];

        Stage dialog = new Stage();
        dialog.initOwner(stage);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(Messages.get("promotion_title"));
        dialog.setResizable(false);

        HBox box =
                new HBox(
                        12,
                        promotionButton(
                                colorPrefix,
                                "q",
                                white ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN,
                                result,
                                dialog),
                        promotionButton(
                                colorPrefix,
                                "r",
                                white ? Piece.WHITE_ROOK : Piece.BLACK_ROOK,
                                result,
                                dialog),
                        promotionButton(
                                colorPrefix,
                                "b",
                                white ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP,
                                result,
                                dialog),
                        promotionButton(
                                colorPrefix,
                                "n",
                                white ? Piece.WHITE_KNIGHT : Piece.BLACK_KNIGHT,
                                result,
                                dialog));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(16));

        Label heading = new Label(Messages.get("promotion_heading"));
        heading.getStyleClass().add("section-label");
        VBox content = new VBox(10, heading, box);
        content.setAlignment(Pos.CENTER);
        content.getStyleClass().add("card");
        content.setPadding(new Insets(16));

        Scene scene = new Scene(content);
        Styles.apply(scene);
        // Esc closes the picker without a piece, as its close button does. Return takes the
        // queen, and a piece's letter - the language's own or the English one - that piece.
        Piece[] choices =
                white
                        ? new Piece[] {
                            Piece.WHITE_QUEEN,
                            Piece.WHITE_ROOK,
                            Piece.WHITE_BISHOP,
                            Piece.WHITE_KNIGHT
                        }
                        : new Piece[] {
                            Piece.BLACK_QUEEN,
                            Piece.BLACK_ROOK,
                            Piece.BLACK_BISHOP,
                            Piece.BLACK_KNIGHT
                        };
        scene.addEventFilter(
                javafx.scene.input.KeyEvent.KEY_PRESSED,
                event -> {
                    if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
                        event.consume();
                        dialog.close();
                        return;
                    }
                    int choice =
                            event.getCode() == javafx.scene.input.KeyCode.ENTER
                                    ? 0
                                    : LocalNotation.promotionChoice(
                                            event.getText(), Messages.get("piece_letters"));
                    if (choice >= 0 && !event.isShortcutDown()) {
                        event.consume();
                        result[0] = choices[choice];
                        dialog.close();
                    }
                });
        dialog.setScene(scene);
        showTracked(dialog);
        return result[0];
    }

    private Button promotionButton(
            String colorPrefix, String typeSuffix, Piece piece, Piece[] result, Stage dialog) {
        ImageView imageView = new ImageView(loadPieceImage(colorPrefix, typeSuffix));
        imageView.setFitWidth(64);
        imageView.setFitHeight(64);
        Button button = new Button();
        button.setGraphic(imageView);
        String name =
                Messages.get(
                        switch (typeSuffix) {
                            case "r" -> "promotion_rook";
                            case "b" -> "promotion_bishop";
                            case "n" -> "promotion_knight";
                            default -> "promotion_queen";
                        });
        button.setAccessibleText(name);
        button.setTooltip(new Tooltip(name));
        button.setOnAction(
                e -> {
                    result[0] = piece;
                    dialog.close();
                });
        return button;
    }

    private static Image loadPieceImage(String colorPrefix, String typeSuffix) {
        return new Image(
                GameController.class.getResourceAsStream(
                        "pieces/piece_" + colorPrefix + typeSuffix + ".png"));
    }

    private void maybeStartEngineMove() {
        if (mode == Mode.ENDGAME && game.sideToMove() != humanSide && game.canRedo()) {
            // A move taken back and played again: the old reply is not waited for, Stockfish
            // answers anew.
            game.discardRedoLine();
        }
        if (!isEngineDueToMove()) {
            return;
        }
        if (mode == Mode.HUMAN_VS_MAIA) {
            if (!maiaReady) {
                return;
            }
            waitingForEngineMove = true;
            boardCanvas.setInteractive(false);
            maiaRatingSlider.setDisable(true);
            updateUndoRedoButtons();
            maiaSearchGeneration = searchFlow.generation();
            maiaRequestStartNanos = System.nanoTime();
            maiaEngine.setPosition(game.startFen(), game.toUciMoveList());
            maiaEngine.go(MaiaOpeningSampling.temperature(game, newGameStarted));
            return;
        }
        if (!engineReady) {
            return;
        }
        waitingForEngineMove = true;
        boardCanvas.setInteractive(false);
        updateUndoRedoButtons();
        searchFlow.startEngineMoveSearch(MOVETIME_MS);
    }

    // ---- Pegasus board -----------------------------------------------------------

    private void onPegasusButtonClicked() {
        if (pegasusBridge.getConnectionState() == ConnectionState.CONNECTED) {
            pegasusBridge.disconnect();
            return;
        }
        detection = null;
        if (pegasusBridge != null && !boardType.isBluetooth()) {
            // The last board was a DGT e-Board on a serial port: the list's Bluetooth scan needs
            // a Bluetooth bridge (only made here, so the permission is asked only now).
            switchBoardType(BoardType.PEGASUS);
        }
        // DGT e-Boards on a serial port (USB, or paired Bluetooth) are listed first; the scan
        // adds the Bluetooth LE boards.
        Map<String, BoardType> serialBoards = new LinkedHashMap<>();
        List<DiscoveredDevice> serialDevices = new ArrayList<>();
        for (DesktopDgtSerialTransport.Candidate c : DesktopDgtSerialTransport.candidates()) {
            serialBoards.put(c.device().getAddress(), c.type());
            serialDevices.add(c.device());
        }
        BoardConnectDialog.show(stage, pegasusBridge, serialDevices)
                .ifPresent(
                        device -> {
                            BoardType serial = serialBoards.get(device.getAddress());
                            if (serial != null) {
                                connectSerialBoard(device, serial);
                            } else {
                                connectWithDetection(device);
                            }
                        });
    }

    /** Connects a DGT e-Board on a serial port: its type is known from the port, no detection. */
    private void connectSerialBoard(DiscoveredDevice device, BoardType type) {
        boardDeviceName = null;
        PhysicalBoardBridge bridge = switchBoardType(type);
        if (bridge != null) {
            bridge.connect(device.getAddress());
        }
    }

    /**
     * Connects to a device picked from the scan list, working out its type on the way: the bridge
     * of the most likely type (advertised name, else the configured type) connects first; if its
     * transport then reports the type's GATT service missing, {@link #onTransportError} switches to
     * the next type and connects again. The type that succeeds is persisted by {@link
     * #switchBoardType}; the stored type only decides which candidate is tried first for a device
     * with an unknown name.
     */
    private void connectWithDetection(DiscoveredDevice device) {
        boardDeviceName = device.getName();
        detection =
                BoardTypeDetection.start(
                        device.getAddress(),
                        device.getName(),
                        device.getAdvertisedServiceUuids(),
                        boardType);
        PhysicalBoardBridge bridge = switchBoardType(detection.current());
        if (bridge != null) {
            bridge.connect(device.getAddress());
        }
    }

    /** The board's name for messages: "Chessnut Air", "DGT Pegasus", ... */
    private String boardLabel() {
        return boardType.displayNameFor(boardDeviceName);
    }

    /**
     * Mirrors the Android app's icon-only Pegasus button: swaps to an "active" style class instead
     * of visible text to carry connect/disconnect state.
     */
    private void updatePegasusButtonState(ConnectionState state) {
        boolean connected = state == ConnectionState.CONNECTED;
        pegasusButton.getStyleClass().removeAll("icon-button-active");
        if (connected) {
            pegasusButton.getStyleClass().add("icon-button-active");
        }
        String name =
                connected
                        ? Messages.get("menu_board_disconnect_format", boardLabel())
                        : Messages.get("menu_board_connect");
        pegasusButton.setTooltip(new Tooltip(name));
        pegasusButton.setAccessibleText(name);
    }

    /**
     * Keeps the Pegasus bridge's own position tracking current whenever {@link #game} changes
     * without it observing the move itself (tap-to-move, undo, PGN import) - see {@link
     * PegasusGameBridge#syncBoardToPosition} for why this is needed.
     */
    private void syncPegasusPosition() {
        if (pegasusBridge != null
                && mode != Mode.PUZZLE
                && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED) {
            pegasusBridge.syncBoardToPosition(game.toFen());
        }
    }

    /**
     * Physical-board promotion: the board can only report that a pawn reached the back rank
     * (occupancy-only, never piece identity), so the choice always comes from here - resolved via
     * {@link PegasusGameBridge#selectPromotion}, reusing the same on-screen picker {@link
     * #askPromotionPiece} shows for a tapped promotion.
     */
    private void showPhysicalPromotionDialog() {
        Piece chosen = askPromotionPiece(game.sideToMove());
        if (chosen != null) {
            pegasusBridge.selectPromotion(toPegasusPieceType(chosen));
        }
    }

    private static de.schliweb.pegasus.core.chess.PieceType toPegasusPieceType(Piece piece) {
        return switch (piece) {
            case WHITE_ROOK, BLACK_ROOK -> de.schliweb.pegasus.core.chess.PieceType.ROOK;
            case WHITE_BISHOP, BLACK_BISHOP -> de.schliweb.pegasus.core.chess.PieceType.BISHOP;
            case WHITE_KNIGHT, BLACK_KNIGHT -> de.schliweb.pegasus.core.chess.PieceType.KNIGHT;
            default -> de.schliweb.pegasus.core.chess.PieceType.QUEEN;
        };
    }

    /**
     * Physical occupancy matches several legal moves at once (structurally near-unreachable in
     * practice - see {@link PegasusGameBridge.Listener#onAmbiguousMove}), resolved via {@link
     * PegasusGameBridge#selectCandidate}.
     */
    private void showAmbiguousMoveDialog(List<String> candidateUcis) {
        ChoiceDialog<String> dialog = new ChoiceDialog<>(candidateUcis.get(0), candidateUcis);
        dialog.initOwner(stage);
        dialog.setTitle(Messages.get("pegasus_ambiguous_title"));
        dialog.setHeaderText(null);
        dialog.setContentText(Messages.get("pegasus_ambiguous_title"));
        Styles.apply(dialog.getDialogPane());
        showTracked(dialog).ifPresent(pegasusBridge::selectCandidate);
    }

    // ---- PegasusGameBridge.Listener / ChessnutGameBridge.Listener --------

    @Override
    public void onConnectionStateChanged(ConnectionState state) {
        if (state != ConnectionState.CONNECTED) {
            batteryCritical = false; // the next connection reports afresh
        }
        // A word when the board comes or goes, beyond the button's colour; a connection that never
        // came about has its error message instead.
        if (state == ConnectionState.CONNECTED) {
            boardWasConnected = true;
            showToast(Messages.get("board_connected_format", boardLabel()));
        } else if (state == ConnectionState.DISCONNECTED && boardWasConnected) {
            boardWasConnected = false;
            showToast(Messages.get("board_disconnected_format", boardLabel()));
        }
        updatePegasusButtonState(state);
        updatePegasusMismatchLabel();
        if (state == ConnectionState.CONNECTED) {
            detection = null; // the type that connected is the right one
            // The bridge only replays moves it actually observed (physical moves,
            // guided engine moves); on-screen play while the board was disconnected
            // leaves its own position stale. Push the authoritative position on
            // every (re)connect so the board can resume physical play correctly -
            // see PegasusGameBridge#syncBoardToPosition.
            if (mode != Mode.PUZZLE) {
                pegasusBridge.syncBoardToPosition(game.toFen());
            }
            // A finished line stays as it is: advancing it would show its result again.
            if (mode == Mode.TRAINING && trainingSession != null && !trainingSession.isComplete()) {
                maybeAdvanceTraining();
            }
        }
    }

    @Override
    public void onPhysicalMoveConfirmed(String uci) {
        if (mode == Mode.PUZZLE) {
            return; // puzzles do not use the board yet
        }
        if (mode == Mode.TRAINING) {
            onTrainingMoveConfirmedByDetection(uci);
            return;
        }
        if (searchFlow.isPostGameAnalysisRunning()) {
            // Not now: the analysis goes through the game as it is. The board shows the move as
            // one to take back.
            syncPegasusPosition();
            return;
        }
        checkClock();
        if (lostOnTime()) {
            syncPegasusPosition(); // too late: the time ran out
            refresh();
            return;
        }
        if (endgameResult().isOver()) {
            syncPegasusPosition(); // the endgame is decided: the move is put back
            refresh();
            return;
        }
        if (isPairedEngineMode() && game.sideToMove() != humanSide && game.canRedo()) {
            // An earlier position with the engine to move (see jumpToPly): its move is not the
            // player's to choose. The reply it played then, made on the board, leads on in the
            // line; anything else is put back.
            if (uci.equals(game.redoMoveUci())) {
                // The board already stands on the position after the move: nothing to sync.
                boolean wasCapture = game.isCapture(UciMoves.from(uci), UciMoves.to(uci));
                game.redoMove();
                boardCanvas.setLastMove(UciMoves.from(uci), UciMoves.to(uci));
                playMoveSound(wasCapture);
                refresh();
            } else {
                syncPegasusPosition();
            }
            return;
        }
        if (!applyUciToGame(uci)) {
            refresh();
            return;
        }
        refresh();
        maybeStartEngineMove();
    }

    @Override
    public void onBoardMismatch(boolean mismatched) {
        updatePegasusMismatchLabel();
        if (mismatched) {
            // The board shows the squares via LEDs, the sidebar shows the banner; any automatic
            // move due meanwhile is held back (see pegasusBlocksAutoMoves) until resolved.
            return;
        }
        if (heldEngineMoveUci != null && isPairedEngineMode()) {
            String uci = heldEngineMoveUci;
            heldEngineMoveUci = null;
            applyEngineReply(uci);
            return;
        }
        if (mode == Mode.TRAINING) {
            trainingFlow.onBoardInSync();
        }
    }

    /**
     * Whether an automatic move (engine reply, book move) must currently be held back: the Pegasus
     * board is connected but not in sync with the game, so it could not be guided and the player
     * would be left with a screen that ran ahead of the board.
     */
    private boolean pegasusBlocksAutoMoves() {
        return pegasusBridge != null
                && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED
                && !pegasusBridge.isBoardInSync();
    }

    /**
     * Applies an engine reply to the game and guides it on the physical board - or, while the board
     * is out of sync, holds it back in {@link #heldEngineMoveUci} until {@link #onBoardMismatch}
     * reports the board restored.
     */
    private void applyEngineReply(String uci) {
        checkClock();
        if (lostOnTime()) {
            refresh(); // too late: a side ran out of time meanwhile
            return;
        }
        if (pegasusBlocksAutoMoves()) {
            LOG.log(Level.INFO, "holding engine move {0}: physical board not in sync", uci);
            heldEngineMoveUci = uci;
            refresh();
            return;
        }
        boolean connected =
                pegasusBridge != null
                        && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED;
        if (!connected) {
            applyUciToGame(uci);
            refresh();
            return;
        }
        Square to = UciMoves.to(uci);
        boolean wasCapture = game.isCapture(UciMoves.from(uci), to);
        applyUciToGame(uci, false); // sound follows on physical confirmation
        pegasusBridge.guideEngineMove(uci);
        if (pegasusBridge.isGuideActive()) {
            engineMoveSoundPending = true;
            engineMoveWasCapture = wasCapture;
        } else {
            playMoveSound(wasCapture); // nothing to wait for
        }
        refresh();
    }

    /** Sidebar banner while the physical board disagrees with the position on screen. */
    private void updatePegasusMismatchLabel() {
        if (pegasusBridge != null) {
            // Puzzles and practice do not use the board: it rests, lights dark; back in a game it
            // is checked against the position again.
            pegasusBridge.setResting(mode == Mode.PUZZLE);
        }
        if (mode == Mode.PUZZLE) {
            // Puzzles do not use the board yet, so it differing from the screen means nothing;
            // a connected board is told so instead.
            boardCanvas.setMismatchSquares(List.of());
            boolean connected =
                    pegasusBridge != null
                            && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED;
            if (connected) {
                pegasusMismatchLabel.setText(Messages.get("board_resting_puzzles"));
            }
            pegasusMismatchLabel.setVisible(connected);
            return;
        }
        boolean mismatched =
                pegasusBridge != null
                        && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED
                        && pegasusBridge.isBoardMismatched();
        if (!mismatched) {
            boardCanvas.setMismatchSquares(List.of());
            int pendingCapture =
                    pegasusBridge != null
                                    && pegasusBridge.getConnectionState()
                                            == ConnectionState.CONNECTED
                            ? pegasusBridge.pendingCaptureSquare()
                            : -1;
            int liftedPiece =
                    pegasusBridge != null
                                    && pegasusBridge.getConnectionState()
                                            == ConnectionState.CONNECTED
                            ? pegasusBridge.liftedPieceSquare()
                            : -1;
            if (pendingCapture >= 0) {
                pegasusMismatchLabel.setText(
                        Messages.get(
                                "board_pending_capture_hint_format",
                                BoardState.squareName(pendingCapture)));
                pegasusMismatchLabel.setVisible(true);
            } else if (liftedPiece >= 0) {
                pegasusMismatchLabel.setText(liftedPieceHint(liftedPiece));
                pegasusMismatchLabel.setVisible(true);
            } else if (batteryCritical
                    && pegasusBridge != null
                    && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED) {
                pegasusMismatchLabel.setText(
                        Messages.get("pegasus_battery_critical_format", lastBatteryPercent));
                pegasusMismatchLabel.setVisible(true);
            } else {
                pegasusMismatchLabel.setVisible(false);
            }
            return;
        }
        List<Square> squares = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int index : pegasusBridge.mismatchSquares()) {
            String name = BoardState.squareName(index);
            names.add(name);
            squares.add(Square.fromValue(name.toUpperCase(Locale.ROOT)));
        }
        boardCanvas.setMismatchSquares(squares);
        boolean autoMoveHeld =
                heldEngineMoveUci != null
                        || (mode == Mode.TRAINING && trainingFlow.isAutoMoveHeld());
        int promotionSquare = pegasusBridge.promotionSquareAwaitingPiece();
        String text =
                promotionSquare >= 0
                        ? Messages.get(
                                "board_promotion_piece_needed_format",
                                BoardState.squareName(promotionSquare))
                        : Messages.get(
                                // A DGT e-Board has no lights: the squares are marked on screen.
                                boardType.isDgtSerial()
                                        ? "board_mismatch_on_screen"
                                        : "pegasus_board_mismatch");
        if (!names.isEmpty() && promotionSquare < 0) {
            text +=
                    "\n"
                            + Messages.get(
                                    "pegasus_mismatch_squares_format", String.join(", ", names));
        }
        if (autoMoveHeld) {
            text += "\n" + Messages.get("pegasus_auto_move_held");
        }
        if (canLoadPositionFromBoard()) {
            text += "\n" + Messages.get("board_load_position_hint");
        }
        pegasusMismatchLabel.setText(text);
        pegasusMismatchLabel.setVisible(true);
    }

    /**
     * Taking the board's position over is offered while a piece-identifying board (Chessnut) is
     * connected and disagrees with the screen, outside the opening trainer.
     */
    private boolean canLoadPositionFromBoard() {
        return pegasusBridge != null
                && pegasusBridge.canLoadPhysicalPosition()
                && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED
                && mode != Mode.TRAINING
                && mode != Mode.PUZZLE
                && mode != Mode.ENDGAME;
    }

    /** Click on the mismatch banner: ask who is to move, then load the board's position. */
    private void onMismatchLabelClicked() {
        if (!canLoadPositionFromBoard()) {
            return;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("dialog_load_position_title"));
        alert.setHeaderText(null);
        alert.setContentText(Messages.get("dialog_load_position_side"));
        ButtonType white = new ButtonType(Messages.get("color_white"), ButtonBar.ButtonData.YES);
        ButtonType black = new ButtonType(Messages.get("color_black"), ButtonBar.ButtonData.NO);
        alert.getButtonTypes().setAll(white, black, ButtonType.CANCEL);
        Styles.apply(alert.getDialogPane());
        showTracked(alert)
                .ifPresent(
                        choice -> {
                            if (choice == white) {
                                loadPositionFromBoard(true);
                            } else if (choice == black) {
                                loadPositionFromBoard(false);
                            }
                        });
    }

    /**
     * Replaces the game with whatever stands on the board, keeping mode, opponent and colours; the
     * opponent moves right away if it is its turn.
     */
    private void loadPositionFromBoard(boolean whiteToMove) {
        String fen;
        try {
            fen = pegasusBridge.physicalPositionFen(whiteToMove);
        } catch (InvalidPositionException e) {
            String key =
                    switch (e.reason()) {
                        case KINGS -> "board_position_invalid_kings";
                        case PAWN_ON_BACK_RANK -> "board_position_invalid_pawns";
                        case OPPONENT_IN_CHECK -> "board_position_invalid_check";
                        default -> "board_position_invalid";
                    };
            showError(Messages.get(key));
            return;
        }
        // Beyond what the board checks: more pieces than a game can bring about, or a check no
        // move can give (see ChessGame#isPlayable), as in the Android app.
        if (!ChessGame.isPlayable(fen)) {
            showError(Messages.get("board_position_invalid"));
            return;
        }
        searchFlow.abandonPendingSearches();
        game.loadFen(fen);
        newGameStarted = false;
        gameClock = null;
        gameOverAlertShownFor = null;
        boardCanvas.setLastMove(null, null);
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
        if (engineReady) {
            engine.newGame();
            engine.setStrength((int) strengthSlider.getValue());
        }
        scrollMoveHistoryToEnd = true;
        refresh();
        syncPegasusPosition();
        maybeStartEngineMove();
    }

    @Override
    public void onPromotionRequired() {
        if (mode == Mode.PUZZLE) {
            return; // puzzles do not use the board yet
        }
        showPhysicalPromotionDialog();
    }

    @Override
    public void onAmbiguousMove(List<String> candidateUcis) {
        if (mode == Mode.PUZZLE) {
            return;
        }
        showAmbiguousMoveDialog(candidateUcis);
    }

    @Override
    public void onGuideDeviation(boolean deviating) {
        updatePegasusMismatchLabel();
    }

    @Override
    public void onEngineMoveGuidanceComplete() {
        if (mode == Mode.PUZZLE) {
            return;
        }
        if (mode == Mode.TRAINING && trainingFlow.onGuidanceComplete()) {
            return;
        }
        // GameController's own state was already updated when the engine move
        // was applied (applyEngineReply); its clock and its deferred sound are left.
        checkClockMoveMade(); // now the player's time runs
        showClock();
        if (lostOnTime()) {
            refresh();
        }
        if (engineMoveSoundPending) {
            engineMoveSoundPending = false;
            playMoveSound(engineMoveWasCapture);
        }
    }

    @Override
    public void onTransportError(TransportError error, String detail) {
        LOG.log(Level.WARNING, "Board transport error {0}: {1}", new Object[] {error, detail});
        if (detection != null && BoardTypeDetection.isWrongProfileError(error)) {
            BoardType next = detection.next();
            if (next != null) {
                // Not this type: switchBoardType shuts the old bridge down (which also stops
                // its automatic reconnect attempts), the next candidate connects.
                LOG.log(Level.INFO, "Not a {0}, trying {1}", new Object[] {boardType, next});
                PhysicalBoardBridge bridge = switchBoardType(next);
                if (bridge != null) {
                    bridge.connect(detection.address());
                    return;
                }
            }
            // No supported board answered; leave the user's configured type in place.
            BoardType configured = detection.configured();
            detection = null;
            switchBoardType(configured);
        }
        showError(BoardConnectDialog.errorText(error));
    }

    /**
     * Shared by both listener interfaces. The reading on connect and a battery turning low are
     * worth a toast; a board about to shut itself down stays in the board line (see {@link
     * #updatePegasusMismatchLabel}) until the connection ends.
     */
    @Override
    public void onBatteryStatus(int percent, BatteryLevel level) {
        LOG.log(Level.INFO, "Board battery: {0}% ({1})", new Object[] {percent, level});
        lastBatteryPercent = percent;
        batteryCritical = level == BatteryLevel.CRITICAL;
        if (batteryCritical) {
            updatePegasusMismatchLabel();
            return;
        }
        showToast(
                level == BatteryLevel.LOW
                        ? Messages.get("board_battery_low_format", boardLabel(), percent)
                        : Messages.get("board_battery_format", boardLabel(), percent));
    }

    /** What to say about a piece held in the air for a while: whose it is and where it may go. */
    private String liftedPieceHint(int square) {
        String name = BoardState.squareName(square);
        if (pegasusBridge.liftedPieceBelongsToOpponent()) {
            return Messages.get("board_lifted_opponent_piece_format", name);
        }
        List<Integer> destinations = pegasusBridge.liftedPieceDestinations();
        if (destinations.isEmpty()) {
            return Messages.get("board_lifted_piece_no_moves_format", name);
        }
        List<String> names = new ArrayList<>();
        for (int to : destinations) {
            names.add(BoardState.squareName(to));
        }
        return Messages.get("board_lifted_piece_moves_format", name, String.join(", ", names));
    }

    /** Pegasus only: the board sat in a state worth a hint, or left it. */
    @Override
    public void onBoardHint() {
        updatePegasusMismatchLabel();
    }

    /**
     * Chessnut only: the board's NEW GAME button restarts whatever was last played - the same
     * training line once more, or a fresh game against the same opponent (Stockfish or Maia) with
     * the same colours - so a rematch never needs the mouse. Changing the setup stays with the "New
     * Game" menu. An open modal dialog (game over, training complete, game setup, promotion, ...)
     * is closed first so it cannot act on the game it was shown for; its showAndWait then returns
     * empty (or, for the promotion prompt, no piece).
     */
    @Override
    public void onNewGameButton() {
        // A game still being played takes two presses in quick succession (see
        // NewGamePressGate), so a bumped button does not throw it away.
        if (newGameGate.onPress(isGameInProgress()) == NewGamePressGate.Decision.ARMED) {
            if (pegasusBridge != null) {
                pegasusBridge.playNewGameArmedSound();
            }
            showToast(Messages.get("board_new_game_confirm"));
            return;
        }
        if (closeCurrentModal != null) {
            closeCurrentModal.run();
        }
        if (mode == Mode.ENDGAME) {
            retryEndgame(); // the same position once more, as "Try again" on the screen
            return;
        }
        restartLastActivity();
    }

    /** Moves were played and nothing has ended yet: neither the game nor a training line. */
    private boolean isGameInProgress() {
        if (puzzleSession.isPractising()) {
            return true; // leaving practice drops the game it came from: always two presses
        }
        if (game.moveCount() == 0 || isGameOver()) {
            return false;
        }
        if (mode == Mode.TRAINING) {
            TrainingSession session = trainingFlow.session();
            return session != null && !session.isComplete();
        }
        if (mode == Mode.PUZZLE) {
            return puzzleFlow.isActive() && puzzleFlow.state() != PuzzleFlow.State.COMPLETE;
        }
        return true;
    }

    /**
     * Same recipe as the training-complete dialog's "Repeat", generalised to every mode: restarts
     * {@link #lastSetup} rather than the live {@link #mode}, so it also works right after launch
     * (when nothing has been started explicitly yet) and after a PGN import.
     */
    private void restartLastActivity() {
        applyGameSetup(lastSetup);
    }

    /**
     * Runs a modal dialog, remembering how to close it in {@link #closeCurrentModal} for as long as
     * it blocks so {@link #onNewGameButton} can dismiss it from the board. Every modal in this
     * controller goes through here (or the {@link Stage} overload) for that reason.
     */
    private <T> Optional<T> showTracked(Dialog<T> dialog) {
        cancelNextPuzzleTimer(); // no puzzle may replace the game behind a dialog
        Runnable previous = closeCurrentModal;
        closeCurrentModal = dialog::close;
        try {
            return dialog.showAndWait();
        } finally {
            closeCurrentModal = previous;
        }
    }

    /** {@link #showTracked(Dialog)} for a hand-built modal {@link Stage} (the promotion prompt). */
    private void showTracked(Stage modal) {
        cancelNextPuzzleTimer();
        Runnable previous = closeCurrentModal;
        closeCurrentModal = modal::close;
        try {
            modal.showAndWait();
        } finally {
            closeCurrentModal = previous;
        }
    }

    /**
     * Self-dismissing, non-blocking notification anchored to the bottom of the window - the desktop
     * equivalent of the Android app's {@code Toast.makeText(...).show()} (used there for this same
     * battery report, plus connect/disconnect). A plain {@link Alert} would work too but blocks the
     * game (modal {@code showAndWait()}), which a routine "battery: 42%" report doesn't warrant.
     */
    private void showToast(String message) {
        Label label = new Label(message);
        label.setStyle(
                "-fx-background-color: rgba(33,33,33,0.92); -fx-text-fill: white; "
                        + "-fx-padding: 8 16 8 16; -fx-background-radius: 6; -fx-font-size: 12px;");
        Popup popup = new Popup();
        popup.setAutoFix(true);
        popup.getContent().add(label);
        double width = label.prefWidth(-1);
        double height = label.prefHeight(width);
        double x = stage.getX() + (stage.getWidth() - width) / 2;
        double y = stage.getY() + stage.getHeight() - height - 48;
        popup.show(stage, x, y);
        PauseTransition pause = new PauseTransition(Duration.seconds(3.5));
        pause.setOnFinished(e -> popup.hide());
        pause.play();
    }

    private void showHint(String bestMoveUci) {
        // A Chess960 castle shows the king's castling square, not the rook it is written onto.
        String uci = game.playerUci(bestMoveUci);
        Square from = UciMoves.from(uci);
        Square to = UciMoves.to(uci);
        boardCanvas.setTrainingHint(from, to);
    }

    /**
     * Shows the 2nd/3rd-best candidates collected in {@link EngineSearchFlow#hintCandidates} during
     * the hint search that just finished, in the move list's notation next to the board-highlighted
     * best move (rank 1) - hidden if the engine didn't report that many distinct lines (e.g. very
     * few legal moves).
     */
    private void showHintAlternatives() {
        List<String> alternatives = new ArrayList<>();
        MultiPvCandidates candidates = searchFlow.hintCandidates();
        for (int rank = 1; rank < candidates.lines(); rank++) {
            if (candidates.move(rank) == null || candidates.move(0) == null) {
                continue;
            }
            // "Also good" only for a move that is not even an inaccuracy next to the best one.
            if (MoveQuality.of(
                            MoveQuality.clampEval(candidates.cp(0))
                                    - MoveQuality.clampEval(candidates.cp(rank)))
                    != null) {
                continue;
            }
            String san = sanOf(candidates.move(rank));
            if (!evaluationEnabled) {
                // Scores only for a player who wants to see the evaluation.
                alternatives.add(san);
                continue;
            }
            alternatives.add(
                    Messages.get(
                            "hint_alternative_format",
                            san,
                            LocalNotation.whiteScore(
                                    candidates.cp(rank), game.sideToMove() == Side.WHITE)));
        }
        hintAlternativesNote =
                alternatives.isEmpty()
                        ? null
                        : Messages.get("hint_alternatives_label", String.join(", ", alternatives));
        updateNoteLabel();
    }

    /**
     * The move {@code uci} of the position on the board in the notation of the move list, with the
     * language's piece letters; from-to squares if it cannot be written so.
     */
    private String sanOf(String uci) {
        ChessGame scratch = new ChessGame();
        try {
            scratch.loadFen(game.toFen(), game.isChess960());
        } catch (IllegalArgumentException e) {
            return UciMoves.squares(game.playerUci(uci));
        }
        if (!scratch.applyUciMove(uci)) {
            return UciMoves.squares(game.playerUci(uci));
        }
        String san = scratch.toSan().trim();
        return LocalNotation.san(san.substring(san.lastIndexOf(' ') + 1));
    }

    private void updateHintButtonState() {
        // No engine hint in an endgame: it would be the solution.
        boolean hintOffered = mode != Mode.TRAINING && mode != Mode.ENDGAME;
        hintButton.setVisible(hintOffered);
        hintButton.setManaged(hintOffered);
        if (mode == Mode.PUZZLE) {
            // The puzzle's own line, not Stockfish: no engine needed.
            hintButton.setDisable(!puzzleFlow.isHumanTurn() || puzzleHintSquare != null);
            return;
        }
        hintButton.setDisable(
                !engineReady
                        || searchFlow.isWaitingForHint()
                        || searchFlow.isPostGameAnalysisRunning()
                        || !isBoardInteractiveNow());
    }

    private static String moveQualityLabelKey(MoveQuality quality) {
        switch (quality) {
            case BLUNDER:
                return "move_quality_blunder";
            case MISTAKE:
                return "move_quality_mistake";
            default:
                return "move_quality_inaccuracy";
        }
    }

    @Override
    public void onMoveQuality(MoveQuality quality, int cpLoss) {
        if (quality == null) {
            clearMoveQualityNote();
            return;
        }
        String cpLossText = LocalNotation.signedPawns(-cpLoss / 100.0);
        moveQualityNote =
                Messages.get(
                        "move_quality_format",
                        Messages.get(moveQualityLabelKey(quality)),
                        cpLossText);
        updateInfoLabel();
    }

    /**
     * Enabled state of the overflow menu's items, computed as the menu opens so it always reflects
     * the current game: export and analysis need at least one move, analysis also needs the engine,
     * is not for training drills and must not already be running.
     */
    private void updateOverflowMenuState() {
        // The whole known line counts, also while an earlier position of it is on the board.
        boolean hasMoves = game.totalPlyCount() > 0;
        // In puzzle mode the game is the puzzle's position (or a practised mistake's), not one to
        // pass on.
        // Nor is an endgame's: a position to practise, with moves taken back in it.
        exportItem.setDisable(!hasMoves || mode == Mode.PUZZLE || mode == Mode.ENDGAME);
        analyzeGameItem.setDisable(
                searchFlow.isPostGameAnalysisRunning()
                        || !engineReady
                        || isDrillMode()
                        || !hasMoves);
    }

    private void updateNoteLabel() {
        String text;
        boolean analysing = searchFlow.isPostGameAnalysisRunning();
        if (analysing) {
            text =
                    Messages.get(
                                    "action_analyzing_format",
                                    searchFlow.postGamePositionsDone(),
                                    searchFlow.postGamePositionsTotal())
                            + " · "
                            + Messages.get("analysis_click_to_cancel");
        } else {
            MistakeInsight insight = insightToShow();
            text = insight != null ? insightText(insight) : hintAlternativesNote;
        }
        noteLabel.setText(text == null ? "" : text);
        noteLabel.setVisible(text != null);
        noteLabel.setCursor(analysing ? javafx.scene.Cursor.HAND : null);
        noteLabel.setFocusTraversable(analysing);
        noteLabel.setAccessibleRole(
                analysing ? javafx.scene.AccessibleRole.BUTTON : javafx.scene.AccessibleRole.TEXT);
        if (!analysing && noteLabel.isFocused()) {
            boardCanvas.requestFocus();
        }
        updateUndoRedoButtons();
    }

    /**
     * Starts "Analyze game". While it runs the board takes no move and Undo, Redo, the move list
     * and the arrow keys wait, since each of them would change the game under the analysis; the
     * note under the buttons shows the progress and cancels it on a click.
     */
    private void startGameAnalysis() {
        stockfishRestartedByItself = false; // the player asked for it, see onStockfishFailed
        // Only the mistakes that can be practised afterwards are searched for several lines.
        searchFlow.startPostGameAnalysis(practiceSides());
        askMaiaAboutTheGame();
        // The board learns here that the analysis locks it.
        refresh();
    }

    /** What players of {@code rating} would have played in each position of {@code uciMoves}. */
    private record HumanMoves(
            List<String> uciMoves, int rating, List<java.util.Map<String, Float>> probabilities) {}

    /** The rating mistakes are judged for where the app knows none: it never asks for one. */
    private static final int ASSUMED_RATING = 1500;

    /** Maia's answer about the game under analysis; null until it is there, or without Maia. */
    private HumanMoves humanMoves;

    /** Only there for that question: a game's own engine keeps its position and its rating. */
    private MaiaEngine humanMovesEngine;

    /**
     * Asks Maia, while Stockfish analyses the game, how likely players were to find each move, for
     * the report's word on which mistakes were avoidable. That takes a second, far less than the
     * analysis; should it take longer or fail, the report is simply without it.
     */
    private void askMaiaAboutTheGame() {
        humanMoves = null;
        stopAskingMaia();
        if (!searchFlow.isPostGameAnalysisRunning() || game.isChess960()) {
            return; // in Chess960 its estimates were never checked against real games
        }
        List<String> uciMoves = List.of(game.toFullUciMoveList().split(" "));
        int rating = mode == Mode.HUMAN_VS_MAIA ? currentMaiaRating : ASSUMED_RATING;
        MaiaEngine asked = new MaiaEngine(Platform::runLater);
        humanMovesEngine = asked;
        asked.setElo(rating);
        asked.startWith(NcnnMaiaNetwork::fromResources);
        asked.moveProbabilities(
                game.startFen(),
                uciMoves,
                probabilities -> {
                    if (humanMovesEngine == asked) {
                        humanMovesEngine = null;
                        if (probabilities != null) {
                            humanMoves = new HumanMoves(uciMoves, rating, probabilities);
                        }
                        if (reportUpdate != null) {
                            reportUpdate.run(); // the open report gets Maia's word
                        }
                    }
                    asked.shutdown();
                });
    }

    /** Its answer is no longer wanted: the analysis it was for is over or broken off. */
    private void stopAskingMaia() {
        if (humanMovesEngine != null) {
            humanMovesEngine.shutdown();
            humanMovesEngine = null;
        }
    }

    /**
     * Puts Maia's answer into the analysis report while it is open: the analysis does not wait for
     * Maia, should Stockfish be done first. Null while no report is open.
     */
    private Runnable reportUpdate;

    /** A click on the analysis progress: stops it and lets the game go on where it stands. */
    private void cancelGameAnalysis() {
        if (!searchFlow.isPostGameAnalysisRunning()) {
            return;
        }
        searchFlow.abandonPendingSearches();
        refresh();
        maybeStartEngineMove();
    }

    /** Undo and Redo look disabled whenever a press would do nothing. */
    private void updateUndoRedoButtons() {
        undoButton.setDisable(!canUndoNow());
        redoButton.setDisable(!canRedoNow());
    }

    /**
     * Whether Undo takes something back now. Not while the opponent thinks or the game analysis
     * runs, and not when only the engine's opening move could be taken back: that would leave it to
     * move with nobody to start it.
     */
    private boolean canUndoNow() {
        if (mode == Mode.PUZZLE || waitingForEngineMove || searchFlow.isPostGameAnalysisRunning()) {
            return false;
        }
        if (mode == Mode.TRAINING) {
            return trainingSession != null && game.moveCount() > 0;
        }
        if (game.moveCount() == 0) {
            return false;
        }
        return !(isPairedEngineMode() && game.moveCount() == 1 && game.sideToMove() == humanSide);
    }

    /** Whether Redo brings something back now; see {@link #canUndoNow}. */
    private boolean canRedoNow() {
        if (mode == Mode.PUZZLE || waitingForEngineMove || searchFlow.isPostGameAnalysisRunning()) {
            return false;
        }
        if (mode == Mode.TRAINING) {
            return trainingSession != null
                    && !trainingSession.isComplete()
                    && !trainingFlow.isBookMovePending();
        }
        return game.canRedo();
    }

    private void showPostGameReport(List<String> uciMoves, List<Integer> evals) {
        List<String> sanMoves = PostGameReport.sanMoveList(game.toFullSan());
        // A game that followed one of the trainer's lines: its book moves are not graded.
        OpeningMatch opening =
                !game.isChess960() && game.startsFromStandardPosition()
                        ? OpeningMatch.find(uciMoves)
                        : null;
        int bookPlies = opening == null ? 0 : opening.plies();
        PostGameReport analysis =
                PostGameReport.of(uciMoves, evals, sanMoves, game.startPly(), bookPlies);
        // The history shows what the analysis found: its scores and its grades.
        moveNotes.follow(game.startFen(), game.toFullUciMoveList());
        moveNotes.setAnalysis(game.startPly(), evals, analysis.flaggedMoves());
        updateMoveHistory();
        List<MistakePractice.Mistake> mistakes =
                MistakePractice.find(
                        game.startFen(),
                        game.isChess960(),
                        uciMoves,
                        evals,
                        searchFlow.postGameCandidates(),
                        sanMoves,
                        practiceSides(),
                        bookPlies);
        List<MistakePractice.Mistake> found = mistakes;
        List<List<de.schliweb.moveapiece.analysis.MoveCandidate>> candidates =
                searchFlow.postGameCandidates();
        ReportContent content =
                reportContent(uciMoves, evals, found, candidates, analysis, opening, sanMoves);
        mistakes = content.mistakes();
        // The mistakes to practise, in their order: Maia's answer may still change it.
        java.util.concurrent.atomic.AtomicReference<List<MistakePractice.Mistake>> practice =
                new java.util.concurrent.atomic.AtomicReference<>(mistakes);
        String reportText = content.text();
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("analysis_dialog_title"));
        alert.setHeaderText(null);
        TextArea reportArea = new TextArea(reportText);
        reportArea.setEditable(false);
        reportArea.setWrapText(true);
        // Not focusable from the keyboard: a focused text area keeps Esc to itself, and the
        // report is only to be read.
        reportArea.setFocusTraversable(false);
        reportArea.setPrefSize(420, 320);
        alert.getDialogPane().setContent(reportArea);
        ButtonType practiceType =
                new ButtonType(
                        // At the left edge, as a dialog's extra button, not alone in the middle.
                        Messages.get("action_practice_mistakes"), ButtonBar.ButtonData.LEFT);
        if (!mistakes.isEmpty()) {
            // A hidden CLOSE keeps Esc, the window's close button and the board's NEW GAME button
            // (closeCurrentModal) working: JavaFX only closes a dialog that way when it has a
            // single button or one with the CANCEL_CLOSE role - see the training-complete dialog.
            alert.getButtonTypes().setAll(practiceType, ButtonType.OK, ButtonType.CLOSE);
        }
        Styles.apply(alert.getDialogPane());
        javafx.scene.Node hiddenClose = alert.getDialogPane().lookupButton(ButtonType.CLOSE);
        if (hiddenClose != null) {
            hiddenClose.setVisible(false);
            hiddenClose.setManaged(false);
        }
        // A hidden button is no cancel button for Esc, so Esc closes the report by hand - as it
        // did when OK was its only button.
        alert.getDialogPane()
                .addEventFilter(
                        javafx.scene.input.KeyEvent.KEY_PRESSED,
                        event -> {
                            if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
                                event.consume();
                                alert.setResult(ButtonType.CLOSE);
                                alert.close();
                            }
                        });
        Runnable update =
                () -> {
                    ReportContent now =
                            reportContent(
                                    uciMoves,
                                    evals,
                                    found,
                                    candidates,
                                    analysis,
                                    opening,
                                    sanMoves);
                    practice.set(now.mistakes());
                    reportArea.setText(now.text());
                };
        reportUpdate = update;
        Optional<ButtonType> choice;
        try {
            choice = showTracked(alert);
        } finally {
            if (reportUpdate == update) {
                reportUpdate = null;
            }
        }
        if (choice.isPresent() && choice.get() == practiceType) {
            startMistakePractice(practice.get());
        }
    }

    /** The report's text, and the mistakes to practise in their order. */
    private record ReportContent(String text, List<MistakePractice.Mistake> mistakes) {}

    /** What the report says, with Maia's word on the mistakes if she has answered. */
    private ReportContent reportContent(
            List<String> uciMoves,
            List<Integer> evals,
            List<MistakePractice.Mistake> found,
            List<List<de.schliweb.moveapiece.analysis.MoveCandidate>> candidates,
            PostGameReport analysis,
            OpeningMatch opening,
            List<String> sanMoves) {
        List<MistakePractice.Mistake> mistakes = found;
        if (humanMoves != null && humanMoves.uciMoves().equals(uciMoves)) {
            mistakes =
                    MistakeInsight.judge(
                            mistakes,
                            uciMoves,
                            evals,
                            candidates,
                            humanMoves.probabilities(),
                            humanMoves.rating());
        }
        StringBuilder flaggedMoves = new StringBuilder();
        List<Integer> listedMistakes = new ArrayList<>();
        for (PostGameReport.FlaggedMove move : analysis.flaggedMoves()) {
            if (!practiceSides().contains(move.ply() % 2 == 0 ? Side.WHITE : Side.BLACK)) {
                // Against Stockfish or Maia the list is the player's; the opponent's slips are
                // marked in the move history.
                continue;
            }
            if (flaggedMoves.length() > 0) {
                flaggedMoves.append('\n');
            }
            flaggedMoves.append(
                    Messages.get(
                            "analysis_flagged_move_format",
                            move.plyLabel(),
                            LocalNotation.san(move.san()),
                            Messages.get(moveQualityLabelKey(move.quality())),
                            LocalNotation.signedPawns(move.lossPawns())));
            flaggedMoves.append(verdictText(mistakes, move.ply() - game.startPly()));
            if (move.quality() == MoveQuality.MISTAKE || move.quality() == MoveQuality.BLUNDER) {
                listedMistakes.add(move.ply() - game.startPly());
            }
        }
        int allHard = MistakeInsight.allHard(mistakes, listedMistakes);
        StringBuilder report = new StringBuilder();
        int avoidable = MistakeInsight.avoidable(mistakes);
        if (avoidable > 0) {
            report.append(
                    Messages.count("analysis_avoidable_mistakes", avoidable, humanMoves.rating()));
            report.append("\n\n");
        } else if (allHard > 0) {
            report.append(Messages.count("analysis_hard_mistakes", allHard, humanMoves.rating()));
            report.append("\n\n");
        }
        if (opening != null) {
            report.append(
                    openingDebriefText(
                            OpeningDebrief.of(
                                    opening, analysis, uciMoves, sanMoves, practiceSides())));
            report.append("\n\n");
        }
        report.append(postGameSideSummary("color_white", analysis.white()));
        report.append('\n');
        report.append(postGameSideSummary("color_black", analysis.black()));
        report.append("\n\n");
        report.append(
                flaggedMoves.length() > 0
                        ? Messages.get("analysis_flagged_moves_header") + "\n" + flaggedMoves
                        : Messages.get("analysis_no_flagged_moves"));
        return new ReportContent(report.toString(), mistakes);
    }

    /** What to add to a flagged move: that it was avoidable or hard to see, or nothing. */
    private static String verdictText(List<MistakePractice.Mistake> mistakes, int ply) {
        for (MistakePractice.Mistake mistake : mistakes) {
            MistakeInsight insight = mistake.insight();
            if (mistake.ply() == ply && insight != null && insight.verdict() != null) {
                return " · "
                        + Messages.get(
                                insight.verdict() == MistakeInsight.Verdict.AVOIDABLE
                                        ? "insight_avoidable"
                                        : "insight_hard");
            }
        }
        return "";
    }

    /**
     * The word on the practised mistake once it is completed, null before: it would say how hard to
     * look.
     */
    private MistakeInsight insightToShow() {
        PuzzleSession.Practice<Mode> practice = puzzleSession.practice();
        return practice != null && puzzleFlow.state() == PuzzleFlow.State.COMPLETE
                ? practice.current().insight()
                : null;
    }

    /** How many players would have found a good move in place of a practised mistake. */
    private static String insightText(MistakeInsight insight) {
        int outOfTen = insight.outOfTen();
        if (outOfTen <= 1) {
            return Messages.get("practice_insight_few", insight.rating());
        }
        if (outOfTen == 10) {
            return Messages.get("practice_insight_almost_all", insight.rating());
        }
        return Messages.get(
                insight.atLeast() ? "practice_insight_at_least_format" : "practice_insight_format",
                outOfTen,
                insight.rating());
    }

    /**
     * The report's word on the opening: the line the game followed and its last move, and the first
     * mistake after it or that there was none.
     */
    private static String openingDebriefText(OpeningDebrief debrief) {
        String name = OpeningNames.displayName(debrief.line());
        String text =
                debrief.endsWithTheVariationsOwnMove()
                        ? Messages.get("analysis_opening_only_format", name)
                        : Messages.get(
                                "analysis_opening_format",
                                name,
                                debrief.lastBookLabel(),
                                LocalNotation.san(debrief.lastBookSan()));
        PostGameReport.FlaggedMove mistake = debrief.firstMistake();
        if (mistake != null) {
            return text
                    + "\n"
                    + Messages.get(
                            "analysis_first_mistake_format",
                            mistake.plyLabel(),
                            LocalNotation.san(mistake.san()),
                            LocalNotation.pawns(mistake.lossPawns()),
                            debrief.mistakeMove());
        }
        if (debrief.movesAfterLine() > 0) {
            return text
                    + "\n"
                    + Messages.get("analysis_no_mistake_after_format", debrief.movesAfterLine());
        }
        return text;
    }

    /** Against Stockfish or Maia the player's own mistakes; with two players, both sides'. */
    private java.util.Set<Side> practiceSides() {
        return isPairedEngineMode()
                ? java.util.Set.of(humanSide)
                : java.util.Set.of(Side.WHITE, Side.BLACK);
    }

    private static String postGameSideSummary(String colorKey, PostGameReport.SideSummary side) {
        return Messages.get(
                "analysis_side_summary_format",
                Messages.get(colorKey),
                LocalNotation.pawns(side.averageLossPawns()),
                Messages.count("analysis_inaccuracies", side.count(MoveQuality.INACCURACY)),
                Messages.count("analysis_mistakes", side.count(MoveQuality.MISTAKE)),
                Messages.count("analysis_blunders", side.count(MoveQuality.BLUNDER)));
    }

    /**
     * Starts a dedicated evaluation search when nothing else is already searching the current
     * position. If the engine is about to search for its own reply anyway ({@link
     * #maybeStartEngineMove}), {@link EngineSearchFlow#startEngineMoveSearch} evaluates the
     * position first, so a second, redundant search is skipped.
     */
    private void maybeTriggerAnalysis() {
        boolean visible = !isDrillMode();
        evaluationCheckbox.setVisible(visible);
        evaluationLabel.setVisible(visible);
        if (!evaluationEnabled || isDrillMode() || isGameOver()) {
            evaluationLabel.setText("");
            MoveNotes.Score verdict = MoveNotes.verdict(game);
            if (evaluationEnabled && verdict != null && mode != Mode.PUZZLE) {
                // The last move's score is the finished position's, not the one before it,
                // and the move is graded from it.
                noteScore(verdict);
                searchFlow.gradeFinishingMove();
            }
            return;
        }
        searchFlow.maybeStartAnalysis();
    }

    private void newGame() {
        searchFlow.abandonPendingSearches();
        // lastSetup is what is being started (applyGameSetup remembers it first); a Chess960 setup
        // gets a new starting position for every game, also for a rematch from the board's NEW
        // GAME button.
        if (lastSetup.chess960()) {
            game.resetChess960(Chess960.random(ThreadLocalRandom.current()));
        } else {
            game.reset();
        }
        newGameStarted = true;
        TimeControl control = Settings.getTimeControl();
        gameClock =
                offersClock(mode) && control != null
                        ? new GameClock(control, isPairedEngineMode() ? humanSide : null)
                        : null;
        gameOverAlertShownFor = null; // the same moves may well end this game again
        boardCanvas.setLastMove(null, null);
        if (pegasusBridge != null) {
            pegasusBridge.resetForNewGame(game.startFen());
        }
        refresh();
    }

    /**
     * The single "New Game" entry point - opponent, color, and (for the trainer) opening/hints -
     * mirrors the Android app's one {@code showNewGameDialog} used from both its "New Game" menu
     * action and its training-complete "Pick opening" button. Unlike that dialog, engine strength
     * stays out of it: it's a live sidebar slider on desktop, not a one-time setup choice.
     */
    private void openGameSetupDialog() {
        showTracked(GameSetupDialog.create(stage, lastSetup, Settings.getTimeControl()))
                .ifPresent(this::applyGameSetup);
    }

    /**
     * Starts {@code setup} and remembers it as {@link #lastSetup}, persisted for the next launch.
     */
    private void applyGameSetup(GameSetup setup) {
        applyGameSetup(new GameSetupDialog.Selection(setup, null, Settings.getTimeControl()));
    }

    private void applyGameSetup(GameSetupDialog.Selection selection) {
        GameSetup setup = selection.setup();
        rememberSetup(setup);
        if (setup.opponent() == Opponent.HUMAN
                || setup.opponent() == Opponent.STOCKFISH
                || setup.opponent() == Opponent.MAIA) {
            Settings.setTimeControl(selection.clock());
        }
        retryStockfishForPlayer();
        switch (setup.opponent()) {
            case HUMAN -> startHumanVsHuman();
            case STOCKFISH -> startStockfishGame(setup.side());
            case MAIA -> startMaiaGame(setup.side(), Settings.getMaiaRating());
            case TRAINER ->
                    startTraining(
                            selection.lineToDrill(),
                            setup.side(),
                            setup.hintsEnabled(),
                            setup.opponentDeviates(),
                            selection.drillsExactLine());
            case PUZZLE -> startPuzzles();
            case ENDGAME -> startEndgames();
        }
    }

    private void rememberSetup(GameSetup setup) {
        // A game against another opponent keeps the opening drilled before, for the next drill.
        lastSetup = setup.keepingOpeningOf(lastSetup);
        Settings.setLastGameSetup(lastSetup);
    }

    // ---- Endgame training -------------------------------------------------------------------

    /** How the endgame on the board stands; in progress outside endgame training. */
    private EndgameRun.Result endgameResult() {
        return mode == Mode.ENDGAME && endgameRun != null
                ? endgameRun.result(game, searchFlow.engineMoveScoreCp())
                : EndgameRun.Result.IN_PROGRESS;
    }

    /** How the endgame stood when it was last looked at, see {@link #noteEndgameResult}. */
    private EndgameRun.Result endgameResultNoted = EndgameRun.Result.IN_PROGRESS;

    /**
     * Ticks the endgame once its goal is reached: when the verdict changes, not for as long as the
     * finished endgame stays on the board, so that a progress reset meanwhile is not undone.
     */
    private void noteEndgameResult() {
        EndgameRun.Result result = endgameResult();
        if (result == endgameResultNoted) {
            return;
        }
        endgameResultNoted = result;
        if (result.isAchieved() && endgameProgress.add(endgameRun.endgame())) {
            Settings.setEndgameProgress(endgameProgress);
        }
    }

    private EndgameRun newEndgameRun() {
        return new EndgameRun(endgameChoice, endgameChoice.randomFen(ThreadLocalRandom.current()));
    }

    /**
     * Endgame training from the New Game dialog or the last setup: coming from another mode it
     * takes up the endgame that was on the board when it was left, if that is still the chosen one;
     * otherwise, and asked for from within endgame training, it puts up a new position.
     */
    private void startEndgames() {
        Settings.SavedEndgame kept = mode == Mode.ENDGAME ? null : Settings.getSavedEndgame();
        leaveForEndgame();
        if (kept == null
                || kept.endgame() != endgameChoice
                || !setUpEndgame(kept, kept.game().startFen().contains(" b "))) {
            setUpEndgame(newEndgameRun(), null, false);
        }
        showEndgame();
    }

    /** A new position of the chosen endgame. */
    private void startEndgame() {
        leaveForEndgame();
        setUpEndgame(newEndgameRun(), null, false);
        showEndgame();
    }

    /** The same position once more. */
    private void retryEndgame() {
        if (mode != Mode.ENDGAME || endgameRun == null) {
            return;
        }
        leaveForEndgame();
        setUpEndgame(endgameRun, null, false);
        showEndgame();
    }

    /** The first endgame after this one that is not mastered yet. */
    private void nextEndgame() {
        Endgame next = Endgame.next(endgameChoice, endgameProgress.mastered());
        if (next == endgameChoice) {
            startEndgame(); // the only one not mastered yet is this one: a new position of it
        } else {
            chooseEndgame(next);
        }
    }

    /** Another endgame is to be trained: a new position of it, if endgames are on the board. */
    private void chooseEndgame(Endgame endgame) {
        if (endgame == endgameChoice) {
            return;
        }
        endgameChoice = endgame;
        Settings.setLastEndgame(endgame);
        if (mode == Mode.ENDGAME) {
            startEndgame();
        }
    }

    /** Forgets which endgames were done; the endgame on the board goes on. */
    private void resetEndgameProgress() {
        endgameProgress = new EndgameProgress();
        Settings.setEndgameProgress(endgameProgress);
        refresh();
    }

    /** What has to stop before an endgame's position goes on the board. */
    private void leaveForEndgame() {
        retryStockfishForPlayer();
        searchFlow.abandonPendingSearches();
        trainingSession = null;
        trainingFlow.stop();
        stopPuzzles();
    }

    /** {@link #setUpEndgame(EndgameRun, ChessGame.Snapshot, boolean)} for an endgame kept. */
    private boolean setUpEndgame(Settings.SavedEndgame kept, boolean flipped) {
        EndgameRun run;
        try {
            run = new EndgameRun(kept.endgame(), kept.game().startFen());
        } catch (IllegalArgumentException e) {
            return false;
        }
        return setUpEndgame(run, kept.game(), flipped);
    }

    /**
     * Makes {@code run} the endgame on the board, from its start or as far as {@code played} went
     * (null for the start); the screen is not brought up to date here. False if {@code played}
     * cannot be read: the caller then has to put up another run, the game is no longer what it was.
     *
     * @param flipped with {@code played}: whether the board was turned
     */
    private boolean setUpEndgame(EndgameRun run, ChessGame.Snapshot played, boolean flipped) {
        if (played == null) {
            game.loadFen(run.startFen());
        } else if (!game.restore(played)) {
            return false;
        }
        mode = Mode.ENDGAME;
        endgameRun = run;
        endgameChoice = run.endgame();
        // An endgame taken up finished was ticked when it was finished.
        endgameResultNoted = run.result(game);
        humanSide = run.trainee();
        boardFlipped = played == null ? humanSide == Side.BLACK : flipped;
        boardCanvas.setFlipped(boardFlipped);
        String lastMove = game.lastMoveUci();
        if (lastMove != null) {
            boardCanvas.setLastMove(UciMoves.from(lastMove), UciMoves.to(lastMove));
        } else {
            boardCanvas.setLastMove(null, null);
        }
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
        newGameStarted = false;
        gameClock = null;
        gameOverAlertShownFor = null;
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        scrollMoveHistoryToEnd = true;
        return true;
    }

    /**
     * After {@link #setUpEndgame}: the engine and the board learn the position, Stockfish moves.
     */
    private void showEndgame() {
        if (engineReady) {
            engine.newGame();
        }
        if (pegasusBridge != null) {
            pegasusBridge.resetForNewGame(game.startFen());
        }
        refresh();
        syncPegasusPosition();
        maybeStartEngineMove();
    }

    /** What is to be done in the endgame on the board, or how it went. */
    private String endgameStatusText() {
        return switch (endgameResult()) {
            case IN_PROGRESS ->
                    switch (endgameRun.endgame().goal()) {
                        case MATE -> Messages.get("status_endgame_goal_mate");
                        case WIN -> Messages.get("status_endgame_goal_win");
                        case HOLD ->
                                switch (endgameRun.movesLeftToHold(game)) {
                                    // The moves are made, the verdict waits for the reply - or
                                    // the opponent is winning and it goes on.
                                    case 0 -> Messages.get("status_endgame_goal_hold");
                                    case 1 -> Messages.get("status_endgame_goal_hold_one");
                                    default ->
                                            Messages.get(
                                                    "status_endgame_goal_hold_format",
                                                    endgameRun.movesLeftToHold(game));
                                };
                    };
            case ACHIEVED_MATE -> Messages.get("status_endgame_done_mate");
            case ACHIEVED_BARE_KING -> Messages.get("status_endgame_done_bare_king");
            case ACHIEVED_DRAW -> Messages.get("status_endgame_done_draw");
            case ACHIEVED_HELD ->
                    Messages.get("status_endgame_done_held_format", Endgame.HOLD_MOVES);
            case MISSED_DRAW -> Messages.get("status_endgame_missed_draw");
            case MISSED_MATED -> Messages.get("status_endgame_missed_mated");
            case MISSED_BARE_KING -> Messages.get("status_endgame_missed_bare_king");
        };
    }

    static String endgameName(Endgame endgame) {
        return Messages.get("endgame_" + endgame.key().replace('-', '_'));
    }

    /** An endgame in the choice: its name, ticked once it was done. */
    private final class EndgameCell extends ListCell<Endgame> {
        @Override
        protected void updateItem(Endgame endgame, boolean empty) {
            super.updateItem(endgame, empty);
            if (empty || endgame == null) {
                setText(null);
                return;
            }
            String name = endgameName(endgame);
            boolean done = endgameProgress.isMastered(endgame);
            setText(done ? "✓ " + name : name);
            setAccessibleText(done ? Messages.get("endgame_done_accessible_format", name) : name);
        }
    }

    private void updateEndgameControls() {
        boolean endgameMode = mode == Mode.ENDGAME;
        endgameBox.setVisible(endgameMode);
        if (!endgameMode) {
            return;
        }
        if (endgameChoiceBox.getValue() != endgameChoice) {
            endgameChoiceBox.getSelectionModel().select(endgameChoice);
        }
        // The ticks follow the progress: the cells are drawn again.
        String mastered =
                Messages.get(
                        "endgame_mastered_format",
                        endgameProgress.count(),
                        Endgame.values().length);
        if (!mastered.equals(endgameMasteredLabel.getText())) {
            endgameMasteredLabel.setText(mastered);
            endgameChoiceBox.setButtonCell(new EndgameCell());
            endgameChoiceBox.setCellFactory(list -> new EndgameCell());
        }
        // Nothing to try again before the first move.
        retryEndgameButton.setDisable(game.totalPlyCount() == 0);
    }

    private void startHumanVsHuman() {
        mode = Mode.HUMAN_VS_HUMAN;
        trainingSession = null;
        trainingFlow.stop();
        stopPuzzles();
        humanSide = Side.WHITE;
        boardFlipped = false;
        boardCanvas.setFlipped(false);
        boardCanvas.setTrainingHint(null, null);
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        newGame();
    }

    /** Starts a fresh Human vs Stockfish game with the human playing the given side. */
    private void startStockfishGame(Side side) {
        mode = Mode.HUMAN_VS_STOCKFISH;
        trainingSession = null;
        trainingFlow.stop();
        stopPuzzles();
        humanSide = side;
        boardFlipped = side == Side.BLACK;
        boardCanvas.setFlipped(boardFlipped);
        boardCanvas.setTrainingHint(null, null);
        strengthSlider.setDisable(false);
        updateStrengthControlsVisibility();
        newGame();
        maybeStartEngineMove();
    }

    /**
     * Starts a fresh Human vs Maia game with the human playing the given side, loading the NCNN
     * model for {@code rating} (one of {@link MaiaRatings#ALL}) fresh - unlike {@link #engine}
     * (Stockfish), which is started once in the constructor and lives for the app's whole lifetime,
     * a Maia network's "strength" is fixed at load time, not a UCI option on a running instance, so
     * a new {@link MaiaEngine} is created here (shutting down any previous one first) and again on
     * every later rating change via {@link #switchMaiaRating}.
     */
    void startMaiaGame(Side side, int rating) {
        mode = Mode.HUMAN_VS_MAIA;
        trainingSession = null;
        trainingFlow.stop();
        stopPuzzles();
        humanSide = side;
        boardFlipped = side == Side.BLACK;
        boardCanvas.setFlipped(boardFlipped);
        boardCanvas.setTrainingHint(null, null);
        strengthSlider.setDisable(true);
        currentMaiaRating = rating;
        updateStrengthControlsVisibility();
        loadMaiaEngine(rating);
        newGame();
        maybeStartEngineMove();
    }

    /**
     * Swaps in a different bundled Maia rating model without starting a new game - unlike {@link
     * #startMaiaGame}, {@link #game} and the move history are left untouched, and the next Maia
     * move (see {@link #maybeStartEngineMove}) simply replays the current position into the new
     * engine before asking it to move.
     *
     * <p>Ignored while Maia is still computing its previous move ({@link #maiaRatingSlider} is kept
     * disabled for the same reason - see {@link #refresh}): swapping the engine out from under an
     * in-flight search would let the outgoing engine's reply and the incoming engine's own reply to
     * the same pre-move position both land, racing to apply two different moves to one board.
     */
    private void switchMaiaRating(int rating) {
        if (mode != Mode.HUMAN_VS_MAIA || rating == currentMaiaRating || waitingForEngineMove) {
            return;
        }
        currentMaiaRating = rating;
        Settings.setMaiaRating(rating);
        maiaRatingLabel.setText(Messages.get("dialog_maia_rating_format", rating));
        loadMaiaEngine(rating);
    }

    /**
     * Shared by {@link #startMaiaGame} and {@link #switchMaiaRating}: (re)loads {@link
     * #maiaEngine}.
     *
     * <p>Captures the freshly created engine in {@code loadedEngine} and has the listener check
     * it's still the current {@link #maiaEngine} before touching {@link #maiaReady} - dragging
     * {@link #maiaRatingSlider} across several ticks in one release can call this again before a
     * slower, already-superseded model finishes loading, and that engine's belated {@code onReady}
     * must not flip {@link #maiaReady} back on for an engine nobody is going to search with.
     */
    private void loadMaiaEngine(int rating) {
        if (maiaEngine != null) {
            maiaEngine.shutdown();
        }
        maiaReady = false;
        maiaFailed = false;
        loadedMaiaRating = rating;
        pendingTrainerRequests.clear();
        MaiaEngine loadedEngine = new MaiaEngine(Platform::runLater);
        maiaEngine = loadedEngine;
        loadedEngine.setListener(
                new MaiaEngineListener() {
                    @Override
                    public void onReady() {
                        if (maiaEngine != loadedEngine) {
                            return;
                        }
                        maiaReady = true;
                        maybeStartEngineMove();
                    }

                    @Override
                    public void onTopProbability(float probability) {
                        if (maiaEngine == loadedEngine) {
                            maiaTopProbability = probability;
                        }
                    }

                    @Override
                    public void onBestMove(
                            String bestMoveUci,
                            float winProbability,
                            float drawProbability,
                            float lossProbability) {
                        if (maiaEngine != loadedEngine) {
                            return;
                        }
                        if (!pendingTrainerRequests.isEmpty()) {
                            // The trainer asked whether Maia plays the line's move; whether that
                            // question still stands is the flow's to decide.
                            int requestId = pendingTrainerRequests.removeFirst();
                            trainingFlow.onOpponentMove(requestId, bestMoveUci);
                            return;
                        }
                        if (maiaSearchGeneration != searchFlow.generation()) {
                            // Stale: the game moved on (undo/new game/PGN import/...) while this
                            // reply was in flight - discard it rather than applying a move to a
                            // position it no longer matches.
                            return;
                        }
                        if (bestMoveUci == null) {
                            waitingForEngineMove = false;
                            refresh();
                            return;
                        }
                        scheduleMaiaMove(bestMoveUci);
                    }

                    @Override
                    public void onEngineError(Exception error) {
                        if (maiaEngine == loadedEngine) {
                            // The model did not load, or Maia stopped answering: the next game
                            // or drill loads it again.
                            loadedMaiaRating = -1;
                        }
                        if (maiaEngine == loadedEngine && !pendingTrainerRequests.isEmpty()) {
                            // The drill goes on with the line's move.
                            LOG.log(Level.WARNING, "Maia could not answer the trainer", error);
                            int requestId = pendingTrainerRequests.removeFirst();
                            trainingFlow.onOpponentMove(requestId, null);
                            return;
                        }
                        LOG.log(Level.WARNING, "Maia failed", error);
                        waitingForEngineMove = false;
                        if (maiaEngine == loadedEngine) {
                            // Said in the status until New Game loads the model again.
                            maiaFailed = true;
                        }
                        refresh();
                    }
                });
        loadedEngine.setElo(rating);
        // Read on the engine's own thread: 20 MB would hold up the window. A model that cannot be
        // read arrives as onEngineError.
        loadedEngine.startWith(NcnnMaiaNetwork::fromResources);
    }

    /**
     * Applies Maia's already-computed reply after a short, randomized pause between {@link
     * #MAIA_MOVE_MIN_DELAY_MS} and {@link #MAIA_MOVE_MAX_DELAY_MS} so the opponent doesn't look
     * inhumanly instant next to Stockfish's own fixed think time - filled up to that random target
     * from {@link #maiaRequestStartNanos} (when {@link MaiaEngine#go} was called), not added on top
     * of it, so a slower device's own (still near-instant) inference time doesn't stack with the
     * pause. Skipped (applies immediately) when the Pegasus board is connected, where physically
     * guiding the move there already takes real time of its own. With a clock the pause is Maia's
     * thinking time instead, see {@link MaiaThinkingTime}.
     */
    private void scheduleMaiaMove(String bestMoveUci) {
        stopPendingMaiaMove();
        boolean pegasusConnected =
                pegasusBridge != null
                        && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED;
        long elapsedMs = (System.nanoTime() - maiaRequestStartNanos) / 1_000_000;
        long targetMs;
        if (hasClock()) {
            targetMs =
                    MaiaThinkingTime.millis(
                            maiaTopProbability,
                            MaiaThinkingTime.openingPly(
                                    game.startFen(), game.startPly(), game.moveCount()),
                            gameClock.control().minutes() * 60_000L,
                            gameClock.remaining(game.sideToMove(), System.nanoTime() / 1_000_000),
                            java.util.concurrent.ThreadLocalRandom.current());
        } else {
            targetMs =
                    pegasusConnected
                            ? 0
                            : java.util.concurrent.ThreadLocalRandom.current()
                                    .nextInt(MAIA_MOVE_MIN_DELAY_MS, MAIA_MOVE_MAX_DELAY_MS + 1);
        }
        long remainingMs = targetMs - elapsedMs;
        if (remainingMs <= 0) {
            finishMaiaMove(bestMoveUci);
            return;
        }
        PauseTransition pause = new PauseTransition(Duration.millis((double) remainingMs));
        pause.setOnFinished(e -> finishMaiaMove(bestMoveUci));
        pendingMaiaMove = pause;
        if (!stage.isIconified()) {
            pause.play(); // else once the window is back, see the iconified listener
        }
    }

    private void finishMaiaMove(String bestMoveUci) {
        pendingMaiaMove = null;
        if (maiaSearchGeneration != searchFlow.generation()) {
            // Stale: undo/new game/PGN import/... reset the game while this pause was running.
            return;
        }
        waitingForEngineMove = false;
        applyEngineReply(bestMoveUci);
    }

    /**
     * Cancels a pause queued by {@link #scheduleMaiaMove}, if any - see {@link #pendingMaiaMove}.
     */
    private void stopPendingMaiaMove() {
        if (pendingMaiaMove != null) {
            pendingMaiaMove.stop();
            pendingMaiaMove = null;
        }
    }

    // ---- The clock (see GameClock; the same as in the Android app) -------------------------

    /** What {@link #saveGame} keeps of the clock; null without one. */
    private String clockKey() {
        return gameClock == null ? null : gameClock.toKey(System.nanoTime() / 1_000_000);
    }

    /** Whether the game ended because a side ran out of time. */
    private boolean lostOnTime() {
        return hasClock() && gameClock.flagged() != null;
    }

    /** Whether a game of {@code mode} can be played with a clock: not the trainer, not a puzzle. */
    private static boolean offersClock(Mode mode) {
        return mode == Mode.HUMAN_VS_HUMAN
                || mode == Mode.HUMAN_VS_STOCKFISH
                || mode == Mode.HUMAN_VS_MAIA;
    }

    /** Whether the game on the screen has a clock; not while its mistakes are practised. */
    private boolean hasClock() {
        return gameClock != null && offersClock(mode);
    }

    /** Over by the rules of the game on the board, or on time. */
    private boolean isGameOver() {
        return game.isGameOver() || lostOnTime() || endgameResult().isOver();
    }

    /**
     * Brings the clock up to the game: its time runs while a game against Stockfish or Maia is
     * played on in a window that is not minimized, not while it is analysed or while the engine's
     * move waits for the physical board to be put right. The time the computer slept does not count
     * either: a running clock is looked at four times a second, so a long gap is no thinking.
     * Returns true when a side ran out of time just now.
     */
    private boolean updateClock() {
        return updateClock(isOpponentsMoveCarriedOut());
    }

    /** Whether the opponent's move still has to be made on the physical board. */
    private boolean isOpponentsMoveCarriedOut() {
        return pegasusBridge != null
                && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED
                && pegasusBridge.isGuideActive();
    }

    private boolean updateClock(boolean carryingOut) {
        if (!hasClock()) {
            return false;
        }
        long now = System.nanoTime() / 1_000_000;
        if (gameClock.running() != null && now - clockSeenAt > CLOCK_SLEEP_MS) {
            gameClock.pause(clockSeenAt);
        }
        clockSeenAt = now;
        boolean going =
                !stage.isIconified()
                        && !searchFlow.isPostGameAnalysisRunning()
                        && heldEngineMoveUci == null;
        return gameClock.update(game, going, carryingOut, now);
    }

    /** {@link #updateClock}, with {@link #timeUp} if a side ran out of time just now. */
    private void checkClock() {
        if (updateClock()) {
            timeUp();
        }
    }

    /** {@link #checkClock} where the opponent's move counts as made, on the board or not. */
    private void checkClockMoveMade() {
        if (updateClock(false)) {
            timeUp();
        }
    }

    /** A side ran out of time: the game is over, the opponent need not finish its thought. */
    private void timeUp() {
        searchFlow.abandonPendingSearches();
        waitingForEngineMove = false;
        heldEngineMoveUci = null;
        stopPendingMaiaMove();
    }

    /** The status line once the time ran out. */
    private String timeUpText() {
        if (gameClock.drawnOnTime()) {
            return Messages.get("status_time_draw");
        }
        if (gameClock.player() == null) {
            return Messages.get(
                    gameClock.flagged() == Side.WHITE
                            ? "status_white_lost_on_time"
                            : "status_black_lost_on_time");
        }
        if (gameClock.flagged() == gameClock.player()) {
            return Messages.get("status_lost_on_time");
        }
        return Messages.get(
                "status_opponent_lost_on_time", mode == Mode.HUMAN_VS_MAIA ? "Maia" : "Stockfish");
    }

    private void onClockTick() {
        if (updateClock()) {
            timeUp();
            refresh(); // shows the end, and the clock
            return;
        }
        long now = System.nanoTime() / 1_000_000;
        if (gameClock != null
                && gameClock.running() != null
                && now - clockSavedAt >= CLOCK_SAVE_MS) {
            clockSavedAt = now;
            saveGame();
        }
        showClock();
    }

    /**
     * The two clocks under the status, the player's (or White's) first; hidden in a game without a
     * clock.
     */
    private void showClock() {
        if (!hasClock()) {
            clockBox.setVisible(false);
            clockTicker.stop();
            return;
        }
        clockBox.setVisible(true);
        long now = System.nanoTime() / 1_000_000;
        showClockFace(clockPlayer, gameClock.firstShown(), now);
        showClockFace(clockOpponent, gameClock.firstShown().flip(), now);
        if (gameClock.running() != null || gameClock.isCarryingOut()) {
            if (clockTicker.getStatus() != javafx.animation.Animation.Status.RUNNING) {
                clockTicker.play();
            }
        } else {
            clockTicker.stop();
        }
    }

    /**
     * One clock: the running one filled like the current move in the move list, red below 20
     * seconds and once out of time, the others outlined like the buttons.
     */
    private void showClockFace(Label face, Side side, long now) {
        long left = gameClock.remaining(side, now);
        boolean running = gameClock.running() == side;
        boolean low = gameClock.flagged() == side || (running && left < CLOCK_LOW_MS);
        String time = GameClock.text(left);
        if (!time.equals(face.getText())) {
            face.setText(time);
        }
        face.getStyleClass().removeAll("clock-face-running", "clock-face-low");
        if (low) {
            face.getStyleClass().add("clock-face-low");
        } else if (running) {
            face.getStyleClass().add("clock-face-running");
        }
        // The next game may be played with the other colour.
        if (face.getGraphic() == null || face.getGraphic().getUserData() != side) {
            javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(5);
            dot.setFill(
                    side == Side.WHITE
                            ? javafx.scene.paint.Color.WHITE
                            : javafx.scene.paint.Color.web("#1D1B20"));
            dot.setStroke(javafx.scene.paint.Color.web("#79747E"));
            dot.setUserData(side);
            face.setGraphic(dot);
        }
        String sideName =
                Messages.get(side == Side.WHITE ? "clock_side_white" : "clock_side_black");
        face.setAccessibleText(
                sideName + ", " + (running ? Messages.get("clock_running_format", time) : time));
    }

    /**
     * Whether the current {@link #mode} plays exactly one engine reply after each human move
     * (Stockfish or Maia) - as opposed to {@code HUMAN_VS_HUMAN} (no engine turn at all) or {@code
     * TRAINING} (its own book-move logic). Shared by every place that treats a human move and its
     * paired engine reply as one unit: undo and redo skip past the reply together rather than
     * landing between the two. Clicking a move in the history does not, see {@link #jumpToPly}.
     */
    private boolean isPairedEngineMode() {
        return mode == Mode.HUMAN_VS_STOCKFISH
                || mode == Mode.HUMAN_VS_MAIA
                || mode == Mode.ENDGAME;
    }

    /**
     * The opening trainer or a puzzle: a fixed line to find, so no evaluation, engine hints, move
     * grades or game analysis, and a plain move history without jumping around in it.
     */
    private boolean isDrillMode() {
        // An evaluation such as "mate in 8" or a hint would give an endgame away just the same.
        return mode == Mode.TRAINING || mode == Mode.PUZZLE || mode == Mode.ENDGAME;
    }

    /**
     * Shows the {@link #strengthSlider}/{@link #strengthLabel} pair in a Stockfish game and the
     * {@link #maiaRatingLabel}/{@link #maiaRatingSlider} pair in a Maia game, and neither otherwise
     * (nothing to adjust against a human or inside a training drill) - both pairs are
     * live-adjustable for their running game, called from every place that changes {@link #mode}.
     */
    private void updateStrengthControlsVisibility() {
        boolean isStockfish = mode == Mode.HUMAN_VS_STOCKFISH;
        boolean isMaia = mode == Mode.HUMAN_VS_MAIA;
        strengthLabel.setVisible(isStockfish);
        strengthSlider.setVisible(isStockfish);
        maiaRatingLabel.setVisible(isMaia);
        maiaRatingSlider.setVisible(isMaia);
        if (isMaia) {
            maiaRatingLabel.setText(Messages.get("dialog_maia_rating_format", currentMaiaRating));
            maiaRatingSlider.setValue(currentMaiaRating);
        }
    }

    private void undo() {
        // Checked before anything is dropped: a press that does nothing must not cancel the
        // opponent's search or the game analysis either.
        if (!canUndoNow()) {
            return;
        }
        if (mode == Mode.TRAINING) {
            undoTrainingMove();
            return;
        }
        retryStockfishForPlayer();
        searchFlow.abandonPendingSearches();
        if (!game.undoLastMove(autoMoveSide())) {
            refresh();
            return;
        }
        boardCanvas.setLastMove(null, null);
        refresh();
        syncPegasusPosition();
    }

    /**
     * Mirrors {@link #undo()}: reapplies the move(s) undo most recently moved to the redo stack,
     * landing back on the human's own turn in a paired-engine mode ({@link #isPairedEngineMode})
     * the same way undo does (redo the human's move, then immediately redo the engine's reply too).
     * No-op if there is nothing to redo.
     */
    private void redo() {
        if (!canRedoNow()) {
            return; // see undo
        }
        if (mode == Mode.TRAINING) {
            redoTrainingMove();
            return;
        }
        searchFlow.abandonPendingSearches();
        if (!game.redoMove(autoMoveSide())) {
            refresh();
            maybeStartEngineMove();
            return;
        }
        boardCanvas.setLastMove(null, null);
        refresh();
        syncPegasusPosition();
        // The end of the line with the engine to move - its search was dropped when the player
        // stepped back - is where it has to move again, as in jumpToPly.
        maybeStartEngineMove();
    }

    private void refresh() {
        if (updateClock()) {
            timeUp();
        }
        noteEndgameResult();
        Piece[] pieces = new Piece[64];
        for (int i = 0; i < 64; i++) {
            pieces[i] = game.pieceAt(Square.squareAt(i));
        }
        boardCanvas.setBoard(pieces);
        boardCanvas.setCheckedKingSquare(game.checkedKingSquare());
        boardCanvas.setInteractive(isBoardInteractiveNow());
        maiaRatingSlider.setDisable(waitingForEngineMove);
        updateMoveHistory();
        String status = statusText();
        if (engineFailed
                && (mode == Mode.HUMAN_VS_MAIA || mode == Mode.HUMAN_VS_HUMAN)
                && !isGameOver()) {
            // Without Stockfish the game goes on, but evaluation and Hint are gone: say why.
            status += " · " + Messages.get("status_engine_unavailable_extras");
        } else if (engineFailed && isGameOver() && !isDrillMode()) {
            // A finished game has no move left to try again with, and its analysis is greyed out.
            status += " · " + Messages.get("status_engine_unavailable_retry");
        }
        statusLabel.setText(status);
        statusLabel.getStyleClass().removeAll("check", "gameover");
        if (isGameOver() && mode != Mode.PUZZLE) {
            statusLabel.getStyleClass().add("gameover");
        } else if (game.isCheck() && (mode != Mode.PUZZLE || puzzleFlow.isHumanTurn())) {
            // In a puzzle only while the trainee has to get out of check: a mate that ends it, or
            // a check while the solution plays, is not a warning.
            statusLabel.getStyleClass().add("check");
        }
        updateInfoLabel();
        updatePegasusMismatchLabel();
        updateTrainingHint();
        maybeTriggerAnalysis();
        updateHintButtonState();
        updateNoteLabel();
        updatePuzzleControls();
        updateEndgameControls();
        showClock();
        saveGame();
        // A puzzle solved or a drill finished shows at once on a Progress page left open.
        ProgressWindow.refreshIfOpen();

        // A puzzle or an endgame ends with its own status line, not the game-over dialog.
        // Opened in a pulse of its own: this refresh may run from an animation (Maia's pause),
        // where JavaFX allows no showAndWait.
        if (isGameOver() && mode != Mode.PUZZLE && mode != Mode.ENDGAME && !isGameOverAlertSeen()) {
            Platform.runLater(this::maybeShowGameOverAlert);
        }
    }

    /**
     * The game end the game-over dialog was last shown (or not wanted) for, see {@link
     * #gameOverKey}; null after a new game. The dialog comes once per game end, not again whenever
     * the final position is shown again (arrow keys, the move list, Undo and Redo).
     */
    private String gameOverAlertShownFor;

    /**
     * The game up to the position on the board, as far as the game-over dialog is concerned. A loss
     * on time ends the game whatever position is shown, so there it is the whole line.
     */
    private String gameOverKey() {
        if (lostOnTime()) {
            return game.startFen() + '|' + game.toFullUciMoveList() + "|time";
        }
        return game.startFen() + '|' + game.toUciMoveList();
    }

    private boolean isGameOverAlertSeen() {
        return gameOverKey().equals(gameOverAlertShownFor);
    }

    /** The finished game on the board needs no game-over dialog (any more). */
    private void markGameOverAlertSeen() {
        gameOverAlertShownFor = isGameOver() ? gameOverKey() : null;
    }

    private void maybeShowGameOverAlert() {
        if (!isGameOver() || mode == Mode.PUZZLE || mode == Mode.ENDGAME || isGameOverAlertSeen()) {
            return;
        }
        gameOverAlertShownFor = gameOverKey();
        showGameOverAlert();
    }

    /**
     * Shows the move history as a table in {@link #moveListGrid}: one row per move number with
     * White's and Black's move side by side (see {@link MoveTable}). Every move is clickable and
     * jumps the game to the position right after it via {@link #jumpToPly}. The training line has
     * its own guided navigation (retreat()/advance() paired with undo/redo), so its moves are not
     * clickable - letting the trainee freely jump around it would cut across the "prove you know
     * the move" hinting.
     *
     * <p>Uses {@link ChessGame#toFullSan()}, not {@link ChessGame#toSan()}, outside TRAINING mode:
     * after stepping back via undo/{@link #jumpToPly}, the moves ahead are still redoable and must
     * stay visible and clickable, or the user could never navigate back and forth in the history -
     * only playing a genuinely new move should drop them. The move that led to the position
     * currently on the board - however reached (a played move, {@link #undo()}/{@link #redo()}, or
     * a previous history click) - additionally gets the {@code move-cell-current} style, so the
     * list always shows where you currently are.
     */
    private void updateMoveHistory() {
        moveListGrid.getChildren().clear();
        boolean drill = isDrillMode();
        moveNotes.follow(game.startFen(), game.toFullUciMoveList());
        int currentPly = game.moveCount();
        Label currentCell = null;
        int rowIndex = 0;
        List<MoveTable.Row> rows = MoveTable.rows(drill ? game.toSan() : game.toFullSan());
        fitMoveNumberColumn(rows.isEmpty() ? 1 : rows.get(rows.size() - 1).number());
        for (MoveTable.Row row : rows) {
            Label number = new Label(row.number() + ".");
            number.getStyleClass().add("move-number");
            number.setMaxWidth(Double.MAX_VALUE);
            // A click on the number is one on the row's first move.
            int firstPly = row.whitePly() > 0 ? row.whitePly() : row.blackPly();
            if (!drill && firstPly > 0) {
                number.setOnMouseClicked(e -> jumpToPly(firstPly));
            }
            moveListGrid.add(number, 0, rowIndex);
            // A game Black opens has no White move in its first row.
            String[] sans = {
                row.white() == null ? "\u2026" : LocalNotation.san(row.white()),
                row.black() == null ? null : LocalNotation.san(row.black())
            };
            int[] plies = {row.whitePly(), row.blackPly()};
            for (int side = 0; side < 2; side++) {
                if (sans[side] == null) {
                    continue;
                }
                int ply = plies[side];
                // Behind a move of a game: the grade an analysis gave it.
                MoveQuality grade = drill || ply == 0 ? null : moveNotes.grade(ply);
                Label cell =
                        new Label(grade == null ? sans[side] : sans[side] + moveNotes.symbol(ply));
                cell.setMaxWidth(Double.MAX_VALUE);
                cell.getStyleClass().add("move-cell");
                // A screen reader says the grade in words, not as "??".
                String spoken = sans[side];
                if (grade != null) {
                    cell.getStyleClass().add("move-" + grade.name().toLowerCase(Locale.ROOT));
                    spoken =
                            sans[side]
                                    + ", "
                                    + Messages.get(
                                            "move_quality_"
                                                    + grade.name().toLowerCase(Locale.ROOT));
                    cell.setAccessibleText(spoken);
                }
                if (ply > 0) {
                    if (!drill) {
                        cell.getStyleClass().add("move-cell-link");
                        cell.setOnMouseClicked(e -> jumpToPly(ply));
                    }
                    if (ply == currentPly) {
                        cell.getStyleClass().add("move-cell-current");
                        // The mark is a colour; a screen reader says it in words.
                        cell.setAccessibleText(
                                Messages.get("move_current_accessible_format", spoken));
                        currentCell = cell;
                    }
                }
                moveListGrid.add(cell, side + 1, rowIndex);
            }
            // The engine's score of the row, where one is known.
            String score =
                    drill
                            ? ""
                            : LocalNotation.score(
                                    moveNotes.rowText(row.whitePly(), row.blackPly()));
            if (!score.isEmpty()) {
                Label note = new Label(score);
                note.setMaxWidth(Double.MAX_VALUE);
                note.getStyleClass().add("move-score");
                note.setAccessibleText(
                        Messages.get(
                                "move_score_accessible_format", LocalNotation.spokenScore(score)));
                moveListGrid.add(note, 3, rowIndex);
            }
            rowIndex++;
        }
        boolean toEnd = scrollMoveHistoryToEnd;
        scrollMoveHistoryToEnd = false;
        Label visibleCell = currentCell;
        // Deferred, not called directly: the ScrollPane hasn't been laid out against the grid's
        // new (possibly taller) content yet, so scrolling now would go by the previous height.
        Platform.runLater(
                () -> {
                    // A game taken up again on an earlier position shows that one, not its end.
                    if (toEnd && !game.canRedo()) {
                        // Laid out first: the pane does not know the new row's height yet.
                        moveListScroll.applyCss();
                        moveListScroll.layout();
                        moveListScroll.setVvalue(1.0);
                    } else if (visibleCell != null) {
                        keepInMoveListView(visibleCell);
                    }
                });
    }

    /**
     * Scrolls the move list just far enough that {@code cell} is inside the visible part - after
     * undo/redo the current move would otherwise wander out of sight in a long game. Does nothing
     * while the cell is visible, so clicking a move never makes the list jump.
     */
    private void keepInMoveListView(Label cell) {
        moveListScroll.applyCss();
        moveListScroll.layout();
        double viewHeight = moveListScroll.getViewportBounds().getHeight();
        double scrollable = moveListGrid.getBoundsInLocal().getHeight() - viewHeight;
        if (scrollable <= 0 || cell.getParent() != moveListGrid) {
            return;
        }
        double top = moveListScroll.getVvalue() * scrollable;
        double cellTop = cell.getBoundsInParent().getMinY();
        double cellBottom = cell.getBoundsInParent().getMaxY();
        if (cellTop < top) {
            moveListScroll.setVvalue(cellTop / scrollable);
        } else if (cellBottom > top + viewHeight) {
            moveListScroll.setVvalue(Math.min(1.0, (cellBottom - viewHeight) / scrollable));
        }
    }

    /**
     * Widens the number column for move numbers of four digits and more - a game from a position
     * with a high move number - so that they are never cut off; the moves give the room.
     */
    private void fitMoveNumberColumn(int largestNumber) {
        int extraDigits = Math.max(0, String.valueOf(largestNumber).length() - 3);
        double number = 12 + 4 * extraDigits;
        double move = (100 - 20 - number) / 2;
        javafx.collections.ObservableList<ColumnConstraints> columns =
                moveListGrid.getColumnConstraints();
        if (columns.size() == 4 && Double.compare(columns.get(0).getPercentWidth(), number) == 0) {
            return;
        }
        columns.setAll(column(number), column(move), column(move), column(20));
    }

    private static ColumnConstraints column(double percentWidth) {
        ColumnConstraints constraints = new ColumnConstraints();
        constraints.setPercentWidth(percentWidth);
        return constraints;
    }

    /**
     * Set by {@link #applyUciToGame}/{@link #onMoveChosen} (a genuinely new move was just played -
     * by a human click, the engine, the physical board, or training auto-play) and by {@link
     * #finishPgnImport} (a whole new game was just loaded), consumed by the next {@link
     * #updateMoveHistory()} call to scroll the move list down to it. Deliberately not set by
     * undo/redo/{@link #jumpToPly} - those are the user explicitly choosing to look at a specific
     * point in the history, which auto-scrolling away from would defeat the purpose of; there the
     * list only moves as far as needed to keep the current move in view.
     */
    private boolean scrollMoveHistoryToEnd;

    /**
     * Jumps the game to the position right after ply {@code targetPly} (1-based, matching a move's
     * position in {@link ChessGame#toUciMoveList()}) - like clicking a move in the history. Reuses
     * {@link ChessGame#jumpToPly}'s own undo/redo stacks for a single refresh/Pegasus-resync
     * instead of the several an equivalent run of {@link #undo()}/{@link #redo()} clicks would
     * trigger, and highlights the landed-on move like any other applied move. Only reachable
     * outside TRAINING mode - see {@link #updateMoveHistory()}.
     *
     * <p>Always exactly that position, against Stockfish or Maia too: on a position with the engine
     * to move the board only shows it. Its reply is already part of the line - the next entry of
     * the history, or redo, leads on - and no new one is searched ({@link #isEngineDueToMove}).
     * Only at the end of the line, where no reply is known yet, the engine moves.
     */
    /**
     * Whether the board shows an earlier position of the game, with the moves that followed still
     * in the list: after a click on a move, an arrow key or Undo. Not in the training line or a
     * puzzle, which lead through their moves themselves.
     */
    private boolean isEarlierPositionShown() {
        return game.canRedo() && !isDrillMode();
    }

    /**
     * The left and right arrow keys go one move back or forth through the game, as a click on the
     * neighbouring move in the list would. A control that uses the arrows itself - a slider, a text
     * field, a list - keeps them while it has the focus.
     */
    private void stepThroughMovesWithArrowKeys(Scene scene) {
        scene.addEventFilter(
                javafx.scene.input.KeyEvent.KEY_PRESSED,
                event -> {
                    javafx.scene.input.KeyCode code = event.getCode();
                    if (code != javafx.scene.input.KeyCode.LEFT
                            && code != javafx.scene.input.KeyCode.RIGHT) {
                        return;
                    }
                    if (event.isShortcutDown() || event.isAltDown() || event.isControlDown()) {
                        return;
                    }
                    javafx.scene.Node focus = scene.getFocusOwner();
                    if (focus instanceof Slider
                            || focus instanceof javafx.scene.control.TextInputControl
                            || focus instanceof javafx.scene.control.ComboBoxBase
                            || focus instanceof javafx.scene.control.ChoiceBox
                            || focus instanceof javafx.scene.control.Spinner
                            || focus instanceof javafx.scene.control.ListView
                            || focus instanceof javafx.scene.control.MenuBar) {
                        return;
                    }
                    if (isDrillMode()
                            || waitingForEngineMove
                            || searchFlow.isPostGameAnalysisRunning()) {
                        return;
                    }
                    int target =
                            game.moveCount() + (code == javafx.scene.input.KeyCode.LEFT ? -1 : 1);
                    if (target < 0 || target > game.totalPlyCount()) {
                        return;
                    }
                    event.consume();
                    jumpToPly(target);
                });
    }

    /**
     * A button that turns itself off when pressed (Hint while it searches, Undo or Redo while the
     * engine thinks) would hand the keyboard to the next button in the row - possibly Connect
     * Board, where the next Space would start a Bluetooth scan. The focus goes to the board
     * instead, which takes no action from a key.
     */
    private void keepFocusOffConnectButton(Scene scene) {
        // The focus may pass through "nobody" on its way on: the last real owner counts.
        javafx.scene.Node[] last = {null};
        scene.focusOwnerProperty()
                .addListener(
                        (obs, before, now) -> {
                            if (now == null) {
                                return;
                            }
                            javafx.scene.Node previous = last[0];
                            last[0] = now;
                            if (previous instanceof Button
                                    && previous != now
                                    && previous.isDisabled()
                                    && now != boardCanvas) {
                                // After the scene has finished moving the focus on.
                                Platform.runLater(
                                        () -> {
                                            if (scene.getFocusOwner() == now) {
                                                boardCanvas.requestFocus();
                                            }
                                        });
                            }
                        });
    }

    /**
     * Esc stops the game analysis, as a click on its progress does; also for a player who uses no
     * mouse.
     */
    private void cancelAnalysisWithEscape(Scene scene) {
        scene.addEventFilter(
                javafx.scene.input.KeyEvent.KEY_PRESSED,
                event -> {
                    if (event.getCode() == javafx.scene.input.KeyCode.ESCAPE
                            && searchFlow.isPostGameAnalysisRunning()) {
                        event.consume();
                        cancelGameAnalysis();
                    }
                });
    }

    /**
     * The usual keys for the main actions, so they need no tabbing through the sidebar: New Game,
     * Undo and Redo (Cmd on macOS, Ctrl elsewhere). They do what the buttons do, and nothing while
     * a button is disabled.
     */
    private void addShortcuts(Scene scene) {
        javafx.scene.input.KeyCombination.Modifier shortcut =
                javafx.scene.input.KeyCombination.SHORTCUT_DOWN;
        scene.getAccelerators()
                .put(
                        new javafx.scene.input.KeyCodeCombination(
                                javafx.scene.input.KeyCode.N, shortcut),
                        () -> newGameButton.fire());
        scene.getAccelerators()
                .put(
                        new javafx.scene.input.KeyCodeCombination(
                                javafx.scene.input.KeyCode.Z, shortcut),
                        () -> undoButton.fire());
        scene.getAccelerators()
                .put(
                        new javafx.scene.input.KeyCodeCombination(
                                javafx.scene.input.KeyCode.Z,
                                shortcut,
                                javafx.scene.input.KeyCombination.SHIFT_DOWN),
                        () -> redoButton.fire());
    }

    private void jumpToPly(int targetPly) {
        if (waitingForEngineMove || searchFlow.isPostGameAnalysisRunning()) {
            // As in the Android app: no leafing through the game while the engine thinks, and the
            // game analysis is only stopped on purpose (a click on its progress note).
            return;
        }
        searchFlow.abandonPendingSearches();
        game.jumpToPly(targetPly);
        String uci = game.lastMoveUci();
        if (uci != null) {
            boardCanvas.setLastMove(UciMoves.from(uci), UciMoves.to(uci));
        } else {
            boardCanvas.setLastMove(null, null);
        }
        refresh();
        syncPegasusPosition();
        maybeStartEngineMove();
    }

    /**
     * Whether Stockfish or Maia has to find a move now: its turn, and no reply of its own known for
     * this position. While the player looks at an earlier position of the game ({@link
     * #jumpToPly}), the reply played then is still there to be redone, and the engine stays quiet.
     */
    private boolean isEngineDueToMove() {
        return isPairedEngineMode()
                && !isGameOver()
                && game.sideToMove() != humanSide
                && !game.canRedo();
    }

    private boolean isBoardInteractiveNow() {
        if (isGameOver()
                || waitingForEngineMove
                // A move played here while game analysis is running would corrupt it: the analysis
                // replays past positions through the same shared engine instance without going
                // through searchFlow.abandonPendingSearches() per position (that would restart the
                // whole
                // analysis on every single ply), so it has no way to notice its captured
                // captured move list has gone stale, and its own in-flight search would race the
                // freshly triggered one for the new move on that one shared engine.
                || searchFlow.isPostGameAnalysisRunning()) {
            return false;
        }
        return switch (mode) {
            case HUMAN_VS_HUMAN -> true;
            case HUMAN_VS_STOCKFISH, HUMAN_VS_MAIA -> game.sideToMove() == humanSide;
            case TRAINING ->
                    trainingSession != null
                            && !trainingSession.isComplete()
                            && trainingSession.isHumanTurnNow();
            case PUZZLE -> puzzleFlow.isHumanTurn();
            case ENDGAME -> game.sideToMove() == humanSide;
        };
    }

    private String statusText() {
        if (mode == Mode.PUZZLE && puzzleFlow.isActive()) {
            return puzzleStatusText();
        }
        if (mode == Mode.ENDGAME && endgameRun != null) {
            // Without its opponent an open endgame cannot go on: say so, as in a game.
            if (engineFailed && !isGameOver()) {
                return Messages.get("status_engine_unavailable_retry");
            }
            return endgameStatusText();
        }
        if (mode == Mode.TRAINING && trainingFlow.isWrongMoveShown()) {
            // The wrong move is on the board for a moment; "Black to move" would mislead.
            return Messages.get("status_training_wrong_move");
        }
        // An opponent that cannot move says so, rather than leaving the player waiting.
        if (engineFailed && mode == Mode.HUMAN_VS_STOCKFISH && !isGameOver()) {
            return Messages.get("status_engine_unavailable_retry");
        }
        if (maiaFailed && mode == Mode.HUMAN_VS_MAIA && !isGameOver()) {
            return Messages.get("status_maia_unavailable_retry");
        }
        if (game.isCheckmate()) {
            // Checkmate winner is whoever just moved, i.e. NOT sideToMove().
            return Messages.get(
                    game.sideToMove() == Side.WHITE
                            ? "status_checkmate_black"
                            : "status_checkmate_white");
        }
        if (game.isStalemate()) {
            return Messages.get("status_stalemate");
        }
        if (game.isDraw()) {
            return Messages.get(drawTextKey(game.drawReason()));
        }
        if (lostOnTime()) {
            return timeUpText();
        }
        String turn =
                Messages.get(
                        game.sideToMove() == Side.WHITE
                                ? "status_white_to_move"
                                : "status_black_to_move");
        if (game.isCheck()) {
            turn = turn + " (" + Messages.get("status_check") + ")";
        }
        // A move made here drops the moves that followed: say where the board is.
        return isEarlierPositionShown() ? Messages.get("status_earlier_position", turn) : turn;
    }

    /** The status of a drawn game: why it is drawn. */
    private static String drawTextKey(ChessGame.DrawReason reason) {
        if (reason == null) {
            return "status_draw";
        }
        return switch (reason) {
            case STALEMATE -> "status_stalemate";
            case REPETITION -> "status_draw_repetition";
            case FIFTY_MOVES -> "status_draw_fifty_moves";
            case INSUFFICIENT_MATERIAL -> "status_draw_material";
        };
    }

    private void showGameOverAlert() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("dialog_game_over_title"));
        alert.setHeaderText(null);
        alert.setContentText(statusText());
        Styles.apply(alert.getDialogPane());
        showTracked(alert);
    }

    // ---- opening trainer ------------------------------------------------------

    /**
     * @param exactLine true to drill {@code opening} as it is (its main line for a trainee who has
     *     not asked for variations, or a line being repeated); false to let the trainer pick one of
     *     the opening's variations
     */
    private void startTraining(
            OpeningLine opening,
            Side side,
            boolean hintsEnabled,
            boolean opponentDeviates,
            boolean exactLine) {
        searchFlow.abandonPendingSearches();
        stopPuzzles();
        Settings.setTrainingLineOpen(exactLine);
        if (exactLine) {
            trainingFlow.startLine(opening, side, hintsEnabled, opponentDeviates);
        } else {
            trainingFlow.start(opening, side, hintsEnabled, opponentDeviates);
        }
        trainingSession = trainingFlow.session();
        mode = Mode.TRAINING;
        gameClock = null;
        gameOverAlertShownFor = null;
        loadTrainingOpponent();
        humanSide = side;
        boardFlipped = side == Side.BLACK;
        boardCanvas.setFlipped(boardFlipped);
        boardCanvas.setLastMove(null, null);
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        if (pegasusBridge != null) {
            pegasusBridge.resetForNewGame();
        }
        refresh();
        trainingFlow.advance();
    }

    /**
     * On-screen equivalent of the physical board's LED guidance: only accepts a click matching the
     * line's expected move for the current ply, silently ignoring anything else - no popup for a
     * wrong attempt. None of the curated lines reach a promotion within their depth, so a plain
     * four-character UCI comparison is enough (see the Android app's {@code
     * MainActivity.onTrainingMoveChosen} for the same reasoning).
     */
    private void onTrainingMoveChosen(Square from, Square to) {
        if (trainingSession == null
                || trainingSession.isComplete()
                || !trainingSession.isHumanTurnNow()) {
            return;
        }
        String tapped =
                from.toString().toLowerCase(Locale.ROOT) + to.toString().toLowerCase(Locale.ROOT);
        trainingFlow.onUserMove(tapped);
    }

    /**
     * How the drill just completed counted for the trainee's progress, as a sentence for the
     * completion dialog; null for a drill that did not count.
     */
    private String trainingResultText(OpeningLine line, Side side) {
        TrainingFlow.Result result = trainingFlow.result();
        if (result == null) {
            return null;
        }
        return switch (result) {
            case CLEAN -> {
                int runs = trainingFlow.progress().cleanRuns(line, side);
                yield runs >= TrainingProgress.RUNS_TO_SIT
                        ? Messages.get("training_result_solid")
                        : Messages.get(
                                "training_result_clean_format", runs, TrainingProgress.RUNS_TO_SIT);
            }
            case MISTAKES -> Messages.get("training_result_mistakes");
            case HINTS -> Messages.get("training_result_hints");
            case UNRATED -> Messages.get("training_result_unrated");
        };
    }

    /** The menu's progress page: puzzle rating and opening lines, each with its reset. */
    private void showProgress() {
        ProgressWindow.show(
                stage,
                puzzleSession::rating,
                trainingFlow::progress,
                () -> lastSetup.variations(),
                () -> {
                    puzzleSession.setRating(PuzzleRating.START);
                    refresh();
                },
                () -> {
                    trainingFlow.setProgress(TrainingProgress.EMPTY);
                    Settings.setTrainingProgress(TrainingProgress.EMPTY);
                },
                () -> endgameProgress,
                this::resetEndgameProgress);
    }

    /**
     * Loads Maia at the remembered rating for a drill whose opponent may leave the line; it is
     * usually ready by the time the line's defining moves are played. Until then, and if it cannot
     * be loaded, the book side keeps to the line.
     */
    private void loadTrainingOpponent() {
        TrainingSession session = trainingFlow.session();
        if (session != null && session.opponentDeviates()) {
            currentMaiaRating = Settings.getMaiaRating();
            // An engine already loaded at this rating serves the next drill as well; reading the
            // model again at every start would hold up the screen and leave Maia unready for the
            // first questions.
            if (maiaEngine == null || loadedMaiaRating != currentMaiaRating) {
                loadMaiaEngine(currentMaiaRating);
            }
        }
    }

    /**
     * The trainer's opponent played {@code uci} instead of the line's move: from here on this is a
     * game against Maia, as after "Continue freely" at the end of a line but without a dialog, and
     * {@code uci} is Maia's first move in it. The remembered setup stays the drill, so New Game
     * (and the board's NEW GAME button) offers the line again.
     */
    private void continueAgainstMaiaAfterLineLeft(String uci) {
        trainingSession = null;
        mode = Mode.HUMAN_VS_MAIA;
        newGameStarted = false;
        gameClock = null;
        boardCanvas.setTrainingHint(null, null);
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        moveQualityNote = Messages.get("status_line_left_format", currentMaiaRating);
        waitingForEngineMove = true;
        refresh();
        maiaSearchGeneration = searchFlow.generation();
        scheduleMaiaMove(uci);
    }

    /**
     * A move confirmed by plain move detection during training. Normally impossible: while a guide
     * is active, the bridge routes physical events to it exclusively, and the trainee's own move is
     * always guided. The one exception is a book-side capture completed by follow-up proof (the
     * trainee already lifted a piece before the capture was proven, see the bridge's {@code
     * isGuidedCaptureProvenByFollowUp}): the board was mid-move when the trainee's guide would have
     * started, so {@code guideEngineMove} no-op'd and the move arrives here instead. Accept it if
     * it is the line's expected move; otherwise pull the bridge's position back to the game's so
     * the wrong move lights up as a mismatch until undone, after which the retry in {@link
     * #onBoardMismatch} starts the guide as usual.
     */
    private void onTrainingMoveConfirmedByDetection(String uci) {
        trainingFlow.onPhysicalMoveConfirmed(uci);
    }

    /**
     * Drives the training line forward: shows a hint for the trainee's own next move (applied only
     * once the physical board confirms it - see {@link #onEngineMoveGuidanceComplete}), or plays
     * out the book side's move immediately - guided physically if connected, after a short delay
     * otherwise so it doesn't feel instantaneous.
     */
    private void maybeAdvanceTraining() {
        if (mode == Mode.TRAINING) {
            trainingFlow.advance();
        }
    }

    /**
     * Steps the training line back to the trainee's own previous move so they can retry it. Rolls
     * back an unconfirmed optimistic book-move apply first (see {@link TrainingFlow#undo()}) so
     * {@link #game} and {@link #trainingSession} never disagree, then resyncs the physical board -
     * any active guide is cancelled there too, and mismatch LEDs light up until the pieces are
     * moved back; once they match, {@link #onBoardMismatch} re-issues the hint for the retried move
     * on its own.
     */
    private void undoTrainingMove() {
        trainingFlow.undo();
    }

    /**
     * Mirrors {@link #undoTrainingMove()}: replays the trainee's next expected move (exactly the
     * move undo last retreated past, since {@link TrainingSession} tracks a fixed, known opening
     * line rather than free-form history - no separate redo stack is needed here), then immediately
     * replays the book/engine's reply too if that lands off the human's turn, mirroring undo's own
     * pairing. No-op if there is nothing to redo.
     */
    private void redoTrainingMove() {
        trainingFlow.redo();
    }

    private void updateInfoLabel() {
        infoLabel.getStyleClass().remove("move-quality-label");
        if (moveQualityNote != null) {
            infoLabel.getStyleClass().add("move-quality-label");
            infoLabel.setText(moveQualityNote);
        } else if (mode == Mode.PUZZLE && puzzleFlow.puzzle() != null) {
            infoLabel.setText(puzzleInfoText(puzzleFlow.puzzle()));
        } else if (mode == Mode.ENDGAME && endgameRun != null) {
            infoLabel.setText(endgameName(endgameRun.endgame()));
        } else if (mode == Mode.TRAINING && trainingSession != null) {
            // Moves as chess counts them, not half-moves.
            int ply = Math.min(trainingSession.plyIndex(), trainingSession.totalPlies() - 1);
            int shownPly = ply / 2 + 1;
            int totalMoves = (trainingSession.totalPlies() + 1) / 2;
            String name = OpeningNames.drillName(trainingSession.shownLine());
            // The line's length would tell its variation before the board does.
            infoLabel.setText(
                    trainingSession.isLineRevealed()
                            ? Messages.get(
                                    "status_training_progress_format", name, shownPly, totalMoves)
                            : Messages.get("status_training_progress_open_format", name, shownPly));
        } else if (game.isChess960()) {
            // Which of the 960 starting positions this is, so the players can tell what to set up;
            // its number is unknown for e.g. an imported game in progress.
            int number = game.chess960Number();
            infoLabel.setText(
                    number >= 0
                            ? Messages.get("status_chess960_format", number)
                            : Messages.get("status_chess960"));
        } else {
            infoLabel.setText("");
        }
        infoLabel.setVisible(!infoLabel.getText().isEmpty());
    }

    private void clearMoveQualityNote() {
        moveQualityNote = null;
        updateInfoLabel();
    }

    /** On-screen highlight of the trainee's own next expected move, when hints are enabled. */
    private void updateTrainingHint() {
        if (mode == Mode.PUZZLE) {
            // Only the piece to move, not where it goes.
            boardCanvas.setTrainingHint(puzzleFlow.isHumanTurn() ? puzzleHintSquare : null, null);
            hintAlternativesNote = null; // no engine alternatives from a game before
            return;
        }
        if (mode != Mode.TRAINING
                || trainingSession == null
                || trainingSession.isComplete()
                || !trainingSession.isHumanTurnNow()
                || !trainingSession.hintsEnabled()) {
            boardCanvas.setTrainingHint(null, null);
            hintAlternativesNote = null;
            updateNoteLabel();
            return;
        }
        String uci = trainingSession.currentExpectedUci();
        Square from = UciMoves.from(uci);
        Square to = UciMoves.to(uci);
        boardCanvas.setTrainingHint(from, to);
    }

    private void showTrainingCompleteDialog() {
        OpeningLine line = trainingSession.line();
        Side side = trainingSession.humanSide();
        boolean hintsEnabled = trainingSession.hintsEnabled();
        boolean opponentDeviates = trainingSession.opponentDeviates();

        ButtonType repeatType = new ButtonType(Messages.get("action_repeat"));
        ButtonType pickType = new ButtonType(Messages.get("action_pick_opening"));
        ButtonType continueType = new ButtonType(Messages.get("action_continue_free_play"));

        Alert alert = new Alert(Alert.AlertType.NONE);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("dialog_training_complete_title"));
        alert.setHeaderText(null);
        String message =
                Messages.get(
                        "dialog_training_complete_message_format", OpeningNames.displayName(line));
        String counted = trainingResultText(line, side);
        alert.setContentText(counted == null ? message : message + "\n\n" + counted);
        // JavaFX only honors the window's close button (X, Esc) when a button with the
        // CANCEL_CLOSE role exists; none of the three choices has it. Add one but keep it
        // out of sight so the dialog still reads as the same three-way choice - closing
        // simply leaves the finished line on the board.
        alert.getButtonTypes().setAll(repeatType, pickType, continueType, ButtonType.CLOSE);
        Styles.apply(alert.getDialogPane());
        javafx.scene.Node closeButton = alert.getDialogPane().lookupButton(ButtonType.CLOSE);
        closeButton.setVisible(false);
        closeButton.setManaged(false);

        Optional<ButtonType> result = showTracked(alert);
        if (result.isEmpty() || result.get() == ButtonType.CLOSE) {
            return;
        }
        if (result.get() == repeatType) {
            startTraining(line, side, hintsEnabled, opponentDeviates, true);
        } else if (result.get() == pickType) {
            openGameSetupDialog();
        } else if (result.get() == continueType) {
            continueFreePlay(side);
        }
    }

    /**
     * Continues playing from the position the completed line ended at, against Stockfish, Maia, or
     * a second human, instead of resetting - mirrors the Android app's "Continue free play"
     * training-complete option (Android has no Maia opponent yet, so its own version of this dialog
     * still offers only Stockfish/human).
     */
    private record OpponentOption(Opponent opponent, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private void continueFreePlay(Side trainedSide) {
        OpponentOption stockfishOption =
                new OpponentOption(Opponent.STOCKFISH, Messages.get("choice_stockfish"));
        OpponentOption maiaOption = new OpponentOption(Opponent.MAIA, Messages.get("choice_maia"));
        OpponentOption humanOption =
                new OpponentOption(Opponent.HUMAN, Messages.get("choice_human"));
        ChoiceDialog<OpponentOption> dialog =
                new ChoiceDialog<>(stockfishOption, stockfishOption, maiaOption, humanOption);
        dialog.initOwner(stage);
        dialog.setTitle(Messages.get("action_continue_free_play"));
        dialog.setHeaderText(null);
        dialog.setContentText(Messages.get("continue_free_play_prompt"));
        Styles.apply(dialog.getDialogPane());
        Optional<OpponentOption> choice = showTracked(dialog);
        if (choice.isEmpty()) {
            return;
        }
        trainingFlow.stop();
        stopPuzzles();
        trainingSession = null;
        newGameStarted = false;
        gameClock = null;
        humanSide = trainedSide;
        boardCanvas.setTrainingHint(null, null);
        // Explicitly chosen by the user, so it is what the board's NEW GAME button repeats next.
        rememberSetup(
                new GameSetup(
                                choice.get().opponent(),
                                trainedSide,
                                null,
                                // The trainee's own choice for the next drill, not switched on.
                                lastSetup.hintsEnabled(),
                                false,
                                lastSetup.puzzleDifficulty(),
                                lastSetup.opponentDeviates())
                        .withVariations(lastSetup.variations()));
        switch (choice.get().opponent()) {
            case STOCKFISH -> {
                mode = Mode.HUMAN_VS_STOCKFISH;
                strengthSlider.setDisable(false);
                updateStrengthControlsVisibility();
                refresh();
                if (engineReady) {
                    engine.setStrength((int) strengthSlider.getValue());
                }
            }
            case MAIA -> {
                mode = Mode.HUMAN_VS_MAIA;
                strengthSlider.setDisable(true);
                currentMaiaRating = Settings.getMaiaRating();
                updateStrengthControlsVisibility();
                loadMaiaEngine(currentMaiaRating);
                refresh();
            }
            default -> {
                mode = Mode.HUMAN_VS_HUMAN;
                strengthSlider.setDisable(true);
                updateStrengthControlsVisibility();
                refresh();
            }
        }
        maybeStartEngineMove();
    }

    private boolean applyUciToGame(String uci) {
        return applyUciToGame(uci, true);
    }

    /** As {@link #applyUciToGame(String)}; {@code withSound=false} defers the move sound. */
    private boolean applyUciToGame(String uci, boolean withSound) {
        Square from = UciMoves.from(uci);
        Square to = UciMoves.to(uci);
        boolean wasCapture = game.isCapture(from, to);
        searchFlow.recordMoveQualityBaseline();
        if (!game.applyUciMove(uci)) {
            return false;
        }
        boardCanvas.setLastMove(from, to);
        if (withSound) {
            playMoveSound(wasCapture);
        }
        scrollMoveHistoryToEnd = true;
        return true;
    }

    // ---- puzzles ------------------------------------------------------------

    /**
     * The bundled puzzle set, read on first use and kept; null if it cannot be read, which only a
     * broken build could cause.
     */
    private PuzzleRepository puzzleRepository() {
        if (puzzles == null) {
            try (InputStream in = GameController.class.getResourceAsStream("puzzles/puzzles.csv")) {
                if (in == null) {
                    throw new FileNotFoundException("puzzles/puzzles.csv");
                }
                puzzles = PuzzleRepository.load(in);
            } catch (IOException | IllegalArgumentException e) {
                LOG.log(Level.WARNING, "Could not load the puzzles", e);
                return null;
            }
        }
        return puzzles;
    }

    private void startPuzzles() {
        if (puzzleRepository() == null) {
            showError(Messages.get("error_puzzles_unavailable"));
            return;
        }
        if (puzzleSession.isPractising()) {
            puzzleFlow.stop(); // a practised mistake is never rated
            puzzleSession.leave();
        }
        searchFlow.abandonPendingSearches();
        trainingFlow.stop();
        trainingSession = null;
        newGameStarted = false;
        gameClock = null;
        mode = Mode.PUZZLE;
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        if (pegasusBridge != null) {
            pegasusBridge.setResting(true); // puzzles do not use the board: it asks for nothing
            pegasusBridge.resetForNewGame(); // clears a guide left over from the last game
        }
        if (!resumeWaitingPuzzle()) {
            nextPuzzle();
        }
    }

    /**
     * Puts back the puzzle left unsolved for another mode ({@link #stopPuzzles}), where it was and
     * still unrated; false if there is none (or it is no longer in the set).
     */
    private boolean resumeWaitingPuzzle() {
        PuzzleFlow.Progress waiting = Settings.getWaitingPuzzle();
        if (waiting == null) {
            return false;
        }
        Settings.setWaitingPuzzle(null);
        PuzzleRepository repository = puzzleRepository();
        Puzzle puzzle = repository == null ? null : repository.byId(waiting.puzzleId());
        if (puzzle == null) {
            return false;
        }
        cancelNextPuzzleTimer();
        puzzleSession.puzzleStarted();
        prepareBoardForPuzzle(puzzle);
        return puzzleFlow.resume(puzzle, waiting.ply(), waiting.failed());
    }

    /**
     * Picks a puzzle near the trainee's rating - shifted by the difficulty chosen in New Game - and
     * not one played lately, and sets it up.
     */
    private void nextPuzzle() {
        cancelNextPuzzleTimer();
        if (puzzleSession.isPractising()) {
            puzzleFlow.abandon(); // a practised mistake is never rated
            nextMistake();
            return;
        }
        // A puzzle skipped unsolved counts as lost; the change of the rating that brings stays in
        // sight on the next puzzle's line, the change of a finished one does not.
        puzzleSession.puzzleStarted();
        puzzleFlow.abandon();
        PuzzleRepository repository = puzzleRepository();
        Puzzle puzzle =
                repository == null
                        ? null
                        : puzzleSession.pickPuzzle(
                                repository.all(),
                                lastSetup.puzzleDifficulty(),
                                ThreadLocalRandom.current());
        if (puzzle == null) {
            return;
        }
        prepareBoardForPuzzle(puzzle);
        puzzleFlow.start(puzzle); // sets the position up, refreshes, schedules the first move
    }

    /** Puts {@code puzzle} on the board and lets its flow begin. */
    private void setUpPuzzle(Puzzle puzzle) {
        puzzleSession.puzzleStarted();
        prepareBoardForPuzzle(puzzle);
        puzzleFlow.start(puzzle); // sets the position up, refreshes, schedules the first move
    }

    /** The board turned to the side {@code puzzle} is played with, nothing marked on it. */
    private void prepareBoardForPuzzle(Puzzle puzzle) {
        searchFlow.abandonPendingSearches();
        puzzleHintSquare = null;
        humanSide = puzzle.humanSide();
        boardFlipped = humanSide == Side.BLACK;
        boardCanvas.setFlipped(boardFlipped);
        boardCanvas.setLastMove(null, null);
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
    }

    /**
     * Leaves puzzles for another mode, a PGN import or the trainer. A puzzle left unsolved waits,
     * unrated, as after quitting: the next start of puzzles puts it back ({@link
     * #resumeWaitingPuzzle}). Leaving practice this way drops the game it came from: something else
     * was chosen.
     */
    private void stopPuzzles() {
        cancelNextPuzzleTimer();
        if (!puzzleSession.isPractising()) {
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            if (progress != null) {
                Settings.setWaitingPuzzle(progress);
                puzzleFlow.stop();
            }
        }
        puzzleFlow.abandon();
        puzzleSession.leave();
        puzzleHintSquare = null;
    }

    // ---- practising the mistakes of a game ----------------------------------------------------

    /** The analysis marks of the game whose mistakes are practised, for the way back. */
    private MoveNotes notesBeforePractice;

    /**
     * Practises {@code mistakes} of the game just analysed, one after the other, as puzzles (see
     * {@link MistakePractice}); afterwards {@link #returnToGame} puts the game back as it was.
     */
    private void startMistakePractice(List<MistakePractice.Mistake> mistakes) {
        checkClock();
        if (gameClock != null) {
            gameClock.pause(System.nanoTime() / 1_000_000); // practice takes no time of the game
        }
        notesBeforePractice = moveNotes.copy();
        puzzleSession.startPractice(
                new PuzzleSession.Practice<>(
                        mistakes,
                        game.snapshot(),
                        isGameOver(),
                        mode,
                        humanSide,
                        boardFlipped,
                        newGameStarted));
        searchFlow.abandonPendingSearches();
        trainingFlow.stop();
        trainingSession = null;
        mode = Mode.PUZZLE;
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        if (pegasusBridge != null) {
            pegasusBridge.setResting(true); // practice does not use the board
            pegasusBridge.resetForNewGame(); // puzzles leave the board alone
        }
        nextPuzzle();
    }

    /** The next mistake, or back to the game after the last one. */
    private void nextMistake() {
        Puzzle puzzle = puzzleSession.nextMistake();
        if (puzzle == null) {
            returnToGame();
            return;
        }
        setUpPuzzle(puzzle);
    }

    /** Ends practice and puts the game it came from back, with its opponent and colours. */
    private void returnToGame() {
        cancelNextPuzzleTimer();
        puzzleFlow.stop();
        PuzzleSession.Practice<Mode> session = puzzleSession.endPractice();
        puzzleHintSquare = null;
        game.restore(session.game());
        if (notesBeforePractice != null) {
            // Back on the game: its analysis marks with it.
            moveNotes.restore(notesBeforePractice);
            notesBeforePractice = null;
        }
        mode = session.mode();
        humanSide = session.side();
        boardFlipped = session.flipped();
        boardCanvas.setFlipped(boardFlipped);
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
        String lastMove = game.lastMoveUci();
        if (lastMove == null) {
            boardCanvas.setLastMove(null, null);
        } else {
            boardCanvas.setLastMove(UciMoves.from(lastMove), UciMoves.to(lastMove));
        }
        newGameStarted = session.newGameStarted();
        strengthSlider.setDisable(mode != Mode.HUMAN_VS_STOCKFISH);
        updateStrengthControlsVisibility();
        if (pegasusBridge != null) {
            // Straight to the game's position, never through the starting one: the board wakes
            // up (refresh) checked against what is on the screen, and lights nothing else.
            pegasusBridge.syncBoardToPosition(game.toFen());
        }
        scrollMoveHistoryToEnd = true;
        // Its game-over dialog was already seen.
        markGameOverAlertSeen();
        // The game's position first, while the board still rests: waking up in refresh it is
        // checked against that, never for a moment against the starting position.
        syncPegasusPosition();
        refresh();
        maybeStartEngineMove();
    }

    private void cancelNextPuzzleTimer() {
        if (nextPuzzleTimer != null) {
            nextPuzzleTimer.stop();
            nextPuzzleTimer = null;
        }
    }

    /**
     * A move chosen on screen in a puzzle. The flow applies it itself, right or wrong; this only
     * asks for the promotion piece first.
     */
    private void onPuzzleMoveChosen(Square from, Square to) {
        if (!puzzleFlow.isHumanTurn()) {
            return;
        }
        String uci =
                from.toString().toLowerCase(Locale.ROOT) + to.toString().toLowerCase(Locale.ROOT);
        if (game.isPromotion(from, to)) {
            Piece promotion = askPromotionPiece(game.sideToMove());
            if (promotion == null) {
                refresh();
                return;
            }
            uci += promotionSuffix(promotion.getPieceType());
        }
        boardCanvas.clearSelection();
        // The hint stays marked after a wrong move, which is taken back: it was paid for, and
        // Hint cannot be asked again for this move.
        Square hinted = puzzleHintSquare;
        puzzleHintSquare = null;
        PuzzleFlow.MoveResult result = puzzleFlow.onUserMove(uci);
        if (result == PuzzleFlow.MoveResult.WRONG) {
            puzzleHintSquare = hinted;
        }
        if (result != PuzzleFlow.MoveResult.CORRECT) {
            refresh();
        }
    }

    private static String promotionSuffix(PieceType type) {
        return switch (type) {
            case ROOK -> "r";
            case BISHOP -> "b";
            case KNIGHT -> "n";
            default -> "q";
        };
    }

    /** Marks the piece the line moves next; the puzzle then counts as not solved. */
    private void showPuzzleHint() {
        String uci = puzzleFlow.hint();
        if (uci != null) {
            puzzleHintSquare = UciMoves.from(uci);
            refresh();
        }
    }

    private String puzzleStatusText() {
        switch (puzzleSession.feedback(puzzleFlow)) {
            case CORRECT_MOVE:
                return Messages.get("status_puzzle_correct");
            case PUZZLE_STARTING:
                // The opponent's move comes first: say whose side the trainee plays.
                Puzzle starting = puzzleFlow.puzzle();
                if (starting != null && puzzleSession.practice() == null) {
                    return Messages.get(
                            starting.humanSide() == Side.WHITE
                                    ? "status_puzzle_you_play_white"
                                    : "status_puzzle_you_play_black");
                }
                break;
            default:
                break;
        }
        return Messages.get(
                switch (puzzleSession.status(puzzleFlow, game.sideToMove())) {
                    case FIND_MOVE_WHITE -> "status_puzzle_find_move_white";
                    case FIND_MOVE_BLACK -> "status_puzzle_find_move_black";
                    case WRONG_MOVE -> "status_puzzle_wrong";
                    case SHOWING_SOLUTION -> "status_puzzle_solution";
                    case SOLVED -> "status_puzzle_solved";
                    case FINISHED -> "status_puzzle_finished";
                    case MISTAKE_PRACTISED -> "status_mistake_practised";
                    case PRACTICE_DONE -> "status_practice_done";
                    case WHITE_TO_MOVE -> "status_white_to_move";
                    case BLACK_TO_MOVE -> "status_black_to_move";
                });
    }

    /** The puzzle's rating and the trainee's, with the change once the puzzle is rated. */
    private String puzzleInfoText(Puzzle puzzle) {
        PuzzleSession.Practice<Mode> practice = puzzleSession.practice();
        if (practice != null) {
            MistakePractice.Mistake mistake = practice.current();
            return Messages.get(
                    "practice_info_format",
                    practice.number(),
                    practice.count(),
                    mistake.moveLabel(),
                    LocalNotation.san(mistake.playedSan()));
        }
        int rating = puzzleSession.rating().rating();
        Integer delta = puzzleSession.ratingDelta();
        if (delta == null) {
            String info = Messages.get("puzzle_info_format", puzzle.rating(), rating);
            return puzzleSession.isResumedAsLost(puzzleFlow)
                    ? info + " · " + Messages.get("puzzle_counts_as_lost")
                    : info;
        }
        return Messages.get(
                "puzzle_info_rated_format",
                puzzle.rating(),
                rating,
                String.format(Locale.ROOT, "%+d", delta));
    }

    private void updatePuzzleControls() {
        boolean puzzleMode = mode == Mode.PUZZLE;
        puzzleBox.setVisible(puzzleMode);
        updateUndoRedoButtons(); // none inside a puzzle
        if (!puzzleMode) {
            return;
        }
        showSolutionButton.setDisable(!puzzleFlow.canShowSolution());
        nextPuzzleButton.setDisable(!puzzleSession.canGoNext(puzzleFlow.state()));
        nextPuzzleButton.setText(
                Messages.get(
                        switch (puzzleSession.nextAction()) {
                            case NEXT_PUZZLE -> "action_next_puzzle";
                            case NEXT_MISTAKE -> "action_next_mistake";
                            case BACK_TO_GAME -> "action_back_to_game";
                        }));
    }

    // ---- PGN ----------------------------------------------------------------

    /**
     * A file with more than one game (tournament/opening database) is offered as a pick list
     * instead of silently importing whatever chesslib happens to parse first - see {@link
     * PgnGames#splitGames}, a cheap header-only scan that doesn't pay chesslib's full per-game
     * parse cost just to build the list. Ported from the Android app's {@code
     * MainActivity.onPgnFileSelected}/{@code showPgnGameSelectionDialog}.
     */
    private void importPgn() {
        cancelNextPuzzleTimer(); // the file chooser runs the event loop, and the timer with it
        if (!confirmReplacingGame()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.get("action_import_pgn"));
        chooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(Messages.get("pgn_file_filter"), "*.pgn"));
        java.io.File file = Trial.showOpenDialog(chooser, stage);
        if (file == null) {
            return;
        }
        Path path = file.toPath();
        // Read, decoded and split off the FX thread: a large file would hold up the window.
        Thread reader =
                new Thread(
                        () -> {
                            PgnFile read = readPgnFile(path);
                            Platform.runLater(() -> onPgnFileRead(file, read));
                        },
                        "pgn-import");
        reader.setDaemon(true);
        reader.start();
    }

    /**
     * The largest PGN file imported, as in the Android app: far more than any single game, and a
     * game database of that size is no file to pick one game from.
     */
    private static final long PGN_IMPORT_MAX_BYTES = 16L * 1024 * 1024;

    /**
     * What the import thread made of a file: its games' texts, and for a file with a single game
     * that game loaded (null if it does not load); or why it could not be read.
     */
    private record PgnFile(
            List<String> games, ChessGame single, String failureKey, String failureDetail) {}

    private static PgnFile readPgnFile(Path path) {
        try {
            if (Files.size(path) > PGN_IMPORT_MAX_BYTES) {
                return new PgnFile(null, null, "pgn_import_too_large", null);
            }
            String text = readPgnText(path);
            List<String> games = PgnGames.splitGames(text);
            if (games.size() > 1) {
                return new PgnFile(games, null, null, null);
            }
            ChessGame imported = new ChessGame();
            return new PgnFile(List.of(text), imported.loadPgn(text) ? imported : null, null, null);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            LOG.log(Level.WARNING, "Could not read the PGN", e);
            return new PgnFile(null, null, "error_read_file_format", fileErrorReason(e, path));
        }
    }

    private void onPgnFileRead(java.io.File file, PgnFile read) {
        if (read.failureKey() != null) {
            showError(
                    read.failureDetail() == null
                            ? Messages.get(read.failureKey())
                            : Messages.get(read.failureKey(), file, read.failureDetail()));
            return;
        }
        if (read.games().size() > 1) {
            showPgnGameSelectionDialog(read.games());
        } else if (read.single() == null) {
            showError(pgnFailureMessage(read.games().get(0)));
        } else {
            finishPgnImport(read.single());
        }
    }

    /**
     * True to go on with replacing the game: at once, or - while a game is going on that would be
     * lost - once the player confirmed it.
     */
    private boolean confirmReplacingGame() {
        // Also a game stepped back to an earlier position: its moves ahead would be lost too.
        boolean inProgress =
                !isDrillMode() && game.totalPlyCount() > 0 && (game.canRedo() || !isGameOver());
        if (!inProgress) {
            return true;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("dialog_replace_game_title"));
        alert.setHeaderText(null);
        alert.setContentText(Messages.get("dialog_replace_game_message"));
        ButtonType replace =
                new ButtonType(Messages.get("action_replace"), ButtonBar.ButtonData.OK_DONE);
        alert.getButtonTypes().setAll(replace, ButtonType.CANCEL);
        Styles.apply(alert.getDialogPane());
        return showTracked(alert).filter(choice -> choice == replace).isPresent();
    }

    /** The text of a PGN file, whatever its encoding; see {@link PgnText#decode}. */
    private static String readPgnText(Path path) throws IOException {
        return PgnText.decode(Files.readAllBytes(path));
    }

    private static final Pattern FEN_TAG = Pattern.compile("\\[FEN\\s+\"([^\"]*)\"\\]");
    private static final Pattern CHESS960_TAG =
            Pattern.compile(
                    "\\[Variant\\s+\"\\s*(?:chess\\s*960|fischer\\s*r?andom)\\s*\"\\]",
                    Pattern.CASE_INSENSITIVE);

    /**
     * Why a game would not load: a starting position nobody can play from says so, anything else is
     * an unreadable file.
     */
    private static String pgnFailureMessage(String pgn) {
        Matcher fen = FEN_TAG.matcher(pgn);
        if (fen.find()) {
            if (!ChessGame.isReadableFen(fen.group(1).trim())) {
                return Messages.get("pgn_fen_unreadable");
            }
            try {
                if (!ChessGame.isPlayable(fen.group(1).trim(), CHESS960_TAG.matcher(pgn).find())) {
                    return Messages.get("pgn_position_invalid");
                }
            } catch (RuntimeException e) {
                return Messages.get("pgn_position_invalid");
            }
        }
        return Messages.get("pgn_import_failed");
    }

    record PgnGameOption(int index, String summary) {
        @Override
        public String toString() {
            // As text: a number would be grouped ("1,000.") in a file of a thousand games.
            return Messages.get("pgn_game_option_format", String.valueOf(index + 1), summary);
        }
    }

    /** The width of the game list in the dialog for a file of several games. */
    private static final double PGN_PICKER_WIDTH = 420;

    static List<PgnGameOption> pgnGameOptions(List<String> games) {
        // Numbered entries tell games that read the same apart: no "[2]" as in summarizeAll.
        List<PgnGameOption> options = new ArrayList<>(games.size());
        for (int i = 0; i < games.size(); i++) {
            options.add(new PgnGameOption(i, PgnGames.summarize(games.get(i))));
        }
        return List.copyOf(options);
    }

    private void showPgnGameSelectionDialog(List<String> games) {
        List<PgnGameOption> options = pgnGameOptions(games);
        ListView<PgnGameOption> list = new ListView<>();
        list.getItems().setAll(options);
        list.setPrefSize(PGN_PICKER_WIDTH, 220);
        list.setCellFactory(
                view ->
                        new ListCell<>() {
                            @Override
                            protected void updateItem(PgnGameOption option, boolean empty) {
                                super.updateItem(option, empty);
                                setText(empty || option == null ? null : option.toString());
                            }
                        });
        TextArea summary = new TextArea(options.get(0).summary());
        summary.setEditable(false);
        summary.setWrapText(true);
        summary.setPrefWidth(PGN_PICKER_WIDTH);
        summary.setPrefRowCount(4);
        list.getSelectionModel().selectFirst();
        list.getSelectionModel()
                .selectedItemProperty()
                .addListener(
                        (obs, previous, selected) -> {
                            if (selected != null) {
                                summary.setText(selected.summary());
                            }
                        });

        Label previewLabel = new Label(Messages.get("pgn_select_game_preview"));
        Label message = new Label(Messages.get("pgn_select_game_message"));
        // Wrapped, not cut off: the German sentence is longer than the list is wide.
        message.setWrapText(true);
        message.setMinHeight(Region.USE_PREF_SIZE);
        VBox content = new VBox(8, message, list, previewLabel, summary);
        content.setPrefWidth(PGN_PICKER_WIDTH);

        Dialog<PgnGameOption> dialog = new Dialog<>();
        dialog.initOwner(stage);
        dialog.setTitle(Messages.get("pgn_select_game_title"));
        dialog.setHeaderText(null);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Styles.apply(dialog.getDialogPane());
        dialog.setResultConverter(
                buttonType ->
                        buttonType == ButtonType.OK
                                ? list.getSelectionModel().getSelectedItem()
                                : null);
        showTracked(dialog).ifPresent(option -> importPgnGame(games.get(option.index())));
    }

    /** One game picked from a file with several. */
    private void importPgnGame(String pgnText) {
        // Loaded aside first: a game that does not load leaves everything as it was - the game,
        // a puzzle (not rated for it) or the practice of a game's mistakes.
        ChessGame imported = new ChessGame();
        if (!imported.loadPgn(pgnText)) {
            showError(pgnFailureMessage(pgnText));
            return;
        }
        finishPgnImport(imported);
    }

    /** Replaces the game with {@code imported}, a game loaded from a PGN file. */
    private void finishPgnImport(ChessGame imported) {
        if (puzzleSession.isPractising()) {
            // Practice ends for an import, back on the game it came from, which the import then
            // replaces.
            returnToGame();
        }
        searchFlow.abandonPendingSearches();
        game.restore(imported.snapshot());
        trainingFlow.stop();
        stopPuzzles();
        trainingSession = null;
        newGameStarted = false;
        gameClock = null;
        mode = Mode.HUMAN_VS_HUMAN;
        // A game that was over in the file is shown as such, without the game-over dialog. Asked
        // only now: in the mode left, an endgame's rules would judge the imported game.
        markGameOverAlertSeen();
        humanSide = Side.WHITE;
        boardFlipped = false;
        boardCanvas.setFlipped(false);
        boardCanvas.setLastMove(null, null);
        boardCanvas.setTrainingHint(null, null);
        boardCanvas.clearSelection();
        strengthSlider.setDisable(true);
        updateStrengthControlsVisibility();
        if (engineReady) {
            engine.newGame();
        }
        if (pegasusBridge != null) {
            pegasusBridge.resetForNewGame();
        }
        scrollMoveHistoryToEnd = true;
        refresh();
        syncPegasusPosition();
        if (imported.pgnReadInPart()) {
            // A comment or variation left open: the moves after it are not on the board.
            showInfo(Messages.get("pgn_read_in_part_title"), Messages.get("pgn_read_in_part"));
        }
    }

    private void exportPgn() {
        cancelNextPuzzleTimer(); // else the next puzzle could be exported instead of this one
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Messages.get("action_export_pgn"));
        chooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(Messages.get("pgn_file_filter"), "*.pgn"));
        // In the language of the app, as the rest of the save dialog.
        chooser.setInitialFileName(Messages.get("pgn_file_name"));
        java.io.File file = Trial.showSaveDialog(chooser, stage);
        if (file == null) {
            return;
        }
        String white;
        String black;
        if (mode == Mode.HUMAN_VS_STOCKFISH) {
            String you = Messages.get("pgn_you");
            String stockfish = Messages.get("choice_stockfish");
            white = humanSide == Side.WHITE ? you : stockfish;
            black = humanSide == Side.WHITE ? stockfish : you;
        } else if (mode == Mode.HUMAN_VS_MAIA) {
            String you = Messages.get("pgn_you");
            String maia = "Maia " + currentMaiaRating; // a proper noun + a number, not localized
            white = humanSide == Side.WHITE ? you : maia;
            black = humanSide == Side.WHITE ? maia : you;
        } else {
            white = Messages.get("color_white");
            black = Messages.get("color_black");
        }
        try {
            Files.writeString(
                    Path.of(file.toURI()),
                    hasClock()
                            ? game.toFullPgn(
                                    white, black, gameClock.control(), gameClock.forfeitResult())
                            : game.toFullPgn(white, black),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            showError(
                    Messages.get(
                            "error_write_file_format", file, fileErrorReason(e, file.toPath())));
        }
    }

    /**
     * Why a file could not be read or written, in the app's language: the exceptions' own messages
     * are the path again or the system's English.
     */
    private static String fileErrorReason(Throwable e, Path path) {
        if (Files.isDirectory(path)) {
            return Messages.get("file_error_folder");
        }
        if (e instanceof java.nio.file.AccessDeniedException
                || e instanceof java.nio.file.ReadOnlyFileSystemException) {
            return Messages.get("file_error_no_permission");
        }
        if (e instanceof java.nio.file.NoSuchFileException
                || e instanceof java.io.FileNotFoundException) {
            // Writing a file that is not there yet is normal; its folder missing is not.
            Path folder = path.toAbsolutePath().getParent();
            return Messages.get(
                    folder != null && !Files.isDirectory(folder)
                            ? "file_error_no_folder"
                            : "file_error_not_found");
        }
        if (e instanceof OutOfMemoryError) {
            return Messages.get("pgn_import_too_large");
        }
        return Messages.get("file_error_other");
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(stage);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        Styles.apply(alert.getDialogPane());
        showTracked(alert);
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle(Messages.get("dialog_error_title"));
        alert.setHeaderText(null);
        alert.setContentText(message);
        Styles.apply(alert.getDialogPane());
        showTracked(alert);
    }

    // ---- engine lifecycle -----------------------------------------------------

    private void startEngine() {
        try {
            engineLocation = StockfishLocator.locate();
        } catch (IOException e) {
            onStockfishFailed(e);
            return;
        }
        engine = new StockfishEngine(engineLocation.exe().getAbsolutePath(), Platform::runLater);
        engine.setListener(this);
        searchFlow.setEngine(engine);
        engine.start();
    }

    void shutdown() {
        clockTicker.stop();
        saveGame();
        if (engine != null) {
            engine.shutdown();
        }
        if (maiaEngine != null) {
            maiaEngine.shutdown();
        }
        stopAskingMaia();
        if (pegasusBridge != null) {
            pegasusBridge.shutdown();
        }
    }

    // ---- Trial runs (see Trial) -------------------------------------------------------------

    /** The board the trial clicks on, as a player does. */
    BoardCanvas trialBoard() {
        return boardCanvas;
    }

    /** The menus behind buttons, by the button's name, for the trial's {@code menu} command. */
    Map<String, ContextMenu> trialMenus() {
        return Map.of(moreButton.getAccessibleText(), moreMenu);
    }

    /**
     * The trial's {@code endgame} command: endgame training with the endgame kept under {@code
     * key}, from {@code fen} (the trainee to move) or, without one, from a new position.
     */
    String trialEndgame(String key, String fen) {
        Endgame endgame = Endgame.fromKey(key);
        if (endgame == null) {
            throw new IllegalArgumentException("no endgame " + key);
        }
        EndgameRun run = null;
        if (fen != null) {
            run = new EndgameRun(endgame, fen); // refuses a position that cannot be played
        }
        rememberSetup(GameSetup.of(Opponent.ENDGAME, lastSetup.side()));
        endgameChoice = endgame;
        Settings.setLastEndgame(endgame);
        leaveForEndgame();
        setUpEndgame(run == null ? newEndgameRun() : run, null, false);
        showEndgame();
        return "endgame " + endgame.key() + " from " + game.startFen();
    }

    /** What the main window shows and what the game is, for the trial's state file. */
    /** The clock for a trial's state: "none", or both sides' time in ms, running and flagged. */
    private String trialClock() {
        if (!hasClock()) {
            return "none";
        }
        long now = System.nanoTime() / 1_000_000;
        return gameClock.control().key()
                + ", white "
                + gameClock.remaining(Side.WHITE, now)
                + " ms, black "
                + gameClock.remaining(Side.BLACK, now)
                + " ms, running "
                + (gameClock.running() == null ? "none" : gameClock.running())
                + ", flagged "
                + (gameClock.flagged() == null ? "none" : gameClock.flagged())
                + (stage.isIconified() ? ", window minimized" : "");
    }

    Map<String, String> trialState() {
        Map<String, String> state = new LinkedHashMap<>();
        state.put("mode", mode.name());
        state.put(
                "opponent",
                switch (mode) {
                    case HUMAN_VS_STOCKFISH -> "Stockfish " + (int) strengthSlider.getValue();
                    case HUMAN_VS_MAIA -> "Maia " + currentMaiaRating;
                    case HUMAN_VS_HUMAN -> "none (two players)";
                    case TRAINING, PUZZLE -> "-";
                    case ENDGAME -> "Stockfish at full strength";
                });
        state.put("player", humanSide.name().toLowerCase(Locale.ROOT));
        state.put("fen", game.toFen());
        state.put("start", game.startFen() + (game.isChess960() ? " (Chess960)" : ""));
        state.put("moves", game.toFullSan());
        state.put("ply", game.moveCount() + " of " + game.totalPlyCount());
        state.put("tomove", game.sideToMove().name().toLowerCase(Locale.ROOT));
        String outcome;
        if (game.isCheckmate()) {
            outcome =
                    "checkmate, " + (game.sideToMove() == Side.WHITE ? "black" : "white") + " wins";
        } else if (game.isStalemate()) {
            outcome = "stalemate";
        } else if (game.isDraw()) {
            outcome = "draw (" + game.drawReason() + ")";
        } else {
            outcome = game.isCheck() ? "ongoing, check" : "ongoing";
        }
        state.put("outcome", outcome);
        state.put(
                "engine",
                (engineReady ? "ready" : engineFailed ? "failed" : "starting")
                        + (waitingForEngineMove ? ", thinking" : "")
                        + (searchFlow.isPostGameAnalysisRunning()
                                ? ", analysing "
                                        + searchFlow.postGamePositionsDone()
                                        + "/"
                                        + searchFlow.postGamePositionsTotal()
                                : ""));
        state.put(
                "maia",
                (maiaReady ? "ready" : maiaFailed ? "failed" : "not loaded")
                        + (loadedMaiaRating > 0 ? " (" + loadedMaiaRating + ")" : ""));
        state.put("strength", strengthLabel.isVisible() ? strengthLabel.getText() : "hidden");
        state.put("maiarating", maiaRatingLabel.isVisible() ? maiaRatingLabel.getText() : "hidden");
        state.put("clock", trialClock());
        state.put("status", statusLabel.getText());
        state.put("info", infoLabel.isVisible() ? infoLabel.getText() : "");
        state.put("note", noteLabel.isVisible() ? noteLabel.getText() : "");
        state.put(
                "evaluation",
                !evaluationCheckbox.isVisible()
                        ? "hidden"
                        : evaluationEnabled ? "on " + evaluationLabel.getText() : "off");
        Square hintFrom = boardCanvas.hintFrom();
        Square hintTo = boardCanvas.hintTo(); // null when only a square is marked (puzzles)
        state.put(
                "hint",
                hintFrom == null
                        ? "-"
                        : hintFrom.value().toLowerCase(Locale.ROOT)
                                + (hintTo == null ? "" : hintTo.value().toLowerCase(Locale.ROOT))
                                + (hintAlternativesNote == null ? "" : " " + hintAlternativesNote));
        Square selected = boardCanvas.selected();
        state.put(
                "board",
                (boardFlipped ? "flipped" : "white at the bottom")
                        + (boardCanvas.isInteractive() ? "" : ", not interactive")
                        + (selected == null
                                ? ""
                                : ", selected " + selected.value().toLowerCase(Locale.ROOT)));
        state.put(
                "buttons",
                buttonState("newgame", newGameButton)
                        + buttonState(" undo", undoButton)
                        + buttonState(" redo", redoButton)
                        + buttonState(" hint", hintButton)
                        + buttonState(" flip", flipBoardButton));
        state.put(
                "endgame",
                endgameChoice.key()
                        + (mode == Mode.ENDGAME && endgameRun != null
                                ? " "
                                        + endgameResult()
                                        + " left "
                                        + endgameRun.movesLeftToHold(game)
                                : " none")
                        + " | mastered "
                        + endgameProgress.key());
        if (puzzleFlow.isActive() || mode == Mode.PUZZLE) {
            Puzzle puzzle = puzzleFlow.puzzle();
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            state.put(
                    "puzzle",
                    (puzzle == null ? "none" : puzzle.id() + " rated " + puzzle.rating())
                            + ", "
                            + puzzleFlow.state()
                            + (progress == null ? "" : ", ply " + progress.ply())
                            + (puzzleFlow.isFailed() ? ", failed" : "")
                            + (puzzleSession.isPractising() ? ", practising mistakes" : ""));
        }
        TrainingSession session = trainingFlow.session();
        if (session != null) {
            state.put(
                    "training",
                    session.line().id()
                            + " ("
                            + OpeningNames.displayName(session.line())
                            + "), "
                            + session.humanSide().name().toLowerCase(Locale.ROOT)
                            + ", ply "
                            + session.plyIndex()
                            + "/"
                            + session.totalPlies()
                            + (session.hintsEnabled() ? ", hints" : "")
                            + (session.opponentDeviates() ? ", deviates" : "")
                            + (trainingFlow.result() == null ? "" : ", " + trainingFlow.result()));
        }
        PuzzleRating rating = puzzleSession.rating();
        TrainingProgress progress = trainingFlow.progress();
        int solid = 0;
        int tried = 0;
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : Side.values()) {
                TrainingProgress.Summary summary =
                        progress.summary(opening, side, lastSetup.variations());
                solid += summary.solid();
                tried += summary.tried();
            }
        }
        state.put(
                "progress",
                "puzzle rating "
                        + rating.rating()
                        + " ("
                        + rating.played()
                        + " played), opening lines solid "
                        + solid
                        + ", tried "
                        + tried);
        state.put("lastsetup", String.valueOf(lastSetup));
        state.put(
                "physicalboard",
                pegasusBridge == null
                        ? "none"
                        : boardType.key() + " " + pegasusBridge.getConnectionState());
        return state;
    }

    private static String buttonState(String name, ButtonBase button) {
        return name + (button.isDisabled() ? " off" : " on");
    }

    // ---- EngineListener -------------------------------------------------------

    // ---- EngineSearchFlow.Host -------------------------------------------------

    @Override
    public boolean isEngineReady() {
        return engineReady;
    }

    @Override
    public boolean isTrainingMode() {
        // No evaluation, engine hints or move grades in puzzles either: they would give it away.
        return isDrillMode();
    }

    @Override
    public boolean isEvaluationEnabled() {
        return evaluationEnabled;
    }

    @Override
    public boolean isBoardInteractive() {
        return isBoardInteractiveNow();
    }

    @Override
    public boolean isEngineAboutToMove() {
        // Skipped only when Stockfish is the paired engine and it's about to search for its own
        // reply move anyway (#maybeStartEngineMove) - EngineSearchFlow evaluates the position
        // right before that search, for the evaluation display and move-quality grading, so a
        // second, redundant search here would be wasted. HUMAN_VS_MAIA doesn't get that for free:
        // Maia's own move-generation
        // never touches this Stockfish instance at all, and its reply is a near-instant single
        // forward pass with no search - without #scheduleMaiaMove's deliberate humanlike pause
        // there'd be no time for a fresh analysis search to produce anything before the position
        // moved on. With that pause now in place there's genuine idle wall-clock time, so this
        // search always runs for HUMAN_VS_MAIA too - which is what lets EngineSearchFlow
        // grade the human's move (blunder/mistake/inaccuracy) in Maia games as well, not just
        // Stockfish ones. The analysis search (1.5s) outlasts #scheduleMaiaMove's pause (max
        // 1.4s), so it is engine.stop()'d by the next one (started for the post-reply position)
        // before finishing - same "stopped and superseded" pattern already used everywhere else
        // searches chain here, and harmless: the flow grades the move when Maia's reply is
        // applied, from what the search has found by then.
        return mode == Mode.HUMAN_VS_STOCKFISH && isEngineDueToMove();
    }

    @Override
    public Side autoMoveSide() {
        return isPairedEngineMode() ? humanSide.flip() : null;
    }

    @Override
    public void restoreEngineStrength() {
        if (mode == Mode.ENDGAME) {
            engine.setFullStrength(); // an endgame is learnt against the best defence
        } else {
            engine.setStrength((int) strengthSlider.getValue());
        }
    }

    @Override
    public void onEngineMove(String uci) {
        waitingForEngineMove = false;
        if (uci == null) {
            refresh();
            return;
        }
        if (!game.isLegalUci(uci)) {
            onEngineError(
                    new java.io.IOException("Stockfish sent a move that is not legal: " + uci));
            return;
        }
        applyEngineReply(uci);
    }

    @Override
    public void onHint(String bestMoveUci) {
        if (bestMoveUci != null && !game.isLegalUci(bestMoveUci)) {
            onEngineError(
                    new java.io.IOException(
                            "Stockfish sent a hint that is not legal: " + bestMoveUci));
            return;
        }
        if (bestMoveUci != null) {
            showHint(bestMoveUci);
        }
        showHintAlternatives();
    }

    @Override
    public void onHintAvailabilityChanged() {
        updateHintButtonState();
    }

    @Override
    public void onEvaluation(int whiteRelativeCp) {
        evaluationLabel.setText(LocalNotation.signedPawns(whiteRelativeCp / 100.0));
        noteScore(new MoveNotes.Score(false, whiteRelativeCp));
    }

    @Override
    public void onEvaluationMate(int whiteRelativeMateIn) {
        String side = Messages.get(whiteRelativeMateIn >= 0 ? "color_white" : "color_black");
        evaluationLabel.setText(
                Messages.get("evaluation_mate_format", Math.abs(whiteRelativeMateIn), side));
        noteScore(new MoveNotes.Score(true, whiteRelativeMateIn));
    }

    /** The scores and grades shown beside the moves of the game. */
    private final MoveNotes moveNotes = new MoveNotes();

    /** Keeps the score of the position on the board for the move history. */
    private void noteScore(MoveNotes.Score score) {
        if (!isDrillMode() && moveNotes.recordLive(game.moveCount(), score)) {
            updateMoveHistory();
        }
    }

    @Override
    public void onPostGameProgress() {
        updateNoteLabel();
    }

    @Override
    public void onPostGameReport(List<String> uciMoves, List<Integer> evals) {
        showPostGameReport(uciMoves, evals);
        if (!isGameOver()) {
            // The game was still live when the analysis started, and starting it cancelled
            // whatever live engine-move/eval search was in flight. Resume it the same way a new
            // game kicks the engine off: a plain refresh (board interactivity, live eval) plus an
            // explicit engine-move trigger, since the refresh itself never starts one.
            refresh();
            maybeStartEngineMove();
        }
    }

    @Override
    public void onSearchesAbandoned() {
        waitingForEngineMove = false;
        stopAskingMaia();
        heldEngineMoveUci = null;
        engineMoveSoundPending = false;
        stopPendingMaiaMove();
        clearMoveQualityNote();
        updateNoteLabel();
    }

    @Override
    public void onUciOk() {
        try {
            String netPath =
                    NnueAssets.extractIfNeeded(
                            path -> {
                                throw new FileNotFoundException(
                                        "NNUE net "
                                                + path
                                                + " missing from "
                                                + engineLocation.homeDir()
                                                + " - run :desktop:buildStockfishHost");
                            },
                            engineLocation.homeDir());
            engine.setEvalFile(netPath);
        } catch (IOException e) {
            onStockfishFailed(e);
            return;
        }
        engine.setStrength((int) strengthSlider.getValue());
        engine.newGame();
    }

    @Override
    public void onReadyOk() {
        engineReady = true;
        if (resumeAnalysisWhenReady) {
            resumeAnalysisWhenReady = false;
            if (!isDrillMode() && game.totalPlyCount() > 0) {
                searchFlow.startPostGameAnalysis(practiceSides());
                askMaiaAboutTheGame();
                refresh();
                return;
            }
        }
        maybeStartEngineMove();
        int hintAt = resumeHintAtMoveCount;
        resumeHintAtMoveCount = -1;
        if (hintAt >= 0 && hintAt == game.moveCount() && mode != Mode.PUZZLE) {
            searchFlow.requestHint();
        }
        updateHintButtonState();
        updateNoteLabel();
        if (viewBuilt) {
            // The status no longer says Stockfish is not available; and the live evaluation
            // starts (maybeTriggerAnalysis), which leaves a hint being searched alone.
            refresh();
        } else {
            maybeTriggerAnalysis();
        }
    }

    @Override
    public void onBestMove(String bestMoveUci, String ponderUci) {
        searchFlow.onBestMove(bestMoveUci);
    }

    @Override
    public void onInfo(String infoLine) {
        searchFlow.onInfo(infoLine);
    }

    @Override
    public void onEngineError(Exception error) {
        boolean analysing = searchFlow.isPostGameAnalysisRunning();
        boolean hinting = searchFlow.isWaitingForHint();
        searchFlow.onEngineError();
        stopAskingMaia();
        // The game analysis starts over once Stockfish is back by itself, rather than vanishing.
        resumeAnalysisWhenReady = analysing && viewBuilt && !stockfishRestartedByItself;
        // So does a hint asked for, for the position it was asked for.
        resumeHintAtMoveCount =
                hinting && viewBuilt && !stockfishRestartedByItself ? game.moveCount() : -1;
        onStockfishFailed(error);
    }

    /** Whether the game analysis Stockfish's failure broke off starts over once it is ready. */
    private boolean resumeAnalysisWhenReady;

    /**
     * The move count of the position whose hint Stockfish's failure broke off, asked for again once
     * it is ready if the game is still there; -1 if none.
     */
    private int resumeHintAtMoveCount = -1;

    /**
     * Stockfish could not be started or stopped answering - during its own move, or while idle. The
     * first time since the player last did something it is started anew at once, and once ready it
     * takes up its move by itself ({@link #onReadyOk}). If that fails too, it is kept in {@link
     * #engineFailed}, so the status says so for as long as the game needs it, and Undo, the
     * player's next move or New Game tries again ({@link #retryStockfishForPlayer}).
     */
    private void onStockfishFailed(Exception error) {
        LOG.log(Level.WARNING, "Stockfish failed", error);
        waitingForEngineMove = false;
        engineReady = false;
        engineFailed = true;
        if (viewBuilt && !stockfishRestartedByItself) {
            stockfishRestartedByItself = true;
            // Not from within the dead engine's own callback.
            Platform.runLater(this::restartEngineIfFailed);
            return;
        }
        if (viewBuilt) {
            refresh();
        }
        // Otherwise (Stockfish missing at start-up) buildView's first refresh says it.
    }

    /**
     * Whether Stockfish was already started anew by itself since the player last did something: a
     * second failure then waits for the player, so that a position Stockfish cannot take does not
     * start it again and again.
     */
    private boolean stockfishRestartedByItself;

    /** Undo, a move or New Game by the player: a failed Stockfish is started anew. */
    private void retryStockfishForPlayer() {
        stockfishRestartedByItself = false;
        resumeAnalysisWhenReady = false;
        resumeHintAtMoveCount = -1;
        restartEngineIfFailed();
    }

    /** A fresh engine process after Stockfish failed. */
    private void restartEngineIfFailed() {
        if (!engineFailed) {
            return;
        }
        searchFlow.abandonPendingSearchesForRestart();
        engineFailed = false;
        engineReady = false;
        if (engine != null) {
            engine.shutdown();
        }
        startEngine();
    }

    // ---- Opening trainer adapters ---------------------------------------------------------

    /** The Pegasus bridge as {@link TrainingFlow.Board}; every method null-guards the bridge. */
    private final class TrainingBoardAdapter implements TrainingFlow.Board {
        @Override
        public boolean isConnected() {
            return pegasusBridge != null
                    && pegasusBridge.getConnectionState() == ConnectionState.CONNECTED;
        }

        @Override
        public boolean isInSync() {
            return pegasusBridge != null && pegasusBridge.isBoardInSync();
        }

        @Override
        public boolean isGuideActive() {
            return pegasusBridge != null && pegasusBridge.isGuideActive();
        }

        @Override
        public String trackedFen() {
            return pegasusBridge == null ? "" : pegasusBridge.trackedFen();
        }

        @Override
        public void guideMove(String uci, boolean showLeds) {
            if (pegasusBridge != null) {
                pegasusBridge.guideEngineMove(uci, showLeds);
            }
        }

        @Override
        public void syncToPosition(String fen) {
            if (pegasusBridge != null) {
                pegasusBridge.syncBoardToPosition(fen);
            }
        }
    }

    /** Screen effects for {@link TrainingFlow}. */
    private final class TrainingHostAdapter implements TrainingFlow.Host {
        private PauseTransition pendingBookMove;

        @Override
        public void moveApplied(String uci, boolean wasCapture, boolean withSound) {
            Square from = UciMoves.from(uci);
            Square to = UciMoves.to(uci);
            boardCanvas.setLastMove(from, to);
            if (withSound) {
                GameController.this.playMoveSound(wasCapture);
            }
            scrollMoveHistoryToEnd = true;
        }

        @Override
        public void playMoveSound(boolean wasCapture) {
            GameController.this.playMoveSound(wasCapture);
        }

        @Override
        public void historyRewritten() {
            boardCanvas.setLastMove(null, null);
        }

        @Override
        public void refresh() {
            GameController.this.refresh();
        }

        @Override
        public void showTrainingComplete() {
            // Deferred: reaching completion on the book side's own (auto-played) last move means
            // this runs from a PauseTransition's onFinished handler, i.e. while JavaFX is still
            // processing that animation - showAndWait() (inside showTrainingCompleteDialog) throws
            // IllegalStateException ("not allowed during animation or layout processing") if called
            // synchronously there, silently killing the dialog. Platform.runLater pushes it to a
            // fresh pulse, after the animation has finished processing.
            Platform.runLater(GameController.this::showTrainingCompleteDialog);
        }

        @Override
        public void scheduleBookMove(Runnable action, long delayMs) {
            cancelScheduledBookMove();
            pendingBookMove = new PauseTransition(Duration.millis((double) delayMs));
            pendingBookMove.setOnFinished(e -> action.run());
            pendingBookMove.play();
        }

        @Override
        public void cancelScheduledBookMove() {
            if (pendingBookMove != null) {
                pendingBookMove.stop();
                pendingBookMove = null;
            }
        }

        @Override
        public void progressChanged(TrainingProgress progress) {
            Settings.setTrainingProgress(progress);
            // A finished drill shows at once on a Progress page left open.
            ProgressWindow.refreshIfOpen();
        }

        @Override
        public boolean requestOpponentMove(int requestId, String bookUci) {
            if (maiaEngine == null || !maiaReady) {
                return false;
            }
            pendingTrainerRequests.addLast(requestId);
            maiaRequestStartNanos = System.nanoTime();
            maiaEngine.setPosition(game.startFen(), game.toUciMoveList());
            maiaEngine.goFromBook(bookUci);
            return true;
        }

        @Override
        public void lineLeft(String uci) {
            continueAgainstMaiaAfterLineLeft(uci);
        }

        @Override
        public void log(String message) {
            LOG.log(Level.INFO, message);
        }
    }

    /** Screen effects for {@link PuzzleFlow}. */
    private final class PuzzleHostAdapter implements PuzzleFlow.Host {
        private PauseTransition pending;

        @Override
        public void moveApplied(String uci, boolean wasCapture) {
            boardCanvas.setLastMove(UciMoves.from(uci), UciMoves.to(uci));
            GameController.this.playMoveSound(wasCapture);
            scrollMoveHistoryToEnd = true;
        }

        @Override
        public void historyRewritten() {
            // After a wrong move is taken back, the app's move before it is the last move again.
            String last = game.lastMoveUci();
            if (last == null) {
                boardCanvas.setLastMove(null, null);
            } else {
                boardCanvas.setLastMove(UciMoves.from(last), UciMoves.to(last));
            }
        }

        @Override
        public void refresh() {
            GameController.this.refresh();
        }

        @Override
        public void schedule(Runnable action, long delayMs) {
            cancelScheduled();
            PauseTransition transition = new PauseTransition(Duration.millis((double) delayMs));
            transition.setOnFinished(
                    e -> {
                        pending = null;
                        action.run();
                    });
            pending = transition;
            transition.play();
        }

        @Override
        public void cancelScheduled() {
            if (pending != null) {
                pending.stop();
                pending = null;
            }
        }

        @Override
        public void wrongMove(String uci) {
            // The status line says so; the move itself stays visible until the flow takes it back.
        }

        @Override
        public void puzzleRated(Puzzle puzzle, boolean solved) {
            puzzleSession.puzzleRated(puzzle, solved); // not while practising one's own mistakes
        }

        @Override
        public void puzzleComplete(Puzzle puzzle, boolean solved) {
            if (!puzzleSession.advancesByItself(solved)) {
                // Leave the position on the board to look at; the button moves on (after the last
                // practised mistake, back to the game - not by itself).
                return;
            }
            cancelNextPuzzleTimer();
            nextPuzzleTimer =
                    new PauseTransition(
                            insightToShow() != null ? NEXT_MISTAKE_DELAY : NEXT_PUZZLE_DELAY);
            nextPuzzleTimer.setOnFinished(
                    e -> {
                        nextPuzzleTimer = null;
                        if (mode == Mode.PUZZLE
                                && puzzleFlow.state() == PuzzleFlow.State.COMPLETE) {
                            nextPuzzle();
                        }
                    });
            nextPuzzleTimer.play();
        }
    }
}
