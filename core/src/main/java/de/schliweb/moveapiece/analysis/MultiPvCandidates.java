/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import de.schliweb.moveapiece.engine.UciInfoParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The best lines of a MultiPV search, collected from its "info" stream. Stockfish prints its lines
 * rank by rank for each depth it finished; stopped in mid-iteration, it prints lines of two depths
 * side by side, the ranks no longer in order of their scores. So the lines are kept as rounds: a
 * round is the lines of one depth from rank 1 on, each rank once, with exact scores, and only a
 * whole round is handed out - the latest one that is as long as the rounds before it - or, while
 * there is none, the latest line of each rank.
 */
public final class MultiPvCandidates {

    private final String[] moveByRank;
    private final int[] cpByRank;

    /** The round handed out, or null while there is none. */
    private String[] roundMoves;

    private int[] roundCps;
    private int roundSize;

    /** The round being read: its depth, its lines so far, and whether it still fits together. */
    private final String[] pendingMoves;

    private final int[] pendingCps;
    private int pendingDepth;
    private int pendingSize;
    private boolean pendingBroken = true;

    public MultiPvCandidates(int lines) {
        this.moveByRank = new String[lines];
        this.cpByRank = new int[lines];
        this.pendingMoves = new String[lines];
        this.pendingCps = new int[lines];
    }

    /** Forgets every line, before a new search. */
    public void clear() {
        Arrays.fill(moveByRank, null);
        roundMoves = null;
        roundCps = null;
        roundSize = 0;
        pendingSize = 0;
        pendingBroken = true;
    }

    /**
     * Records one "info" line's move and score; a line without a rank is the only line, rank 1.
     * Lines without a move or score, or beyond {@link #lines()}, are skipped.
     */
    public void capture(String infoLine) {
        int multiPv = UciInfoParser.parseMultiPv(infoLine).orElse(1);
        if (multiPv < 1 || multiPv > moveByRank.length) {
            return;
        }
        Optional<String> pvMove = UciInfoParser.parsePvFirstMove(infoLine);
        if (pvMove.isEmpty()) {
            return;
        }
        OptionalInt mate = UciInfoParser.parseScoreMate(infoLine);
        OptionalInt cp =
                mate.isPresent() ? OptionalInt.empty() : UciInfoParser.parseScoreCp(infoLine);
        if (mate.isEmpty() && cp.isEmpty()) {
            return;
        }
        int rank = multiPv - 1;
        int score = mate.isPresent() ? MoveQuality.mateToCp(mate.getAsInt()) : cp.getAsInt();
        moveByRank[rank] = pvMove.get();
        cpByRank[rank] = score;
        collectRound(infoLine, rank, pvMove.get(), score);
    }

    private void collectRound(String infoLine, int rank, String move, int score) {
        int depth = UciInfoParser.parseDepth(infoLine).orElse(-1);
        boolean exact = !infoLine.contains(" lowerbound") && !infoLine.contains(" upperbound");
        if (rank == 0) {
            // A new round; the one before counts if there was no whole round yet.
            if (roundMoves == null && !pendingBroken && pendingSize > 0) {
                commitPending();
            }
            pendingDepth = depth;
            pendingSize = 0;
            pendingBroken = false;
        }
        if (pendingBroken || rank != pendingSize || depth != pendingDepth || !exact) {
            pendingBroken = true;
            return;
        }
        pendingMoves[rank] = move;
        pendingCps[rank] = score;
        pendingSize++;
        if (pendingSize == moveByRank.length || (roundMoves != null && pendingSize >= roundSize)) {
            commitPending();
        }
    }

    private void commitPending() {
        roundMoves = new String[moveByRank.length];
        roundCps = new int[moveByRank.length];
        System.arraycopy(pendingMoves, 0, roundMoves, 0, pendingSize);
        System.arraycopy(pendingCps, 0, roundCps, 0, pendingSize);
        roundSize = pendingSize;
    }

    /** The number of lines asked for. */
    public int lines() {
        return moveByRank.length;
    }

    /** UCI move of the line with the given 0-based rank, or {@code null} if none was reported. */
    public String move(int rank) {
        return roundMoves == null ? moveByRank[rank] : roundMoves[rank];
    }

    /** Score of that line in centipawns, from the mover's perspective. */
    public int cp(int rank) {
        return roundMoves == null ? cpByRank[rank] : roundCps[rank];
    }

    /** The lines handed out, best first; a rank that was not reported is left out. */
    public List<MoveCandidate> candidates() {
        List<MoveCandidate> candidates = new ArrayList<>();
        for (int rank = 0; rank < moveByRank.length; rank++) {
            String move = move(rank);
            if (move != null) {
                candidates.add(new MoveCandidate(move, cp(rank)));
            }
        }
        return candidates;
    }
}
