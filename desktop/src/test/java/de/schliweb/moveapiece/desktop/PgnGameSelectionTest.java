/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class PgnGameSelectionTest {

    @Test
    public void options_areNumberedAndKeepTheOriginalGameOrder() {
        List<String> games =
                List.of(
                        game("First White", "First Black", "1. e4 e5 *"),
                        game("Second White", "Second Black", "1. d4 d5 *"));

        List<GameController.PgnGameOption> options = GameController.pgnGameOptions(games);

        assertEquals(2, options.size());
        assertEquals(0, options.get(0).index());
        assertEquals(1, options.get(1).index());
        assertEquals(entry(1, options.get(0).summary()), options.get(0).toString());
        assertEquals(entry(2, options.get(1).summary()), options.get(1).toString());
        assertTrue(options.get(0).summary().contains("First White – First Black"));
        assertTrue(options.get(1).summary().contains("Second White – Second Black"));
        assertTrue(games.get(options.get(1).index()).contains("Second White"));
    }

    @Test
    public void identicalSummaries_areDistinctAndRetainTheirPositions() {
        String repeated = game("Same White", "Same Black", "1. e4 e5 *");

        List<GameController.PgnGameOption> options =
                GameController.pgnGameOptions(List.of(repeated, repeated));

        assertEquals(0, options.get(0).index());
        assertEquals(1, options.get(1).index());
        // The entry's number tells them apart; no place suffix besides.
        assertEquals(options.get(0).summary(), options.get(1).summary());
        assertFalse(options.get(0).summary().contains("[1]"));
        assertEquals(entry(1, options.get(0).summary()), options.get(0).toString());
        assertEquals(entry(2, options.get(1).summary()), options.get(1).toString());
    }

    @Test
    public void longNamesAndTheirDifferentEndings_areKeptInTheFullSummary() {
        String common = "Alexandria-" + "ABCDEFGHIJKLMNOPQRSTUVWXYZ-".repeat(4);
        String first = common + "FIRST";
        String second = common + "SECOND";

        List<GameController.PgnGameOption> options =
                GameController.pgnGameOptions(
                        List.of(
                                game(first, "Opponent", "1. e4 e5 *"),
                                game(second, "Opponent", "1. d4 d5 *")));

        assertTrue(options.get(0).summary().contains(first));
        assertTrue(options.get(1).summary().contains(second));
        assertTrue(options.get(0).toString().contains(first));
        assertTrue(options.get(1).toString().contains(second));
    }

    @Test
    public void numbersFromAThousandOn_haveNoGroupingSeparator() {
        assertEquals(entry(1000, "x"), new GameController.PgnGameOption(999, "x").toString());
        assertEquals(entry(12345, "x"), new GameController.PgnGameOption(12344, "x").toString());
        assertTrue(entry(1000, "x").contains("1000"));
    }

    /** The entry as the user's language writes it, with the number as plain text. */
    private static String entry(int number, String summary) {
        return Messages.get("pgn_game_option_format", Integer.toString(number), summary);
    }

    private static String game(String white, String black, String moves) {
        return "[White \"" + white + "\"]\n[Black \"" + black + "\"]\n\n" + moves;
    }
}
