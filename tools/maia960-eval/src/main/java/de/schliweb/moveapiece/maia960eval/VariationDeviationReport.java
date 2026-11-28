/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import de.schliweb.moveapiece.engine.MaiaEvalAccess;
import de.schliweb.moveapiece.engine.MaiaLineDeviation;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maia as the book side of the opening trainer's variations (REPORT.md, "Study: Maia and the
 * trainer's variations"), computed from the policy alone like {@link LineDeviationReport}. Two ways
 * of combining "Play variations" with "Opponent may leave the line":
 *
 * <ul>
 *   <li>as the app does it for a trainee to whom all lines of the opening are equally new: the
 *       trainer picks one of them, each equally likely (the app picks a line that is not solid yet
 *       three times as often as a solid one); the book side plays the line's defining moves - for a
 *       variation up to the move that sets it apart, for a main line the opening's - and asks Maia
 *       from then on ({@link MaiaLineDeviation}). Any other move leaves the line;
 *   <li>as a tree: Maia is asked from the opening's defining moves on, wherever the lines of the
 *       opening still offer a move - every such move counted {@link MaiaLineDeviation#BOOK_WEIGHT}
 *       times, every other move needing {@link MaiaLineDeviation#MIN_PROBABILITY}. A move of
 *       another line goes on in that line; only a move of no line leaves.
 * </ul>
 *
 * <pre>
 *   java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
 *       de.schliweb.moveapiece.maia960eval.VariationDeviationReport \
 *       desktop/src/main/resources/de/schliweb/moveapiece/desktop/maia/maia3-5m.onnx
 * </pre>
 */
public final class VariationDeviationReport {

    private static final int[] RATINGS = {800, 1100, 1500, 1900, 2400};
    private static final int DETAIL_RATING = 1500;
    private static final Side[] SIDES = {Side.WHITE, Side.BLACK};

    private final OrtEnvironment environment = OrtEnvironment.getEnvironment();
    private final OrtSession session;

    /** Maia's probabilities of the legal moves, by rating and moves played. */
    private final Map<String, Map<String, Double>> policyCache = new HashMap<>();

    private VariationDeviationReport(Path model) throws Exception {
        session =
                environment.createSession(
                        Files.readAllBytes(model), new OrtSession.SessionOptions());
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("usage: VariationDeviationReport <maia3-5m.onnx>");
            System.exit(2);
        }
        new VariationDeviationReport(Path.of(args[0])).run();
    }

    private void run() throws Exception {
        System.out.println(
                "| Rating | App: a line completed, mean | lowest | highest"
                        + " | Tree: some line completed, mean | lowest | highest"
                        + " | Tree: most frequent line's share of the completed |");
        System.out.println("|---|---|---|---|---|---|---|---|");
        StringBuilder perOpening = new StringBuilder();
        StringBuilder branches = new StringBuilder();
        for (int rating : RATINGS) {
            double app = 0;
            double appLow = 1;
            double appHigh = 0;
            double tree = 0;
            double treeLow = 1;
            double treeHigh = 0;
            double share = 0;
            int cases = 0;
            for (OpeningLine opening : OpeningRepository.ALL) {
                for (Side trainee : SIDES) {
                    List<OpeningLine> all = OpeningVariations.of(opening, trainee);
                    // Per opening and colour, like the tree: each of its lines equally likely.
                    double appCase = 0;
                    for (OpeningLine line : all) {
                        appCase += appCompleted(line, trainee, rating) / all.size();
                    }
                    app += appCase;
                    appLow = Math.min(appLow, appCase);
                    appHigh = Math.max(appHigh, appCase);
                    Map<String, Double> reached = new LinkedHashMap<>();
                    for (OpeningLine line : all) {
                        reached.put(line.id(), 0.0);
                    }
                    walk(opening, all, trainee, rating, 0, 1.0, reached, branches);
                    double some = 0;
                    double most = 0;
                    for (double p : reached.values()) {
                        some += p;
                        most = Math.max(most, p);
                    }
                    tree += some;
                    treeLow = Math.min(treeLow, some);
                    treeHigh = Math.max(treeHigh, some);
                    share += some == 0 ? 1 : most / some;
                    cases++;
                    if (rating == DETAIL_RATING) {
                        StringBuilder shares = new StringBuilder();
                        for (Map.Entry<String, Double> e : reached.entrySet()) {
                            String key = e.getKey();
                            shares.append(shares.length() == 0 ? "" : ", ")
                                    .append(key.contains(":") ? key.split(":")[1] : "main")
                                    .append(
                                            String.format(
                                                    Locale.ROOT, " %.0f %%", 100 * e.getValue()));
                        }
                        perOpening.append(
                                String.format(
                                        Locale.ROOT,
                                        "| %s | %s | %.0f %% | %.0f %% | %s |%n",
                                        opening.id(),
                                        trainee.name().toLowerCase(Locale.ROOT),
                                        100 * appCase,
                                        100 * some,
                                        shares));
                    }
                }
            }
            System.out.printf(
                    Locale.ROOT,
                    "| %d | %.0f %% | %.0f %% | %.0f %% | %.0f %% | %.0f %% | %.0f %% | %.0f %% |%n",
                    rating,
                    100 * app / cases,
                    100 * appLow,
                    100 * appHigh,
                    100 * tree / cases,
                    100 * treeLow,
                    100 * treeHigh,
                    100 * share / cases);
        }
        System.out.println();
        System.out.println("Per opening and trained colour, rating " + DETAIL_RATING);
        System.out.println();
        System.out.println(
                "| Opening | Trainee | App: a line completed | Tree: a line completed"
                        + " | Tree: which line |");
        System.out.println("|---|---|---|---|---|");
        System.out.print(perOpening);
        System.out.println();
        System.out.println(
                "Where the lines part, rating "
                        + DETAIL_RATING
                        + ": Maia's own probability of each line's move");
        System.out.println();
        System.out.println("| Opening | Trainee | After | Moves of the lines | All other moves |");
        System.out.println("|---|---|---|---|---|");
        System.out.print(branches);
    }

    /** The app's way: the probability that {@code line}, once picked, is played to its end. */
    private double appCompleted(OpeningLine line, Side trainee, int rating) throws Exception {
        double completed = 1;
        List<String> moves = line.uciMoves();
        for (int ply = line.definingPlies(); ply < moves.size(); ply++) {
            boolean bookToMove = (ply % 2 == 0) != (trainee == Side.WHITE);
            if (!bookToMove) {
                continue;
            }
            Map<String, Double> policy = policy(moves.subList(0, ply), rating);
            double book = MaiaLineDeviation.BOOK_WEIGHT * policy.get(moves.get(ply));
            double other = 0;
            for (Map.Entry<String, Double> e : policy.entrySet()) {
                if (!e.getKey().equals(moves.get(ply))
                        && e.getValue() >= MaiaLineDeviation.MIN_PROBABILITY) {
                    other += e.getValue();
                }
            }
            completed *= book / (book + other);
        }
        return completed;
    }

    /**
     * The tree's way, from {@code ply} on with the {@code lines} still possible: adds to {@code
     * reached} the probability of each line being played to its end.
     */
    private void walk(
            OpeningLine opening,
            List<OpeningLine> lines,
            Side trainee,
            int rating,
            int ply,
            double probability,
            Map<String, Double> reached,
            StringBuilder branches)
            throws Exception {
        if (lines.size() == 1 && lines.get(0).uciMoves().size() == ply) {
            reached.merge(lines.get(0).id(), probability, Double::sum);
            return;
        }
        // The moves the lines offer here, with the lines that play each.
        Map<String, List<OpeningLine>> byMove = new LinkedHashMap<>();
        for (OpeningLine line : lines) {
            byMove.computeIfAbsent(line.uciMoves().get(ply), m -> new ArrayList<>()).add(line);
        }
        List<String> played = lines.get(0).uciMoves().subList(0, ply);
        boolean bookToMove = (ply % 2 == 0) != (trainee == Side.WHITE);
        if (!bookToMove || ply < opening.definingPlies()) {
            if (byMove.size() != 1) {
                throw new IllegalStateException(opening.id() + " parts at ply " + ply);
            }
            walk(opening, lines, trainee, rating, ply + 1, probability, reached, branches);
            return;
        }
        Map<String, Double> policy = policy(played, rating);
        double total = 0;
        double others = 0;
        for (Map.Entry<String, Double> e : policy.entrySet()) {
            if (byMove.containsKey(e.getKey())) {
                total += MaiaLineDeviation.BOOK_WEIGHT * e.getValue();
            } else {
                others += e.getValue();
                if (e.getValue() >= MaiaLineDeviation.MIN_PROBABILITY) {
                    total += e.getValue();
                }
            }
        }
        if (byMove.size() > 1 && rating == DETAIL_RATING) {
            StringBuilder moves = new StringBuilder();
            for (String move : byMove.keySet()) {
                moves.append(moves.length() == 0 ? "" : ", ")
                        .append(move)
                        .append(String.format(Locale.ROOT, " %.0f %%", 100 * policy.get(move)));
            }
            branches.append(
                    String.format(
                            Locale.ROOT,
                            "| %s | %s | %s | %s | %.0f %% |%n",
                            opening.id(),
                            trainee.name().toLowerCase(Locale.ROOT),
                            String.join(" ", played),
                            moves,
                            100 * others));
        }
        for (Map.Entry<String, List<OpeningLine>> e : byMove.entrySet()) {
            double share = MaiaLineDeviation.BOOK_WEIGHT * policy.get(e.getKey()) / total;
            walk(
                    opening,
                    e.getValue(),
                    trainee,
                    rating,
                    ply + 1,
                    probability * share,
                    reached,
                    branches);
        }
    }

    /** Maia's probability of every legal move after {@code moves}, by the app's own scoring. */
    private Map<String, Double> policy(List<String> moves, int rating) throws Exception {
        String key = rating + " " + String.join(" ", moves);
        Map<String, Double> cached = policyCache.get(key);
        if (cached != null) {
            return cached;
        }
        Board board = new Board();
        Deque<int[]> history = new ArrayDeque<>();
        history.addLast(MaiaEvalAccess.placement(board));
        for (String uci : moves) {
            board.doMove(new Move(uci, board.getSideToMove()), true);
            if (history.size() == MaiaEvalAccess.HISTORY_STEPS) {
                history.removeFirst();
            }
            history.addLast(MaiaEvalAccess.placement(board));
        }
        float[] tokens = MaiaEvalAccess.encode(new ArrayList<>(history));
        long[] shape = {1, MaiaEvalAccess.SQUARES, MaiaEvalAccess.TOKEN_SIZE};
        float[] raw;
        try (OnnxTensor input =
                        OnnxTensor.createTensor(environment, FloatBuffer.wrap(tokens), shape);
                OnnxTensor self = OnnxTensor.createTensor(environment, new float[] {rating});
                OnnxTensor opponent = OnnxTensor.createTensor(environment, new float[] {rating})) {
            Map<String, OnnxTensor> inputs = new HashMap<>();
            inputs.put("tokens", input);
            inputs.put("self_elo", self);
            inputs.put("oppo_elo", opponent);
            try (OrtSession.Result result = session.run(inputs)) {
                raw = ((float[][]) result.get("policy").orElseThrow().getValue())[0];
            }
        }
        List<Move> legal = board.legalMoves();
        double[] logits = new double[legal.size()];
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < logits.length; i++) {
            logits[i] = MaiaEvalAccess.logitOf(board, legal.get(i), raw);
            max = Math.max(max, logits[i]);
        }
        double sum = 0;
        for (int i = 0; i < logits.length; i++) {
            logits[i] = Math.exp(logits[i] - max);
            sum += logits[i];
        }
        Map<String, Double> policy = new LinkedHashMap<>();
        for (int i = 0; i < logits.length; i++) {
            policy.put(legal.get(i).toString(), logits[i] / sum);
        }
        policyCache.put(key, policy);
        return policy;
    }
}
