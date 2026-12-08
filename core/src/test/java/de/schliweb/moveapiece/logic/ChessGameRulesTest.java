/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Square;
import java.time.LocalDate;
import java.util.Map;
import org.junit.Test;

/**
 * Positions a game can be played from, legal moves only, the draw rules, the known line kept when
 * its next move is played, and the export of the whole line.
 */
public class ChessGameRulesTest {

    private static final String START = new ChessGame().toFen();

    // ------------------------------------------------------------ playable positions

    @Test
    public void loadFen_refusesPositionsNoGameCanBePlayedFrom() {
        for (String fen :
                new String[] {
                    "8/8/8/8/8/8/4P3/4K3 w - - 0 1", // no black king
                    "4k3/8/8/8/8/8/8/3KK3 w - - 0 1", // two white kings
                    "4k3/8/8/8/8/8/8/P3K3 w - - 0 1", // pawn on the first rank
                    "4k2P/8/8/8/8/8/8/4K3 w - - 0 1", // pawn on the last rank
                    "4k3/4Q3/8/8/8/8/8/4K3 w - - 0 1", // the side not to move is in check
                    "not a fen"
                }) {
            ChessGame game = new ChessGame();
            assertTrue(game.applyUciMove("e2e4"));
            assertFalse(fen, ChessGame.isPlayable(fen));
            assertThrows(fen, IllegalArgumentException.class, () -> game.loadFen(fen));
            assertEquals("the game is left as it was", "e2e4", game.toUciMoveList());
        }
        assertTrue(ChessGame.isPlayable("4k3/4Q3/8/8/8/8/8/4K3 b - - 0 1"));
    }

    @Test
    public void loadPgn_refusesAStartPositionWithoutAKing() {
        ChessGame game = new ChessGame();
        assertFalse(
                game.loadPgn(
                        "[SetUp \"1\"]\n[FEN \"8/8/8/8/8/8/4P3/4K3 w - - 0 1\"]\n\n1. e3 *\n"));
        assertFalse(
                game.loadPgn(
                        "[SetUp \"1\"]\n[FEN \"4k3/4Q3/8/8/8/8/8/4K3 w - - 0 1\"]\n\n1. Qxe8 *\n"));
        assertEquals(START, game.toFen());
    }

    @Test
    public void castlingRightsWithoutKingOrRookOnTheirSquares_areDropped() {
        ChessGame game = new ChessGame();
        assertTrue(
                game.loadPgn(
                        "[SetUp \"1\"]\n[FEN \"4k3/4p3/8/8/8/8/4P3/4K3 w KQkq - 0 1\"]\n\n1. e3 e6 *\n"));
        assertEquals("4k3/4p3/8/8/8/8/4P3/4K3 w - - 0 1", game.startFen());
        assertFalse(game.legalDestinationsFrom(Square.E1).contains(Square.G1));
        assertFalse(game.legalDestinationsFrom(Square.E1).contains(Square.C1));

        game.loadFen("r3k3/8/8/8/8/8/8/4K2R w KQkq - 0 1");
        assertEquals("r3k3/8/8/8/8/8/8/4K2R w Kq - 0 1", game.startFen());
        assertTrue(game.legalDestinationsFrom(Square.E1).contains(Square.G1));
    }

    @Test
    public void chess960CastlingRightWithoutItsRook_isDropped() {
        ChessGame game = new ChessGame();
        game.loadFen("1r2k3/pppppppp/8/8/8/8/PPPPPPPP/1R2K1R1 w GBgb - 0 1", true);
        assertFalse(game.startFen().contains("g"));
        assertTrue(game.startFen().contains("GB"));
        assertTrue(game.startFen().contains("b"));
    }

    // ------------------------------------------------------------ legal moves only

    @Test
    public void applyUciMove_refusesMovesThePieceCannotMake() {
        ChessGame game = new ChessGame();
        assertFalse(game.applyUciMove("e2e5"));
        assertFalse(game.applyUciMove("d1d5")); // through its own pawn
        assertFalse(game.applyUciMove("g1g3"));
        assertFalse(game.applyUciMove("e7e5")); // not this side's move
        assertFalse(game.applyUciMove("e2e4x"));
        assertEquals(START, game.toFen());
        assertTrue(game.applyUciMove("g1f3"));
    }

    // ------------------------------------------------------------ draws

    @Test
    public void insufficientMaterial_onlyWhereNoMateIsPossible() {
        assertDraw("8/8/4k3/8/8/8/4K3/8 w - - 0 1", true); // K v K
        assertDraw("8/8/4k3/8/8/8/4K3/6N1 w - - 0 1", true); // K+N v K
        assertDraw("8/8/4k3/8/8/8/4K3/5B2 w - - 0 1", true); // K+B v K
        assertDraw("8/3b4/4k3/8/8/8/4K3/5B2 w - - 0 1", true); // bishops on one colour
        assertDraw("8/2b5/4k3/8/8/8/4K3/5B2 w - - 0 1", false); // bishops on both colours
        assertDraw("8/3n4/4k3/8/8/8/4K3/6N1 w - - 0 1", false); // K+N v K+N
        assertDraw("8/3n4/4k3/8/8/8/4K3/5B2 w - - 0 1", false); // K+B v K+N
        assertDraw("8/8/4k3/8/8/8/4K3/1N4N1 w - - 0 1", false); // K+N+N v K
    }

    private static void assertDraw(String fen, boolean drawn) {
        ChessGame game = new ChessGame();
        game.loadFen(fen);
        assertEquals(fen, drawn, game.isDraw());
        assertEquals(fen, drawn, game.isGameOver());
        assertEquals(
                fen, drawn ? ChessGame.DrawReason.INSUFFICIENT_MATERIAL : null, game.drawReason());
    }

    @Test
    public void drawReason_namesTheRule() {
        ChessGame game = new ChessGame();
        assertNull(game.drawReason());

        game.loadFen("5k2/5P2/5K2/8/8/8/8/8 b - - 0 1");
        assertEquals(ChessGame.DrawReason.STALEMATE, game.drawReason());

        game.loadFen("4k3/8/8/8/8/8/8/R3K3 w - - 100 80");
        assertEquals(ChessGame.DrawReason.FIFTY_MOVES, game.drawReason());

        game.reset();
        for (int i = 0; i < 2; i++) {
            assertTrue(game.applyUciMove("g1f3"));
            assertTrue(game.applyUciMove("g8f6"));
            assertTrue(game.applyUciMove("f3g1"));
            assertTrue(game.applyUciMove("f6g8"));
        }
        assertEquals(ChessGame.DrawReason.REPETITION, game.drawReason());
    }

    // ------------------------------------------------------------ the known line

    @Test
    public void playingTheMoveThatFollowsInTheLine_keepsTheRestOfTheLine() {
        ChessGame game = gameAfter("e2e4", "e7e5", "g1f3", "b8c6");
        game.jumpToPly(1);

        assertTrue(game.applyMove(Square.E7, Square.E5, null));
        assertTrue(game.canRedo());
        assertEquals(4, game.totalPlyCount());
        assertEquals(2, game.moveCount());

        assertTrue(game.applyUciMove("g1f3"));
        assertEquals("e2e4 e7e5 g1f3 b8c6", game.toFullUciMoveList());

        // Another move still branches off.
        assertTrue(game.applyUciMove("g8f6"));
        assertFalse(game.canRedo());
        assertEquals("e2e4 e7e5 g1f3 g8f6", game.toFullUciMoveList());
    }

    // ------------------------------------------------------------ export

    @Test
    public void toFullPgn_exportsTheWholeLineAndItsResultFromAnEarlierPosition() {
        ChessGame game = gameAfter("f2f3", "e7e5", "g2g4", "d8h4");
        game.jumpToPly(1);

        String full = game.toFullPgn("White", "Black");
        assertTrue(full, full.contains("[Result \"0-1\"]"));
        assertTrue(full, full.endsWith("1. f3 e5 2. g4 Qh4# 0-1\n"));
        assertTrue(full, full.contains("[Event \"MoveAPiece\"]"));

        String toHere = game.toPgn("White", "Black");
        assertTrue(toHere, toHere.endsWith("1. f3 *\n"));
        assertEquals("the board is not moved", 1, game.moveCount());
    }

    @Test
    public void toFullPgn_takesTheEventAndDateGiven() {
        ChessGame game = gameAfter("e2e4");
        String pgn = game.toFullPgn("Club night", "A", "B", LocalDate.of(2020, 3, 4));
        assertTrue(pgn, pgn.contains("[Event \"Club night\"]"));
        assertTrue(pgn, pgn.contains("[Date \"2020.03.04\"]"));
        assertTrue(pgn, pgn.contains("[White \"A\"]"));
    }

    @Test
    public void anImportedGameWithoutADate_isExportedWithTheDateUnknown() {
        ChessGame game = new ChessGame();
        assertTrue(game.loadPgn("[Event \"E\"]\n[White \"Carl\"]\n\n1. e4 e5 *\n"));
        String pgn = game.toFullPgn("Club night", "A", "B", LocalDate.of(2020, 3, 4));
        assertTrue(pgn, pgn.contains("[Date \"????.??.??\"]"));

        ChessGame played = gameAfter("e2e4"); // a game played here takes the day given
        assertTrue(
                played.toFullPgn("E", "A", "B", LocalDate.of(2020, 3, 4)).contains("2020.03.04"));
    }

    private static final String IMPORTED =
            "[Event \"Test Open\"]\n[Site \"Somewhere\"]\n[Date \"1999.01.20\"]\n[Round \"4\"]\n"
                    + "[White \"Alice\"]\n[Black \"Bob\"]\n[Result \"1-0\"]\n\n1. e4 e5 2. Nf3 1-0\n";

    @Test
    public void anImportedGame_keepsItsTagsWhenExportedAgain() {
        ChessGame game = new ChessGame();
        assertTrue(game.loadPgn(IMPORTED));

        String pgn = game.toFullPgn("White", "Black");
        assertTrue(pgn, pgn.contains("[Event \"Test Open\"]"));
        assertTrue(pgn, pgn.contains("[Site \"Somewhere\"]"));
        assertTrue(pgn, pgn.contains("[Date \"1999.01.20\"]"));
        assertTrue(pgn, pgn.contains("[Round \"4\"]"));
        assertTrue(pgn, pgn.contains("[White \"Alice\"]"));
        assertTrue(pgn, pgn.contains("[Black \"Bob\"]"));
        assertTrue(pgn, pgn.contains("[Result \"1-0\"]"));
        assertTrue(pgn, pgn.endsWith("2. Nf3 1-0\n"));

        // Carried by a snapshot, as the app's import copies the game over.
        ChessGame copy = new ChessGame();
        assertTrue(copy.restore(game.snapshot()));
        assertEquals("Alice", copy.pgnTags().get("White"));

        // Once the line is changed, the old result no longer applies.
        assertTrue(copy.applyUciMove("b8c6"));
        assertTrue(copy.toFullPgn("W", "B").contains("[Result \"*\"]"));
        assertTrue(copy.toFullPgn("W", "B").contains("[White \"Alice\"]"));

        copy.reset();
        assertTrue(copy.pgnTags().isEmpty());
    }

    @Test
    public void snapshotWithoutTags_stillBuildsWithFourValues() {
        ChessGame.Snapshot snapshot = new ChessGame.Snapshot(START, false, "e2e4", 1);
        assertEquals(Map.of(), snapshot.pgnTags());
    }

    // ------------------------------------------------------------ lenient PGN

    @Test
    public void loadPgn_acceptsValidPgnWrittenInLessCommonWays() {
        assertLoads("[Event \"x\"]\n\n1. e4 e5 2. Nf3\n", "e2e4 e7e5 g1f3"); // no result
        assertLoads("1. e4 e5\n", "e2e4 e7e5"); // no tags, no result
        assertLoads("% exported by a tool\n[Event \"x\"]\n\n1. e4 *\n", "e2e4");
        assertLoads("Exported from somewhere\n\n[Event \"x\"]\n\n1. e4 *\n", "e2e4");
        assertLoads(
                "[Event \"x\"]\n\n1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. 0-0 Nf6 *\n",
                "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1 g8f6");
        assertLoads("[Event \"x\"]\r[White \"A\"]\r\r1. d4 d5 *\r", "d2d4 d7d5"); // CR only
    }

    @Test
    public void loadPgn_aPositionWithoutMoves() {
        ChessGame game = new ChessGame();
        String fen = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1";
        assertTrue(game.loadPgn("[SetUp \"1\"]\n[FEN \"" + fen + "\"]\n\n*\n"));
        assertEquals(fen, game.startFen());
        assertEquals(0, game.totalPlyCount());
    }

    @Test
    public void loadPgn_aBrokenSecondGameDoesNotFailTheFirst() {
        String text =
                "[White \"A\"]\n[Black \"B\"]\n\n1. e4 e5 *\n\n"
                        + "[White \"C\"]\n[Black \"D\"]\n\n1. e4 Ke7 2. Qxe8 *\n";
        assertEquals(2, PgnGames.splitGames(text).size());
        assertEquals("C – D", PgnGames.summarize(PgnGames.splitGames(text).get(1)));
        ChessGame game = new ChessGame();
        assertTrue(game.loadPgn(text));
        assertEquals("e2e4 e7e5", game.toUciMoveList());
        assertFalse(new ChessGame().loadPgn(PgnGames.splitGames(text).get(1)));
    }

    private static void assertLoads(String pgn, String uci) {
        ChessGame game = new ChessGame();
        assertTrue(pgn, game.loadPgn(pgn));
        assertEquals(pgn, uci, game.toUciMoveList());
    }

    private static ChessGame gameAfter(String... uciMoves) {
        ChessGame game = new ChessGame();
        for (String uci : uciMoves) {
            assertTrue(uci, game.applyUciMove(uci));
        }
        return game;
    }
}
