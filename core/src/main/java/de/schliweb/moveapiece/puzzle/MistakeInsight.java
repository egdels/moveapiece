/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.puzzle;

import de.schliweb.moveapiece.analysis.MoveCandidate;
import de.schliweb.moveapiece.puzzle.MistakePractice.Mistake;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * How easy it was to do better than a mistake: the chance that a player of {@code rating} finds a
 * good move in its position, which is what Maia's move probabilities ({@code
 * MaiaEngine#moveProbabilities}) add up to over the moves that would be accepted in practice.
 *
 * @param chance from 0 to 1
 * @param rating the rating the chance is for
 * @param verdict what to tell the player about it; null in between, where it would say little, and
 *     in a position that was decided either way
 */
public record MistakeInsight(double chance, int rating, Verdict verdict) {

    public enum Verdict {
        /** Most players of the rating find a good move. */
        AVOIDABLE,
        /** Hardly any does. */
        HARD
    }

    /**
     * The limits were tried on games of players rated 1000 to 2200 that the network had not been
     * trained on: above the first one 85 % of them found a good move, below the second one 15 %.
     */
    private static final double AVOIDABLE_FROM = 0.6;

    private static final double HARD_BELOW = 0.2;

    /** Four pawns: lost before the mistake, or still won after it, it cost nothing. */
    private static final int DECIDED_CP = 400;

    /** {@link #chance} as "so many of ten players", from 0 (hardly any) to 10 (almost all). */
    public int outOfTen() {
        return (int) Math.round(chance * 10);
    }

    /**
     * {@code mistakes} with their insight, in the order they are worth practising: the avoidable
     * ones, then the others, and at the end those in a game that was decided either way. Within
     * each group they stay in the order they were played.
     *
     * @param mistakes from {@link MistakePractice#find}, with the same {@code evals} and {@code
     *     candidates}
     * @param probabilities for each move of the game, how likely each legal move was instead of it
     */
    public static List<Mistake> judge(
            List<Mistake> mistakes,
            List<Integer> evals,
            List<List<MoveCandidate>> candidates,
            List<Map<String, Float>> probabilities,
            int rating) {
        List<Mistake> decided = new ArrayList<>();
        List<Mistake> judged = new ArrayList<>();
        for (Mistake mistake : mistakes) {
            int ply = mistake.ply();
            boolean isDecided = evals.get(ply) <= -DECIDED_CP || -evals.get(ply + 1) >= DECIDED_CP;
            MistakeInsight insight =
                    of(candidates.get(ply), probabilities.get(ply), rating, isDecided);
            (isDecided ? decided : judged).add(mistake.with(insight));
        }
        judged.sort(Comparator.comparing(mistake -> !isVerdict(mistake, Verdict.AVOIDABLE)));
        judged.addAll(decided);
        return judged;
    }

    private static MistakeInsight of(
            List<MoveCandidate> candidates,
            Map<String, Float> probabilities,
            int rating,
            boolean isDecided) {
        if (candidates.isEmpty() || probabilities.isEmpty()) {
            return null;
        }
        double chance = 0;
        int good = 0;
        for (MoveCandidate candidate : candidates) {
            if (MistakePractice.isAccepted(candidates.get(0), candidate)) {
                chance += probabilities.getOrDefault(candidate.uci(), 0f);
                good++;
            }
        }
        // Were all the lines searched good ones, there may be more: the sum is the least it can be.
        boolean mayBeMore = good == candidates.size() && good < probabilities.size();
        if (mayBeMore && chance < AVOIDABLE_FROM) {
            return null;
        }
        Verdict verdict = null;
        if (!isDecided && chance >= AVOIDABLE_FROM) {
            verdict = Verdict.AVOIDABLE;
        } else if (!isDecided && chance < HARD_BELOW) {
            verdict = Verdict.HARD;
        }
        return new MistakeInsight(Math.min(1, chance), rating, verdict);
    }

    private static boolean isVerdict(Mistake mistake, Verdict verdict) {
        return mistake.insight() != null && mistake.insight().verdict() == verdict;
    }

    /** How many of {@code mistakes} were avoidable. */
    public static int avoidable(List<Mistake> mistakes) {
        return (int) mistakes.stream().filter(m -> isVerdict(m, Verdict.AVOIDABLE)).count();
    }

    /** Whether there are mistakes and every one of them was hard to see. */
    public static boolean allHard(List<Mistake> mistakes) {
        return !mistakes.isEmpty() && mistakes.stream().allMatch(m -> isVerdict(m, Verdict.HARD));
    }
}
