/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.protocol.PieceCodes;

/**
 * Which way round a DGT e-Board stands. Its square numbers run from a8 to h1 when White sits at the
 * side with the coordinates' rank 1; set up the other way round, the starting position shows with
 * White's pieces on "rank 8", and every square number is turned around (index {@code 63 - i}).
 */
final class DgtBoardOrientation {

    private static final int[] START = new int[BoardState.SQUARE_COUNT];

    static {
        int[] back = {
            PieceCodes.WROOK,
            PieceCodes.WKNIGHT,
            PieceCodes.WBISHOP,
            PieceCodes.WQUEEN,
            PieceCodes.WKING,
            PieceCodes.WBISHOP,
            PieceCodes.WKNIGHT,
            PieceCodes.WROOK
        };
        for (int file = 0; file < 8; file++) {
            // Index 0 is a8: Black's back rank first, White's last.
            START[file] = back[file] + (PieceCodes.BPAWN - PieceCodes.WPAWN);
            START[8 + file] = PieceCodes.BPAWN;
            START[48 + file] = PieceCodes.WPAWN;
            START[56 + file] = back[file];
        }
    }

    private DgtBoardOrientation() {}

    /** Whether the board shows the standard starting position. */
    static boolean isStart(BoardState board) {
        for (int i = 0; i < BoardState.SQUARE_COUNT; i++) {
            if (board.pieceCodeAt(i) != START[i]) {
                return false;
            }
        }
        return true;
    }

    /** The board seen from the other side: square {@code i} becomes {@code 63 - i}. */
    static BoardState turned(BoardState board) {
        BoardState result = BoardState.empty();
        for (int i = 0; i < BoardState.SQUARE_COUNT; i++) {
            result = result.withSquare(BoardState.SQUARE_COUNT - 1 - i, board.pieceCodeAt(i));
        }
        return result;
    }
}
