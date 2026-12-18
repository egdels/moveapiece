/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Square;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Control;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Toggle;
import javafx.scene.control.Tooltip;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.text.Text;
import javafx.scene.transform.Transform;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.StringConverter;
import javax.imageio.ImageIO;

/**
 * Carries out a trial's commands (see {@link Trial} and desktop/TRIAL.md): every 50 ms it looks for
 * new lines in {@code <folder>/command} and carries out the next one on the FX thread, as a
 * player's action would be, and it writes what the app shows to {@code <folder>/state}.
 *
 * <p>The commands go through the user interface wherever there is one: board moves are clicks on
 * the board, menu items and buttons are fired, keys are key events sent into the window's scene. A
 * command that opens a modal dialog waits in it as the app's own code does; the trial goes on
 * meanwhile, so the next command can answer the dialog. Each tick runs from {@link
 * Platform#runLater}, never from an animation, so that the app may open such dialogs.
 */
final class TrialDriver {

    private static final Logger LOG = Logger.getLogger(TrialDriver.class.getName());

    private static final long TICK_MS = 50;
    private static final long IDLE_STATE_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final long BEAT_MS = 20;
    private static final long STALL_NANOS = TimeUnit.SECONDS.toNanos(2);
    private static final int RECENT = 8;

    private final Stage main;
    private final GameController controller;
    private final Path folder;
    private final Path commandFile;
    private final Path stateFile;
    private final boolean mac =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");

    /** The command file's lines taken up so far. */
    private int done;

    /** Commands that are still under way, waiting in a modal dialog they opened; newest first. */
    private final Deque<String> running = new ArrayDeque<>();

    /** The key presses of a {@code keys} line still to come, one per tick. */
    private final Deque<Runnable> pendingStrokes = new ArrayDeque<>();

    private String keysLine;
    private final Deque<String> recent = new ArrayDeque<>();
    private final Deque<String> events = new ArrayDeque<>();
    private volatile String lastError = "-";
    private volatile String lastLog = "-";

    /** The piece a {@code move} with a promotion picks once the picker is open; 0 for none. */
    private char pendingPromotion;

    /** Whether that piece is still to be picked: the ticks wait for it. */
    private boolean promotionPickPending;

    private long resumeAtNanos;
    private long lastStateNanos;
    private final AtomicBoolean tickQueued = new AtomicBoolean();

    /** The ticks' schedule; the watchdog notes it if it ever ends. */
    private volatile java.util.concurrent.ScheduledFuture<?> ticking;

    // The watchdog: a beat posted to the FX thread every 20 ms, and how long the longest one
    // waited to be run.
    private final AtomicLong beatPostedNanos = new AtomicLong();
    private volatile long longestWaitNanos;
    private volatile long lastWaitNanos;
    private final AtomicInteger stalls = new AtomicInteger();
    private volatile Thread fxThread;

    private TrialDriver(Stage main, GameController controller) {
        this.main = main;
        this.controller = controller;
        this.folder = Trial.folder();
        this.commandFile = folder.resolve("command");
        this.stateFile = folder.resolve("state");
    }

    /** Starts the trial for the app's window; called on the FX thread before it is shown. */
    static void start(Stage main, GameController controller) {
        new TrialDriver(main, controller).begin();
    }

    private void begin() {
        fxThread = Thread.currentThread();
        try {
            Files.createDirectories(folder);
            write(folder.resolve("pid"), ProcessHandle.current().pid() + "\n");
            // A second run with the same folder goes on after the first one's commands (its
            // state file shows they were carried out) instead of carrying them out again.
            // The count is the state's, not the command file's length: after 'relaunch' the
            // commands written behind it are still to be carried out, by this run.
            if (Files.exists(stateFile)) {
                done = commandsDone(Files.readAllLines(stateFile), readLines().size());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        installLogging();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(
                (thread, error) -> {
                    lastError = "uncaught in " + thread.getName() + ": " + error;
                    if (previous != null) {
                        previous.uncaughtException(thread, error);
                    } else {
                        error.printStackTrace();
                    }
                });
        Window.getWindows()
                .addListener(
                        (ListChangeListener<Window>)
                                change -> {
                                    while (change.next()) {
                                        for (Window window : change.getAddedSubList()) {
                                            Platform.runLater(() -> shown(window));
                                        }
                                        for (Window window : change.getRemoved()) {
                                            event("closed " + describe(window));
                                        }
                                    }
                                });
        ScheduledExecutorService ticker =
                Executors.newSingleThreadScheduledExecutor(
                        runnable -> {
                            Thread thread = new Thread(runnable, "trial-ticker");
                            thread.setDaemon(true);
                            return thread;
                        });
        ticking =
                ticker.scheduleWithFixedDelay(
                        () -> {
                            if (tickQueued.compareAndSet(false, true)) {
                                Platform.runLater(this::tick);
                            }
                        },
                        TICK_MS,
                        TICK_MS,
                        TimeUnit.MILLISECONDS);
        Thread watchdog = new Thread(this::watch, "trial-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private void installLogging() {
        Logger root = Logger.getLogger("");
        try {
            FileHandler file = new FileHandler(folder.resolve("log").toString(), true);
            file.setFormatter(new SimpleFormatter());
            root.addHandler(file);
        } catch (IOException e) {
            lastError = "log file: " + e;
        }
        root.addHandler(
                new Handler() {
                    @Override
                    public void publish(LogRecord entry) {
                        if (entry.getLevel().intValue() >= Level.WARNING.intValue()) {
                            lastLog =
                                    entry.getLevel()
                                            + " "
                                            + entry.getLoggerName()
                                            + ": "
                                            + entry.getMessage()
                                            + (entry.getThrown() == null
                                                    ? ""
                                                    : " (" + entry.getThrown() + ")");
                        }
                    }

                    @Override
                    public void flush() {}

                    @Override
                    public void close() {}
                });
    }

    // ---- The watchdog -----------------------------------------------------------------------

    private void watch() {
        long reportedFor = 0;
        while (true) {
            try {
                Thread.sleep(BEAT_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            java.util.concurrent.ScheduledFuture<?> schedule = ticking;
            if (schedule != null && schedule.isDone()) {
                lastError = "the trial's ticks stopped: no more commands are read";
            }
            long now = System.nanoTime();
            long posted = beatPostedNanos.get();
            if (posted == 0) {
                beatPostedNanos.set(now);
                Platform.runLater(
                        () -> {
                            long wait = System.nanoTime() - now;
                            lastWaitNanos = wait;
                            longestWaitNanos = Math.max(longestWaitNanos, wait);
                            beatPostedNanos.set(0);
                        });
            } else if (now - posted > STALL_NANOS && reportedFor != posted) {
                // The FX thread has not got to a beat for two seconds: keep what it is doing.
                reportedFor = posted;
                stalls.incrementAndGet();
                reportStall(now - posted);
            }
        }
    }

    private void reportStall(long nanos) {
        Thread thread = fxThread;
        StringBuilder text = new StringBuilder();
        text.append("FX thread busy for ")
                .append(TimeUnit.NANOSECONDS.toMillis(nanos))
                .append(" ms\n");
        if (thread != null) {
            // Thread#getStackTrace, not the management API: the packaged app's runtime has no
            // java.management module.
            for (StackTraceElement element : thread.getStackTrace()) {
                text.append("    at ").append(element).append('\n');
            }
        }
        try {
            write(folder.resolve("stall"), text.toString());
        } catch (IOException e) {
            lastError = "stall file: " + e;
        }
    }

    // ---- Ticks ------------------------------------------------------------------------------

    private void tick() {
        // Cleared first: a command waiting in a modal dialog lets the next ticks run meanwhile.
        tickQueued.set(false);
        if (promotionPickPending) {
            return; // a "move ...q" is still under way
        }
        try {
            if (!pendingStrokes.isEmpty()) {
                Runnable stroke = pendingStrokes.poll();
                try {
                    stroke.run();
                    if (pendingStrokes.isEmpty() && keysLine != null) {
                        result(keysLine, "ok");
                        keysLine = null;
                    }
                } catch (RuntimeException e) {
                    pendingStrokes.clear();
                    if (keysLine != null) {
                        result(keysLine, "error: " + e.getMessage());
                        keysLine = null;
                    }
                }
                writeState();
                return;
            }
            long now = System.nanoTime();
            if (now < resumeAtNanos) {
                return;
            }
            List<String> lines = readLines();
            if (done < lines.size()) {
                String line = lines.get(done);
                done++;
                TrialCommand command = TrialCommand.parse(line);
                if (command != null) {
                    carryOut(command, line.strip());
                }
                writeState();
            } else if (now - lastStateNanos > IDLE_STATE_NANOS) {
                writeState();
            }
        } catch (IOException | RuntimeException e) {
            lastError = "trial: " + message(e);
            LOG.log(Level.WARNING, "trial tick failed", e);
        }
    }

    /** The command file's complete lines; a last line still being written is left for later. */
    private List<String> readLines() throws IOException {
        if (!Files.exists(commandFile)) {
            return List.of();
        }
        String text = Files.readString(commandFile, StandardCharsets.UTF_8);
        int end = text.lastIndexOf('\n');
        if (end < 0) {
            return List.of();
        }
        return Arrays.asList(text.substring(0, end).split("\r?\n", -1));
    }

    private void carryOut(TrialCommand command, String line) {
        running.push(line);
        try {
            String outcome = execute(command, line);
            if (!line.equals(keysLine)) {
                result(line, outcome == null ? "ok" : outcome);
            }
        } catch (TrialException | RuntimeException e) {
            result(line, "error: " + message(e));
        } finally {
            running.remove(line);
        }
    }

    private void result(String line, String outcome) {
        String entry = line + " -> " + outcome;
        if (outcome.startsWith("error")) {
            lastError = entry;
        }
        recent.addLast(entry);
        while (recent.size() > RECENT) {
            recent.removeFirst();
        }
    }

    private static String message(Exception e) {
        return e instanceof TrialException ? e.getMessage() : e.toString();
    }

    /** A command that cannot be carried out, with the reason for the state file. */
    private static final class TrialException extends Exception {
        private static final long serialVersionUID = 1L;

        TrialException(String message) {
            super(message);
        }
    }

    // ---- The commands -----------------------------------------------------------------------

    private String execute(TrialCommand command, String line) throws TrialException {
        switch (command.verb()) {
            case "move" -> {
                requireReachable(main);
                TrialCommand.BoardMove move = TrialCommand.parseMove(command.argument());
                if (move == null) {
                    throw new TrialException("not a move: " + command.argument());
                }
                return move(move);
            }
            case "tap" -> {
                requireReachable(main);
                tap(square(command.argument()));
                return null;
            }
            case "drag" -> {
                List<String> words = command.words();
                if (words.size() != 2) {
                    throw new TrialException("drag <from> <to>");
                }
                requireReachable(main);
                drag(square(words.get(0)), square(words.get(1)));
                return null;
            }
            case "promote" -> {
                promote(command.argument().isEmpty() ? 'q' : command.argument().charAt(0));
                return null;
            }
            case "menu" -> {
                requireReachable(main);
                return menu(command.menuPath());
            }
            case "click" -> {
                TrialCommand.Addressed a = command.addressed(1);
                Window window = findWindow(a.window());
                requireReachable(window);
                Node node = findNode(window, a.field(0));
                click(node);
                return "clicked " + describe(node);
            }
            case "rightclick" -> {
                TrialCommand.Addressed a = command.addressed(1);
                Node node = findNode(reachable(a.window()), a.field(0));
                mouseClick(node, center(node), MouseButton.SECONDARY);
                return "right-clicked " + describe(node);
            }
            case "doubleclick" -> {
                TrialCommand.Addressed a = command.addressed(1);
                Node node = findNode(reachable(a.window()), a.field(0));
                mouseClick(node, center(node), MouseButton.PRIMARY);
                mouseEvent(
                        node,
                        center(node),
                        MouseEvent.MOUSE_CLICKED,
                        MouseButton.PRIMARY,
                        2,
                        false,
                        true);
                return "double-clicked " + describe(node);
            }
            case "set" -> {
                TrialCommand.Addressed a = command.addressed(2);
                Node node = findNode(reachable(a.window()), a.field(0));
                return set(node, a.field(1));
            }
            case "focus" -> {
                TrialCommand.Addressed a = command.addressed(1);
                Node node = findNode(reachable(a.window()), a.field(0));
                node.requestFocus();
                return "focus on " + describe(node);
            }
            case "keys" -> {
                TrialCommand.Addressed a = command.addressed(1);
                List<TrialKeys.Stroke> strokes;
                try {
                    strokes = TrialKeys.parse(a.field(0), mac);
                } catch (IllegalArgumentException e) {
                    throw new TrialException(e.getMessage());
                }
                String window = a.window();
                reachable(window); // fails now if there is no such window, or it is blocked
                for (TrialKeys.Stroke stroke : strokes) {
                    pendingStrokes.add(
                            () -> {
                                try {
                                    press(findWindow(window), stroke);
                                } catch (TrialException e) {
                                    throw new IllegalStateException(e.getMessage(), e);
                                }
                            });
                }
                keysLine = line;
                return null;
            }
            case "answer" -> {
                TrialCommand.Addressed a = command.addressed(1);
                return answer(a.window(), a.field(0));
            }
            case "nextfile" -> {
                File file = resolve(command.argument()).toFile();
                Trial.setNextFile(file);
                return "the next file chooser returns " + file;
            }
            case "endgame" -> {
                String[] words = command.argument().trim().split("\\s+", 2);
                return controller.trialEndgame(words[0], words.length > 1 ? words[1] : null);
            }
            case "nofile" -> {
                Trial.setNextFile(null);
                return "the next file chooser is cancelled";
            }
            case "close" -> {
                Window window = reachable(command.argument());
                Event.fireEvent(window, new WindowEvent(window, WindowEvent.WINDOW_CLOSE_REQUEST));
                return window.isShowing() ? "still open (the close was refused)" : "closed";
            }
            case "minimize", "unminimize" -> {
                if (!(findWindow(command.argument()) instanceof Stage stage)) {
                    throw new TrialException("not a stage: " + command.argument());
                }
                stage.setIconified(command.verb().equals("minimize"));
                return stage.isIconified() ? "minimized" : "not minimized";
            }
            case "resize" -> {
                TrialCommand.NameAndSize size = TrialCommand.parseNameAndSize(command.argument());
                if (size == null) {
                    throw new TrialException("resize <window> <width> <height>");
                }
                Window window = findWindow(size.name());
                Scene scene = window.getScene();
                window.setWidth(size.width() + window.getWidth() - scene.getWidth());
                window.setHeight(size.height() + window.getHeight() - scene.getHeight());
                return "content " + (int) scene.getWidth() + "x" + (int) scene.getHeight();
            }
            case "shot" -> {
                TrialCommand.NameAndFile shot = TrialCommand.parseNameAndFile(command.argument());
                if (shot == null) {
                    throw new TrialException("shot <window> <file.png>");
                }
                return shot(findWindow(shot.name()), resolve(shot.file()));
            }
            case "tree" -> {
                String argument = command.argument();
                int bar = argument.lastIndexOf('|');
                String window = bar < 0 ? argument : argument.substring(0, bar);
                String file = bar < 0 ? "tree.txt" : argument.substring(bar + 1).strip();
                return tree(findWindow(window.strip()), resolve(file));
            }
            case "sleep" -> {
                try {
                    resumeAtNanos =
                            System.nanoTime()
                                    + TimeUnit.MILLISECONDS.toNanos(
                                            Long.parseLong(command.argument()));
                } catch (NumberFormatException e) {
                    throw new TrialException("sleep <milliseconds>");
                }
                return null;
            }
            case "watchdog" -> {
                longestWaitNanos = 0;
                stalls.set(0);
                return "the longest wait starts over";
            }
            case "relaunch" -> {
                return relaunch(command.argument().isEmpty() ? null : command.argument());
            }
            case "quit" -> {
                result(line, "quitting");
                writeState();
                Platform.exit();
                return "quitting";
            }
            case "appearance" ->
                    throw new TrialException("the desktop app has no dark mode or appearance");
            case "state" -> {
                return null;
            }
            default -> throw new TrialException("unknown command " + command.verb());
        }
    }

    // ---- The board --------------------------------------------------------------------------

    private static Square square(String text) throws TrialException {
        if (!TrialCommand.isSquare(text)) {
            throw new TrialException("not a square: " + text);
        }
        return Square.fromValue(text.strip().toUpperCase(Locale.ROOT));
    }

    private String move(TrialCommand.BoardMove move) throws TrialException {
        BoardCanvas board = controller.trialBoard();
        Square from = square(move.from());
        Square to = square(move.to());
        if (!board.isInteractive()) {
            throw new TrialException("the board takes no moves now");
        }
        tap(from);
        if (board.selected() != from) {
            throw new TrialException(
                    "no piece of the side to move on " + move.from() + " (nothing selected)");
        }
        pendingPromotion = move.promotion();
        try {
            tap(to);
        } finally {
            pendingPromotion = 0;
        }
        return null;
    }

    /** A click on {@code square} of the main board, where a player would click. */
    private void tap(Square square) {
        BoardCanvas board = controller.trialBoard();
        mouseClick(board, board.centerOf(square), MouseButton.PRIMARY);
    }

    /**
     * A drag as the mouse makes it: pressed on one square, dragged, released on the other, and the
     * click JavaFX adds when press and release are on the same node.
     */
    private void drag(Square from, Square to) {
        BoardCanvas board = controller.trialBoard();
        Point2D start = board.centerOf(from);
        Point2D end = board.centerOf(to);
        Point2D middle = start.midpoint(end);
        mouseEvent(board, start, MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, 1, true, true);
        mouseEvent(board, middle, MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, 0, true, false);
        mouseEvent(board, end, MouseEvent.MOUSE_DRAGGED, MouseButton.PRIMARY, 0, true, false);
        mouseEvent(board, end, MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, 1, false, false);
        mouseEvent(board, end, MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1, false, false);
    }

    private boolean isPromotionWindow(Window window) {
        return window instanceof Stage stage
                && Messages.get("promotion_title").equals(stage.getTitle());
    }

    /** Picks {@code letter}'s piece in the open promotion picker. */
    private void promote(char letter) throws TrialException {
        String key =
                switch (Character.toLowerCase(letter)) {
                    case 'q' -> "promotion_queen";
                    case 'r' -> "promotion_rook";
                    case 'b' -> "promotion_bishop";
                    case 'n' -> "promotion_knight";
                    default -> throw new TrialException("promote q|r|b|n");
                };
        for (Window window : showingWindows()) {
            if (isPromotionWindow(window)) {
                for (Node node : visibleNodes(window.getScene().getRoot())) {
                    if (node instanceof Button button
                            && Messages.get(key).equals(button.getAccessibleText())) {
                        button.fire();
                        return;
                    }
                }
            }
        }
        throw new TrialException("no promotion picker is open");
    }

    // ---- Mouse and keys ---------------------------------------------------------------------

    private static Point2D center(Node node) {
        Bounds bounds = node.getLayoutBounds();
        return new Point2D(bounds.getCenterX(), bounds.getCenterY());
    }

    /** Pressed, released and clicked at {@code local} (the node's coordinates). */
    private static void mouseClick(Node node, Point2D local, MouseButton button) {
        mouseEvent(node, local, MouseEvent.MOUSE_PRESSED, button, 1, true, true);
        mouseEvent(node, local, MouseEvent.MOUSE_RELEASED, button, 1, false, true);
        mouseEvent(node, local, MouseEvent.MOUSE_CLICKED, button, 1, false, true);
    }

    private static void mouseEvent(
            Node node,
            Point2D local,
            javafx.event.EventType<MouseEvent> type,
            MouseButton button,
            int clicks,
            boolean down,
            boolean still) {
        Point2D scene = node.localToScene(local);
        Point2D screen = node.localToScreen(local);
        if (screen == null) {
            screen = scene;
        }
        boolean primary = button == MouseButton.PRIMARY;
        boolean secondary = button == MouseButton.SECONDARY;
        MouseEvent event =
                new MouseEvent(
                        type,
                        scene.getX(),
                        scene.getY(),
                        screen.getX(),
                        screen.getY(),
                        button,
                        clicks,
                        false,
                        false,
                        false,
                        false,
                        primary && down,
                        false,
                        secondary && down,
                        false,
                        false,
                        false,
                        secondary && type == MouseEvent.MOUSE_PRESSED,
                        still,
                        new PickResult(node, scene.getX(), scene.getY()));
        Event.fireEvent(node, event);
    }

    /** One key press into the window's focused node: pressed, typed (if it types) and released. */
    private static void press(Window window, TrialKeys.Stroke stroke) {
        Scene scene = window.getScene();
        fireKey(
                scene,
                new KeyEvent(
                        KeyEvent.KEY_PRESSED,
                        KeyEvent.CHAR_UNDEFINED,
                        stroke.text(),
                        KeyCode.valueOf(stroke.code()),
                        stroke.shift(),
                        stroke.control(),
                        stroke.alt(),
                        stroke.meta()));
        if (!stroke.text().isEmpty()) {
            fireKey(
                    scene,
                    new KeyEvent(
                            KeyEvent.KEY_TYPED,
                            stroke.text(),
                            "",
                            KeyCode.UNDEFINED,
                            stroke.shift(),
                            stroke.control(),
                            stroke.alt(),
                            stroke.meta()));
        }
        fireKey(
                scene,
                new KeyEvent(
                        KeyEvent.KEY_RELEASED,
                        KeyEvent.CHAR_UNDEFINED,
                        stroke.text(),
                        KeyCode.valueOf(stroke.code()),
                        stroke.shift(),
                        stroke.control(),
                        stroke.alt(),
                        stroke.meta()));
    }

    private static void fireKey(Scene scene, KeyEvent event) {
        Node focus = scene.getFocusOwner();
        if (focus != null) {
            Event.fireEvent(focus, event);
        } else {
            Event.fireEvent(scene, event);
        }
    }

    // ---- Controls ---------------------------------------------------------------------------

    private void click(Node node) throws TrialException {
        if (node.isDisabled()) {
            throw new TrialException(describe(node) + " is disabled");
        }
        if (node instanceof ButtonBase button) {
            // As a click does: a button that takes the focus gets it, then it acts.
            if (button.isFocusTraversable()) {
                button.requestFocus();
            }
            button.fire();
            return;
        }
        mouseClick(node, center(node), MouseButton.PRIMARY);
    }

    private String set(Node node, String value) throws TrialException {
        if (node.isDisabled()) {
            throw new TrialException(describe(node) + " is disabled");
        }
        if (node instanceof Slider slider) {
            double number;
            try {
                number = Double.parseDouble(value);
            } catch (NumberFormatException e) {
                throw new TrialException("not a number: " + value);
            }
            // As a drag does: the value changes while the thumb moves, then the drag ends.
            slider.setValueChanging(true);
            slider.setValue(number);
            slider.setValueChanging(false);
            return "slider at " + slider.getValue();
        }
        if (node instanceof CheckBox || node instanceof Toggle) {
            boolean wanted = isTrue(value);
            boolean selected =
                    node instanceof CheckBox box ? box.isSelected() : ((Toggle) node).isSelected();
            if (selected != wanted) {
                click(node);
            }
            return describe(node) + (wanted ? " on" : " off");
        }
        if (node instanceof TextInputControl field) {
            field.requestFocus();
            field.setText(value);
            field.positionCaret(value.length());
            return "text set";
        }
        if (node instanceof ComboBox<?> combo) {
            int index = itemIndex(combo.getItems(), combo.getConverter(), value, null);
            combo.getSelectionModel().select(index);
            return "chose " + combo.getValue();
        }
        if (node instanceof ChoiceBox<?> choice) {
            int index = itemIndex(choice.getItems(), choice.getConverter(), value, null);
            choice.getSelectionModel().select(index);
            return "chose " + choice.getValue();
        }
        if (node instanceof ListView<?> list) {
            int index = itemIndex(list.getItems(), null, value, list);
            list.getSelectionModel().select(index);
            list.scrollTo(index);
            return "selected row " + index;
        }
        throw new TrialException("cannot set " + describe(node));
    }

    private static boolean isTrue(String value) {
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "true", "on", "yes", "1", "checked" -> true;
            default -> false;
        };
    }

    /**
     * The index of the item shown as {@code value} (or {@code #n}, from 0): by the converter's
     * text, a list's cell text where the cell is shown, or the item's own text.
     */
    @SuppressWarnings("unchecked")
    private <T> int itemIndex(
            List<T> items, StringConverter<?> converter, String value, ListView<?> list)
            throws TrialException {
        if (value.startsWith("#")) {
            try {
                int index = Integer.parseInt(value.substring(1).strip());
                if (index >= 0 && index < items.size()) {
                    return index;
                }
            } catch (NumberFormatException e) {
                // falls through to the error below
            }
            throw new TrialException("no row " + value + " of " + items.size());
        }
        Map<Integer, String> cellTexts = new HashMap<>();
        if (list != null) {
            for (Node cell : list.lookupAll(".list-cell")) {
                if (cell instanceof ListCell<?> listCell
                        && listCell.getIndex() >= 0
                        && listCell.getText() != null) {
                    cellTexts.put(listCell.getIndex(), listCell.getText());
                }
            }
        }
        Set<String> wanted = TrialText.wanted(value);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < items.size(); i++) {
                List<String> shown = new ArrayList<>();
                Object item = items.get(i);
                if (converter != null) {
                    shown.add(((StringConverter<Object>) converter).toString(item));
                }
                if (cellTexts.containsKey(i)) {
                    shown.add(cellTexts.get(i));
                }
                shown.add(String.valueOf(item));
                for (String text : shown) {
                    if (pass == 0
                            ? TrialText.matches(text, wanted)
                            : TrialText.startsWith(text, wanted)) {
                        return i;
                    }
                }
            }
        }
        throw new TrialException("no item " + value + " among " + items.size());
    }

    // ---- Menus ------------------------------------------------------------------------------

    /** The menus the trial can reach: the app's button menus, control context menus, menu bars. */
    private Map<String, List<MenuItem>> menus() {
        Map<String, List<MenuItem>> menus = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, ContextMenu> menu : controller.trialMenus().entrySet()) {
            // As before the menu shows: its items' enabled states are brought up to date.
            ContextMenu contextMenu = menu.getValue();
            if (contextMenu.getOnShowing() != null) {
                contextMenu
                        .getOnShowing()
                        .handle(new WindowEvent(contextMenu, WindowEvent.WINDOW_SHOWING));
            }
            menus.put(menu.getKey(), contextMenu.getItems());
        }
        for (Window window : showingWindows()) {
            if (window.getScene() == null) {
                continue;
            }
            for (Node node : visibleNodes(window.getScene().getRoot())) {
                if (node instanceof MenuBar bar) {
                    for (Menu menu : bar.getMenus()) {
                        menus.put(menu.getText(), menu.getItems());
                    }
                } else if (node instanceof MenuButton button) {
                    menus.put(TrialText.label(button), button.getItems());
                } else if (node instanceof Control control && control.getContextMenu() != null) {
                    menus.put(TrialText.label(control), control.getContextMenu().getItems());
                }
            }
        }
        return menus;
    }

    private String menu(List<String> path) throws TrialException {
        if (path.isEmpty()) {
            throw new TrialException("menu <item> or menu <menu> > <item>");
        }
        Map<String, List<MenuItem>> menus = menus();
        List<MenuItem> items = null;
        List<String> rest = path;
        if (path.size() > 1) {
            Set<String> wanted = TrialText.wanted(path.get(0));
            for (Map.Entry<String, List<MenuItem>> menu : menus.entrySet()) {
                if (TrialText.matches(menu.getKey(), wanted)) {
                    items = menu.getValue();
                    rest = path.subList(1, path.size());
                    break;
                }
            }
        }
        MenuItem item = null;
        if (items != null) {
            item = find(items, rest);
        } else {
            for (List<MenuItem> menuItems : menus.values()) {
                item = find(menuItems, path);
                if (item != null) {
                    break;
                }
            }
        }
        if (item == null) {
            throw new TrialException(
                    "no menu item " + String.join(" > ", path) + "; " + menuList(menus));
        }
        if (item instanceof Menu) {
            throw new TrialException(item.getText() + " is a submenu");
        }
        if (item.isDisable()) {
            throw new TrialException(item.getText() + " is disabled");
        }
        if (item instanceof CheckMenuItem check) {
            check.setSelected(!check.isSelected());
        }
        item.fire();
        return "chose " + item.getText();
    }

    private static MenuItem find(List<MenuItem> items, List<String> path) {
        Set<String> wanted = TrialText.wanted(path.get(0));
        for (int pass = 0; pass < 2; pass++) {
            for (MenuItem item : items) {
                String text = item.getText();
                boolean hit =
                        (item.getId() != null && path.get(0).equals("#" + item.getId()))
                                || (text != null
                                        && (pass == 0
                                                ? TrialText.matches(text, wanted)
                                                : TrialText.startsWith(text, wanted)));
                if (!hit) {
                    continue;
                }
                if (path.size() == 1) {
                    return item;
                }
                if (item instanceof Menu menu) {
                    MenuItem below = find(menu.getItems(), path.subList(1, path.size()));
                    if (below != null) {
                        return below;
                    }
                }
            }
        }
        // Not at this level: the item may be in a submenu.
        if (path.size() == 1) {
            for (MenuItem item : items) {
                if (item instanceof Menu menu) {
                    MenuItem below = find(menu.getItems(), path);
                    if (below != null) {
                        return below;
                    }
                }
            }
        }
        return null;
    }

    private static String menuList(Map<String, List<MenuItem>> menus) {
        StringBuilder text = new StringBuilder("menus:");
        for (Map.Entry<String, List<MenuItem>> menu : menus.entrySet()) {
            text.append(" [").append(menu.getKey()).append(":");
            for (MenuItem item : menu.getValue()) {
                if (item.getText() != null) {
                    text.append(" \"").append(item.getText()).append('"');
                    if (item.isDisable()) {
                        text.append(" (disabled)");
                    }
                }
            }
            text.append(']');
        }
        return text.toString();
    }

    // ---- Dialogs ----------------------------------------------------------------------------

    private static DialogPane dialogPane(Window window) {
        if (window.getScene() == null) {
            return null;
        }
        Parent root = window.getScene().getRoot();
        if (root instanceof DialogPane pane) {
            return pane;
        }
        return root.lookup(".dialog-pane") instanceof DialogPane pane ? pane : null;
    }

    /** JavaFX's own dialog buttons by their English names, whatever language they are shown in. */
    private static final Map<String, ButtonType> BUTTON_TYPES =
            Map.of(
                    "ok", ButtonType.OK,
                    "cancel", ButtonType.CANCEL,
                    "yes", ButtonType.YES,
                    "no", ButtonType.NO,
                    "close", ButtonType.CLOSE,
                    "apply", ButtonType.APPLY,
                    "finish", ButtonType.FINISH,
                    "next", ButtonType.NEXT,
                    "previous", ButtonType.PREVIOUS);

    private String answer(String windowName, String buttonName) throws TrialException {
        Window window = windowName == null ? topmostDialog() : findWindow(windowName);
        DialogPane pane = dialogPane(window);
        if (pane == null) {
            click(findNode(window, buttonName));
            return "clicked " + buttonName + " in " + describe(window);
        }
        Set<String> wanted = TrialText.wanted(buttonName);
        ButtonType english = BUTTON_TYPES.get(TrialText.normalize(buttonName));
        List<String> names = new ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            for (ButtonType type : pane.getButtonTypes()) {
                Node node = pane.lookupButton(type);
                if (!(node instanceof Button button)) {
                    continue;
                }
                names.add(button.getText());
                boolean hit =
                        type == english
                                || (pass == 0
                                        ? TrialText.matches(button.getText(), wanted)
                                        : TrialText.startsWith(button.getText(), wanted));
                if (hit) {
                    if (button.isDisabled()) {
                        throw new TrialException(button.getText() + " is disabled");
                    }
                    button.fire();
                    return "answered " + button.getText();
                }
            }
        }
        throw new TrialException(
                "no button " + buttonName + " in " + describe(window) + ": " + names);
    }

    // ---- Windows ----------------------------------------------------------------------------

    private static List<Window> showingWindows() {
        List<Window> windows = new ArrayList<>();
        for (Window window : Window.getWindows()) {
            if (window.isShowing()) {
                windows.add(window);
            }
        }
        return windows;
    }

    /** The window shown last that is not a popup: a dialog in front of the main window. */
    private Window topmost() {
        List<Window> windows = showingWindows();
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (windows.get(i) instanceof Stage) {
                return windows.get(i);
            }
        }
        return main;
    }

    private Window topmostDialog() throws TrialException {
        List<Window> windows = showingWindows();
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (dialogPane(windows.get(i)) != null) {
                return windows.get(i);
            }
        }
        Window top = topmost();
        if (top == main) {
            throw new TrialException("no dialog is open");
        }
        return top;
    }

    /** {@link #findWindow}, refused while a modal dialog keeps the player from it. */
    private Window reachable(String name) throws TrialException {
        Window window = findWindow(name);
        requireReachable(window);
        return window;
    }

    /**
     * Refuses a command for {@code window} while a modal dialog it is not part of is open: a player
     * cannot click a menu or the board behind it either. The dialog is to be answered first.
     */
    private void requireReachable(Window window) throws TrialException {
        for (Window other : showingWindows()) {
            if (other == window
                    || !(other instanceof Stage stage)
                    || stage.getModality() == javafx.stage.Modality.NONE
                    || ownedBy(window, other)) {
                continue;
            }
            boolean blocks =
                    stage.getModality() == javafx.stage.Modality.APPLICATION_MODAL
                            || ownedBy(other, window);
            if (blocks) {
                throw new TrialException(
                        "the modal window \""
                                + stage.getTitle()
                                + "\" is open; answer or close it first");
            }
        }
    }

    /** Whether {@code window} belongs to {@code owner}: owned by it, directly or further down. */
    private static boolean ownedBy(Window window, Window owner) {
        for (Window w = ownerOf(window); w != null; w = ownerOf(w)) {
            if (w == owner) {
                return true;
            }
        }
        return false;
    }

    private static Window ownerOf(Window window) {
        if (window instanceof Stage stage) {
            return stage.getOwner();
        }
        if (window instanceof PopupWindow popup) {
            return popup.getOwnerWindow();
        }
        return null;
    }

    /**
     * The window {@code name} means: empty or {@code top} for the topmost, {@code main}, {@code #n}
     * (as numbered in the state file), {@code popup} for the newest popup, or a title (as shown or
     * in English, exactly or its beginning).
     */
    private Window findWindow(String name) throws TrialException {
        if (name == null || name.isBlank() || name.equalsIgnoreCase("top")) {
            return topmost();
        }
        String stripped = name.strip();
        if (stripped.equalsIgnoreCase("main")) {
            return main;
        }
        List<Window> windows = showingWindows();
        if (stripped.startsWith("#")) {
            try {
                return windows.get(Integer.parseInt(stripped.substring(1)));
            } catch (NumberFormatException | IndexOutOfBoundsException e) {
                throw new TrialException("no window " + stripped + "; " + windowList());
            }
        }
        if (stripped.equalsIgnoreCase("popup") || stripped.equalsIgnoreCase("menu")) {
            for (int i = windows.size() - 1; i >= 0; i--) {
                if (windows.get(i) instanceof PopupWindow) {
                    return windows.get(i);
                }
            }
        }
        Set<String> wanted = TrialText.wanted(stripped);
        // The title exactly, then its beginning, then a part of it ("Help" for "MoveAPiece Help").
        for (int pass = 0; pass < 3; pass++) {
            for (int i = windows.size() - 1; i >= 0; i--) {
                if (windows.get(i) instanceof Stage stage && stage.getTitle() != null) {
                    boolean hit =
                            switch (pass) {
                                case 0 -> TrialText.matches(stage.getTitle(), wanted);
                                case 1 -> TrialText.startsWith(stage.getTitle(), wanted);
                                default -> TrialText.contains(stage.getTitle(), wanted);
                            };
                    if (hit) {
                        return stage;
                    }
                }
            }
        }
        throw new TrialException("no window " + stripped + "; " + windowList());
    }

    private String windowList() {
        StringBuilder text = new StringBuilder("windows:");
        List<Window> windows = showingWindows();
        for (int i = 0; i < windows.size(); i++) {
            text.append(" #").append(i).append(' ').append(describe(windows.get(i)));
        }
        return text.toString();
    }

    private String describe(Window window) {
        String kind;
        String title = "";
        if (window == main) {
            kind = "main";
        } else if (window instanceof ContextMenu) {
            kind = "menu";
        } else if (window instanceof Tooltip) {
            kind = "tooltip";
        } else if (window instanceof PopupWindow) {
            kind = "popup";
        } else if (dialogPane(window) != null) {
            kind = "dialog";
        } else {
            kind = "window";
        }
        if (window instanceof Stage stage) {
            title = " \"" + stage.getTitle() + "\"";
            if (stage.getModality() != javafx.stage.Modality.NONE) {
                kind += " modal";
            }
        }
        Scene scene = window.getScene();
        String size =
                scene == null ? "" : " " + (int) scene.getWidth() + "x" + (int) scene.getHeight();
        return kind + title + size + (window.isFocused() ? " focused" : "");
    }

    private void shown(Window window) {
        if (!window.isShowing()) {
            return;
        }
        event("opened " + describe(window) + texts(window, 300));
        if (Trial.isBackground() && window instanceof Stage stage) {
            stage.toBack();
        }
        if (pendingPromotion != 0 && isPromotionWindow(window)) {
            char piece = pendingPromotion;
            pendingPromotion = 0;
            // The move is not done until the piece is picked: no other command runs before.
            promotionPickPending = true;
            Platform.runLater(
                    () -> {
                        try {
                            promote(piece);
                        } catch (TrialException e) {
                            lastError = e.getMessage();
                        } finally {
                            promotionPickPending = false;
                        }
                    });
        }
    }

    private void event(String text) {
        events.addLast(text);
        while (events.size() > RECENT) {
            events.removeFirst();
        }
    }

    // ---- Nodes ------------------------------------------------------------------------------

    /** The nodes of a tree that are shown, depth first; a hidden node hides what is below it. */
    private static List<Node> visibleNodes(Node root) {
        List<Node> nodes = new ArrayList<>();
        collect(root, nodes);
        return nodes;
    }

    private static void collect(Node node, List<Node> nodes) {
        if (node == null || !node.isVisible()) {
            return;
        }
        nodes.add(node);
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, nodes);
            }
        }
    }

    /**
     * The node {@code spec} means in {@code window} (see {@link TrialCommand#parseTarget}): an id,
     * a {@code Type:n}, or a text (shown text, accessible text, tooltip or prompt; as shown, in
     * English or as {@code @key}), exact matches before beginnings.
     */
    private Node findNode(Window window, String spec) throws TrialException {
        TrialCommand.Target target = TrialCommand.parseTarget(spec);
        String name = target.name();
        if (name.isEmpty()) {
            throw new TrialException("nothing named to find");
        }
        List<Node> nodes = visibleNodes(window.getScene().getRoot());
        List<Node> hits = new ArrayList<>();
        java.util.regex.Matcher typed =
                java.util.regex.Pattern.compile("([A-Za-z]+):(\\d+)").matcher(name);
        if (name.startsWith("#")) {
            for (Node node : nodes) {
                if (name.substring(1).equals(node.getId())) {
                    hits.add(node);
                }
            }
        } else if (typed.matches()) {
            List<Node> ofType = new ArrayList<>();
            for (Node node : nodes) {
                if (isOfType(node, typed.group(1))) {
                    ofType.add(node);
                }
            }
            int index = Integer.parseInt(typed.group(2));
            if (index < ofType.size()) {
                return ofType.get(index);
            }
        } else {
            Set<String> wanted = TrialText.wanted(name);
            for (int pass = 0; pass < 2 && hits.isEmpty(); pass++) {
                for (Node node : nodes) {
                    for (String text : TrialText.names(node)) {
                        if (pass == 0
                                ? TrialText.matches(text, wanted)
                                : TrialText.startsWith(text, wanted)) {
                            hits.add(node);
                            break;
                        }
                    }
                }
            }
        }
        if (hits.size() < target.index()) {
            throw new TrialException(
                    "nothing named " + spec + " in " + describe(window) + " (see tree)");
        }
        return hits.get(target.index() - 1);
    }

    private static boolean isOfType(Node node, String type) {
        for (Class<?> c = node.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getSimpleName().equalsIgnoreCase(type)) {
                return true;
            }
        }
        return false;
    }

    private static String describe(Node node) {
        String label = TrialText.label(node);
        return node.getClass().getSimpleName() + (label.isEmpty() ? "" : " \"" + label + "\"");
    }

    /** The texts a window shows, joined, for the state file; at most {@code limit} characters. */
    private static String texts(Window window, int limit) {
        if (window.getScene() == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        Set<String> seen = new LinkedHashSet<>();
        for (Node node : visibleNodes(window.getScene().getRoot())) {
            String shown = null;
            if (node instanceof Labeled labeled) {
                shown = labeled.getText();
            } else if (node instanceof TextInputControl field) {
                shown = field.getText();
            } else if (node instanceof Text plain
                    && !(node.getParent() instanceof Labeled)
                    && !plain.getClass().getSimpleName().equals("LabeledText")) {
                shown = plain.getText();
            }
            if (shown != null && !shown.isBlank() && seen.add(shown.strip())) {
                if (text.length() > 0) {
                    text.append(" / ");
                }
                text.append(shown.strip().replace('\n', ' '));
            }
        }
        if (text.length() > limit) {
            text.setLength(limit);
            text.append("...");
        }
        return text.length() == 0 ? "" : ": " + text;
    }

    // ---- Shots and trees --------------------------------------------------------------------

    private static String shot(Window window, Path file) throws TrialException {
        Scene scene = window.getScene();
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setTransform(
                Transform.scale(window.getOutputScaleX(), window.getOutputScaleY()));
        parameters.setFill(scene.getFill());
        // Exactly the window's content: a root with a shadow would otherwise add a margin.
        parameters.setViewport(
                new javafx.geometry.Rectangle2D(
                        0,
                        0,
                        Math.ceil(scene.getWidth() * window.getOutputScaleX()),
                        Math.ceil(scene.getHeight() * window.getOutputScaleY())));
        WritableImage image = scene.getRoot().snapshot(parameters, null);
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        int[] pixels = new int[width * height];
        image.getPixelReader()
                .getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        picture.setRGB(0, 0, width, height, pixels, 0, width);
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            ImageIO.write(picture, "png", file.toFile());
        } catch (IOException e) {
            throw new TrialException("cannot write " + file + ": " + e.getMessage());
        }
        return "wrote " + file + " (" + width + "x" + height + ")";
    }

    private String tree(Window window, Path file) throws TrialException {
        StringBuilder text = new StringBuilder();
        text.append(describe(window)).append('\n');
        dump(window.getScene().getRoot(), 1, text);
        try {
            write(file, text.toString());
        } catch (IOException e) {
            throw new TrialException("cannot write " + file + ": " + e.getMessage());
        }
        return "wrote " + file;
    }

    private static void dump(Node node, int depth, StringBuilder text) {
        text.append("  ".repeat(depth)).append(node.getClass().getSimpleName());
        if (node.getId() != null) {
            text.append(" #").append(node.getId());
        }
        if (!node.isVisible()) {
            text.append(" (hidden)\n");
            return;
        }
        if (node instanceof Labeled labeled
                && labeled.getText() != null
                && !labeled.getText().isEmpty()) {
            text.append(" text=").append(quote(labeled.getText()));
        }
        if (node instanceof Text plain && !plain.getText().isEmpty()) {
            text.append(" text=").append(quote(plain.getText()));
        }
        if (node instanceof TextInputControl field) {
            text.append(" value=").append(quote(field.getText()));
            if (field.getPromptText() != null && !field.getPromptText().isEmpty()) {
                text.append(" prompt=").append(quote(field.getPromptText()));
            }
        }
        if (node instanceof Slider slider) {
            text.append(" value=").append(slider.getValue());
        }
        if (node instanceof CheckBox box) {
            text.append(box.isSelected() ? " checked" : " unchecked");
        } else if (node instanceof Toggle toggle) {
            text.append(toggle.isSelected() ? " selected" : " unselected");
        }
        if (node instanceof ComboBox<?> combo) {
            text.append(" value=").append(quote(String.valueOf(combo.getValue())));
        }
        if (node instanceof ListView<?> list) {
            text.append(" items=")
                    .append(list.getItems().size())
                    .append(" selected=")
                    .append(list.getSelectionModel().getSelectedIndex());
        }
        if (node.getAccessibleRole() != null
                && node.getAccessibleRole() != javafx.scene.AccessibleRole.NODE
                && node.getAccessibleRole() != javafx.scene.AccessibleRole.PARENT) {
            text.append(" role=").append(node.getAccessibleRole());
        }
        if (node.getAccessibleText() != null) {
            text.append(" accessibleText=").append(quote(node.getAccessibleText()));
        }
        if (node.getAccessibleHelp() != null) {
            text.append(" accessibleHelp=").append(quote(node.getAccessibleHelp()));
        }
        if (node instanceof Control control
                && control.getTooltip() != null
                && !control.getTooltip().getText().equals(node.getAccessibleText())) {
            text.append(" tooltip=").append(quote(control.getTooltip().getText()));
        }
        if (node instanceof Control) {
            try {
                Object spoken = node.queryAccessibleAttribute(AccessibleAttribute.TEXT);
                if (spoken instanceof String s
                        && !s.isEmpty()
                        && !s.equals(node.getAccessibleText())
                        && !(node instanceof Labeled labeled && s.equals(labeled.getText()))) {
                    text.append(" spoken=").append(quote(s));
                }
            } catch (RuntimeException e) {
                // A control without an accessible text; nothing to add.
            }
        }
        if (node.isDisabled()) {
            text.append(" disabled");
        }
        if (node.isFocused()) {
            text.append(" focused");
        }
        Bounds bounds = node.localToScene(node.getLayoutBounds());
        if (bounds != null) {
            text.append(
                    String.format(
                            Locale.ROOT,
                            " @%.0f,%.0f %.0fx%.0f",
                            bounds.getMinX(),
                            bounds.getMinY(),
                            bounds.getWidth(),
                            bounds.getHeight()));
        }
        text.append('\n');
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                dump(child, depth + 1, text);
            }
        }
    }

    private static String quote(String text) {
        return '"' + text.replace("\n", "\\n") + '"';
    }

    // ---- Relaunch ---------------------------------------------------------------------------

    /**
     * Quits and starts the app again with the same folder, the same command line and, if given,
     * another language; the new process carries out the commands after this one.
     */
    private String relaunch(String language) throws TrialException {
        ProcessHandle.Info info = ProcessHandle.current().info();
        String command =
                info.command().orElseThrow(() -> new IllegalStateException("no command line"));
        List<String> commandLine = new ArrayList<>();
        commandLine.add(command);
        for (String argument : info.arguments().map(List::of).orElse(List.of())) {
            if (language != null
                    && argument.matches("-Duser\\.(language|country|region|script|variant)=.*")) {
                continue;
            }
            commandLine.add(argument);
        }
        ProcessBuilder builder = new ProcessBuilder(commandLine);
        File console = folder.resolve("console.log").toFile();
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(console));
        builder.redirectError(ProcessBuilder.Redirect.appendTo(console));
        if (language != null) {
            // Works for a java command line and for the packaged launcher alike.
            String options = System.getenv("JAVA_TOOL_OPTIONS");
            String locale = "-Duser.language=" + language.strip().toLowerCase(Locale.ROOT);
            builder.environment()
                    .put("JAVA_TOOL_OPTIONS", options == null ? locale : options + " " + locale);
        }
        // The count of commands done, this one included, is in the state before the new process
        // reads it, so that it goes on after this command instead of relaunching again.
        writeState();
        Process child;
        try {
            child = builder.start();
        } catch (IOException e) {
            throw new TrialException("cannot start again: " + e.getMessage());
        }
        result(running.peek(), "relaunched as process " + child.pid());
        writeState();
        Platform.exit();
        return "relaunched as process " + child.pid();
    }

    // ---- The state file ---------------------------------------------------------------------

    private void writeState() {
        lastStateNanos = System.nanoTime();
        StringBuilder text = new StringBuilder();
        line(text, "trial", folder.toString());
        line(text, "pid", String.valueOf(ProcessHandle.current().pid()));
        line(text, "language", Locale.getDefault().toLanguageTag());
        line(text, "commands", String.valueOf(done - (keysLine == null ? 0 : 1)));
        line(
                text,
                "waiting",
                running.isEmpty() ? "-" : String.join(" ; ", running) + " (in a dialog it opened)");
        line(
                text,
                "keys",
                keysLine == null ? "-" : keysLine + " (" + pendingStrokes.size() + " to come)");
        line(text, "last", recent.isEmpty() ? "-" : recent.peekLast());
        for (String entry : recent) {
            line(text, "recent", entry);
        }
        line(text, "error", lastError);
        line(
                text,
                "mainthread",
                "longest wait "
                        + TimeUnit.NANOSECONDS.toMillis(longestWaitNanos)
                        + " ms, last "
                        + TimeUnit.NANOSECONDS.toMillis(lastWaitNanos)
                        + " ms, stalls over 2 s "
                        + stalls.get());
        line(text, "filechooser", Trial.lastFileChooser());
        line(text, "sound", MoveSoundPlayer.lastTrialSound());
        line(text, "log", lastLog);
        List<Window> windows = showingWindows();
        for (int i = 0; i < windows.size(); i++) {
            Window window = windows.get(i);
            line(text, "window", "#" + i + " " + describe(window));
            DialogPane pane = dialogPane(window);
            if (pane != null) {
                List<String> buttons = new ArrayList<>();
                for (ButtonType type : pane.getButtonTypes()) {
                    if (pane.lookupButton(type) instanceof Button button) {
                        buttons.add(button.getText() + (button.isDisabled() ? " (disabled)" : ""));
                    }
                }
                line(
                        text,
                        "dialog",
                        "#"
                                + i
                                + " header="
                                + quote(String.valueOf(pane.getHeaderText()))
                                + " content="
                                + quote(String.valueOf(pane.getContentText()))
                                + " buttons="
                                + buttons);
            }
            if (window != main) {
                line(text, "texts", "#" + i + texts(window, 1500));
            }
        }
        Window top = topmost();
        Node focus = top.getScene() == null ? null : top.getScene().getFocusOwner();
        line(text, "focus", focus == null ? "-" : describe(focus) + " in " + describe(top));
        for (String entry : events) {
            line(text, "event", entry);
        }
        try {
            for (Map.Entry<String, String> entry : controller.trialState().entrySet()) {
                line(text, entry.getKey(), entry.getValue());
            }
        } catch (RuntimeException e) {
            line(text, "appstate", "error: " + e);
        }
        try {
            write(stateFile, text.toString());
        } catch (IOException e) {
            lastError = "state file: " + e;
        }
    }

    /**
     * The commands an earlier run with this folder carried out, from its state's "commands:" line;
     * {@code fallback} (all of the command file) if the state has none.
     */
    static int commandsDone(List<String> state, int fallback) {
        for (String line : state) {
            if (line.startsWith("commands: ")) {
                try {
                    return Math.min(
                            fallback,
                            Integer.parseInt(line.substring("commands: ".length()).trim()));
                } catch (NumberFormatException e) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    private static void line(StringBuilder text, String key, String value) {
        text.append(key)
                .append(": ")
                .append(value == null ? "" : value.replace('\n', ' '))
                .append('\n');
    }

    // ---- Files ------------------------------------------------------------------------------

    /** A path as given, or relative to the trial's folder. */
    private Path resolve(String path) {
        Path given = Path.of(path.strip());
        return given.isAbsolute() ? given : folder.resolve(given);
    }

    /** Writes through a temporary file, so a reader never sees half a file. */
    private static void write(Path file, String text) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        try {
            Files.move(
                    temporary,
                    file,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // ---- Texts ------------------------------------------------------------------------------

    /**
     * How a trial names things: as shown, in English (the English text of the message key whose
     * text in the app's language is shown) or as {@code @key}; case, mnemonics and a trailing
     * ellipsis or colon do not matter.
     */
    static final class TrialText {

        private TrialText() {}

        private static Map<String, List<String>> englishKeys;

        static String normalize(String text) {
            String result = text.strip().replace("_", "").toLowerCase(Locale.ROOT);
            result = result.replaceAll("(\\.\\.\\.|…|:)$", "").strip();
            return result;
        }

        /** The normalized texts that {@code name} may be shown as. */
        static Set<String> wanted(String name) {
            Set<String> wanted = new LinkedHashSet<>();
            ResourceBundle shown = Messages.bundle();
            if (name.startsWith("@") && shown.containsKey(name.substring(1))) {
                wanted.add(normalize(shown.getString(name.substring(1))));
                return wanted;
            }
            wanted.add(normalize(name));
            for (String key : englishKeys().getOrDefault(normalize(name), List.of())) {
                if (shown.containsKey(key)) {
                    wanted.add(normalize(shown.getString(key)));
                }
            }
            ButtonType type = BUTTON_TYPES.get(normalize(name));
            if (type != null) {
                wanted.add(normalize(type.getText()));
            }
            return wanted;
        }

        static boolean matches(String shown, Set<String> wanted) {
            return shown != null && wanted.contains(normalize(shown));
        }

        static boolean contains(String shown, Set<String> wanted) {
            if (shown == null) {
                return false;
            }
            String normalized = normalize(shown);
            for (String text : wanted) {
                if (!text.isEmpty() && normalized.contains(text)) {
                    return true;
                }
            }
            return false;
        }

        static boolean startsWith(String shown, Set<String> wanted) {
            if (shown == null) {
                return false;
            }
            String normalized = normalize(shown);
            for (String text : wanted) {
                if (!text.isEmpty() && normalized.startsWith(text)) {
                    return true;
                }
            }
            return false;
        }

        private static synchronized Map<String, List<String>> englishKeys() {
            if (englishKeys == null) {
                englishKeys = new HashMap<>();
                ResourceBundle english =
                        ResourceBundle.getBundle(
                                Messages.BUNDLE_NAME,
                                Locale.ROOT,
                                ResourceBundle.Control.getNoFallbackControl(
                                        ResourceBundle.Control.FORMAT_PROPERTIES));
                for (String key : english.keySet()) {
                    englishKeys
                            .computeIfAbsent(
                                    normalize(english.getString(key)), k -> new ArrayList<>())
                            .add(key);
                }
            }
            return englishKeys;
        }

        /** The texts a node can be found by. */
        static List<String> names(Node node) {
            List<String> names = new ArrayList<>();
            if (node instanceof Labeled labeled && labeled.getText() != null) {
                names.add(labeled.getText());
            }
            if (node.getAccessibleText() != null) {
                names.add(node.getAccessibleText());
            }
            if (node instanceof Control control && control.getTooltip() != null) {
                names.add(control.getTooltip().getText());
            }
            if (node instanceof TextInputControl field && field.getPromptText() != null) {
                names.add(field.getPromptText());
            }
            if (node instanceof ComboBox<?> combo && combo.getPromptText() != null) {
                names.add(combo.getPromptText());
            }
            return names;
        }

        /** A node's first name, or empty. */
        static String label(Node node) {
            for (String name : names(node)) {
                if (!name.isBlank()) {
                    return name;
                }
            }
            return node.getId() == null ? "" : "#" + node.getId();
        }
    }
}
