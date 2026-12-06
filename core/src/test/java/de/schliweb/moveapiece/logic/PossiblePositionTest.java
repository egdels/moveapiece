/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Square;
import org.junit.Test;

/**
 * Positions a game can come from: move counters Stockfish accepts, no more pieces than a game can
 * bring about, and no check that no move can give.
 */
public class PossiblePositionTest {

    @Test
    public void aHugeFullMoveNumberIsHeldAtTheLimitStockfishAccepts() {
        ChessGame game = new ChessGame();
        game.loadFen("4k3/8/8/8/8/8/8/R3K3 w - - 0 9223372036854775807");

        assertEquals("4k3/8/8/8/8/8/8/R3K3 w - - 0 100000", game.startFen());
        assertTrue(game.applyMove(Square.A1, Square.A2, null));
        assertEquals("100000. Ra2", game.toSan());
    }

    @Test
    public void fullMoveNumbersAboveOneHundredThousandAreHeldThere() {
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 b - - 0 100000",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 b - - 0 200000"));
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 b - - 0 100000",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 b - - 0 2147483648"));
    }

    @Test
    public void negativeAndHugeHalfmoveClocksAreHeldInRange() {
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 w - - 0 5",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 w - - -5 5"));
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 w - - 30000 5",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 w - - 99999999999 5"));
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 w - - 0 1",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 w - - 0 -3"));
    }

    @Test
    public void countersInRangeAndFensWithoutCountersStayAsWritten() {
        String fen = "4k3/8/8/8/8/8/8/R3K3 w - - 12 40";
        assertEquals(fen, ChessGame.withCountersInRange(fen));
        assertEquals(
                "4k3/8/8/8/8/8/8/R3K3 w - -",
                ChessGame.withCountersInRange("4k3/8/8/8/8/8/8/R3K3 w - -"));
    }

    @Test
    public void moreThanSixteenPiecesOfOneSideAreNoPosition() {
        assertFalse(
                ChessGame.isPlayable("rnbqkbnr/pppppppp/8/8/8/Q7/PPPPPPPP/RNBQKBNR w KQkq - 0 1"));
    }

    @Test
    public void morePromotedPiecesThanMissingPawnsAreNoPosition() {
        assertFalse(ChessGame.isPlayable("4k3/8/8/8/8/QQQ5/PPPPPPPP/4K3 w - - 0 1"));
        // Two pawns missing: two extra queens are possible.
        assertTrue(ChessGame.isPlayable("4k3/8/8/8/8/QQQ5/PPPPPP2/4K3 w - - 0 1"));
        assertFalse(ChessGame.isPlayable("4k3/8/8/8/8/RRR5/PPPPPPPP/4K3 w - - 0 1"));
        assertFalse(ChessGame.isPlayable("4k3/8/8/8/8/NNN5/PPPPPPPP/4K3 w - - 0 1"));
        assertFalse(ChessGame.isPlayable("4k3/pppppppp/p7/8/8/8/8/4K3 w - - 0 1"));
    }

    @Test
    public void twoBishopsOnOneSquareColourNeedAMissingPawn() {
        // a1 and c1 are both dark squares.
        assertFalse(ChessGame.isPlayable("4k3/8/8/8/8/8/PPPPPPPP/B1B1K3 w - - 0 1"));
        assertTrue(ChessGame.isPlayable("4k3/8/8/8/8/8/PPPPPPP1/B1B1K3 w - - 0 1"));
        // c1 and f1 differ in colour: the starting set.
        assertTrue(ChessGame.isPlayable("4k3/8/8/8/8/8/PPPPPPPP/2B1KB2 w - - 0 1"));
    }

    @Test
    public void checksNoMoveCanGiveAreNoPosition() {
        // Triple check.
        assertFalse(ChessGame.isPlayable("4k3/8/3N1N2/8/4R3/8/8/4K3 b - - 0 1"));
        // Double check by two knights, and by two bishops.
        assertFalse(ChessGame.isPlayable("4k3/8/3N1N2/8/8/8/8/4K3 b - - 0 1"));
        assertFalse(ChessGame.isPlayable("4k3/8/2B3B1/8/8/8/8/4K3 b - - 0 1"));
        // A knight and a pawn give no double check either.
        assertFalse(ChessGame.isPlayable("4k3/3P4/5N2/8/8/8/8/4K3 b - - 0 1"));
    }

    @Test
    public void aDiscoveredDoubleCheckIsAPosition() {
        // Rook on e1's file and a knight on f6: a knight move uncovered the rook.
        assertTrue(ChessGame.isPlayable("4k3/8/5N2/8/8/8/8/K3R3 b - - 0 1"));
        // Single checks of any kind stay fine.
        assertTrue(ChessGame.isPlayable("4k3/8/5N2/8/8/8/8/K7 b - - 0 1"));
    }

    @Test
    public void loadFenRefusesAnImpossiblePositionAndKeepsTheGame() {
        ChessGame game = new ChessGame();
        try {
            game.loadFen("4k3/8/3N1N2/8/8/8/8/4K3 b - - 0 1");
        } catch (IllegalArgumentException expected) {
            assertTrue(game.startsFromStandardPosition());
            return;
        }
        throw new AssertionError("an impossible double check was loaded");
    }

    @Test
    public void anEnPassantSquareNoDoubleStepCanHaveLeftIsDropped() {
        ChessGame game = new ChessGame();
        game.loadFen("4k3/p7/8/8/8/8/P7/4K3 w - e6 0 1");
        assertEquals("4k3/p7/8/8/8/8/P7/4K3 w - - 0 1", game.startFen());

        game.loadFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2");
        assertEquals("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 2", game.startFen());

        game.loadFen("4k3/8/8/8/3Pp3/8/8/4K3 b - d3 0 2");
        assertEquals("4k3/8/8/8/3Pp3/8/8/4K3 b - d3 0 2", game.startFen());

        // On the wrong rank for the side to move, or with a piece behind it.
        game.loadFen("4k3/8/8/8/3Pp3/8/8/4K3 w - d3 0 2");
        assertEquals("4k3/8/8/8/3Pp3/8/8/4K3 w - - 0 2", game.startFen());
        game.loadFen("4k3/3n4/8/3pP3/8/8/8/4K3 w - d6 0 2");
        assertEquals("4k3/3n4/8/3pP3/8/8/8/4K3 w - - 0 2", game.startFen());
    }

    @Test
    public void aTextThatIsNoFenIsToldApartFromAnImpossiblePosition() {
        assertFalse(ChessGame.isReadableFen("this is not a fen"));
        assertFalse(ChessGame.isReadableFen("4k3/8/8/8/8/8/8 w - - 0 1"));
        assertFalse(ChessGame.isReadableFen("4k3/8/8/8/8/8/8/4K3 x - - 0 1"));
        assertFalse(ChessGame.isReadableFen("4k3/8/8/8/8/8/8/4K2X w - - 0 1"));
        assertTrue(ChessGame.isReadableFen("8/8/8/8/8/8/8/8 w - - 0 1"));
        assertFalse(ChessGame.isPlayable("8/8/8/8/8/8/8/8 w - - 0 1"));
    }
}
