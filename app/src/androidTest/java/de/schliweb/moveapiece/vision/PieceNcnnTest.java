/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.vision;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.schliweb.moveapiece.ncnn.NcnnPieceClassifier;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Runs the piece recogniser the app ships on drawn windows and compares its answer with what NCNN
 * gives for the same model and windows on a desktop computer: the values have to arrive in the
 * network in the right order, and come back for every window.
 */
@RunWith(AndroidJUnit4.class)
public class PieceNcnnTest {

    /** Logits for the windows of {@link #window}, k = 0, 1, 2. */
    private static final float[][] EXPECTED = {
        {
            12.3204f, -2.1442f, -2.2902f, 0.3938f, -1.8997f, -5.5954f, -7.0482f, -3.3202f,
            -2.0692f, -1.2155f, -5.2716f, -5.8987f, -6.6549f
        },
        {
            11.6316f, -1.7864f, -1.7761f, 0.6914f, -0.2907f, -4.2962f, -5.7574f, -3.8051f,
            -2.7226f, -1.9278f, -4.9954f, -5.7894f, -6.6173f
        },
        {
            11.7037f, -1.5645f, -2.4997f, 0.5097f, -0.5641f, -4.7898f, -6.3820f, -2.9831f,
            -2.7927f, -1.3509f, -3.9977f, -5.0878f, -6.2099f
        },
    };

    /** Stripes that differ by plane, row, column and window. */
    private static void window(float[] into, int at, int k) {
        int size = PieceClassifier.WINDOW_SIZE;
        for (int c = 0; c < 3; c++) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    into[at + (c * size + y) * size + x] =
                            ((x * 3 + y * 5 + c * 85 + k * 40) % 256) / 255f;
                }
            }
        }
    }

    @Test
    public void drawnWindows_giveTheLogitsOfTheSameModelOnADesktop() throws Exception {
        int perWindow = 3 * PieceClassifier.WINDOW_SIZE * PieceClassifier.WINDOW_SIZE;
        float[] windows = new float[EXPECTED.length * perWindow];
        for (int k = 0; k < EXPECTED.length; k++) {
            window(windows, k * perWindow, k);
        }
        try (NcnnPieceClassifier classifier =
                NcnnPieceClassifier.fromAssets(
                        InstrumentationRegistry.getInstrumentation()
                                .getTargetContext()
                                .getAssets())) {
            float[][] logits = classifier.logits(windows, EXPECTED.length);
            assertEquals(EXPECTED.length, logits.length);
            for (int k = 0; k < EXPECTED.length; k++) {
                assertArrayEquals("window " + k, EXPECTED[k], logits[k], 0.01f);
            }
        }
    }
}
