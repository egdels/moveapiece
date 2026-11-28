/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import com.github.bhlangonijr.chesslib.Side;
import java.util.ArrayList;
import java.util.List;

/**
 * Which of the trainer's openings a game followed, and for how long: the longest of the trainer's
 * lines the game's moves begin with. Found from the moves alone, so nothing has to be kept about
 * where a game came from - it holds for a game continued from the trainer, for one that was
 * exported and imported again, and for one that merely happens to follow a line.
 *
 * @param opening the opening
 * @param line what to call it: the variation the game followed far enough to tell it from the
 *     opening's other lines, otherwise the opening itself
 * @param plies how many of the game's first moves follow the line: its book moves
 */
public record OpeningMatch(OpeningLine opening, OpeningLine line, int plies) {

    /** A game has to follow a line at least this long to be said to have played the opening. */
    public static final int MIN_PLIES = 4;

    /**
     * The opening that a game from the standard starting position with these moves followed, or
     * null if it followed none - not through the opening's defining moves, or not for {@link
     * #MIN_PLIES}. Move orders are compared, not positions: a transposition is not found.
     */
    public static OpeningMatch find(List<String> uciMoves) {
        OpeningMatch best = null;
        for (OpeningLine opening : OpeningRepository.ALL) {
            List<OpeningLine> lines = new ArrayList<>();
            lines.add(opening);
            for (Side side : new Side[] {Side.WHITE, Side.BLACK}) {
                for (OpeningLine line : OpeningVariations.of(opening, side)) {
                    if (line != opening) {
                        lines.add(line);
                    }
                }
            }
            int plies = 0;
            for (OpeningLine line : lines) {
                plies = Math.max(plies, followed(uciMoves, line));
            }
            if (plies < Math.max(MIN_PLIES, opening.definingPlies())
                    || (best != null && plies <= best.plies())) {
                continue;
            }
            // The first variation followed that far which has shown itself by then; a game that
            // stays where the lines have not parted yet is the opening and nothing more.
            OpeningLine named = opening;
            for (OpeningLine line : lines) {
                if (line.isVariation()
                        && followed(uciMoves, line) == plies
                        && OpeningVariations.revealPly(line) <= plies) {
                    named = line;
                    break;
                }
            }
            best = new OpeningMatch(opening, named, plies);
        }
        return best;
    }

    /** How many of the game's first moves are the line's. */
    private static int followed(List<String> uciMoves, OpeningLine line) {
        int shared = Math.min(uciMoves.size(), line.uciMoves().size());
        for (int i = 0; i < shared; i++) {
            if (!uciMoves.get(i).equals(line.uciMoves().get(i))) {
                return i;
            }
        }
        return shared;
    }
}
