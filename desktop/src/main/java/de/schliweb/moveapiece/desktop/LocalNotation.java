/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import de.schliweb.moveapiece.analysis.MoveNotes;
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
     * The promotion piece a typed key names: 0 queen, 1 rook, 2 bishop, 3 knight, or -1 for none.
     * The language's own letter ({@code letters}, king queen rook bishop knight) counts first, then
     * the English one, in either case - a French "r" (roi, the king) is the English rook.
     */
    static int promotionChoice(String typed, String letters) {
        if (typed == null || typed.length() != 1) {
            return -1;
        }
        char key = Character.toUpperCase(typed.charAt(0));
        if (letters.length() == ENGLISH_LETTERS.length()) {
            int local = letters.toUpperCase(Locale.ROOT).indexOf(key);
            if (local >= 1) {
                return local - 1;
            }
        }
        int english = ENGLISH_LETTERS.indexOf(key);
        return english >= 1 ? english - 1 : -1;
    }

    /**
     * A number of pawns as the screen shows them all: one decimal, with the decimal separator of
     * the language, so the evaluation, the history's scores and the report agree.
     */
    static String pawns(double pawns) {
        return MoveNotes.withoutSignOfZero(String.format(Locale.getDefault(), "%.1f", pawns));
    }

    /** Like {@link #pawns}, with its sign written: "+0,4"; a value that rounds to zero is "0,0". */
    static String signedPawns(double pawns) {
        return MoveNotes.withoutSignOfZero(String.format(Locale.getDefault(), "%+.1f", pawns));
    }

    /**
     * A mate score as written in the move list, such as "#3", "-#1" or "-#" for mate on the board.
     */
    private static final java.util.regex.Pattern MATE_SCORE =
            java.util.regex.Pattern.compile("([-\u2212]?)#(\\d*)");

    /**
     * {@code score} as a screen reader should say it: a mate score in words ("mate in 1 for
     * Black"), the rest as written.
     */
    static String spokenScore(String score) {
        java.util.regex.Matcher m = MATE_SCORE.matcher(score);
        StringBuilder spoken = new StringBuilder();
        while (m.find()) {
            String side = Messages.get(m.group(1).isEmpty() ? "color_white" : "color_black");
            String words =
                    m.group(2).isEmpty()
                            ? Messages.get("move_score_checkmate_spoken_format", side)
                            : Messages.get("move_score_mate_spoken_format", m.group(2), side);
            m.appendReplacement(spoken, java.util.regex.Matcher.quoteReplacement(words));
        }
        m.appendTail(spoken);
        return spoken.toString();
    }

    /** A score of the move history ("+0.4", "#3") with the language's decimal separator. */
    static String score(String score) {
        char separator =
                DecimalFormatSymbols.getInstance(Locale.getDefault()).getDecimalSeparator();
        return score.replace('.', separator);
    }

    /**
     * An engine score of the side to move ({@code cp}, mates as {@link MoveQuality#mateToCp}) as
     * the evaluation and the move history show it: from White's side, "#3" or "-#3" for a mate.
     */
    static String whiteScore(int cp, boolean whiteToMove) {
        return score(MoveNotes.whiteScore(cp, whiteToMove).text());
    }
}
