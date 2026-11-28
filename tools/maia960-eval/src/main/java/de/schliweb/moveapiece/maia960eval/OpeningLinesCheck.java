/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.maia960eval;

import com.github.bhlangonijr.chesslib.Board;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks every line of the opening trainer (OPENINGS_PROVENANCE.md): what two collections of
 * opening names call it and what Stockfish thinks of each of its moves. Prints the table of that
 * file.
 *
 * <ul>
 *   <li>the name in lichess-org/chess-openings and in Scid's scid.eco: that of the last named
 *       position the line has passed through at the move that sets it apart from the other lines of
 *       its opening, and - after an arrow, if it differs - at its end. Positions are compared, not
 *       move orders, so a line reached by transposition is found too;
 *   <li>the largest loss of a single move: the evaluation of the position before it minus the
 *       evaluation after it, from the mover's point of view, at a fixed depth;
 *   <li>the evaluation at the end of the line, from White's point of view.
 * </ul>
 *
 * <pre>
 *   java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
 *       de.schliweb.moveapiece.maia960eval.OpeningLinesCheck \
 *       tools/maia960-eval/data/chess-openings desktop/build/stockfish/&lt;host&gt;/stockfish \
 *       [depth] [scid.eco]
 * </pre>
 */
public final class OpeningLinesCheck {

    private record Named(String eco, String name) {}

    private static final Named UNNAMED = new Named("", OpeningNames.UNNAMED);

    /** Named positions of chess-openings and of scid.eco, by {@link #positionKey}. */
    private final Map<String, Named> lichess = new HashMap<>();

    private final Map<String, Named> scid = new HashMap<>();
    private final Map<String, Integer> evalCache = new HashMap<>();

    /** For the summary under the table: "loss in centipawns | move | line", and the ends. */
    private final List<String[]> losses = new ArrayList<>();

    private final List<String[]> ends = new ArrayList<>();
    private int variations;
    private int namedByLichess;
    private int namedByScid;
    private final Process engine;
    private final BufferedWriter toEngine;
    private final BufferedReader fromEngine;
    private final int depth;

    private OpeningLinesCheck(Path openings, String enginePath, int depth, Path scidEco)
            throws IOException {
        this.depth = depth;
        // In a fixed order, and the first name of a position kept: the same run on another
        // machine gives the same names.
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> listed = Files.newDirectoryStream(openings, "*.tsv")) {
            listed.forEach(files::add);
        }
        Collections.sort(files);
        for (Path file : files) {
            List<String> rows = Files.readAllLines(file);
            for (String row : rows.subList(1, rows.size())) {
                String[] f = row.split("\t");
                lichess.putIfAbsent(positionAfter(f[2]), new Named(f[0], f[1]));
            }
        }
        if (scidEco != null) {
            // Entries of the form: B01d "Scandinavian: Schiller Defence" 1.e4 d5 ... *
            String text =
                    Files.readString(scidEco, StandardCharsets.ISO_8859_1)
                            .replaceAll("(?m)^#.*$", "");
            Matcher entry =
                    Pattern.compile("([A-E]\\d\\d[a-z]?\\d?)\\s+\"([^\"]+)\"\\s+([^*]*)\\*")
                            .matcher(text);
            while (entry.find()) {
                String san = entry.group(3).replaceAll("(\\d+)\\.", "$1. ").replaceAll("\\s+", " ");
                scid.putIfAbsent(
                        positionAfter(san.trim()), new Named(entry.group(1), entry.group(2)));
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
        // One thread: a search on several is not repeatable, and the numbers are to be.
        send("setoption name Threads value 1");
        send("setoption name Hash value 256");
        send("isready");
        await("readyok");
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println(
                    "usage: OpeningLinesCheck <chess-openings dir> <stockfish> [depth] [scid.eco]");
            System.exit(2);
        }
        int depth = args.length > 2 ? Integer.parseInt(args[2]) : 20;
        Path scidEco = args.length > 3 ? Path.of(args[3]) : null;
        OpeningLinesCheck check = new OpeningLinesCheck(Path.of(args[0]), args[1], depth, scidEco);
        try {
            check.run();
        } finally {
            check.send("quit");
        }
    }

    private void run() throws IOException {
        System.out.println(
                "| Line | Trainee | Plies | chess-openings | ECO | Scid"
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
                        System.out.println(row(line, who, trainee));
                    }
                }
            }
        }
        // What the prose of OPENINGS_PROVENANCE.md says about the table, so that it is copied
        // from here and not worked out by hand.
        System.out.println();
        losses.sort((a, b) -> Integer.compare(Integer.parseInt(b[0]), Integer.parseInt(a[0])));
        System.out.println("Largest losses of a single move (pawns, move, line):");
        Set<String> moves = new LinkedHashSet<>();
        for (String[] loss : losses) {
            // A move shared by several lines counts once, under the first line that has it.
            if (moves.add(loss[1]) && moves.size() <= 6) {
                System.out.printf(
                        Locale.ROOT,
                        "- %.2f %s (%s)%n",
                        Integer.parseInt(loss[0]) / 100.0,
                        loss[1],
                        loss[2]);
            }
        }
        ends.sort((a, b) -> Integer.compare(Integer.parseInt(a[0]), Integer.parseInt(b[0])));
        System.out.println("Ends of the lines for White, lowest two and highest two:");
        for (int i : new int[] {0, 1, ends.size() - 2, ends.size() - 1}) {
            System.out.printf(
                    Locale.ROOT,
                    "- %+.2f %s%n",
                    Integer.parseInt(ends.get(i)[0]) / 100.0,
                    ends.get(i)[1]);
        }
        System.out.printf(
                Locale.ROOT,
                "Variations with a named position at or after their own move: chess-openings %d"
                        + " of %d, Scid %d of %d%n",
                namedByLichess,
                variations,
                namedByScid,
                variations);
    }

    private String row(OpeningLine line, String trainee, Side side) throws IOException {
        List<String> moves = line.uciMoves();
        // The name at the move that sets the line apart, and the last one the line reaches.
        int reveal = OpeningVariations.revealPly(line, side);
        Named[] byLichess = {UNNAMED, UNNAMED};
        Named[] byScid = {UNNAMED, UNNAMED};
        Board board = new Board();
        boolean lichessFromOwnMove = false;
        boolean scidFromOwnMove = false;
        for (int ply = 1; ply <= moves.size(); ply++) {
            board.doMove(new Move(moves.get(ply - 1), board.getSideToMove()));
            String key = positionKey(board);
            byLichess[1] = lichess.getOrDefault(key, byLichess[1]);
            byScid[1] = scid.getOrDefault(key, byScid[1]);
            if (ply <= reveal) {
                byLichess[0] = byLichess[1];
                byScid[0] = byScid[1];
            }
            if (ply >= reveal) {
                lichessFromOwnMove |= lichess.containsKey(key);
                scidFromOwnMove |= scid.containsKey(key);
            }
        }
        if (line.isVariation()) {
            variations++;
            namedByLichess += lichessFromOwnMove ? 1 : 0;
            namedByScid += scidFromOwnMove ? 1 : 0;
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
        losses.add(new String[] {String.valueOf(worst), worstMove, line.id()});
        ends.add(new String[] {String.valueOf(end), line.id()});
        return String.format(
                Locale.ROOT,
                "| %s | %s | %d | %s | %s | %s | %.2f%s | %+.2f |",
                line.id(),
                trainee,
                moves.size(),
                names(byLichess, reveal),
                byLichess[1].eco(),
                scid.isEmpty() ? "" : names(byScid, reveal),
                worst / 100.0,
                worstMove.isEmpty() ? "" : " (" + worstMove + ")",
                end / 100.0);
    }

    /** "At the defining move → at the end", or the one name if both are the same. */
    private static String names(Named[] named, int reveal) {
        if (reveal == 0 || named[0].name().equals(named[1].name())) {
            return named[1].name();
        }
        return named[0].name() + " → " + named[1].name();
    }

    /** The position after a line given in SAN, as {@link #positionKey}. */
    private static String positionAfter(String san) {
        Board board = new Board();
        if (!san.isEmpty()) {
            MoveList moves = new MoveList();
            moves.loadFromSan(san);
            for (Move move : moves) {
                board.doMove(move);
            }
        }
        return positionKey(board);
    }

    /** Pieces, side to move and castling rights: what makes two positions the same opening. */
    private static String positionKey(Board board) {
        String[] fen = board.getFen().split(" ");
        return fen[0] + " " + fen[1] + " " + fen[2];
    }

    /** The evaluation after {@code moves}, in centipawns for the side to move. */
    private int eval(List<String> moves) throws IOException {
        String key = String.join(" ", moves);
        Integer cached = evalCache.get(key);
        if (cached != null) {
            return cached;
        }
        // A cleared hash table for every position: with one thread the result then depends on
        // the position alone, not on what was searched before it or on which lines exist.
        send("ucinewgame");
        send("isready");
        await("readyok");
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
