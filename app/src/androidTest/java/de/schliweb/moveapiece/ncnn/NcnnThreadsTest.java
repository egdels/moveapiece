/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import static org.junit.Assert.assertEquals;

import android.content.res.AssetManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.schliweb.moveapiece.engine.MaiaNetwork;
import de.schliweb.moveapiece.vision.PieceClassifier;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * The networks are used from threads that come and go: every Maia game has a thread of its own, a
 * photo is read on another. NCNN's OpenMP runtime stops the process when it is used again after
 * the last thread that used it has ended, so {@link NcnnNet} keeps all calls on one thread; these
 * tests fail by taking the test process down if it does not.
 */
@RunWith(AndroidJUnit4.class)
public class NcnnThreadsTest {

    private interface Job {
        void run() throws Exception;
    }

    private static AssetManager assets() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getAssets();
    }

    /** Loads the piece recogniser, reads one window with it and closes it. */
    private static void readOneWindow() throws Exception {
        int size = PieceClassifier.WINDOW_SIZE;
        try (NcnnPieceClassifier classifier = NcnnPieceClassifier.fromAssets(assets())) {
            assertEquals(
                    PieceClassifier.CLASSES,
                    classifier.logits(new float[3 * size * size], 1)[0].length);
        }
    }

    /** Loads Maia, evaluates one (empty) position with it and closes it. */
    private static void evaluateOnePosition() throws Exception {
        try (MaiaNetwork maia = NcnnMaiaNetwork.fromAssets(assets())) {
            float[] tokens = new float[MaiaNetwork.SQUARES * MaiaNetwork.TOKEN_SIZE];
            assertEquals(MaiaNetwork.POLICY_SIZE, maia.evaluate(tokens, 1500, 1500).policy.length);
        }
    }

    /** Runs {@code job} on a thread of its own and returns when that thread has ended. */
    private static void onAThreadThatEnds(Job job) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread thread =
                new Thread(
                        () -> {
                            try {
                                job.run();
                            } catch (Throwable t) {
                                failure.set(t);
                            }
                        });
        thread.start();
        thread.join();
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }

    @Test
    public void pieceRecogniser_afterTheThreadThatUsedItHasEnded() throws Exception {
        onAThreadThatEnds(NcnnThreadsTest::readOneWindow);
        readOneWindow();
    }

    @Test
    public void maia_afterTheThreadThatUsedItHasEnded() throws Exception {
        onAThreadThatEnds(NcnnThreadsTest::evaluateOnePosition);
        evaluateOnePosition();
    }

    @Test
    public void pieceRecogniser_afterMaiaOnAThreadThatHasEnded() throws Exception {
        onAThreadThatEnds(NcnnThreadsTest::evaluateOnePosition);
        readOneWindow();
        onAThreadThatEnds(NcnnThreadsTest::readOneWindow);
        evaluateOnePosition();
    }
}
