/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import de.schliweb.moveapiece.engine.MaiaEngine;
import de.schliweb.moveapiece.engine.MaiaEngineListener;
import de.schliweb.moveapiece.engine.MaiaRatings;
import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

/**
 * {@link MaiaEngine#goFromBook} against the bundled model, at the engine's default rating of 1500:
 * where a player of that rating commonly plays something else than the line's move, Maia sometimes
 * does too; where the line's move is the only common one, it always plays that.
 */
public class MaiaEngineLineDeviationTest {

    private static final int DRAWS = 200;

    @Test
    public void ruyLopezThirdMove_isSometimesTheItalianBishop() throws Exception {
        // 3. Bb5 has 23 % at 1500 and 3. Bc4 45 %.
        Set<String> played = draw("e2e4 e7e5 g1f3 b8c6", "f1b5");

        assertTrue(played.toString(), played.contains("f1b5"));
        assertTrue(played.toString(), played.contains("f1c4"));
        // Only moves with at least 10 % come up: there cannot be many.
        assertTrue(played.toString(), played.size() <= 5);
    }

    @Test
    public void openSicilianKnightDevelopment_isAlwaysPlayed() throws Exception {
        // 5. Nc3 has 83 %; no other move reaches 10 %.
        assertEquals(Set.of("b1c3"), draw("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6", "b1c3"));
    }

    /** The moves {@link MaiaEngine#goFromBook} reports over {@link #DRAWS} draws. */
    private static Set<String> draw(String movesUci, String bookUci) throws Exception {
        MaiaEngine engine = new MaiaEngine(Runnable::run);
        BlockingQueue<Object> replies = new LinkedBlockingQueue<>();
        engine.setListener(
                new MaiaEngineListener() {
                    @Override
                    public void onReady() {
                        replies.add(Boolean.TRUE);
                    }

                    @Override
                    public void onBestMove(String bestMoveUci, float win, float draw, float loss) {
                        replies.add(bestMoveUci);
                    }

                    @Override
                    public void onEngineError(Exception e) {
                        replies.add(e);
                    }
                });
        try (InputStream model = openModel()) {
            engine.start(model);
        }
        try {
            take(replies);
            engine.setPosition(movesUci);
            Set<String> played = new TreeSet<>();
            for (int i = 0; i < DRAWS; i++) {
                engine.goFromBook(bookUci);
                played.add((String) take(replies));
            }
            return played;
        } finally {
            engine.shutdown();
        }
    }

    private static Object take(BlockingQueue<Object> replies) throws Exception {
        Object reply = replies.poll(30, TimeUnit.SECONDS);
        if (reply == null) {
            fail("engine did not answer in time");
        }
        if (reply instanceof Exception) {
            throw (Exception) reply;
        }
        return reply;
    }

    private static InputStream openModel() throws IOException {
        InputStream in =
                MaiaEngineLineDeviationTest.class.getResourceAsStream(MaiaRatings.MODEL_RESOURCE);
        if (in == null) {
            throw new IOException("Missing test resource: " + MaiaRatings.MODEL_RESOURCE);
        }
        return in;
    }
}
