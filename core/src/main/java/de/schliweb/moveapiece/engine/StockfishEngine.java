/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Thin wrapper around a Stockfish subprocess speaking the UCI protocol over stdin/stdout. All
 * process I/O happens on a dedicated background executor; callbacks to {@link EngineListener} are
 * always posted via the supplied {@code mainThreadDispatcher} (e.g. an Android {@code
 * Handler::post}, or JavaFX's {@code Platform::runLater} on desktop) so listeners can safely touch
 * UI state.
 *
 * <p>Once {@link #shutdown()} was called, every other method does nothing, and nothing the engine
 * still prints is delivered any more: a screen that is gone may still hold a reference and call in,
 * or have callbacks queued, without anything throwing.
 */
public class StockfishEngine {

    private static final long SHUTDOWN_TIMEOUT_MS = 2000;

    /**
     * How long the engine may take beyond what was asked of it to answer "uci", "isready" (which
     * includes loading the network) or a search ("go movetime" plus this): an engine that started
     * but hangs is then given up as failed, as one that ended, instead of being waited for forever.
     */
    static long answerTimeoutMs = 20_000;

    private static final String CRITICAL_ERROR_PREFIX = "info string CRITICAL ERROR:";

    private final String enginePath;
    private final Consumer<Runnable> mainThreadDispatcher;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    /** The answers still owed: one for each "uci", "isready" and "go" sent. */
    private int answersOwed;

    /** When the owed answers are overdue (System.nanoTime); meaningless while none are owed. */
    private long answerDeadline;

    private final ScheduledExecutorService watchdog =
            Executors.newSingleThreadScheduledExecutor(
                    runnable -> {
                        Thread thread = new Thread(runnable, "stockfish-watchdog");
                        thread.setDaemon(true);
                        return thread;
                    });

    private Process process;
    private BufferedWriter stdin;
    private volatile EngineListener listener;
    private volatile boolean shuttingDown;
    private volatile String criticalError;
    // UCI_Chess960 as last sent; the engine starts with it off.
    private boolean chess960;

    public StockfishEngine(String enginePath, Consumer<Runnable> mainThreadDispatcher) {
        this.enginePath = enginePath;
        this.mainThreadDispatcher = mainThreadDispatcher;
    }

    public void setListener(EngineListener listener) {
        this.listener = listener;
    }

    /** Starts the engine process and requests UCI mode. Call once; nothing after shutdown. */
    public synchronized void start() {
        if (shuttingDown) {
            return;
        }
        submit(
                () -> {
                    if (shuttingDown) {
                        return; // shut down before it got here: nothing to start
                    }
                    try {
                        process = launchProcess();
                        stdin =
                                new BufferedWriter(
                                        new OutputStreamWriter(
                                                process.getOutputStream(),
                                                StandardCharsets.US_ASCII));
                        EngineOutputReader reader =
                                new EngineOutputReader(
                                        process.getInputStream(),
                                        new EngineOutputReader.Callback() {
                                            @Override
                                            public void onLine(String line) {
                                                handleLine(line);
                                            }

                                            @Override
                                            public void onStreamClosed() {
                                                handleProcessEnded();
                                            }
                                        });
                        new Thread(reader, "stockfish-stdout").start();
                        // Ends with the watchdog itself (shutdown); nothing to wait on.
                        try {
                            java.util.concurrent.ScheduledFuture<?> unused =
                                    watchdog.scheduleWithFixedDelay(
                                            this::checkAnswerOverdue,
                                            500,
                                            500,
                                            TimeUnit.MILLISECONDS);
                        } catch (java.util.concurrent.RejectedExecutionException e) {
                            // Shut down meanwhile (an Activity rebuilt twice at once): the quit
                            // queued behind this ends the process just started.
                            return;
                        }
                        writeLine("uci");
                    } catch (IOException e) {
                        notifyError(e);
                    }
                });
    }

    /** Launches the engine binary; a seam for tests, which hand in a scripted process. */
    Process launchProcess() throws IOException {
        ProcessBuilder builder = new ProcessBuilder(enginePath);
        builder.redirectErrorStream(true);
        return builder.start();
    }

    public void newGame() {
        writeLineAsync("ucinewgame");
        writeLineAsync("isready");
    }

    /**
     * Points the engine at the NNUE network file installed by {@link NnueAssets} (the binary is
     * built with NNUE_EMBEDDING_OFF, so it has no network of its own). Call once, right after
     * {@code uciok} and before the first {@link #newGame()}.
     */
    public void setEvalFile(String netPath) {
        writeLineAsync("setoption name EvalFile value " + netPath);
    }

    /** Limits engine strength to the given Elo (range enforced by Stockfish: ~1320-3190). */
    public void setStrength(int elo) {
        writeLineAsync("setoption name UCI_LimitStrength value true");
        writeLineAsync("setoption name UCI_Elo value " + elo);
    }

    public void setFullStrength() {
        writeLineAsync("setoption name UCI_LimitStrength value false");
    }

    /**
     * Switches Chess960 castling rules on or off, sending {@code UCI_Chess960} only when that
     * changes. With it on, Stockfish reads and writes castling as the king moving onto its own rook
     * ("b1a1"), as {@code ChessGame} does in Chess960. Call before {@link #setPosition(String,
     * String)}, while the engine is not searching.
     */
    public void setChess960(boolean on) {
        if (on == chess960) {
            return;
        }
        chess960 = on;
        writeLineAsync("setoption name UCI_Chess960 value " + on);
    }

    /**
     * Number of principal variations to search and report per {@link #go}, via "info ... multipv N
     * ... pv ...:" lines ({@link UciInfoParser#parseMultiPv}/{@link
     * UciInfoParser#parsePvFirstMove}). 1 (the default) reports only the best line - callers that
     * raise this for a one-off "show top moves" search should restore it to 1 afterwards, since
     * every extra line is extra search work.
     */
    public void setMultiPv(int lines) {
        writeLineAsync("setoption name MultiPV value " + lines);
    }

    /**
     * @param movesUci space-separated UCI moves from the start position, may be empty
     */
    public void setPosition(String movesUci) {
        setPosition(null, movesUci);
    }

    /**
     * @param startFen position the moves start from; {@code null} or the standard start FEN means
     *     {@code startpos}
     * @param movesUci space-separated UCI moves from {@code startFen}, may be empty
     */
    public void setPosition(String startFen, String movesUci) {
        String base =
                startFen == null || startFen.isEmpty() || isStandardStart(startFen)
                        ? "position startpos"
                        : "position fen " + startFen;
        if (movesUci == null || movesUci.isEmpty()) {
            writeLineAsync(base);
        } else {
            writeLineAsync(base + " moves " + movesUci);
        }
    }

    private static boolean isStandardStart(String fen) {
        return fen.startsWith("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -");
    }

    public void go(int movetimeMs) {
        writeLineAsync("go movetime " + movetimeMs);
    }

    /**
     * Notes that {@code command}, just sent, owes an answer, and by when: at the latest the given
     * time beyond the usual allowance.
     */
    private synchronized void expectAnswer(String command) {
        long extra = 0;
        if (command.startsWith("go movetime ")) {
            try {
                extra = Long.parseLong(command.substring("go movetime ".length()).trim());
            } catch (NumberFormatException e) {
                extra = 0;
            }
        } else if (!command.equals("uci") && !command.equals("isready")) {
            return;
        }
        long deadline = System.nanoTime() + (answerTimeoutMs + extra) * 1_000_000L;
        answerDeadline = answersOwed == 0 ? deadline : Math.max(answerDeadline, deadline);
        answersOwed++;
    }

    /** One of the owed answers came; the others get a fresh allowance. */
    private synchronized void answerReceived() {
        if (answersOwed == 0) {
            return;
        }
        answersOwed--;
        long fresh = System.nanoTime() + answerTimeoutMs * 1_000_000L;
        answerDeadline = Math.max(answerDeadline, fresh);
    }

    /**
     * Run now and then: an answer overdue means the engine hangs. That is reported as a failure, as
     * an engine that ended ({@link #handleProcessEnded}), and the process is ended.
     */
    private void checkAnswerOverdue() {
        Process running;
        synchronized (this) {
            if (shuttingDown || answersOwed == 0 || System.nanoTime() < answerDeadline) {
                return;
            }
            answersOwed = 0;
            running = process;
            hangReported = true;
        }
        notifyError(new IOException("Engine did not answer in time"));
        if (running != null) {
            running.destroy();
        }
    }

    /** Whether the engine was given up as hanging: its end that follows is no news. */
    private boolean hangReported;

    public void stop() {
        writeLineAsync("stop");
    }

    /**
     * Sends "quit" and terminates the process. The engine must not be used afterwards. Idempotent -
     * a second call is a no-op rather than trying to resubmit to the (by then shut down) {@link
     * #ioExecutor}, which would otherwise throw {@link
     * java.util.concurrent.RejectedExecutionException}.
     */
    public synchronized void shutdown() {
        if (shuttingDown) {
            return;
        }
        shuttingDown = true;
        watchdog.shutdownNow();
        submit(() -> writeLine("quit"));
        submit(
                () -> {
                    if (process == null) {
                        return;
                    }
                    // Process#waitFor(long, TimeUnit) and #isAlive() both need API
                    // 26; minSdk is 24, so poll exitValue() (available since API 1;
                    // throws IllegalThreadStateException while still running).
                    long deadline = System.currentTimeMillis() + SHUTDOWN_TIMEOUT_MS;
                    try {
                        while (!hasExited(process) && System.currentTimeMillis() < deadline) {
                            Thread.sleep(50);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    if (!hasExited(process)) {
                        process.destroy();
                    }
                });
        ioExecutor.shutdown();
    }

    private static boolean hasExited(Process process) {
        try {
            process.exitValue();
            return true;
        } catch (IllegalThreadStateException stillRunning) {
            return false;
        }
    }

    /** Sends {@code command} on the I/O thread; nothing once shutting down. */
    private void writeLineAsync(String command) {
        if (shuttingDown) {
            return;
        }
        submit(() -> writeLine(command));
    }

    private void submit(Runnable task) {
        try {
            ioExecutor.execute(task);
        } catch (RejectedExecutionException afterShutdown) {
            // shutdown() has run on another thread meanwhile: nothing is sent any more.
        }
    }

    private void writeLine(String command) {
        if (stdin == null) {
            return;
        }
        try {
            expectAnswer(command);
            stdin.write(command);
            stdin.write("\n");
            stdin.flush();
        } catch (IOException e) {
            if (!shuttingDown) {
                notifyError(e);
            }
        }
    }

    private void handleLine(String line) {
        if (line == null || line.isEmpty() || shuttingDown) {
            // What the engine prints after shutdown (e.g. the bestmove of the search "quit" ended)
            // belongs to nobody any more.
            return;
        }
        if (line.equals("uciok")) {
            answerReceived();
            post(EngineListener::onUciOk);
        } else if (line.equals("readyok")) {
            answerReceived();
            post(EngineListener::onReadyOk);
        } else if (line.startsWith("bestmove")) {
            answerReceived();
            String[] parts = line.split("\\s+");
            String best = parts.length > 1 ? parts[1] : null;
            String ponder = parts.length > 3 ? parts[3] : null;
            post(l -> l.onBestMove(best, ponder));
        } else if (line.startsWith(CRITICAL_ERROR_PREFIX)) {
            criticalError = line.substring(CRITICAL_ERROR_PREFIX.length()).trim();
        } else if (line.startsWith("info")) {
            post(l -> l.onInfo(line));
        }
    }

    /**
     * Stockfish terminates itself on a command it rejects (invalid position, illegal move, ...)
     * after printing why; without reporting that, the host would wait for a bestmove that never
     * comes.
     */
    private void handleProcessEnded() {
        synchronized (this) {
            if (shuttingDown || hangReported) {
                return;
            }
        }
        String reason = criticalError;
        notifyError(new IOException(reason != null ? reason : "Engine process ended unexpectedly"));
    }

    private void notifyError(Exception e) {
        post(l -> l.onEngineError(e));
    }

    private interface ListenerAction {
        void run(EngineListener listener);
    }

    private void post(ListenerAction action) {
        EngineListener l = listener;
        if (l == null || shuttingDown) {
            return;
        }
        mainThreadDispatcher.accept(
                () -> {
                    // Posted before shutdown() but run after it: dropped as well.
                    if (!shuttingDown) {
                        action.run(l);
                    }
                });
    }
}
