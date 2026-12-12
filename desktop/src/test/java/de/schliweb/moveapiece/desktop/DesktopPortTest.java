/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.logic.GameSetup;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningSearch;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** The board's spoken description and the library's search names. */
public class DesktopPortTest {

    private static Piece[] pieces(String fen) {
        Board board = new Board();
        board.loadFromFen(fen);
        Piece[] pieces = new Piece[64];
        for (int i = 0; i < 64; i++) {
            pieces[i] = board.getPiece(Square.squareAt(i));
        }
        return pieces;
    }

    @Test
    public void spokenScore_saysMatesInWordsAndKeepsTheRest() {
        String mate = LocalNotation.spokenScore("-#1");
        assertTrue(mate, !mate.contains("#") && mate.contains("1"));
        assertTrue(mate, mate.contains(Messages.get("color_black")));
        String mated = LocalNotation.spokenScore("-#");
        assertTrue(mated, !mated.contains("#") && mated.contains(Messages.get("color_black")));
        assertTrue(LocalNotation.spokenScore("#3").contains(Messages.get("color_white")));
        assertEquals("+0,4", LocalNotation.spokenScore("+0,4"));
    }

    @Test
    public void boardDescription_namesPiecesLastMoveHintAndCheck() {
        String text =
                BoardDescription.describe(
                        pieces("4k3/8/8/8/8/8/4P3/4K2R b - - 0 1"),
                        Square.E2,
                        Square.E4,
                        Square.H1,
                        Square.H8,
                        Square.E8);
        assertTrue(text, text.startsWith(Messages.get("board_accessible_name")));
        assertTrue(text, text.contains(Messages.get("piece_king") + " e1"));
        assertTrue(text, text.contains(Messages.get("promotion_rook") + " h1"));
        assertTrue(text, text.contains(Messages.get("piece_pawn") + " e2"));
        assertTrue(text, text.contains(Messages.get("piece_king") + " e8"));
        assertTrue(
                text, text.contains(Messages.get("board_accessible_last_move_format", "e2", "e4")));
        assertTrue(text, text.contains(Messages.get("board_accessible_hint_format", "h1", "h8")));
        assertTrue(text, text.contains(Messages.get("board_accessible_check_format", "e8")));
    }

    @Test
    public void boardDescription_ofAnEmptyBoardIsItsNameAlone() {
        Piece[] empty = new Piece[64];
        assertEquals(
                Messages.get("board_accessible_name") + ".",
                BoardDescription.describe(empty, null, null, null, null, null));
    }

    @Test
    public void librarySearch_findsVariationsByTheirOwnAndEnglishNames() {
        List<OpeningLine> openings = OpeningRepository.ALL;
        Map<String, List<String>> names = OpeningNames.searchNames(openings);
        List<OpeningLine> found = OpeningSearch.library(openings, names::get, "Evans");
        assertTrue(found.stream().anyMatch(line -> line.id().equals("italian:evans")));
        // English names are found whatever the app's language.
        List<OpeningLine> english = OpeningSearch.library(openings, names::get, "English Attack");
        assertTrue(english.stream().anyMatch(line -> line.id().startsWith("sicilian_najdorf:")));
    }

    @Test
    public void setupSelection_drillsPickedVariationAndKeepsRandomChoiceForOpening() {
        OpeningLine opening = OpeningRepository.byId("ruy_lopez");
        OpeningLine berlin = OpeningRepository.byId("ruy_lopez:berlin");
        GameSetup setup = GameSetup.training(berlin, Side.WHITE, false).withVariations(true);

        GameSetupDialog.Selection selectedVariation =
                new GameSetupDialog.Selection(setup, berlin, null);
        assertSame(opening, setup.opening());
        assertSame(berlin, selectedVariation.lineToDrill());
        assertTrue(selectedVariation.drillsExactLine());

        GameSetupDialog.Selection selectedOpening =
                new GameSetupDialog.Selection(setup, opening, null);
        assertSame(opening, selectedOpening.lineToDrill());
        assertFalse(selectedOpening.drillsExactLine());

        GameSetupDialog.Selection restoredSetup = new GameSetupDialog.Selection(setup, null, null);
        assertSame(opening, restoredSetup.lineToDrill());
        assertFalse(restoredSetup.drillsExactLine());
        assertTrue(
                new GameSetupDialog.Selection(setup.withVariations(false), opening, null)
                        .drillsExactLine());
    }
}
