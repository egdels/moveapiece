/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import de.schliweb.moveapiece.engine.MaiaEngine;
import de.schliweb.moveapiece.engine.MaiaEngineListener;
import de.schliweb.moveapiece.engine.MaiaRatings;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Runs {@link MaiaEngine} end to end through ONNX Runtime and compares its move with the one the
 * reference PyTorch implementation picks for the same game and rating. The expectations live in
 * {@code maia3_golden.txt}, written by {@code tools/maia3/export_onnx.py} (see MAIA_PROVENANCE.md);
 * only moves that lead the runner-up by at least five percentage points are in there.
 *
 * <p>The games cover openings, castling, a repeated position, promotions that are and are not the
 * best move, an en passant capture on offer, and a batch of random move sequences, each at five
 * ratings from 800 to 2400 - so the history, the flipped view for Black and the move slots all have
 * to be right.
 */
public class MaiaEngineGoldenTest {

    private static final String GOLDEN = "maia3_golden.txt";
    private static final long TIMEOUT_SECONDS = 30;

    private MaiaEngine engine;
    private volatile float topProbability;
    private final BlockingQueue<String> moves = new LinkedBlockingQueue<>();
    private final AtomicReference<Exception> error = new AtomicReference<>();

    @Before
    public void startEngine() throws Exception {
        engine = new MaiaEngine(Runnable::run); // no UI thread in this test - run inline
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
        try (InputStream model =
                MaiaEngineGoldenTest.class.getResourceAsStream(MaiaRatings.MODEL_RESOURCE)) {
            if (model == null) {
                throw new IOException("Missing test resource: " + MaiaRatings.MODEL_RESOURCE);
            }
            engine.start(model);
        }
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

    private String bestMove(int elo, String movesUci) throws Exception {
        engine.setElo(elo);
        engine.setPosition(movesUci);
        engine.go();
        String move = moves.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (move == null) {
            fail("engine did not report a move in time");
        }
        if (error.get() != null) {
            throw error.get();
        }
        return move;
    }

    @Test
    public void moveProbabilities_agreeWithTheMovePickedAndLeaveThePositionAlone()
            throws Exception {
        List<String> game = List.of("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5a4");
        engine.setElo(1500);
        engine.setPosition("d2d4 d7d5");
        BlockingQueue<List<Map<String, Float>>> found = new LinkedBlockingQueue<>();
        engine.moveProbabilities(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", game, found::add);
        List<Map<String, Float>> chances = found.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        engine.go();
        String afterD5 = moves.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertEquals(bestMove(1500, "d2d4 d7d5"), afterD5);

        assertEquals(game.size(), chances.size());
        for (int ply = 0; ply < game.size(); ply++) {
            Map<String, Float> chance = chances.get(ply);
            assertEquals(1.0, chance.values().stream().mapToDouble(f -> f).sum(), 1e-3);
            assertEquals(
                    bestMove(1500, String.join(" ", game.subList(0, ply))),
                    Collections.max(chance.entrySet(), Map.Entry.comparingByValue()).getKey());
            assertEquals(Collections.max(chance.values()), topProbability, 1e-6);
        }
        assertEquals(20, chances.get(0).size());
    }

    /** The moves as Stockfish writes them have to be found among Maia's. */
    @Test
    public void moveProbabilities_knowCastlingPromotionAndEnPassantForBothSides() throws Exception {
        assertEveryMoveKnown(
                "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", List.of("e1g1", "e8c8", "a1a7", "h8h1"));
        assertEveryMoveKnown(
                "r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1", List.of("e8g8", "e1c1", "a8a7"));
        assertEveryMoveKnown("8/P3k3/8/8/8/8/p3K3/8 w - - 0 1", List.of("a7a8q", "a2a1n"));
        assertEveryMoveKnown(
                "4k3/3p4/8/4P3/5p2/8/6P1/4K3 b - - 0 1",
                List.of("d7d5", "e5d6", "e8d7", "g2g4", "f4g3"));
        BlockingQueue<String> broken = new LinkedBlockingQueue<>();
        engine.moveProbabilities(
                "4k3/8/8/8/8/8/8/4K3 w - - 0 1",
                List.of("no move"),
                found -> broken.add(String.valueOf(found)));
        assertEquals("null", broken.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    private void assertEveryMoveKnown(String startFen, List<String> game) throws Exception {
        BlockingQueue<List<Map<String, Float>>> found = new LinkedBlockingQueue<>();
        engine.moveProbabilities(startFen, game, found::add);
        List<Map<String, Float>> chances = found.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        for (int ply = 0; ply < game.size(); ply++) {
            assertTrue(
                    game.get(ply) + " in " + chances.get(ply).keySet(),
                    chances.get(ply).containsKey(game.get(ply)));
        }
    }

    @Test
    public void everyReferenceCase_picksTheReferenceMove() throws Exception {
        List<String> mismatches = new ArrayList<>();
        int cases = 0;
        try (BufferedReader reader =
                new BufferedReader(
                        new InputStreamReader(
                                MaiaEngineGoldenTest.class.getResourceAsStream(GOLDEN),
                                StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] fields = line.split(";", -1);
                int elo = Integer.parseInt(fields[0]);
                String expected = fields[1];
                String actual = bestMove(elo, fields[3]);
                cases++;
                if (!expected.equals(actual)) {
                    mismatches.add(line + " -> " + actual);
                }
            }
        }
        assertTrue("suspiciously few reference cases: " + cases, cases > 400);
        assertTrue(
                mismatches.size() + " of " + cases + " differ, first: " + first(mismatches),
                mismatches.isEmpty());
    }

    /**
     * The rating is an input of the one model, so it must change the answer without a reload. After
     * a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2 the reference promotes at once at 800 (b7a8q) but
     * first takes back on g2 at 1500 (f1g2).
     */
    @Test
    public void rating_changesTheMoveOnTheSameEngine() throws Exception {
        String line = "a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2";
        String at800 = bestMove(800, line);
        String at1500 = bestMove(1500, line);
        assertEquals("b7a8q", at800);
        assertEquals("f1g2", at1500);
        assertNotEquals(at800, at1500);
    }

    /** A game set up from a position starts its history there; the engine must still answer. */
    @Test
    public void positionFromFen_returnsALegalLookingMove() throws Exception {
        engine.setElo(1500);
        engine.setPosition("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1", "");
        engine.go();
        String move = moves.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertTrue("unexpected move " + move, move != null && move.matches("e[12][a-h][1-8]"));
    }

    private static String first(List<String> items) {
        return items.isEmpty() ? "" : items.get(0);
    }
}
