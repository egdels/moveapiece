/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import de.schliweb.moveapiece.analysis.MoveQuality;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Moves and pawn values as the reader's language writes them: the piece letters of the language
 * ("Sf3" in German) and its decimal separator ("+0,4"). Only for what is shown - a PGN and anything
 * parsed keeps the English letters every program reads.
 */
final class LocalNotation {

    private static final String ENGLISH_LETTERS = "KQRBN";

    private LocalNotation() {}

    /** {@code san} - one move or a whole line of moves - with the language's piece letters. */
    static String san(String san) {
        return san(san, Messages.get("piece_letters"));
    }

    /**
     * {@code san} with {@code letters} (king, queen, rook, bishop, knight) for the English ones. In
     * SAN an upper-case K, Q, R, B or N is always a piece - files are lower case, castling is
     * written with O - so every one of them is replaced, also in a line with move numbers.
     */
    static String san(String san, String letters) {
        if (san == null || san.isEmpty() || letters.length() != ENGLISH_LETTERS.length()) {
            return san;
        }
        char[] chars = san.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            int piece = ENGLISH_LETTERS.indexOf(chars[i]);
            if (piece >= 0) {
                chars[i] = letters.charAt(piece);
            }
        }
        return new String(chars);
    }

    /**
     * A number of pawns as the screen shows them all: one decimal, with the decimal separator of
     * the language, so the evaluation, the history's scores and the report agree.
     */
    static String pawns(double pawns) {
        return String.format(Locale.getDefault(), "%.1f", pawns);
    }

    /** Like {@link #pawns}, with its sign always written: "+0,4". */
    static String signedPawns(double pawns) {
        return String.format(Locale.getDefault(), "%+.1f", pawns);
    }

    /** A score of the move history ("+0.4", "#3") with the language's decimal separator. */
    static String score(String score) {
        char separator =
                DecimalFormatSymbols.getInstance(Locale.getDefault()).getDecimalSeparator();
        return score.replace('.', separator);
    }

    /** Engine scores at or above this are forced mates ({@link MoveQuality#mateToCp}). */
    private static final int MATE_FROM_CP = 90000;

    /**
     * An engine score of the side to move ({@code cp}, mates as {@link MoveQuality#mateToCp}) as
     * the evaluation and the move history show it: from White's side, "#3" or "-#3" for a mate.
     */
    static String whiteScore(int cp, boolean whiteToMove) {
        int white = whiteToMove ? cp : -cp;
        int magnitude = Math.abs(white);
        if (magnitude < MATE_FROM_CP) {
            return signedPawns(white / 100.0);
        }
        int moves = (100000 - magnitude) / 100;
        return (white < 0 ? "-#" : "#") + (moves == 0 ? "" : String.valueOf(moves));
    }
}
