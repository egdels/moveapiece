/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The main line of a PGN game's movetext, read in one pass over its characters: comments in braces
 * and after a semicolon, variations in parentheses at any depth, numeric annotation glyphs, move
 * numbers and '%' escape lines are skipped; what is left are the moves as written and the result
 * token. Nothing in the text can make the reading loop or recurse - a brace or parenthesis that
 * does not belong anywhere is passed over, and one left open ends the reading, which is then {@link
 * Read#partial() partial}.
 */
public final class PgnMovetext {

    /**
     * What was read: the main line's moves as written (SAN or long algebraic, annotations still
     * attached), the result token at its end or null, and whether a comment or variation was left
     * open, so that the rest of the text could not be read.
     */
    public record Read(List<String> moves, String result, boolean partial) {
        public Read {
            moves = List.copyOf(moves);
        }
    }

    private PgnMovetext() {}

    /** Whether {@code token} is one of PGN's game termination markers. */
    public static boolean isResult(String token) {
        return token.equals("1-0")
                || token.equals("0-1")
                || token.equals("1/2-1/2")
                || token.equals("*");
    }

    /**
     * Reads the movetext {@code text} - a game's text after its tags; tag lines in it are skipped
     * as well. The main line ends at its result token; anything after that is not read.
     */
    public static Read read(String text) {
        List<String> moves = new ArrayList<>();
        String result = null;
        int depth = 0; // of variations
        int n = text.length();
        int i = 0;
        boolean lineStart = true;
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                lineStart = true;
                i++;
                continue;
            }
            if (lineStart && (c == '%' || isTagLineAt(text, i))) {
                i = endOfLine(text, i);
                continue;
            }
            lineStart = false;
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '{') {
                int close = text.indexOf('}', i + 1);
                if (close < 0) {
                    return new Read(moves, result, true);
                }
                i = close + 1;
            } else if (c == ';') {
                i = endOfLine(text, i);
            } else if (c == '(') {
                depth++;
                i++;
            } else if (c == ')') {
                if (depth > 0) {
                    depth--;
                }
                i++;
            } else if (c == '}') {
                i++; // closes nothing
            } else {
                int end = i;
                while (end < n && !isDelimiter(text.charAt(end))) {
                    end++;
                }
                String token = text.substring(i, end);
                i = end;
                if (depth > 0) {
                    continue;
                }
                String move = withoutMoveNumber(token);
                // Annotation glyphs and marks, and "e.p." written apart from its capture.
                if (move.isEmpty()
                        || move.startsWith("$")
                        || move.equals("e.p.")
                        || move.matches("[!?]+")) {
                    continue;
                }
                if (isResult(move) || move.equals("½-½")) {
                    result = move.equals("½-½") ? "1/2-1/2" : move;
                    return new Read(moves, result, false);
                }
                moves.add(move);
            }
        }
        return new Read(moves, result, depth > 0);
    }

    private static boolean isDelimiter(char c) {
        return Character.isWhitespace(c)
                || c == '{'
                || c == '}'
                || c == '('
                || c == ')'
                || c == ';';
    }

    private static int endOfLine(String text, int from) {
        int end = from;
        while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') {
            end++;
        }
        return end;
    }

    private static boolean isTagLineAt(String text, int from) {
        return text.charAt(from) == '['
                && PgnText.isTagLine(text.substring(from, endOfLine(text, from)));
    }

    /**
     * The token without a move number before it: "12." and "12..." give "", "12.e4" and "12...e5"
     * give the move; "..." and "…" alone give "".
     */
    static String withoutMoveNumber(String token) {
        int k = 0;
        while (k < token.length() && Character.isDigit(token.charAt(k))) {
            k++;
        }
        int dots = k;
        while (dots < token.length() && (token.charAt(dots) == '.' || token.charAt(dots) == '…')) {
            dots++;
        }
        if (dots > k) {
            return token.substring(dots);
        }
        return token;
    }
}
