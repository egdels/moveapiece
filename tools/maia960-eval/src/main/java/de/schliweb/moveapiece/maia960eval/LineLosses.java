/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The summary {@link OpeningLinesCheck} prints under its table, worked out apart from the engine so
 * that it can be tested: which moves lose most, and where the lines end.
 */
final class LineLosses {

    /**
     * The move of a line that loses most.
     *
     * @param centipawns what it loses
     * @param label the move as the table shows it, "2. f2f4"
     * @param lineId the line it was found in
     * @param movesUpTo the line's moves up to and including it, which says which move it is
     */
    record Loss(int centipawns, String label, String lineId, String movesUpTo) {}

    /**
     * Where a line ends.
     *
     * @param centipawns the evaluation for White
     * @param lineId the line
     */
    record End(int centipawns, String lineId) {}

    private LineLosses() {}

    /**
     * The {@code limit} largest losses, largest first. A move several lines share - the same move
     * after the same moves - counts once, under the first line that has it; the same move number
     * and squares in another opening is another move.
     */
    static List<Loss> largest(List<Loss> losses, int limit) {
        List<Loss> sorted = new ArrayList<>(losses);
        // A stable sort: lines with the same loss keep the order they were checked in.
        sorted.sort(Comparator.comparingInt(Loss::centipawns).reversed());
        Set<String> seen = new LinkedHashSet<>();
        List<Loss> largest = new ArrayList<>();
        for (Loss loss : sorted) {
            if (largest.size() < limit && seen.add(loss.movesUpTo())) {
                largest.add(loss);
            }
        }
        return largest;
    }

    /** The two lowest and the two highest ends, lowest first; fewer if there are fewer lines. */
    static List<End> extremes(List<End> ends) {
        List<End> sorted = new ArrayList<>(ends);
        sorted.sort(Comparator.comparingInt(End::centipawns));
        if (sorted.size() <= 4) {
            return sorted;
        }
        List<End> extremes = new ArrayList<>(sorted.subList(0, 2));
        extremes.addAll(sorted.subList(sorted.size() - 2, sorted.size()));
        return extremes;
    }
}
