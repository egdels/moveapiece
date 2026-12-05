/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.puzzle.PuzzleDifficulty;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import org.junit.Test;

/**
 * The persisted "last game setup" must survive whatever an older build (or a hand-edited prefs
 * file) left behind: every field falls back to something the app can start rather than throwing.
 */
public class GameSetupTest {

    @Test
    public void fromKeys_roundTripsEveryOpponent() {
        for (Opponent opponent : Opponent.values()) {
            OpeningLine line = OpeningRepository.ALL.get(2);
            GameSetup original =
                    opponent == Opponent.TRAINER
                            ? GameSetup.training(line, Side.BLACK, false)
                            : GameSetup.of(opponent, Side.BLACK);
            GameSetup restored =
                    GameSetup.fromKeys(
                            original.opponent().key(),
                            original.side().name(),
                            original.openingId(),
                            original.hintsEnabled());
            assertEquals(original, restored);
        }
    }

    @Test
    public void chess960_notForTheTrainer() {
        for (Opponent opponent : Opponent.values()) {
            OpeningLine line = opponent == Opponent.TRAINER ? OpeningRepository.ALL.get(0) : null;
            GameSetup setup = new GameSetup(opponent, Side.WHITE, line, true, true);
            assertEquals(opponent.name(), GameSetup.supportsChess960(opponent), setup.chess960());
        }
    }

    @Test
    public void fromKeys_restoresChess960() {
        GameSetup restored = GameSetup.fromKeys("stockfish", "BLACK", null, true, true);
        assertEquals(new GameSetup(Opponent.STOCKFISH, Side.BLACK, null, true, true), restored);
        assertTrue(GameSetup.fromKeys("maia", "WHITE", null, true, true).chess960());
        assertFalse(GameSetup.fromKeys("trainer", "WHITE", null, true, true).chess960());
        assertFalse(GameSetup.fromKeys("puzzle", "WHITE", null, true, true).chess960());
        assertFalse(GameSetup.fromKeys("stockfish", "WHITE", null, true).chess960());
    }

    @Test
    public void puzzles_restoreWithSideAndWithoutOpening() {
        GameSetup puzzles = GameSetup.puzzles(Side.BLACK, PuzzleDifficulty.NORMAL);
        assertSame(Opponent.PUZZLE, puzzles.opponent());
        assertNull(puzzles.opening());
        assertFalse(puzzles.chess960());
        assertEquals(puzzles, GameSetup.fromKeys("puzzle", "BLACK", null, true));
        // An opening drilled before is kept for the next trainer drill.
        assertEquals(
                "ruy_lopez", GameSetup.fromKeys("puzzle", "BLACK", "ruy_lopez", true).openingId());
    }

    @Test
    public void puzzleDifficulty_roundTripsAndDefaultsToNormal() {
        GameSetup harder = GameSetup.puzzles(Side.WHITE, PuzzleDifficulty.HARDER);
        assertEquals(
                harder,
                GameSetup.fromKeys(
                        "puzzle", "WHITE", null, true, false, PuzzleDifficulty.HARDER.key()));
        assertSame(
                PuzzleDifficulty.NORMAL,
                GameSetup.fromKeys("puzzle", "WHITE", null, true, false, "nonsense")
                        .puzzleDifficulty());
        assertSame(PuzzleDifficulty.NORMAL, GameSetup.DEFAULT.puzzleDifficulty());
        // Kept for other opponents too, so the dialog remembers it.
        assertSame(
                PuzzleDifficulty.EASIER,
                GameSetup.fromKeys("stockfish", "WHITE", null, true, false, "easier")
                        .puzzleDifficulty());
        assertSame(
                PuzzleDifficulty.EASIER,
                GameSetup.fromKeys("trainer", "WHITE", "ruy_lopez", true, false, "easier")
                        .puzzleDifficulty());
    }

    @Test
    public void fromKeys_nothingPersistedYet_isTheDefault() {
        assertEquals(GameSetup.DEFAULT, GameSetup.fromKeys(null, null, null, false));
        // Move hints start off, so that drills count towards the progress.
        assertFalse(GameSetup.DEFAULT.hintsEnabled());
    }

    @Test
    public void fromKeys_unknownOpponentAndSide_fallBackToStockfishAsWhite() {
        GameSetup setup = GameSetup.fromKeys("gnuchess", "PINK", null, false);
        assertSame(Opponent.STOCKFISH, setup.opponent());
        assertSame(Side.WHITE, setup.side());
        assertNull(setup.opening());
        assertFalse(setup.hintsEnabled());
    }

    @Test
    public void fromKeys_trainerWithRemovedOpening_drillsFirstLineInstead() {
        GameSetup setup = GameSetup.fromKeys("trainer", "WHITE", "no-such-line", true);
        assertSame(Opponent.TRAINER, setup.opponent());
        assertSame(OpeningRepository.ALL.get(0), setup.opening());
        assertTrue(setup.hintsEnabled());
    }

    @Test
    public void fromKeys_trainerWithoutOpeningId_drillsFirstLineInstead() {
        GameSetup setup = GameSetup.fromKeys("trainer", "BLACK", null, true);
        assertSame(OpeningRepository.ALL.get(0), setup.opening());
        assertSame(Side.BLACK, setup.side());
    }

    @Test
    public void nonTrainerSetup_keepsTheOpeningForTheNextDrill() {
        OpeningLine opening = OpeningRepository.ALL.get(1);
        GameSetup setup = new GameSetup(Opponent.MAIA, Side.WHITE, opening, true);
        assertSame(opening, setup.opening());

        GameSetup trainer = GameSetup.training(opening, Side.BLACK, false);
        GameSetup stockfish = GameSetup.of(Opponent.STOCKFISH, Side.WHITE);
        assertNull(stockfish.opening());
        assertSame(opening, stockfish.keepingOpeningOf(trainer).opening());
        assertSame(opening, stockfish.keepingOpeningOf(trainer).keepingOpeningOf(null).opening());
        assertSame(Opponent.STOCKFISH, stockfish.keepingOpeningOf(trainer).opponent());
    }

    @Test(expected = NullPointerException.class)
    public void trainerSetup_requiresAnOpening() {
        new GameSetup(Opponent.TRAINER, Side.WHITE, null, true);
    }

    @Test
    public void opponentFromKey_unknown_isStockfish() {
        assertSame(Opponent.STOCKFISH, Opponent.fromKey(null));
        assertSame(Opponent.STOCKFISH, Opponent.fromKey("whatever"));
        assertSame(Opponent.MAIA, Opponent.fromKey("maia"));
    }

    @Test
    public void opponentDeviates_isKeptForEveryOpponentAndOffByDefault() {
        assertFalse(GameSetup.DEFAULT.opponentDeviates());
        assertFalse(GameSetup.fromKeys("trainer", "WHITE", "ruy_lopez", true).opponentDeviates());
        GameSetup trainer =
                GameSetup.fromKeys("trainer", "BLACK", "ruy_lopez", true, false, null, true);
        assertTrue(trainer.opponentDeviates());
        assertEquals("ruy_lopez", trainer.openingId());
        // Like the hint choice, it survives a game against another opponent in between.
        assertTrue(
                GameSetup.fromKeys("stockfish", "WHITE", null, true, false, null, true)
                        .opponentDeviates());
        assertFalse(trainer.withOpponentDeviates(false).opponentDeviates());
        assertEquals(trainer, trainer.withOpponentDeviates(false).withOpponentDeviates(true));
    }

    @Test
    public void trainerSetup_namesTheOpeningEvenIfGivenOneOfItsVariations() {
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine evans = OpeningRepository.byId("italian:evans");
        GameSetup setup = GameSetup.training(evans, Side.BLACK, true);
        assertTrue(setup.opening() == italian);
        assertEquals("italian", setup.openingId());
        // A variation's id that was persisted all the same still finds the opening.
        assertTrue(
                GameSetup.fromKeys("trainer", "BLACK", "italian:evans", true).opening() == italian);
    }

    @Test
    public void variations_areOffByDefaultAndKeptLikeTheOtherTrainerChoices() {
        assertFalse(GameSetup.DEFAULT.variations());
        assertFalse(GameSetup.fromKeys("trainer", "WHITE", "italian", true).variations());
        GameSetup trainer =
                GameSetup.fromKeys("trainer", "WHITE", "italian", true).withVariations(true);
        assertTrue(trainer.variations());
        assertEquals("italian", trainer.openingId());
        // Neither choice disturbs the other.
        assertTrue(trainer.withOpponentDeviates(true).variations());
        assertTrue(trainer.withOpponentDeviates(true).withVariations(false).opponentDeviates());
        assertTrue(GameSetup.of(Opponent.STOCKFISH, Side.BLACK).withVariations(true).variations());
    }
}
