/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a screen reader says for a board, which is drawn and has no parts of its own: each side's
 * pieces with their squares, the last move, a marked move or square (a hint), and a king in check.
 */
final class BoardDescription {

    private static final PieceType[] ORDER = {
        PieceType.KING,
        PieceType.QUEEN,
        PieceType.ROOK,
        PieceType.BISHOP,
        PieceType.KNIGHT,
        PieceType.PAWN
    };

    private BoardDescription() {}

    /**
     * The description of a board.
     *
     * @param pieces the piece on each square, by {@link Square#ordinal()} (a1 first); null or
     *     {@link Piece#NONE} for an empty square
     * @param lastFrom the last move's squares, or null
     * @param hintFrom the marked move's squares, or a marked square alone ({@code hintTo} null), or
     *     null
     * @param checked the square of a king in check, or null
     */
    static String describe(
            Piece[] pieces,
            Square lastFrom,
            Square lastTo,
            Square hintFrom,
            Square hintTo,
            Square checked) {
        List<String> parts = new ArrayList<>();
        parts.add(Messages.get("board_accessible_name"));
        for (Side side : Side.values()) {
            String placed = sidePieces(pieces, side);
            if (!placed.isEmpty()) {
                parts.add(
                        Messages.get(
                                "board_accessible_side_format",
                                Messages.get(side == Side.WHITE ? "color_white" : "color_black"),
                                placed));
            }
        }
        if (lastFrom != null && lastTo != null) {
            parts.add(
                    Messages.get(
                            "board_accessible_last_move_format", name(lastFrom), name(lastTo)));
        }
        if (hintFrom != null) {
            parts.add(
                    hintTo == null
                            ? Messages.get("board_accessible_hint_square_format", name(hintFrom))
                            : Messages.get(
                                    "board_accessible_hint_format", name(hintFrom), name(hintTo)));
        }
        if (checked != null) {
            parts.add(Messages.get("board_accessible_check_format", name(checked)));
        }
        return String.join(". ", parts) + ".";
    }

    /** "King e1, Queen d1, Pawn a2 b2" - one piece type after the other, its squares in a row. */
    private static String sidePieces(Piece[] pieces, Side side) {
        List<String> groups = new ArrayList<>();
        for (PieceType type : ORDER) {
            List<String> squares = new ArrayList<>();
            for (int i = 0; i < 64 && i < pieces.length; i++) {
                Piece piece = pieces[i];
                if (piece != null
                        && piece != Piece.NONE
                        && piece.getPieceType() == type
                        && piece.getPieceSide() == side) {
                    squares.add(name(Square.squareAt(i)));
                }
            }
            if (!squares.isEmpty()) {
                groups.add(pieceName(type) + " " + String.join(" ", squares));
            }
        }
        return String.join(", ", groups);
    }

    private static String pieceName(PieceType type) {
        return Messages.get(
                switch (type) {
                    case KING -> "piece_king";
                    case QUEEN -> "promotion_queen";
                    case ROOK -> "promotion_rook";
                    case BISHOP -> "promotion_bishop";
                    case KNIGHT -> "promotion_knight";
                    default -> "piece_pawn";
                });
    }

    private static String name(Square square) {
        return square.value().toLowerCase(Locale.ROOT);
    }
}
