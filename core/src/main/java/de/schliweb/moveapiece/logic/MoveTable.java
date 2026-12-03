/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * The move history as a table: one row per move number with White's and Black's move side by side,
 * built from the numbered movetext of {@link ChessGame#toSan()} / {@link ChessGame#toFullSan()}.
 */
public final class MoveTable {

    /**
     * One move number. {@code white} is {@code null} in the first row of a game Black opens, {@code
     * black} is {@code null} while Black has not answered yet. {@code whitePly} and {@code
     * blackPly} are the 1-based positions of the two moves in the game (as {@link
     * ChessGame#jumpToPly} counts them), 0 for a missing move.
     */
    public record Row(int number, String white, String black, int whitePly, int blackPly) {}

    private MoveTable() {}

    /** The rows for {@code san}; empty for an empty movetext. */
    public static List<Row> rows(String san) {
        List<Row> rows = new ArrayList<>();
        int number = 0;
        int ply = 0;
        boolean blackOpens = false;
        boolean whiteNext = true;
        for (String token : san.trim().split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (token.matches(ChessGame.MOVE_NUMBER_TOKEN)) {
                number = Integer.parseInt(token.substring(0, token.indexOf('.')));
                blackOpens = token.endsWith("...");
                continue;
            }
            ply++;
            if (blackOpens) {
                rows.add(new Row(number, null, token, 0, ply));
                blackOpens = false;
                whiteNext = true;
            } else if (whiteNext) {
                rows.add(new Row(number, token, null, ply, 0));
                whiteNext = false;
            } else {
                Row open = rows.remove(rows.size() - 1);
                rows.add(new Row(open.number(), open.white(), token, open.whitePly(), ply));
                whiteNext = true;
            }
        }
        return rows;
    }
}
