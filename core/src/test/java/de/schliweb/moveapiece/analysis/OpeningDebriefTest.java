/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.training.OpeningMatch;
import de.schliweb.moveapiece.training.OpeningRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Test;

/**
 * The analysis's word on the opening: the line and its last move, and the first mistake after it.
 */
public class OpeningDebriefTest {

    /** The Italian main line, 1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 O-O, and six more. */
    private static final List<String> GAME = new ArrayList<>();

    private static final List<String> SAN =
            List.of(
                    "e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d3", "O-O", "Bg5", "h6",
                    "Bh4", "g5", "Nxg5", "hxg5");

    static {
        GAME.addAll(OpeningRepository.byId("italian").uciMoves());
        GAME.addAll(List.of("c1g5", "h7h6", "g5h4", "g7g5", "f3g5", "h6g5"));
    }

    /** Evals from the side to move; {@code losses[ply]} is what the move at that ply loses. */
    private static List<Integer> evals(int... losses) {
        List<Integer> evals = new ArrayList<>();
        int forMover = 20;
        evals.add(forMover);
        for (int loss : losses) {
            forMover = -(forMover - loss);
            evals.add(forMover);
        }
        return evals;
    }

    private static OpeningDebrief debrief(Set<Side> sides, int... losses) {
        OpeningMatch match = OpeningMatch.find(GAME);
        PostGameReport report = PostGameReport.of(GAME, evals(losses), SAN, 0, match.plies());
        return OpeningDebrief.of(match, report, GAME, SAN, sides);
    }

    @Test
    public void namesTheLineAndItsLastMove() {
        OpeningDebrief debrief = debrief(Set.of(Side.WHITE), new int[16]);

        assertSame(OpeningRepository.byId("italian"), debrief.line());
        assertEquals(10, debrief.bookPlies());
        assertEquals("5...", debrief.lastBookLabel());
        assertEquals("O-O", debrief.lastBookSan());
        assertEquals(3, debrief.movesAfterLine());
        assertNull(debrief.firstMistake());
        assertEquals(0, debrief.mistakeMove());
    }

    @Test
    public void firstMistakeAfterTheLine_isCountedInItsSidesMoves() {
        int[] losses = new int[16];
        losses[14] = 400; // 8. Nxg5: White's third move after the line
        OpeningDebrief debrief = debrief(Set.of(Side.WHITE), losses);

        assertEquals("8.", debrief.firstMistake().plyLabel());
        assertEquals("Nxg5", debrief.firstMistake().san());
        assertEquals(MoveQuality.BLUNDER, debrief.firstMistake().quality());
        assertEquals(3, debrief.mistakeMove());

        losses[11] = 200; // 6... h6: Black's first move after the line
        assertEquals(1, debrief(Set.of(Side.BLACK), losses).mistakeMove());
        assertEquals(
                "6...", debrief(Set.of(Side.WHITE, Side.BLACK), losses).firstMistake().plyLabel());
        // Asked for White only, Black's mistake is not it.
        assertEquals("8.", debrief(Set.of(Side.WHITE), losses).firstMistake().plyLabel());
    }

    @Test
    public void inaccuraciesAndBookMoves_areNoMistakes() {
        int[] losses = new int[16];
        losses[2] = 500; // a book move, whatever the engine thinks of it
        losses[10] = 80; // an inaccuracy
        OpeningDebrief debrief = debrief(Set.of(Side.WHITE), losses);

        assertNull(debrief.firstMistake());
    }

    @Test
    public void gameLeftAtTheVariationsOwnMove_needsNoLastMoveNamed() {
        // 1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 is the Two Knights; White leaves it at once.
        List<String> left = List.of("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "f3g5");
        OpeningMatch match = OpeningMatch.find(left);
        PostGameReport report = PostGameReport.of(left, evals(new int[7]), List.of(), 0, 6);
        assertTrue(
                OpeningDebrief.of(match, report, left, List.of(), Set.of(Side.WHITE))
                        .endsWithTheVariationsOwnMove());

        // Followed further, or a main line: the last book move is worth naming.
        List<String> further = new ArrayList<>(left.subList(0, 6));
        further.addAll(List.of("d2d3", "f8e7", "a2a3"));
        OpeningMatch longer = OpeningMatch.find(further);
        assertEquals(8, longer.plies());
        PostGameReport longerReport =
                PostGameReport.of(further, evals(new int[9]), List.of(), 0, 8);
        assertFalse(
                OpeningDebrief.of(longer, longerReport, further, List.of(), Set.of(Side.WHITE))
                        .endsWithTheVariationsOwnMove());
        assertFalse(debrief(Set.of(Side.WHITE), new int[16]).endsWithTheVariationsOwnMove());
    }

    @Test
    public void movesAfterTheLine_areThoseOfTheSideAskedFor() {
        // Six plies after the line: three by each side.
        assertEquals(3, debrief(Set.of(Side.WHITE), new int[16]).movesAfterLine());
        assertEquals(3, debrief(Set.of(Side.BLACK), new int[16]).movesAfterLine());
        assertEquals(3, debrief(Set.of(Side.WHITE, Side.BLACK), new int[16]).movesAfterLine());

        // The line ends with Black's fifth move; White plays one more and the game stops.
        List<String> game = new ArrayList<>(GAME.subList(0, 11));
        OpeningMatch match = OpeningMatch.find(game);
        PostGameReport report = PostGameReport.of(game, evals(new int[11]), SAN, 0, 10);
        assertEquals(
                1,
                OpeningDebrief.of(match, report, game, SAN, Set.of(Side.WHITE)).movesAfterLine());
        // Black has not moved since: nothing to say about Black's play after the line.
        assertEquals(
                0,
                OpeningDebrief.of(match, report, game, SAN, Set.of(Side.BLACK)).movesAfterLine());
    }

    @Test
    public void gameThatEndsWithTheLine_hasNoMovesAfterIt() {
        List<String> line = OpeningRepository.byId("italian").uciMoves();
        OpeningMatch match = OpeningMatch.find(line);
        PostGameReport report = PostGameReport.of(line, evals(new int[10]), SAN, 0, match.plies());

        OpeningDebrief debrief =
                OpeningDebrief.of(match, report, line, SAN.subList(0, 10), Set.of(Side.WHITE));

        assertEquals(0, debrief.movesAfterLine());
        assertNull(debrief.firstMistake());
    }

    @Test
    public void lineThatEndsOnAWhiteMove_countsBlacksNextMoveAsItsFirst() {
        // The Scandinavian with White against 3. Nf3: 1. e4 d5 2. exd5 Qxd5 3. Nf3 Bg4 4. Be2 Nc6
        // 5. d4 O-O-O is ten plies; a game that leaves after 5. d4 followed nine.
        List<String> game = new ArrayList<>(OpeningRepository.byId("scandinavian:nf3").uciMoves());
        game.set(9, "e7e6");
        game.add("e1g1");
        OpeningMatch match = OpeningMatch.find(game);
        assertEquals(9, match.plies());
        int[] losses = new int[11];
        losses[9] = 300;
        PostGameReport report = PostGameReport.of(game, evals(losses), List.of(), 0, 9);

        OpeningDebrief debrief =
                OpeningDebrief.of(match, report, game, List.of(), Set.of(Side.BLACK));

        assertEquals("5.", debrief.lastBookLabel());
        assertEquals("d2d4", debrief.lastBookSan()); // no SAN given: UCI
        assertEquals(1, debrief.mistakeMove());
        assertEquals(1, debrief.movesAfterLine());
    }
}
