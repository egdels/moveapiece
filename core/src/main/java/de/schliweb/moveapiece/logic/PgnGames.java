/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight, chesslib-free scan of a PGN text's game boundaries and header tags - used only to
 * offer a "pick which game" list for a multi-game file without paying chesslib's full per-game
 * SAN-decode cost just to show a preview (see {@link ChessGame#loadPgn}, which does the real,
 * authoritative parse of whichever single block is ultimately picked).
 */
public final class PgnGames {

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
            return blocks.isEmpty() ? List.of(current.toString()) : splitUntagged(blocks);
        }
        blocks.add(current.toString());
        return splitUntagged(blocks);
    }

    /**
     * Games of moves only that follow a tagged game in the same file: each block's movetext is
     * split after its result token as in a file of moves only, the first part staying with the
     * block's header.
     */
    private static List<String> splitUntagged(List<String> blocks) {
        List<String> games = new ArrayList<>();
        for (String block : blocks) {
            String[] lines = block.split("\n", -1);
            int firstTag = -1;
            for (int i = 0; i < lines.length; i++) {
                if (PgnText.isTagLine(lines[i])) {
                    firstTag = i;
                    break;
                }
            }
            if (firstTag < 0) {
                games.add(block);
                continue;
            }
            int movetext = firstTag;
            while (movetext < lines.length
                    && (PgnText.isTagLine(lines[movetext]) || lines[movetext].isBlank())) {
                movetext++;
            }
            StringBuilder header = new StringBuilder();
            for (int i = 0; i < movetext; i++) {
                header.append(lines[i]).append('\n');
            }
            String[] rest = java.util.Arrays.copyOfRange(lines, movetext, lines.length);
            List<String> parts = splitAtResults(rest);
            games.add(header + parts.get(0));
            for (int i = 1; i < parts.size(); i++) {
                String part = parts.get(i);
                if (hasMoves(part)) {
                    games.add(part);
                } else {
                    // A comment or blank lines after the result stay with the game before.
                    int last = games.size() - 1;
                    games.set(last, games.get(last) + part);
                }
            }
        }
        return games;
    }

    /** Whether {@code text} holds a token outside comments, such as a move. */
    private static boolean hasMoves(String text) {
        Lexer lexer = new Lexer();
        for (String line : text.split("\n", -1)) {
            if (!line.startsWith("%") && lexer.hasToken(line)) {
                return true;
            }
        }
        return false;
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

    /**
     * A file of moves only, split after each result token outside comments and variations - also in
     * the middle of a line, when moves follow the result on it. A comment after the result on its
     * line stays with that game. A comment left open that is never closed ends its game at the next
     * blank line, so that it cannot swallow the games after it.
     */
    private static List<String> splitAtResults(String[] lines) {
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        Lexer lexer = new Lexer();
        // A comment opened after the last game's result and not closed yet: it belongs to that
        // game, also when it runs over several lines or paragraphs.
        boolean trailingComment = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (trailingComment) {
                int last = blocks.size() - 1;
                int close = line.startsWith("%") ? -1 : line.indexOf('}');
                if (close < 0) {
                    blocks.set(last, blocks.get(last) + line + '\n');
                    // One never closed ends at a blank line, as a game's would.
                    trailingComment = !(line.isBlank() && neverClosed(lines, i + 1));
                    continue;
                }
                blocks.set(last, blocks.get(last) + line.substring(0, close + 1) + '\n');
                trailingComment = false;
                line = line.substring(close + 1);
                if (line.isBlank()) {
                    continue;
                }
            }
            if (line.startsWith("%")) {
                current.append(line).append('\n');
                continue;
            }
            if (lexer.inComment && line.isBlank() && neverClosed(lines, i + 1)) {
                if (!current.toString().isBlank()) {
                    blocks.add(current.toString());
                    current.setLength(0);
                }
                lexer = new Lexer();
                continue;
            }
            int pos = 0;
            while (true) {
                int end = lexer.readToResult(line, pos);
                if (end < 0) {
                    current.append(line, pos, line.length()).append('\n');
                    break;
                }
                String rest = line.substring(end);
                boolean nextGame = new Lexer().hasToken(rest);
                current.append(nextGame ? line.substring(pos, end) : line.substring(pos))
                        .append('\n');
                blocks.add(current.toString());
                current.setLength(0);
                lexer = new Lexer();
                if (!nextGame) {
                    Lexer after = new Lexer();
                    after.read(rest);
                    trailingComment = after.inComment;
                    break;
                }
                pos = end;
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
     * Whether a comment open before {@code lines[from]} is never closed: the text from there to the
     * end closes no brace it did not open.
     */
    private static boolean neverClosed(String[] lines, int from) {
        Lexer lexer = new Lexer();
        boolean text = false;
        for (int i = from; i < lines.length; i++) {
            String line = lines[i];
            if (line.startsWith("%")) {
                continue;
            }
            text |= !line.isBlank();
            if (lexer.read(line)) {
                return false;
            }
        }
        return text;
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
         * Reads {@code line} from {@code from} up to the end of the first result token outside
         * comments and variations, and returns the index right after it; -1 if the line holds none
         * (it is then read to its end).
         */
        int readToResult(String line, int from) {
            int k = from;
            while (k < line.length()) {
                char c = line.charAt(k);
                if (inComment) {
                    inComment = c != '}';
                    k++;
                } else if (c == '{') {
                    inComment = true;
                    k++;
                } else if (c == ';') {
                    return -1;
                } else if (c == '(') {
                    depth++;
                    k++;
                } else if (c == ')') {
                    depth = Math.max(0, depth - 1);
                    k++;
                } else if (Character.isWhitespace(c) || c == '}') {
                    k++;
                } else {
                    int end = tokenEnd(line, k);
                    if (depth == 0 && PgnMovetext.isResult(line.substring(k, end))) {
                        return end;
                    }
                    k = end;
                }
            }
            return -1;
        }

        /** Whether {@code text} holds anything outside comments: a move, a number, a result. */
        boolean hasToken(String text) {
            for (int k = 0; k < text.length(); k++) {
                char c = text.charAt(k);
                if (inComment) {
                    inComment = c != '}';
                } else if (c == '{') {
                    inComment = true;
                } else if (c == ';') {
                    return false;
                } else if (!Character.isWhitespace(c) && "}()".indexOf(c) < 0) {
                    return true;
                }
            }
            return false;
        }

        private static int tokenEnd(String line, int k) {
            int end = k;
            while (end < line.length()
                    && "{}();".indexOf(line.charAt(end)) < 0
                    && !Character.isWhitespace(line.charAt(end))) {
                end++;
            }
            return end;
        }
    }

    /** How many of a game's first moves a summary of a game without players shows. */
    private static final int SUMMARY_PLIES = 6;

    /**
     * "White – Black (Date)" summary from a single game block's header tags, for a picker list.
     * Only the header counts, not a tag quoted in a comment. A game that names neither player is
     * summed up by its first moves and its result instead ("1. e4 e5 2. Nf3 … 1-0"), so that the
     * games of a file of moves only can be told apart.
     */
    public static String summarize(String gameBlock) {
        Map<String, String> tags = new LinkedHashMap<>();
        String movetext = ChessGame.headerAndMovetext(PgnText.normalizeLineEnds(gameBlock), tags);
        String white = nonEmpty(tags.get("White"));
        String black = nonEmpty(tags.get("Black"));
        String date = tags.get("Date");
        if (white == null && black == null) {
            String moves = firstMoves(movetext, tags.get("FEN"));
            if (moves != null) {
                return moves;
            }
        }
        String summary = (white == null ? "?" : white) + " – " + (black == null ? "?" : black);
        return date != null && !date.isEmpty() && !date.equals("????.??.??")
                ? summary + " (" + date + ")"
                : summary;
    }

    /**
     * {@link #summarize} of every game of a file, for its pick list; two games that would read the
     * same get their place in the file added ("[2]"), so that no two entries look alike.
     */
    public static List<String> summarizeAll(List<String> games) {
        List<String> labels = new ArrayList<>(games.size());
        Map<String, Integer> seen = new HashMap<>();
        for (String game : games) {
            String label = summarize(game);
            labels.add(label);
            seen.merge(label, 1, Integer::sum);
        }
        for (int i = 0; i < labels.size(); i++) {
            if (seen.get(labels.get(i)) > 1) {
                labels.set(i, labels.get(i) + " [" + (i + 1) + "]");
            }
        }
        return labels;
    }

    private static String nonEmpty(String value) {
        return value == null || value.isBlank() || value.trim().equals("?") ? null : value.trim();
    }

    /** The first moves of a movetext with move numbers, and its result; null without moves. */
    private static String firstMoves(String movetext, String fen) {
        PgnMovetext.Read read = PgnMovetext.read(movetext);
        if (read.moves().isEmpty()) {
            return null;
        }
        int ply = 0;
        if (fen != null) {
            String[] fields = fen.trim().split("\\s+");
            int fullMove = 1;
            if (fields.length > 5 && fields[5].matches("\\d{1,6}")) {
                fullMove = Math.max(1, Integer.parseInt(fields[5]));
            }
            ply = (fullMove - 1) * 2 + (fields.length > 1 && fields[1].equals("b") ? 1 : 0);
        }
        StringBuilder text = new StringBuilder();
        int shown = Math.min(SUMMARY_PLIES, read.moves().size());
        for (int i = 0; i < shown; i++, ply++) {
            if (i > 0) {
                text.append(' ');
            }
            if (ply % 2 == 0) {
                text.append(ply / 2 + 1).append(". ");
            } else if (i == 0) {
                text.append(ply / 2 + 1).append("... ");
            }
            text.append(read.moves().get(i));
        }
        if (read.moves().size() > shown) {
            text.append(" …");
        }
        if (read.result() != null) {
            text.append(' ').append(read.result());
        }
        return text.toString();
    }
}
