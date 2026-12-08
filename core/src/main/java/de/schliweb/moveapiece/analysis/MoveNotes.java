/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the move history shows beside the moves of a game: the engine's score of the positions it
 * has looked at - during the game, while the evaluation is switched on, or all of them after an
 * analysis - and the grades an analysis gave to moves ("?!", "?", "??").
 *
 * <p>Everything is kept by the number of moves that lead to a position, and belongs to one line of
 * moves: {@link #follow} drops what the game no longer goes through.
 */
public final class MoveNotes {

    /**
     * A score from White's point of view: centipawns, or with {@code mate} the number of moves to a
     * mate, positive when White mates; 0 and {@code Integer.MIN_VALUE} for a position in which
     * White or Black has given mate.
     */
    public record Score(boolean mate, int value) {

        /**
         * "+0.4", "-1.2"; "#3" for White mating in three, "-#3" for Black. A score that rounds to
         * zero has no sign: "0.0", never "-0.0".
         */
        public String text() {
            if (mate) {
                boolean given = value == 0 || value == Integer.MIN_VALUE;
                return (value < 0 ? "-#" : "#") + (given ? "" : String.valueOf(Math.abs(value)));
            }
            return withoutSignOfZero(String.format(Locale.ROOT, "%+.1f", value / 100.0));
        }
    }

    /**
     * The score of a finished game's final position from the game's own verdict, as the history
     * shows it after its last move: "#" or "-#" for a mate given, "0.0" for any draw; null while
     * the game goes on. No search is made of a position that is over, so this stands in for one.
     */
    public static Score verdict(de.schliweb.moveapiece.logic.ChessGame game) {
        if (game.isCheckmate()) {
            // The side to move is mated.
            return new Score(
                    true,
                    game.sideToMove() == com.github.bhlangonijr.chesslib.Side.WHITE
                            ? Integer.MIN_VALUE
                            : 0);
        }
        if (game.isStalemate() || game.isDraw()) {
            return new Score(false, 0);
        }
        return null;
    }

    /**
     * {@code pawns}, a number of pawns written with one decimal and maybe a sign, without the sign
     * when it rounds to zero: "-0.0", "+0,0" become "0.0", "0,0".
     */
    public static String withoutSignOfZero(String pawns) {
        if (pawns.length() == 4
                && (pawns.charAt(0) == '-' || pawns.charAt(0) == '+')
                && pawns.charAt(1) == '0'
                && pawns.charAt(3) == '0') {
            return pawns.substring(1);
        }
        return pawns;
    }

    private String startFen = "";
    private List<String> line = List.of();
    private final Map<Integer, Score> live = new HashMap<>();
    private final Map<Integer, Score> analysed = new HashMap<>();
    private final Map<Integer, MoveQuality> grades = new HashMap<>();

    /**
     * Tells the notes which line the game goes through now: its start position and all its moves in
     * UCI, those taken back but still known included. Notes on positions the line no longer reaches
     * are dropped; a game from another start position keeps none.
     */
    public void follow(String startFen, String fullUciLine) {
        String trimmed = fullUciLine.trim();
        List<String> moves = trimmed.isEmpty() ? List.of() : Arrays.asList(trimmed.split("\\s+"));
        if (!this.startFen.equals(startFen)) {
            live.clear();
            analysed.clear();
            grades.clear();
        } else {
            int shared = 0;
            while (shared < line.size()
                    && shared < moves.size()
                    && line.get(shared).equals(moves.get(shared))) {
                shared++;
            }
            if (shared < line.size()) {
                int kept = shared;
                live.keySet().removeIf(moveCount -> moveCount > kept);
                analysed.keySet().removeIf(moveCount -> moveCount > kept);
                grades.keySet().removeIf(ply -> ply > kept);
            }
        }
        this.startFen = startFen;
        this.line = List.copyOf(moves);
    }

    /**
     * The engine's score of the position after {@code moveCount} moves, found during the game.
     * Returns whether what the history shows for it changed. A score from an analysis of the
     * position stays what is shown: a later live search does not replace it (see {@link
     * #scoreAfter}).
     */
    public boolean recordLive(int moveCount, Score score) {
        Score before = scoreAfter(moveCount);
        live.put(moveCount, score);
        Score after = scoreAfter(moveCount);
        return before == null || !before.text().equals(after.text());
    }

    /** The evaluation was switched off: the scores found during the game go. */
    public void forgetLive() {
        live.clear();
    }

    /**
     * Takes over the result of an analysis of the game's first moves.
     *
     * @param startPly as for {@link PostGameReport#of}: odd when Black made the first move
     * @param evals the score of each position, from its own side to move, starting with the one
     *     before the first move (mates as {@link MoveQuality#mateToCp})
     * @param flagged the moves the analysis graded
     */
    public void setAnalysis(
            int startPly, List<Integer> evals, List<PostGameReport.FlaggedMove> flagged) {
        analysed.clear();
        grades.clear();
        for (int moveCount = 0; moveCount < evals.size(); moveCount++) {
            int cp = evals.get(moveCount);
            int white = (startPly + moveCount) % 2 == 0 ? cp : -cp;
            analysed.put(moveCount, fromCp(white));
        }
        for (PostGameReport.FlaggedMove move : flagged) {
            grades.put(move.ply() - startPly + 1, move.quality());
        }
    }

    /**
     * An engine score of the side to move ({@code cp}, mates as {@link MoveQuality#mateToCp}) from
     * White's side, as the evaluation and the move history show it: a mate as the number of moves
     * to it, so {@link Score#text} writes "#3" or "-#3".
     */
    public static Score whiteScore(int cp, boolean whiteToMove) {
        return fromCp(whiteToMove ? cp : -cp);
    }

    private static Score fromCp(int whiteCp) {
        int magnitude = Math.abs(whiteCp);
        if (magnitude < MATE_FROM) {
            return new Score(false, whiteCp);
        }
        int moves = (100000 - magnitude) / 100;
        if (moves == 0) {
            // The position is mate: no number of moves, only the side that gave it.
            return whiteCp > 0 ? WHITE_HAS_MATED : BLACK_HAS_MATED;
        }
        return new Score(true, whiteCp > 0 ? moves : -moves);
    }

    private static final Score WHITE_HAS_MATED = new Score(true, 0);
    private static final Score BLACK_HAS_MATED = new Score(true, Integer.MIN_VALUE);

    /** Above every score of a position that is not a forced mate ({@link MoveQuality#mateToCp}). */
    private static final int MATE_FROM = 90000;

    /** The score of the position after {@code moveCount} moves; null if none is known. */
    public Score scoreAfter(int moveCount) {
        Score score = analysed.get(moveCount);
        return score != null ? score : live.get(moveCount);
    }

    /**
     * What stands beside a row of the history: the score of the last position of the row that has
     * one - after Black's move, or after White's - or "" if neither has. A ply of 0 is a move the
     * row does not have.
     */
    public String rowText(int whitePly, int blackPly) {
        Score score = blackPly > 0 ? scoreAfter(blackPly) : null;
        if (score == null && whitePly > 0) {
            score = scoreAfter(whitePly);
        }
        return score == null ? "" : score.text();
    }

    /** The grade of the move with this 1-based position in the game; null if it has none. */
    public MoveQuality grade(int ply) {
        return grades.get(ply);
    }

    /** "?!", "?" or "??" for a graded move, "" otherwise. */
    public String symbol(int ply) {
        MoveQuality quality = grades.get(ply);
        if (quality == null) {
            return "";
        }
        return switch (quality) {
            case INACCURACY -> "?!";
            case MISTAKE -> "?";
            case BLUNDER -> "??";
        };
    }

    /** Whether there is any score to show. */
    public boolean hasScores() {
        return !live.isEmpty() || !analysed.isEmpty();
    }

    /**
     * An independent copy of these notes, to put back with {@link #restore} - e.g. kept while the
     * board shows the positions of a mistake practice, whose {@link #follow} would drop them.
     */
    public MoveNotes copy() {
        MoveNotes copy = new MoveNotes();
        copy.restore(this);
        return copy;
    }

    /** Replaces everything in these notes with what {@code saved} holds. */
    public void restore(MoveNotes saved) {
        if (saved == this) {
            return;
        }
        startFen = saved.startFen;
        line = saved.line;
        live.clear();
        live.putAll(saved.live);
        analysed.clear();
        analysed.putAll(saved.analysed);
        grades.clear();
        grades.putAll(saved.grades);
    }

    /**
     * The notes as plain text, to keep across a restart of the app; {@link #decode} reads it back.
     */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        sb.append(startFen).append('\n').append(String.join(" ", line)).append('\n');
        appendScores(sb, 'L', live);
        appendScores(sb, 'A', analysed);
        for (Map.Entry<Integer, MoveQuality> grade : grades.entrySet()) {
            sb.append('G')
                    .append(' ')
                    .append(grade.getKey())
                    .append(' ')
                    .append(grade.getValue().name())
                    .append('\n');
        }
        return sb.toString();
    }

    private static void appendScores(StringBuilder sb, char kind, Map<Integer, Score> scores) {
        for (Map.Entry<Integer, Score> score : scores.entrySet()) {
            sb.append(kind)
                    .append(' ')
                    .append(score.getKey())
                    .append(' ')
                    .append(score.getValue().mate() ? 'M' : 'C')
                    .append(' ')
                    .append(score.getValue().value())
                    .append('\n');
        }
    }

    /**
     * Reads what {@link #encode} wrote; empty notes for text it cannot read (a damaged or older
     * form), never an exception.
     */
    public static MoveNotes decode(String text) {
        MoveNotes notes = new MoveNotes();
        if (text == null) {
            return notes;
        }
        try {
            String[] rows = text.split("\n", -1);
            if (rows.length < 2) {
                return notes;
            }
            MoveNotes read = new MoveNotes();
            read.startFen = rows[0];
            String moves = rows[1].trim();
            read.line = moves.isEmpty() ? List.of() : List.of(moves.split("\\s+"));
            for (int i = 2; i < rows.length; i++) {
                if (rows[i].isEmpty()) {
                    continue;
                }
                String[] f = rows[i].split(" ");
                int key = Integer.parseInt(f[1]);
                switch (f[0]) {
                    case "L" ->
                            read.live.put(key, new Score("M".equals(f[2]), Integer.parseInt(f[3])));
                    case "A" ->
                            read.analysed.put(
                                    key, new Score("M".equals(f[2]), Integer.parseInt(f[3])));
                    case "G" -> read.grades.put(key, MoveQuality.valueOf(f[2]));
                    default -> throw new IllegalArgumentException(rows[i]);
                }
            }
            return read;
        } catch (RuntimeException unreadable) {
            return notes;
        }
    }
}
