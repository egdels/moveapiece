/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Checks every line of the opening trainer (OPENINGS_PROVENANCE.md): which named opening of
 * lichess-org/chess-openings it is - the longest listed line it starts with - and what Stockfish
 * thinks of each of its moves. Prints the table of that file.
 *
 * <ul>
 *   <li>name, ECO code and how many of the line's plies the listed opening covers;
 *   <li>the largest loss of a single move: the evaluation of the position before it minus the
 *       evaluation after it, from the mover's point of view, at a fixed depth;
 *   <li>the evaluation at the end of the line, from White's point of view.
 * </ul>
 *
 * <pre>
 *   java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
 *       de.schliweb.moveapiece.maia960eval.OpeningLinesCheck \
 *       tools/maia960-eval/data/chess-openings desktop/build/stockfish/&lt;host&gt;/stockfish [depth]
 * </pre>
 */
public final class OpeningLinesCheck {

    private record Named(String eco, String name, int plies) {}

    private final Map<String, Named> byLine = new HashMap<>();
    private final Map<String, Integer> evalCache = new HashMap<>();
    private final Process engine;
    private final BufferedWriter toEngine;
    private final BufferedReader fromEngine;
    private final int depth;

    private OpeningLinesCheck(Path openings, String enginePath, int depth) throws IOException {
        this.depth = depth;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(openings, "*.tsv")) {
            for (Path file : files) {
                List<String> rows = Files.readAllLines(file);
                for (String row : rows.subList(1, rows.size())) {
                    String[] f = row.split("\t");
                    MoveList moves = new MoveList();
                    moves.loadFromSan(f[2]);
                    List<String> uci = new ArrayList<>();
                    for (Move move : moves) {
                        uci.add(move.toString());
                    }
                    byLine.put(String.join(" ", uci), new Named(f[0], f[1], uci.size()));
                }
            }
        }
        // Started in its own directory, where it finds its network files.
        File executable = new File(enginePath).getAbsoluteFile();
        ProcessBuilder builder = new ProcessBuilder(executable.getPath());
        builder.directory(executable.getParentFile());
        builder.redirectErrorStream(true);
        engine = builder.start();
        toEngine =
                new BufferedWriter(
                        new OutputStreamWriter(engine.getOutputStream(), StandardCharsets.UTF_8));
        fromEngine =
                new BufferedReader(
                        new InputStreamReader(engine.getInputStream(), StandardCharsets.UTF_8));
        send("uci");
        await("uciok");
        send("setoption name Threads value 4");
        send("setoption name Hash value 256");
        send("isready");
        await("readyok");
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: OpeningLinesCheck <chess-openings dir> <stockfish> [depth]");
            System.exit(2);
        }
        int depth = args.length > 2 ? Integer.parseInt(args[2]) : 20;
        OpeningLinesCheck check = new OpeningLinesCheck(Path.of(args[0]), args[1], depth);
        try {
            check.run();
        } finally {
            check.send("quit");
        }
    }

    private void run() throws IOException {
        System.out.println(
                "| Line | Trainee | Plies | Named opening (chess-openings) | ECO | Named plies"
                        + " | Largest loss of a move | End, for White |");
        System.out.println("|---|---|---|---|---|---|---|---|");
        Set<String> printed = new LinkedHashSet<>();
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side trainee : new Side[] {Side.WHITE, Side.BLACK}) {
                for (OpeningLine line : OpeningVariations.of(opening, trainee)) {
                    // The main line is the same for both colours.
                    String who =
                            line.isVariation() ? trainee.name().toLowerCase(Locale.ROOT) : "both";
                    if (printed.add(line.id())) {
                        System.out.println(row(line, who));
                    }
                }
            }
        }
    }

    private String row(OpeningLine line, String trainee) throws IOException {
        List<String> moves = line.uciMoves();
        Named named = new Named("", OpeningNames.UNNAMED, 0);
        for (int n = moves.size(); n > 0; n--) {
            Named found = byLine.get(String.join(" ", moves.subList(0, n)));
            if (found != null) {
                named = found;
                break;
            }
        }
        // Evaluations for the side to move before each ply, in centipawns.
        int worst = 0;
        String worstMove = "";
        for (int ply = 0; ply < moves.size(); ply++) {
            int before = eval(moves.subList(0, ply));
            int after = -eval(moves.subList(0, ply + 1));
            if (before - after > worst) {
                worst = before - after;
                worstMove = (ply / 2 + 1) + (ply % 2 == 0 ? ". " : "... ") + moves.get(ply);
            }
        }
        int end = eval(moves) * (moves.size() % 2 == 0 ? 1 : -1);
        return String.format(
                Locale.ROOT,
                "| %s | %s | %d | %s | %s | %d | %.2f%s | %+.2f |",
                line.id(),
                trainee,
                moves.size(),
                named.name(),
                named.eco(),
                named.plies(),
                worst / 100.0,
                worstMove.isEmpty() ? "" : " (" + worstMove + ")",
                end / 100.0);
    }

    /** The evaluation after {@code moves}, in centipawns for the side to move. */
    private int eval(List<String> moves) throws IOException {
        String key = String.join(" ", moves);
        Integer cached = evalCache.get(key);
        if (cached != null) {
            return cached;
        }
        send("position startpos" + (moves.isEmpty() ? "" : " moves " + key));
        send("go depth " + depth);
        int score = 0;
        String line;
        while ((line = fromEngine.readLine()) != null) {
            if (line.startsWith("bestmove")) {
                break;
            }
            int at = line.indexOf(" score ");
            if (at >= 0 && !line.contains("bound")) {
                String[] f = line.substring(at + 7).split(" ");
                int value = Integer.parseInt(f[1]);
                score = f[0].equals("mate") ? (value > 0 ? 10_000 : -10_000) : value;
            }
        }
        evalCache.put(key, score);
        return score;
    }

    private void send(String command) throws IOException {
        toEngine.write(command);
        toEngine.newLine();
        toEngine.flush();
    }

    private void await(String token) throws IOException {
        String line;
        while ((line = fromEngine.readLine()) != null) {
            if (line.startsWith(token)) {
                return;
            }
        }
        throw new IOException("Stockfish closed before " + token);
    }
}
