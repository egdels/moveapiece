/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.training.TrainingProgress.Status;
import java.util.List;
import org.junit.Test;

/**
 * A line is new until it is drilled, shaky until three drills in a row were clean, and solid from
 * then on - until the next mistake. The persisted form survives a round trip and forgives garbage.
 */
public class TrainingProgressTest {

    private static final OpeningLine ITALIAN = OpeningRepository.byId("italian");
    private static final OpeningLine EVANS = OpeningRepository.byId("italian:evans");

    @Test
    public void line_isSolidAfterThreeCleanRunsInARow() {
        TrainingProgress progress = TrainingProgress.EMPTY;
        assertEquals(Status.NEW, progress.status(ITALIAN, Side.WHITE));

        progress = progress.afterCleanRun(ITALIAN, Side.WHITE);
        assertEquals(Status.SHAKY, progress.status(ITALIAN, Side.WHITE));
        assertEquals(1, progress.cleanRuns(ITALIAN, Side.WHITE));
        progress = progress.afterCleanRun(ITALIAN, Side.WHITE);
        assertEquals(Status.SHAKY, progress.status(ITALIAN, Side.WHITE));
        progress = progress.afterCleanRun(ITALIAN, Side.WHITE);
        assertEquals(Status.SOLID, progress.status(ITALIAN, Side.WHITE));

        // More clean runs change nothing.
        assertEquals(progress, progress.afterCleanRun(ITALIAN, Side.WHITE));
        assertEquals(TrainingProgress.RUNS_TO_SIT, progress.cleanRuns(ITALIAN, Side.WHITE));
    }

    @Test
    public void mistake_startsTheCountAgain() {
        TrainingProgress solid =
                TrainingProgress.EMPTY
                        .afterCleanRun(ITALIAN, Side.WHITE)
                        .afterCleanRun(ITALIAN, Side.WHITE)
                        .afterCleanRun(ITALIAN, Side.WHITE);

        TrainingProgress after = solid.afterMistake(ITALIAN, Side.WHITE);

        assertEquals(Status.SHAKY, after.status(ITALIAN, Side.WHITE));
        assertEquals(0, after.cleanRuns(ITALIAN, Side.WHITE));
        // A mistake in a line never drilled makes it shaky too.
        assertEquals(
                Status.SHAKY,
                TrainingProgress.EMPTY.afterMistake(EVANS, Side.BLACK).status(EVANS, Side.BLACK));
    }

    @Test
    public void practiceWithHints_makesANewLineShakyAndChangesNothingElse() {
        TrainingProgress practised = TrainingProgress.EMPTY.afterPractice(ITALIAN, Side.WHITE);
        assertEquals(Status.SHAKY, practised.status(ITALIAN, Side.WHITE));

        TrainingProgress twoRuns =
                TrainingProgress.EMPTY
                        .afterCleanRun(ITALIAN, Side.WHITE)
                        .afterCleanRun(ITALIAN, Side.WHITE);
        assertSame(twoRuns, twoRuns.afterPractice(ITALIAN, Side.WHITE));
    }

    @Test
    public void colours_areKeptApart() {
        TrainingProgress progress = TrainingProgress.EMPTY.afterCleanRun(ITALIAN, Side.WHITE);
        assertEquals(Status.SHAKY, progress.status(ITALIAN, Side.WHITE));
        assertEquals(Status.NEW, progress.status(ITALIAN, Side.BLACK));
    }

    @Test
    public void summary_withVariations_countsTheOpeningsLinesForOneColour() {
        // With White: the main line, the Two Knights and the line with 5...d6.
        TrainingProgress.Summary untouched =
                TrainingProgress.EMPTY.summary(ITALIAN, Side.WHITE, true);
        assertEquals(new TrainingProgress.Summary(0, 0, 3), untouched);
        assertEquals(Status.NEW, untouched.status());

        TrainingProgress progress = TrainingProgress.EMPTY;
        for (int i = 0; i < 3; i++) {
            progress = progress.afterCleanRun(ITALIAN, Side.WHITE);
        }
        progress =
                progress.afterPractice(OpeningRepository.byId("italian:two_knights"), Side.WHITE);
        TrainingProgress.Summary some = progress.summary(ITALIAN, Side.WHITE, true);
        assertEquals(new TrainingProgress.Summary(1, 2, 3), some);
        assertEquals(Status.SHAKY, some.status());
        assertTrue(some.isPartlySolid());
        // Drilled but nothing solid, nothing drilled, everything solid: the status says it all.
        assertFalse(new TrainingProgress.Summary(0, 2, 3).isPartlySolid());
        assertFalse(untouched.isPartlySolid());
        assertFalse(new TrainingProgress.Summary(3, 3, 3).isPartlySolid());
        // Black's lines are others; the main line is drilled with either colour, but counted
        // per colour.
        assertEquals(Status.NEW, progress.summary(ITALIAN, Side.BLACK, true).status());

        for (OpeningLine line : OpeningVariations.of(ITALIAN, Side.WHITE)) {
            for (int i = 0; i < 3; i++) {
                progress = progress.afterCleanRun(line, Side.WHITE);
            }
        }
        assertEquals(Status.SOLID, progress.summary(ITALIAN, Side.WHITE, true).status());
    }

    @Test
    public void summary_withoutVariations_isTheMainLineAlone() {
        TrainingProgress progress = TrainingProgress.EMPTY;
        for (int i = 0; i < 3; i++) {
            progress = progress.afterCleanRun(ITALIAN, Side.WHITE);
        }
        assertEquals(
                new TrainingProgress.Summary(1, 1, 1),
                progress.summary(ITALIAN, Side.WHITE, false));
        assertEquals(Status.SOLID, progress.summary(ITALIAN, Side.WHITE, false).status());
    }

    @Test
    public void openingDrilledTheOtherWay_isNotNew() {
        // The Najdorf's main line is not one of its variations with White.
        OpeningLine najdorf = OpeningRepository.byId("sicilian_najdorf");
        TrainingProgress mainLineSolid = TrainingProgress.EMPTY;
        for (int i = 0; i < 3; i++) {
            mainLineSolid = mainLineSolid.afterCleanRun(najdorf, Side.WHITE);
        }
        TrainingProgress.Summary withVariations = mainLineSolid.summary(najdorf, Side.WHITE, true);
        assertEquals(Status.SHAKY, withVariations.status());
        assertEquals(0, withVariations.solid());
        assertFalse(withVariations.isPartlySolid());
        // The other colour, and an opening never drilled, stay new.
        assertEquals(Status.NEW, mainLineSolid.summary(najdorf, Side.BLACK, true).status());
        assertEquals(Status.NEW, mainLineSolid.summary(ITALIAN, Side.WHITE, true).status());

        OpeningLine variation = OpeningVariations.of(najdorf, Side.WHITE).get(0);
        TrainingProgress variationTried =
                TrainingProgress.EMPTY.afterPractice(variation, Side.WHITE);
        assertEquals(Status.SHAKY, variationTried.summary(najdorf, Side.WHITE, false).status());
    }

    @Test
    public void everyOpening_canBecomeSolidWhicheverWayItIsDrilled() {
        // The Najdorf's main line is drilled without variations only; its variations continue
        // it. Neither way of drilling waits for lines the other one has.
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (Side side : new Side[] {Side.WHITE, Side.BLACK}) {
                for (boolean variations : new boolean[] {false, true}) {
                    TrainingProgress progress = TrainingProgress.EMPTY;
                    List<OpeningLine> drilled =
                            variations ? OpeningVariations.of(opening, side) : List.of(opening);
                    for (OpeningLine line : drilled) {
                        for (int i = 0; i < 3; i++) {
                            progress = progress.afterCleanRun(line, side);
                        }
                    }
                    assertEquals(
                            opening.id() + " " + side + " " + variations,
                            Status.SOLID,
                            progress.summary(opening, side, variations).status());
                }
            }
        }
    }

    @Test
    public void persistedForm_survivesARoundTrip() {
        TrainingProgress progress =
                TrainingProgress.EMPTY
                        .afterCleanRun(ITALIAN, Side.WHITE)
                        .afterCleanRun(ITALIAN, Side.WHITE)
                        .afterMistake(EVANS, Side.BLACK)
                        .afterCleanRun(OpeningRepository.byId("ruy_lopez:berlin"), Side.WHITE);

        assertEquals("italian/w=2 italian:evans/b=0 ruy_lopez:berlin/w=1", progress.toKey());
        assertEquals(progress, TrainingProgress.fromKey(progress.toKey()));
        assertEquals("", TrainingProgress.EMPTY.toKey());
    }

    @Test
    public void persistedForm_forgivesGarbageAndLinesThatNoLongerExist() {
        assertTrue(TrainingProgress.fromKey(null).isEmpty());
        assertTrue(TrainingProgress.fromKey("").isEmpty());
        assertTrue(TrainingProgress.fromKey("nonsense =3 italian/w italian/x=2 /w=1").isEmpty());

        TrainingProgress progress =
                TrainingProgress.fromKey(
                        "no_such_opening/w=3 italian/w=9 italian:gone/b=1 french/b=-4");
        assertEquals("french/b=0 italian/w=3", progress.toKey());
        assertEquals(Status.SOLID, progress.status(ITALIAN, Side.WHITE));
    }
}
