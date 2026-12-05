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
     */
    public static List<String> splitGames(String pgnText) {
        List<String> blocks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean tagSeen = false;
        boolean eventSeen = false;
        boolean movetextSeen = false;
        for (String line : PgnText.normalizeLineEnds(pgnText).split("\n", -1)) {
            boolean tag = PgnText.isTagLine(line);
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
            } else if (tagSeen && !line.isBlank() && !line.startsWith("%")) {
                movetextSeen = true;
            }
            current.append(line).append('\n');
        }
        if (current.toString().isBlank()) {
            return blocks.isEmpty() ? List.of(current.toString()) : blocks;
        }
        blocks.add(current.toString());
        return blocks;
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
