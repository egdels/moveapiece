/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight, chesslib-free scan of a PGN text's game boundaries and header tags - used only to
 * offer a "pick which game" list for a multi-game file without paying chesslib's full per-game
 * SAN-decode cost just to show a preview (see {@link ChessGame#loadPgn}, which does the real,
 * authoritative parse of whichever single block is ultimately picked).
 */
public final class PgnGames {

    private static final Pattern TAG = Pattern.compile("\\[(\\w+)\\s+\"([^\"]*)\"]");

    private PgnGames() {}

    /**
     * Splits {@code pgnText} into one block per game. A game starts at its first tag: a tag that
     * follows movetext, or a second "[Event ...]" tag, begins the next game - so games without an
     * Event tag are told apart too. Text before the first tag stays with the first game, whose
     * import leaves it out ({@link ChessGame#loadPgn}). Windows and classic Mac line ends are read
     * as well.
     *
     * <p>Inside a comment left open, a tag line begins the next game only if that game closes no
     * brace it did not open: a comment that quotes a header, or a whole game, and is closed later
     * stays one comment, while a comment never closed cannot swallow the games after it. A file
     * without any tag (moves only) is split after each result token.
     */
    public static List<String> splitGames(String pgnText) {
        String[] lines = PgnText.normalizeLineEnds(pgnText).split("\n", -1);
        boolean anyTag = false;
        for (String line : lines) {
            if (PgnText.isTagLine(line)) {
                anyTag = true;
                break;
            }
        }
        if (!anyTag) {
            return splitAtResults(lines);
        }
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean tagSeen = false;
        boolean eventSeen = false;
        boolean movetextSeen = false;
        Lexer lexer = new Lexer();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            boolean tag = PgnText.isTagLine(line);
            if (tag && lexer.inComment && !beginsGame(lines, i)) {
                tag = false; // quoted inside a comment that is closed later
            }
            boolean event = tag && line.trim().startsWith("[Event ");
            if (tag && tagSeen && (movetextSeen || (event && eventSeen))) {
                blocks.add(current.toString());
                current.setLength(0);
                eventSeen = false;
                movetextSeen = false;
            }
            if (tag) {
                tagSeen = true;
                eventSeen |= event;
                lexer = new Lexer();
            } else {
                if (tagSeen && !line.isBlank() && !line.startsWith("%")) {
                    movetextSeen = true;
                }
                if (!line.startsWith("%")) {
                    lexer.read(line);
                }
            }
            current.append(line).append('\n');
        }
        if (current.toString().isBlank()) {
            return blocks.isEmpty() ? List.of(current.toString()) : blocks;
        }
        blocks.add(current.toString());
        return blocks;
    }

    /**
     * Whether the tag line {@code lines[from]}, met inside an open comment, begins a game of its
     * own: the text from there to the next game's header, or the end, closes no brace it did not
     * open.
     */
    private static boolean beginsGame(String[] lines, int from) {
        Lexer lexer = new Lexer();
        boolean movetextSeen = false;
        for (int i = from; i < lines.length; i++) {
            String line = lines[i];
            if (PgnText.isTagLine(line) && !lexer.inComment) {
                if (movetextSeen) {
                    return true; // the next game's header
                }
                continue;
            }
            if (line.startsWith("%")) {
                continue;
            }
            if (!line.isBlank()) {
                movetextSeen = true;
            }
            if (lexer.read(line)) {
                return false;
            }
        }
        return true;
    }

    /** A file of moves only, split after each result token outside comments and variations. */
    private static List<String> splitAtResults(String[] lines) {
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        Lexer lexer = new Lexer();
        for (String line : lines) {
            current.append(line).append('\n');
            if (!line.startsWith("%") && lexer.read(line, true)) {
                blocks.add(current.toString());
                current.setLength(0);
                lexer = new Lexer();
            }
        }
        if (blocks.isEmpty()) {
            return List.of(current.toString());
        }
        if (!current.toString().isBlank()) {
            blocks.add(current.toString());
        }
        return blocks;
    }

    /**
     * Where a scan of movetext stands, line after line: in a comment, and how deep in variations.
     */
    private static final class Lexer {
        boolean inComment;
        int depth;

        /** Reads a line; true if it holds a '}' that closes no comment of this text. */
        boolean read(String line) {
            boolean strayClose = false;
            for (int k = 0; k < line.length(); k++) {
                char c = line.charAt(k);
                if (inComment) {
                    inComment = c != '}';
                } else if (c == '{') {
                    inComment = true;
                } else if (c == '}') {
                    strayClose = true;
                } else if (c == ';') {
                    break;
                } else if (c == '(') {
                    depth++;
                } else if (c == ')' && depth > 0) {
                    depth--;
                }
            }
            return strayClose;
        }

        /**
         * With {@code results}: reads a line and tells whether a result token outside comments and
         * variations ends a game in it (the rest of the line then belongs to that game too).
         */
        boolean read(String line, boolean results) {
            int k = 0;
            boolean ended = false;
            while (k < line.length()) {
                char c = line.charAt(k);
                if (inComment) {
                    inComment = c != '}';
                    k++;
                } else if (c == '{') {
                    inComment = true;
                    k++;
                } else if (c == ';') {
                    break;
                } else if (c == '(') {
                    depth++;
                    k++;
                } else if (c == ')') {
                    depth = Math.max(0, depth - 1);
                    k++;
                } else if (Character.isWhitespace(c) || c == '}') {
                    k++;
                } else {
                    int end = k;
                    while (end < line.length()
                            && "{}();".indexOf(line.charAt(end)) < 0
                            && !Character.isWhitespace(line.charAt(end))) {
                        end++;
                    }
                    if (results && depth == 0 && PgnMovetext.isResult(line.substring(k, end))) {
                        ended = true;
                    }
                    k = end;
                }
            }
            return ended;
        }
    }

    /** "White – Black (Date)" summary from a single game block's header tags, for a picker list. */
    public static String summarize(String gameBlock) {
        String white = "?";
        String black = "?";
        String date = null;
        Matcher m = TAG.matcher(gameBlock);
        while (m.find()) {
            switch (m.group(1)) {
                case "White":
                    white = m.group(2);
                    break;
                case "Black":
                    black = m.group(2);
                    break;
                case "Date":
                    date = m.group(2);
                    break;
                default:
                    break;
            }
        }
        String summary = white + " – " + black;
        return date != null && !date.isEmpty() && !date.equals("????.??.??")
                ? summary + " (" + date + ")"
                : summary;
    }
}
