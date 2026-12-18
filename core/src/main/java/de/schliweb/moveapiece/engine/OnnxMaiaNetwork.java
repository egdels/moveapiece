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
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** The Maia-3 ONNX file (see MAIA_PROVENANCE.md) run through ONNX Runtime. */
public final class OnnxMaiaNetwork implements MaiaNetwork {

    private static final String POLICY_OUTPUT_NAME = "policy";
    private static final String WDL_OUTPUT_NAME = "wdl";
    private static final String TOKENS_INPUT_NAME = "tokens";
    private static final String SELF_ELO_INPUT_NAME = "self_elo";
    private static final String OPPONENT_ELO_INPUT_NAME = "oppo_elo";

    private final OrtEnvironment environment;
    private final OrtSession session;

    private OnnxMaiaNetwork(OrtEnvironment environment, OrtSession session) {
        this.environment = environment;
        this.session = session;
    }

    /** From the bytes of the ONNX file. */
    public static OnnxMaiaNetwork fromBytes(byte[] model) throws OrtException {
        return open(model, null);
    }

    /**
     * From the ONNX file at {@code path}: ONNX Runtime reads it itself, so its 21 MB never pass
     * through the Java heap.
     */
    public static OnnxMaiaNetwork fromFile(String path) throws OrtException {
        return open(null, path);
    }

    private static OnnxMaiaNetwork open(byte[] modelBytes, String modelPath) throws OrtException {
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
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
            OrtSession session =
                    modelBytes != null
                            ? environment.createSession(modelBytes, options)
                            : environment.createSession(modelPath, options);
            return new OnnxMaiaNetwork(environment, session);
        }
    }

    @Override
    public Output evaluate(float[] tokens, float selfElo, float opponentElo) throws OrtException {
        long[] tokenShape = {1, MaiaPositionEncoder.SQUARES, MaiaPositionEncoder.TOKEN_SIZE};
        try (OnnxTensor input =
                        OnnxTensor.createTensor(environment, FloatBuffer.wrap(tokens), tokenShape);
                OnnxTensor self = OnnxTensor.createTensor(environment, new float[] {selfElo});
                OnnxTensor opponent =
                        OnnxTensor.createTensor(environment, new float[] {opponentElo})) {
            Map<String, OnnxTensor> inputs = new HashMap<>();
            inputs.put(TOKENS_INPUT_NAME, input);
            inputs.put(SELF_ELO_INPUT_NAME, self);
            inputs.put(OPPONENT_ELO_INPUT_NAME, opponent);
            try (OrtSession.Result result = session.run(inputs)) {
                return new Output(
                        extractRow(result, POLICY_OUTPUT_NAME),
                        extractRow(result, WDL_OUTPUT_NAME));
            }
        }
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

    @Override
    public void close() {
        try {
            session.close();
        } catch (OrtException ignored) {
            // Nothing to recover - the session is going away either way.
        }
    }
}
