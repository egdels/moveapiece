/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

/** Starting Maia without blocking the caller, and a Maia that was shut down. */
public class MaiaEngineLifecycleTest {

    private final LinkedBlockingQueue<String> events = new LinkedBlockingQueue<>();

    private final MaiaEngineListener listener =
            new MaiaEngineListener() {
                @Override
                public void onReady() {
                    events.add("ready");
                }

                @Override
                public void onBestMove(String bestMoveUci, float win, float draw, float loss) {
                    events.add("move:" + bestMoveUci);
                }

                @Override
                public void onEngineError(Exception error) {
                    events.add("error:" + error.getMessage());
                }
            };

    @Test
    public void startFromASource_opensTheModelOnTheEnginesThreadAndReportsFailures()
            throws Exception {
        MaiaEngine engine = new MaiaEngine(Runnable::run);
        engine.setListener(listener);
        String[] openedOn = new String[1];

        engine.start(
                () -> {
                    openedOn[0] = Thread.currentThread().getName();
                    throw new IOException("no model");
                });

        assertEquals("error:no model", events.poll(5, TimeUnit.SECONDS));
        assertTrue(openedOn[0] != null && !openedOn[0].equals(Thread.currentThread().getName()));
        engine.shutdown();
    }

    @Test
    public void moveProbabilities_areNullWithoutAModel() throws Exception {
        MaiaEngine engine = new MaiaEngine(Runnable::run);
        engine.moveProbabilities(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                List.of("e2e4"),
                found -> events.add("probabilities:" + found));
        assertEquals("probabilities:null", events.poll(5, TimeUnit.SECONDS));
        engine.shutdown();
    }

    @Test
    public void afterShutdown_nothingThrowsAndNothingIsDelivered() throws Exception {
        MaiaEngine engine = new MaiaEngine(Runnable::run);
        engine.setListener(listener);
        engine.shutdown();

        engine.start(() -> null);
        engine.setElo(1500);
        engine.setPosition("e2e4");
        engine.go();
        engine.goFromBook("e7e5");
        engine.moveProbabilities(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                List.of("e2e4"),
                found -> events.add("probabilities"));
        engine.shutdown();

        assertNull(events.poll(200, TimeUnit.MILLISECONDS));
    }
}
