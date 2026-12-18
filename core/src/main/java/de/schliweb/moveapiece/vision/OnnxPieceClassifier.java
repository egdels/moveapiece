/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.vision;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.nio.FloatBuffer;
import java.util.Collections;

/** The piece recogniser as an ONNX file, run through ONNX Runtime. */
public final class OnnxPieceClassifier implements PieceClassifier {

    private static final int BATCH = 16;

    private final OrtEnvironment environment;
    private final OrtSession session;

    /**
     * @param model the ONNX file (input "input": windows of 224 x 224, RGB, 0..1; output "logits":
     *     13 classes)
     */
    public OnnxPieceClassifier(byte[] model) throws OrtException {
        environment = OrtEnvironment.getEnvironment();
        try {
            // No telemetry: the app makes no network calls (see THIRD-PARTY-NOTICES.md).
            environment.setTelemetry(false);
        } catch (OrtException e) {
            // Best effort, as for Maia: not worth failing over.
        }
        session = environment.createSession(model, new OrtSession.SessionOptions());
    }

    @Override
    public float[][] logits(float[] windows, int count) throws OrtException {
        int perWindow = 3 * PieceWindows.SIZE * PieceWindows.SIZE;
        float[][] out = new float[count][];
        for (int start = 0; start < count; start += BATCH) {
            int batch = Math.min(BATCH, count - start);
            long[] shape = {batch, 3, PieceWindows.SIZE, PieceWindows.SIZE};
            FloatBuffer buffer = FloatBuffer.wrap(windows, start * perWindow, batch * perWindow);
            try (OnnxTensor input = OnnxTensor.createTensor(environment, buffer, shape);
                    OrtSession.Result result =
                            session.run(Collections.singletonMap("input", input))) {
                float[][] logits = (float[][]) result.get("logits").get().getValue();
                System.arraycopy(logits, 0, out, start, batch);
            }
        }
        return out;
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
