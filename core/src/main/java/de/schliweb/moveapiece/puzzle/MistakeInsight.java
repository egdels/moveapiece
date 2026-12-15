/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.puzzle;

import de.schliweb.moveapiece.analysis.MoveCandidate;
import de.schliweb.moveapiece.analysis.MoveQuality;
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
 * @param atLeast whether {@code chance} is only the least it can be, as there may be more good
 *     moves than the engine looked at
 * @param rating the rating the chance is for
 * @param verdict what to tell the player about it; null in between, where it would say little
 */
public record MistakeInsight(double chance, boolean atLeast, int rating, Verdict verdict) {

    public enum Verdict {
        /** Most players of the rating find a good move. */
        AVOIDABLE,
        /** Hardly any does. */
        HARD
    }

    /**
     * The limits were tried on games of players rated 1000 to 2200 that the network had not been
     * trained on: above the first one 84 % of them found a good move, below the second one 17 %
     * (with the rating taken to be 1500 and three lines searched, as the apps do; see
     * MAIA_PROVENANCE.md).
     */
    private static final double AVOIDABLE_FROM = 0.6;

    private static final double HARD_BELOW = 0.2;

    /**
     * Four pawns: one side was far ahead before the mistake and still was after it. Such games do
     * turn around, so the mistake is judged like any other, but there are more instructive ones.
     */
    private static final int FAR_AHEAD_CP = 400;

    /**
     * {@link #chance} as "so many of ten players", from 0 (hardly any) to 10 (almost all). Rounded
     * down, so that it agrees with the {@link #verdict}: a mistake hard to see is at most one in
     * ten, an avoidable one at least six.
     */
    public int outOfTen() {
        return (int) (chance * 10 + 1e-9);
    }

    /**
     * {@code mistakes} with their insight, in the order they are worth practising: the avoidable
     * ones, then the others, each group with those at its end that were made with one side far
     * ahead. Otherwise they stay in the order they were played.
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
        return judge(mistakes, null, evals, candidates, probabilities, rating);
    }

    /**
     * As {@link #judge(List, List, List, List, int)}, with the moves played ({@code uciMoves}, one
     * per ply): the mistake itself never counts as one of the other sound moves that would keep it
     * from being hard to see, even where a deeper search thinks better of it.
     */
    public static List<Mistake> judge(
            List<Mistake> mistakes,
            List<String> uciMoves,
            List<Integer> evals,
            List<List<MoveCandidate>> candidates,
            List<Map<String, Float>> probabilities,
            int rating) {
        List<Mistake> judged = new ArrayList<>();
        for (Mistake mistake : mistakes) {
            int ply = mistake.ply();
            String played = uciMoves != null && ply < uciMoves.size() ? uciMoves.get(ply) : null;
            judged.add(
                    mistake.with(of(candidates.get(ply), probabilities.get(ply), played, rating)));
        }
        judged.sort(
                Comparator.comparing((Mistake mistake) -> !isVerdict(mistake, Verdict.AVOIDABLE))
                        .thenComparing(mistake -> isFarAhead(evals, mistake.ply())));
        return judged;
    }

    /** Whether the side that moved at {@code ply} was lost before it, or still won after it. */
    private static boolean isFarAhead(List<Integer> evals, int ply) {
        return evals.get(ply) <= -FAR_AHEAD_CP || -evals.get(ply + 1) >= FAR_AHEAD_CP;
    }

    /** Null where the moves searched do not allow an honest word on the chance. */
    private static MistakeInsight of(
            List<MoveCandidate> candidates,
            Map<String, Float> probabilities,
            String played,
            int rating) {
        if (candidates.isEmpty() || probabilities.isEmpty()) {
            return null;
        }
        MoveCandidate best = candidates.get(0);
        double chance = 0;
        double noMistakeChance = 0;
        boolean allGood = true;
        boolean noneAMistake = true;
        for (MoveCandidate candidate : candidates) {
            if (candidate.uci().equals(played)) {
                // The mistake itself: neither one of the other sound moves nor a line that says
                // the moves not searched are worse.
                continue;
            }
            double probability = probabilities.getOrDefault(candidate.uci(), 0f);
            boolean good = MistakePractice.isAccepted(best, candidate);
            boolean noMistake = good || !isMistake(best, candidate);
            chance += good ? probability : 0;
            noMistakeChance += noMistake ? probability : 0;
            allGood &= good;
            noneAMistake &= noMistake;
        }
        // Where every line searched is fine, there may be more such moves: the sums are then only
        // the least they can be.
        boolean mayBeMore = candidates.size() < probabilities.size();
        boolean atLeast = allGood && mayBeMore;
        if (chance >= AVOIDABLE_FROM) {
            return new MistakeInsight(Math.min(1, chance), atLeast, rating, Verdict.AVOIDABLE);
        }
        if (atLeast) {
            return null;
        }
        if (chance >= HARD_BELOW) {
            return new MistakeInsight(chance, false, rating, null);
        }
        // Few find a good move, but that does not make the mistake hard to avoid: many may play
        // one that is not quite as good and no mistake either.
        if (noMistakeChance >= HARD_BELOW || (noneAMistake && mayBeMore)) {
            return null;
        }
        return new MistakeInsight(chance, false, rating, Verdict.HARD);
    }

    /** Whether playing {@code candidate} instead of {@code best} counts as a mistake or worse. */
    private static boolean isMistake(MoveCandidate best, MoveCandidate candidate) {
        MoveQuality quality = MoveQuality.of(MoveQuality.cpLoss(best.cp(), -candidate.cp()));
        return quality == MoveQuality.MISTAKE || quality == MoveQuality.BLUNDER;
    }

    private static boolean isVerdict(Mistake mistake, Verdict verdict) {
        return mistake.insight() != null && mistake.insight().verdict() == verdict;
    }

    /** How many of {@code mistakes} were avoidable. */
    public static int avoidable(List<Mistake> mistakes) {
        return (int) mistakes.stream().filter(m -> isVerdict(m, Verdict.AVOIDABLE)).count();
    }

    /**
     * How many mistakes the report lists, if every one of them was hard to see; 0 if one was not,
     * or none is listed.
     *
     * @param listedPlies the plies of the moves the report lists as a mistake or a blunder, counted
     *     from the game's start; some of them, such as those in a lost position, are not in {@code
     *     mistakes}, and so not hard to see
     */
    public static int allHard(List<Mistake> mistakes, List<Integer> listedPlies) {
        for (int ply : listedPlies) {
            if (mistakes.stream().noneMatch(m -> m.ply() == ply && isVerdict(m, Verdict.HARD))) {
                return 0;
            }
        }
        return listedPlies.size();
    }
}
