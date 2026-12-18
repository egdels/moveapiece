/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

import com.github.bhlangonijr.chesslib.Board;
import java.util.List;
import java.util.Random;

/**
 * A board of FEN letters to put endgame positions together on: eight ranks from the eighth down,
 * the trainee's pieces in capitals.
 */
final class EndgameBoard {
    private static final char EMPTY = '.';

    private final char[][] ranks = new char[8][8];

    EndgameBoard() {
        for (char[] rank : ranks) {
            java.util.Arrays.fill(rank, EMPTY);
        }
    }

    /** The position of {@code fen} with the side to move, the trainee, in capitals. */
    static EndgameBoard traineeToMove(String fen) {
        String[] fields = fen.split(" ");
        String[] rows = fields[0].split("/");
        EndgameBoard board = new EndgameBoard();
        for (int rank = 0; rank < 8; rank++) {
            int file = 0;
            for (char character : rows[rank].toCharArray()) {
                if (Character.isDigit(character)) {
                    file += character - '0';
                } else {
                    board.ranks[rank][file++] = character;
                }
            }
        }
        return fields[1].equals("b") ? board.swapped() : board;
    }

    /**
     * The trainee's {@code pieces} (FEN letters, without the king) and king against the lone king
     * at random: the lone king off the edge, not in check and next to none of the trainee's pieces,
     * so the trainee starts with nothing to rescue and has to drive it to the edge. Two bishops
     * stand on squares of different colours.
     */
    static String randomMate(String pieces, Random random) {
        while (true) {
            EndgameBoard board = new EndgameBoard();
            int kingRank = 1 + random.nextInt(6);
            int kingFile = 1 + random.nextInt(6);
            board.ranks[kingRank][kingFile] = 'k';
            String own = "K" + pieces;
            int[] placedRank = new int[own.length()];
            int[] placedFile = new int[own.length()];
            boolean fits = true;
            for (int i = 0; i < own.length(); i++) {
                int rank;
                int file;
                do {
                    rank = random.nextInt(8);
                    file = random.nextInt(8);
                } while (board.ranks[rank][file] != EMPTY);
                board.ranks[rank][file] = own.charAt(i);
                placedRank[i] = rank;
                placedFile[i] = file;
                if (Math.max(Math.abs(rank - kingRank), Math.abs(file - kingFile)) < 2) {
                    fits = false;
                }
            }
            if (pieces.equals("BB")
                    && (placedRank[1] + placedFile[1]) % 2 == (placedRank[2] + placedFile[2]) % 2) {
                fits = false;
            }
            // The lone king may not stand in check with the trainee to move, and the trainee needs
            // a move and may not be in check.
            if (!fits || inCheck(board.placement() + " b - - 0 1")) {
                continue;
            }
            Board start = new Board();
            start.loadFromFen(board.placement() + " w - - 0 1");
            if (start.isKingAttacked() || start.legalMoves().isEmpty()) {
                continue;
            }
            return board.fen(random.nextBoolean());
        }
    }

    private static boolean inCheck(String fen) {
        Board board = new Board();
        board.loadFromFen(fen);
        return board.isKingAttacked();
    }

    /** One of {@code positions}, shifted, mirrored and coloured at random. */
    static String fromTheory(List<Endgame.Theory> positions, Random random) {
        Endgame.Theory theory = positions.get(random.nextInt(positions.size()));
        int shift =
                theory.firstShift() + random.nextInt(theory.lastShift() - theory.firstShift() + 1);
        EndgameBoard board = traineeToMove(theory.fen()).shifted(shift);
        if (random.nextBoolean()) {
            board = board.mirrored();
        }
        return board.fen(random.nextBoolean());
    }

    /** The colours and the board's two ends changed over. */
    EndgameBoard swapped() {
        EndgameBoard other = new EndgameBoard();
        for (int rank = 0; rank < 8; rank++) {
            for (int file = 0; file < 8; file++) {
                char character = ranks[rank][file];
                other.ranks[7 - rank][file] =
                        Character.isUpperCase(character)
                                ? Character.toLowerCase(character)
                                : Character.toUpperCase(character);
            }
        }
        return other;
    }

    EndgameBoard mirrored() {
        EndgameBoard other = new EndgameBoard();
        for (int rank = 0; rank < 8; rank++) {
            for (int file = 0; file < 8; file++) {
                other.ranks[rank][7 - file] = ranks[rank][file];
            }
        }
        return other;
    }

    /**
     * @throws IllegalArgumentException if a piece would leave the board
     */
    EndgameBoard shifted(int files) {
        EndgameBoard other = new EndgameBoard();
        for (int rank = 0; rank < 8; rank++) {
            for (int file = 0; file < 8; file++) {
                if (ranks[rank][file] == EMPTY) {
                    continue;
                }
                if (file + files < 0 || file + files > 7) {
                    throw new IllegalArgumentException("shift leaves the board");
                }
                other.ranks[rank][file + files] = ranks[rank][file];
            }
        }
        return other;
    }

    String placement() {
        StringBuilder text = new StringBuilder();
        for (int rank = 0; rank < 8; rank++) {
            if (rank > 0) {
                text.append('/');
            }
            int empty = 0;
            for (char character : ranks[rank]) {
                if (character == EMPTY) {
                    empty++;
                    continue;
                }
                if (empty > 0) {
                    text.append(empty);
                    empty = 0;
                }
                text.append(character);
            }
            if (empty > 0) {
                text.append(empty);
            }
        }
        return text.toString();
    }

    /** The position with the trainee to move, as White or as Black. */
    String fen(boolean traineeWhite) {
        return traineeWhite ? placement() + " w - - 0 1" : swapped().placement() + " b - - 0 1";
    }
}
