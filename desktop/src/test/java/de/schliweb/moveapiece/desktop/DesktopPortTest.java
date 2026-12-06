/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.puzzle.PuzzleFlow;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningSearch;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** The board's spoken description, the library's search names and the waiting puzzle's key. */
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
    public void waitingPuzzle_isKeptAndReadBack() {
        PuzzleFlow.Progress progress = new PuzzleFlow.Progress("00sHx", 3, true);
        assertEquals(progress, Settings.waitingPuzzleFromKey(Settings.waitingPuzzleKey(progress)));
        assertNull(Settings.waitingPuzzleFromKey(null));
        assertNull(Settings.waitingPuzzleFromKey("00sHx three false"));
        assertNull(Settings.waitingPuzzleFromKey("00sHx"));
    }
}
