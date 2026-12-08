/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.analysis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class MoveNotesTest {

    private static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static MoveNotes.Score cp(int value) {
        return new MoveNotes.Score(false, value);
    }

    @Test
    public void scoresReadAsTheEvaluationLineDoes() {
        assertEquals("+0.4", cp(40).text());
        assertEquals("-1.2", cp(-123).text());
        assertEquals("#3", new MoveNotes.Score(true, 3).text());
        assertEquals("-#2", new MoveNotes.Score(true, -2).text());
    }

    @Test
    public void aScoreThatRoundsToZeroHasNoSign() {
        assertEquals("0.0", cp(-4).text());
        assertEquals("0.0", cp(0).text());
        assertEquals("0.0", cp(3).text());
        assertEquals("-0.1", cp(-6).text());
        assertEquals("0,0", MoveNotes.withoutSignOfZero("-0,0"));
        assertEquals("-10.0", MoveNotes.withoutSignOfZero("-10.0"));
    }

    @Test
    public void anEngineScoreIsTurnedToWhitesSide_withMatesAsMoves() {
        assertEquals("+1.2", MoveNotes.whiteScore(120, true).text());
        assertEquals("-1.2", MoveNotes.whiteScore(120, false).text());
        assertEquals("#3", MoveNotes.whiteScore(MoveQuality.mateToCp(3), true).text());
        assertEquals("-#3", MoveNotes.whiteScore(MoveQuality.mateToCp(3), false).text());
        assertEquals("#2", MoveNotes.whiteScore(MoveQuality.mateToCp(-2), false).text());
        assertEquals("#", MoveNotes.whiteScore(MoveQuality.mateToCp(0), true).text());
        assertEquals("-#", MoveNotes.whiteScore(MoveQuality.mateToCp(0), false).text());
    }

    @Test
    public void aRowShowsTheScoreOfItsLastPositionThatHasOne() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5 g1f3");
        notes.recordLive(2, cp(30));
        notes.recordLive(3, cp(50));

        assertEquals("+0.3", notes.rowText(1, 2));
        assertEquals("+0.5", notes.rowText(3, 0));
        assertEquals("", notes.rowText(5, 6));
    }

    @Test
    public void recordLive_saysWhetherTheShownTextChanged() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5");

        assertTrue(notes.recordLive(2, cp(30)));
        assertFalse(notes.recordLive(2, cp(32)));
        assertTrue(notes.recordLive(2, cp(45)));
    }

    @Test
    public void leafingThroughTheGameKeepsEverything_anotherMoveDropsWhatFollowed() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5 g1f3 b8c6");
        notes.recordLive(2, cp(30));
        notes.recordLive(4, cp(40));

        notes.follow(START, "e2e4 e7e5 g1f3 b8c6");
        assertEquals("+0.4", notes.rowText(3, 4));

        notes.follow(START, "e2e4 e7e5 f1c4");
        assertEquals("+0.3", notes.rowText(1, 2));
        assertEquals("", notes.rowText(3, 4));
    }

    @Test
    public void aGameFromAnotherStartPositionKeepsNothing() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5");
        notes.recordLive(2, cp(30));

        notes.follow("8/8/8/8/8/5k2/8/5K1R w - - 0 1", "e2e4 e7e5");

        assertFalse(notes.hasScores());
    }

    @Test
    public void analysis_turnsTheScoresToWhitesSideAndMarksTheGradedMoves() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5 d1h5");
        // From each position's side to move: start, after e4 (Black), after e5 (White), after Qh5.
        List<Integer> evals = List.of(30, -40, 30, 20);
        PostGameReport report =
                PostGameReport.of(
                        List.of("e2e4", "e7e5", "d1h5"), evals, List.of("e4", "e5", "Qh5"), 0);

        notes.setAnalysis(0, evals, report.flaggedMoves());

        assertEquals("+0.4", notes.rowText(1, 0));
        assertEquals("+0.3", notes.rowText(1, 2));
        assertEquals("-0.2", notes.rowText(3, 0));
        assertEquals("", notes.symbol(1));
        assertEquals("?!", notes.symbol(3));
        assertEquals(MoveQuality.INACCURACY, notes.grade(3));
        assertNull(notes.grade(2));
    }

    @Test
    public void analysis_ofAGameBlackOpens_countsTheSidesFromThere() {
        MoveNotes notes = new MoveNotes();
        notes.follow("fen", "e7e5");
        // The start position has Black to move, the one after the move White.
        notes.setAnalysis(1, List.of(-50, 60), List.of());

        assertEquals("+0.5", notes.scoreAfter(0).text());
        assertEquals("+0.6", notes.scoreAfter(1).text());
    }

    @Test
    public void analysis_showsMatesAsMates() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "f2f3 e7e5 g2g4 d8h4");
        // After g4 Black mates in one; the last position is mate, White to move and mated.
        notes.setAnalysis(
                0, List.of(0, 0, 0, MoveQuality.mateToCp(1), -MoveQuality.mateToCp(0)), List.of());

        assertEquals("-#1", notes.scoreAfter(3).text());
        assertEquals("-#", notes.scoreAfter(4).text());
    }

    @Test
    public void switchingTheEvaluationOffKeepsWhatTheAnalysisFound() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5");
        notes.recordLive(2, cp(30));
        notes.setAnalysis(0, List.of(20, -20), List.of());

        notes.forgetLive();

        assertEquals("+0.2", notes.rowText(1, 0));
        assertEquals("+0.2", notes.rowText(1, 2));
        assertTrue(notes.hasScores());
    }

    private static MoveNotes analysedNotes() {
        MoveNotes notes = new MoveNotes();
        notes.follow(START, "e2e4 e7e5 f2f3");
        notes.recordLive(3, cp(-90));
        List<Integer> evals = List.of(20, -20, 30, 150);
        PostGameReport report =
                PostGameReport.of(List.of("e2e4", "e7e5", "f2f3"), evals, List.of(), 0);
        notes.setAnalysis(0, evals, report.flaggedMoves());
        return notes;
    }

    @Test
    public void aCopyBringsTheAnalysisBackAfterAPracticeDroppedIt() {
        MoveNotes notes = analysedNotes();
        MoveNotes saved = notes.copy();

        notes.follow("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1", "e2e3"); // a practised position
        assertNull(notes.grade(3));
        assertFalse(notes.hasScores());

        notes.restore(saved);
        notes.follow(START, "e2e4 e7e5 f2f3");
        assertEquals(MoveQuality.MISTAKE, notes.grade(3));
        assertEquals("-1.5", notes.rowText(3, 0));
    }

    @Test
    public void encodeAndDecode_keepEverything() {
        MoveNotes notes = analysedNotes();
        notes.recordLive(5, new MoveNotes.Score(true, -2));

        MoveNotes read = MoveNotes.decode(notes.encode());

        assertEquals(notes.encode(), read.encode());
        assertEquals(MoveQuality.MISTAKE, read.grade(3));
        assertEquals("-#2", read.scoreAfter(5).text());
        assertFalse(MoveNotes.decode("garbage\n\nX 1 2").hasScores());
        assertFalse(MoveNotes.decode(null).hasScores());
    }

    @Test
    public void aLaterLiveEvaluation_doesNotReplaceTheAnalysisScore() {
        MoveNotes notes = analysedNotes();

        notes.recordLive(3, cp(-300));

        assertEquals("-1.5", notes.scoreAfter(3).text());
    }

    @Test
    public void verdict_isTheFinishedPositionsScore() {
        de.schliweb.moveapiece.logic.ChessGame game = new de.schliweb.moveapiece.logic.ChessGame();
        assertNull(MoveNotes.verdict(game));
        for (String move : List.of("f2f3", "e7e5", "g2g4", "d8h4")) {
            game.applyUciMove(move);
        }
        assertEquals("-#", MoveNotes.verdict(game).text()); // Black has mated

        game.loadFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"); // stalemate
        assertEquals("0.0", MoveNotes.verdict(game).text());
    }
}
