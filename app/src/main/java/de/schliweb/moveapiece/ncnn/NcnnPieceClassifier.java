/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import android.content.res.AssetManager;
import de.schliweb.moveapiece.vision.PieceClassifier;
import java.io.IOException;
import java.util.Arrays;

/** The piece recogniser as the NCNN model in the app's assets (see BOARD_VISION_PROVENANCE.md). */
public final class NcnnPieceClassifier implements PieceClassifier {

    /** The model's two assets without their suffixes. */
    public static final String MODEL_ASSET = "vision/piece_recogniser";

    private static final String[] OUTPUTS = {"out0"};

    private final NcnnNet net;

    private NcnnPieceClassifier(NcnnNet net) {
        this.net = net;
    }

    public static NcnnPieceClassifier fromAssets(AssetManager assets) throws IOException {
        // The windows of a photo are read one after the other; each may use the fast cores.
        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        return new NcnnPieceClassifier(NcnnNet.fromAssets(assets, MODEL_ASSET, threads));
    }

    @Override
    public float[][] logits(float[] windows, int count) {
        int size = WINDOW_SIZE;
        int perWindow = 3 * size * size;
        float[][] out = new float[count][];
        for (int i = 0; i < count; i++) {
            float[] window = Arrays.copyOfRange(windows, i * perWindow, (i + 1) * perWindow);
            NcnnNet.Input[] inputs = {NcnnNet.Input.planes(window, 3, size, size)};
            out[i] = net.run(inputs, OUTPUTS)[0];
            if (out[i].length != CLASSES) {
                throw new IllegalStateException("piece model gave " + out[i].length + " values");
            }
        }
        return out;
    }

    @Override
    public void close() {
        net.close();
    }
}
