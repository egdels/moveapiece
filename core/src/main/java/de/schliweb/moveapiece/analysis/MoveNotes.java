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

        /** "+0.4", "-1.2"; "#3" for White mating in three, "-#3" for Black. */
        public String text() {
            if (mate) {
                boolean given = value == 0 || value == Integer.MIN_VALUE;
                return (value < 0 ? "-#" : "#") + (given ? "" : String.valueOf(Math.abs(value)));
            }
            return String.format(Locale.ROOT, "%+.1f", value / 100.0);
        }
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
     * Returns whether what the history shows for it changed.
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
}
