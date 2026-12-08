/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/**
 * Covers the header-only PGN scan used to offer a "pick which game" list for multi-game files
 * without invoking chesslib's full per-game parser.
 */
public class PgnGamesTest {

    private static final String GAME_1 =
            "[Event \"Test Open\"]\n[White \"Alice\"]\n[Black \"Bob\"]\n[Date \"2024.01.02\"]\n\n1. e4 e5 *\n";
    private static final String GAME_2 =
            "[Event \"Test Open\"]\n[White \"Carol\"]\n[Black \"Dave\"]\n[Date \"2024.01.03\"]\n\n1. d4 d5 *\n";

    @Test
    public void splitGames_singleGame_returnsOneBlock() {
        List<String> games = PgnGames.splitGames(GAME_1);
        assertEquals(1, games.size());
        assertTrue(games.get(0).contains("Alice"));
    }

    @Test
    public void splitGames_multipleGames_splitsAtEventTag() {
        List<String> games = PgnGames.splitGames(GAME_1 + GAME_2);
        assertEquals(2, games.size());
        assertTrue(games.get(0).contains("Alice"));
        assertTrue(games.get(0).contains("Bob"));
        assertTrue(games.get(1).contains("Carol"));
        assertTrue(games.get(1).contains("Dave"));
    }

    @Test
    public void summarize_includesPlayersAndDate() {
        assertEquals("Alice – Bob (2024.01.02)", PgnGames.summarize(GAME_1));
    }

    @Test
    public void summarize_noPlayers_givesTheFirstMovesAndTheResult() {
        assertEquals("1. e4 e5 *", PgnGames.summarize("1. e4 e5 *\n"));
        assertEquals(
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 … 1-0",
                PgnGames.summarize("1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 1-0\n"));
        assertEquals(
                "5... Kd7 6. Kf2",
                PgnGames.summarize("[FEN \"4k3/8/8/8/8/8/8/4K3 b - - 0 5\"]\n\nKd7 Kf2\n"));
        assertEquals("? – ?", PgnGames.summarize("[Event \"Only tags\"]\n"));
    }

    @Test
    public void summarize_readsOnlyTheHeaderNotTagsQuotedInAComment() {
        String game =
                "[White \"Alice\"]\n[Black \"Bob\"]\n\n1. e4 e5 {quoting:\n\n[Event \"Fake\"]\n"
                        + "[White \"Mallory\"]\n[Black \"Eve\"]\n\n1. d4 d5 } 2. Nf3 *\n";
        assertEquals("Alice – Bob", PgnGames.summarize(game));
    }

    @Test
    public void summarizeAll_tellsGamesThatReadTheSameApart() {
        assertEquals(
                List.of("1. e4 e5 1-0 [1]", "1. d4 d5 0-1", "1. e4 e5 1-0 [3]"),
                PgnGames.summarizeAll(
                        List.of("1. e4 e5 1-0\n", "1. d4 d5 0-1\n", "1. e4 e5 1-0\n")));
    }

    @Test
    public void splitGames_movesOnly_aSecondGameOnTheSameLineIsSplitOff() {
        List<String> games = PgnGames.splitGames("1. e4 e5 2. Nf3 Nc6 1-0 1. d4 d5 2. c4 0-1\n");
        assertEquals(2, games.size());
        assertEquals("1. d4 d5 2. c4 0-1", PgnGames.summarize(games.get(1)));
    }

    @Test
    public void splitGames_movesOnly_aCommentAfterTheResultStaysWithItsGame() {
        List<String> games =
                PgnGames.splitGames("1. e4 e5 1-0 {White resigned?}\n\n1. d4 d5 0-1\n");
        assertEquals(2, games.size());
        assertTrue(games.get(0).contains("resigned"));
    }

    @Test
    public void splitGames_movesOnly_aCommentNeverClosedDoesNotSwallowTheNextGame() {
        List<String> games =
                PgnGames.splitGames("1. e4 e5 { never closed 2. Nf3 1-0\n\n1. d4 d5 0-1\n");
        assertEquals(2, games.size());
        assertEquals("1. d4 d5 0-1", PgnGames.summarize(games.get(1)));
    }

    @Test
    public void splitGames_movesOnly_aCommentWithABlankLineClosedLaterStaysOneGame() {
        List<String> games =
                PgnGames.splitGames("1. e4 e5 { a long\n\ncomment } 2. Nf3 1-0\n\n1. d4 d5 0-1\n");
        assertEquals(2, games.size());
        assertTrue(games.get(0).contains("Nf3"));
    }

    @Test
    public void splitGames_untaggedGamesAfterATaggedOne_areGamesOfTheirOwn() {
        String pgn =
                "[Event \"A\"]\n[White \"W\"]\n\n1. e4 e5 1-0\n\n"
                        + "[Event \"B\"]\n\n1. d4 d5 0-1\n\n"
                        + "1. c4 c5 *\n\n1. Nf3 Nf6 *\n";
        List<String> games = PgnGames.splitGames(pgn);
        assertEquals(4, games.size());
        assertTrue(games.get(1).contains("[Event \"B\"]"));
        assertTrue(games.get(2).contains("1. c4 c5"));
        assertTrue(games.get(3).contains("1. Nf3 Nf6"));
    }

    @Test
    public void splitGames_aCommentAfterATaggedGamesResult_staysWithIt() {
        String pgn =
                "[Event \"A\"]\n\n1. e4 e5 1-0\n{A note on the game}\n\n[Event \"B\"]\n\n1. d4 *\n";
        List<String> games = PgnGames.splitGames(pgn);
        assertEquals(2, games.size());
        assertTrue(games.get(0).contains("A note on the game"));
    }

    @Test
    public void splitGames_aCommentOfSeveralParagraphsAfterTheResult_staysWithItsGame() {
        String one =
                "[Event \"Annotated\"]\n[White \"A\"]\n[Black \"B\"]\n[Result \"1-0\"]\n\n"
                        + "1. e4 e5 2. Nf3 1-0 {Final remarks: White played well.\n\n"
                        + "Black should have tried 2... d6 instead.}\n";
        assertEquals(1, PgnGames.splitGames(one).size());

        String withNext =
                "[Event \"A\"]\n\n1. e4 e5 1-0 {a note\n\nover a blank line} 1. d4 d5 0-1\n\n"
                        + "1. c4 c5 *\n";
        List<String> games = PgnGames.splitGames(withNext);
        assertEquals(3, games.size());
        assertTrue(games.get(0).contains("over a blank line}"));
        assertTrue(games.get(1).contains("1. d4 d5"));
        assertTrue(games.get(2).contains("1. c4 c5"));
    }

    @Test
    public void splitGames_movesOnly_aMultiLineCommentAfterTheResult_staysWithItsGame() {
        String pgn = "1. e4 e5 1-0 {a note\n\nwith 2. d4 in it}\n\n1. d4 d5 *\n";
        List<String> games = PgnGames.splitGames(pgn);
        assertEquals(2, games.size());
        assertTrue(games.get(0).contains("with 2. d4 in it}"));
    }

    @Test
    public void summarize_unknownDate_omitsDateSuffix() {
        String withUnknownDate =
                "[Event \"Test\"]\n[White \"Alice\"]\n[Black \"Bob\"]\n[Date \"????.??.??\"]\n\n1. e4 *\n";
        assertEquals("Alice – Bob", PgnGames.summarize(withUnknownDate));
    }
}
