/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningMatch;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.List;
import java.util.Set;

/**
 * What the game analysis says about the opening: which of the trainer's lines the game followed and
 * up to which move, and how the player fared once the line was over - the first mistake after it,
 * or that there was none. Tells apart knowing the moves from understanding the positions they lead
 * to.
 *
 * @param line the opening or variation the game followed ({@link OpeningMatch#line()})
 * @param bookPlies how many of the game's first moves were the line's
 * @param lastBookLabel the last of them as "5." or "5...", see {@link PostGameReport#plyLabel}
 * @param lastBookSan that move in SAN, or in UCI if unknown
 * @param firstMistake the first mistake or blunder after the line by one of the sides asked for, or
 *     null if there was none
 * @param mistakeMove which of its side's moves after the line that mistake was, counted from 1; 0
 *     without a mistake
 * @param movesAfterLine how many moves the side asked for played after the line; with both sides
 *     asked for, a move by each counted once
 */
public record OpeningDebrief(
        OpeningLine line,
        int bookPlies,
        String lastBookLabel,
        String lastBookSan,
        PostGameReport.FlaggedMove firstMistake,
        int mistakeMove,
        int movesAfterLine) {

    /**
     * Whether the game left the line right after the move that makes the variation it is named
     * after: then that name says how far the game followed it, and naming the last book move as
     * well would say it twice ("... 6...Ng4, up to 6... Ng4").
     */
    public boolean endsWithTheVariationsOwnMove() {
        return line.isVariation() && bookPlies == OpeningVariations.revealPly(line);
    }

    /**
     * @param match the opening the game followed
     * @param report the game's analysis, made with {@code match.plies()} book moves
     * @param uciMoves the game's moves, from the standard starting position
     * @param sanMoves the same moves in SAN, for display; a move missing there is shown in UCI
     * @param sides whose mistakes count: the player's own against an engine, both otherwise
     */
    public static OpeningDebrief of(
            OpeningMatch match,
            PostGameReport report,
            List<String> uciMoves,
            List<String> sanMoves,
            Set<Side> sides) {
        int bookPlies = match.plies();
        int last = bookPlies - 1;
        PostGameReport.FlaggedMove firstMistake = report.firstMistake(sides);
        // The mistake is at ply p, the line ended before ply bookPlies: the side that erred has
        // moved at p, p - 2, ... back to bookPlies or bookPlies + 1.
        int mistakeMove = firstMistake == null ? 0 : (firstMistake.ply() - bookPlies) / 2 + 1;
        return new OpeningDebrief(
                match.line(),
                bookPlies,
                PostGameReport.plyLabel(last),
                last < sanMoves.size() ? sanMoves.get(last) : uciMoves.get(last),
                firstMistake,
                mistakeMove,
                movesAfterLine(uciMoves.size(), bookPlies, sides));
    }

    /** The moves after the line by the side whose mistakes count, or full moves for both. */
    private static int movesAfterLine(int plies, int bookPlies, Set<Side> sides) {
        if (sides.size() != 1) {
            return (plies - bookPlies + 1) / 2;
        }
        int own = 0;
        for (int ply = bookPlies; ply < plies; ply++) {
            own += sides.contains(ply % 2 == 0 ? Side.WHITE : Side.BLACK) ? 1 : 0;
        }
        return own;
    }
}
