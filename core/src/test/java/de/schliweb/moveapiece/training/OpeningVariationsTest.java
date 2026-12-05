/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.logic.ChessGame;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

/**
 * The variations of the trainer's openings: every line is legal and belongs to its opening, and the
 * lines of one opening and colour part only on a move of the book side - so that the trainee has
 * one right move in every position.
 */
public class OpeningVariationsTest {

    private static final Side[] SIDES = {Side.WHITE, Side.BLACK};

    @Test
    public void everyOpening_hasSeveralLinesForEitherColour() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : SIDES) {
                assertTrue(
                        opening.id() + " " + side, OpeningVariations.of(opening, side).size() >= 2);
            }
        }
    }

    @Test
    public void everyLine_isLegalFromTheStartPosition() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : SIDES) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    ChessGame game = new ChessGame();
                    for (String uci : line.uciMoves()) {
                        if (!game.applyUciMove(uci)) {
                            fail("Illegal move " + uci + " in " + line.id());
                        }
                    }
                    assertFalse(line.id(), game.isGameOver());
                }
            }
        }
    }

    @Test
    public void everyLine_startsWithItsOpeningsDefiningMoves() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            List<String> defining = opening.uciMoves().subList(0, opening.definingPlies());
            for (Side side : SIDES) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    assertTrue(line.id(), line.uciMoves().size() > defining.size());
                    assertEquals(line.id(), defining, line.uciMoves().subList(0, defining.size()));
                }
            }
        }
    }

    @Test
    public void linesOfOneOpeningAndColour_partOnlyOnAMoveOfTheBookSide() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side trainee : SIDES) {
                List<OpeningLine> lines = OpeningVariations.of(opening, trainee);
                for (OpeningLine a : lines) {
                    for (OpeningLine b : lines) {
                        if (a == b) {
                            continue;
                        }
                        String pair = a.id() + " / " + b.id();
                        int ply = OpeningVariations.firstDifference(a, b);
                        // Neither line is the beginning of the other.
                        assertTrue(pair, ply < a.uciMoves().size());
                        assertTrue(pair, ply < b.uciMoves().size());
                        Side mover = ply % 2 == 0 ? Side.WHITE : Side.BLACK;
                        assertNotEquals(pair + " at ply " + ply, trainee, mover);
                    }
                }
            }
        }
    }

    @Test
    public void variation_isRevealedByItsOwnMove_andThatMoveIsDefining() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : SIDES) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    if (!line.isVariation()) {
                        assertSame(opening, line);
                        assertEquals(0, OpeningVariations.revealPly(line));
                        continue;
                    }
                    int reveal = OpeningVariations.revealPly(line);
                    assertTrue(line.id(), reveal > 0);
                    // Something is left to play once the variation has shown itself.
                    assertTrue(line.id(), reveal < line.uciMoves().size());
                    assertTrue(line.id(), line.definingPlies() >= reveal);
                    assertTrue(line.id(), line.definingPlies() >= opening.definingPlies());
                    assertTrue(line.id(), line.definingPlies() < line.uciMoves().size());
                }
            }
        }
    }

    @Test
    public void ids_areUniqueAndResolve() {
        Set<String> ids = new HashSet<>();
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : SIDES) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    if (line.isVariation()) {
                        assertTrue("duplicate " + line.id(), ids.add(line.id()));
                        assertEquals(opening.id(), line.openingId());
                    }
                    assertSame(line, OpeningRepository.byId(line.id()));
                    assertSame(opening, OpeningVariations.openingOf(line));
                }
            }
        }
        assertNull(OpeningRepository.byId("italian:no_such_variation"));
        assertNull(OpeningRepository.byId("no_such_opening:evans"));
    }

    @Test
    public void lineThatIsNoOpeningOfTheRepository_isItsOwnOnlyVariation() {
        // Same id as a real opening, but not that object - a test's own line, for one.
        OpeningLine own = new OpeningLine("italian", List.of("e2e4", "e7e5"));
        assertEquals(List.of(own), OpeningVariations.of(own, Side.WHITE));
        assertSame(own, OpeningVariations.openingOf(own));
        OpeningLine ownVariation = new OpeningLine("italian:evans", List.of("e2e4", "e7e5"));
        assertSame(ownVariation, OpeningVariations.openingOf(ownVariation));
        assertEquals(0, OpeningVariations.revealPly(ownVariation));
    }

    @Test
    public void library_listsTheMainLineFirstAndNoLineTwice() {
        for (OpeningLine opening : OpeningRepository.ALL) {
            List<OpeningLine> library = OpeningVariations.library(opening);
            assertSame(opening, library.get(0));
            Set<List<String>> moves = new HashSet<>();
            for (OpeningLine line : library) {
                assertTrue(line.id(), moves.add(line.uciMoves()));
            }
            // Every drilled line is in the library, as itself or as the beginning of a longer
            // variation.
            for (Side side : SIDES) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    boolean shown = false;
                    for (OpeningLine listed : library) {
                        shown |=
                                OpeningVariations.firstDifference(line, listed)
                                        == line.uciMoves().size();
                    }
                    assertTrue(line.id(), shown);
                }
            }
            // No variation listed is merely the beginning of another one.
            for (OpeningLine a : library.subList(1, library.size())) {
                for (OpeningLine b : library.subList(1, library.size())) {
                    assertTrue(
                            a.id() + " / " + b.id(),
                            a == b
                                    || OpeningVariations.firstDifference(a, b)
                                            < Math.min(a.uciMoves().size(), b.uciMoves().size()));
                }
            }
        }
    }

    @Test
    public void library_showsTheLongerOfTwoVariationsThatBeginAlike() {
        // With Black the King's Indian is drilled to 7... Nc6, with White on to 8. d5 Ne7.
        List<OpeningLine> library =
                OpeningVariations.library(OpeningRepository.byId("kings_indian"));
        assertTrue(library.contains(OpeningRepository.byId("kings_indian:mar_del_plata")));
        assertFalse(library.contains(OpeningRepository.byId("kings_indian:classical")));
    }

    @Test
    public void librarySides_namesTheColoursThatDrillALine() {
        OpeningLine italian = OpeningRepository.byId("italian");
        assertEquals(
                EnumSet.of(Side.WHITE, Side.BLACK),
                OpeningVariations.librarySides(italian, italian));
        assertEquals(
                EnumSet.of(Side.WHITE),
                OpeningVariations.librarySides(
                        italian, OpeningRepository.byId("italian:two_knights")));
        assertEquals(
                EnumSet.of(Side.BLACK),
                OpeningVariations.librarySides(italian, OpeningRepository.byId("italian:evans")));

        // The Najdorf's main line only leads up to the variations; the English Attack with 6...e5
        // is drilled by White to 7...Be6 and by Black on to 8...Be7.
        OpeningLine najdorf = OpeningRepository.byId("sicilian_najdorf");
        assertTrue(OpeningVariations.librarySides(najdorf, najdorf).isEmpty());
        assertEquals(
                EnumSet.of(Side.WHITE, Side.BLACK),
                OpeningVariations.librarySides(
                        najdorf, OpeningRepository.byId("sicilian_najdorf:english_attack")));
        assertEquals(
                EnumSet.of(Side.BLACK),
                OpeningVariations.librarySides(
                        najdorf, OpeningRepository.byId("sicilian_najdorf:bg5")));

        // Every line of the library but such a main line is drilled by some colour.
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (OpeningLine line : OpeningVariations.library(opening)) {
                assertTrue(
                        line.id(),
                        line == opening
                                || !OpeningVariations.librarySides(opening, line).isEmpty());
            }
        }
    }

    @Test
    public void pick_neverRepeatsTheLastLineWhileThereIsAnother_andReachesEveryLine() {
        OpeningLine italian = OpeningRepository.byId("italian");
        List<OpeningLine> lines = OpeningVariations.of(italian, Side.WHITE);
        Random random = new Random(11);
        Set<String> seen = new HashSet<>();
        String last = null;
        for (int i = 0; i < 200; i++) {
            OpeningLine picked = OpeningVariations.pick(lines, last, random);
            assertNotEquals(last, picked.id());
            last = picked.id();
            seen.add(last);
        }
        assertEquals(lines.size(), seen.size());
        // A single line is picked again and again.
        assertSame(italian, OpeningVariations.pick(List.of(italian), italian.id(), random));
    }

    @Test
    public void italianWithWhite_meetsTheTwoKnights() {
        OpeningLine twoKnights = OpeningRepository.byId("italian:two_knights");
        assertTrue(
                OpeningVariations.of(OpeningRepository.byId("italian"), Side.WHITE)
                        .contains(twoKnights));
        // 1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6: Black's third move sets it apart.
        assertEquals("g8f6", twoKnights.uciMoves().get(5));
        assertEquals(6, OpeningVariations.revealPly(twoKnights));
        assertEquals(6, twoKnights.definingPlies());
    }
}
