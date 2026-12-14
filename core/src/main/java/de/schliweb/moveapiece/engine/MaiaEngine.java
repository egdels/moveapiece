/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Runs the Maia-3 network (CSSLab/maia3 weights, converted to ONNX - see MAIA_PROVENANCE.md) via
 * ONNX Runtime for a single "what would a human of this rating play here" forward pass, no search
 * involved. One model covers every rating: the rating is an input, see {@link #setElo}.
 *
 * <p>Unlike {@link StockfishEngine}, there is no subprocess and no UCI protocol: inference runs
 * in-process on a dedicated background executor (a forward pass takes a few milliseconds, but must
 * still not block the caller's thread), and callbacks go through {@link MaiaEngineListener} via the
 * supplied {@code mainThreadDispatcher}, same convention as {@link StockfishEngine}.
 *
 * <p>{@code MaiaEngineGoldenTest} runs this class end to end through ONNX Runtime against moves the
 * reference PyTorch implementation picks for the same games and ratings.
 *
 * <p>Once {@link #shutdown()} was called, every other method does nothing and no callback is
 * delivered any more, not even one already on its way to the main thread.
 */
public class MaiaEngine {

    private static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final String POLICY_OUTPUT_NAME = "policy";
    private static final String WDL_OUTPUT_NAME = "wdl";
    private static final String TOKENS_INPUT_NAME = "tokens";
    private static final String SELF_ELO_INPUT_NAME = "self_elo";
    private static final String OPPONENT_ELO_INPUT_NAME = "oppo_elo";

    /** The range the reference implementation accepts for a rating. */
    private static final int MIN_ELO = 0;

    private static final int MAX_ELO = 5000;

    private final Consumer<Runnable> mainThreadDispatcher;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Random random;

    private OrtEnvironment environment;
    private OrtSession session;
    private volatile MaiaEngineListener listener;
    private volatile boolean shuttingDown;
    private volatile int elo = 1500;

    // Replay state, touched only on ioExecutor - same single-thread-confinement discipline as
    // StockfishEngine's process I/O.
    private final Board board = new Board();
    // Oldest first, at most MaiaPositionEncoder.HISTORY_STEPS entries.
    private final Deque<int[]> history = new ArrayDeque<>();

    public MaiaEngine(Consumer<Runnable> mainThreadDispatcher) {
        this(mainThreadDispatcher, new Random());
    }

    /**
     * @param random used only for the draws in {@link #go(double)} and {@link #goFromBook} -
     *     exposed for tests.
     */
    MaiaEngine(Consumer<Runnable> mainThreadDispatcher, Random random) {
        this.mainThreadDispatcher = mainThreadDispatcher;
        this.random = random;
        board.loadFromFen(START_FEN);
    }

    public void setListener(MaiaEngineListener listener) {
        this.listener = listener;
    }

    /** Opens the model's bytes, on the engine's own thread; see {@link #start(ModelSource)}. */
    public interface ModelSource {
        InputStream open() throws IOException;
    }

    /**
     * Loads the model and starts the inference session without blocking the caller: the model is
     * opened, read and turned into a session on the engine's own thread, so this can be called on
     * the main thread. Ready or not is reported as for {@link #start(InputStream)}: {@link
     * MaiaEngineListener#onReady} or {@link MaiaEngineListener#onEngineError} (also when the model
     * cannot be read). Call once.
     */
    public void start(ModelSource source) {
        execute(
                () -> {
                    byte[] modelBytes;
                    try (InputStream in = source.open()) {
                        modelBytes = readAll(in);
                    } catch (IOException | RuntimeException e) {
                        notifyError(e);
                        return;
                    } catch (OutOfMemoryError e) {
                        // A small heap cannot hold the model twice: Maia is not available, the
                        // app goes on.
                        notifyError(new IOException("Not enough memory for the Maia model", e));
                        return;
                    }
                    createSession(modelBytes);
                });
    }

    /** Gives the model as a file, on the engine's own thread; see {@link #startFromFile}. */
    public interface ModelFile {
        String path() throws IOException;
    }

    /**
     * Like {@link #start(ModelSource)}, but ONNX Runtime reads the model from a file itself, so
     * that its 21 MB never pass through the Java heap - on a phone with a small heap limit they
     * would not fit. Reported as for {@link #start(ModelSource)}. Call once.
     */
    public void startFromFile(ModelFile file) {
        execute(
                () -> {
                    String path;
                    try {
                        path = file.path();
                    } catch (IOException | RuntimeException e) {
                        notifyError(e);
                        return;
                    }
                    createSession(path);
                });
    }

    /**
     * Loads the ONNX model and starts the inference session. Call once, off the main thread: the
     * stream is read on the calling thread. {@link #start(ModelSource)} does that part on the
     * engine's thread too, for a caller on the main thread.
     *
     * <p>Reads {@code modelStream} fully before returning - unlike the rest of this class, this
     * part is synchronous, so callers can safely close the stream (e.g. via try-with-resources)
     * immediately after this call returns, the same convention {@link NnueAssets} uses. Only the
     * actual session creation, which is the potentially slow part, happens on the background
     * executor.
     */
    public void start(InputStream modelStream) throws IOException {
        byte[] modelBytes = readAll(modelStream);
        execute(() -> createSession(modelBytes));
    }

    private void createSession(byte[] modelBytes) {
        createSession(modelBytes, null);
    }

    private void createSession(String modelPath) {
        createSession(null, modelPath);
    }

    /** From {@code modelBytes}, or the file at {@code modelPath} if those are null. */
    private void createSession(byte[] modelBytes, String modelPath) {
        try {
            environment = OrtEnvironment.getEnvironment();
            // ONNX Runtime's native core bundles Microsoft's cross-platform "1DS"
            // telemetry system (see THIRD-PARTY-NOTICES.md) - on by default, so it's
            // turned off explicitly rather than relying on the app never opting in.
            // Confirmed via OrtEnvironment#setTelemetry's OrtException signature
            // that this call can itself fail; letting Maia continue to work even
            // then is more important than telemetry actually being off, so a failure
            // here is swallowed rather than treated like a fatal engine-start error.
            try {
                environment.setTelemetry(false);
            } catch (OrtException ignored) {
                // Best-effort; native telemetry staying on is not worth failing
                // Maia's startup over.
            }
            try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                // One pass is too short to gain from more, and Stockfish may be searching by the
                // clock at the same time.
                options.setIntraOpNumThreads(1);
                session =
                        modelBytes != null
                                ? environment.createSession(modelBytes, options)
                                : environment.createSession(modelPath, options);
            }
            resetReplayState();
            post(MaiaEngineListener::onReady);
        } catch (Exception e) {
            notifyError(e);
        } catch (OutOfMemoryError e) {
            notifyError(new IOException("Not enough memory for the Maia model", e));
        } catch (LinkageError e) {
            // OrtEnvironment.getEnvironment() is where ONNX Runtime extracts and
            // loads its native library, and that fails with an
            // UnsatisfiedLinkError / ExceptionInInitializerError - an Error, not an
            // Exception. Left uncaught it silently kills this executor thread: the
            // listener never sees onReady *or* onEngineError, so the UI (and any
            // test) just waits forever. Surface it as a reported startup failure
            // instead.
            notifyError(nativeLoadFailure(e));
        }
    }

    /**
     * The rating Maia plays at from the next {@link #go()} on; it is used for both sides, like the
     * reference implementation's {@code Elo} option. Takes effect without reloading the model.
     */
    public void setElo(int elo) {
        this.elo = Math.max(MIN_ELO, Math.min(MAX_ELO, elo));
    }

    /**
     * @param movesUci space-separated UCI moves from the start position, may be empty or null
     */
    public void setPosition(String movesUci) {
        setPosition(null, movesUci);
    }

    /**
     * @param startFen position the moves start from, {@code null} for the standard start. The
     *     network's history then begins at that position (see {@link MaiaPositionEncoder}).
     * @param movesUci space-separated UCI moves from {@code startFen}, may be empty or null
     */
    public void setPosition(String startFen, String movesUci) {
        execute(
                () -> {
                    resetReplayState(startFen == null || startFen.isEmpty() ? START_FEN : startFen);
                    if (movesUci == null || movesUci.trim().isEmpty()) {
                        return;
                    }
                    for (String uci : movesUci.trim().split("\\s+")) {
                        Move move = new Move(uci, board.getSideToMove());
                        if (!board.doMove(move, true)) {
                            notifyError(
                                    new IllegalStateException("Illegal move in position: " + uci));
                            return;
                        }
                        recordSnapshot();
                    }
                });
    }

    /** Runs one forward pass and reports the highest-scoring legal move (no sampling). */
    public void go() {
        go(0.0);
    }

    /**
     * Runs one forward pass and reports a move sampled from the legal-move policy distribution.
     *
     * @param temperature 0.0 picks the single highest-scoring legal move (deterministic, what the
     *     reference implementation's presets do); 1.0 samples from the network's own distribution.
     */
    public void go(double temperature) {
        execute(() -> runInference(temperature, null));
    }

    /**
     * Runs one forward pass for the book side of an opening line whose next move is {@code
     * bookUci}, and reports that move or another one a player of this rating commonly plays here -
     * see {@link MaiaLineDeviation}.
     */
    public void goFromBook(String bookUci) {
        execute(() -> runInference(0.0, bookUci));
    }

    /**
     * How likely a player of the rating set is to play each legal move, in every position of a
     * game: {@code result} gets one map (move in UCI notation to its probability) for each of
     * {@code movesUci}, for the position that move was played in. It gets null if the model did not
     * load or the game cannot be followed, and nothing at all once shut down. Does not touch the
     * position set with {@link #setPosition}. Not meant for Chess960, where the network's
     * probabilities have not been compared with what players do.
     */
    public void moveProbabilities(
            String startFen, List<String> movesUci, Consumer<List<Map<String, Float>>> result) {
        execute(
                () -> {
                    List<Map<String, Float>> game;
                    try {
                        game = session == null ? null : probabilitiesOf(startFen, movesUci);
                    } catch (OrtException | RuntimeException | LinkageError | OutOfMemoryError e) {
                        game = null;
                    }
                    List<Map<String, Float>> found = game;
                    mainThreadDispatcher.accept(
                            () -> {
                                if (!shuttingDown) {
                                    result.accept(found);
                                }
                            });
                });
    }

    private List<Map<String, Float>> probabilitiesOf(String startFen, List<String> movesUci)
            throws OrtException {
        Board position = new Board();
        position.loadFromFen(startFen);
        Deque<int[]> before = new ArrayDeque<>();
        List<Map<String, Float>> game = new ArrayList<>(movesUci.size());
        for (String uci : movesUci) {
            if (shuttingDown) {
                return null;
            }
            record(position, before);
            List<Move> legalMoves = position.legalMoves();
            float[] chances =
                    softmax(logits(position, legalMoves, infer(before).get(POLICY_OUTPUT_NAME)));
            Map<String, Float> byMove = new HashMap<>();
            for (int i = 0; i < chances.length; i++) {
                byMove.put(legalMoves.get(i).toString(), chances[i]);
            }
            game.add(byMove);
            if (!position.doMove(new Move(uci, position.getSideToMove()), true)) {
                return null;
            }
        }
        return game;
    }

    public synchronized void shutdown() {
        if (shuttingDown) {
            return;
        }
        shuttingDown = true;
        submit(
                () -> {
                    if (session != null) {
                        try {
                            session.close();
                        } catch (OrtException ignored) {
                            // Nothing to recover - the session is going away either way.
                        }
                    }
                });
        ioExecutor.shutdown();
    }

    /** Runs {@code task} on the engine's thread; nothing once shutting down. */
    private void execute(Runnable task) {
        if (shuttingDown) {
            return;
        }
        submit(task);
    }

    private void submit(Runnable task) {
        try {
            ioExecutor.execute(task);
        } catch (RejectedExecutionException afterShutdown) {
            // shutdown() has run on another thread meanwhile.
        }
    }

    private void resetReplayState() {
        resetReplayState(START_FEN);
    }

    private void resetReplayState(String fen) {
        board.loadFromFen(fen);
        history.clear();
        recordSnapshot();
    }

    private void recordSnapshot() {
        record(board, history);
    }

    private static void record(Board position, Deque<int[]> history) {
        if (history.size() == MaiaPositionEncoder.HISTORY_STEPS) {
            history.removeFirst();
        }
        history.addLast(MaiaPositionEncoder.placement(position));
    }

    /** One forward pass for the last position of {@code positions}: the model's outputs by name. */
    private Map<String, float[]> infer(Deque<int[]> positions) throws OrtException {
        float[] tokens = MaiaPositionEncoder.encode(new ArrayList<>(positions));
        float[] rating = {elo};
        long[] tokenShape = {1, MaiaPositionEncoder.SQUARES, MaiaPositionEncoder.TOKEN_SIZE};
        try (OnnxTensor input =
                        OnnxTensor.createTensor(environment, FloatBuffer.wrap(tokens), tokenShape);
                OnnxTensor selfElo = OnnxTensor.createTensor(environment, rating);
                OnnxTensor opponentElo = OnnxTensor.createTensor(environment, rating)) {
            Map<String, OnnxTensor> inputs = new HashMap<>();
            inputs.put(TOKENS_INPUT_NAME, input);
            inputs.put(SELF_ELO_INPUT_NAME, selfElo);
            inputs.put(OPPONENT_ELO_INPUT_NAME, opponentElo);
            try (OrtSession.Result result = session.run(inputs)) {
                return Map.of(
                        POLICY_OUTPUT_NAME, extractRow(result, POLICY_OUTPUT_NAME),
                        WDL_OUTPUT_NAME, extractRow(result, WDL_OUTPUT_NAME));
            }
        }
    }

    private static float[] logits(Board position, List<Move> legalMoves, float[] policy) {
        float[] logits = new float[legalMoves.size()];
        for (int i = 0; i < logits.length; i++) {
            logits[i] = MaiaMoveIndexer.logitOf(position, legalMoves.get(i), policy);
        }
        return logits;
    }

    private void runInference(double temperature, String bookUci) {
        try {
            List<Move> legalMoves = board.legalMoves();
            if (legalMoves.isEmpty()) {
                post(l -> l.onBestMove(null, 0f, 0f, 0f));
                return;
            }

            Map<String, float[]> outputs = infer(history);
            // Logits in the reference implementation's order: loss, draw, win.
            float[] wdl = softmax(outputs.get(WDL_OUTPUT_NAME));
            Move chosen =
                    chooseMove(legalMoves, outputs.get(POLICY_OUTPUT_NAME), temperature, bookUci);
            String bestMoveUci = chosen.toString();
            float top = 0;
            for (float chance :
                    softmax(logits(board, legalMoves, outputs.get(POLICY_OUTPUT_NAME)))) {
                top = Math.max(top, chance);
            }
            float topProbability = top;
            post(
                    l -> {
                        l.onTopProbability(topProbability);
                        l.onBestMove(bestMoveUci, wdl[2], wdl[1], wdl[0]);
                    });
        } catch (Exception e) {
            notifyError(e);
        } catch (LinkageError e) {
            // Same reasoning as in start(): lazily-initialized ONNX Runtime classes can still
            // fail to link here, and an Error must not silently swallow the reply.
            notifyError(nativeLoadFailure(e));
        }
    }

    private Move chooseMove(
            List<Move> legalMoves, float[] policy, double temperature, String bookUci) {
        float[] logits = logits(board, legalMoves, policy);
        int bookAt = -1;
        for (int i = 0; i < logits.length; i++) {
            if (legalMoves.get(i).toString().equals(bookUci)) {
                bookAt = i;
            }
        }
        if (bookUci != null) {
            return legalMoves.get(MaiaLineDeviation.choose(logits, bookAt, random));
        }
        if (temperature > 0.0) {
            return legalMoves.get(MaiaOpeningSampling.sample(logits, temperature, random));
        }
        int bestAt = 0;
        for (int i = 1; i < logits.length; i++) {
            if (logits[i] > logits[bestAt]) {
                bestAt = i;
            }
        }
        return legalMoves.get(bestAt);
    }

    private static float[] extractRow(OrtSession.Result result, String outputName)
            throws OrtException {
        Optional<OnnxValue> value = result.get(outputName);
        if (!value.isPresent()) {
            throw new IllegalStateException("Model has no output named " + outputName);
        }
        float[][] batch = (float[][]) value.get().getValue();
        return batch[0];
    }

    private static float[] softmax(float[] logits) {
        float max = Float.NEGATIVE_INFINITY;
        for (float logit : logits) {
            max = Math.max(max, logit);
        }
        float[] out = new float[logits.length];
        float sum = 0f;
        for (int i = 0; i < logits.length; i++) {
            out[i] = (float) Math.exp(logits[i] - max);
            sum += out[i];
        }
        for (int i = 0; i < out.length; i++) {
            out[i] /= sum;
        }
        return out;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[64 * 1024];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private void notifyError(Exception e) {
        post(l -> l.onEngineError(e));
    }

    private static IllegalStateException nativeLoadFailure(LinkageError e) {
        return new IllegalStateException("ONNX Runtime native library failed to load: " + e, e);
    }

    private interface ListenerAction {
        void run(MaiaEngineListener listener);
    }

    private void post(ListenerAction action) {
        MaiaEngineListener l = listener;
        if (l == null || shuttingDown) {
            return;
        }
        mainThreadDispatcher.accept(
                () -> {
                    if (!shuttingDown) {
                        action.run(l);
                    }
                });
    }
}
