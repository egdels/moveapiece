/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * Reading PGN as other programs and people write it, and as it breaks: comments and variations left
 * open or closed where they do not belong, results, spellings, nesting, and texts that are no PGN.
 */
public class PgnReadingTest {

    private static ChessGame load(String pgn) {
        ChessGame game = new ChessGame();
        assertTrue("not loaded: " + pgn, game.loadPgn(pgn));
        return game;
    }

    private static String result(ChessGame game) {
        Matcher m = Pattern.compile("\\[Result \"([^\"]*)\"]").matcher(game.toFullPgn("W", "B"));
        assertTrue(m.find());
        return m.group(1);
    }

    @Test
    public void anUnclosedCommentKeepsTheMovesBeforeItAndSaysSo() {
        String file =
                "[Event \"A\"]\n\n1. e4 {open comment e5 2. Nf3 *\n\n[Event \"B\"]\n\n1. d4 d5 *\n";

        List<String> games = PgnGames.splitGames(file);
        assertEquals(2, games.size());
        ChessGame first = load(games.get(0));
        assertEquals("e2e4", first.toFullUciMoveList());
        assertTrue(first.pgnReadInPart());
        ChessGame second = load(games.get(1));
        assertEquals("d2d4 d7d5", second.toFullUciMoveList());
        assertFalse(second.pgnReadInPart());
    }

    @Test
    public void aGameRightAfterAnUnclosedCommentWithoutABlankLineIsItsOwn() {
        String file = "[Event \"A\"]\n\n1. e4 {open\n[Event \"B\"]\n\n1. d4 {fine} d5 *\n";

        List<String> games = PgnGames.splitGames(file);

        assertEquals(2, games.size());
        assertEquals("d2d4 d7d5", load(games.get(1)).toFullUciMoveList());
    }

    @Test
    public void anUnclosedVariationSaysSo() {
        ChessGame game = load("[Event \"A\"]\n\n1. e4 e5 (1... c5 2. Nf3 *\n");

        assertEquals("e2e4 e7e5", game.toFullUciMoveList());
        assertTrue(game.pgnReadInPart());
    }

    @Test
    public void loadingAnythingElseForgetsThePartialRead() {
        ChessGame game = load("[Event \"A\"]\n\n1. e4 {open\n");
        game.reset();
        assertFalse(game.pgnReadInPart());
    }

    @Test
    public void aStrayClosingBraceIsPassedOver() {
        assertEquals(
                "e2e4 e7e5 g1f3",
                load("[Event \"A\"]\n\n1. e4 } e5 2. Nf3 *\n").toFullUciMoveList());
    }

    @Test
    public void aSemicolonCommentEndsAtTheLineEnd() {
        ChessGame game = load("[Event \"A\"]\n\n1. e4 e5 ; a comment 1-0 {\n2. Nf3 *\n");

        assertEquals("e2e4 e7e5 g1f3", game.toFullUciMoveList());
        assertFalse(game.pgnReadInPart());
    }

    @Test
    public void aSemicolonInsideABraceCommentIsPartOfIt() {
        ChessGame game = load("[Event \"A\"]\n\n1. e4 e5 {a; b} 1-0\n");

        assertEquals("e2e4 e7e5", game.toFullUciMoveList());
        assertEquals("1-0", result(game));
        assertTrue(game.toFullPgn("W", "B").endsWith("1. e4 e5 1-0\n"));
    }

    @Test
    public void aTagLineInAClosedCommentStaysInTheGame() {
        String pgn = "[Event \"A\"]\n\n1. e4 {a comment\n\n[Event \"X\"]\n} e5 2. Nf3 *\n";

        assertEquals(1, PgnGames.splitGames(pgn).size());
        assertEquals("e2e4 e7e5 g1f3", load(pgn).toFullUciMoveList());
    }

    @Test
    public void aCommentQuotingAWholeGameStaysOneComment() {
        String pgn =
                "[Event \"A\"]\n\n1. e4 {Compare:\n\n[Event \"Q\"]\n[White \"X\"]\n\n"
                        + "1. d4 d5 1-0}\ne5 2. Nf3 *\n\n[Event \"B\"]\n\n1. c4 *\n";

        List<String> games = PgnGames.splitGames(pgn);

        assertEquals(2, games.size());
        assertEquals("e2e4 e7e5 g1f3", load(games.get(0)).toFullUciMoveList());
        assertEquals("c2c4", load(games.get(1)).toFullUciMoveList());
    }

    @Test
    public void deeplyNestedVariationsAreReadQuickly() {
        StringBuilder pgn = new StringBuilder("[Event \"N\"]\n\n1. e4 ");
        for (int i = 0; i < 100_000; i++) {
            pgn.append("( 1. d4 {c} ");
        }
        for (int i = 0; i < 100_000; i++) {
            pgn.append(") ");
        }
        pgn.append("e5 *\n");
        long start = System.nanoTime();

        ChessGame game = load(pgn.toString());

        assertEquals("e2e4 e7e5", game.toFullUciMoveList());
        assertTrue((System.nanoTime() - start) / 1_000_000 < 5_000);
    }

    @Test
    public void theResultComesFromTheMovesWhenTheTagSaysNothing() {
        assertEquals("1-0", result(load("[Event \"A\"]\n\n1. e4 e5 1-0\n")));
        assertEquals("0-1", result(load("[Event \"A\"]\n[Result \"*\"]\n\n1. e4 e5 0-1\n")));
        assertEquals(
                "1/2-1/2",
                result(load("[Event \"A\"]\n[Result \"White wins\"]\n\n1. e4 e5 1/2-1/2\n")));
    }

    @Test
    public void aResultTagThatIsNoResultIsDropped() {
        assertEquals("*", result(load("[Event \"A\"]\n[Result \"White wins\"]\n\n1. e4 e5\n")));
    }

    @Test
    public void aFinalMateGivesTheResult() {
        assertEquals("0-1", result(load("[Event \"A\"]\n\n1. f3 e5 2. g4 Qh4\n")));
    }

    @Test
    public void otherProgramsSpellingsAreRead() {
        assertEquals("e2e4 e7e5 g1f3", load("1. e2-e4 e7-e5 2. Ng1-f3 *\n").toFullUciMoveList());
        assertEquals("e2e4 e7e5 g1f3", load("1. e2e4 e7e5 2. Ng1xf3 *\n").toFullUciMoveList());
        assertEquals("e2e4 e7e5 g1f3", load("1.e4 e5 2.Ngf3 *\n").toFullUciMoveList());
        assertEquals(
                "e2e4 e7e5 g1f3 b8c6",
                load("1. e4! e5?! 2. Nf3!! $1 Nc6 ! *\n").toFullUciMoveList());
        assertEquals(
                "e7e8q",
                load("[FEN \"8/4P3/8/8/8/8/k7/4K3 w - - 0 1\"]\n\n1. e8Q *\n").toFullUciMoveList());
        assertEquals(
                "e5d6",
                load("[FEN \"4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2\"]\n\n2. exd6 e.p. *\n")
                        .toFullUciMoveList());
        assertEquals(
                "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 e1g1",
                load("1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. 0-0 *\n").toFullUciMoveList());
    }

    @Test
    public void anAmbiguousOrIllegalMoveRefusesTheGame() {
        ChessGame game = new ChessGame();
        assertFalse(game.loadPgn("[Event \"A\"]\n\n1. e4 e5 2. Ke3 *\n"));
        assertTrue(game.startsFromStandardPosition());
        // Both knights reach d2.
        assertFalse(game.loadPgn("[FEN \"4k3/8/8/8/8/8/8/1N2KN2 w - - 0 1\"]\n\n1. Nd2 *\n"));
        assertTrue(game.loadPgn("[FEN \"4k3/8/8/8/8/8/8/1N2KN2 w - - 0 1\"]\n\n1. Nbd2 *\n"));
    }

    @Test
    public void aFileOfMovesOnlyIsSplitAtEachResult() {
        List<String> games = PgnGames.splitGames("1. e4 e5 1-0\n\n1. d4 d5 0-1\n");

        assertEquals(2, games.size());
        assertEquals("d2d4 d7d5", load(games.get(1)).toFullUciMoveList());
        assertEquals(1, PgnGames.splitGames("1. e4 e5 *\n").size());
    }

    @Test
    public void aHugeMoveCounterInAFenTagLoads() {
        ChessGame game =
                load(
                        "[FEN \"4k3/8/8/8/8/8/8/R3K3 w - - 0 9223372036854775807\"]\n[SetUp \"1\"]\n\n"
                                + "1. Ra2 *\n");

        assertEquals("a1a2", game.toFullUciMoveList());
        assertTrue(game.startFen().endsWith(" 0 100000"));
    }

    @Test
    public void textThatIsNoPgnGivesNoGame() {
        ChessGame game = new ChessGame();
        assertFalse(game.loadPgn("Hello, this is a letter about the weather.\n"));
        assertFalse(game.loadPgn(""));
        assertFalse(game.loadPgn("1. e4 ß e5 *\n"));
    }

    @Test
    public void writingAndReadingAgainIsAFixedPoint() {
        String[] samples = {
            "[Event \"A\"]\n[White \"Strauß\"]\n[Black \"Ünal\"]\n\n1. e4 {c} e5 (1... c5) 2. Nf3 1-0\n",
            "[Event \"B\"]\n[SetUp \"1\"]\n[FEN \"4k3/8/8/8/8/8/8/R3K3 b - - 0 7\"]\n\n7... Kd7 8. Ra7+ *\n",
            "[Event \"C\"]\n\n1. f3 e5 2. g4 Qh4#\n",
            "[Event \"D\"]\n[Variant \"Chess960\"]\n\n"
                    + "1. e4 e5 2. Nf3 Nf6 3. Bc4 Bc5 4. O-O O-O *\n",
        };
        LocalDate day = LocalDate.of(2000, 1, 1);
        for (String sample : samples) {
            String once = load(sample).toFullPgn(null, "W", "B", day);
            String twice = load(once).toFullPgn(null, "W", "B", day);
            assertEquals(once, twice);
        }
    }

    /**
     * Random text, PGN cut off anywhere and random bytes: reading always ends, without an
     * exception, and leaves either a game or the start position.
     */
    @Test
    public void fuzzedTextAlwaysEnds() {
        Random random = new Random(7);
        String sample =
                "[Event \"A\"]\n[White \"X\"]\n\n1. e4 {a (b} e5 (1... c5 {x} (1... e6)) ; c\n"
                        + "2. Nf3 $1 Nc6 3. Bb5 a6 1-0\n\n[Event \"B\"]\n\n1. d4 d5 *\n";
        String alphabet = "{}();[]\"%$!?*-/.0123456789abcdefghKQRBNOx+#=\n ßé";
        for (int round = 0; round < 3000; round++) {
            String text;
            switch (round % 3) {
                case 0 -> text = sample.substring(0, random.nextInt(sample.length() + 1));
                case 1 -> {
                    StringBuilder b = new StringBuilder();
                    int length = random.nextInt(200);
                    for (int i = 0; i < length; i++) {
                        b.append(alphabet.charAt(random.nextInt(alphabet.length())));
                    }
                    text = b.toString();
                }
                default -> {
                    byte[] bytes = new byte[random.nextInt(300)];
                    random.nextBytes(bytes);
                    text =
                            random.nextBoolean()
                                    ? PgnText.decode(bytes)
                                    : new String(bytes, StandardCharsets.ISO_8859_1);
                }
            }
            for (String game : PgnGames.splitGames(text)) {
                ChessGame read = new ChessGame();
                if (!read.loadPgn(game)) {
                    assertTrue(read.startsFromStandardPosition());
                    assertEquals(0, read.moveCount());
                }
                PgnGames.summarize(game);
            }
        }
    }
}
