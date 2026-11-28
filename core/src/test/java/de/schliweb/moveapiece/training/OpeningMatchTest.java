/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Which of the trainer's openings a game followed, found from its moves alone. */
public class OpeningMatchTest {

    private static final OpeningLine ITALIAN = OpeningRepository.byId("italian");

    private static List<String> moves(String line, String... more) {
        List<String> moves = new ArrayList<>(OpeningRepository.byId(line).uciMoves());
        moves.addAll(List.of(more));
        return moves;
    }

    @Test
    public void gameContinuedFromAMainLine_followedItToItsEnd() {
        OpeningMatch match = OpeningMatch.find(moves("italian", "c1g5", "h7h6"));

        assertSame(ITALIAN, match.opening());
        assertSame(ITALIAN, match.line());
        assertEquals(10, match.plies());
    }

    @Test
    public void gameThatFollowsAVariation_isNamedAfterIt() {
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");

        OpeningMatch match = OpeningMatch.find(moves("italian:two_knights", "c2c3"));

        assertSame(ITALIAN, match.opening());
        assertSame(twoKnights, match.line());
        assertEquals(twoKnights.uciMoves().size(), match.plies());
    }

    @Test
    public void gameLeftBeforeTheLinesPart_isTheOpeningAndNothingMore() {
        // 1. e4 e5 2. Nf3 Nc6 3. Bc4 and then something no line has.
        OpeningMatch match =
                OpeningMatch.find(List.of("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "h7h6"));

        assertSame(ITALIAN, match.line());
        assertEquals(5, match.plies());
    }

    @Test
    public void gameLeftAtTheMoveThatMakesAVariation_isNamedAfterIt() {
        // 3... Nf6 is the Two Knights; White leaves at once.
        OpeningMatch match =
                OpeningMatch.find(List.of("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "f3g5"));

        assertSame(OpeningRepository.byId("italian:two_knights"), match.line());
        assertEquals(6, match.plies());
    }

    @Test
    public void longestLineWins_whereTwoColoursDrillTheSameLineToDifferentLengths() {
        // With Black the King's Indian goes to 7... Nc6, with White on to 8. d5 Ne7.
        OpeningMatch match = OpeningMatch.find(moves("kings_indian:mar_del_plata", "f3e1"));

        assertSame(OpeningRepository.byId("kings_indian:mar_del_plata"), match.line());
        assertEquals(16, match.plies());
    }

    @Test
    public void gameThatDoesNotReachTheDefiningMoves_followedNoOpening() {
        // 1. e4 e5 2. Nf3 Nc6 is four plies, but neither Spanish, Italian nor Scotch yet.
        assertNull(OpeningMatch.find(List.of("e2e4", "e7e5", "g1f3", "b8c6", "b1c3")));
        // 1. c4 is the English from the first move, but one move is no opening played.
        assertNull(OpeningMatch.find(List.of("c2c4", "g8f6", "d2d4")));
        assertNull(OpeningMatch.find(List.of()));
        assertNull(OpeningMatch.find(List.of("a2a3", "a7a6", "b2b3", "b7b6", "c2c3")));
    }

    @Test
    public void englishFollowedForFourPlies_isTheEnglish() {
        OpeningMatch match = OpeningMatch.find(List.of("c2c4", "e7e5", "b1c3", "g8f6", "e2e4"));

        assertSame(OpeningRepository.byId("english"), match.opening());
        assertEquals(4, match.plies());
    }

    @Test
    public void everyLineOfTheTrainer_isFoundAsItsOwnOpening() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (OpeningLine line : OpeningVariations.library(opening)) {
                OpeningMatch match = OpeningMatch.find(line.uciMoves());
                assertSame(line.id(), opening, match.opening());
                assertEquals(line.id(), line.uciMoves().size(), match.plies());
            }
        }
    }
}
