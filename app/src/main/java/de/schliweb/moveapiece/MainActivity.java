/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.ReplacementSpan;
import android.text.style.TabStopSpan;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.schliweb.chessnut.core.game.NewGamePressGate;
import de.schliweb.chessnut.core.protocol.ChessnutUuids;
import de.schliweb.moveapiece.analysis.EngineSearchFlow;
import de.schliweb.moveapiece.analysis.MoveNotes;
import de.schliweb.moveapiece.analysis.MoveQuality;
import de.schliweb.moveapiece.analysis.MultiPvCandidates;
import de.schliweb.moveapiece.analysis.OpeningDebrief;
import de.schliweb.moveapiece.analysis.PostGameReport;
import de.schliweb.moveapiece.board.AndroidBoardScheduler;
import de.schliweb.moveapiece.board.AndroidDgtBluetoothTransport;
import de.schliweb.moveapiece.board.AndroidDgtUsbTransport;
import de.schliweb.moveapiece.board.BatteryLevel;
import de.schliweb.moveapiece.board.BoardClock;
import de.schliweb.moveapiece.board.ChessconnectAdapter;
import de.schliweb.moveapiece.board.ChessnutBoardAdapter;
import de.schliweb.moveapiece.board.ChessnutGameBridge;
import de.schliweb.moveapiece.board.DgtBoardAdapter;
import de.schliweb.moveapiece.board.DgtGameBridge;
import de.schliweb.moveapiece.board.PegasusBoardAdapter;
import de.schliweb.moveapiece.board.PegasusGameBridge;
import de.schliweb.moveapiece.board.PhysicalBoardBridge;
import de.schliweb.moveapiece.databinding.ActivityMainBinding;
import de.schliweb.moveapiece.databinding.DialogContinueFreePlayBinding;
import de.schliweb.moveapiece.databinding.DialogNewGameBinding;
import de.schliweb.moveapiece.databinding.DialogPromotionBinding;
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
import de.schliweb.moveapiece.logic.TimeControl;
import de.schliweb.moveapiece.logic.UciMoves;
import de.schliweb.moveapiece.puzzle.MistakeInsight;
import de.schliweb.moveapiece.puzzle.MistakePractice;
import de.schliweb.moveapiece.puzzle.Puzzle;
import de.schliweb.moveapiece.puzzle.PuzzleDifficulty;
import de.schliweb.moveapiece.puzzle.PuzzleFlow;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.puzzle.PuzzleRepository;
import de.schliweb.moveapiece.puzzle.PuzzleSession;
import de.schliweb.moveapiece.puzzle.RecentPuzzles;
import de.schliweb.moveapiece.support.RatingHint;
import de.schliweb.moveapiece.support.SupportLinks;
import de.schliweb.moveapiece.support.SupportSheet;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningMatch;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.TrainingFlow;
import de.schliweb.moveapiece.training.TrainingProgress;
import de.schliweb.moveapiece.training.TrainingSession;
import de.schliweb.moveapiece.ui.BoardView;
import de.schliweb.moveapiece.ui.DocumentActivity;
import de.schliweb.moveapiece.ui.MoveSoundPlayer;
import de.schliweb.moveapiece.ui.OpeningLibraryActivity;
import de.schliweb.moveapiece.ui.OpeningNames;
import de.schliweb.moveapiece.ui.SystemBars;
import de.schliweb.moveapiece.vision.BoardPhotoFlow;
import de.schliweb.pegasus.bluetooth.AndroidPegasusBleTransport;
import de.schliweb.pegasus.bluetooth.BlePermissions;
import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public class MainActivity extends AppCompatActivity
        implements BoardView.MoveSource,
                BoardView.OnMoveListener,
                EngineListener,
                PegasusGameBridge.Listener,
                ChessnutGameBridge.Listener,
                EngineSearchFlow.Host {

    private static final int ELO_MIN = 1320;
    private static final int ELO_MAX = 3190;
    private static final int ENGINE_MOVETIME_MS = 1200;
    private static final long PEGASUS_SCAN_TIMEOUT_MS = 15000;
    // Maia's own forward pass is near-instant (no search - see MaiaEngine's Javadoc), which reads
    // as inhumanly fast next to Stockfish's fixed ENGINE_MOVETIME_MS think time. #scheduleMaiaMove
    // fills the gap up to a randomized target somewhere in this range (never adds it on top of
    // whatever the forward pass itself took), so a slow device's own inference time doesn't stack
    // with the pause.
    private static final int MAIA_MOVE_MIN_DELAY_MS = 600;
    private static final int MAIA_MOVE_MAX_DELAY_MS = 1400;

    /**
     * How the human's moves are matched: against a second human, Stockfish, Maia, or a fixed
     * opening line.
     */
    private static final String TAG = "MainActivity";

    private enum GameMode {
        HUMAN,
        ENGINE,
        MAIA,
        TRAINING,
        PUZZLE,
        /**
         * Endgame training: a position of the chosen endgame against Stockfish at full strength.
         */
        ENDGAME
    }

    // ---- Endgame training -------------------------------------------------------------------
    /** The endgame on the board; only read in {@link GameMode#ENDGAME}. */
    private EndgameRun endgameRun;

    /** Which endgame is trained; chosen in the New Game dialog. */
    private Endgame endgameChoice = Endgame.values()[0];

    private EndgameProgress endgameProgress = new EndgameProgress();

    /** What {@link #saveGame} last kept of the endgame, so that it is not written again. */
    private Settings.SavedEndgame lastSavedEndgame;

    /** The endgames' ticks as the choice last showed them. */
    /** The endgame the New Game dialog showed when it was closed by a rotation; else null. */
    private Endgame newGameDialogEndgame;

    private ActivityMainBinding binding;
    // Set by every dialog-showing method right after .show() (see e.g. showNewGameDialog) so
    // onConfigurationChanged can dismiss whatever's currently up. Needed because a Dialog is a
    // separate Window from the Activity's own content: when the manifest's configChanges handles
    // rotation itself (see bindViews()'s Javadoc), the Activity's window gets a fresh layout pass,
    // but an already-showing Dialog's window does not - AlertController caches its content area's
    // measured height from the orientation the dialog was first shown in, so after rotating with
    // one open, its window gets resized to the new screen bounds by WindowManager while its content
    // keeps the old (now wrong) measurement, rendering as a dialog with a mostly-empty bottom half
    // and content clipped well before the actual window edge. Simplest correct fix given how many
    // call sites show a dialog: don't try to preserve or resize it, just dismiss it - the user
    // re-opens it (in the correct orientation from the start) if still needed. isShowing() makes
    // this safe to call unconditionally even if the tracked dialog already closed itself normally.
    private Dialog currentDialog;

    /**
     * How to show {@link #reopenableDialog} again after a rotation closed it, for the dialogs that
     * are the only way on (the analysis report, the end of a training line, a choice in progress);
     * see {@link #reopenOnRotation}.
     */
    private Runnable reopenDialog;

    private Dialog reopenableDialog;
    private final ChessGame game = new ChessGame();

    /**
     * The clock of the game against Stockfish or Maia, if it is played with one (see {@link
     * GameClock}); null otherwise. Set by {@link #startNewGame} from the time last chosen in the
     * New Game dialog ({@link Settings#getTimeControl}), dropped when another game takes the
     * board's place.
     */
    private GameClock gameClock;

    /** The analysis report last shown: the clock stands while it is open. */
    private Dialog reportDialog;

    /** Between onStart and onStop: the clock stands while the app is not in front. */
    private boolean inFront;

    /** When a running clock was last kept ({@link #saveGame}), in elapsedRealtime. */
    private long clockSavedAt;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = this::onClockTick;

    /** How often a running clock is looked at; the time shown changes once a second. */
    private static final long CLOCK_TICK_MS = 250;

    /** How often a running clock is kept, in case the app is ended without onStop. */
    private static final long CLOCK_SAVE_MS = 2_000;

    /** Below this a running clock turns red. */
    private static final long CLOCK_LOW_MS = 20_000;

    private final EngineSearchFlow searchFlow = new EngineSearchFlow(game, this);
    private StockfishEngine engine;
    // Loaded fresh whenever a Maia game starts or the "New Game"/"Continue free play" dialog picks
    // a different rating, unlike engine above which is started once in onCreate and lives for the
    // whole Activity lifetime - a different Maia rating is a different bundled model file, not a
    // UCI option on a running instance. Unlike desktop, there is no live in-game rating control
    // here (this app has no persistent sidebar to put one in) - matches how Stockfish's own Elo is
    // also a one-time dialog choice on this platform, not a live slider.
    private MaiaEngine maiaEngine;
    // Whether the game began with New Game, so Maia may sample its first moves (see
    // MaiaOpeningSampling); false for a game taken over from training, the board, an import or a
    // restore.
    private boolean newGameStarted;
    private final NewGamePressGate newGameGate = new NewGamePressGate();
    private boolean maiaReady = false;
    private int currentMaiaRating;
    // Bridges a #maybeTriggerEngineMove call's searchFlow.generation() snapshot and go()-start time
    // across
    // to the Maia listener's onBestMove and #finishMaiaMove, which run later and can't otherwise
    // tell a fresh reply from one that's since been left behind by a new game/PGN import/... - see
    // #scheduleMaiaMove. A dedicated Handler (rather than reusing trainingHandler) so cancelling
    // one
    // never has to reason about the other's unrelated callbacks.
    private final Handler maiaMoveHandler = new Handler(Looper.getMainLooper());

    /**
     * Set first thing in {@link #onDestroy}: engine replies, Maia's pause and the net extraction
     * can still arrive afterwards (a configuration change rebuilds the Activity at any moment), and
     * none of them may touch the engines that were just shut down or the views of this instance.
     */
    private boolean destroyed;

    /**
     * Stockfish or Maia could not be started or stopped answering. Said in the status line for as
     * long as the game needs it (not only until the next refresh); New Game tries again.
     */
    private boolean engineFailed;

    private boolean maiaFailed;

    private Runnable pendingMaiaMove;

    /**
     * When {@link #pendingMaiaMove} is due (elapsed realtime); while the app is not in front, how
     * much of its pause is left instead: Maia's thinking stands with her clock.
     */
    private long pendingMaiaMoveDue;

    private boolean pendingMaiaMoveHeld;
    private long maiaRequestStartElapsedMs;

    /** How sure Maia was of the move it last answered with, see {@link MaiaThinkingTime}. */
    private float maiaTopProbability;

    private int maiaSearchGeneration = -1;
    // The opening trainer's questions to Maia that are still unanswered (TrainingFlow's request
    // ids), oldest first. Maia answers in the order it was asked, so its next reply answers the
    // oldest; a question the trainer has dropped meanwhile (undo, new drill) still gets its reply,
    // which the flow then ignores by its id.
    private final java.util.ArrayDeque<Integer> pendingTrainerRequests =
            new java.util.ArrayDeque<>();
    // The rating the current maiaEngine was loaded for, or -1 if none is loaded or loading failed.
    private int loadedMaiaRating = -1;
    // Set by "Repeat" at the end of a line: the next training start drills exactly the line it is
    // given instead of picking one of the opening's variations.
    private boolean repeatSameLine;
    private MoveSoundPlayer soundPlayer;
    private Settings settings;

    /** The selected physical board, see {@link #createBoardBridge}. */
    private PhysicalBoardBridge board;

    /** The board said it is about to shut down; shown in the board line while connected. */
    private boolean batteryCritical;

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

    private ActivityResultLauncher<String[]> blePermissionLauncher;
    private ActivityResultLauncher<Intent> bluetoothEnableLauncher;
    private ActivityResultLauncher<String> pgnImportLauncher;
    private ActivityResultLauncher<String> pgnSaveLauncher;
    // Test builds only (developer_records): the board log for a tester to send.
    private ActivityResultLauncher<String> boardLogLauncher;

    /** The file a PGN import reads, until it is done; kept for an Activity rebuilt meanwhile. */
    private Uri pgnImportUri;

    private static final String STATE_PGN_IMPORT_URI = "pgnImportUri";

    /** Larger files are not read: a database of thousands of games is not a game to import. */
    private static final int PGN_IMPORT_MAX_BYTES = 16 * 1024 * 1024;

    /** Reads a position from a photo of a board that senses occupancy only. */
    private BoardPhotoFlow boardPhotoFlow;

    private GameMode mode = GameMode.ENGINE;
    private Side engineSide = Side.BLACK;

    /**
     * The setup the user last explicitly started - via the "New Game" dialog or the
     * training-complete "Continue free play" choice - remembered across restarts (see {@link
     * Settings#getLastGameSetup}). Pre-fills the dialog and is what {@link #restartLastActivity}
     * repeats; it is deliberately never auto-started on launch, so right after start-up {@link
     * #mode} (the default Human vs Stockfish) and this can differ until the first explicit start.
     */
    private GameSetup lastSetup = GameSetup.DEFAULT;

    private int engineElo = 1500;
    private boolean engineReady = false;
    private boolean waitingForEngineMove = false;
    private volatile String nnuePath;

    // ---- Evaluation display state --------------------------------------------
    /**
     * Off until the player switches it on: a number next to the board is one more thing to read
     * before the first move, and the switch is right there for anyone who wants it. Remembered
     * across restarts once toggled ({@link Settings#isEvaluationDisplayEnabled}).
     */
    private boolean evaluationEnabled = false;

    // ---- Move-quality (blunder check) state ------------------------------------

    /**
     * The move-quality verdict for the move just played ("Blunder (-3.2)"), or null when the last
     * move was fine or has not been graded yet. Shown in {@link #updateInfoText}'s one line in
     * place of the engine strength until the next move clears it.
     */
    private String moveQualityNote;

    /**
     * The "also good: ..." alternatives from the last hint, or null. Shown by {@link
     * #updateNoteText} under the buttons unless an analysis is running.
     */
    private String hintAlternativesNote;

    /** The overflow menu while open, so a rotation (see {@link #currentDialog}) can close it. */
    private PopupMenu currentPopup;

    /**
     * The board button's theme-given icon tint and background, captured right after inflation so
     * {@link #updatePegasusButtonLabel} can restore them on disconnect. The theme already tints
     * every icon button's glyph brand green, so "connected" has to differ in more than the glyph
     * colour (a MaterialButton's own iconTint overrides whatever tint the drawable declares
     * anyway): while connected the button is filled green with a white glyph, the Android
     * counterpart of the desktop's {@code icon-button-active}.
     */
    private ColorStateList boardButtonDefaultIconTint;

    private ColorStateList boardButtonDefaultBackgroundTint;

    // ---- Training mode state ------------------------------------------------
    private TrainingSession trainingSession;

    /**
     * The opening trainer's move flow (shared with the desktop app, tested in core's
     * TrainingFlowTest); {@link #trainingSession} mirrors {@link TrainingFlow#session()} for the
     * many read-only uses below.
     */
    private final TrainingFlow trainingFlow =
            new TrainingFlow(game, new TrainingBoardAdapter(), new TrainingHostAdapter());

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

    private final Handler trainingHandler = new Handler(Looper.getMainLooper());

    // ---- Puzzle mode state --------------------------------------------------
    /** The puzzle's move flow (shared with the desktop app, tested in core's PuzzleFlowTest). */
    private final PuzzleFlow puzzleFlow = new PuzzleFlow(game, new PuzzleHostAdapter());

    /** Runs the puzzle flow's pauses (its moves) and the next puzzle after a clean solve. */
    private final Handler puzzleHandler = new Handler(Looper.getMainLooper());

    private static final long NEXT_PUZZLE_DELAY_MS = 1500;

    /** Longer after a practised mistake with a sentence on how many players find the move. */
    private static final long NEXT_MISTAKE_DELAY_MS = 5000;

    /** The bundled puzzle set, read on first use; see {@link #puzzleRepository}. */
    private PuzzleRepository puzzles;

    /**
     * Rating, recent puzzles, what comes next and practice (shared with desktop, see core); set up
     * in onCreate, once the settings can be read. Practice is not kept across a restart, which
     * returns to the game itself.
     */
    private PuzzleSession<GameMode> puzzleSession;

    /** The piece a puzzle hint points at, until the next move; null without a hint. */
    private Square puzzleHintSquare;

    /** The next puzzle, due a moment after a clean solve; null while none is due. */
    private Runnable nextPuzzleRunnable;

    /** A PGN import's background thread is reading or loading the game; see onPgnFileSelected. */
    private boolean pgnImportRunning;

    // Mirrors state that otherwise lives only inside the (portrait- or
    // landscape-specific) BoardView instance, so it survives that instance
    // being torn down and recreated in bindViews() below.
    private boolean boardFlipped = false;
    private Square lastMoveFrom;
    private Square lastMoveTo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SystemBars.enable(this);
        soundPlayer = new MoveSoundPlayer(getApplicationContext());
        settings = new Settings(getApplicationContext());
        engineElo = settings.getEngineElo(engineElo);
        currentMaiaRating = settings.getMaiaRating();
        evaluationEnabled = settings.isEvaluationDisplayEnabled(evaluationEnabled);
        boardType = settings.getBoardType();
        lastSetup = settings.getLastGameSetup();
        trainingFlow.setProgress(settings.getTrainingProgress());
        endgameChoice = settings.getLastEndgame();
        endgameProgress = settings.getEndgameProgress();
        puzzleSession =
                new PuzzleSession<>(
                        settings.getPuzzleRating(),
                        settings.getRecentPuzzles(),
                        new PuzzleSession.Store() {
                            @Override
                            public void savePuzzleRating(PuzzleRating rating) {
                                settings.setPuzzleRating(rating);
                            }

                            @Override
                            public void saveRecentPuzzles(RecentPuzzles recent) {
                                settings.setRecentPuzzles(recent);
                            }
                        });
        board = createBoardBridge(boardType);
        attachBoardClock();
        maybeStartPegasusRecording();
        connectUsbBoardIfPluggedIn(getIntent());
        blePermissionLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.RequestMultiplePermissions(),
                        grantResults -> {
                            if (BlePermissions.allGranted(this)) {
                                onPegasusButtonClicked();
                            } else if (blePermissionDeniedForGood()) {
                                showBlePermissionSettingsDialog();
                            } else {
                                Toast.makeText(
                                                this,
                                                // Up to Android 11 the prompt asked for location.
                                                android.os.Build.VERSION.SDK_INT
                                                                < android.os.Build.VERSION_CODES.S
                                                        ? R.string
                                                                .board_location_permission_settings_message
                                                        : R.string.pegasus_permission_required,
                                                Toast.LENGTH_LONG)
                                        .show();
                            }
                        });
        bluetoothEnableLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (bluetoothOn()) {
                                showPegasusScanDialog();
                            } else {
                                // Declined, or no Bluetooth at all: say why nothing happens.
                                Toast.makeText(
                                                this,
                                                R.string.board_bluetooth_off,
                                                Toast.LENGTH_LONG)
                                        .show();
                            }
                        });
        pgnImportLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.GetContent(), this::onPgnFileSelected);
        pgnSaveLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.CreateDocument("application/x-chess-pgn"),
                        this::onPgnSaveTargetChosen);
        boardLogLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.CreateDocument("text/plain"),
                        this::onBoardLogTargetChosen);
        boardPhotoFlow =
                new BoardPhotoFlow(
                        this,
                        new BoardPhotoFlow.Host() {
                            @Override
                            public void onPositionRead(String fen) {
                                loadPosition(fen);
                            }

                            @Override
                            public void onInvalidPosition(
                                    de.schliweb.chessnut.core.game.InvalidPositionException e) {
                                showInvalidPosition(e);
                            }

                            @Override
                            public void onCamera(boolean open) {
                                board.setLedsDark(open);
                            }

                            @Override
                            public boolean[][] currentOccupancy() {
                                return board.physicalOccupancy();
                            }
                        });
        // Back while practising a game's mistakes returns to that game rather than leaving the app.
        getOnBackPressedDispatcher().addCallback(this, practiceBack);
        android.content.res.AssetManager assets = getAssets();
        new Thread(() -> loadPuzzles(assets), "puzzle-load").start();
        boolean restored = restoreSavedGame();
        if (savedInstanceState != null) {
            // Practice is not taken up again, the game it came from is: with that game's marks.
            String notes =
                    savedInstanceState.getString(
                            STATE_NOTES_BEFORE_PRACTICE,
                            savedInstanceState.getString(STATE_MOVE_NOTES));
            if (notes != null) {
                moveNotes.restore(MoveNotes.decode(notes));
            }
        }
        bindViews();
        startEngine();
        if (restored) {
            resumeRestoredGame();
        } else {
            // Nothing to take up (none kept, or the last game or drill was over): the start follows
            // the last New Game setup, a drill or puzzles included, as the board's NEW GAME does.
            restartLastActivity();
        }
        Uri pendingImport =
                savedInstanceState == null
                        ? null
                        : savedInstanceState.getParcelable(STATE_PGN_IMPORT_URI);
        if (pendingImport != null) {
            // The Activity was rebuilt while a PGN was being read: read it once more.
            onPgnFileSelected(pendingImport);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pgnImportUri != null) {
            outState.putParcelable(STATE_PGN_IMPORT_URI, pgnImportUri);
        }
        // The analysis marks and scores beside the moves outlive a rebuilt Activity.
        outState.putString(STATE_MOVE_NOTES, moveNotes.encode());
        if (notesBeforePractice != null) {
            outState.putString(STATE_NOTES_BEFORE_PRACTICE, notesBeforePractice.encode());
        }
    }

    private static final String STATE_MOVE_NOTES = "moveNotes";
    private static final String STATE_NOTES_BEFORE_PRACTICE = "notesBeforePractice";

    // ---- Keeping the game across a restart ----------------------------------------------------

    /** What {@link #saveGame} last wrote, so an unchanged game is not written again. */
    private Settings.SavedGame lastSavedGame;

    /**
     * Keeps the game in progress for the next start of this Activity ({@link
     * Settings#setSavedGame}): after the app was closed, swiped away or ended by Android in the
     * background, and after a configuration change other than rotation (dark mode, font size,
     * language) rebuilds the Activity. Called from every {@link #refreshBoard} and on {@link
     * #onStop}. A finished game is kept as well, so it can still be looked through, analysed or
     * exported after the app comes back; only a training line played to its end is not: there is
     * nothing left to look at. Engines and the board connection are not part of it: Stockfish and
     * Maia pick the game up by themselves, the board is reconnected by the player and synced on
     * connect.
     */
    private void saveGame() {
        PuzzleSession.Practice<GameMode> practice = puzzleSession.practice();
        if (practice != null) {
            // Practising a game's mistakes is not kept; the game itself is, as it was.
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
        if (mode == GameMode.ENDGAME && endgameRun != null) {
            // Kept apart from the game, also when it is over: it comes back as it was.
            Settings.SavedEndgame kept =
                    new Settings.SavedEndgame(endgameRun.endgame(), game.snapshot(), endgameHinted);
            if (!kept.equals(lastSavedEndgame)) {
                settings.setSavedEndgame(kept);
                lastSavedEndgame = kept;
            }
            storeSavedGame(
                    new Settings.SavedGame(
                            mode.name(),
                            engineSide.name(),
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
        if (mode == GameMode.PUZZLE) {
            // A finished puzzle is kept as puzzle mode without a puzzle: the next start goes on
            // with a new one (see restorePuzzles).
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            if (progress == null) {
                progress = new PuzzleFlow.Progress(null, 0, false);
            }
            storeSavedGame(
                    new Settings.SavedGame(
                            mode.name(),
                            engineSide.name(),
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
        boolean training = mode == GameMode.TRAINING && session != null;
        if (training && (session.isComplete() || game.isGameOver())) {
            forgetSavedGame();
            return;
        }
        Settings.SavedGame saved =
                training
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
                                engineSide.name(),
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
            settings.setSavedGame(saved);
            lastSavedGame = saved;
        }
    }

    private void forgetSavedGame() {
        if (lastSavedGame != null || settings.getSavedGame() != null) {
            settings.clearSavedGame();
            lastSavedGame = null;
        }
    }

    /**
     * Back in front, e.g. from the progress page: takes over what the trainee may have reset there.
     * Both values are otherwise only ever written from here, so reading them again changes nothing.
     */
    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            // A display size changed while another app (the share sheet) was in front can leave
            // the layout without its status bar padding until the insets are asked for again.
            androidx.core.view.ViewCompat.requestApplyInsets(binding.getRoot());
        }
        trainingFlow.setProgress(settings.getTrainingProgress());
        if (settings != null
                && !endgameProgress.key().equals(settings.getEndgameProgress().key())) {
            // Reset on the Progress page.
            endgameProgress = settings.getEndgameProgress();
            if (binding != null) {
                refreshBoard();
            }
        }
        if (!puzzleSession.rating().equals(settings.getPuzzleRating())) {
            puzzleSession.setRating(settings.getPuzzleRating());
            if (binding != null) {
                refreshBoard();
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        inFront = true;
        if (pendingMaiaMove != null && pendingMaiaMoveHeld) {
            pendingMaiaMoveHeld = false;
            long left = pendingMaiaMoveDue;
            pendingMaiaMoveDue = SystemClock.elapsedRealtime() + left;
            maiaMoveHandler.postDelayed(pendingMaiaMove, left);
        }
        if (binding != null) {
            // The clock goes on where it stood. The end shows if the time ran out on the way out.
            checkClock();
            if (lostOnTime()) {
                refreshBoard();
            } else {
                showClock();
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        inFront = false;
        clockHandler.removeCallbacks(clockTick);
        if (pendingMaiaMove != null && !pendingMaiaMoveHeld) {
            // Maia's move waits for the app to be back, as her clock does.
            maiaMoveHandler.removeCallbacks(pendingMaiaMove);
            pendingMaiaMoveHeld = true;
            pendingMaiaMoveDue = Math.max(0, pendingMaiaMoveDue - SystemClock.elapsedRealtime());
        }
        if (binding != null) {
            checkClock(); // stands while the app is not in front
            BoardClock clock = boardClock();
            if (clock != null) {
                clock.stop(); // as the board's does; set anew once the app is back
            }
            boardClockShown = null;
            saveGame();
        }
    }

    /**
     * Puts back the game {@link #saveGame} kept, before the views are bound. Returns false, leaving
     * the fresh start alone, if nothing usable was kept.
     */
    private boolean restoreSavedGame() {
        Settings.SavedGame saved = settings.getSavedGame();
        if (saved == null || saved.side() == null) {
            return false;
        }
        GameMode savedMode;
        Side savedSide;
        try {
            savedMode = GameMode.valueOf(saved.mode());
            savedSide = Side.valueOf(saved.side());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (savedMode == GameMode.PUZZLE) {
            return restorePuzzles(saved);
        }
        if (savedMode == GameMode.ENDGAME) {
            Settings.SavedEndgame kept = settings.getSavedEndgame();
            if (kept == null || !setUpEndgame(kept, saved.flipped())) {
                setUpEndgame(newEndgameRun(), null, false);
            }
            return true;
        }
        if (savedMode == GameMode.TRAINING) {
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
                            // Hidden only as it was before: a repeated line is shown openly.
                            lastSetup.opponent() == Opponent.TRAINER
                                    && lastSetup.variations()
                                    && !settings.isTrainingLineOpen(),
                            saved.trainingCounts(),
                            saved.trainingPly())) {
                return false;
            }
            trainingSession = trainingFlow.session();
        } else if (saved.snapshot() == null || !game.restore(saved.snapshot())) {
            return false;
        } else {
            engineSide = savedSide;
            gameClock =
                    offersClock(savedMode)
                            ? GameClock.fromKey(
                                    saved.clock(),
                                    savedMode == GameMode.HUMAN ? null : savedSide.flip())
                            : null;
        }
        if (savedMode == GameMode.TRAINING && game.isGameOver()) {
            trainingFlow.stop();
            trainingSession = null;
            game.reset();
            return false;
        }
        mode = savedMode;
        boardFlipped = saved.flipped();
        if (mode == GameMode.MAIA) {
            currentMaiaRating = MaiaRatings.nearest(saved.maiaRating());
        }
        String lastMove = game.lastMoveUci();
        if (lastMove != null) {
            lastMoveFrom = UciMoves.from(lastMove);
            lastMoveTo = UciMoves.to(lastMove);
        }
        scrollMoveHistoryToEnd = true;
        return true;
    }

    /**
     * {@link #restoreSavedGame} for puzzle mode, still before the views are bound: the puzzle in
     * progress where it was, or - after a finished puzzle, or one no longer in the set - a new one.
     * Returns false only if the puzzle set cannot be read.
     */
    private boolean restorePuzzles(Settings.SavedGame saved) {
        PuzzleRepository repository = puzzleRepository();
        if (repository == null) {
            return false;
        }
        mode = GameMode.PUZZLE; // before the flow refreshes, which reads it
        Puzzle puzzle = repository.byId(saved.puzzleId());
        if (puzzle != null) {
            boardFlipped = saved.flipped();
            if (puzzleFlow.resume(puzzle, saved.puzzlePly(), saved.puzzleFailed())) {
                scrollMoveHistoryToEnd = true;
                return true;
            }
        }
        nextPuzzle();
        return true;
    }

    /**
     * Second half of a restore, once the views are bound: the board bridge learns the start
     * position (as {@link #startNewGame} tells it), and the opponent takes up its turn. Stockfish
     * does that by itself once it is ready ({@link #onReadyOk}); Maia is loaded here, the trainer
     * moves on from where it was.
     */
    private void resumeRestoredGame() {
        if (mode == GameMode.PUZZLE) {
            board.setResting(true);
            board.resetForNewGame(); // puzzles leave the board alone; clears any old guide
            return;
        }
        if (game.isChess960() || mode == GameMode.ENDGAME) {
            board.resetForNewGame(game.startFen());
        } else {
            board.resetForNewGame();
        }
        if (mode == GameMode.MAIA) {
            loadMaiaEngine(currentMaiaRating);
        } else if (mode == GameMode.TRAINING) {
            loadTrainingOpponent();
            maybeAdvanceTraining();
        }
    }

    /**
     * Loads Maia at the remembered rating for a drill whose opponent may leave the line; it is
     * usually ready by the time the line's defining moves are played. Until then, and if it cannot
     * be loaded, the book side keeps to the line.
     */
    private void loadTrainingOpponent() {
        TrainingSession session = trainingFlow.session();
        if (session != null && session.opponentDeviates()) {
            currentMaiaRating = settings.getMaiaRating();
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
    private void continueAgainstMaiaAfterLineLeft(Side trainedSide, String uci) {
        trainingSession = null;
        mode = GameMode.MAIA;
        engineSide = trainedSide.flip();
        newGameStarted = false;
        gameClock = null;
        binding.boardView.setTrainingHint(null, null);
        binding.undoButton.setEnabled(true);
        moveQualityNote = getString(R.string.status_line_left_format, currentMaiaRating);
        waitingForEngineMove = true;
        refreshBoard();
        maiaSearchGeneration = searchFlow.generation();
        scheduleMaiaMove(uci);
    }

    /**
     * Raw BLE traffic recording for hardware-verification sessions. Developer builds only, written
     * to app-specific external storage so it can be pulled without root: {@code adb pull
     * /sdcard/Android/data/de.schliweb.moveapiece/files/pegasus-sessions/}. Non-critical if it
     * fails to start - recording is a debugging aid, not core functionality.
     */
    private void maybeStartPegasusRecording() {
        // Every debug build, also the one that is not debuggable (-PnotDebuggable, which reads
        // photos at full speed): the board has reported a square as occupied that a pawn had
        // left, and without the traffic it cannot be told whether the board or this app was
        // wrong. Never a release (res/values/developer.xml).
        if (!getResources().getBoolean(R.bool.developer_records)) {
            return;
        }
        File dir = new File(getExternalFilesDir(null), "pegasus-sessions");
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        File file =
                new File(
                        dir,
                        boardType.key() + "-session-" + System.currentTimeMillis() + ".ndjson");
        try {
            board.startRecording(file);
        } catch (IOException e) {
            // Non-critical; see javadoc above.
        }
    }

    /**
     * Inflates activity_main.xml (or its layout-land variant) and wires up listeners. The manifest
     * declares configChanges for orientation, so rotating never destroys/recreates the Activity -
     * which is exactly why this needs to be called again from {@link #onConfigurationChanged}:
     * that's the only way the correct orientation-specific layout gets picked up. Reapplies board
     * state ({@link #game}, flip, last move) to the freshly inflated BoardView so nothing resets on
     * rotation.
     */
    private void bindViews() {
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.boardView.setMoveSource(this);
        binding.boardView.setOnMoveListener(this);
        binding.boardView.setFlipped(boardFlipped);
        binding.boardView.setLastMove(lastMoveFrom, lastMoveTo);
        takeTapsOnMoveTable();
        // After every layout pass, with everything placed: the room for the board changes with
        // the status, the info row, the buttons wrapping and the window, not only with the root's
        // size. limitBoardToFit is stable (it does not depend on the board's own size), so a pass
        // it causes itself changes nothing more.
        binding.getRoot().getViewTreeObserver().addOnGlobalLayoutListener(this::limitBoardToFit);

        binding.newGameButton.setOnClickListener(v -> showNewGameDialog());
        binding.undoButton.setOnClickListener(v -> undo());
        binding.redoButton.setOnClickListener(v -> redo());
        binding.flipBoardButton.setOnClickListener(v -> setBoardFlipped(!boardFlipped));
        binding.hintButton.setOnClickListener(
                v -> {
                    if (mode == GameMode.PUZZLE) {
                        showPuzzleHint();
                    } else {
                        stockfishRestartedByItself = false;
                        if (mode == GameMode.ENDGAME) {
                            endgameHinted = true;
                        }
                        searchFlow.requestHint();
                    }
                });
        binding.showSolutionButton.setOnClickListener(v -> puzzleFlow.showSolution());
        binding.nextPuzzleButton.setOnClickListener(v -> nextPuzzle());
        binding.retryEndgameButton.setOnClickListener(v -> retryEndgame());
        binding.newEndgamePositionButton.setOnClickListener(v -> startEndgame());
        binding.pegasusButton.setOnClickListener(v -> onPegasusButtonClicked());
        binding.pegasusMismatchText.setOnClickListener(v -> onMismatchBannerClicked());
        boardButtonDefaultIconTint = binding.pegasusButton.getIconTint();
        boardButtonDefaultBackgroundTint = binding.pegasusButton.getBackgroundTintList();
        updatePegasusButtonLabel(board.getConnectionState());
        binding.moreButton.setOnClickListener(this::showOverflowMenu);
        binding.ratingHint.ratingHintDismiss.setOnClickListener(v -> closeRatingHint());
        binding.ratingHint.ratingHintRate.setOnClickListener(
                v -> {
                    closeRatingHint();
                    SupportLinks.openStoreListing(this);
                });
        // Icon-only buttons: a long press shows the same text a screen reader announces.
        for (MaterialButton button :
                List.of(
                        binding.newGameButton,
                        binding.undoButton,
                        binding.redoButton,
                        binding.flipBoardButton,
                        binding.hintButton,
                        binding.moreButton)) {
            TooltipCompat.setTooltipText(button, button.getContentDescription());
        }

        binding.evaluationSwitch.setChecked(evaluationEnabled);
        binding.evaluationSwitch.setOnCheckedChangeListener(
                (btn, checked) -> {
                    evaluationEnabled = checked;
                    settings.setEvaluationDisplayEnabled(checked);
                    if (!checked) {
                        binding.evaluationText.setText("");
                        moveNotes.forgetLive();
                        updateMoveHistory();
                    } else {
                        maybeTriggerAnalysis();
                    }
                });

        refreshBoard();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        Runnable reopen = null;
        if (currentDialog != null && currentDialog.isShowing()) {
            if (currentDialog == reopenableDialog) {
                reopen = reopenDialog;
            }
            // Closed without its cancel action: it is shown again right away.
            currentDialog.setOnCancelListener(null);
            currentDialog.setOnDismissListener(null);
            currentDialog.dismiss();
        }
        reopenDialog = null;
        reopenableDialog = null;
        if (currentPopup != null) {
            currentPopup.dismiss();
            currentPopup = null;
        }
        bindViews();
        if (boardPhotoFlow != null) {
            boardPhotoFlow.onRotated();
        }
        if (reopen != null) {
            reopen.run();
        }
    }

    /**
     * Marks {@code dialog}, just shown as {@link #currentDialog}, to be shown again by {@code
     * reopen} after a rotation, which has to close it (see {@link #currentDialog}).
     */
    private void reopenOnRotation(Dialog dialog, Runnable reopen) {
        reopenableDialog = dialog;
        reopenDialog = reopen;
    }

    /**
     * Portrait: the board leaves the buttons below it and a few rows of the move list on the
     * screen, also in a window that is nearly square, where its width alone would push them off.
     */
    private void limitBoardToFit() {
        View root = binding.getRoot();
        View board = binding.boardView;
        // The heading above the list, not the list: a list squeezed to nothing is laid out
        // anywhere, the heading always right below the buttons.
        View heading = binding.moveHistoryLabel;
        if (getResources().getConfiguration().orientation
                        == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                || heading.getParent() != board.getParent()
                || heading.getTop() < board.getBottom()
                || root.getHeight() == 0) {
            return; // landscape: the moves stand beside the board
        }
        float density = getResources().getDisplayMetrics().density;
        int below = heading.getBottom() - board.getBottom();
        int minList = Math.round(72 * density);
        int max = root.getHeight() - root.getPaddingBottom() - board.getTop() - below - minList;
        // No limit while the board fits at the full width it would take without one: measured
        // from its parent, not from the board, which a limit set before has made narrower (that
        // dropped the limit every other layout, the board too large one time, too small the next).
        View parent = (View) board.getParent();
        int fullWidth = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        if (board.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams margins) {
            fullWidth -= margins.leftMargin + margins.rightMargin;
        }
        int wanted = max >= fullWidth ? 0 : Math.max(max, 0);
        root.post(
                () -> {
                    if (binding != null && binding.boardView == board) {
                        binding.boardView.setMaxSize(wanted);
                        // The view itself as narrow as the board, so that its constraints centre
                        // it; a match-constraint width would keep it full width, the board drawn
                        // at its left (0: no limit).
                        if (board.getLayoutParams()
                                instanceof
                                androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
                                        params) {
                            if (params.matchConstraintMaxWidth != wanted) {
                                params.matchConstraintMaxWidth = wanted;
                                board.setLayoutParams(params);
                            }
                        }
                    }
                });
    }

    /** Safe before {@link #bindViews} (a restored puzzle): bindViews applies it then. */
    private void setBoardFlipped(boolean flipped) {
        boardFlipped = flipped;
        if (binding != null) {
            binding.boardView.setFlipped(flipped);
        }
    }

    /**
     * After a step through the moves (undo, redo, a move in the history): the move that led to the
     * position is marked, and a piece picked up before is put down again.
     */
    private void showLastMoveOfGame() {
        String uci = game.lastMoveUci();
        if (uci != null) {
            setLastMove(UciMoves.from(uci), UciMoves.to(uci));
        } else {
            setLastMove(null, null);
        }
        if (binding != null) {
            binding.boardView.clearSelection();
        }
    }

    /** Safe before {@link #bindViews}, like {@link #setBoardFlipped}. */
    private void setLastMove(Square from, Square to) {
        lastMoveFrom = from;
        lastMoveTo = to;
        if (binding != null) {
            binding.boardView.setLastMove(from, to);
        }
    }

    private void startEngine() {
        String enginePath =
                getApplicationInfo().nativeLibraryDir + File.separator + "libstockfish.so";
        engine = new StockfishEngine(enginePath, new Handler(Looper.getMainLooper())::post);
        engine.setListener(this);
        searchFlow.setEngine(engine);

        // The NNUE net (~99 MB) is shipped as an APK asset instead of being
        // embedded in the engine binary (see app/stockfish.gradle); extract
        // it to app-private storage off the main thread before starting
        // the engine process.
        new Thread(
                        () -> {
                            try {
                                String path =
                                        NnueAssets.extractIfNeeded(
                                                asset ->
                                                        getApplicationContext()
                                                                .getAssets()
                                                                .open(asset),
                                                getApplicationContext().getFilesDir());
                                runOnUiThread(
                                        () -> {
                                            if (destroyed) {
                                                return;
                                            }
                                            nnuePath = path;
                                            engine.start();
                                        });
                            } catch (IOException e) {
                                runOnUiThread(
                                        () -> {
                                            if (!destroyed) {
                                                onEngineError(e);
                                            }
                                        });
                            }
                        },
                        "nnue-extract")
                .start();
    }

    // ---- Pegasus board -----------------------------------------------------

    private void onPegasusButtonClicked() {
        if (board.getConnectionState() == ConnectionState.CONNECTED) {
            board.disconnect();
            return;
        }
        // A board on USB needs neither Bluetooth nor a list to pick from.
        android.hardware.usb.UsbDevice usbBoard = AndroidDgtUsbTransport.attachedBoard(this);
        if (usbBoard != null) {
            connectUsbBoard(usbBoard);
            return;
        }
        if (!BlePermissions.allGranted(this)) {
            blePermissionLauncher.launch(BlePermissions.required());
            return;
        }
        if (!bluetoothOn()) {
            // The system's own request to switch it on, instead of a scan that cannot work.
            try {
                bluetoothEnableLauncher.launch(
                        new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE));
            } catch (RuntimeException e) {
                Toast.makeText(this, R.string.board_bluetooth_off, Toast.LENGTH_LONG).show();
            }
            return;
        }
        showPegasusScanDialog();
    }

    private boolean bluetoothOn() {
        android.bluetooth.BluetoothManager manager =
                getSystemService(android.bluetooth.BluetoothManager.class);
        android.bluetooth.BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        return adapter != null && adapter.isEnabled();
    }

    /** The system no longer asks: the permission was refused for good ("Don't allow" twice). */
    private boolean blePermissionDeniedForGood() {
        for (String permission : BlePermissions.required()) {
            if (ContextCompat.checkSelfPermission(this, permission)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED
                    && !shouldShowRequestPermissionRationale(permission)) {
                return true;
            }
        }
        return false;
    }

    private void showBlePermissionSettingsDialog() {
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(
                                android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
                                        ? R.string.board_location_permission_required
                                        : R.string.pegasus_permission_required)
                        .setMessage(
                                android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
                                        ? R.string.board_location_permission_settings_message
                                        : R.string.board_permission_settings_message)
                        .setPositiveButton(
                                R.string.action_open_settings,
                                (d, w) ->
                                        startActivity(
                                                new Intent(
                                                        android.provider.Settings
                                                                .ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.fromParts(
                                                                "package",
                                                                getPackageName(),
                                                                null))))
                        .setNegativeButton(R.string.action_cancel, null)
                        .show();
    }

    private void showPegasusScanDialog() {
        detection = null;
        // The scan is a Bluetooth LE one: a DGT e-Board's bridge (USB or classic Bluetooth) used
        // last time cannot make it. The device picked decides the type again.
        if (!boardType.isBluetooth()) {
            applyBoardType(BoardType.PEGASUS);
        }
        List<DiscoveredDevice> found = new ArrayList<>();
        // How many entries at the top of the list are recognised boards (by name).
        int[] boardCount = {0};
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        // DGT e-Boards on classic Bluetooth are paired in the system's settings, not found by the
        // scan: they head the list at once.
        Set<DiscoveredDevice> classicBoards = new HashSet<>();
        for (android.bluetooth.BluetoothDevice paired :
                AndroidDgtBluetoothTransport.pairedBoards(this)) {
            String name = pairedName(paired);
            DiscoveredDevice device = new DiscoveredDevice(name, paired.getAddress(), 0, null);
            classicBoards.add(device);
            found.add(boardCount[0], device);
            adapter.insert(name, boardCount[0]++);
        }

        // No board type to choose: connectWithDetection works it out from the device picked.
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_board_connect)
                        .setAdapter(
                                adapter,
                                (dialog, which) -> {
                                    board.stopScan();
                                    DiscoveredDevice picked = found.get(which);
                                    if (classicBoards.contains(picked)) {
                                        connectDgtBluetoothBoard(picked);
                                    } else if (ChessconnectAdapter.isAdvertisedBy(
                                            picked.getName(), picked.getAdvertisedServiceUuids())) {
                                        connectDgtBleBoard(picked);
                                    } else {
                                        connectWithDetection(picked);
                                    }
                                })
                        .setNegativeButton(
                                R.string.action_cancel, (dialog, which) -> board.stopScan())
                        .setOnDismissListener(dialog -> board.stopScan())
                        .show();
        AlertDialog scanDialog = (AlertDialog) currentDialog;

        Toast.makeText(this, R.string.pegasus_scan_empty, Toast.LENGTH_SHORT).show();
        board.startScan(
                new ScanListener() {
                    @Override
                    public void onDeviceFound(DiscoveredDevice device) {
                        if (device.getName() == null || device.getName().trim().isEmpty()) {
                            // Unnamed BLE devices clutter the list and are never a
                            // supported board; both always advertise a name.
                            return;
                        }
                        // The Chessnut Air advertises its name with a trailing newline.
                        // Just the advertised name: address and signal strength are developer
                        // detail. Recognised boards (by name or advertised service) go to the top
                        // of the list.
                        String label = device.getName().trim();
                        boolean isBoard =
                                BoardType.guessFromAdvertisement(
                                                        label, device.getAdvertisedServiceUuids())
                                                != null
                                        || ChessconnectAdapter.isAdvertisedBy(
                                                label, device.getAdvertisedServiceUuids());
                        runOnUiThread(
                                () -> {
                                    if (found.contains(device)) {
                                        return;
                                    }
                                    int index = isBoard ? boardCount[0]++ : found.size();
                                    found.add(index, device);
                                    adapter.insert(label, index);
                                });
                    }

                    @Override
                    public void onScanFinished() {
                        runOnUiThread(
                                () -> {
                                    if (boardCount[0] == 0
                                            && scanDialog.isShowing()
                                            && !destroyed) {
                                        // Said in the dialog itself, which stays for a device
                                        // that is listed under another name.
                                        scanDialog.setTitle(R.string.board_no_board_found);
                                    }
                                });
                    }

                    @Override
                    public void onScanFailed(TransportError error, String detail) {
                        int messageRes;
                        switch (error) {
                            case LOCATION_DISABLED:
                                messageRes = R.string.pegasus_location_required;
                                break;
                            case PERMISSION_DENIED:
                                messageRes = R.string.pegasus_permission_required;
                                break;
                            case BLUETOOTH_DISABLED:
                                messageRes = R.string.board_bluetooth_off;
                                break;
                            default:
                                messageRes = R.string.pegasus_scan_failed;
                                break;
                        }
                        runOnUiThread(
                                () -> {
                                    if (destroyed) {
                                        return;
                                    }
                                    // Nothing will be listed: the empty dialog goes.
                                    scanDialog.dismiss();
                                    Toast.makeText(MainActivity.this, messageRes, Toast.LENGTH_LONG)
                                            .show();
                                });
                    }
                },
                PEGASUS_SCAN_TIMEOUT_MS);
    }

    /**
     * The icon-only Pegasus button (see {@code secondaryButtonBar} in the layout) carries its
     * connect/disconnect state via icon + contentDescription instead of visible text - swaps to a
     * green-tinted variant of the same glyph rather than re-tinting the default one at runtime, to
     * avoid fighting whatever default icon tint the button's style applies.
     */
    private void updatePegasusButtonLabel(ConnectionState state) {
        if (binding == null) {
            return;
        }
        boolean connected = state == ConnectionState.CONNECTED;
        binding.pegasusButton.setIconResource(
                connected ? R.drawable.ic_pegasus_connected : R.drawable.ic_pegasus);
        ColorStateList green =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_primary));
        ColorStateList white =
                ColorStateList.valueOf(ContextCompat.getColor(this, android.R.color.white));
        binding.pegasusButton.setBackgroundTintList(
                connected ? green : boardButtonDefaultBackgroundTint);
        binding.pegasusButton.setIconTint(connected ? white : boardButtonDefaultIconTint);
        binding.pegasusButton.setContentDescription(
                connected
                        ? getString(R.string.menu_board_disconnect_format, boardLabel())
                        : getString(R.string.menu_board_connect));
        TooltipCompat.setTooltipText(
                binding.pegasusButton, binding.pegasusButton.getContentDescription());
    }

    /**
     * The actions a player needs rarely enough that they would only crowd the button row (see
     * res/menu/main_overflow.xml). Built fresh on every open, so visibility and enabled state
     * always reflect the current game: PGN and analysis make no sense inside a training drill,
     * export and analysis need at least one move, and analysis needs the engine and must not
     * already be running.
     */
    private void showOverflowMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.main_overflow, popup.getMenu());
        boolean training = mode == GameMode.TRAINING;
        // The whole game counts, also while an earlier position of it is on the board.
        boolean hasMoves = game.totalPlyCount() > 0;
        popup.getMenu().findItem(R.id.menuImportPgn).setVisible(!training);
        // In puzzle mode the game is the puzzle's position (or a practised mistake's), not one to
        // pass on.
        popup.getMenu()
                .findItem(R.id.menuExportPgn)
                .setVisible(!isDrillMode())
                .setEnabled(hasMoves);
        popup.getMenu().findItem(R.id.menuSavePgn).setVisible(!isDrillMode()).setEnabled(hasMoves);
        popup.getMenu()
                .findItem(R.id.menuAnalyzeGame)
                .setVisible(!isDrillMode())
                .setEnabled(
                        // After a failure it starts Stockfish again and then the analysis.
                        !searchFlow.isPostGameAnalysisRunning()
                                && (engineReady || engineFailed)
                                && hasMoves);
        // The banner offers this only while board and screen disagree; for trying the photo
        // recognition it is here as well, whatever stands on the board.
        popup.getMenu()
                .findItem(R.id.menuLoadPositionFromBoard)
                .setVisible(canPhotographBoard() && canLoadPositionFromBoard());
        popup.getMenu()
                .findItem(R.id.menuSaveBoardLog)
                .setVisible(getResources().getBoolean(R.bool.developer_records));
        popup.setOnMenuItemClickListener(
                item -> {
                    int id = item.getItemId();
                    if (id == R.id.menuLoadPositionFromBoard) {
                        askSideAndLoadPositionFromBoard();
                    } else if (id == R.id.menuOpeningLibrary) {
                        startActivity(new Intent(this, OpeningLibraryActivity.class));
                    } else if (id == R.id.menuImportPgn) {
                        confirmReplacingGame(() -> pgnImportLauncher.launch("*/*"));
                    } else if (id == R.id.menuExportPgn) {
                        exportGamePgn();
                    } else if (id == R.id.menuSavePgn) {
                        pgnSaveLauncher.launch(getString(R.string.app_name) + ".pgn");
                    } else if (id == R.id.menuAnalyzeGame) {
                        if (engineFailed) {
                            retryStockfishForPlayer();
                            resumeAnalysisWhenReady = true;
                            refreshBoard();
                        } else {
                            startGameAnalysis();
                        }
                    } else if (id == R.id.menuSaveBoardLog) {
                        boardLogLauncher.launch(
                                boardType.key() + "-log-" + System.currentTimeMillis() + ".txt");
                    } else if (id == R.id.menuProgress) {
                        startActivity(new Intent(this, ProgressActivity.class));
                    } else if (id == R.id.menuHelp) {
                        DocumentActivity.start(this, getString(R.string.help_asset));
                    } else if (id == R.id.menuPrivacyPolicy) {
                        DocumentActivity.start(this, DocumentActivity.PRIVACY_POLICY);
                    } else if (id == R.id.menuLicenses) {
                        DocumentActivity.start(this, DocumentActivity.LICENSES);
                    } else if (id == R.id.menuSupport) {
                        showSupportSheet();
                    } else {
                        return false;
                    }
                    return true;
                });
        popup.setOnDismissListener(menu -> currentPopup = null);
        currentPopup = popup;
        popup.show();
    }

    /**
     * Builds the bridge for {@code type}. Each board keeps its own bridge and transport; this
     * activity only ever holds one at a time and implements both listener interfaces.
     */
    private PhysicalBoardBridge createBoardBridge(BoardType type) {
        Context app = getApplicationContext();
        if (type == BoardType.DGT_USB) {
            return new DgtBoardAdapter(
                    new DgtGameBridge(
                            new AndroidDgtUsbTransport(app), new AndroidBoardScheduler(), this));
        }
        if (type == BoardType.DGT_BLUETOOTH) {
            return new DgtBoardAdapter(
                    new DgtGameBridge(
                            new AndroidDgtBluetoothTransport(app),
                            new AndroidBoardScheduler(),
                            this),
                    BoardType.DGT_BLUETOOTH);
        }
        if (type == BoardType.DGT_BLE) {
            return new DgtBoardAdapter(
                    new DgtGameBridge(
                            new AndroidPegasusBleTransport(app, ChessconnectAdapter.PROFILE),
                            new AndroidBoardScheduler(),
                            this),
                    BoardType.DGT_BLE);
        }
        if (type == BoardType.CHESSNUT) {
            return new ChessnutBoardAdapter(
                    new ChessnutGameBridge(
                            new AndroidPegasusBleTransport(app, ChessnutUuids.PROFILE),
                            new AndroidBoardScheduler(),
                            this));
        }
        return new PegasusBoardAdapter(
                new PegasusGameBridge(
                        new AndroidPegasusBleTransport(app), new AndroidBoardScheduler(), this));
    }

    /**
     * Replaces the current bridge with one for {@code type}: the old one is disconnected and shut
     * down (recording included) and the choice is persisted. No-op if {@code type} is current.
     */
    private void applyBoardType(BoardType type) {
        if (type == boardType) {
            return;
        }
        // Detach first: a late callback from the old bridge must not be attributed to the
        // new board (toasts and button label use boardType).
        board.detachListener();
        board.shutdown();
        boardType = type;
        settings.setBoardType(type);
        board = createBoardBridge(type);
        attachBoardClock();
        maybeStartPegasusRecording();
        updatePegasusButtonLabel(board.getConnectionState());
        updatePegasusMismatchText();
    }

    /**
     * Connects to a device picked from the scan list, working out its type on the way: the bridge
     * of the most likely type (advertised name, else the configured type) connects first; if its
     * transport then reports the type's GATT service missing, {@link #onTransportError} switches to
     * the next type and connects again. The type that succeeds is persisted by {@link
     * #applyBoardType}; the stored type only decides which candidate is tried first for a device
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
        Log.i(
                TAG,
                "Board type detection for '"
                        + (device.getName() == null ? "" : device.getName().trim())
                        + "': trying "
                        + detection.current()
                        + " (configured "
                        + boardType
                        + ")");
        applyBoardType(detection.current());
        board.connect(device.getAddress());
    }

    /**
     * A DGT e-Board plugged in starts the app (once the player has let it open for the device) or
     * reaches it while it runs: it connects right away, as if the board button had been tapped.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        connectUsbBoardIfPluggedIn(intent);
    }

    private void connectUsbBoardIfPluggedIn(Intent intent) {
        if (intent == null
                || !android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(
                        intent.getAction())
                || board.getConnectionState() != ConnectionState.DISCONNECTED) {
            return;
        }
        android.hardware.usb.UsbDevice usbBoard = AndroidDgtUsbTransport.attachedBoard(this);
        if (usbBoard != null) {
            connectUsbBoard(usbBoard);
        }
    }

    /** Connects to the DGT e-Board on USB: no type to work out, no scan. */
    private void connectUsbBoard(android.hardware.usb.UsbDevice device) {
        detection = null;
        boardDeviceName = null;
        Log.i(TAG, "DGT e-Board on USB: " + device.getDeviceName());
        applyBoardType(BoardType.DGT_USB);
        board.connect(device.getDeviceName());
    }

    /** Connects to a DGT e-Board paired over classic Bluetooth: no type to work out. */
    private void connectDgtBluetoothBoard(DiscoveredDevice device) {
        detection = null;
        boardDeviceName = device.getName();
        Log.i(TAG, "DGT e-Board on Bluetooth: " + device.getName());
        applyBoardType(BoardType.DGT_BLUETOOTH);
        board.connect(device.getAddress());
    }

    /**
     * Connects to a DGT e-Board behind a Chessconnect Adapter: known by what the adapter
     * advertises, so there is no type to work out.
     */
    private void connectDgtBleBoard(DiscoveredDevice device) {
        detection = null;
        boardDeviceName = device.getName();
        Log.i(TAG, "DGT e-Board behind a Bluetooth LE adapter: " + device.getName());
        applyBoardType(BoardType.DGT_BLE);
        board.connect(device.getAddress());
    }

    /** A paired device's name, or its address where the name cannot be read. */
    @android.annotation.SuppressLint("MissingPermission") // granted before the dialog opens
    private static String pairedName(android.bluetooth.BluetoothDevice device) {
        try {
            String name = device.getName();
            return name == null ? device.getAddress() : name;
        } catch (SecurityException e) {
            return device.getAddress();
        }
    }

    /** The board's name for messages: "Chessnut Air", "DGT Pegasus", ... */
    private String boardLabel() {
        return boardType.displayNameFor(boardDeviceName);
    }

    /**
     * Applies a move already confirmed as legal by an external source (the Stockfish engine, or the
     * physical board's own move detector) — shared by {@link #onBestMove} and {@link
     * #onPhysicalMoveConfirmed}. Human taps go through {@link #applyHumanMove} instead, since
     * promotion choice there comes from a dialog, not a UCI move string.
     */
    private void applyConfirmedMove(String uci, boolean isEngineMove) {
        checkClock();
        if (lostOnTime()) {
            // Too late: the time ran out. A move made on the board is put back.
            if (!isEngineMove) {
                syncPegasusPosition();
            }
            refreshBoard();
            return;
        }
        boolean guided = isEngineMove && board.getConnectionState() == ConnectionState.CONNECTED;
        Square to = UciMoves.to(uci);
        boolean wasCapture = game.isCapture(UciMoves.from(uci), to);
        // A guided engine move sounds on physical confirmation, not when applied.
        if (applyUciToGame(uci, !guided)) {
            if (guided) {
                board.guideEngineMove(uci);
                if (board.isGuideActive()) {
                    showMoveOnBoardClock();
                    engineMoveSoundPending = true;
                    engineMoveWasCapture = wasCapture;
                } else {
                    playMoveSound(wasCapture); // nothing to wait for
                }
            } else if (!isEngineMove) {
                maybeTriggerEngineMove();
            }
        }
        refreshBoard();
    }

    /**
     * Parses and applies a UCI move string to {@link #game} (last-move highlight + sound included),
     * without any of the mode-specific follow-up ({@link #applyConfirmedMove}'s
     * engine-guidance/next-move dispatch) — shared by that method and the training-mode move paths.
     */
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
        setLastMove(from, to);
        if (withSound) {
            playMoveSound(wasCapture);
        }
        scrollMoveHistoryToEnd = true;
        return true;
    }

    // ---- PegasusGameBridge.Listener / ChessnutGameBridge.Listener -------------

    @Override
    public void onConnectionStateChanged(ConnectionState state) {
        if (state != ConnectionState.CONNECTED) {
            batteryCritical = false; // the next connection reports afresh
        }
        updatePegasusButtonLabel(state);
        updatePegasusMismatchText();
        // Real-hardware finding: with the screen off, this Samsung device's
        // power management drops the active BLE GATT connection (status=8)
        // almost exactly at the screen-off timeout, and subsequent reconnect
        // attempts then also fail (status=147). Keep the screen on for the
        // whole connect/connected/reconnecting lifecycle; only a clean
        // DISCONNECTED releases it.
        if (state == ConnectionState.DISCONNECTED) {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        if (state == ConnectionState.CONNECTED) {
            detection = null; // the type that connected is the right one
            // The bridge only replays moves it actually observed (physical
            // moves, guided engine moves); on-screen play while the board
            // was disconnected leaves its own position stale. Push MoveAPiece's
            // authoritative position on every (re)connect so the board can
            // resume physical play correctly - see PegasusGameBridge
            // .syncBoardToPosition for how a mismatch is then resolved.
            if (mode != GameMode.PUZZLE) {
                board.syncBoardToPosition(game.toFen());
            }
            if (mode == GameMode.TRAINING) {
                // Re-issues the current hint (or resumes book-side play) if a
                // guide was mid-flight when the board disconnected - without
                // this, the LEDs would stay dark until the next move happens
                // to resolve things on its own.
                maybeAdvanceTraining();
            }
            Toast.makeText(
                            this,
                            getString(R.string.board_connected_format, boardLabel()),
                            Toast.LENGTH_SHORT)
                    .show();
        } else if (state == ConnectionState.DISCONNECTED) {
            Toast.makeText(
                            this,
                            getString(R.string.board_disconnected_format, boardLabel()),
                            Toast.LENGTH_SHORT)
                    .show();
        }
    }

    @Override
    public void onPhysicalMoveConfirmed(String uci) {
        if (mode == GameMode.PUZZLE) {
            return; // puzzles do not use the board yet
        }
        if (mode == GameMode.TRAINING) {
            onTrainingMoveConfirmedByDetection(uci);
            return;
        }
        if (endgameResult().isOver()) {
            syncPegasusPosition(); // the endgame is decided: the move is put back
            refreshBoard();
            return;
        }
        if (isPairedEngineMode() && game.sideToMove() == engineSide && game.canRedo()) {
            // An earlier position with the opponent to move (see jumpToPly): its move is not the
            // player's to choose. The reply it played then, made on the board, leads on in the
            // line; anything else is put back.
            if (uci.equals(game.redoMoveUci())) {
                // The board already stands on the position after the move: nothing to sync.
                boolean wasCapture = game.isCapture(UciMoves.from(uci), UciMoves.to(uci));
                game.redoMove();
                setLastMove(UciMoves.from(uci), UciMoves.to(uci));
                playMoveSound(wasCapture);
                refreshBoard();
            } else {
                syncPegasusPosition();
            }
            return;
        }
        applyConfirmedMove(uci, false);
    }

    @Override
    public void onBoardMismatch(boolean mismatched) {
        updatePegasusMismatchText();
        if (mismatched) {
            // The board shows the squares via LEDs, the screen shows the banner; any automatic
            // move due meanwhile is held back (see pegasusBlocksAutoMoves) until resolved.
            return;
        }
        if (heldEngineMoveUci != null && isPairedEngineMode()) {
            String uci = heldEngineMoveUci;
            heldEngineMoveUci = null;
            applyEngineReply(uci);
            return;
        }
        if (mode == GameMode.TRAINING) {
            trainingFlow.onBoardInSync();
        }
    }

    @Override
    public void onPromotionRequired() {
        if (mode == GameMode.PUZZLE) {
            return;
        }
        showPhysicalPromotionDialog();
    }

    @Override
    public void onAmbiguousMove(List<String> candidateUcis) {
        if (mode == GameMode.PUZZLE) {
            return;
        }
        showAmbiguousMoveDialog(candidateUcis);
    }

    @Override
    public void onGuideDeviation(boolean deviating) {
        updatePegasusMismatchText();
    }

    /**
     * Whether an automatic move (engine reply, book move) must currently be held back: the Pegasus
     * board is connected but not in sync with the game, so it could not be guided and the player
     * would be left with a screen that ran ahead of the board.
     */
    private boolean pegasusBlocksAutoMoves() {
        return board.getConnectionState() == ConnectionState.CONNECTED && !board.isBoardInSync();
    }

    /**
     * Applies an engine reply to the game and guides it on the physical board - or, while the board
     * is out of sync, holds it back in {@link #heldEngineMoveUci} until {@link #onBoardMismatch}
     * reports the board restored.
     */
    private void applyEngineReply(String uci) {
        checkClock();
        if (!lostOnTime() && pegasusBlocksAutoMoves()) {
            Log.i(TAG, "holding engine move " + uci + ": physical board not in sync");
            heldEngineMoveUci = uci;
            refreshBoard();
            return;
        }
        applyConfirmedMove(uci, true);
    }

    /** Banner + board highlight while the physical board disagrees with the position on screen. */
    private void updatePegasusMismatchText() {
        // Puzzles and practice do not use the board: it rests, lights dark; back in a game it is
        // checked against the position again.
        board.setResting(mode == GameMode.PUZZLE);
        if (binding == null) {
            return;
        }
        if (mode == GameMode.PUZZLE) {
            // Puzzles do not use the board yet, so it differing from the screen means nothing;
            // a connected board is told so instead.
            binding.boardView.setMismatchSquares(java.util.Collections.emptyList());
            if (board.getConnectionState() == ConnectionState.CONNECTED) {
                binding.pegasusMismatchText.setText(R.string.board_resting_puzzles);
                binding.pegasusMismatchText.setVisibility(View.VISIBLE);
            } else {
                binding.pegasusMismatchText.setVisibility(View.GONE);
            }
            return;
        }
        boolean mismatched =
                board.getConnectionState() == ConnectionState.CONNECTED
                        && board.isBoardMismatched();
        if (!mismatched) {
            binding.boardView.setMismatchSquares(java.util.Collections.emptyList());
            int pendingCapture =
                    board.getConnectionState() == ConnectionState.CONNECTED
                            ? board.pendingCaptureSquare()
                            : -1;
            int liftedPiece =
                    board.getConnectionState() == ConnectionState.CONNECTED
                            ? board.liftedPieceSquare()
                            : -1;
            if (pendingCapture >= 0) {
                binding.pegasusMismatchText.setText(
                        getString(
                                R.string.board_pending_capture_hint_format,
                                BoardState.squareName(pendingCapture)));
                binding.pegasusMismatchText.setVisibility(View.VISIBLE);
            } else if (liftedPiece >= 0) {
                binding.pegasusMismatchText.setText(liftedPieceHint(liftedPiece));
                binding.pegasusMismatchText.setVisibility(View.VISIBLE);
            } else if (batteryCritical && board.getConnectionState() == ConnectionState.CONNECTED) {
                binding.pegasusMismatchText.setText(
                        getString(R.string.pegasus_battery_critical_format, lastBatteryPercent));
                binding.pegasusMismatchText.setVisibility(View.VISIBLE);
            } else {
                binding.pegasusMismatchText.setVisibility(View.GONE);
            }
            return;
        }
        List<Square> squares = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int index : board.mismatchSquares()) {
            String name = BoardState.squareName(index);
            names.add(name);
            squares.add(Square.valueOf(name.toUpperCase(Locale.ROOT)));
        }
        binding.boardView.setMismatchSquares(squares);
        boolean autoMoveHeld =
                heldEngineMoveUci != null
                        || (mode == GameMode.TRAINING && trainingFlow.isAutoMoveHeld());
        int promotionSquare = board.promotionSquareAwaitingPiece();
        StringBuilder text =
                new StringBuilder(
                        promotionSquare >= 0
                                ? getString(
                                        R.string.board_promotion_piece_needed_format,
                                        BoardState.squareName(promotionSquare))
                                : getString(
                                        // A board without lights: the screen marks the squares.
                                        board.type().isDgtSerial()
                                                ? R.string.board_mismatch_on_screen
                                                : R.string.pegasus_board_mismatch));
        if (!names.isEmpty() && promotionSquare < 0) {
            text.append('\n')
                    .append(
                            getString(
                                    R.string.pegasus_mismatch_squares_format,
                                    String.join(", ", names)));
        }
        if (autoMoveHeld) {
            text.append('\n').append(getString(R.string.pegasus_auto_move_held));
        }
        if (canLoadPositionFromBoard()) {
            text.append('\n').append(getString(R.string.board_load_position_hint));
        }
        binding.pegasusMismatchText.setText(text.toString());
        binding.pegasusMismatchText.setVisibility(View.VISIBLE);
    }

    /**
     * Taking the board's position over is offered while a board is connected and disagrees with the
     * screen, outside the opening trainer (its lines always start from the initial position): for a
     * piece-identifying board (Chessnut) directly, for one that senses occupancy only (the Pegasus)
     * through a photo, where that is available (see {@link BoardPhotoFlow}).
     */
    private boolean canLoadPositionFromBoard() {
        return (board.canLoadPhysicalPosition() || canPhotographBoard())
                && board.getConnectionState() == ConnectionState.CONNECTED
                && mode != GameMode.TRAINING
                && mode != GameMode.PUZZLE
                && mode != GameMode.ENDGAME;
    }

    private boolean canPhotographBoard() {
        return BoardPhotoFlow.isAvailable(this) && board.physicalOccupancy() != null;
    }

    /** Tap on the mismatch banner: ask who is to move, then load the board's position. */
    private void onMismatchBannerClicked() {
        askSideAndLoadPositionFromBoard();
    }

    private void askSideAndLoadPositionFromBoard() {
        if (!canLoadPositionFromBoard()) {
            return;
        }
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_load_position_title)
                        .setMessage(R.string.dialog_load_position_side)
                        .setPositiveButton(
                                R.string.color_white,
                                (dialog, which) -> loadPositionFromBoard(true))
                        .setNegativeButton(
                                R.string.color_black,
                                (dialog, which) -> loadPositionFromBoard(false))
                        .setNeutralButton(R.string.action_cancel, null)
                        .show();
    }

    /**
     * Replaces the game with whatever stands on the board, keeping mode, opponent and colours; the
     * opponent moves right away if it is its turn. Mirrors {@link #startNewGame}'s resets.
     */
    private void loadPositionFromBoard(boolean whiteToMove) {
        if (!board.canLoadPhysicalPosition()) {
            // The board does not know its pieces: photograph it and let the user check the result.
            boolean[][] occupancy = board.physicalOccupancy();
            if (occupancy != null) {
                boardPhotoFlow.start(occupancy, whiteToMove, boardFlipped);
            }
            return;
        }
        String fen;
        try {
            fen = board.physicalPositionFen(whiteToMove);
        } catch (de.schliweb.chessnut.core.game.InvalidPositionException e) {
            showInvalidPosition(e);
            return;
        }
        loadPosition(fen);
    }

    private void showInvalidPosition(de.schliweb.chessnut.core.game.InvalidPositionException e) {
        int messageRes;
        switch (e.reason()) {
            case KINGS:
                messageRes = R.string.board_position_invalid_kings;
                break;
            case PAWN_ON_BACK_RANK:
                messageRes = R.string.board_position_invalid_pawns;
                break;
            case OPPONENT_IN_CHECK:
                messageRes = R.string.board_position_invalid_check;
                break;
            default:
                messageRes = R.string.board_position_invalid;
                break;
        }
        Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show();
    }

    /** Makes {@code fen} the game position, as {@link #loadPositionFromBoard} describes. */
    private void loadPosition(String fen) {
        if (!ChessGame.isPlayable(fen)) {
            Toast.makeText(this, R.string.board_position_invalid, Toast.LENGTH_LONG).show();
            return;
        }
        searchFlow.abandonPendingSearches();
        game.loadFen(fen);
        newGameStarted = false;
        gameClock = null;
        setLastMove(null, null);
        binding.boardView.setCheckedKingSquare(null);
        binding.boardView.setTrainingHint(null, null);
        binding.boardView.clearSelection();
        binding.undoButton.setEnabled(true);
        if (engineReady) {
            engine.newGame();
            if (mode == GameMode.ENGINE) {
                engine.setStrength(engineElo);
            } else {
                engine.setFullStrength();
            }
        }
        scrollMoveHistoryToEnd = true;
        refreshBoard();
        syncPegasusPosition();
        if (isPairedEngineMode()) {
            maybeTriggerEngineMove();
        }
    }

    @Override
    public void onEngineMoveGuidanceComplete() {
        BoardClock clock = boardClock();
        if (clock != null) {
            clock.endMove(); // the times again, see showBoardClock
        }
        if (mode == GameMode.PUZZLE) {
            return;
        }
        if (mode == GameMode.TRAINING && trainingFlow.onGuidanceComplete()) {
            return;
        }
        // MoveAPiece's own state was already updated when the engine move was
        // applied in applyConfirmedMove(); its clock and its deferred sound are left.
        checkClockMoveMade(); // now the player's time runs
        showClock();
        if (lostOnTime()) {
            refreshBoard();
        }
        if (engineMoveSoundPending) {
            engineMoveSoundPending = false;
            playMoveSound(engineMoveWasCapture);
        }
    }

    @Override
    public void onTransportError(TransportError error, String detail) {
        if (detection != null && BoardTypeDetection.isWrongProfileError(error)) {
            BoardType next = detection.next();
            if (next != null) {
                // Not this type: the old bridge is shut down by applyBoardType (which also
                // stops its automatic reconnect attempts), the next candidate connects.
                Log.i(TAG, "Not a " + boardType + " (" + error + "), trying " + next);
                applyBoardType(next);
                board.connect(detection.address());
                return;
            }
            // No supported board answered; leave the user's configured type in place.
            BoardType configured = detection.configured();
            detection = null;
            Log.w(TAG, "No board type matched (" + error + "); keeping " + configured);
            applyBoardType(configured);
        }
        Toast.makeText(this, transportErrorText(error), Toast.LENGTH_SHORT).show();
    }

    /** What went wrong with the board connection, in words rather than the error's name. */
    private int transportErrorText(TransportError error) {
        return switch (error) {
            case BLUETOOTH_DISABLED -> R.string.board_bluetooth_off;
            case LOCATION_DISABLED -> R.string.pegasus_location_required;
            case PERMISSION_DENIED ->
                    boardType == BoardType.DGT_USB
                            ? R.string.board_usb_permission_denied
                            : R.string.pegasus_permission_required;
            case SCAN_FAILED -> R.string.pegasus_scan_failed;
            case CONNECT_FAILED, CONNECT_TIMEOUT -> R.string.board_error_connect;
            case DISCONNECTED_UNEXPECTEDLY, RECONNECT_GIVEN_UP -> R.string.board_error_lost;
            case SERVICE_NOT_FOUND, CHARACTERISTIC_NOT_FOUND -> R.string.board_error_unsupported;
            case NOTIFICATION_SETUP_FAILED, WRITE_FAILED, DEVKEY_REJECTED ->
                    R.string.board_error_communication;
        };
    }

    /**
     * Shared by both listener interfaces. The reading on connect and a battery turning low are
     * worth a toast; a board about to shut itself down stays in the board line (see {@link
     * #updatePegasusMismatchText}) until the connection ends.
     */
    @Override
    public void onBatteryStatus(int percent, BatteryLevel level) {
        lastBatteryPercent = percent;
        batteryCritical = level == BatteryLevel.CRITICAL;
        if (batteryCritical) {
            updatePegasusMismatchText();
            return;
        }
        String message =
                level == BatteryLevel.LOW
                        ? getString(R.string.board_battery_low_format, boardLabel(), percent)
                        : getString(R.string.board_battery_format, boardLabel(), percent);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    /** What to say about a piece held in the air for a while: whose it is and where it may go. */
    private String liftedPieceHint(int square) {
        String name = BoardState.squareName(square);
        if (board.liftedPieceBelongsToOpponent()) {
            return getString(R.string.board_lifted_opponent_piece_format, name);
        }
        List<Integer> destinations = board.liftedPieceDestinations();
        if (destinations.isEmpty()) {
            return getString(R.string.board_lifted_piece_no_moves_format, name);
        }
        List<String> names = new ArrayList<>();
        for (int to : destinations) {
            names.add(BoardState.squareName(to));
        }
        return getString(R.string.board_lifted_piece_moves_format, name, String.join(", ", names));
    }

    /** Pegasus only: the board sat in a state worth a hint, or left it. */
    @Override
    public void onBoardHint() {
        updatePegasusMismatchText();
    }

    /**
     * Chessnut only: the board's NEW GAME button restarts whatever was last played - the same
     * training line once more, or a fresh game against the same opponent (Stockfish or Maia) with
     * the same colours - so a rematch never needs the phone in hand. Changing the setup stays with
     * the on-screen New Game button. Any open dialog (training complete, new game, ...) is
     * dismissed first so it cannot act on the game it was shown for.
     *
     * <p>A game still being played takes two presses in quick succession (see {@link
     * NewGamePressGate}), so a bumped button does not throw it away; the first press only says so,
     * on the board and on the screen.
     */
    @Override
    public void onNewGameButton() {
        if (pgnImportRunning) {
            return; // a game is being imported and replaces whatever NEW GAME would start
        }
        if (newGameGate.onPress(isGameInProgress()) == NewGamePressGate.Decision.ARMED) {
            board.playNewGameArmedSound();
            Toast.makeText(this, R.string.board_new_game_confirm, Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentDialog != null && currentDialog.isShowing()) {
            currentDialog.dismiss();
        }
        if (mode == GameMode.ENDGAME) {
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
        if (mode == GameMode.TRAINING) {
            TrainingSession session = trainingFlow.session();
            return session != null && !session.isComplete();
        }
        if (mode == GameMode.PUZZLE) {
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
        GameMode restartMode = modeFor(lastSetup.opponent());
        if (restartMode == GameMode.PUZZLE) {
            startPuzzles();
            return;
        }
        if (restartMode == GameMode.ENDGAME) {
            startEndgames();
            return;
        }
        // startNewGame takes the engine's side for ENGINE/MAIA, the human's otherwise.
        Side side =
                restartMode == GameMode.ENGINE || restartMode == GameMode.MAIA
                        ? lastSetup.side().flip()
                        : lastSetup.side();
        startNewGame(
                restartMode,
                side,
                engineElo,
                currentMaiaRating,
                lastSetup.opening(),
                lastSetup.hintsEnabled(),
                lastSetup.chess960(),
                lastSetup.opponentDeviates(),
                lastSetup.variations());
    }

    private static GameMode modeFor(Opponent opponent) {
        switch (opponent) {
            case HUMAN:
                return GameMode.HUMAN;
            case MAIA:
                return GameMode.MAIA;
            case TRAINER:
                return GameMode.TRAINING;
            case PUZZLE:
                return GameMode.PUZZLE;
            case ENDGAME:
                return GameMode.ENDGAME;
            default:
                return GameMode.ENGINE;
        }
    }

    private static Opponent opponentFor(GameMode gameMode) {
        switch (gameMode) {
            case HUMAN:
                return Opponent.HUMAN;
            case MAIA:
                return Opponent.MAIA;
            case TRAINING:
                return Opponent.TRAINER;
            case PUZZLE:
                return Opponent.PUZZLE;
            case ENDGAME:
                return Opponent.ENDGAME;
            default:
                return Opponent.STOCKFISH;
        }
    }

    private void rememberSetup(GameSetup setup) {
        // The trainer's opening stays for its next start, whatever is played meanwhile.
        setup = setup.keepingOpeningOf(lastSetup);
        lastSetup = setup;
        settings.setLastGameSetup(setup);
    }

    // ---- New game setup ----------------------------------------------------

    private void showNewGameDialog() {
        if (currentDialog != null && currentDialog.isShowing()) {
            return; // a second quick tap on New Game opens no second dialog
        }
        showNewGameDialog(
                lastSetup, engineElo, settings.getMaiaRating(), settings.getTimeControl(), null);
    }

    /**
     * The New Game dialog, filled with {@code prefill} and the two strengths; {@code onCancel} runs
     * when it is cancelled (null: nothing). After a rotation it comes back with what was chosen in
     * it so far.
     */
    private void showNewGameDialog(
            GameSetup prefill,
            int prefillElo,
            int prefillMaiaRating,
            TimeControl prefillClock,
            Runnable onCancel) {
        cancelNextPuzzle(); // no puzzle may replace the game behind the dialog
        DialogNewGameBinding dialogBinding = DialogNewGameBinding.inflate(getLayoutInflater());
        dialogBinding.strengthLabel.setText(getString(R.string.dialog_strength_format, prefillElo));
        dialogBinding.strengthSeekBar.setMax(ELO_MAX - ELO_MIN);
        dialogBinding.strengthSeekBar.setProgress(prefillElo - ELO_MIN);
        dialogBinding.strengthLabel.setLabelFor(dialogBinding.strengthSeekBar.getId());
        sliderSays(dialogBinding.strengthSeekBar, prefillElo);
        dialogBinding.openingLabel.setLabelFor(dialogBinding.openingSpinner.getId());
        stackWhenCramped(dialogBinding.difficultyGroup);
        dialogBinding.strengthSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        dialogBinding.strengthLabel.setText(
                                getString(R.string.dialog_strength_format, ELO_MIN + progress));
                        sliderSays(seekBar, ELO_MIN + progress);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
        setUpMaiaRatingSeekBar(
                dialogBinding.maiaRatingLabel, dialogBinding.maiaRatingSeekBar, prefillMaiaRating);

        List<String> openingNames = new ArrayList<>();
        for (OpeningLine line : OpeningRepository.ALL) {
            openingNames.add(OpeningNames.displayName(this, line));
        }
        ArrayAdapter<String> openingAdapter =
                new ArrayAdapter<>(this, R.layout.spinner_item_wrapping, openingNames);
        openingAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dialogBinding.openingSpinner.setAdapter(openingAdapter);
        dialogBinding.clockLabel.setLabelFor(dialogBinding.clockSpinner.getId());
        List<String> clockNames = new ArrayList<>();
        clockNames.add(getString(R.string.clock_none));
        for (TimeControl control : TimeControl.PRESETS) {
            clockNames.add(clockName(control));
        }
        ArrayAdapter<String> clockAdapter =
                new ArrayAdapter<>(this, R.layout.spinner_item_wrapping, clockNames);
        clockAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dialogBinding.clockSpinner.setAdapter(clockAdapter);
        dialogBinding.clockSpinner.setSelection(TimeControl.choiceIndex(prefillClock));

        fillEndgameSpinner(dialogBinding);

        // Pre-fill with what was last started; nothing runs until the user confirms.
        dialogBinding.opponentGroup.check(radioIdFor(dialogBinding, prefill.opponent()));
        dialogBinding.colorGroup.check(
                prefill.side() == Side.BLACK
                        ? dialogBinding.colorBlack.getId()
                        : dialogBinding.colorWhite.getId());
        int openingIndex = OpeningRepository.ALL.indexOf(prefill.opening());
        dialogBinding.openingSpinner.setSelection(Math.max(0, openingIndex));
        dialogBinding.hintCheckBox.setChecked(prefill.hintsEnabled());
        dialogBinding.deviateCheckBox.setChecked(prefill.opponentDeviates());
        dialogBinding.variationsCheckBox.setChecked(prefill.variations());
        dialogBinding.chess960CheckBox.setChecked(prefill.chess960());
        dialogBinding.difficultyGroup.check(
                prefill.puzzleDifficulty() == PuzzleDifficulty.EASIER
                        ? dialogBinding.difficultyEasier.getId()
                        : prefill.puzzleDifficulty() == PuzzleDifficulty.HARDER
                                ? dialogBinding.difficultyHarder.getId()
                                : dialogBinding.difficultyNormal.getId());

        dialogBinding.opponentGroup.setOnCheckedChangeListener(
                (group, checkedId) ->
                        updateDialogVisibility(
                                dialogBinding, modeForCheckedId(dialogBinding, checkedId)));
        dialogBinding.deviateCheckBox.setOnCheckedChangeListener(
                (box, checked) ->
                        updateDialogVisibility(
                                dialogBinding,
                                modeForCheckedId(
                                        dialogBinding,
                                        dialogBinding.opponentGroup.getCheckedRadioButtonId())));
        updateDialogVisibility(
                dialogBinding,
                modeForCheckedId(
                        dialogBinding, dialogBinding.opponentGroup.getCheckedRadioButtonId()));

        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_new_game_title)
                        .setView(dialogBinding.getRoot())
                        .setPositiveButton(
                                R.string.action_ok,
                                (dialog, which) -> {
                                    GameMode chosenMode =
                                            modeForCheckedId(
                                                    dialogBinding,
                                                    dialogBinding.opponentGroup
                                                            .getCheckedRadioButtonId());
                                    Side chosenColor =
                                            dialogBinding.colorWhite.isChecked()
                                                    ? Side.WHITE
                                                    : Side.BLACK;
                                    PuzzleDifficulty chosenDifficulty =
                                            dialogBinding.difficultyEasier.isChecked()
                                                    ? PuzzleDifficulty.EASIER
                                                    : dialogBinding.difficultyHarder.isChecked()
                                                            ? PuzzleDifficulty.HARDER
                                                            : PuzzleDifficulty.NORMAL;
                                    if (chosenMode == GameMode.PUZZLE
                                            || chosenMode == GameMode.ENDGAME) {
                                        // The puzzle or the endgame's position decides the
                                        // colour; the one in the dialog is kept for the other
                                        // opponents.
                                        rememberSetup(
                                                new GameSetup(
                                                                opponentFor(chosenMode),
                                                                chosenColor,
                                                                null,
                                                                dialogBinding.hintCheckBox
                                                                        .isChecked(),
                                                                false,
                                                                chosenDifficulty,
                                                                dialogBinding.deviateCheckBox
                                                                        .isChecked())
                                                        .withVariations(
                                                                dialogBinding.variationsCheckBox
                                                                        .isChecked()));
                                        if (chosenMode == GameMode.ENDGAME) {
                                            int chosen =
                                                    dialogBinding.dialogEndgameSpinner
                                                            .getSelectedItemPosition();
                                            if (chosen >= 0 && chosen < Endgame.values().length) {
                                                endgameChoice = Endgame.values()[chosen];
                                                settings.setLastEndgame(endgameChoice);
                                            }
                                            startEndgames();
                                        } else {
                                            startPuzzles();
                                        }
                                        return;
                                    }
                                    // Kept for the next puzzles, whatever is started now.
                                    rememberSetup(
                                            new GameSetup(
                                                            lastSetup.opponent(),
                                                            lastSetup.side(),
                                                            lastSetup.opening(),
                                                            lastSetup.hintsEnabled(),
                                                            lastSetup.chess960(),
                                                            chosenDifficulty,
                                                            lastSetup.opponentDeviates())
                                                    .withVariations(lastSetup.variations()));
                                    int chosenElo =
                                            ELO_MIN + dialogBinding.strengthSeekBar.getProgress();
                                    int chosenMaiaRating =
                                            MaiaRatings.ALL.get(
                                                    dialogBinding.maiaRatingSeekBar.getProgress());
                                    // ENGINE/MAIA: chosenColor is the human's own color, so the
                                    // opponent
                                    // plays the opposite side. TRAINING: chosenColor directly names
                                    // the
                                    // side being trained - do not invert it here.
                                    Side chosenSide =
                                            chosenMode == GameMode.ENGINE
                                                            || chosenMode == GameMode.MAIA
                                                    ? (chosenColor == Side.WHITE
                                                            ? Side.BLACK
                                                            : Side.WHITE)
                                                    : chosenColor;
                                    OpeningLine chosenOpening =
                                            chosenMode == GameMode.TRAINING
                                                    ? OpeningRepository.ALL.get(
                                                            dialogBinding.openingSpinner
                                                                    .getSelectedItemPosition())
                                                    : null;
                                    if (offersClock(chosenMode)) {
                                        settings.setTimeControl(chosenClock(dialogBinding));
                                    }
                                    boolean chosenHints = dialogBinding.hintCheckBox.isChecked();
                                    boolean chosenChess960 =
                                            dialogBinding.chess960CheckBox.isChecked();
                                    startNewGame(
                                            chosenMode,
                                            chosenSide,
                                            chosenElo,
                                            chosenMaiaRating,
                                            chosenOpening,
                                            chosenHints,
                                            chosenChess960,
                                            dialogBinding.deviateCheckBox.isChecked(),
                                            dialogBinding.variationsCheckBox.isChecked());
                                })
                        .setNegativeButton(R.string.action_cancel, null)
                        .show();
        widenNewGameDialog(currentDialog);
        keepNewGameDialogHeight(dialogBinding);
        if (onCancel != null) {
            currentDialog.setOnCancelListener(d -> onCancel.run());
            ((AlertDialog) currentDialog)
                    .getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setOnClickListener(
                            v -> {
                                currentDialog.dismiss();
                                onCancel.run();
                            });
        }
        reopenOnRotation(
                currentDialog,
                () -> {
                    int shown = dialogBinding.dialogEndgameSpinner.getSelectedItemPosition();
                    newGameDialogEndgame =
                            shown >= 0 && shown < Endgame.values().length
                                    ? Endgame.values()[shown]
                                    : null;
                    showNewGameDialog(
                            newGameDraft(dialogBinding),
                            ELO_MIN + dialogBinding.strengthSeekBar.getProgress(),
                            MaiaRatings.ALL.get(dialogBinding.maiaRatingSeekBar.getProgress()),
                            chosenClock(dialogBinding),
                            onCancel);
                });
    }

    /**
     * The endgames in the New Game dialog, ticked once done, on the one trained last - or, after a
     * rotation, on the one the dialog showed before it.
     */
    private void fillEndgameSpinner(DialogNewGameBinding dialogBinding) {
        List<String> names = new ArrayList<>();
        for (Endgame endgame : Endgame.values()) {
            String name = endgameName(endgame);
            names.add(endgameProgress.isMastered(endgame) ? "✓ " + name : name);
        }
        ArrayAdapter<String> adapter =
                // Wrapping: the end of a long name tells "win" from "hold the draw".
                new ArrayAdapter<>(this, R.layout.spinner_item_wrapping, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dialogBinding.dialogEndgameSpinner.setAdapter(adapter);
        dialogBinding.dialogEndgameLabel.setLabelFor(dialogBinding.dialogEndgameSpinner.getId());
        Endgame shown = newGameDialogEndgame != null ? newGameDialogEndgame : endgameChoice;
        newGameDialogEndgame = null;
        dialogBinding.dialogEndgameSpinner.setSelection(shown.ordinal());
    }

    /** The widest the New Game dialog gets in landscape, see {@link #widenNewGameDialog}. */
    private static final int NEW_GAME_DIALOG_LANDSCAPE_WIDTH_DP = 740;

    /**
     * In landscape the New Game dialog shows the opponents in two columns next to their settings
     * (layout-land/dialog_new_game.xml) and needs more width for that than a dialog gets by itself.
     */
    private void widenNewGameDialog(android.app.Dialog dialog) {
        android.view.Window window = dialog.getWindow();
        android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
        if (window == null
                || getResources().getConfiguration().orientation
                        != android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            return;
        }
        int wanted = Math.round(NEW_GAME_DIALOG_LANDSCAPE_WIDTH_DP * metrics.density);
        int margin = Math.round(32 * metrics.density);
        window.setLayout(
                Math.min(wanted, metrics.widthPixels - 2 * margin),
                android.view.WindowManager.LayoutParams.WRAP_CONTENT);
    }

    /**
     * The New Game dialog keeps the height of its tallest choice of opponent, so that choosing
     * another one does not move the dialog - and the next tap does not land on another option.
     */
    private void keepNewGameDialogHeight(DialogNewGameBinding dialogBinding) {
        View content = (View) dialogBinding.opponentLabel.getParent();
        content.post(
                () -> {
                    int width = content.getWidth();
                    if (width == 0) {
                        return;
                    }
                    int checked = dialogBinding.opponentGroup.getCheckedRadioButtonId();
                    int tallest = 0;
                    for (GameMode candidate : GameMode.values()) {
                        updateDialogVisibility(dialogBinding, candidate);
                        content.measure(
                                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                        tallest = Math.max(tallest, content.getMeasuredHeight());
                    }
                    updateDialogVisibility(dialogBinding, modeForCheckedId(dialogBinding, checked));
                    if (content
                            instanceof androidx.constraintlayout.widget.ConstraintLayout layout) {
                        layout.setMinHeight(tallest);
                    } else {
                        content.setMinimumHeight(tallest);
                    }
                });
    }

    /** What the New Game dialog shows at the moment, to show it again so after a rotation. */
    private GameSetup newGameDraft(DialogNewGameBinding dialogBinding) {
        GameMode draftMode =
                modeForCheckedId(
                        dialogBinding, dialogBinding.opponentGroup.getCheckedRadioButtonId());
        int openingIndex = dialogBinding.openingSpinner.getSelectedItemPosition();
        return new GameSetup(
                        opponentFor(draftMode),
                        dialogBinding.colorBlack.isChecked() ? Side.BLACK : Side.WHITE,
                        openingIndex >= 0 && openingIndex < OpeningRepository.ALL.size()
                                ? OpeningRepository.ALL.get(openingIndex)
                                : lastSetup.opening(),
                        dialogBinding.hintCheckBox.isChecked(),
                        dialogBinding.chess960CheckBox.isChecked(),
                        dialogBinding.difficultyEasier.isChecked()
                                ? PuzzleDifficulty.EASIER
                                : dialogBinding.difficultyHarder.isChecked()
                                        ? PuzzleDifficulty.HARDER
                                        : PuzzleDifficulty.NORMAL,
                        dialogBinding.deviateCheckBox.isChecked())
                .withVariations(dialogBinding.variationsCheckBox.isChecked());
    }

    private static int radioIdFor(DialogNewGameBinding dialogBinding, Opponent opponent) {
        switch (opponent) {
            case HUMAN:
                return dialogBinding.opponentHuman.getId();
            case MAIA:
                return dialogBinding.opponentMaia.getId();
            case TRAINER:
                return dialogBinding.opponentTraining.getId();
            case PUZZLE:
                return dialogBinding.opponentPuzzle.getId();
            case ENDGAME:
                return dialogBinding.opponentEndgame.getId();
            default:
                return dialogBinding.opponentEngine.getId();
        }
    }

    private GameMode modeForCheckedId(DialogNewGameBinding dialogBinding, int checkedId) {
        if (checkedId == dialogBinding.opponentEngine.getId()) {
            return GameMode.ENGINE;
        }
        if (checkedId == dialogBinding.opponentMaia.getId()) {
            return GameMode.MAIA;
        }
        if (checkedId == dialogBinding.opponentTraining.getId()) {
            return GameMode.TRAINING;
        }
        if (checkedId == dialogBinding.opponentPuzzle.getId()) {
            return GameMode.PUZZLE;
        }
        if (checkedId == dialogBinding.opponentEndgame.getId()) {
            return GameMode.ENDGAME;
        }
        return GameMode.HUMAN;
    }

    private void updateDialogVisibility(DialogNewGameBinding dialogBinding, GameMode dialogMode) {
        // A puzzle decides the colour itself; it offers the difficulty instead.
        int colorVisibility =
                dialogMode == GameMode.HUMAN
                                || dialogMode == GameMode.PUZZLE
                                || dialogMode == GameMode.ENDGAME
                        ? android.view.View.GONE
                        : android.view.View.VISIBLE;
        int difficultyVisibility =
                dialogMode == GameMode.PUZZLE ? android.view.View.VISIBLE : android.view.View.GONE;
        dialogBinding.difficultyLabel.setVisibility(difficultyVisibility);
        dialogBinding.difficultyGroup.setVisibility(difficultyVisibility);
        int strengthVisibility =
                dialogMode == GameMode.ENGINE ? android.view.View.VISIBLE : android.view.View.GONE;
        // In the trainer, Maia's rating matters once it may leave the line.
        int maiaRatingVisibility =
                dialogMode == GameMode.MAIA
                                || (dialogMode == GameMode.TRAINING
                                        && dialogBinding.deviateCheckBox.isChecked())
                        ? android.view.View.VISIBLE
                        : android.view.View.GONE;
        int openingVisibility =
                dialogMode == GameMode.TRAINING
                        ? android.view.View.VISIBLE
                        : android.view.View.GONE;
        dialogBinding.colorLabel.setVisibility(colorVisibility);
        dialogBinding.colorGroup.setVisibility(colorVisibility);
        dialogBinding.strengthLabel.setVisibility(strengthVisibility);
        dialogBinding.strengthSeekBar.setVisibility(strengthVisibility);
        dialogBinding.maiaRatingLabel.setVisibility(maiaRatingVisibility);
        dialogBinding.maiaRatingSeekBar.setVisibility(maiaRatingVisibility);
        dialogBinding.openingLabel.setVisibility(openingVisibility);
        dialogBinding.openingSpinner.setVisibility(openingVisibility);
        int endgameVisibility =
                dialogMode == GameMode.ENDGAME ? android.view.View.VISIBLE : android.view.View.GONE;
        dialogBinding.dialogEndgameLabel.setVisibility(endgameVisibility);
        dialogBinding.dialogEndgameSpinner.setVisibility(endgameVisibility);
        dialogBinding.hintCheckBox.setVisibility(openingVisibility);
        dialogBinding.deviateCheckBox.setVisibility(openingVisibility);
        dialogBinding.variationsCheckBox.setVisibility(openingVisibility);
        int clockVisibility =
                offersClock(dialogMode) ? android.view.View.VISIBLE : android.view.View.GONE;
        dialogBinding.clockLabel.setVisibility(clockVisibility);
        dialogBinding.clockSpinner.setVisibility(clockVisibility);
        dialogBinding.chess960CheckBox.setVisibility(
                GameSetup.supportsChess960(opponentFor(dialogMode))
                        ? android.view.View.VISIBLE
                        : android.view.View.GONE);
    }

    /**
     * Shared by {@link #showNewGameDialog} and {@link #showContinueFreePlayDialog}. Mirrors
     * strengthSeekBar's own live-label-while-dragging pattern, except the SeekBar's progress is an
     * index into {@link MaiaRatings#ALL}, not the rating itself, so it can only land on the ratings
     * the app offers.
     */
    private void setUpMaiaRatingSeekBar(TextView label, SeekBar seekBar) {
        setUpMaiaRatingSeekBar(label, seekBar, settings.getMaiaRating());
    }

    /**
     * A screen reader reads a slider's rating, not its position in percent, and names it by the
     * label above it.
     */
    private static void sliderSays(SeekBar seekBar, int rating) {
        androidx.core.view.ViewCompat.setStateDescription(seekBar, String.valueOf(rating));
    }

    private void setUpMaiaRatingSeekBar(TextView label, SeekBar seekBar, int initialRating) {
        label.setLabelFor(seekBar.getId());
        sliderSays(seekBar, initialRating);
        label.setText(getString(R.string.dialog_maia_rating_format, initialRating));
        seekBar.setMax(MaiaRatings.ALL.size() - 1);
        seekBar.setProgress(MaiaRatings.ALL.indexOf(initialRating));
        seekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        label.setText(
                                getString(
                                        R.string.dialog_maia_rating_format,
                                        MaiaRatings.ALL.get(progress)));
                        sliderSays(seekBar, MaiaRatings.ALL.get(progress));
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
    }

    private void startNewGame(
            GameMode chosenMode,
            Side chosenSide,
            int chosenElo,
            int chosenMaiaRating,
            OpeningLine chosenOpening,
            boolean hintsEnabled,
            boolean chess960,
            boolean opponentDeviates,
            boolean variations) {
        searchFlow.abandonPendingSearches();
        restartEngineIfFailed();
        trainingFlow.stop();
        stopPuzzles();

        // chosenSide is the engine's side for ENGINE/MAIA and the human's otherwise; the
        // remembered setup always holds the human's.
        boolean pairedEngine = chosenMode == GameMode.ENGINE || chosenMode == GameMode.MAIA;
        rememberSetup(
                new GameSetup(
                                opponentFor(chosenMode),
                                pairedEngine ? chosenSide.flip() : chosenSide,
                                // A game of another kind keeps the trainer's opening for its next
                                // start.
                                chosenOpening != null ? chosenOpening : lastSetup.opening(),
                                hintsEnabled,
                                chess960,
                                lastSetup.puzzleDifficulty(),
                                opponentDeviates)
                        .withVariations(variations));

        mode = chosenMode;
        engineSide =
                (chosenMode == GameMode.ENGINE || chosenMode == GameMode.MAIA)
                        ? chosenSide
                        : engineSide;
        engineElo = chosenElo;
        settings.setEngineElo(engineElo);
        if (mode == GameMode.TRAINING) {
            // The line as it is: a repeated one, or the main line if no variations are wanted.
            boolean open = repeatSameLine || !variations;
            settings.setTrainingLineOpen(open);
            if (open) {
                trainingFlow.startLine(chosenOpening, chosenSide, hintsEnabled, opponentDeviates);
            } else {
                trainingFlow.start(chosenOpening, chosenSide, hintsEnabled, opponentDeviates);
            }
        }
        repeatSameLine = false;
        trainingSession = trainingFlow.session();
        binding.undoButton.setEnabled(true);

        newGameStarted = true;
        TimeControl control = settings.getTimeControl();
        gameClock =
                offersClock(mode) && control != null
                        ? new GameClock(control, pairedEngine ? chosenSide.flip() : null)
                        : null;
        if (lastSetup.chess960()) {
            // A new starting position for every game, also for a rematch from the board's NEW
            // GAME button.
            game.resetChess960(Chess960.random(ThreadLocalRandom.current()));
            board.resetForNewGame(game.startFen());
        } else {
            game.reset();
            board.resetForNewGame();
        }
        boolean flip =
                (isPairedEngineMode() && engineSide == Side.WHITE)
                        || (mode == GameMode.TRAINING && chosenSide == Side.BLACK);
        setBoardFlipped(flip);
        setLastMove(null, null);
        binding.boardView.setCheckedKingSquare(null);
        binding.boardView.setTrainingHint(null, null);
        binding.boardView.clearSelection();

        if (engineReady) {
            engine.newGame();
            if (mode == GameMode.ENGINE) {
                engine.setStrength(engineElo);
            } else {
                engine.setFullStrength();
            }
        }
        if (mode == GameMode.MAIA) {
            currentMaiaRating = chosenMaiaRating;
            settings.setMaiaRating(chosenMaiaRating);
            loadMaiaEngine(chosenMaiaRating);
        } else if (mode == GameMode.TRAINING) {
            if (opponentDeviates) {
                settings.setMaiaRating(chosenMaiaRating); // chosen in the dialog for this
            }
            loadTrainingOpponent();
        }

        refreshBoard();
        if (isPairedEngineMode()) {
            maybeTriggerEngineMove();
        } else if (mode == GameMode.TRAINING) {
            maybeAdvanceTraining();
        }
    }

    // ---- The clock ------------------------------------------------------------

    /** The time chosen in the New Game dialog's clock list; null for "No clock". */
    private static TimeControl chosenClock(DialogNewGameBinding dialogBinding) {
        return TimeControl.ofChoice(dialogBinding.clockSpinner.getSelectedItemPosition());
    }

    /** "10 min", "15 min + 10 s". */
    private String clockName(TimeControl control) {
        return control.increment() == 0
                ? getString(R.string.clock_minutes_format, control.minutes())
                : getString(
                        R.string.clock_minutes_increment_format,
                        control.minutes(),
                        control.increment());
    }

    /** What {@link #saveGame} keeps of the clock; null without one. */
    private String clockKey() {
        return gameClock == null ? null : gameClock.toKey(SystemClock.elapsedRealtime());
    }

    /** Whether the game ended because a side ran out of time. */
    private boolean lostOnTime() {
        return hasClock() && gameClock.flagged() != null;
    }

    /** Whether a game of {@code mode} can be played with a clock: not the trainer, not a puzzle. */
    private static boolean offersClock(GameMode mode) {
        return mode == GameMode.HUMAN || mode == GameMode.ENGINE || mode == GameMode.MAIA;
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
     * Brings the clock up to the game: its time runs for the side to move while a game against
     * Stockfish or Maia is played on in front, not while it is analysed, the analysis report is
     * open or the engine's move waits for the physical board to be put right. Returns true when a
     * side ran out of time just now.
     */
    private boolean updateClock() {
        return updateClock(isOpponentsMoveCarriedOut());
    }

    /** Whether the opponent's move still has to be made on the physical board. */
    private boolean isOpponentsMoveCarriedOut() {
        return board.getConnectionState() == ConnectionState.CONNECTED && board.isGuideActive();
    }

    private boolean updateClock(boolean carryingOut) {
        if (!hasClock()) {
            return false;
        }
        boolean going =
                inFront
                        && !searchFlow.isPostGameAnalysisRunning()
                        && (reportDialog == null || !reportDialog.isShowing())
                        && heldEngineMoveUci == null;
        return gameClock.update(game, going, carryingOut, SystemClock.elapsedRealtime());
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
            return getString(R.string.status_time_draw);
        }
        if (gameClock.player() == null) {
            return getString(
                    gameClock.flagged() == Side.WHITE
                            ? R.string.status_white_lost_on_time
                            : R.string.status_black_lost_on_time);
        }
        if (gameClock.flagged() == gameClock.player()) {
            return getString(R.string.status_lost_on_time);
        }
        return getString(
                R.string.status_opponent_lost_on_time,
                mode == GameMode.MAIA ? "Maia" : "Stockfish");
    }

    private void onClockTick() {
        if (binding == null) {
            return;
        }
        if (updateClock()) {
            timeUp();
            refreshBoard(); // shows the end, and the clock
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (gameClock != null
                && gameClock.running() != null
                && now - clockSavedAt >= CLOCK_SAVE_MS) {
            clockSavedAt = now;
            saveGame();
        }
        showClock();
    }

    /**
     * The row of the two clocks above the board, the player's (or White's) first, and the next look
     * at it while one runs; gone in a game without a clock.
     */
    private void showClock() {
        clockHandler.removeCallbacks(clockTick);
        if (!hasClock()) {
            binding.clockRow.setVisibility(android.view.View.GONE);
            showBoardClock(false); // stops the board's, should it still run
            return;
        }
        binding.clockRow.setVisibility(android.view.View.VISIBLE);
        long now = SystemClock.elapsedRealtime();
        showClockFace(binding.clockPlayer, gameClock.firstShown(), now);
        showClockFace(binding.clockOpponent, gameClock.firstShown().flip(), now);
        showBoardClock(false);
        if (inFront && (gameClock.running() != null || gameClock.isCarryingOut())) {
            clockHandler.postDelayed(clockTick, CLOCK_TICK_MS);
        }
    }

    // ---- A clock on the physical board (a DGT3000 on a DGT e-Board) ----------------------

    /** The clock last announced as connected, see {@link #attachBoardClock}. */
    private String boardClockAnnounced;

    /** What the board's clock was last told, see {@link #showBoardClock}; null for nothing yet. */
    private String boardClockShown;

    /** Once a clock on the new board answers, it shows the game's times. */
    private void attachBoardClock() {
        boardClockShown = null;
        BoardClock clock = board.clock();
        if (clock != null) {
            clock.setOnFound(
                    () -> {
                        boardClockShown = null;
                        if (binding == null || destroyed) {
                            return;
                        }
                        if (!clock.name().equals(boardClockAnnounced)) {
                            // Once per clock, not at every new connection to the same one.
                            boardClockAnnounced = clock.name();
                            Toast.makeText(
                                            this,
                                            getString(R.string.board_clock_found, clock.name()),
                                            Toast.LENGTH_SHORT)
                                    .show();
                        }
                        if (hasClock()) {
                            showBoardClock(true);
                        }
                        if (board.isGuideActive()) {
                            showMoveOnBoardClock(); // found while the move waits for the board
                        }
                    });
        }
    }

    /** The clock on the connected board, once it has answered; null otherwise. */
    private BoardClock boardClock() {
        if (board == null || board.getConnectionState() != ConnectionState.CONNECTED) {
            return null;
        }
        BoardClock clock = board.clock();
        return clock != null && clock.name() != null ? clock : null;
    }

    /**
     * Sets the board's clock to the app's when something changed there: a move, a side's time
     * starting or stopping. In between it counts by itself; the app's clock is the one that counts.
     */
    private void showBoardClock(boolean force) {
        BoardClock clock = boardClock();
        if (clock == null) {
            boardClockShown = null;
            return;
        }
        if (!hasClock()) {
            if (boardClockShown != null) {
                // Left for a game without a clock, puzzles or the trainer: the board's stops too.
                boardClockShown = null;
                clock.stop();
                clock.endMove();
            }
            return;
        }
        Side running = gameClock.running();
        String state =
                running
                        + "|"
                        + game.moveCount()
                        + "|"
                        + game.toFen()
                        + "|"
                        + gameClock.flagged()
                        + "|"
                        + gameClock.control();
        if (!force && state.equals(boardClockShown)) {
            return;
        }
        boardClockShown = state;
        long now = SystemClock.elapsedRealtime();
        clock.showTimes(
                gameClock.remaining(Side.WHITE, now),
                gameClock.remaining(Side.BLACK, now),
                running == null
                        ? null
                        : running == Side.WHITE
                                ? de.schliweb.pegasus.core.chess.PieceColor.WHITE
                                : de.schliweb.pegasus.core.chess.PieceColor.BLACK);
    }

    /** The engine's move just made in the game, on the board's clock until it is on the board. */
    private void showMoveOnBoardClock() {
        BoardClock clock = boardClock();
        if (clock == null || game.moveCount() == 0) {
            return;
        }
        String[] tokens = game.toSan().trim().split("\\s+");
        String san = tokens[tokens.length - 1];
        String[] fen = game.toFen().split(" ");
        // The side that moved is not the side to move; after Black's move the number went up.
        boolean whiteMoved = game.sideToMove() == Side.BLACK;
        int number = Integer.parseInt(fen[5]) - (whiteMoved ? 0 : 1);
        clock.showMove(
                san,
                game.lastMoveUci(),
                Math.max(1, number),
                whiteMoved
                        ? de.schliweb.pegasus.core.chess.PieceColor.WHITE
                        : de.schliweb.pegasus.core.chess.PieceColor.BLACK);
    }

    /**
     * One clock: the running one filled like the current move in the move list, red below 20
     * seconds and once out of time, the others outlined like the buttons.
     */
    private void showClockFace(TextView face, Side side, long now) {
        long left = gameClock.remaining(side, now);
        boolean running = gameClock.running() == side;
        boolean low = gameClock.flagged() == side || (running && left < CLOCK_LOW_MS);
        String time = GameClock.text(left);
        if (!time.contentEquals(face.getText())) {
            face.setText(time);
        }
        // The side belongs to it: the next game may be played with the other colour.
        int state = (low ? 2 : running ? 1 : 0) + (side == Side.WHITE ? 0 : 3);
        Object shown = face.getTag();
        if (!(shown instanceof Integer previous) || previous != state) {
            face.setTag(state);
            face.setBackgroundResource(
                    low
                            ? R.drawable.clock_background_low
                            : running
                                    ? R.drawable.clock_background_running
                                    : R.drawable.clock_background_idle);
            face.setTextColor(
                    low
                            ? getColor(R.color.clock_low_text)
                            : running
                                    ? getColor(R.color.move_current_text)
                                    : MaterialColors.getColor(
                                            face,
                                            com.google.android.material.R.attr.colorOnSurface));
            face.setTypeface(
                    null,
                    low || running
                            ? android.graphics.Typeface.BOLD
                            : android.graphics.Typeface.NORMAL);
            face.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    side == Side.WHITE ? R.drawable.clock_dot_white : R.drawable.clock_dot_black,
                    0,
                    0,
                    0);
        }
        String sideName =
                getString(
                        side == Side.WHITE ? R.string.clock_side_white : R.string.clock_side_black);
        String spoken = running ? getString(R.string.clock_running_format, time) : time;
        face.setContentDescription(getString(R.string.clock_description_format, sideName, spoken));
    }

    /**
     * Whether the current {@link #mode} plays exactly one opponent reply after each human move
     * (Stockfish or Maia) - as opposed to {@code HUMAN} (no opponent turn at all) or {@code
     * TRAINING} (its own book-move logic). Shared by every place that treats a human move and its
     * paired opponent reply as one unit: undo and redo skip past the reply together rather than
     * landing between the two. Clicking a move in the history does not, see {@link #jumpToPly}.
     */
    private boolean isPairedEngineMode() {
        return mode == GameMode.ENGINE || mode == GameMode.MAIA || mode == GameMode.ENDGAME;
    }

    /**
     * The opening trainer or a puzzle: a fixed line to find, so no evaluation, engine hints, move
     * grades or game analysis, and a plain move history without jumping around in it.
     */
    private boolean isDrillMode() {
        // An evaluation such as "mate in 8" or a hint would give an endgame away just the same.
        return mode == GameMode.TRAINING || mode == GameMode.PUZZLE || mode == GameMode.ENDGAME;
    }

    // ---- Board <-> game glue -------------------------------------------------

    private final androidx.activity.OnBackPressedCallback practiceBack =
            new androidx.activity.OnBackPressedCallback(false) {
                @Override
                public void handleOnBackPressed() {
                    if (puzzleSession.isPractising()) {
                        returnToGame();
                    }
                }
            };

    private void refreshBoard() {
        if (updateClock()) {
            timeUp();
        }
        practiceBack.setEnabled(puzzleSession.isPractising());
        noteEndgameResult();
        noteWonGame();
        Piece[] pieces = new Piece[64];
        for (int i = 0; i < 64; i++) {
            pieces[i] = game.pieceAt(Square.squareAt(i));
        }
        binding.boardView.setBoard(pieces);
        binding.boardView.setInteractive(isBoardInteractiveNow());
        binding.boardView.setCheckedKingSquare(game.checkedKingSquare());
        updateStatusText();
        updateMoveHistory();
        updateInfoText();
        updatePegasusMismatchText();
        updateTrainingHintHighlight();
        maybeTriggerAnalysis();
        updateNoteText();
        updateHintButtonState();
        updatePuzzleControls();
        updateEndgameControls();
        updateRatingHint();
        showClock();
        saveGame();
    }

    private boolean isBoardInteractiveNow() {
        if (isGameOver()
                || waitingForEngineMove
                || trainingFlow.isBookMoveScheduled()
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
        switch (mode) {
            case ENGINE:
            case MAIA:
            case ENDGAME:
                return game.sideToMove() != engineSide;
            case TRAINING:
                return trainingSession != null
                        && !trainingSession.isComplete()
                        && trainingSession.isHumanTurnNow();
            case PUZZLE:
                return puzzleFlow.isHumanTurn();
            default:
                return true;
        }
    }

    /**
     * The single line under the status: what the player is up against (the training line and how
     * far along it is, or the engine's strength), or - briefly, until the next move - how good the
     * move just played was ({@link #moveQualityNote}). One always-present line instead of three
     * optional ones keeps the board from shifting and the screen from filling up; empty in a
     * human-vs-human game.
     */
    private void updateInfoText() {
        if (binding == null) {
            return;
        }
        TextView info = binding.infoText;
        if (moveQualityNote != null) {
            info.setText(moveQualityNote);
        } else if (mode == GameMode.PUZZLE && puzzleFlow.puzzle() != null) {
            info.setText(puzzleInfoText(puzzleFlow.puzzle()));
        } else if (mode == GameMode.ENDGAME && endgameRun != null) {
            info.setText(endgameName(endgameRun.endgame()));
        } else if (mode == GameMode.TRAINING && trainingSession != null) {
            String name = OpeningNames.drillName(this, trainingSession.shownLine());
            // Moves as chess counts them, not half-moves.
            int ply = Math.min(trainingSession.plyIndex(), trainingSession.totalPlies() - 1);
            int move = ply / 2 + 1;
            int totalMoves = (trainingSession.totalPlies() + 1) / 2;
            // The line's length would tell its variation before the board does.
            info.setText(
                    trainingSession.isLineRevealed()
                            ? getString(
                                    R.string.status_training_progress_format,
                                    name,
                                    move,
                                    totalMoves)
                            : getString(R.string.status_training_progress_open_format, name, move));
        } else if (mode == GameMode.ENGINE) {
            info.setText(
                    withChess960(getString(R.string.status_engine_strength_format, engineElo)));
        } else if (mode == GameMode.MAIA) {
            info.setText(
                    withChess960(
                            getString(R.string.status_maia_strength_format, currentMaiaRating)));
        } else {
            info.setText(withChess960(""));
        }
    }

    /**
     * {@code text} followed by the Chess960 starting position when this game is one (its number if
     * known, e.g. not for an imported game in progress), so the players can tell which position
     * they set up.
     */
    private String withChess960(String text) {
        if (!game.isChess960()) {
            return text;
        }
        int number = game.chess960Number();
        String chess960 =
                number >= 0
                        ? getString(R.string.status_chess960_format, number)
                        : getString(R.string.status_chess960);
        return text.isEmpty() ? chess960 : text + " · " + chess960;
    }

    private void clearMoveQualityNote() {
        moveQualityNote = null;
        updateInfoText();
    }

    /**
     * The one optional line under the buttons: progress while a post-game analysis runs (it lives
     * in the overflow menu, so there is no button label to carry it), otherwise the alternatives
     * from the last hint or, after a practised mistake, how many players find a good move there;
     * otherwise collapsed.
     */
    private void updateNoteText() {
        if (binding == null) {
            return;
        }
        String text;
        MistakeInsight insight = insightToShow();
        boolean analysing = searchFlow.isPostGameAnalysisRunning();
        if (analysing) {
            text =
                    getString(
                                    R.string.action_analyzing_format,
                                    searchFlow.postGamePositionsDone(),
                                    searchFlow.postGamePositionsTotal())
                            + " · "
                            + getString(R.string.analysis_tap_to_cancel);
        } else {
            text = insight != null ? insightText(insight) : hintAlternativesNote;
        }
        // Read out like the line above the board; the progress of an analysis is not.
        binding.noteText.setAccessibilityLiveRegion(
                insight != null
                        ? View.ACCESSIBILITY_LIVE_REGION_POLITE
                        : View.ACCESSIBILITY_LIVE_REGION_NONE);
        binding.noteText.setText(text == null ? "" : text);
        int visibility = text == null ? View.GONE : View.VISIBLE;
        if (binding.noteText.getVisibility() != visibility) {
            binding.noteText.setVisibility(visibility);
            // The note takes room from the move list: its current move stays in sight.
            int offset = currentMoveOffset;
            if (offset >= 0) {
                binding.moveListScroll.post(() -> keepInMoveListView(offset));
            }
        }
        // The only way to stop an analysis: the board, the buttons and the history wait for it.
        binding.noteText.setOnClickListener(analysing ? v -> cancelGameAnalysis() : null);
        binding.noteText.setClickable(analysing);
        updateUndoRedoButtons();
    }

    /**
     * Starts "Analyze game". While it runs the board takes no move and Undo, Redo and the history
     * wait, since each of them would change the game under the analysis; the note under the buttons
     * shows the progress and cancels it on a tap.
     */
    private void startGameAnalysis() {
        searchFlow.startPostGameAnalysis(gradedSides());
        askMaiaAboutTheGame();
        refreshBoard();
    }

    /**
     * Puts Maia's answer into the analysis report while it is open: the analysis does not wait for
     * Maia, should Stockfish be done first. Null while no report is open.
     */
    private Runnable reportUpdate;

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
     * the report's word on which mistakes were avoidable. That takes far less time than the
     * analysis; should it take longer or fail, the report is simply without it.
     */
    private void askMaiaAboutTheGame() {
        humanMoves = null;
        stopAskingMaia();
        if (!searchFlow.isPostGameAnalysisRunning() || game.isChess960()) {
            return; // in Chess960 its estimates were never checked against real games
        }
        List<String> uciMoves = List.of(game.toFullUciMoveList().split(" "));
        int rating = mode == GameMode.MAIA ? currentMaiaRating : ASSUMED_RATING;
        MaiaEngine asked = new MaiaEngine(new Handler(Looper.getMainLooper())::post);
        humanMovesEngine = asked;
        asked.setElo(rating);
        startMaia(asked);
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

    /** Whose moves the analysis grades: the player's against an engine, both with two players. */
    private java.util.Set<Side> gradedSides() {
        return isPairedEngineMode()
                ? java.util.Set.of(engineSide.flip())
                : java.util.Set.of(Side.WHITE, Side.BLACK);
    }

    /** A tap on the analysis progress: stops it and lets the game go on where it stands. */
    private void cancelGameAnalysis() {
        if (!searchFlow.isPostGameAnalysisRunning()) {
            return;
        }
        searchFlow.abandonPendingSearches();
        refreshBoard();
        maybeTriggerEngineMove();
    }

    /** Undo and Redo look disabled whenever a press would do nothing. */
    private void updateUndoRedoButtons() {
        boolean blocked =
                mode == GameMode.PUZZLE
                        || waitingForEngineMove
                        || searchFlow.isPostGameAnalysisRunning();
        boolean canUndo;
        boolean canRedo;
        if (mode == GameMode.TRAINING) {
            canUndo = trainingSession != null && game.moveCount() > 0;
            canRedo =
                    trainingSession != null
                            && !trainingSession.isComplete()
                            && !trainingFlow.isBookMovePending();
        } else {
            canUndo = game.moveCount() > 0;
            canRedo = game.canRedo();
        }
        binding.undoButton.setEnabled(!blocked && canUndo);
        binding.redoButton.setEnabled(!blocked && canRedo);
    }

    /**
     * On-screen equivalent of the physical board's LED guidance: highlights the trainee's own next
     * expected move, so playing without a Pegasus board (or the "quiz" mode with hints off) stays
     * consistent either way.
     */
    private void updateTrainingHintHighlight() {
        if (mode == GameMode.PUZZLE) {
            // Only the piece to move, not where it goes; no engine alternatives from a game before.
            binding.boardView.setTrainingHint(
                    puzzleFlow.isHumanTurn() ? puzzleHintSquare : null, null);
            hintAlternativesNote = null;
            return;
        }
        if (mode != GameMode.TRAINING
                || trainingSession == null
                || trainingSession.isComplete()
                || !trainingSession.isHumanTurnNow()
                || !trainingSession.hintsEnabled()) {
            binding.boardView.setTrainingHint(null, null);
            hintAlternativesNote = null;
            updateNoteText();
            return;
        }
        String uci = trainingSession.currentExpectedUci();
        Square from = UciMoves.from(uci);
        Square to = UciMoves.to(uci);
        binding.boardView.setTrainingHint(from, to);
    }

    private void updateMoveHistory() {
        updateMoveHistory(true);
    }

    /**
     * Shows the moves again; with {@code follow} false (a new score beside a move) the list stays
     * where the player scrolled it.
     */
    private void updateMoveHistory(boolean follow) {
        // The training line has its own guided navigation (retreat()/advance() paired with
        // undo/redo) - letting the trainee freely jump around the line would cut across the
        // "prove you know the move" hinting, so its moves are not clickable (and it only ever
        // shows what's actually been played, not a redoable future).
        //
        // Otherwise toFullSan(), not toSan(): after stepping back via undo/jumpToPly, the moves
        // ahead are still redoable and must stay visible and clickable, or the user could never
        // navigate back and forth in the history - only playing a genuinely new move should
        // drop them.
        boolean drill = isDrillMode();
        moveNotes.follow(game.startFen(), game.toFullUciMoveList());
        int currentOffset = showMoveTable(drill ? game.toSan() : game.toFullSan(), !drill);
        currentMoveOffset = currentOffset;
        if (!follow) {
            return;
        }
        boolean toEnd = scrollMoveHistoryToEnd;
        scrollMoveHistoryToEnd = false;
        // Posted, not called directly: the TextView hasn't been laid out with its new (possibly
        // taller) content yet, so scrolling now would go by the previous, shorter text.
        binding.moveListScroll.post(
                () -> {
                    // A game taken up again on an earlier position shows that one, not its end.
                    if (toEnd && !game.canRedo()) {
                        binding.moveListScroll.fullScroll(View.FOCUS_DOWN);
                    } else if (currentOffset >= 0) {
                        keepInMoveListView(currentOffset);
                    }
                });
    }

    /**
     * Scrolls the move list just far enough that the line holding the character at {@code offset}
     * is inside the visible part - after undo/redo the current move would otherwise wander out of
     * sight in a long game. Does nothing while the line is visible, so tapping a move never makes
     * the list jump.
     */
    private void keepInMoveListView(int offset) {
        Layout layout = binding.moveListText.getLayout();
        if (layout == null || offset > layout.getText().length()) {
            return;
        }
        int line = layout.getLineForOffset(offset);
        int textTop = binding.moveListText.getTop() + binding.moveListText.getTotalPaddingTop();
        // A little more than the line itself: the background of the current move reaches beyond.
        int slack = Math.round(4 * getResources().getDisplayMetrics().density);
        int lineTop = Math.max(0, textTop + layout.getLineTop(line) - slack);
        int lineBottom = textTop + layout.getLineBottom(line) + slack;
        int viewTop = binding.moveListScroll.getScrollY();
        int viewHeight = binding.moveListScroll.getHeight();
        if (lineTop < viewTop) {
            binding.moveListScroll.smoothScrollTo(0, lineTop);
        } else if (lineBottom > viewTop + viewHeight) {
            binding.moveListScroll.smoothScrollTo(0, lineBottom - viewHeight);
        }
    }

    /**
     * Set by {@link #applyUciToGame}/{@link #applyHumanMove} (a genuinely new move was just played
     * - by a human tap, the engine, the physical board, or training auto-play) and by {@link
     * #finishPgnImport} (a whole new game was just loaded), consumed by the next {@link
     * #updateMoveHistory()} call to scroll the move list down to it. Deliberately not set by
     * undo/redo/{@link #jumpToPly} - those are the user explicitly choosing to look at a specific
     * point in the history, which auto-scrolling away from would defeat the purpose of; there the
     * list only moves as far as needed to keep the current move in view.
     */
    private boolean scrollMoveHistoryToEnd;

    /** Where the current move stands in the move list's text, -1 if nowhere; see showMoveTable. */
    private int currentMoveOffset = -1;

    /**
     * Shows numbered movetext ({@link ChessGame#toSan()} or {@link ChessGame#toFullSan()}, e.g. "1.
     * e4 e5 2. Nf3") as a table in the move list: one line per move number, White's and Black's
     * move in two columns set by tab stops (see {@link MoveTable}). With {@code clickable}, every
     * move is a {@link ClickableSpan} that jumps the game to the position right after it via {@link
     * #jumpToPly}. The move that led to the position currently on the board - however reached (a
     * played move, {@link #undo()}/{@link #redo()}, or a previous history tap) - is bold on a
     * coloured background, so the list always shows where you currently are.
     *
     * @return the text offset of the current move, -1 if there is none
     */
    private int showMoveTable(String san, boolean clickable) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        int currentPly = game.moveCount();
        int currentOffset = -1;
        float density = getResources().getDisplayMetrics().density;
        List<MoveTable.Row> rows = MoveTable.rows(san);
        // Beside the moves of a game (not of a training line or a puzzle): the grades of an
        // analysis behind the moves, and the engine's score of each row in a third column.
        List<MoveTable.Row> shown = new ArrayList<>();
        List<String> scores = new ArrayList<>();
        for (MoveTable.Row row : rows) {
            String white = row.white() == null ? null : localSan(row.white());
            String black = row.black() == null ? null : localSan(row.black());
            if (clickable) {
                white = white == null ? null : white + moveNotes.symbol(row.whitePly());
                black = black == null ? null : black + moveNotes.symbol(row.blackPly());
            }
            shown.add(
                    new MoveTable.Row(row.number(), white, black, row.whitePly(), row.blackPly()));
            scores.add(
                    clickable ? localScore(moveNotes.rowText(row.whitePly(), row.blackPly())) : "");
        }
        int[] columns = shown.isEmpty() ? new int[3] : moveColumns(shown, scores, density);
        List<Integer> blackCells = new ArrayList<>();
        for (int index = 0; index < shown.size(); index++) {
            MoveTable.Row row = shown.get(index);
            if (text.length() > 0) {
                text.append('\n');
            }
            int numberStart = text.length();
            text.append(String.valueOf(row.number())).append('.');
            text.setSpan(
                    new ForegroundColorSpan(getColor(R.color.move_number)),
                    numberStart,
                    text.length(),
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            // A game Black opens has no White move in its first row.
            String[] sans = {row.white() == null ? "\u2026" : row.white(), row.black()};
            int[] plies = {row.whitePly(), row.blackPly()};
            blackCells.add(-1);
            for (int side = 0; side < 2; side++) {
                if (sans[side] == null) {
                    continue;
                }
                int cellStart = text.length();
                if (side == 1) {
                    blackCells.set(index, cellStart + 1);
                }
                text.append('\t');
                int start = text.length();
                text.append(sans[side]);
                // Read out as words ("knight takes e5, check"), not letter by letter.
                text.setSpan(
                        new android.text.style.TtsSpan.TextBuilder(spokenSan(sans[side])).build(),
                        start,
                        text.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                int ply = plies[side];
                if (ply == 0) {
                    continue;
                }
                boolean isCurrent = ply == currentPly;
                if (clickable) {
                    // The way in for the screen reader; a finger's tap is taken by the row (see
                    // takeTapsOnMoveTable).
                    text.setSpan(
                            new ClickableSpan() {
                                @Override
                                public void onClick(View widget) {
                                    jumpToPly(ply);
                                }

                                @Override
                                public void updateDrawState(TextPaint ds) {
                                    ds.setUnderlineText(false);
                                }
                            },
                            cellStart,
                            text.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                MoveQuality grade = clickable ? moveNotes.grade(ply) : null;
                if (isCurrent) {
                    currentOffset = start;
                    text.setSpan(
                            new CurrentMoveSpan(
                                    getColor(R.color.move_current_background),
                                    getColor(R.color.move_current_text),
                                    density),
                            start,
                            text.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else if (grade != null) {
                    text.setSpan(
                            new ForegroundColorSpan(getColor(moveQualityColorRes(grade))),
                            start,
                            text.length(),
                            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            if (columns[2] > 0 && !scores.get(index).isEmpty()) {
                // A row without Black's move passes Black's column on the way.
                int scoreStart = text.length();
                text.append(row.black() == null ? "\t\t" : "\t");
                int scoreTextStart = text.length();
                text.append(scores.get(index));
                text.setSpan(
                        new android.text.style.TtsSpan.TextBuilder(
                                        getString(R.string.spoken_score_format, scores.get(index)))
                                .build(),
                        scoreTextStart,
                        text.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(
                        new ForegroundColorSpan(getColor(R.color.move_number)),
                        scoreStart,
                        text.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        if (text.length() > 0) {
            // Paragraph spans over the whole text: the columns of the moves and of the scores.
            for (int column : columns) {
                if (column > 0) {
                    text.setSpan(
                            new TabStopSpan.Standard(column),
                            0,
                            text.length(),
                            Spannable.SPAN_INCLUSIVE_INCLUSIVE);
                }
            }
        }
        binding.moveListText.setText(text);
        tappableMoveRows = clickable ? rows : List.of();
        blackCellOffsets = blackCells;
        return currentOffset;
    }

    /**
     * {@code san} with the piece letters of the language ("Sf3" in German); the PGN keeps the
     * English ones every program reads.
     */
    private String localSan(String san) {
        String local = getString(R.string.piece_letters);
        if (san.isEmpty() || local.length() != 5) {
            return san;
        }
        char[] chars = san.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            if (i == 0 || chars[i - 1] == '=') {
                int piece = "KQRBN".indexOf(chars[i]);
                if (piece >= 0) {
                    chars[i] = local.charAt(piece);
                }
            }
        }
        return new String(chars);
    }

    /** How a screen reader says a move of the list (in the language's piece letters). */
    private String spokenSan(String shown) {
        String san = shown.replaceAll("[?!]+$", "");
        StringBuilder spoken = new StringBuilder();
        String suffix = "";
        if (san.endsWith("#")) {
            suffix = ", " + getString(R.string.spoken_mate);
            san = san.substring(0, san.length() - 1);
        } else if (san.endsWith("+")) {
            suffix = ", " + getString(R.string.spoken_check);
            san = san.substring(0, san.length() - 1);
        }
        if (san.startsWith("O-O-O")) {
            spoken.append(getString(R.string.spoken_castles_long));
        } else if (san.startsWith("O-O")) {
            spoken.append(getString(R.string.spoken_castles_short));
        } else {
            String letters = getString(R.string.piece_letters);
            int[] names = {
                R.string.spoken_king,
                R.string.spoken_queen,
                R.string.spoken_rook,
                R.string.spoken_bishop,
                R.string.spoken_knight
            };
            for (int i = 0; i < san.length(); i++) {
                char c = san.charAt(i);
                int piece = letters.indexOf(c);
                if (piece >= 0 && (i == 0 || san.charAt(i - 1) == '=')) {
                    spoken.append(getString(names[piece])).append(' ');
                } else if (c == 'x') {
                    spoken.append(' ').append(getString(R.string.spoken_takes)).append(' ');
                } else if (c == '=') {
                    spoken.append(' ').append(getString(R.string.spoken_promotes)).append(' ');
                } else {
                    spoken.append(c);
                }
            }
        }
        return spoken.toString().replaceAll("\\s+", " ").trim() + suffix;
    }

    /** The rows of the table as shown, for {@link #moveAt}; empty where a tap does nothing. */
    private List<MoveTable.Row> tappableMoveRows = List.of();

    /** Per row of the table, where Black's move starts in the text; -1 for a row without one. */
    private List<Integer> blackCellOffsets = List.of();

    /**
     * Where Black's half of the table as shown begins for a tap, in pixels from the text's left
     * edge: halfway between the end of White's widest move and the start of Black's column.
     */
    private int blackTapsFrom;

    /**
     * A tap anywhere in a row of the move table counts for a move of that row, not only one on its
     * few letters: left of Black's column for White's move, from there on for Black's. A finger is
     * wider than "e4", and a tap that just misses the text should not be lost or land on the
     * neighbouring move. The moves keep their ClickableSpans for the screen reader.
     */
    @SuppressWarnings("ClickableViewAccessibility") // the spans are the accessible way in
    private void takeTapsOnMoveTable() {
        GestureDetector taps =
                new GestureDetector(
                        this,
                        new GestureDetector.SimpleOnGestureListener() {
                            @Override
                            public boolean onDown(MotionEvent event) {
                                return true;
                            }

                            @Override
                            public boolean onSingleTapUp(MotionEvent event) {
                                if (isTouchExplorationOn()) {
                                    // A screen reader's double tap arrives at the middle of the
                                    // list; its way in are the moves' own links.
                                    return false;
                                }
                                int ply = moveAt(event.getX(), event.getY());
                                if (ply > 0) {
                                    jumpToPly(ply);
                                }
                                return true;
                            }
                        });
        binding.moveListText.setOnTouchListener(
                (view, event) -> !isTouchExplorationOn() && taps.onTouchEvent(event));
        // Rows a finger can tell apart: the text's own height and 12dp of air. (The line spacing
        // of the layout file has no say, the text appearance brings a line height of its own.)
        TextPaint paint = binding.moveListText.getPaint();
        float density = getResources().getDisplayMetrics().density;
        androidx.core.widget.TextViewCompat.setLineHeight(
                binding.moveListText, Math.round(paint.getFontSpacing() + 12 * density));
    }

    /**
     * The move a tap at this point of the move table means, as its 1-based position in the game; 0
     * if there is none.
     */
    private int moveAt(float x, float y) {
        Layout layout = binding.moveListText.getLayout();
        if (layout == null || tappableMoveRows.isEmpty()) {
            return 0;
        }
        int textY = Math.round(y) - binding.moveListText.getTotalPaddingTop();
        if (textY < 0 || textY > layout.getHeight()) {
            return 0; // the empty space around the table
        }
        int line = layout.getLineForVertical(textY);
        // One paragraph per row; a row that wraps (a very large font) has more than one line.
        CharSequence text = layout.getText();
        int row = 0;
        for (int i = layout.getLineStart(line) - 1; i >= 0; i--) {
            if (text.charAt(i) == '\n') {
                row++;
            }
        }
        if (row >= tappableMoveRows.size()) {
            return 0;
        }
        MoveTable.Row moves = tappableMoveRows.get(row);
        int blackCell = row < blackCellOffsets.size() ? blackCellOffsets.get(row) : -1;
        int blackLine = blackCell >= 0 ? layout.getLineForOffset(blackCell) : -1;
        boolean black;
        if (blackCell >= 0 && blackLine != firstLineOfParagraph(layout, line)) {
            // The row wraps (a very large font): Black's move stands on a line of its own.
            black = line >= blackLine;
        } else {
            black = x - binding.moveListText.getTotalPaddingLeft() >= blackTapsFrom;
        }
        int ply = black ? moves.blackPly() : moves.whitePly();
        // A row with one move only: the tap is for that one.
        return ply > 0 ? ply : black ? moves.whitePly() : moves.blackPly();
    }

    private static int firstLineOfParagraph(Layout layout, int line) {
        CharSequence text = layout.getText();
        while (line > 0 && text.charAt(layout.getLineStart(line) - 1) != '\n') {
            line--;
        }
        return line;
    }

    private boolean isTouchExplorationOn() {
        android.view.accessibility.AccessibilityManager manager =
                getSystemService(android.view.accessibility.AccessibilityManager.class);
        return manager != null && manager.isTouchExplorationEnabled();
    }

    /**
     * Where the columns of White's and Black's moves start, in pixels: at their usual places, but
     * further right where the text needs it - a large system font, move numbers of three digits -
     * so that a number never runs into White's column nor a move of White's into Black's. Black's
     * column in turn gives way to the left as far as White's moves allow if its widest move would
     * not fit the line otherwise.
     */
    private int[] moveColumns(List<MoveTable.Row> rows, List<String> scores, float density) {
        TextPaint paint = binding.moveListText.getPaint();
        float gap = 16 * density;
        float number = paint.measureText(rows.get(rows.size() - 1).number() + ".");
        float widestWhite = paint.measureText("\u2026");
        float widestBlack = 0;
        for (MoveTable.Row row : rows) {
            if (row.white() != null) {
                widestWhite = Math.max(widestWhite, paint.measureText(row.white()));
            }
            if (row.black() != null) {
                widestBlack = Math.max(widestBlack, paint.measureText(row.black()));
            }
        }
        float white = Math.max(MOVE_COLUMN_WHITE_DP * density, number + gap);
        float blackAtLeast = white + widestWhite + gap;
        float black = Math.max(MOVE_COLUMN_BLACK_DP * density, blackAtLeast);
        int width = binding.moveListText.getWidth();
        if (width > 0) {
            // The background of the current move reaches 6dp beyond its text.
            black = Math.max(blackAtLeast, Math.min(black, width - widestBlack - 6 * density));
        } else if (!moveTableAwaitsWidth) {
            // Not laid out yet (first display, a turned screen): once more when the width is known.
            moveTableAwaitsWidth = true;
            binding.moveListText.post(
                    () -> {
                        moveTableAwaitsWidth = false;
                        if (binding.moveListText.getWidth() > 0) {
                            updateMoveHistory();
                        }
                    });
        }
        blackTapsFrom = Math.round((white + widestWhite + black) / 2);
        // The scores stand at the right edge, if the moves leave them the room.
        float widestScore = 0;
        for (String score : scores) {
            widestScore = Math.max(widestScore, paint.measureText(score));
        }
        float score = width - widestScore - 2 * density;
        boolean room = widestScore > 0 && width > 0 && score >= black + widestBlack + gap;
        return new int[] {Math.round(white), Math.round(black), room ? Math.round(score) : 0};
    }

    /** The scores and grades shown beside the moves of the game. */
    private final MoveNotes moveNotes = new MoveNotes();

    private static int moveQualityColorRes(MoveQuality quality) {
        return switch (quality) {
            case INACCURACY -> R.color.move_inaccuracy;
            case MISTAKE -> R.color.move_mistake;
            case BLUNDER -> R.color.move_blunder;
        };
    }

    /** See {@link #moveColumns}: the table is shown once more as soon as its width is known. */
    private boolean moveTableAwaitsWidth;

    /**
     * Draws the move of the position on the board in bold on a filled, rounded background. The
     * background reaches a little beyond the text on both sides without taking any room, so the
     * move stays in line with the others of its column.
     */
    private static final class CurrentMoveSpan extends ReplacementSpan {
        private final int backgroundColor;
        private final int textColor;
        private final float density;
        private final RectF background = new RectF();

        CurrentMoveSpan(int backgroundColor, int textColor, float density) {
            this.backgroundColor = backgroundColor;
            this.textColor = textColor;
            this.density = density;
        }

        @Override
        public int getSize(
                Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) {
                paint.getFontMetricsInt(fm);
            }
            return (int) Math.ceil(bold(paint).measureText(text, start, end));
        }

        @Override
        public void draw(
                Canvas canvas,
                CharSequence text,
                int start,
                int end,
                float x,
                int top,
                int y,
                int bottom,
                Paint paint) {
            Paint bold = bold(paint);
            float width = bold.measureText(text, start, end);
            Paint.FontMetrics metrics = bold.getFontMetrics();
            background.set(
                    x - 6 * density,
                    y + metrics.ascent - density,
                    x + width + 6 * density,
                    y + metrics.descent + density);
            bold.setColor(backgroundColor);
            canvas.drawRoundRect(background, 6 * density, 6 * density, bold);
            bold.setColor(textColor);
            canvas.drawText(text, start, end, x, y, bold);
        }

        private static Paint bold(Paint paint) {
            Paint bold = new Paint(paint);
            bold.setFakeBoldText(true);
            return bold;
        }
    }

    /** Where the columns of White's and Black's moves start at least, see {@link #moveColumns}. */
    private static final int MOVE_COLUMN_WHITE_DP = 48;

    private static final int MOVE_COLUMN_BLACK_DP = 192;

    /**
     * Jumps the game to the position right after ply {@code targetPly} (1-based, matching a move's
     * position in {@link ChessGame#toUciMoveList()}) - like clicking a move in the history. Reuses
     * {@link ChessGame#jumpToPly}'s own undo/redo stacks for a single refresh/Pegasus-resync
     * instead of the several an equivalent run of {@link #undo()}/{@link #redo()} clicks would
     * trigger, and highlights the landed-on move like any other applied move. Only reachable
     * outside TRAINING mode - see {@link #updateMoveHistory()}.
     *
     * <p>Always exactly that position, against Stockfish or Maia too: on a position with the
     * opponent to move the board only shows it. Its reply is already part of the line - the next
     * entry of the history, or redo, leads on - and no new one is searched ({@link
     * #isEngineDueToMove}). Only at the end of the line, where no reply is known yet, the opponent
     * moves.
     */
    private void jumpToPly(int targetPly) {
        if (waitingForEngineMove || searchFlow.isPostGameAnalysisRunning()) {
            return;
        }
        searchFlow.abandonPendingSearches();
        game.jumpToPly(targetPly);
        showLastMoveOfGame();
        refreshBoard();
        syncPegasusPosition();
        maybeTriggerEngineMove();
    }

    /**
     * Whether Stockfish or Maia has to find a move now: its turn, and no reply of its own known for
     * this position. While the player looks at an earlier position of the game ({@link
     * #jumpToPly}), the reply played then is still there to be redone, and the opponent stays
     * quiet.
     */
    private boolean isEngineDueToMove() {
        return isPairedEngineMode()
                && !isGameOver()
                && game.sideToMove() == engineSide
                && !game.canRedo();
    }

    private void updateStatusText() {
        TextView status = binding.statusText;
        if (mode == GameMode.PUZZLE && puzzleFlow.isActive()) {
            status.setText(puzzleStatusText());
        } else if (mode == GameMode.ENDGAME && endgameRun != null) {
            // Without its opponent an open endgame cannot go on: say so, as in a game.
            status.setText(
                    engineFailed && !isGameOver()
                            ? getString(R.string.status_engine_unavailable_retry)
                            : endgameStatusText());
        } else if (engineFailed
                && mode == GameMode.ENGINE
                && !isGameOver()
                && game.sideToMove() == engineSide) {
            // Stockfish's own turn: the player cannot move, so only Undo or New Game helps.
            status.setText(R.string.status_engine_unavailable_retry);
        } else if (engineFailed && !isDrillMode() && mode != GameMode.PUZZLE) {
            // Without Stockfish a game goes on (against Stockfish only once it is back), and a
            // finished one stays, but evaluation, Hint and Analyze Game are gone: say why, and
            // that the next move or Undo tries again - not only New Game.
            status.setText(
                    getString(
                            R.string.status_with_note_format,
                            plainStatusText(),
                            getString(R.string.status_engine_unavailable_extras)));
        } else {
            status.setText(plainStatusText());
        }
    }

    /** The status line from the game itself: its end, whose move it is, who is thinking. */
    private String plainStatusText() {
        if (maiaFailed && mode == GameMode.MAIA && !isGameOver()) {
            return getString(R.string.status_maia_unavailable_retry);
        } else if (game.isCheckmate()) {
            boolean whiteWon = game.sideToMove() == Side.BLACK;
            return getString(
                    whiteWon ? R.string.status_checkmate_white : R.string.status_checkmate_black);
        } else if (game.isStalemate()) {
            return getString(R.string.status_stalemate);
        } else if (game.isDraw()) {
            return getString(drawText(game.drawReason()));
        } else if (lostOnTime()) {
            return timeUpText();
        } else if (waitingForEngineMove) {
            return getString(
                    mode == GameMode.MAIA
                            ? R.string.status_maia_thinking
                            : R.string.status_engine_thinking);
        } else if (trainingFlow.isWrongMoveShown()) {
            return getString(R.string.status_training_wrong_move);
        } else if (trainingFlow.isBookMoveScheduled()) {
            return getString(R.string.status_training_auto_move);
        }
        int turn =
                game.isCheck()
                        ? R.string.status_check
                        : game.sideToMove() == Side.WHITE
                                ? R.string.status_white_to_move
                                : R.string.status_black_to_move;
        // A move made at an earlier position drops the moves that followed: say where it is.
        return isEarlierPositionShown()
                ? getString(R.string.status_earlier_position, getString(turn))
                : getString(turn);
    }

    /**
     * Puts the choices of {@code group} under each other as soon as one of them does not get the
     * width of its label side by side: a long word ("Moeilijker", "Più difficile"), a large font or
     * a narrow column of a landscape dialog.
     */
    private static void stackWhenCramped(android.widget.RadioGroup group) {
        group.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if (group.getOrientation() != android.widget.LinearLayout.HORIZONTAL
                            || group.getWidth() == 0) {
                        return;
                    }
                    int unspecified =
                            android.view.View.MeasureSpec.makeMeasureSpec(
                                    0, android.view.View.MeasureSpec.UNSPECIFIED);
                    int needed = group.getPaddingLeft() + group.getPaddingRight();
                    for (int i = 0; i < group.getChildCount(); i++) {
                        android.view.View child = group.getChildAt(i);
                        if (child.getVisibility() == android.view.View.GONE) {
                            continue;
                        }
                        child.measure(unspecified, unspecified);
                        android.view.ViewGroup.MarginLayoutParams params =
                                (android.view.ViewGroup.MarginLayoutParams) child.getLayoutParams();
                        needed += child.getMeasuredWidth() + params.leftMargin + params.rightMargin;
                    }
                    // Measuring again here changes no bounds: the next layout pass measures the
                    // children anew in any case.
                    if (needed > group.getWidth()) {
                        group.post(
                                () -> group.setOrientation(android.widget.LinearLayout.VERTICAL));
                    }
                });
    }

    private int drawText(ChessGame.DrawReason reason) {
        if (reason == null) {
            return R.string.status_draw;
        }
        return switch (reason) {
            case STALEMATE -> R.string.status_stalemate;
            case REPETITION -> R.string.status_draw_repetition;
            case FIFTY_MOVES -> R.string.status_draw_fifty_moves;
            case INSUFFICIENT_MATERIAL -> R.string.status_draw_material;
        };
    }

    /**
     * Whether the board shows an earlier position of the game, with the moves that followed still
     * in the list: after a click on a move or after Undo. Not in the training line, which leads
     * through its moves itself.
     */
    private boolean isEarlierPositionShown() {
        return game.canRedo() && !isDrillMode();
    }

    private void undo() {
        if (waitingForEngineMove
                || mode == GameMode.PUZZLE
                || searchFlow.isPostGameAnalysisRunning()) {
            return;
        }
        retryStockfishForPlayer();
        if (mode == GameMode.TRAINING) {
            undoTrainingMove();
            return;
        }
        searchFlow.abandonPendingSearches();
        game.undoLastMove(autoMoveSide());
        showLastMoveOfGame();
        refreshBoard();
        syncPegasusPosition();
    }

    /**
     * Mirrors {@link #undo()}: reapplies the move(s) undo most recently moved to the redo stack,
     * landing back on the human's own turn in a paired-engine mode ({@link #isPairedEngineMode})
     * the same way undo does (redo the human's move, then immediately redo the opponent's reply
     * too, rather than leaving it to move on its own). No-op if there is nothing to redo.
     */
    private void redo() {
        if (waitingForEngineMove
                || mode == GameMode.PUZZLE
                || searchFlow.isPostGameAnalysisRunning()) {
            return;
        }
        if (mode == GameMode.TRAINING) {
            redoTrainingMove();
            return;
        }
        if (!game.canRedo()) {
            // Nothing to redo: the searches in flight (a hint, the evaluation) go on.
            return;
        }
        searchFlow.abandonPendingSearches();
        if (!game.redoMove(autoMoveSide())) {
            refreshBoard();
            return;
        }
        showLastMoveOfGame();
        refreshBoard();
        syncPegasusPosition();
        // The end of the line with the opponent to move - its search was dropped when the player
        // stepped back - is where it has to move again, as in jumpToPly.
        maybeTriggerEngineMove();
    }

    /**
     * Steps the training line back to the trainee's own previous move so they can retry it -
     * mirroring ENGINE-mode undo, which likewise always lands back on the human's turn rather than
     * the opponent's. Rolls back an unconfirmed optimistic book-move apply first (see {@link
     * TrainingFlow#undo()}) so {@link #game} and {@link #trainingSession} never disagree, then
     * resyncs the physical board - any active guide is cancelled there too, and mismatch LEDs light
     * up until the pieces are moved back; once they match, the existing {@link #onBoardMismatch}
     * handler re-issues the hint for the retried move on its own.
     */
    private void undoTrainingMove() {
        trainingFlow.undo();
    }

    /**
     * Mirrors {@link #undoTrainingMove()}: replays the trainee's next expected move (which is
     * exactly the move undo last retreated past, since {@link TrainingSession} tracks a fixed,
     * known {@link OpeningLine} rather than free-form history - no separate redo stack is needed
     * here), then immediately replays the book/engine's reply too if that's what {@code
     * undoTrainingMove} would have retreated past as a pair, landing back on the human's turn the
     * same way undo does. No-op if there is nothing to redo (training not started, an optimistic
     * book move is still pending, or the line is already complete).
     */
    private void redoTrainingMove() {
        trainingFlow.redo();
    }

    /**
     * Keeps the Pegasus bridge's own position tracking current whenever the game state changes
     * without it observing the move itself (tap-to-move, undo) — see {@link
     * PegasusGameBridge#syncBoardToPosition} for why this is needed: without it, the bridge only
     * desyncs visibly on the next reconnect instead of immediately, which is confusing while the
     * board is live-connected.
     */
    private void syncPegasusPosition() {
        if (mode != GameMode.PUZZLE && board.getConnectionState() == ConnectionState.CONNECTED) {
            board.syncBoardToPosition(game.toFen());
        }
    }

    // ---- PGN import/export ---------------------------------------------------

    private void exportGamePgn() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, gamePgn());
        intent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name) + " – PGN");
        startActivity(Intent.createChooser(intent, getString(R.string.action_export_pgn)));
    }

    /** Writes the game's PGN into the file the player just created, off the UI thread. */
    private void onPgnSaveTargetChosen(Uri uri) {
        if (uri == null) {
            return;
        }
        String pgn = gamePgn();
        new Thread(
                        () -> {
                            boolean saved;
                            try (java.io.OutputStream out =
                                    getContentResolver().openOutputStream(uri, "wt")) {
                                if (out == null) {
                                    throw new IOException("openOutputStream returned null");
                                }
                                out.write(pgn.getBytes(StandardCharsets.UTF_8));
                                saved = true;
                            } catch (IOException | RuntimeException e) {
                                Log.w(TAG, "Could not save the PGN", e);
                                saved = false;
                            }
                            boolean done = saved;
                            runOnUiThread(
                                    () -> {
                                        if (!destroyed) {
                                            Toast.makeText(
                                                            this,
                                                            done
                                                                    ? R.string.pgn_saved
                                                                    : R.string.pgn_save_failed,
                                                            Toast.LENGTH_SHORT)
                                                    .show();
                                        }
                                    });
                        },
                        "pgn-save")
                .start();
    }

    /**
     * Test builds only: writes what is needed to find a board problem from afar into the file the
     * tester just created - the device and app, this app's own log, and the newest recording of the
     * traffic with the board (flushed by ending it; a new one starts right after). Nothing leaves
     * the device unless the tester sends the file.
     */
    private void onBoardLogTargetChosen(Uri uri) {
        if (uri == null) {
            return;
        }
        board.stopRecording();
        File dir = new File(getExternalFilesDir(null), "pegasus-sessions");
        File[] sessions = dir.listFiles((d, name) -> name.endsWith(".ndjson"));
        File newest = null;
        if (sessions != null) {
            for (File f : sessions) {
                if (newest == null || f.lastModified() > newest.lastModified()) {
                    newest = f;
                }
            }
        }
        maybeStartPegasusRecording();
        StringBuilder header = new StringBuilder();
        try {
            header.append(getPackageName())
                    .append(' ')
                    .append(getPackageManager().getPackageInfo(getPackageName(), 0).versionName)
                    .append('\n');
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            header.append(getPackageName()).append('\n');
        }
        header.append("Android ")
                .append(android.os.Build.VERSION.RELEASE)
                .append(" (API ")
                .append(android.os.Build.VERSION.SDK_INT)
                .append(")\nboard: ")
                .append(boardType)
                .append(' ')
                .append(board.getConnectionState())
                .append("\nUSB:\n")
                .append(AndroidDgtUsbTransport.describeAttachedDevices(this))
                .append("paired Bluetooth devices:\n")
                .append(AndroidDgtBluetoothTransport.describePairedDevices(this));
        File traffic = newest;
        new Thread(
                        () -> {
                            boolean saved;
                            try (java.io.OutputStream out =
                                    getContentResolver().openOutputStream(uri, "wt")) {
                                if (out == null) {
                                    throw new IOException("openOutputStream returned null");
                                }
                                out.write(header.toString().getBytes(StandardCharsets.UTF_8));
                                out.write("\n== log ==\n".getBytes(StandardCharsets.UTF_8));
                                Process logcat =
                                        new ProcessBuilder(
                                                        "logcat",
                                                        "-d",
                                                        "-v",
                                                        "time",
                                                        "--pid=" + android.os.Process.myPid())
                                                .redirectErrorStream(true)
                                                .start();
                                try (java.io.InputStream in = logcat.getInputStream()) {
                                    byte[] buffer = new byte[8192];
                                    int n;
                                    while ((n = in.read(buffer)) > 0) {
                                        out.write(buffer, 0, n);
                                    }
                                }
                                out.write(
                                        "\n== board traffic ==\n".getBytes(StandardCharsets.UTF_8));
                                if (traffic != null) {
                                    java.nio.file.Files.copy(traffic.toPath(), out);
                                }
                                saved = true;
                            } catch (IOException | RuntimeException e) {
                                Log.w(TAG, "Could not save the board log", e);
                                saved = false;
                            }
                            boolean done = saved;
                            runOnUiThread(
                                    () -> {
                                        if (!destroyed) {
                                            Toast.makeText(
                                                            this,
                                                            done
                                                                    ? R.string.board_log_saved
                                                                    : R.string.board_log_failed,
                                                            Toast.LENGTH_SHORT)
                                                    .show();
                                        }
                                    });
                        },
                        "board-log")
                .start();
    }

    /**
     * Runs {@code replace} at once, or - while a game is going on that would be lost - once the
     * player confirmed it.
     */
    private void confirmReplacingGame(Runnable replace) {
        // Also a game stepped back to an earlier position: its moves ahead would be lost too.
        boolean inProgress =
                !isDrillMode() && game.totalPlyCount() > 0 && (game.canRedo() || !isGameOver());
        if (!inProgress) {
            replace.run();
            return;
        }
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_replace_game_title)
                        .setMessage(R.string.dialog_replace_game_message)
                        .setPositiveButton(R.string.action_replace, (d, w) -> replace.run())
                        .setNegativeButton(R.string.action_cancel, null)
                        .show();
    }

    /** The game as PGN, with the players named as far as known. */
    private String gamePgn() {
        // Names every program reads: the engines by name, a player as unknown ("?"), as the PGN
        // standard has it. An imported game keeps the names it came with.
        String white = "?";
        String black = "?";
        if (isPairedEngineMode()) {
            String opponentName =
                    mode == GameMode.ENGINE
                            ? "Stockfish (Elo " + engineElo + ")"
                            : "Maia " + currentMaiaRating;
            if (engineSide == Side.WHITE) {
                white = opponentName;
            } else {
                black = opponentName;
            }
        }
        // The whole game, also while an earlier position of it is on the board.
        if (hasClock()) {
            return game.toFullPgn(white, black, gameClock.control(), gameClock.forfeitResult());
        }
        return game.toFullPgn(white, black);
    }

    /**
     * Reading the picked URI can block on network I/O for cloud-backed providers (e.g. WebDAV), and
     * {@link ChessGame#loadPgn} itself can take a while for a pathologically large single game -
     * both would otherwise freeze the UI thread, so both run off it, with a progress dialog so the
     * app doesn't look hung meanwhile. The background thread loads into a game of its own, never
     * {@link #game}: a file that does not load leaves everything as it was - the game, a puzzle
     * (not rated for it) or the practice of a game's mistakes - and only {@link #finishPgnImport}
     * replaces {@link #game}, on the UI thread.
     *
     * <p>A multi-game file (tournament/opening database) is offered as a pick list instead of
     * silently importing whatever chesslib happens to parse first - see {@link
     * PgnGames#splitGames}, a cheap header-only scan that doesn't pay chesslib's full per-game
     * parse cost just to build the list.
     */
    private void onPgnFileSelected(Uri uri) {
        if (uri == null) {
            return;
        }
        AlertDialog progress =
                new MaterialAlertDialogBuilder(this)
                        .setView(R.layout.dialog_pgn_import_progress)
                        .setCancelable(false)
                        .show();
        currentDialog = progress;
        pgnImportRunning = true;
        pgnImportUri = uri;
        new Thread(
                        () -> {
                            String text;
                            int failure = 0;
                            try (InputStream in = getContentResolver().openInputStream(uri)) {
                                if (in == null) {
                                    throw new IOException("openInputStream returned null");
                                }
                                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                                byte[] chunk = new byte[8192];
                                int n;
                                while ((n = in.read(chunk)) != -1) {
                                    buffer.write(chunk, 0, n);
                                    if (buffer.size() > PGN_IMPORT_MAX_BYTES) {
                                        failure = R.string.pgn_import_too_large;
                                        break;
                                    }
                                }
                                text = failure != 0 ? null : decodePgn(buffer.toByteArray());
                            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                                // Also a provider that refuses (SecurityException) or a file
                                // too large for memory.
                                Log.w(TAG, "Could not read the PGN", e);
                                text = null;
                            }
                            if (text == null) {
                                int message = failure;
                                runOnUiThread(
                                        () -> {
                                            pgnImportRunning = false;
                                            if (isDestroyed()) {
                                                return; // rebuilt meanwhile; see below
                                            }
                                            pgnImportUri = null;
                                            progress.dismiss();
                                            if (message != 0) {
                                                Toast.makeText(this, message, Toast.LENGTH_LONG)
                                                        .show();
                                            } else {
                                                onPgnImportFailed();
                                            }
                                        });
                                return;
                            }
                            List<String> games = PgnGames.splitGames(text);
                            if (games.size() <= 1) {
                                ChessGame imported = new ChessGame();
                                boolean loaded = loadPgnSafely(imported, text);
                                int loadFailure = loaded ? 0 : pgnFailureMessage(text);
                                runOnUiThread(
                                        () -> {
                                            pgnImportRunning = false;
                                            // An Activity rebuilt meanwhile (dark mode, font size)
                                            // has restored the game from what was saved; this one
                                            // must not write over it any more.
                                            if (isDestroyed()) {
                                                return;
                                            }
                                            pgnImportUri = null;
                                            progress.dismiss();
                                            if (!loaded) {
                                                Toast.makeText(this, loadFailure, Toast.LENGTH_LONG)
                                                        .show();
                                                return;
                                            }
                                            finishPgnImport(imported);
                                        });
                            } else {
                                // The labels of a long list take a while as well.
                                String[] labels =
                                        PgnGames.summarizeAll(games).toArray(new String[0]);
                                runOnUiThread(
                                        () -> {
                                            pgnImportRunning = false;
                                            if (isDestroyed()) {
                                                return;
                                            }
                                            pgnImportUri = null;
                                            progress.dismiss();
                                            showPgnGameSelectionDialog(games, labels);
                                        });
                            }
                        },
                        "pgn-import")
                .start();
    }

    private void showPgnGameSelectionDialog(List<String> games, String[] labels) {
        showPgnGameSelectionDialog(games, labels, 0);
    }

    /** With the list scrolled to {@code firstShown}, as it was before a rotation. */
    private void showPgnGameSelectionDialog(List<String> games, String[] labels, int firstShown) {
        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.pgn_select_game_title)
                        .setItems(labels, (d, which) -> loadPickedPgnGame(games.get(which)))
                        .show();
        currentDialog = dialog;
        android.widget.ListView list = dialog.getListView();
        if (list != null && firstShown > 0) {
            list.setSelection(firstShown);
        }
        reopenOnRotation(
                dialog,
                () ->
                        showPgnGameSelectionDialog(
                                games, labels, list == null ? 0 : list.getFirstVisiblePosition()));
    }

    /** The game picked from a file of several, loaded off the UI thread like the file itself. */
    private void loadPickedPgnGame(String pgn) {
        new Thread(
                        () -> {
                            ChessGame imported = new ChessGame();
                            boolean loaded = loadPgnSafely(imported, pgn);
                            int failure = loaded ? 0 : pgnFailureMessage(pgn);
                            runOnUiThread(
                                    () -> {
                                        if (isDestroyed()) {
                                            return;
                                        }
                                        if (loaded) {
                                            finishPgnImport(imported);
                                        } else {
                                            Toast.makeText(this, failure, Toast.LENGTH_LONG).show();
                                        }
                                    });
                        },
                        "pgn-load")
                .start();
    }

    /** {@link ChessGame#loadPgn}, with whatever a broken file throws counted as not loaded. */
    private static boolean loadPgnSafely(ChessGame target, String pgn) {
        try {
            return target.loadPgn(pgn);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not load the PGN", e);
            return false;
        }
    }

    private static final java.util.regex.Pattern FEN_TAG =
            java.util.regex.Pattern.compile("\\[FEN\\s+\"([^\"]*)\"\\]");

    /**
     * Why a game would not load: a starting position nobody can play from says so, anything else is
     * an unreadable file.
     */
    private static int pgnFailureMessage(String pgn) {
        java.util.regex.Matcher fen = FEN_TAG.matcher(pgn);
        if (fen.find()) {
            if (!ChessGame.isReadableFen(fen.group(1).trim())) {
                return R.string.pgn_fen_unreadable;
            }
            try {
                if (!ChessGame.isPlayable(fen.group(1).trim())) {
                    return R.string.pgn_position_invalid;
                }
            } catch (RuntimeException e) {
                return R.string.pgn_position_invalid;
            }
        }
        return R.string.pgn_import_failed;
    }

    /** The text of a PGN file; see {@link de.schliweb.moveapiece.logic.PgnGames}. */
    private static String decodePgn(byte[] bytes) {
        return de.schliweb.moveapiece.logic.PgnText.decode(bytes);
    }

    /** A PGN import failed: say so. Nothing else changed (see onPgnFileSelected). */
    private void onPgnImportFailed() {
        Toast.makeText(this, R.string.pgn_import_failed, Toast.LENGTH_SHORT).show();
    }

    /** Replaces the game with {@code imported}, a successfully loaded PGN game. */
    private void finishPgnImport(ChessGame imported) {
        retryStockfishForPlayer(); // a failed Stockfish gets another try for the new game
        if (puzzleSession.isPractising()) {
            // Practice ends for an import, back on the game it came from, which the import then
            // replaces.
            returnToGame();
        }
        searchFlow.abandonPendingSearches();
        game.restore(imported.snapshot());
        trainingFlow.stop();
        stopPuzzles();
        mode = GameMode.HUMAN;
        trainingSession = null;
        binding.undoButton.setEnabled(true);
        setBoardFlipped(false);
        setLastMove(null, null);
        binding.boardView.setCheckedKingSquare(null);
        binding.boardView.setTrainingHint(null, null);
        binding.boardView.clearSelection();
        board.resetForNewGame();
        newGameStarted = false;
        gameClock = null;
        if (engineReady) {
            engine.newGame();
            engine.setFullStrength();
        }
        scrollMoveHistoryToEnd = true;
        refreshBoard();
        syncPegasusPosition();
        if (imported.pgnReadInPart()) {
            // A comment or variation left open: the moves after it are not on the board.
            showPgnReadInPartDialog();
        }
    }

    /** Says that an imported game was read only up to an unclosed comment or variation. */
    private void showPgnReadInPartDialog() {
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.pgn_read_in_part_title)
                        .setMessage(R.string.pgn_read_in_part)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
        reopenOnRotation(currentDialog, this::showPgnReadInPartDialog);
    }

    private void maybeTriggerEngineMove() {
        if (mode == GameMode.ENDGAME && game.sideToMove() == engineSide && game.canRedo()) {
            // A move taken back and played again: the old reply is not waited for, Stockfish
            // answers anew.
            game.discardRedoLine();
        }
        if (!isEngineDueToMove() || waitingForEngineMove || pendingMaiaMove != null) {
            // Not its turn, or its move is already on the way (Stockfish getting ready must not
            // ask Maia a second time).
            return;
        }
        if (mode == GameMode.MAIA) {
            if (!maiaReady) {
                return;
            }
            waitingForEngineMove = true;
            binding.boardView.setInteractive(false);
            updateStatusText();
            maiaSearchGeneration = searchFlow.generation();
            maiaRequestStartElapsedMs = SystemClock.elapsedRealtime();
            maiaEngine.setPosition(game.startFen(), game.toUciMoveList());
            maiaEngine.go(MaiaOpeningSampling.temperature(game, newGameStarted));
            return;
        }
        if (!engineReady) {
            return;
        }
        waitingForEngineMove = true;
        binding.boardView.setInteractive(false);
        updateStatusText();
        searchFlow.startEngineMoveSearch(ENGINE_MOVETIME_MS);
    }

    private void showHint(String bestMoveUci) {
        // A Chess960 castle shows the king's castling square, not the rook it is written onto.
        String uci = game.playerUci(bestMoveUci);
        Square from = UciMoves.from(uci);
        Square to = UciMoves.to(uci);
        binding.boardView.setTrainingHint(from, to);
    }

    /**
     * Shows the 2nd/3rd-best candidates collected in {@link EngineSearchFlow#hintCandidates} during
     * the hint search that just finished, as plain from-to text next to the board-highlighted best
     * move (rank 1) - hidden if the engine didn't report that many distinct lines (e.g. very few
     * legal moves).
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
            // The scores belong to the evaluation, which the player may have switched off. They
            // are from White's side, as the evaluation shows them, with a mate as "#3".
            alternatives.add(
                    evaluationEnabled
                            ? getString(
                                    R.string.hint_alternative_format,
                                    san,
                                    localScore(
                                            MoveNotes.whiteScore(
                                                            candidates.cp(rank),
                                                            game.sideToMove() == Side.WHITE)
                                                    .text()))
                            : san);
        }
        hintAlternativesNote =
                alternatives.isEmpty()
                        ? null
                        : getString(
                                R.string.hint_alternatives_label, String.join(", ", alternatives));
        updateNoteText();
    }

    /** The move {@code uci} of the position on the board in the notation of the move list. */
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
        return localSan(san.substring(san.lastIndexOf(' ') + 1));
    }

    private void updateHintButtonState() {
        if (binding == null) {
            return;
        }
        int visibility =
                mode == GameMode.TRAINING ? android.view.View.GONE : android.view.View.VISIBLE;
        binding.hintButton.setVisibility(visibility);
        if (mode == GameMode.PUZZLE) {
            // The puzzle's own line, not Stockfish: no engine needed.
            binding.hintButton.setEnabled(puzzleFlow.isHumanTurn() && puzzleHintSquare == null);
            return;
        }
        binding.hintButton.setEnabled(
                engineReady
                        && !endgameResult().isOver()
                        && !searchFlow.isWaitingForHint()
                        && !searchFlow.isPostGameAnalysisRunning()
                        && isBoardInteractiveNow());
    }

    private static int moveQualityLabelRes(MoveQuality quality) {
        switch (quality) {
            case BLUNDER:
                return R.string.move_quality_blunder;
            case MISTAKE:
                return R.string.move_quality_mistake;
            default:
                return R.string.move_quality_inaccuracy;
        }
    }

    @Override
    public void onMoveQuality(MoveQuality quality, int cpLoss) {
        if (quality == null) {
            clearMoveQualityNote();
            return;
        }
        moveQualityNote =
                getString(
                        R.string.move_quality_format,
                        getString(moveQualityLabelRes(quality)),
                        signedPawns(-cpLoss / 100.0));
        updateInfoText();
    }

    /**
     * @param humanMoves what Maia said about the game, or null; should it come while the report is
     *     open, it is put in then (see {@link #reportUpdate})
     */
    private void showPostGameReport(
            List<String> uciMoves, List<Integer> evals, HumanMoves humanMoves) {
        // The analysis covers the whole game, whatever position is on the board.
        List<String> sanMoves = PostGameReport.sanMoveList(game.toFullSan());
        // Against Stockfish or Maia the player's own mistakes; with two players, both sides'.
        java.util.Set<Side> sides = gradedSides();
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
        List<MistakePractice.Mistake> found =
                MistakePractice.find(
                        game.startFen(),
                        game.isChess960(),
                        uciMoves,
                        evals,
                        searchFlow.postGameCandidates(),
                        sanMoves,
                        sides,
                        bookPlies);
        List<List<de.schliweb.moveapiece.analysis.MoveCandidate>> candidates =
                searchFlow.postGameCandidates();
        ReportContent content =
                reportContent(
                        uciMoves,
                        evals,
                        humanMoves,
                        found,
                        candidates,
                        sides,
                        analysis,
                        opening,
                        sanMoves);
        // The mistakes to practise, in their order: Maia's answer may still change it.
        java.util.concurrent.atomic.AtomicReference<List<MistakePractice.Mistake>> practice =
                new java.util.concurrent.atomic.AtomicReference<>(content.mistakes());
        MaterialAlertDialogBuilder builder =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.analysis_dialog_title)
                        .setMessage(content.text())
                        .setPositiveButton(R.string.action_ok, null);
        if (!content.mistakes().isEmpty()) {
            builder.setNeutralButton(
                    R.string.action_practice_mistakes,
                    (d, w) -> startMistakePractice(practice.get()));
        }
        AlertDialog shown = builder.show();
        currentDialog = shown;
        reportDialog = shown;
        Runnable update =
                () -> {
                    if (!shown.isShowing()) {
                        return;
                    }
                    ReportContent now =
                            reportContent(
                                    uciMoves,
                                    evals,
                                    MainActivity.this.humanMoves,
                                    found,
                                    candidates,
                                    sides,
                                    analysis,
                                    opening,
                                    sanMoves);
                    practice.set(now.mistakes());
                    shown.setMessage(now.text());
                };
        reportUpdate = update;
        shown.setOnDismissListener(
                d -> {
                    if (reportUpdate == update) {
                        reportUpdate = null;
                    }
                    if (binding == null || destroyed) {
                        return;
                    }
                    checkClock(); // goes on, see updateClock
                    showClock();
                });
        checkClock();
        showClock();
        // Maia's answer as it is by then, should it have come since.
        reopenOnRotation(
                shown, () -> showPostGameReport(uciMoves, evals, MainActivity.this.humanMoves));
    }

    /** The report's text, and the mistakes to practise in their order. */
    private record ReportContent(String text, List<MistakePractice.Mistake> mistakes) {}

    /** What the report says, with Maia's word on the mistakes if {@code humanMoves} has it. */
    private ReportContent reportContent(
            List<String> uciMoves,
            List<Integer> evals,
            HumanMoves humanMoves,
            List<MistakePractice.Mistake> found,
            List<List<de.schliweb.moveapiece.analysis.MoveCandidate>> candidates,
            java.util.Set<Side> sides,
            PostGameReport analysis,
            OpeningMatch opening,
            List<String> sanMoves) {
        List<MistakePractice.Mistake> mistakes =
                humanMoves != null && humanMoves.uciMoves().equals(uciMoves)
                        ? MistakeInsight.judge(
                                found,
                                uciMoves,
                                evals,
                                candidates,
                                humanMoves.probabilities(),
                                humanMoves.rating())
                        : found;
        StringBuilder flaggedMoves = new StringBuilder();
        List<Integer> listedMistakes = new ArrayList<>();
        for (PostGameReport.FlaggedMove move : analysis.flaggedMoves()) {
            if (!sides.contains(move.ply() % 2 == 0 ? Side.WHITE : Side.BLACK)) {
                // Against Stockfish or Maia the list is the player's; the opponent's slips are
                // marked in the move history.
                continue;
            }
            if (flaggedMoves.length() > 0) {
                flaggedMoves.append('\n');
            }
            flaggedMoves.append(
                    getString(
                            R.string.analysis_flagged_move_format,
                            move.plyLabel(),
                            localSan(move.san()),
                            getString(moveQualityLabelRes(move.quality())),
                            // As the note after a move says it: what the move gave away.
                            signedPawns(move.lossPawns())));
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
                    getResources()
                            .getQuantityString(
                                    R.plurals.analysis_avoidable_mistakes,
                                    avoidable,
                                    avoidable,
                                    humanMoves.rating()));
            report.append("\n\n");
        } else if (allHard > 0) {
            report.append(
                    getString(
                            allHard == 1
                                    ? R.string.analysis_hard_mistake
                                    : R.string.analysis_hard_mistakes_all,
                            humanMoves.rating()));
            report.append("\n\n");
        }
        if (opening != null) {
            report.append(
                    openingDebriefText(
                            OpeningDebrief.of(opening, analysis, uciMoves, sanMoves, sides)));
            report.append("\n\n");
        }
        report.append(postGameSideSummary(R.string.color_white, analysis.white()));
        report.append('\n');
        report.append(postGameSideSummary(R.string.color_black, analysis.black()));
        report.append("\n\n");
        report.append(
                flaggedMoves.length() > 0
                        ? getString(R.string.analysis_flagged_moves_header) + "\n" + flaggedMoves
                        : getString(R.string.analysis_no_flagged_moves));
        return new ReportContent(report.toString(), mistakes);
    }

    /** What to add to a flagged move: that it was avoidable or hard to see, or nothing. */
    private String verdictText(List<MistakePractice.Mistake> mistakes, int ply) {
        for (MistakePractice.Mistake mistake : mistakes) {
            MistakeInsight insight = mistake.insight();
            if (mistake.ply() == ply && insight != null && insight.verdict() != null) {
                return " · "
                        + getString(
                                insight.verdict() == MistakeInsight.Verdict.AVOIDABLE
                                        ? R.string.insight_avoidable
                                        : R.string.insight_hard);
            }
        }
        return "";
    }

    /**
     * The word on the practised mistake once it is completed, null before: it would say how hard to
     * look.
     */
    private MistakeInsight insightToShow() {
        PuzzleSession.Practice<GameMode> practice = puzzleSession.practice();
        return practice != null && puzzleFlow.state() == PuzzleFlow.State.COMPLETE
                ? practice.current().insight()
                : null;
    }

    /** How many players would have found a good move in place of a practised mistake. */
    private String insightText(MistakeInsight insight) {
        int outOfTen = insight.outOfTen();
        if (outOfTen <= 1) {
            return getString(R.string.practice_insight_few, insight.rating());
        }
        if (outOfTen == 10) {
            return getString(R.string.practice_insight_almost_all, insight.rating());
        }
        return getString(
                insight.atLeast()
                        ? R.string.practice_insight_at_least_format
                        : R.string.practice_insight_format,
                outOfTen,
                insight.rating());
    }

    /**
     * The report's word on the opening: the line the game followed and its last move, and the first
     * mistake after it or that there was none.
     */
    private String openingDebriefText(OpeningDebrief debrief) {
        String name = OpeningNames.displayName(this, debrief.line());
        String text =
                debrief.endsWithTheVariationsOwnMove()
                        ? getString(R.string.analysis_opening_only_format, name)
                        : getString(
                                R.string.analysis_opening_format,
                                name,
                                debrief.lastBookLabel(),
                                localSan(debrief.lastBookSan()));
        PostGameReport.FlaggedMove mistake = debrief.firstMistake();
        if (mistake != null) {
            return text
                    + "\n"
                    + getString(
                            R.string.analysis_first_mistake_format,
                            mistake.plyLabel(),
                            localSan(mistake.san()),
                            // In the reader's number format, like the list of flagged moves below.
                            String.format(Locale.getDefault(), "%.1f", mistake.lossPawns()),
                            String.valueOf(debrief.mistakeMove()));
        }
        if (debrief.movesAfterLine() > 0) {
            return text
                    + "\n"
                    + getString(
                            R.string.analysis_no_mistake_after_format,
                            String.valueOf(debrief.movesAfterLine()));
        }
        return text;
    }

    private String postGameSideSummary(int colorRes, PostGameReport.SideSummary side) {
        int inaccuracies = side.count(MoveQuality.INACCURACY);
        int mistakes = side.count(MoveQuality.MISTAKE);
        int blunders = side.count(MoveQuality.BLUNDER);
        return getString(
                R.string.analysis_side_summary_format,
                getString(colorRes),
                pawns(side.averageLossPawns()),
                getResources()
                        .getQuantityString(
                                R.plurals.analysis_inaccuracies, inaccuracies, inaccuracies),
                getResources().getQuantityString(R.plurals.analysis_mistakes, mistakes, mistakes),
                getResources().getQuantityString(R.plurals.analysis_blunders, blunders, blunders));
    }

    /**
     * A number of pawns as the screen shows them all: one decimal, with the decimal separator of
     * the language, so the evaluation, the history's scores and the report agree.
     */
    private static String pawns(double pawns) {
        return String.format(Locale.getDefault(), "%.1f", pawns);
    }

    /** Like {@link #pawns}, with its sign always written: "+0,4". */
    private static String signedPawns(double pawns) {
        return String.format(Locale.getDefault(), "%+.1f", pawns);
    }

    /** A score of the move history ("+0.4", "#3") with the language's decimal separator. */
    private static String localScore(String score) {
        char separator =
                java.text.DecimalFormatSymbols.getInstance(Locale.getDefault())
                        .getDecimalSeparator();
        return score.replace('.', separator);
    }

    /**
     * Starts a dedicated evaluation search when nothing else is already searching the current
     * position. If the engine is about to search for its own reply anyway ({@link
     * #maybeTriggerEngineMove}), {@link EngineSearchFlow#startEngineMoveSearch} evaluates the
     * position first, so a second, redundant search is skipped.
     */
    private void maybeTriggerAnalysis() {
        // A drill whose opponent may leave the line keeps the row's room: once Maia leaves, the
        // row appears without moving the buttons and the moves below.
        int evalVisibility =
                !isDrillMode()
                        ? android.view.View.VISIBLE
                        : mode == GameMode.TRAINING && trainingSessionDeviates()
                                ? android.view.View.INVISIBLE
                                : android.view.View.GONE;
        binding.evaluationSwitch.setVisibility(evalVisibility);
        binding.evaluationText.setVisibility(evalVisibility);
        if (!evaluationEnabled || isDrillMode() || isGameOver()) {
            binding.evaluationText.setText("");
            MoveNotes.Score verdict = MoveNotes.verdict(game);
            if (evaluationEnabled && verdict != null && mode != GameMode.PUZZLE) {
                // The last move's score is the finished position's, not the one before it,
                // and the move is graded from it.
                noteScore(verdict);
                searchFlow.gradeFinishingMove();
            }
            return;
        }
        if (searchFlow.isPostGameAnalysisRunning()) {
            // A live evaluation would cut the analysis' own search short on the shared engine.
            return;
        }
        searchFlow.maybeStartAnalysis();
    }

    // ---- Puzzles ------------------------------------------------------------

    /**
     * The bundled puzzle set, read from the assets on first use and kept; null if it cannot be
     * read, which only a broken build could cause.
     */
    private PuzzleRepository puzzleRepository() {
        if (puzzles == null) {
            puzzles = loadPuzzles(getAssets());
        }
        return puzzles;
    }

    /**
     * The set, read once per process and kept for every Activity after (a rebuilt one, a later
     * start); a second caller waits for a reading in progress. Called early off the UI thread (see
     * onCreate), so the first puzzle rarely has to wait for it.
     */
    private static synchronized PuzzleRepository loadPuzzles(
            android.content.res.AssetManager assets) {
        if (sharedPuzzles == null) {
            try (InputStream in = assets.open("puzzles.csv")) {
                sharedPuzzles = PuzzleRepository.load(in);
            } catch (IOException | IllegalArgumentException e) {
                Log.w(TAG, "Could not load the puzzles", e);
                return null;
            }
        }
        return sharedPuzzles;
    }

    private static PuzzleRepository sharedPuzzles;

    private void startPuzzles() {
        if (puzzleRepository() == null) {
            Toast.makeText(this, R.string.error_puzzles_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        if (puzzleSession.isPractising()) {
            puzzleFlow.stop(); // a practised mistake is never rated
            puzzleSession.leave();
        }
        if (mode == GameMode.PUZZLE && puzzleFlow.isActive()) {
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            if (progress != null && !progress.failed() && progress.ply() <= 1) {
                // Only the opening move was played: the puzzle was not tried and is not lost
                // (New Game for another difficulty).
                puzzleFlow.stop();
            }
        }
        searchFlow.abandonPendingSearches();
        trainingFlow.stop();
        trainingSession = null;
        newGameStarted = false;
        gameClock = null;
        mode = GameMode.PUZZLE;
        board.setResting(true); // puzzles do not use the board: it asks for nothing
        board.resetForNewGame(); // clears a guide left over from the last game
        if (engineReady) {
            engine.newGame();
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
        PuzzleFlow.Progress waiting = settings.getWaitingPuzzle();
        if (waiting == null) {
            return false;
        }
        settings.setWaitingPuzzle(null);
        PuzzleRepository repository = puzzleRepository();
        Puzzle puzzle = repository == null ? null : repository.byId(waiting.puzzleId());
        if (puzzle == null) {
            return false;
        }
        cancelNextPuzzle();
        puzzleSession.puzzleStarted();
        prepareBoardForPuzzle(puzzle);
        scrollMoveHistoryToEnd = true;
        return puzzleFlow.resume(puzzle, waiting.ply(), waiting.failed());
    }

    /**
     * Picks a puzzle near the trainee's rating - shifted by the difficulty chosen in New Game - and
     * not one played lately, and sets it up. Safe before {@link #bindViews} (a restore).
     */
    private void nextPuzzle() {
        cancelNextPuzzle();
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

    /** Puts {@code puzzle} on the board and lets its flow begin; safe before bindViews. */
    private void setUpPuzzle(Puzzle puzzle) {
        puzzleSession.puzzleStarted();
        prepareBoardForPuzzle(puzzle);
        puzzleFlow.start(puzzle); // sets the position up, refreshes, schedules the first move
    }

    /**
     * The board turned to the side {@code puzzle} is played with, nothing marked on it; safe before
     * bindViews.
     */
    private void prepareBoardForPuzzle(Puzzle puzzle) {
        searchFlow.abandonPendingSearches();
        puzzleHintSquare = null;
        setBoardFlipped(puzzle.humanSide() == Side.BLACK);
        setLastMove(null, null);
        if (binding != null) {
            binding.boardView.setTrainingHint(null, null);
            binding.boardView.clearSelection();
        }
    }

    /**
     * Leaves puzzles for another mode or a PGN import. A puzzle left unsolved waits, unrated, as
     * after closing the app: the next start of puzzles puts it back ({@link #resumeWaitingPuzzle}),
     * also after a restart.
     */
    private void stopPuzzles() {
        cancelNextPuzzle();
        if (!puzzleSession.isPractising()) {
            PuzzleFlow.Progress progress = puzzleFlow.progress();
            if (progress != null) {
                settings.setWaitingPuzzle(progress);
                puzzleFlow.stop();
            }
        }
        puzzleFlow.abandon();
        puzzleSession
                .leave(); // leaving practice this way drops its game: something else was chosen
        puzzleHintSquare = null;
    }

    // ---- Practising the mistakes of a game ----------------------------------------------------

    /**
     * Practises {@code mistakes} of the game just analysed, one after the other, as puzzles (see
     * {@link MistakePractice}); afterwards {@link #returnToGame} puts the game back as it was.
     */
    /** The analysis marks of the game whose mistakes are practised, for the way back. */
    private MoveNotes notesBeforePractice;

    private void startMistakePractice(List<MistakePractice.Mistake> mistakes) {
        checkClock();
        if (gameClock != null) {
            gameClock.pause(SystemClock.elapsedRealtime()); // practice takes no time of the game
        }
        notesBeforePractice = moveNotes.copy();
        puzzleSession.startPractice(
                new PuzzleSession.Practice<>(
                        mistakes,
                        game.snapshot(),
                        isGameOver(),
                        mode,
                        engineSide,
                        boardFlipped,
                        newGameStarted));
        searchFlow.abandonPendingSearches();
        trainingFlow.stop();
        trainingSession = null;
        mode = GameMode.PUZZLE;
        board.setResting(true); // practice does not use the board: it asks for nothing
        board.resetForNewGame(); // puzzles leave the board alone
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
        cancelNextPuzzle();
        puzzleFlow.stop();
        PuzzleSession.Practice<GameMode> session = puzzleSession.endPractice();
        puzzleHintSquare = null;
        game.restore(session.game());
        if (notesBeforePractice != null) {
            // Back on the game: its analysis marks with it.
            moveNotes.restore(notesBeforePractice);
            notesBeforePractice = null;
        }
        mode = session.mode();
        engineSide = session.side();
        setBoardFlipped(session.flipped());
        String lastMove = game.lastMoveUci();
        if (lastMove == null) {
            setLastMove(null, null);
        } else {
            setLastMove(UciMoves.from(lastMove), UciMoves.to(lastMove));
        }
        binding.boardView.setTrainingHint(null, null);
        binding.boardView.clearSelection();
        newGameStarted = session.newGameStarted();
        // Straight to the game's position, never through the starting one: the board wakes up
        // (refreshBoard) checked against what is on the screen, and lights nothing else.
        board.syncBoardToPosition(game.toFen());
        if (engineReady) {
            if (mode == GameMode.ENGINE) {
                engine.setStrength(engineElo);
            } else {
                engine.setFullStrength();
            }
        }
        scrollMoveHistoryToEnd = true;
        // The game's position first, while the board still rests: waking up in refreshBoard it
        // is checked against that, never for a moment against the starting position.
        syncPegasusPosition();
        refreshBoard();
        if (isPairedEngineMode()) {
            maybeTriggerEngineMove();
        }
    }

    private void cancelNextPuzzle() {
        if (nextPuzzleRunnable != null) {
            puzzleHandler.removeCallbacks(nextPuzzleRunnable);
            nextPuzzleRunnable = null;
        }
    }

    /**
     * A move tapped in a puzzle. The flow applies it itself, right or wrong; this only asks for the
     * promotion piece first.
     */
    private void onPuzzleMoveChosen(Square from, Square to) {
        if (!puzzleFlow.isHumanTurn()) {
            return;
        }
        String uci =
                from.toString().toLowerCase(Locale.ROOT) + to.toString().toLowerCase(Locale.ROOT);
        if (game.isPromotion(from, to)) {
            String[] suffixes = {"q", "r", "b", "n"};
            showPromotionPickerDialog(
                    game.sideToMove(),
                    which -> playPuzzleMove(uci + suffixes[which]),
                    this::refreshBoard,
                    () -> onPuzzleMoveChosen(from, to));
            return;
        }
        playPuzzleMove(uci);
    }

    private void playPuzzleMove(String uci) {
        binding.boardView.clearSelection();
        // The hint stays marked after a wrong move, which is taken back: it was paid for, and
        // Hint cannot be asked again for this move.
        Square hinted = puzzleHintSquare;
        puzzleHintSquare = null;
        PuzzleFlow.MoveResult result = puzzleFlow.onUserMove(uci);
        if (result == PuzzleFlow.MoveResult.WRONG) {
            puzzleHintSquare = hinted;
        }
        if (result != PuzzleFlow.MoveResult.CORRECT) {
            refreshBoard();
        }
    }

    /** Marks the piece the line moves next; the puzzle then counts as not solved. */
    private void showPuzzleHint() {
        String uci = puzzleFlow.hint();
        if (uci != null) {
            puzzleHintSquare = UciMoves.from(uci);
            refreshBoard();
        }
    }

    private int puzzleStatusText() {
        switch (puzzleSession.feedback(puzzleFlow)) {
            case CORRECT_MOVE:
                return R.string.status_puzzle_correct;
            case PUZZLE_STARTING:
                // The opponent's move comes first: say whose side the trainee plays.
                Puzzle starting = puzzleFlow.puzzle();
                if (starting != null && puzzleSession.practice() == null) {
                    return starting.humanSide() == Side.WHITE
                            ? R.string.status_puzzle_you_play_white
                            : R.string.status_puzzle_you_play_black;
                }
                break;
            default:
                break;
        }
        switch (puzzleSession.status(puzzleFlow, game.sideToMove())) {
            case FIND_MOVE_WHITE:
                return R.string.status_puzzle_find_move_white;
            case FIND_MOVE_BLACK:
                return R.string.status_puzzle_find_move_black;
            case WRONG_MOVE:
                return R.string.status_puzzle_wrong;
            case SHOWING_SOLUTION:
                return R.string.status_puzzle_solution;
            case SOLVED:
                return R.string.status_puzzle_solved;
            case FINISHED:
                return R.string.status_puzzle_finished;
            case MISTAKE_PRACTISED:
                return R.string.status_mistake_practised;
            case PRACTICE_DONE:
                return R.string.status_practice_done;
            case WHITE_TO_MOVE:
                return R.string.status_white_to_move;
            default:
                return R.string.status_black_to_move;
        }
    }

    /** The puzzle's rating and the trainee's, with the change once the puzzle is rated. */
    private String puzzleInfoText(Puzzle puzzle) {
        PuzzleSession.Practice<GameMode> practice = puzzleSession.practice();
        if (practice != null) {
            MistakePractice.Mistake mistake = practice.current();
            return getString(
                    R.string.practice_info_format,
                    practice.number(),
                    practice.count(),
                    mistake.moveLabel(),
                    localSan(mistake.playedSan()));
        }
        int rating = puzzleSession.rating().rating();
        Integer delta = puzzleSession.ratingDelta();
        if (delta == null) {
            String info = getString(R.string.puzzle_info_format, puzzle.rating(), rating);
            return puzzleSession.isResumedAsLost(puzzleFlow)
                    ? info + " · " + getString(R.string.puzzle_counts_as_lost)
                    : info;
        }
        return getString(
                R.string.puzzle_info_rated_format,
                puzzle.rating(),
                rating,
                String.format(Locale.ROOT, "%+d", delta));
    }

    // ---- Endgame training -------------------------------------------------------------------

    /** How the endgame on the board stands; in progress outside endgame training. */
    private EndgameRun.Result endgameResult() {
        return mode == GameMode.ENDGAME && endgameRun != null
                ? endgameRun.result(game, searchFlow.engineMoveScoreCp())
                : EndgameRun.Result.IN_PROGRESS;
    }

    /**
     * Whether a hint was asked for in the endgame on the board: it is then not ticked when its goal
     * is reached. Kept with the endgame; the same position once more starts without it.
     */
    private boolean endgameHinted;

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
        if (result.isAchieved() && !endgameHinted) {
            countSuccess();
            // Read anew: the Progress page may have reset it while this screen was behind it.
            endgameProgress = settings.getEndgameProgress();
            if (endgameProgress.add(endgameRun.endgame())) {
                settings.setEndgameProgress(endgameProgress);
            }
        }
    }

    // ---- Question for a rating ---------------------------------------------------------------

    /** Whether the question for a rating is on the screen; it stays there through a rotation. */
    private boolean ratingHintUp;

    /**
     * The moves of the won game last counted, so that stepping back and forth at its end counts it
     * once; null before the first look at the board, which may find a won game taken up again.
     */
    private String wonGameNoted;

    private boolean isGameWonAgainstEngine() {
        if (mode != GameMode.ENGINE && mode != GameMode.MAIA) {
            return false;
        }
        return game.isCheckmate()
                ? game.sideToMove() == engineSide
                : lostOnTime() && !gameClock.drawnOnTime() && gameClock.flagged() == engineSide;
    }

    private void noteWonGame() {
        boolean firstLook = wonGameNoted == null;
        if (firstLook) {
            wonGameNoted = "";
        }
        if (isGameWonAgainstEngine()) {
            String moves = game.toFullUciMoveList();
            if (!moves.equals(wonGameNoted)) {
                wonGameNoted = moves;
                if (!firstLook) {
                    countSuccess();
                }
            }
        }
    }

    /** Counts a success and, when it is time (see {@link RatingHint}), asks for a rating. */
    private void countSuccess() {
        settings.addSuccess();
        if (RatingHint.isDue(this, settings.getSuccesses(), settings.isRatingHintShown())) {
            settings.setRatingHintShown();
            ratingHintUp = true;
        }
    }

    /** The question stays while the success is on the board: never into the next game. */
    private void updateRatingHint() {
        boolean success =
                switch (mode) {
                    case PUZZLE -> puzzleFlow.state() == PuzzleFlow.State.COMPLETE;
                    case ENDGAME -> endgameResult().isAchieved();
                    default -> isGameWonAgainstEngine();
                };
        ratingHintUp &= success;
        if (binding != null) {
            binding.ratingHint.getRoot().setVisibility(ratingHintUp ? View.VISIBLE : View.GONE);
        }
    }

    private void closeRatingHint() {
        ratingHintUp = false;
        updateRatingHint();
    }

    private void showSupportSheet() {
        currentDialog =
                SupportSheet.show(
                        this,
                        () -> {
                            settings.setRatingHintShown();
                            closeRatingHint();
                        });
        reopenOnRotation(currentDialog, this::showSupportSheet);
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
        Settings.SavedEndgame kept = mode == GameMode.ENDGAME ? null : settings.getSavedEndgame();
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
        if (mode != GameMode.ENDGAME || endgameRun == null) {
            return;
        }
        leaveForEndgame();
        setUpEndgame(endgameRun, null, false);
        showEndgame();
    }

    /** What has to stop before an endgame's position goes on the board. */
    private void leaveForEndgame() {
        searchFlow.abandonPendingSearches();
        restartEngineIfFailed();
        trainingFlow.stop();
        trainingSession = null;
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
        if (!setUpEndgame(run, kept.game(), flipped)) {
            return false;
        }
        endgameHinted = kept.hinted();
        return true;
    }

    /**
     * Makes {@code run} the endgame on the board, from its start or as far as {@code played} went
     * (null for the start). Only what the Activity keeps is set, so that it can run before the
     * views are bound; {@link #showEndgame} brings the screen up to date. False if {@code played}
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
        mode = GameMode.ENDGAME;
        endgameRun = run;
        endgameHinted = false;
        endgameChoice = run.endgame();
        // An endgame taken up finished was ticked when it was finished.
        endgameResultNoted = run.result(game);
        engineSide = run.trainee().flip();
        boardFlipped = played == null ? run.trainee() == Side.BLACK : flipped;
        String lastMove = game.lastMoveUci();
        lastMoveFrom = lastMove == null ? null : UciMoves.from(lastMove);
        lastMoveTo = lastMove == null ? null : UciMoves.to(lastMove);
        newGameStarted = false;
        gameClock = null;
        scrollMoveHistoryToEnd = true;
        return true;
    }

    /** After {@link #setUpEndgame}: the screen, the engine and the board learn the position. */
    private void showEndgame() {
        setBoardFlipped(boardFlipped);
        setLastMove(lastMoveFrom, lastMoveTo);
        binding.boardView.setTrainingHint(null, null);
        binding.boardView.clearSelection();
        binding.undoButton.setEnabled(true);
        if (engineReady) {
            engine.newGame();
            engine.setFullStrength();
        }
        board.resetForNewGame(game.startFen());
        refreshBoard();
        syncPegasusPosition();
        maybeTriggerEngineMove();
    }

    /** What is to be done in the endgame on the board, or how it went. */
    private String endgameStatusText() {
        EndgameRun.Result result = endgameResult();
        if (result.isAchieved() && endgameHinted) {
            return getString(R.string.status_endgame_done_hinted);
        }
        switch (result) {
            case ACHIEVED_MATE:
                return getString(R.string.status_endgame_done_mate);
            case ACHIEVED_BARE_KING:
                return getString(R.string.status_endgame_done_bare_king);
            case ACHIEVED_DRAW:
                return getString(R.string.status_endgame_done_draw);
            case ACHIEVED_HELD:
                return getString(R.string.status_endgame_done_held_format, Endgame.HOLD_MOVES);
            case MISSED_DRAW:
                return getString(R.string.status_endgame_missed_draw);
            case MISSED_MATED:
                return getString(R.string.status_endgame_missed_mated);
            case MISSED_BARE_KING:
                return getString(R.string.status_endgame_missed_bare_king);
            default:
                break;
        }
        switch (endgameRun.endgame().goal()) {
            case MATE:
                return getString(R.string.status_endgame_goal_mate);
            case WIN:
                return getString(R.string.status_endgame_goal_win);
            default:
                int left = endgameRun.movesLeftToHold(game);
                if (left == 0) {
                    // The moves are made, the verdict waits for the reply - or the opponent is
                    // winning and it goes on.
                    return getString(R.string.status_endgame_goal_hold);
                }
                return left == 1
                        ? getString(R.string.status_endgame_goal_hold_one)
                        : getString(R.string.status_endgame_goal_hold_format, left);
        }
    }

    private String endgameName(Endgame endgame) {
        return EndgameNames.name(this, endgame);
    }

    private void updateEndgameControls() {
        boolean endgameMode = mode == GameMode.ENDGAME;
        binding.endgameRow.setVisibility(endgameMode ? View.VISIBLE : View.GONE);
        if (!endgameMode) {
            return;
        }
        binding.endgameMasteredText.setText(
                getString(
                        R.string.endgame_mastered_format,
                        endgameProgress.count(),
                        Endgame.values().length));
        // Nothing to try again before the first move.
        binding.retryEndgameButton.setEnabled(game.totalPlyCount() > 0);
    }

    private void updatePuzzleControls() {
        boolean puzzleMode = mode == GameMode.PUZZLE;
        binding.puzzleRow.setVisibility(puzzleMode ? View.VISIBLE : View.GONE);
        updateUndoRedoButtons();
        if (!puzzleMode) {
            return;
        }
        binding.showSolutionButton.setEnabled(puzzleFlow.canShowSolution());
        binding.nextPuzzleButton.setEnabled(puzzleSession.canGoNext(puzzleFlow.state()));
        switch (puzzleSession.nextAction()) {
            case NEXT_MISTAKE:
                binding.nextPuzzleButton.setText(R.string.action_next_mistake);
                break;
            case BACK_TO_GAME:
                binding.nextPuzzleButton.setText(R.string.action_back_to_game);
                break;
            default:
                binding.nextPuzzleButton.setText(R.string.action_next_puzzle);
        }
    }

    // ---- Training mode ------------------------------------------------------

    /** Applies a training move confirmed by disconnected auto-play or an on-screen tap. */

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
     * once the physical board confirms it), or plays out the book side's move immediately - guided
     * physically if connected, after a short delay otherwise so it doesn't feel instantaneous.
     */
    private void maybeAdvanceTraining() {
        if (mode == GameMode.TRAINING) {
            trainingFlow.advance();
        }
    }

    /**
     * The completion dialog's text: the line's name and how the drill counted for the trainee's
     * progress, or why it did not.
     */
    private String trainingCompleteMessage(OpeningLine line, Side side) {
        String message =
                getString(
                        R.string.dialog_training_complete_message_format,
                        OpeningNames.displayName(this, line));
        TrainingFlow.Result result = trainingFlow.result();
        if (result == null) {
            return message;
        }
        String counted;
        switch (result) {
            case CLEAN:
                int runs = trainingFlow.progress().cleanRuns(line, side);
                counted =
                        runs >= TrainingProgress.RUNS_TO_SIT
                                ? getString(R.string.training_result_solid)
                                : getString(
                                        R.string.training_result_clean_format,
                                        runs,
                                        TrainingProgress.RUNS_TO_SIT);
                break;
            case MISTAKES:
                counted = getString(R.string.training_result_mistakes);
                break;
            case UNRATED:
                counted = getString(R.string.training_result_unrated);
                break;
            default:
                counted = getString(R.string.training_result_hints);
                break;
        }
        return message + "\n\n" + counted;
    }

    private void showTrainingCompleteDialog() {
        OpeningLine line = trainingSession.line();
        Side side = trainingSession.humanSide();
        boolean hintsEnabled = trainingSession.hintsEnabled();
        boolean opponentDeviates = trainingSession.opponentDeviates();
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_training_complete_title)
                        .setMessage(trainingCompleteMessage(line, side))
                        .setPositiveButton(
                                R.string.action_repeat,
                                (d, w) -> {
                                    repeatSameLine = true;
                                    startNewGame(
                                            GameMode.TRAINING,
                                            side,
                                            engineElo,
                                            currentMaiaRating,
                                            line,
                                            hintsEnabled,
                                            false,
                                            opponentDeviates,
                                            lastSetup.variations());
                                })
                        .setNegativeButton(
                                R.string.action_pick_opening,
                                (d, w) ->
                                        // Cancelled, it comes back here: the line is over and
                                        // the board waits for one of these choices.
                                        showNewGameDialog(
                                                lastSetup,
                                                engineElo,
                                                settings.getMaiaRating(),
                                                settings.getTimeControl(),
                                                this::showTrainingCompleteDialog))
                        .setNeutralButton(
                                R.string.action_continue_free_play,
                                (d, w) -> showContinueFreePlayDialog(side))
                        .setCancelable(false)
                        .show();
        reopenOnRotation(currentDialog, this::showTrainingCompleteDialog);
    }

    /**
     * Asks whether to continue past a just-completed training line against a second human,
     * Stockfish, or Maia, without resetting {@link #game} or the Pegasus bridge - the whole point
     * is picking up play from the position the opening line ended at, not starting over.
     */
    private boolean trainingSessionDeviates() {
        return trainingSession != null
                ? trainingSession.opponentDeviates()
                : lastSetup.opponentDeviates();
    }

    private void showContinueFreePlayDialog(Side trainedSide) {
        showContinueFreePlayDialog(trainedSide, null, engineElo, settings.getMaiaRating());
    }

    /**
     * {@link #showContinueFreePlayDialog(Side)} with the opponent ({@code null}: the usual one),
     * strength and Maia rating already chosen, as when it is opened again after a rotation.
     */
    private void showContinueFreePlayDialog(
            Side trainedSide, Opponent chosenBefore, int elo, int maiaRating) {
        DialogContinueFreePlayBinding dialogBinding =
                DialogContinueFreePlayBinding.inflate(getLayoutInflater());
        dialogBinding.strengthLabel.setText(getString(R.string.dialog_strength_format, elo));
        dialogBinding.strengthSeekBar.setMax(ELO_MAX - ELO_MIN);
        dialogBinding.strengthSeekBar.setProgress(elo - ELO_MIN);
        dialogBinding.strengthLabel.setLabelFor(dialogBinding.strengthSeekBar.getId());
        sliderSays(dialogBinding.strengthSeekBar, elo);
        dialogBinding.strengthSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        dialogBinding.strengthLabel.setText(
                                getString(R.string.dialog_strength_format, ELO_MIN + progress));
                        sliderSays(seekBar, ELO_MIN + progress);
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
        setUpMaiaRatingSeekBar(
                dialogBinding.maiaRatingLabel, dialogBinding.maiaRatingSeekBar, maiaRating);
        dialogBinding.opponentGroup.setOnCheckedChangeListener(
                (group, checkedId) -> {
                    int strengthVisibility =
                            checkedId == dialogBinding.opponentEngine.getId()
                                    ? android.view.View.VISIBLE
                                    : android.view.View.GONE;
                    int maiaRatingVisibility =
                            checkedId == dialogBinding.opponentMaia.getId()
                                    ? android.view.View.VISIBLE
                                    : android.view.View.GONE;
                    dialogBinding.strengthLabel.setVisibility(strengthVisibility);
                    dialogBinding.strengthSeekBar.setVisibility(strengthVisibility);
                    dialogBinding.maiaRatingLabel.setVisibility(maiaRatingVisibility);
                    dialogBinding.maiaRatingSeekBar.setVisibility(maiaRatingVisibility);
                });
        // Playing on from the line is playing against an engine, as a rule: Maia if it was
        // already allowed to leave the line, Stockfish otherwise.
        Opponent shown =
                chosenBefore != null
                        ? chosenBefore
                        : trainingSessionDeviates() ? Opponent.MAIA : Opponent.STOCKFISH;
        dialogBinding.opponentGroup.check(
                shown == Opponent.MAIA
                        ? dialogBinding.opponentMaia.getId()
                        : shown == Opponent.HUMAN
                                ? dialogBinding.opponentHuman.getId()
                                : dialogBinding.opponentEngine.getId());

        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.action_continue_free_play)
                        .setView(dialogBinding.getRoot())
                        .setPositiveButton(
                                R.string.action_ok,
                                (dialog, which) -> {
                                    trainingFlow.stop();
                                    trainingSession = null;
                                    newGameStarted = false;
                                    gameClock = null;
                                    Opponent chosen =
                                            dialogBinding.opponentEngine.isChecked()
                                                    ? Opponent.STOCKFISH
                                                    : dialogBinding.opponentMaia.isChecked()
                                                            ? Opponent.MAIA
                                                            : Opponent.HUMAN;
                                    // Explicitly chosen by the user, so it is what the board's
                                    // NEW GAME button repeats next.
                                    rememberSetup(
                                            new GameSetup(
                                                            chosen,
                                                            trainedSide,
                                                            // The trainer's choices stay for its
                                                            // next start.
                                                            lastSetup.opening(),
                                                            lastSetup.hintsEnabled(),
                                                            false,
                                                            lastSetup.puzzleDifficulty(),
                                                            lastSetup.opponentDeviates())
                                                    .withVariations(lastSetup.variations()));
                                    if (dialogBinding.opponentEngine.isChecked()) {
                                        mode = GameMode.ENGINE;
                                        engineSide =
                                                trainedSide == Side.WHITE ? Side.BLACK : Side.WHITE;
                                        engineElo =
                                                ELO_MIN
                                                        + dialogBinding.strengthSeekBar
                                                                .getProgress();
                                        settings.setEngineElo(engineElo);
                                        if (engineReady) {
                                            engine.newGame();
                                            engine.setStrength(engineElo);
                                        }
                                    } else if (dialogBinding.opponentMaia.isChecked()) {
                                        mode = GameMode.MAIA;
                                        engineSide =
                                                trainedSide == Side.WHITE ? Side.BLACK : Side.WHITE;
                                        currentMaiaRating =
                                                MaiaRatings.ALL.get(
                                                        dialogBinding.maiaRatingSeekBar
                                                                .getProgress());
                                        settings.setMaiaRating(currentMaiaRating);
                                        loadMaiaEngine(currentMaiaRating);
                                    } else {
                                        mode = GameMode.HUMAN;
                                    }
                                    binding.undoButton.setEnabled(true);
                                    refreshBoard();
                                    if (isPairedEngineMode()) {
                                        maybeTriggerEngineMove();
                                    }
                                })
                        // Change of mind: back to the completion dialog rather than
                        // leaving the board stuck on an already-finished session.
                        .setNegativeButton(
                                R.string.action_cancel,
                                (dialog, which) -> showTrainingCompleteDialog())
                        .setCancelable(false)
                        .show();
        reopenOnRotation(
                currentDialog,
                () ->
                        showContinueFreePlayDialog(
                                trainedSide,
                                dialogBinding.opponentEngine.isChecked()
                                        ? Opponent.STOCKFISH
                                        : dialogBinding.opponentMaia.isChecked()
                                                ? Opponent.MAIA
                                                : Opponent.HUMAN,
                                ELO_MIN + dialogBinding.strengthSeekBar.getProgress(),
                                MaiaRatings.ALL.get(
                                        dialogBinding.maiaRatingSeekBar.getProgress())));
    }

    // ---- BoardView.MoveSource -------------------------------------------------

    @Override
    public List<Square> legalDestinationsFrom(Square from) {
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

    // ---- BoardView.OnMoveListener ----------------------------------------------

    @Override
    public void onMoveChosen(Square from, Square to) {
        if (mode == GameMode.TRAINING) {
            onTrainingMoveChosen(from, to);
            return;
        }
        if (mode == GameMode.PUZZLE) {
            onPuzzleMoveChosen(from, to);
            return;
        }
        if (game.isPromotion(from, to)) {
            showPromotionDialog(from, to);
        } else {
            applyHumanMove(from, to, null);
        }
    }

    /**
     * On-screen fallback for training mode (no physical board needed): only accepts a tap that
     * matches the line's expected move for the current ply, silently ignoring anything else - no
     * popup for a wrong attempt, matching the guided-physical-move path's "just keep waiting"
     * behavior (see commit 0e4b0ea removing an unreliable move-confirmation Snackbar). None of the
     * curated lines reach a promotion within their depth, so a plain 4-character UCI comparison is
     * enough.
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

    private void showPromotionDialog(Square from, Square to) {
        Side side = game.sideToMove();
        PieceType[] types = {PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT};
        showPromotionPickerDialog(
                side,
                which -> applyHumanMove(from, to, Piece.make(side, types[which])),
                // A tap onto the last rank by mistake: cancelled, the pawn stays where it was.
                this::refreshBoard,
                () -> showPromotionDialog(from, to));
    }

    /**
     * Physical-board promotion: the board can only report that a pawn reached the back rank
     * (occupancy-only, never piece identity), so the choice always comes from here - resolved via
     * {@link PegasusGameBridge#selectPromotion}, not {@link #applyHumanMove}.
     */
    private void showPhysicalPromotionDialog() {
        Side side = game.sideToMove();
        de.schliweb.pegasus.core.chess.PieceType[] types = {
            de.schliweb.pegasus.core.chess.PieceType.QUEEN,
            de.schliweb.pegasus.core.chess.PieceType.ROOK,
            de.schliweb.pegasus.core.chess.PieceType.BISHOP,
            de.schliweb.pegasus.core.chess.PieceType.KNIGHT,
        };
        // The pawn is already on the last rank of the board: a piece has to be chosen.
        showPromotionPickerDialog(
                side,
                which -> board.selectPromotion(types[which]),
                null,
                this::showPhysicalPromotionDialog);
    }

    /**
     * Shared promotion picker UI: shows the four promotion pieces as images
     * (queen/rook/bishop/knight, in that order) in the color of the promoting side, rather than a
     * plain text list - both promotion flows only differ in what happens once a piece is picked.
     */
    private void showPromotionPickerDialog(
            Side side,
            java.util.function.IntConsumer onSelected,
            Runnable onCancel,
            Runnable reopen) {
        int[] whiteDrawables = {
            R.drawable.piece_wq, R.drawable.piece_wr, R.drawable.piece_wb, R.drawable.piece_wn
        };
        int[] blackDrawables = {
            R.drawable.piece_bq, R.drawable.piece_br, R.drawable.piece_bb, R.drawable.piece_bn
        };
        int[] drawables = side == Side.WHITE ? whiteDrawables : blackDrawables;

        DialogPromotionBinding dialogBinding = DialogPromotionBinding.inflate(getLayoutInflater());
        dialogBinding.promotionQueen.setImageResource(drawables[0]);
        dialogBinding.promotionRook.setImageResource(drawables[1]);
        dialogBinding.promotionBishop.setImageResource(drawables[2]);
        dialogBinding.promotionKnight.setImageResource(drawables[3]);

        AlertDialog dialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.promotion_title)
                        .setView(dialogBinding.getRoot())
                        .setCancelable(onCancel != null)
                        .show();
        if (onCancel != null) {
            dialog.setOnCancelListener(d -> onCancel.run());
        }
        currentDialog = dialog;
        reopenOnRotation(dialog, reopen);

        View.OnClickListener pick =
                v -> {
                    int which;
                    if (v == dialogBinding.promotionQueen) {
                        which = 0;
                    } else if (v == dialogBinding.promotionRook) {
                        which = 1;
                    } else if (v == dialogBinding.promotionBishop) {
                        which = 2;
                    } else {
                        which = 3;
                    }
                    dialog.dismiss();
                    onSelected.accept(which);
                };
        dialogBinding.promotionQueen.setOnClickListener(pick);
        dialogBinding.promotionRook.setOnClickListener(pick);
        dialogBinding.promotionBishop.setOnClickListener(pick);
        dialogBinding.promotionKnight.setOnClickListener(pick);
    }

    /**
     * Physical occupancy matched several legal moves that aren't a pure promotion choice —
     * structurally near-unreachable with occupancy-only sensing, but handled defensively rather
     * than silently stalling (see PegasusGameBridge.dispatchDetectionResult). Candidates are shown
     * as plain UCI strings; there's no richer identifying detail available.
     */
    private void showAmbiguousMoveDialog(List<String> candidateUcis) {
        String[] items = candidateUcis.toArray(new String[0]);
        currentDialog =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.pegasus_ambiguous_title)
                        .setItems(items, (dialog, which) -> board.selectCandidate(items[which]))
                        .setCancelable(false)
                        .show();
    }

    private void applyHumanMove(Square from, Square to, Piece promotion) {
        if (searchFlow.isPostGameAnalysisRunning()) {
            // The board view may not have heard yet that the analysis locks it.
            refreshBoard();
            return;
        }
        checkClockMoveMade(); // played on the screen: nobody waits for the board
        if (lostOnTime()) {
            refreshBoard();
            return;
        }
        retryStockfishForPlayer();
        boolean wasCapture = game.isCapture(from, to);
        searchFlow.recordMoveQualityBaseline();
        if (!game.applyMove(from, to, promotion)) {
            refreshBoard();
            return;
        }
        setLastMove(from, to);
        playMoveSound(wasCapture);
        scrollMoveHistoryToEnd = true;
        refreshBoard();
        syncPegasusPosition();
        maybeTriggerEngineMove();
    }

    /** Check sound takes priority over move/capture, matching common chess-app UX. */
    private void playMoveSound(boolean wasCapture) {
        // A connected board with a speaker (Chessnut) answers for the move itself, where the
        // pieces are rather than from the phone - and stays silent for an ordinary move.
        // Puzzles leave the board alone, its speaker included.
        if (mode != GameMode.PUZZLE
                && board.playMoveSound(wasCapture, game.isCheck(), game.isCheckmate())) {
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

    // ---- EngineListener ---------------------------------------------------------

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
    public boolean offersHint() {
        // An endgame offers the hint and then is not counted as done (see #endgameHinted).
        return mode == GameMode.ENDGAME || !isDrillMode();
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
        // reply move anyway (#maybeTriggerEngineMove) - EngineSearchFlow evaluates the position
        // right before that search, for the evaluation display and move-quality grading, so a
        // second, redundant search here would be wasted. MAIA doesn't get that for free: Maia's own
        // move-generation never
        // touches this Stockfish instance at all, and its reply is a near-instant single forward
        // pass with no search - without #scheduleMaiaMove's deliberate humanlike pause there'd be
        // no time for a fresh analysis search to produce anything before the position moved on.
        // With that pause now in place there's genuine idle wall-clock time, so this search always
        // runs for MAIA too - which is what lets EngineSearchFlow grade the human's move
        // (blunder/mistake/inaccuracy) in Maia games as well, not just Stockfish ones. The analysis
        // search (1.5s) outlasts #scheduleMaiaMove's pause (max 1.4s), so it is stopped by the next
        // one (started for the post-reply position) before finishing - same "stopped and
        // superseded" pattern already used everywhere else searches chain here, and harmless: the
        // flow grades the move when Maia's reply is applied, from what the search has found by
        // then.
        return mode == GameMode.ENGINE && isEngineDueToMove();
    }

    @Override
    public Side autoMoveSide() {
        return isPairedEngineMode() ? engineSide : null;
    }

    @Override
    public void restoreEngineStrength() {
        if (mode == GameMode.ENGINE) {
            engine.setStrength(engineElo);
        } else if (mode == GameMode.ENDGAME) {
            engine.setFullStrength(); // an endgame is learnt against the best defence
        }
    }

    @Override
    public void onEngineMove(String uci) {
        waitingForEngineMove = false;
        if (uci == null) {
            refreshBoard();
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
        binding.evaluationText.setText(signedPawns(whiteRelativeCp / 100.0));
        noteScore(new MoveNotes.Score(false, whiteRelativeCp));
    }

    @Override
    public void onEvaluationMate(int whiteRelativeMateIn) {
        String side =
                getString(whiteRelativeMateIn >= 0 ? R.string.color_white : R.string.color_black);
        binding.evaluationText.setText(
                getString(R.string.evaluation_mate_format, Math.abs(whiteRelativeMateIn), side));
        noteScore(new MoveNotes.Score(true, whiteRelativeMateIn));
    }

    /** Keeps the score of the position on the board for the move history. */
    private void noteScore(MoveNotes.Score score) {
        if (!isDrillMode() && moveNotes.recordLive(game.moveCount(), score)) {
            updateMoveHistory(false);
        }
    }

    @Override
    public void onPostGameProgress() {
        updateNoteText();
    }

    @Override
    public void onPostGameReport(List<String> uciMoves, List<Integer> evals) {
        showPostGameReport(uciMoves, evals, humanMoves);
        if (!isGameOver()) {
            // The game was still live when the analysis started, and starting it cancelled
            // whatever live engine-move/eval search was in flight. Resume it the same way a new
            // game kicks the engine off: a plain refresh (board interactivity, live eval) plus an
            // explicit engine-move trigger, since the refresh itself never starts one.
            refreshBoard();
            maybeTriggerEngineMove();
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
        updateNoteText();
    }

    @Override
    public void onUciOk() {
        if (destroyed) {
            return;
        }
        if (nnuePath != null) {
            engine.setEvalFile(nnuePath);
        }
        engine.newGame();
    }

    @Override
    public void onReadyOk() {
        if (destroyed) {
            return;
        }
        engineReady = true;
        if (mode == GameMode.ENGINE) {
            engine.setStrength(engineElo);
        }
        if (resumeAnalysisWhenReady) {
            resumeAnalysisWhenReady = false;
            if (!isDrillMode() && game.totalPlyCount() > 0) {
                startGameAnalysis();
                return;
            }
        }
        maybeTriggerEngineMove();
        maybeTriggerAnalysis();
        int hintAt = resumeHintAtMoveCount;
        resumeHintAtMoveCount = -1;
        if (hintAt >= 0 && hintAt == game.moveCount() && mode != GameMode.PUZZLE) {
            searchFlow.requestHint();
        }
        updateHintButtonState();
        updateNoteText();
        updateStatusText(); // no longer "Stockfish is not available" once it is back
    }

    @Override
    public void onBestMove(String bestMoveUci, String ponderUci) {
        if (destroyed) {
            return;
        }
        searchFlow.onBestMove(bestMoveUci);
    }

    @Override
    public void onInfo(String infoLine) {
        if (destroyed) {
            return;
        }
        searchFlow.onInfo(infoLine);
    }

    @Override
    public void onEngineError(Exception error) {
        if (destroyed) {
            return;
        }
        Log.w(TAG, "Stockfish failed", error);
        boolean analysing = searchFlow.isPostGameAnalysisRunning();
        boolean hinting = searchFlow.isWaitingForHint();
        searchFlow.onEngineError();
        stopAskingMaia();
        waitingForEngineMove = false;
        engineReady = false;
        engineFailed = true;
        if (!stockfishRestartedByItself) {
            // The first failure since the player last did something: a fresh process at once,
            // which takes up the analysis or the hint it broke off (onReadyOk). A second one waits
            // for the player, so that a position Stockfish cannot take does not loop.
            stockfishRestartedByItself = true;
            resumeAnalysisWhenReady = analysing;
            resumeHintAtMoveCount = hinting ? game.moveCount() : -1;
            new Handler(Looper.getMainLooper()).post(this::restartEngineIfFailed);
        } else {
            resumeAnalysisWhenReady = false;
            resumeHintAtMoveCount = -1;
        }
        updateHintButtonState();
        updateNoteText();
        refreshBoard();
    }

    /** Whether Stockfish was started anew by itself since the player last did something. */
    private boolean stockfishRestartedByItself;

    /** Whether the game analysis Stockfish's failure broke off starts over once it is ready. */
    private boolean resumeAnalysisWhenReady;

    /** The move count of the position whose hint the failure broke off; -1 if none. */
    private int resumeHintAtMoveCount = -1;

    /**
     * The player did something (a move, Undo, an import, Analyze Game): a failed Stockfish is
     * started anew, and a failure from here on gets its own restart again.
     */
    private void retryStockfishForPlayer() {
        stockfishRestartedByItself = false;
        resumeAnalysisWhenReady = false;
        resumeHintAtMoveCount = -1;
        restartEngineIfFailed();
    }

    /** A fresh engine process after Stockfish failed. */
    private void restartEngineIfFailed() {
        if (!engineFailed || destroyed) {
            return;
        }
        engineFailed = false;
        engineReady = false;
        engine.shutdown();
        startEngine();
    }

    // ---- MaiaEngineListener --------------------------------------------------------

    /**
     * (Re)loads {@link #maiaEngine} from the bundled {@code assets/maia/} model and sets it to
     * {@code rating} - called both when a Maia game starts fresh ({@link #startNewGame}) and when
     * "Continue free play" switches into Maia mode without resetting {@link #game} ({@link
     * #showContinueFreePlayDialog}).
     *
     * <p>Captures the freshly created engine in {@code loadedEngine} and has its listener check
     * it's still the current {@link #maiaEngine} before touching {@link #maiaReady} - if this were
     * called again (e.g. choosing Maia again from "Continue free play") before a slower,
     * now-superseded model finished loading, that engine's belated {@code onReady} must not flip
     * {@link #maiaReady} back on for an engine nobody is going to search with. A fresh listener
     * instance per call (rather than {@code MainActivity} implementing {@link MaiaEngineListener}
     * directly, as it does {@link EngineListener} for the single, long-lived {@link #engine}) is
     * what makes that per-instance check possible at all.
     */
    private void loadMaiaEngine(int rating) {
        if (maiaEngine != null) {
            maiaEngine.shutdown();
        }
        maiaReady = false;
        maiaFailed = false;
        loadedMaiaRating = rating;
        pendingTrainerRequests.clear();
        MaiaEngine loadedEngine = new MaiaEngine(new Handler(Looper.getMainLooper())::post);
        maiaEngine = loadedEngine;
        loadedEngine.setListener(
                new MaiaEngineListener() {
                    @Override
                    public void onReady() {
                        if (destroyed || maiaEngine != loadedEngine) {
                            return;
                        }
                        maiaReady = true;
                        maybeTriggerEngineMove();
                    }

                    @Override
                    public void onTopProbability(float probability) {
                        if (!destroyed && maiaEngine == loadedEngine) {
                            maiaTopProbability = probability;
                        }
                    }

                    @Override
                    public void onBestMove(
                            String bestMoveUci,
                            float winProbability,
                            float drawProbability,
                            float lossProbability) {
                        if (destroyed || maiaEngine != loadedEngine) {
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
                            // Stale: the game moved on (new game/PGN import/...) while this reply
                            // was in flight - discard it rather than applying a move to a position
                            // it no longer matches.
                            return;
                        }
                        if (bestMoveUci == null) {
                            waitingForEngineMove = false;
                            refreshBoard();
                            return;
                        }
                        scheduleMaiaMove(bestMoveUci);
                    }

                    @Override
                    public void onEngineError(Exception error) {
                        if (destroyed) {
                            return;
                        }
                        if (maiaEngine == loadedEngine && !maiaReady) {
                            // The model did not load: the next drill tries again.
                            loadedMaiaRating = -1;
                        }
                        if (maiaEngine == loadedEngine && !pendingTrainerRequests.isEmpty()) {
                            // The drill goes on with the line's move.
                            Log.w(TAG, "Maia could not answer the trainer", error);
                            int requestId = pendingTrainerRequests.removeFirst();
                            trainingFlow.onOpponentMove(requestId, null);
                            return;
                        }
                        Log.w(TAG, "Maia failed", error);
                        waitingForEngineMove = false;
                        if (maiaEngine == loadedEngine) {
                            maiaFailed = true;
                        }
                        refreshBoard();
                    }
                });
        loadedEngine.setElo(rating);
        startMaia(loadedEngine);
    }

    /** Has {@code engineToStart} load the model the app brings along. */
    private void startMaia(MaiaEngine engineToStart) {
        // NCNN reads the model straight from the APK's assets, on the engine's own thread: its
        // 20 MB never pass through the Java heap, where they would not fit a phone with a small
        // heap limit. A model that cannot be read arrives as onEngineError.
        android.content.res.AssetManager assets = getAssets();
        File formerCopy = new File(getNoBackupFilesDir(), "maia");
        engineToStart.startWith(
                () -> {
                    removeFormerMaiaCopy(formerCopy);
                    return de.schliweb.moveapiece.ncnn.NcnnMaiaNetwork.fromAssets(assets);
                });
    }

    /**
     * Earlier versions copied the model out of the APK into {@code folder}, 21 MB that nothing
     * reads any more.
     */
    private static void removeFormerMaiaCopy(File folder) {
        File[] old = folder.listFiles();
        if (old != null) {
            for (File file : old) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
        //noinspection ResultOfMethodCallIgnored
        folder.delete();
    }

    /**
     * Applies Maia's already-computed reply after a short, randomized pause between {@link
     * #MAIA_MOVE_MIN_DELAY_MS} and {@link #MAIA_MOVE_MAX_DELAY_MS} so the opponent doesn't look
     * inhumanly instant next to Stockfish's own fixed think time - filled up to that random target
     * from {@link #maiaRequestStartElapsedMs} (when {@link MaiaEngine#go} was called), not added on
     * top of it, so a slower device's own (still near-instant) inference time doesn't stack with
     * the pause. Skipped (applies immediately) when the Pegasus board is connected, where
     * physically guiding the move there already takes real time of its own. With a clock the pause
     * is Maia's thinking time instead, see {@link MaiaThinkingTime}.
     */
    private void scheduleMaiaMove(String bestMoveUci) {
        stopPendingMaiaMove();
        boolean pegasusConnected = board.getConnectionState() == ConnectionState.CONNECTED;
        long elapsedMs = SystemClock.elapsedRealtime() - maiaRequestStartElapsedMs;
        long targetMs;
        if (hasClock()) {
            targetMs =
                    MaiaThinkingTime.millis(
                            maiaTopProbability,
                            MaiaThinkingTime.openingPly(
                                    game.startFen(), game.startPly(), game.moveCount()),
                            gameClock.control().minutes() * 60_000L,
                            gameClock.remaining(game.sideToMove(), SystemClock.elapsedRealtime()),
                            ThreadLocalRandom.current());
        } else {
            targetMs =
                    pegasusConnected
                            ? 0
                            : ThreadLocalRandom.current()
                                    .nextInt(MAIA_MOVE_MIN_DELAY_MS, MAIA_MOVE_MAX_DELAY_MS + 1);
        }
        long remainingMs = targetMs - elapsedMs;
        if (remainingMs <= 0) {
            finishMaiaMove(bestMoveUci);
            return;
        }
        Runnable action = () -> finishMaiaMove(bestMoveUci);
        pendingMaiaMove = action;
        pendingMaiaMoveHeld = !inFront;
        if (inFront) {
            pendingMaiaMoveDue = SystemClock.elapsedRealtime() + remainingMs;
            maiaMoveHandler.postDelayed(action, remainingMs);
        } else {
            pendingMaiaMoveDue = remainingMs;
        }
    }

    private void finishMaiaMove(String bestMoveUci) {
        pendingMaiaMove = null;
        pendingMaiaMoveHeld = false;
        if (destroyed || maiaSearchGeneration != searchFlow.generation()) {
            // Stale: a new game/PGN import/... reset the game while this pause was running.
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
            maiaMoveHandler.removeCallbacks(pendingMaiaMove);
            pendingMaiaMove = null;
        }
        pendingMaiaMoveHeld = false;
    }

    @Override
    protected void onDestroy() {
        // Before the engines go: dropping the searches still runs the host callbacks, which may
        // talk to them.
        searchFlow.abandonPendingSearches();
        destroyed = true;
        trainingHandler.removeCallbacksAndMessages(null);
        puzzleHandler.removeCallbacksAndMessages(null);
        maiaMoveHandler.removeCallbacksAndMessages(null);
        pendingMaiaMove = null;
        if (currentDialog != null && currentDialog.isShowing()) {
            currentDialog.setOnCancelListener(null);
            currentDialog.setOnDismissListener(null);
            currentDialog.dismiss();
        }
        if (engine != null) {
            engine.shutdown();
        }
        if (maiaEngine != null) {
            maiaEngine.shutdown();
        }
        stopAskingMaia();
        if (boardPhotoFlow != null) {
            boardPhotoFlow.shutdown();
        }
        if (soundPlayer != null) {
            soundPlayer.release();
        }
        if (board != null) {
            board.shutdown();
        }
        super.onDestroy();
    }

    // ---- Opening trainer adapters ---------------------------------------------------------

    /** The Pegasus bridge as {@link TrainingFlow.Board}. */
    private final class TrainingBoardAdapter implements TrainingFlow.Board {
        @Override
        public boolean isConnected() {
            return board.getConnectionState() == ConnectionState.CONNECTED;
        }

        @Override
        public boolean isInSync() {
            return board.isBoardInSync();
        }

        @Override
        public boolean isGuideActive() {
            return board.isGuideActive();
        }

        @Override
        public String trackedFen() {
            return board.trackedFen();
        }

        @Override
        public void guideMove(String uci, boolean showLeds) {
            board.guideEngineMove(uci, showLeds);
        }

        @Override
        public void syncToPosition(String fen) {
            board.syncBoardToPosition(fen);
        }
    }

    /** Screen effects for {@link TrainingFlow}; the delayed book move runs on trainingHandler. */
    private final class TrainingHostAdapter implements TrainingFlow.Host {
        @Override
        public void moveApplied(String uci, boolean wasCapture, boolean withSound) {
            Square from = UciMoves.from(uci);
            Square to = UciMoves.to(uci);
            setLastMove(from, to);
            if (withSound) {
                MainActivity.this.playMoveSound(wasCapture);
            }
            scrollMoveHistoryToEnd = true;
        }

        @Override
        public void playMoveSound(boolean wasCapture) {
            MainActivity.this.playMoveSound(wasCapture);
        }

        @Override
        public void historyRewritten() {
            setLastMove(null, null);
        }

        @Override
        public void refresh() {
            refreshBoard();
        }

        @Override
        public void showTrainingComplete() {
            settings.addSuccess(); // no question for a rating: the line's own dialog comes up
            showTrainingCompleteDialog();
        }

        @Override
        public void scheduleBookMove(Runnable action, long delayMs) {
            trainingHandler.removeCallbacksAndMessages(null);
            trainingHandler.postDelayed(action, delayMs);
        }

        @Override
        public void cancelScheduledBookMove() {
            trainingHandler.removeCallbacksAndMessages(null);
        }

        @Override
        public void progressChanged(TrainingProgress progress) {
            settings.setTrainingProgress(progress);
        }

        @Override
        public boolean requestOpponentMove(int requestId, String bookUci) {
            if (maiaEngine == null || !maiaReady) {
                return false;
            }
            pendingTrainerRequests.addLast(requestId);
            maiaRequestStartElapsedMs = SystemClock.elapsedRealtime();
            maiaEngine.setPosition(game.startFen(), game.toUciMoveList());
            maiaEngine.goFromBook(bookUci);
            return true;
        }

        @Override
        public void lineLeft(String uci) {
            // The flow has dropped its session; the activity's reference still names the side.
            Side trainedSide =
                    trainingSession != null ? trainingSession.humanSide() : engineSide.flip();
            continueAgainstMaiaAfterLineLeft(trainedSide, uci);
        }

        @Override
        public void log(String message) {
            Log.i(TAG, message);
        }
    }

    /**
     * Screen effects for {@link PuzzleFlow}; its pauses run on puzzleHandler. Every view access is
     * guarded: a restored puzzle is resumed before {@link #bindViews}.
     */
    private final class PuzzleHostAdapter implements PuzzleFlow.Host {
        private Runnable pending;

        @Override
        public void moveApplied(String uci, boolean wasCapture) {
            setLastMove(UciMoves.from(uci), UciMoves.to(uci));
            if (binding != null) {
                MainActivity.this.playMoveSound(wasCapture);
            }
            scrollMoveHistoryToEnd = true;
        }

        @Override
        public void historyRewritten() {
            // After a wrong move is taken back, the app's move before it is the last move again.
            String last = game.lastMoveUci();
            if (last == null) {
                setLastMove(null, null);
            } else {
                setLastMove(UciMoves.from(last), UciMoves.to(last));
            }
        }

        @Override
        public void refresh() {
            if (binding != null) {
                refreshBoard();
            }
        }

        @Override
        public void schedule(Runnable action, long delayMs) {
            cancelScheduled();
            pending =
                    () -> {
                        pending = null;
                        action.run();
                    };
            puzzleHandler.postDelayed(pending, delayMs);
        }

        @Override
        public void cancelScheduled() {
            if (pending != null) {
                puzzleHandler.removeCallbacks(pending);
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
            if (solved && !puzzleSession.isPractising()) {
                countSuccess();
                updateRatingHint();
                if (ratingHintUp) {
                    return; // the next puzzle would take the question away; the button moves on
                }
            }
            if (!puzzleSession.advancesByItself(solved)) {
                // Leave the position on the board to look at; the button moves on (after the last
                // practised mistake, back to the game - not by itself).
                return;
            }
            cancelNextPuzzle();
            boolean hasMoreToRead = insightToShow() != null;
            if (hasMoreToRead && isTouchExplorationOn()) {
                return; // however long it is read out, "Next mistake" is there for afterwards
            }
            nextPuzzleRunnable =
                    () -> {
                        nextPuzzleRunnable = null;
                        // Not behind a dialog, and not while the app is in the background: the
                        // trainee would miss it. "Next puzzle" is there for afterwards.
                        boolean dialogOpen = currentDialog != null && currentDialog.isShowing();
                        boolean visible =
                                getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
                        if (mode == GameMode.PUZZLE
                                && puzzleFlow.state() == PuzzleFlow.State.COMPLETE
                                && !dialogOpen
                                && visible) {
                            nextPuzzle();
                        }
                    };
            puzzleHandler.postDelayed(
                    nextPuzzleRunnable,
                    hasMoreToRead ? NEXT_MISTAKE_DELAY_MS : NEXT_PUZZLE_DELAY_MS);
        }
    }
}
