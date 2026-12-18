/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import de.schliweb.moveapiece.ncnn.NcnnMaiaNetwork;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Runs {@link MaiaEngine} end to end on the NCNN model the app ships and compares its move with the
 * one the reference PyTorch implementation picks for the same game and rating - the cases of the
 * desktop's {@code MaiaEngineGoldenTest}, from the same {@code maia3_golden.txt} (see
 * MAIA_PROVENANCE.md).
 */
@RunWith(AndroidJUnit4.class)
public class MaiaNcnnGoldenTest {

    private static final String GOLDEN = "maia3_golden.txt";
    private static final long TIMEOUT_SECONDS = 30;

    private MaiaEngine engine;
    private volatile float topProbability;
    private final BlockingQueue<String> moves = new LinkedBlockingQueue<>();
    private final AtomicReference<Exception> error = new AtomicReference<>();

    @Before
    public void startEngine() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        engine = new MaiaEngine(Runnable::run); // callbacks inline, on the engine's thread
        CountDownLatch ready = new CountDownLatch(1);
        engine.setListener(
                new MaiaEngineListener() {
                    @Override
                    public void onReady() {
                        ready.countDown();
                    }

                    @Override
                    public void onBestMove(String bestMoveUci, float win, float draw, float loss) {
                        moves.add(bestMoveUci == null ? "(none)" : bestMoveUci);
                    }

                    @Override
                    public void onTopProbability(float probability) {
                        topProbability = probability;
                    }

                    @Override
                    public void onEngineError(Exception e) {
                        error.set(e);
                        ready.countDown();
                        moves.add("(error)");
                    }
                });
        engine.startWith(() -> NcnnMaiaNetwork.fromAssets(app.getAssets()));
        if (!ready.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            fail("engine did not become ready in time");
        }
        if (error.get() != null) {
            throw error.get();
        }
    }

    @After
    public void stopEngine() {
        engine.shutdown();
    }

    @Test
    public void everyReferenceCase_picksTheReferenceMoveWithItsProbability() throws Exception {
        Context test = InstrumentationRegistry.getInstrumentation().getContext();
        List<String> mismatches = new ArrayList<>();
        int cases = 0;
        try (BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(
                                test.getAssets().open(GOLDEN), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] fields = line.split(";", -1);
                engine.setElo(Integer.parseInt(fields[0]));
                engine.setPosition(fields[3]);
                engine.go();
                String actual = moves.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (error.get() != null) {
                    throw error.get();
                }
                cases++;
                // The file gives the probability to three places.
                if (!fields[1].equals(actual)
                        || Math.abs(Float.parseFloat(fields[2]) - topProbability) > 0.002f) {
                    mismatches.add(line + " -> " + actual + " " + topProbability);
                }
            }
        }
        assertTrue("suspiciously few reference cases: " + cases, cases > 400);
        assertEquals(
                mismatches.size() + " of " + cases + " differ: " + mismatches,
                0,
                mismatches.size());
    }
}
