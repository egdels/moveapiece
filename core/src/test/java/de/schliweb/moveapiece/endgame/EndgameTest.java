/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

import static org.junit.Assert.assertThrows;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.endgame.EndgameRun.Result;
import de.schliweb.moveapiece.logic.ChessGame;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import org.junit.Assert;
import org.junit.Test;

public class EndgameTest {

    private static void assertTrue(boolean condition) {
        Assert.assertTrue(condition);
    }

    private static void assertTrue(boolean condition, String message) {
        Assert.assertTrue(message, condition);
    }

    private static void assertFalse(boolean condition) {
        Assert.assertFalse(condition);
    }

    private static void assertFalse(boolean condition, String message) {
        Assert.assertFalse(message, condition);
    }

    private static void assertEquals(Object expected, Object actual) {
        Assert.assertEquals(expected, actual);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        Assert.assertEquals(message, expected, actual);
    }

    private static ChessGame play(EndgameRun run, String moves) {
        ChessGame game = new ChessGame();
        game.loadFen(run.startFen());
        for (String uci : moves.isEmpty() ? new String[0] : moves.split(" ")) {
            assertTrue(game.applyUciMove(uci), uci);
        }
        return game;
    }

    private static Result result(Endgame endgame, String fen, String moves) {
        EndgameRun run = new EndgameRun(endgame, fen);
        return run.result(play(run, moves));
    }

    @Test
    public void everyStartIsPlayable() {
        Random random = new Random(7);
        for (Endgame endgame : Endgame.values()) {
            Set<Side> colours = EnumSet.noneOf(Side.class);
            for (int i = 0; i < 200; i++) {
                String fen = endgame.randomFen(random);
                String where = endgame + " " + fen;
                // Also says that the side not to move is not in check: the position could arise.
                assertTrue(ChessGame.isPlayable(fen), where);
                Board board = new Board();
                board.loadFromFen(fen);
                assertFalse(board.isKingAttacked(), where);
                assertFalse(board.legalMoves().isEmpty(), where);
                EndgameRun run = new EndgameRun(endgame, fen);
                ChessGame game = play(run, "");
                assertEquals(Result.IN_PROGRESS, run.result(game), where);
                assertTrue(run.traineeToMove(game), where);
                colours.add(run.trainee());
            }
            assertEquals(2, colours.size(), endgame.toString());
        }
    }

    @Test
    public void matingPositionsLeaveTheKingRoom() {
        Random random = new Random(11);
        for (int i = 0; i < 300; i++) {
            String fen = Endgame.BISHOPS_MATE.randomFen(random);
            EndgameBoard board = EndgameBoard.traineeToMove(fen);
            String[] rows = board.placement().split("/");
            List<int[]> own = new ArrayList<>();
            List<int[]> bishops = new ArrayList<>();
            int[] lone = null;
            for (int rank = 0; rank < 8; rank++) {
                int file = 0;
                for (char character : rows[rank].toCharArray()) {
                    if (Character.isDigit(character)) {
                        file += character - '0';
                        continue;
                    }
                    if (character == 'k') {
                        lone = new int[] {rank, file};
                    } else {
                        own.add(new int[] {rank, file});
                        if (character == 'B') {
                            bishops.add(new int[] {rank, file});
                        }
                    }
                    file++;
                }
            }
            assertEquals(3, own.size(), fen);
            assertTrue(lone[0] >= 1 && lone[0] <= 6 && lone[1] >= 1 && lone[1] <= 6, fen);
            for (int[] square : own) {
                int distance =
                        Math.max(Math.abs(square[0] - lone[0]), Math.abs(square[1] - lone[1]));
                assertTrue(distance >= 2, fen);
            }
            assertEquals(2, bishops.size(), fen);
            assertTrue(
                    (bishops.get(0)[0] + bishops.get(0)[1]) % 2
                            != (bishops.get(1)[0] + bishops.get(1)[1]) % 2,
                    fen);
        }
    }

    @Test
    public void theoryIsShiftedMirroredAndRecoloured() {
        EndgameBoard base = EndgameBoard.traineeToMove("8/8/8/4k3/4P3/4K3/8/8 b - - 0 1");
        // Black is the trainee: its king in capitals, seen from its side.
        assertEquals("8/8/4k3/4p3/4K3/8/8/8", base.placement());
        assertEquals("8/8/1k6/1p6/1K6/8/8/8", base.shifted(-3).placement());
        assertEquals("8/8/1k6/1p6/1K6/8/8/8", base.shifted(2).mirrored().placement());
        assertEquals("8/8/8/4k3/4P3/4K3/8/8 b - - 0 1", base.fen(false));
        assertEquals("8/8/4k3/4p3/4K3/8/8/8 w - - 0 1", base.fen(true));
        assertThrows(IllegalArgumentException.class, () -> base.shifted(4));
    }

    @Test
    public void everyShiftOfTheTheoryStaysOnTheBoard() {
        for (Endgame endgame : Endgame.values()) {
            for (Endgame.Theory theory : endgame.theory()) {
                for (int shift = theory.firstShift(); shift <= theory.lastShift(); shift++) {
                    EndgameBoard board = EndgameBoard.traineeToMove(theory.fen()).shifted(shift);
                    for (boolean white : new boolean[] {true, false}) {
                        assertTrue(ChessGame.isPlayable(board.fen(white)), board.fen(white));
                        assertTrue(
                                ChessGame.isPlayable(board.mirrored().fen(white)),
                                board.mirrored().fen(white));
                    }
                }
            }
        }
    }

    @Test
    public void mateAndWin() {
        EndgameRun mate = new EndgameRun(Endgame.QUEEN_MATE, "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1");
        ChessGame game = play(mate, "g1g7");
        assertEquals(Result.ACHIEVED_MATE, mate.result(game));
        assertFalse(mate.traineeToMove(game));
        // Taken back, it is open again.
        assertTrue(game.undoLastMove());
        assertEquals(Result.IN_PROGRESS, mate.result(game));
        assertTrue(mate.traineeToMove(game));
        // Stalemate misses a mate.
        assertEquals(
                Result.MISSED_DRAW,
                result(Endgame.QUEEN_MATE, "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1", "g1g6"));
        // The queen lost: only kings are left.
        assertEquals(
                Result.MISSED_DRAW,
                result(Endgame.QUEEN_MATE, "8/8/8/3k4/8/2Q5/8/K7 w - - 0 1", "c3d4 d5d4"));
        // A win counts once the pawn is gone and the queen is still there.
        String queenVsPawn = "8/8/8/8/8/2K1Q3/3p4/1k6 w - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.QUEEN_VS_PAWN_WIN, queenVsPawn, ""));
        assertEquals(
                Result.ACHIEVED_BARE_KING, result(Endgame.QUEEN_VS_PAWN_WIN, queenVsPawn, "e3d2"));
        // A mating endgame does not end by material: it starts with a bare king.
        assertEquals(
                Result.IN_PROGRESS, result(Endgame.ROOK_MATE, "8/8/8/3k4/8/8/8/K6R w - - 0 1", ""));
    }

    @Test
    public void holding() {
        // The pawn taken, or stalemate: a draw by the rules holds.
        assertEquals(
                Result.IN_PROGRESS,
                result(Endgame.PAWN_HOLD, "8/8/8/8/8/8/4p1k1/4K3 w - - 0 1", ""));
        assertEquals(
                Result.ACHIEVED_DRAW,
                result(Endgame.PAWN_HOLD, "8/8/8/8/8/8/4p1k1/4K3 w - - 0 1", "e1e2"));
        assertEquals(
                Result.ACHIEVED_DRAW,
                result(Endgame.PAWN_HOLD, "8/8/8/8/8/5k2/4p3/4K3 b - - 0 1", "f3e3"));
        // The repetition ends it as a draw before thirty moves are held, which holds as well.
        String philidor = "4k3/7R/r7/3KP3/8/8/8/8 b - - 0 1";
        EndgameRun held = new EndgameRun(Endgame.PHILIDOR, philidor);
        ChessGame game = play(held, "");
        assertEquals(30, held.movesLeftToHold(game));
        for (int round = 0; round < 15; round++) {
            for (String uci : new String[] {"a6b6", "h7g7", "b6a6", "g7h7"}) {
                if (held.result(game) == Result.IN_PROGRESS) {
                    assertTrue(game.applyUciMove(uci));
                }
            }
        }
        assertEquals(Result.ACHIEVED_DRAW, held.result(game));
        EndgameRun open = new EndgameRun(Endgame.PHILIDOR, philidor);
        assertEquals(29, open.movesLeftToHold(play(open, "a6b6")));
        // The rook lost against a rook: missed.
        assertEquals(Result.MISSED_BARE_KING, result(Endgame.PHILIDOR, philidor, "a6d6 e5d6"));
        // Mated.
        assertEquals(
                Result.MISSED_MATED,
                result(Endgame.PAWN_HOLD, "6k1/8/5KQ1/8/8/8/p7/8 b - - 0 1", "g8h8 g6g7"));
    }

    @Test
    public void thirtyOwnMovesHold() {
        // The lone king steps to and fro while pawns advance: no position comes twice.
        EndgameRun run = new EndgameRun(Endgame.PAWN_HOLD, "7k/8/8/8/8/8/PPPPPPP1/K7 b - - 0 1");
        ChessGame game = play(run, "");
        List<String> replies = new ArrayList<>();
        for (char file = 'a'; file <= 'g'; file++) {
            for (char rank = '2'; rank <= '5'; rank++) {
                replies.add("" + file + rank + file + (char) (rank + 1));
            }
        }
        replies.add("a1b1");
        replies.add("b1c1");
        for (int own = 0; own < Endgame.HOLD_MOVES; own++) {
            assertEquals(Result.IN_PROGRESS, run.result(game), "after " + own);
            assertEquals(Endgame.HOLD_MOVES - own, run.movesLeftToHold(game));
            assertTrue(game.applyUciMove(own % 2 == 0 ? "h8g8" : "g8h8"));
            if (own < Endgame.HOLD_MOVES - 1) {
                assertTrue(game.applyUciMove(replies.get(own)), replies.get(own));
            }
        }
        // The last move still has to be answered.
        assertEquals(Result.IN_PROGRESS, run.result(game), "before the last reply");
        assertEquals(0, run.movesLeftToHold(game));
        assertTrue(game.applyUciMove(replies.get(Endgame.HOLD_MOVES - 1)));
        assertEquals(Result.ACHIEVED_HELD, run.result(game));
        assertEquals(Result.ACHIEVED_HELD, run.result(game, OptionalInt.empty()));
        assertEquals(
                Result.ACHIEVED_HELD,
                run.result(game, OptionalInt.of(EndgameRun.LOSING_SCORE_CP - 1)),
                "an opponent that sees no win");
        assertEquals(
                Result.IN_PROGRESS,
                run.result(game, OptionalInt.of(EndgameRun.LOSING_SCORE_CP)),
                "an opponent that is winning");
        assertFalse(run.traineeToMove(game));
    }

    @Test
    public void aQueenThatCanBeTakenBackWinsNothing() {
        // Queen takes the pawn next to its king: the king takes back and it is a draw.
        String fen = "K7/6Q1/8/8/8/8/1pk5/8 w - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.QUEEN_VS_PAWN_WIN, fen, "g7b2"));
        assertEquals(Result.MISSED_DRAW, result(Endgame.QUEEN_VS_PAWN_WIN, fen, "g7b2 c2b2"));
        // The pawn queens where the king takes it.
        String pawn = "8/3kP3/8/8/8/8/8/K7 w - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.PAWN_WIN, pawn, "e7e8q"));
        assertEquals(Result.MISSED_DRAW, result(Endgame.PAWN_WIN, pawn, "e7e8q d7e8"));
        // Out of the king's reach it is won.
        assertEquals(
                Result.ACHIEVED_BARE_KING,
                result(Endgame.PAWN_WIN, "8/1k2P3/8/8/8/8/8/K7 w - - 0 1", "e7e8q"));
    }

    @Test
    public void aPieceTheLoneKingCanTakeBackLosesNothing() {
        // The rooks are traded into a drawn pawn ending.
        String philidor = "4k3/7R/4r3/3KP3/8/8/8/8 b - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.PHILIDOR, philidor, "e6e7 h7e7"));
        assertEquals(Result.IN_PROGRESS, result(Endgame.PHILIDOR, philidor, "e6e7 h7e7 e8e7"));
        // The pawn queens on a square the king takes.
        String pawn = "8/8/8/8/8/2k5/4p3/5K2 w - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.PAWN_HOLD, pawn, "f1f2 e2e1q"));
        assertEquals(Result.ACHIEVED_DRAW, result(Endgame.PAWN_HOLD, pawn, "f1f2 e2e1q f2e1"));
        // The queen takes the pawn and is taken.
        String queen = "K7/8/8/8/8/3Q4/2p5/1k6 b - - 0 1";
        assertEquals(Result.IN_PROGRESS, result(Endgame.QUEEN_VS_PAWN_HOLD, queen, "b1b2 d3c2"));
        assertEquals(
                Result.ACHIEVED_DRAW, result(Endgame.QUEEN_VS_PAWN_HOLD, queen, "b1b2 d3c2 b2c2"));
        // Out of reach it is lost.
        assertEquals(
                Result.MISSED_BARE_KING,
                result(Endgame.QUEEN_VS_PAWN_HOLD, "K7/8/8/8/8/3Q4/2p5/k7 b - - 0 1", "a1a2 d3c2"));
    }

    @Test
    public void noFirstMoveFromATheoryPositionEndsWithTheGoalReached() {
        // What a single move reaches is not learnt: every theory position asks for more.
        Random random = new Random(7);
        for (Endgame endgame : Endgame.values()) {
            if (endgame.theory().isEmpty()) {
                continue;
            }
            for (int i = 0; i < 200; i++) {
                EndgameRun run = new EndgameRun(endgame, endgame.randomFen(random));
                ChessGame start = play(run, "");
                for (Square from : Square.values()) {
                    if (from == Square.NONE || !start.hasSideToMovePieceOn(from)) {
                        continue;
                    }
                    for (Square to : start.legalDestinationsFrom(from)) {
                        ChessGame game = play(run, "");
                        Piece promotion =
                                game.isPromotion(from, to)
                                        ? (run.trainee() == Side.WHITE
                                                ? Piece.WHITE_QUEEN
                                                : Piece.BLACK_QUEEN)
                                        : Piece.NONE;
                        assertTrue(game.applyMove(from, to, promotion));
                        assertFalse(
                                run.result(game).isAchieved(),
                                endgame + " " + run.startFen() + " " + from + to);
                    }
                }
            }
        }
    }

    @Test
    public void progressAndWhatComesNext() {
        EndgameProgress progress = new EndgameProgress();
        assertTrue(progress.add(Endgame.ROOK_MATE));
        assertFalse(progress.add(Endgame.ROOK_MATE));
        progress.add(Endgame.QUEEN_MATE);
        assertEquals("kq-k kr-k", progress.key());
        assertEquals(progress.mastered(), EndgameProgress.fromKey("kr-k nonsense kq-k").mastered());
        assertTrue(EndgameProgress.fromKey(null).isEmpty());
        assertTrue(EndgameProgress.fromKey("").isEmpty());
        assertEquals(Endgame.QUEEN_MATE, Endgame.next(null, Set.of()));
        assertEquals(Endgame.PAWN_WIN, Endgame.next(Endgame.QUEEN_MATE, progress.mastered()));
        assertEquals(
                Endgame.PAWN_WIN, Endgame.next(Endgame.BISHOP_KNIGHT_MATE, progress.mastered()));
        assertEquals(
                Endgame.PAWN_WIN, Endgame.next(Endgame.ROOK_MATE, EnumSet.allOf(Endgame.class)));
        Set<String> keys = new HashSet<>();
        for (Endgame endgame : Endgame.values()) {
            assertTrue(keys.add(endgame.key()));
            assertEquals(endgame, Endgame.fromKey(endgame.key()));
        }
        assertEquals(null, Endgame.fromKey("nonsense"));
        assertThrows(
                IllegalArgumentException.class,
                () -> new EndgameRun(Endgame.QUEEN_MATE, "8/8/8/8/8/8/8/8 w - - 0 1"));
    }
}
