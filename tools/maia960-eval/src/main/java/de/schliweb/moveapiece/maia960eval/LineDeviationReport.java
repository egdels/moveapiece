/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import de.schliweb.moveapiece.engine.MaiaEvalAccess;
import de.schliweb.moveapiece.engine.MaiaLineDeviation;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * How often Maia, as the book side of the opening trainer's lines, plays a line to its end and how
 * often it leaves it (REPORT.md, "Study: Maia leaving a trainer line"). Nothing is played or drawn:
 * for every line, both colours and several ratings the probabilities come straight from the
 * network's policy.
 *
 * <ul>
 *   <li>free: Maia draws every book move from its own distribution;
 *   <li>how the app's rule fares with other values of its two constants, and Maia's own probability
 *       of every move of every line, from which the single moves quoted in REPORT.md are taken;
 *   <li>top: Maia plays its highest-scoring move (1 if that is the line's move throughout);
 *   <li>app: the app's rule - the line's defining moves are played, after them {@link
 *       MaiaLineDeviation}.
 * </ul>
 *
 * <pre>
 *   java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
 *       de.schliweb.moveapiece.maia960eval.LineDeviationReport \
 *       desktop/src/main/resources/de/schliweb/moveapiece/desktop/maia/maia3-5m.onnx
 * </pre>
 */
public final class LineDeviationReport {

    private static final int[] RATINGS = {800, 1100, 1500, 1900, 2400};
    private static final int DETAIL_RATING = 1500;

    /** Other values of the two constants of {@link MaiaLineDeviation}, for comparison. */
    private static final double[] WEIGHTS = {1, 2, 3, 4};

    private static final double[] BARS = {0.10, 0.15};

    /** What {@link #followed} finds out about one line at one rating. */
    private static final class Line {
        /** Line played to its end, per book side (0 = White): free draw, top move, app's rule. */
        final double[][] followed = {{1, 1, 1}, {1, 1, 1}};

        /** The same under other constants, per book side, weight and bar. */
        final double[][][] grid = new double[2][WEIGHTS.length][BARS.length];

        /** Whether Maia's top move leaves the line within the book side's first two moves. */
        final boolean[] topLeavesEarly = new boolean[2];

        /** Maia's own probability of each move of the line. */
        final List<Double> bookProbability = new ArrayList<>();

        Line() {
            for (double[][] side : grid) {
                for (double[] weight : side) {
                    java.util.Arrays.fill(weight, 1);
                }
            }
        }
    }

    private LineDeviationReport() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: LineDeviationReport <maia3-5m.onnx>");
            System.exit(2);
        }
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        StringBuilder detail = new StringBuilder();
        StringBuilder moves = new StringBuilder();
        double[][] grid = new double[WEIGHTS.length][BARS.length];
        System.out.println(
                "| Rating | Free draw | Top move stays | Top move leaves in its first two moves"
                        + " | App: mean | App: lowest | App: highest |");
        System.out.println("|---|---|---|---|---|---|---|");
        try (OrtSession session =
                environment.createSession(
                        Files.readAllBytes(Path.of(args[0])), new OrtSession.SessionOptions())) {
            for (int rating : RATINGS) {
                double free = 0;
                double top = 0;
                double app = 0;
                double lowest = 1;
                double highest = 0;
                int cases = 0;
                int early = 0;
                for (OpeningLine line : OpeningRepository.ALL) {
                    Line result = followed(environment, session, line, rating);
                    double[][] followed = result.followed;
                    for (int bookSide = 0; bookSide < 2; bookSide++) {
                        early += result.topLeavesEarly[bookSide] ? 1 : 0;
                        if (rating == DETAIL_RATING) {
                            for (int w = 0; w < WEIGHTS.length; w++) {
                                for (int b = 0; b < BARS.length; b++) {
                                    grid[w][b] += result.grid[bookSide][w][b];
                                }
                            }
                        }
                        free += followed[bookSide][0];
                        top += followed[bookSide][1];
                        app += followed[bookSide][2];
                        lowest = Math.min(lowest, followed[bookSide][2]);
                        highest = Math.max(highest, followed[bookSide][2]);
                        cases++;
                    }
                    if (rating == DETAIL_RATING) {
                        detail.append(
                                String.format(
                                        Locale.ROOT,
                                        "| %s | %d | %.0f %% | %.0f %% |%n",
                                        line.id(),
                                        line.definingPlies(),
                                        100 * followed[0][2],
                                        100 * followed[1][2]));
                        moves.append("| ").append(line.id()).append(" |");
                        for (int ply = 0; ply < line.uciMoves().size(); ply++) {
                            moves.append(
                                    String.format(
                                            Locale.ROOT,
                                            " %s %.0f %%",
                                            line.uciMoves().get(ply),
                                            100 * result.bookProbability.get(ply)));
                        }
                        moves.append(" |\n");
                    }
                }
                System.out.printf(
                        Locale.ROOT,
                        "| %d | %.1f %% | %.0f of %d | %d of %d | %.0f %% | %.0f %% | %.0f %% |%n",
                        rating,
                        100 * free / cases,
                        top,
                        cases,
                        early,
                        cases,
                        100 * app / cases,
                        100 * lowest,
                        100 * highest);
            }
        }
        System.out.println();
        System.out.println("Line played to its end under the app's rule, rating " + DETAIL_RATING);
        System.out.println();
        System.out.println("| Line | Defining plies | Maia has White | Maia has Black |");
        System.out.println("|---|---|---|---|");
        System.out.print(detail);
        System.out.println();
        System.out.println(
                "Line played to its end, mean over the cases at rating "
                        + DETAIL_RATING
                        + ", for other values of the two constants");
        System.out.println();
        System.out.println("| Weight of the line's move | Bar 10 % | Bar 15 % |");
        System.out.println("|---|---|---|");
        int cases = 2 * OpeningRepository.ALL.size();
        for (int w = 0; w < WEIGHTS.length; w++) {
            System.out.printf(
                    Locale.ROOT,
                    "| %.0f | %.0f %% | %.0f %% |%n",
                    WEIGHTS[w],
                    100 * grid[w][0] / cases,
                    100 * grid[w][1] / cases);
        }
        System.out.println();
        System.out.println(
                "Maia's own probability of each move of the lines, rating " + DETAIL_RATING);
        System.out.println();
        System.out.println("| Line | Moves |");
        System.out.println("|---|---|");
        System.out.print(moves);
    }

    /**
     * The probability that the line is played to its end, per book side (0 = White) and way of
     * choosing (0 = free, 1 = top, 2 = app).
     */
    private static Line followed(
            OrtEnvironment environment, OrtSession session, OpeningLine line, int rating)
            throws Exception {
        Line result = new Line();
        double[][] followed = result.followed;
        Board board = new Board();
        Deque<int[]> history = new ArrayDeque<>();
        history.addLast(MaiaEvalAccess.placement(board));
        int ply = 0;
        for (String uci : line.uciMoves()) {
            List<Move> legal = board.legalMoves();
            float[] policy = policy(environment, session, new ArrayList<>(history), rating);
            float[] logits = new float[legal.size()];
            int bookAt = -1;
            int topAt = 0;
            for (int i = 0; i < logits.length; i++) {
                logits[i] = MaiaEvalAccess.logitOf(board, legal.get(i), policy);
                if (legal.get(i).toString().equals(uci)) {
                    bookAt = i;
                }
                if (logits[i] > logits[topAt]) {
                    topAt = i;
                }
            }
            if (bookAt < 0) {
                throw new IllegalStateException(line.id() + ": " + uci + " is not legal");
            }
            double[] side = followed[ply % 2];
            double own = probability(logits, bookAt);
            result.bookProbability.add(own);
            side[0] *= own;
            side[1] *= topAt == bookAt ? 1 : 0;
            // Plies 0 to 3 are each side's first two moves.
            result.topLeavesEarly[ply % 2] |= topAt != bookAt && ply < 4;
            if (ply >= line.definingPlies()) {
                side[2] *= MaiaLineDeviation.bookProbability(logits, bookAt);
                for (int w = 0; w < WEIGHTS.length; w++) {
                    for (int b = 0; b < BARS.length; b++) {
                        double others = 0;
                        for (int i = 0; i < logits.length; i++) {
                            double p = probability(logits, i);
                            if (i != bookAt && p >= BARS[b]) {
                                others += p;
                            }
                        }
                        result.grid[ply % 2][w][b] *=
                                WEIGHTS[w] * own / (WEIGHTS[w] * own + others);
                    }
                }
            }
            board.doMove(legal.get(bookAt), true);
            if (history.size() == MaiaEvalAccess.HISTORY_STEPS) {
                history.removeFirst();
            }
            history.addLast(MaiaEvalAccess.placement(board));
            ply++;
        }
        return result;
    }

    private static double probability(float[] logits, int index) {
        double max = Double.NEGATIVE_INFINITY;
        for (float logit : logits) {
            max = Math.max(max, logit);
        }
        double sum = 0;
        for (float logit : logits) {
            sum += Math.exp(logit - max);
        }
        return Math.exp(logits[index] - max) / sum;
    }

    private static float[] policy(
            OrtEnvironment environment, OrtSession session, List<int[]> history, int rating)
            throws Exception {
        float[] tokens = MaiaEvalAccess.encode(history);
        long[] shape = {1, MaiaEvalAccess.SQUARES, MaiaEvalAccess.TOKEN_SIZE};
        try (OnnxTensor input =
                        OnnxTensor.createTensor(environment, FloatBuffer.wrap(tokens), shape);
                OnnxTensor self = OnnxTensor.createTensor(environment, new float[] {rating});
                OnnxTensor opponent = OnnxTensor.createTensor(environment, new float[] {rating})) {
            Map<String, OnnxTensor> inputs = new HashMap<>();
            inputs.put("tokens", input);
            inputs.put("self_elo", self);
            inputs.put("oppo_elo", opponent);
            try (OrtSession.Result result = session.run(inputs)) {
                return ((float[][]) result.get("policy").orElseThrow().getValue())[0];
            }
        }
    }
}
