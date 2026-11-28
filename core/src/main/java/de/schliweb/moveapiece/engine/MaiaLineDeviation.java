/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import java.util.Random;

/**
 * How Maia, playing the book side of an opening line, leaves that line the way a human opponent
 * would: it draws its move from the network's own distribution over the line's move and every other
 * move a player of its rating plays at least {@link #MIN_PROBABILITY} of the time, with the line's
 * move counted {@link #BOOK_WEIGHT} times. Rarer moves never come up, so a deviation is always a
 * move such a player commonly plays there.
 *
 * <p>Both constants are measured over the trainer's 20 lines, see MAIA_PROVENANCE.md ("Leaving a
 * trainer line"): with them a line is played to its end in about half of the games at rating 1500.
 */
public final class MaiaLineDeviation {

    /** Another move than the line's needs at least this probability to be played. */
    public static final double MIN_PROBABILITY = 0.10;

    /** How many times its own probability the line's move counts in the draw. */
    public static final double BOOK_WEIGHT = 3.0;

    private MaiaLineDeviation() {}

    /**
     * Index of the move to play.
     *
     * @param logits the network's scores of the legal moves
     * @param bookIndex index of the line's move among them; a negative index (the line's move is
     *     not legal here) gives the highest-scoring move
     */
    public static int choose(float[] logits, int bookIndex, Random random) {
        if (bookIndex < 0) {
            return argMax(logits);
        }
        double[] weights = weights(logits, bookIndex);
        double sum = 0;
        for (double weight : weights) {
            sum += weight;
        }
        double pick = random.nextDouble() * sum;
        double acc = 0;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] > 0) {
                acc += weights[i];
                if (pick < acc) {
                    return i;
                }
            }
        }
        return bookIndex;
    }

    /** The probability that {@link #choose} stays with the line's move. */
    public static double bookProbability(float[] logits, int bookIndex) {
        double[] weights = weights(logits, bookIndex);
        double sum = 0;
        for (double weight : weights) {
            sum += weight;
        }
        return sum == 0 ? 1.0 : weights[bookIndex] / sum;
    }

    private static double[] weights(float[] logits, int bookIndex) {
        double[] probabilities = softmax(logits);
        double[] weights = new double[logits.length];
        for (int i = 0; i < weights.length; i++) {
            if (i == bookIndex) {
                weights[i] = probabilities[i] * BOOK_WEIGHT;
            } else if (probabilities[i] >= MIN_PROBABILITY) {
                weights[i] = probabilities[i];
            }
        }
        return weights;
    }

    private static double[] softmax(float[] logits) {
        double max = Double.NEGATIVE_INFINITY;
        for (float logit : logits) {
            max = Math.max(max, logit);
        }
        double[] out = new double[logits.length];
        double sum = 0;
        for (int i = 0; i < out.length; i++) {
            out[i] = Math.exp(logits[i] - max);
            sum += out[i];
        }
        for (int i = 0; i < out.length; i++) {
            out[i] /= sum;
        }
        return out;
    }

    private static int argMax(float[] logits) {
        int best = 0;
        for (int i = 1; i < logits.length; i++) {
            if (logits[i] > logits[best]) {
                best = i;
            }
        }
        return best;
    }
}
