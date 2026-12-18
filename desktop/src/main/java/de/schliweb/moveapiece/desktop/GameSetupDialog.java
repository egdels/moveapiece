/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.endgame.Endgame;
import de.schliweb.moveapiece.endgame.EndgameProgress;
import de.schliweb.moveapiece.logic.GameSetup;
import de.schliweb.moveapiece.logic.Opponent;
import de.schliweb.moveapiece.logic.TimeControl;
import de.schliweb.moveapiece.puzzle.PuzzleDifficulty;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningSearch;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

/**
 * Modal "New Game" picker: opponent (human, Stockfish, Maia, the opening trainer or puzzles), which
 * color the human plays, and - for the opening trainer - which line to drill and whether the
 * trainee's own next move gets a highlighted hint. Mirrors the Android app's single {@code
 * showNewGameDialog} - the one deliberate difference is that neither engine's playing strength is
 * chosen here: both Stockfish's Elo and Maia's rating stay live, always-visible sidebar controls on
 * desktop (see {@link GameController}) rather than a dialog-only, one-time setting, since unlike
 * the Android dialog's SeekBar both can be adjusted mid-game - Maia's by swapping in a different
 * bundled model file (see {@link GameController#startMaiaGame}), not a UCI option on a running
 * instance, but adjustable all the same. A fresh Maia game simply starts at whichever rating was
 * last used (see {@link Settings#getMaiaRating}).
 *
 * <p>Except for the trainer and puzzles it also offers the clock, as in the Android app: "No clock"
 * or one of {@link TimeControl#PRESETS}.
 *
 * <p>Opens pre-filled with {@code initial} - normally the last setup started (see {@link
 * Settings#getLastGameSetup}) - so a regular Maia-as-Black player or someone drilling one line only
 * has to confirm. Nothing is started until the user does.
 */
final class GameSetupDialog {

    /** {@code clock} is the time chosen for a game; null for no clock. */
    record Selection(
            GameSetup setup, OpeningLine selectedLine, TimeControl clock, Endgame endgame) {
        /** A selection that leaves the endgame as it is. */
        Selection(GameSetup setup, OpeningLine selectedLine, TimeControl clock) {
            this(setup, selectedLine, clock, null);
        }

        OpeningLine lineToDrill() {
            return selectedLine == null ? setup.opening() : selectedLine;
        }

        boolean drillsExactLine() {
            return (selectedLine != null && selectedLine.isVariation()) || !setup.variations();
        }
    }

    private GameSetupDialog() {}

    /**
     * Builds the dialog without showing it; the caller runs {@code showAndWait()} so it can keep
     * track of the open dialog (see {@code GameController#showTracked}).
     */
    static Dialog<Selection> create(
            Stage owner,
            GameSetup initial,
            TimeControl initialClock,
            Endgame initialEndgame,
            EndgameProgress endgameProgress) {
        List<OpeningLine> allLines = OpeningRepository.ALL;
        // Searched as in the Opening Library: by the names in the user's language and in English,
        // and by a variation's name, which lists that variation ("berlin").
        Map<String, List<String>> searchNames = OpeningNames.searchNames(allLines);
        Map<String, OpeningLine> openingOf = new HashMap<>();
        for (OpeningLine opening : allLines) {
            for (OpeningLine line : OpeningVariations.library(opening)) {
                openingOf.putIfAbsent(line.id(), opening);
            }
        }

        ToggleGroup opponentGroup = new ToggleGroup();
        RadioButton humanRadio = new RadioButton(Messages.get("mode_human_vs_human"));
        RadioButton stockfishRadio = new RadioButton(Messages.get("mode_human_vs_stockfish"));
        RadioButton maiaRadio = new RadioButton(Messages.get("mode_human_vs_maia"));
        RadioButton trainerRadio = new RadioButton(Messages.get("mode_opening_trainer"));
        RadioButton puzzleRadio = new RadioButton(Messages.get("mode_puzzles"));
        RadioButton endgameRadio = new RadioButton(Messages.get("mode_endgames"));
        humanRadio.setToggleGroup(opponentGroup);
        stockfishRadio.setToggleGroup(opponentGroup);
        maiaRadio.setToggleGroup(opponentGroup);
        trainerRadio.setToggleGroup(opponentGroup);
        puzzleRadio.setToggleGroup(opponentGroup);
        endgameRadio.setToggleGroup(opponentGroup);
        switch (initial.opponent()) {
            case HUMAN -> humanRadio.setSelected(true);
            case STOCKFISH -> stockfishRadio.setSelected(true);
            case MAIA -> maiaRadio.setSelected(true);
            case TRAINER -> trainerRadio.setSelected(true);
            case PUZZLE -> puzzleRadio.setSelected(true);
            case ENDGAME -> endgameRadio.setSelected(true);
        }

        ToggleGroup sideGroup = new ToggleGroup();
        RadioButton whiteRadio = new RadioButton(Messages.get("training_play_white"));
        RadioButton blackRadio = new RadioButton(Messages.get("training_play_black"));
        whiteRadio.setToggleGroup(sideGroup);
        blackRadio.setToggleGroup(sideGroup);
        (initial.side() == Side.BLACK ? blackRadio : whiteRadio).setSelected(true);
        HBox colorBox = new HBox(16, whiteRadio, blackRadio);

        TextField searchField = new TextField();
        searchField.setPromptText(Messages.get("opening_library_search_hint"));
        ObservableList<OpeningLine> items = FXCollections.observableArrayList(allLines);
        ListView<OpeningLine> listView = new ListView<>(items);
        listView.setPlaceholder(new Label(Messages.get("opening_library_empty")));
        listView.setCellFactory(
                lv ->
                        new ListCell<>() {
                            @Override
                            protected void updateItem(OpeningLine item, boolean empty) {
                                super.updateItem(item, empty);
                                setText(
                                        empty || item == null
                                                ? null
                                                : OpeningNames.displayName(item));
                            }
                        });
        // A variation drilled last time is shown by its opening until it is searched for.
        OpeningLine initialOpening =
                initial.opening() == null
                        ? null
                        : openingOf.getOrDefault(initial.opening().id(), initial.opening());
        if (initialOpening != null && items.contains(initialOpening)) {
            listView.getSelectionModel().select(initialOpening);
            listView.scrollTo(initialOpening);
        } else {
            listView.getSelectionModel().selectFirst();
        }
        // Fixed rather than grown to fill the dialog - unlike the old opening-trainer-only dialog
        // this content isn't given an explicit height (see below), so nothing forces the list to
        // be any taller than this on its own.
        listView.setPrefHeight(240);
        Runnable search =
                () -> {
                    Side side = whiteRadio.isSelected() ? Side.WHITE : Side.BLACK;
                    Set<OpeningLine> found = new LinkedHashSet<>();
                    for (OpeningLine line :
                            OpeningSearch.library(
                                    allLines, searchNames::get, searchField.getText())) {
                        // A variation found by its own name is listed as itself and drilled as
                        // such (OpeningSearch gives the opening instead when the opening's name
                        // matches) - if it is one of the side played; one of the other side's
                        // (the Berlin when playing White) leads to its opening, as in the
                        // library, since a drill of it would show nowhere in Progress.
                        OpeningLine opening = openingOf.getOrDefault(line.id(), line);
                        found.add(
                                line.isVariation()
                                                && !OpeningVariations.of(opening, side)
                                                        .contains(line)
                                        ? opening
                                        : line);
                    }
                    OpeningLine before = listView.getSelectionModel().getSelectedItem();
                    items.setAll(found);
                    if (before != null && items.contains(before)) {
                        listView.getSelectionModel().select(before);
                    } else if (!items.isEmpty()) {
                        listView.getSelectionModel().selectFirst();
                    }
                };
        searchField.textProperty().addListener((obs, old, value) -> search.run());
        sideGroup
                .selectedToggleProperty()
                .addListener(
                        (obs, old, value) -> {
                            if (!searchField.getText().isBlank()) {
                                search.run();
                            }
                        });
        VBox openingBox = new VBox(8, searchField, listView);

        // Endgames only: which endgame, ticked once it was done.
        ComboBox<Endgame> endgameChoice = new ComboBox<>();
        endgameChoice.getItems().setAll(Endgame.values());
        endgameChoice.setCellFactory(list -> new EndgameCell(endgameProgress));
        endgameChoice.setButtonCell(new EndgameCell(endgameProgress));
        // The name also for what reads the value itself (a screen reader, a trial).
        endgameChoice.setConverter(
                new StringConverter<>() {
                    @Override
                    public String toString(Endgame endgame) {
                        return endgame == null ? "" : GameController.endgameName(endgame);
                    }

                    @Override
                    public Endgame fromString(String name) {
                        for (Endgame endgame : Endgame.values()) {
                            if (GameController.endgameName(endgame).equals(name)) {
                                return endgame;
                            }
                        }
                        return null;
                    }
                });
        endgameChoice.setMaxWidth(Double.MAX_VALUE);
        endgameChoice.setId("endgameChoice"); // for a trial
        Label endgameLabel = new Label(Messages.get("dialog_endgame_title"));
        endgameLabel.setLabelFor(endgameChoice);
        VBox endgameChoiceBox = new VBox(4, endgameLabel, endgameChoice);
        endgameChoice.getSelectionModel().select(initialEndgame);

        CheckBox hintsBox = new CheckBox(Messages.get("dialog_training_hint_checkbox"));
        hintsBox.setSelected(initial.hintsEnabled());
        // The text says that such drills do not count; it takes two lines (wrapped below).

        // Trainer only: each drill takes one of the opening's variations instead of its main line.
        CheckBox variationsBox = new CheckBox(Messages.get("dialog_training_variations_checkbox"));
        variationsBox.setSelected(initial.variations());

        // Trainer only: the book side may leave the line the way a human opponent would.
        CheckBox deviatesBox = new CheckBox(Messages.get("dialog_training_deviate_checkbox"));
        deviatesBox.setSelected(initial.opponentDeviates());

        CheckBox chess960Box = new CheckBox(Messages.get("dialog_chess960_checkbox"));
        chess960Box.setSelected(initial.chess960());

        // In some languages these run longer than the dialog is wide: wrapped, never cut off. A
        // wrapped label is never squeezed below the height its lines take (by default the window
        // may shrink it to one line, which then ends in "...").
        for (CheckBox box : List.of(hintsBox, variationsBox, deviatesBox, chess960Box)) {
            box.setWrapText(true);
            box.setMinHeight(Region.USE_PREF_SIZE);
        }

        // Puzzles only: aims the puzzles below, at or above the trainee's rating.
        ToggleGroup difficultyGroup = new ToggleGroup();
        RadioButton easierRadio = new RadioButton(Messages.get("puzzle_difficulty_easier"));
        RadioButton normalRadio = new RadioButton(Messages.get("puzzle_difficulty_normal"));
        RadioButton harderRadio = new RadioButton(Messages.get("puzzle_difficulty_harder"));
        easierRadio.setToggleGroup(difficultyGroup);
        normalRadio.setToggleGroup(difficultyGroup);
        harderRadio.setToggleGroup(difficultyGroup);
        switch (initial.puzzleDifficulty()) {
            case EASIER -> easierRadio.setSelected(true);
            case HARDER -> harderRadio.setSelected(true);
            default -> normalRadio.setSelected(true);
        }
        HBox difficultyBox = new HBox(16, easierRadio, normalRadio, harderRadio);

        // Not for the trainer and puzzles: the time for the game, "No clock" first.
        ComboBox<String> clockChoice = new ComboBox<>();
        clockChoice.getItems().add(Messages.get("clock_none"));
        for (TimeControl control : TimeControl.PRESETS) {
            clockChoice.getItems().add(clockName(control));
        }
        clockChoice.getSelectionModel().select(TimeControl.choiceIndex(initialClock));
        Label clockLabel = new Label(Messages.get("dialog_clock_title"));
        clockLabel.setLabelFor(clockChoice);
        HBox clockBox = new HBox(8, clockLabel, clockChoice);
        clockBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox content =
                new VBox(
                        8,
                        humanRadio,
                        stockfishRadio,
                        maiaRadio,
                        trainerRadio,
                        puzzleRadio,
                        endgameRadio,
                        colorBox,
                        chess960Box,
                        clockBox,
                        difficultyBox,
                        endgameChoiceBox,
                        openingBox,
                        hintsBox,
                        variationsBox,
                        deviatesBox);
        // No explicit prefHeight: unlike the old opening-trainer-only dialog, this one's height
        // must vary with which opponent is selected (the search list below is only shown for the
        // trainer) - an explicit height would otherwise reserve that list's space even when hidden.
        content.setPrefWidth(360);

        // A JavaFX Dialog's window is only auto-sized to its content once, right before it's first
        // shown - toggling visible/managed afterwards (i.e. every call here but the first, which
        // runs before the Dialog below even exists) changes content's preferred size but leaves the
        // already-shown window at its old size, so it must be resized explicitly.
        Runnable updateVisibility =
                () -> {
                    boolean isHuman = humanRadio.isSelected();
                    boolean isTrainer = trainerRadio.isSelected();
                    boolean isPuzzle = puzzleRadio.isSelected();
                    boolean isEndgame = endgameRadio.isSelected();
                    // A puzzle decides the colour itself, and so does an endgame's position.
                    colorBox.setVisible(!isHuman && !isPuzzle && !isEndgame);
                    colorBox.setManaged(!isHuman && !isPuzzle && !isEndgame);
                    endgameChoiceBox.setVisible(isEndgame);
                    endgameChoiceBox.setManaged(isEndgame);
                    openingBox.setVisible(isTrainer);
                    openingBox.setManaged(isTrainer);
                    hintsBox.setVisible(isTrainer);
                    hintsBox.setManaged(isTrainer);
                    variationsBox.setVisible(isTrainer);
                    variationsBox.setManaged(isTrainer);
                    deviatesBox.setVisible(isTrainer);
                    deviatesBox.setManaged(isTrainer);
                    boolean offersChess960 = !isTrainer && !isPuzzle && !isEndgame;
                    chess960Box.setVisible(offersChess960);
                    chess960Box.setManaged(offersChess960);
                    boolean offersClock =
                            humanRadio.isSelected()
                                    || stockfishRadio.isSelected()
                                    || maiaRadio.isSelected();
                    clockBox.setVisible(offersClock);
                    clockBox.setManaged(offersClock);
                    difficultyBox.setVisible(isPuzzle);
                    difficultyBox.setManaged(isPuzzle);
                    if (content.getScene() != null) {
                        content.getScene().getWindow().sizeToScene();
                        // The wrapped texts know their height only once laid out at the final
                        // width: once more after that layout.
                        Platform.runLater(
                                () -> {
                                    if (content.getScene() != null) {
                                        content.getScene().getWindow().sizeToScene();
                                    }
                                });
                    }
                };
        opponentGroup
                .selectedToggleProperty()
                .addListener((obs, old, val) -> updateVisibility.run());
        updateVisibility.run();

        Dialog<Selection> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(Messages.get("menu_new_game"));
        dialog.getDialogPane().setContent(content);
        Styles.apply(dialog.getDialogPane());
        ButtonType startType =
                new ButtonType(Messages.get("action_start"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(startType, ButtonType.CANCEL);

        Node startButton = dialog.getDialogPane().lookupButton(startType);
        Runnable updateStartDisabled =
                () ->
                        startButton.setDisable(
                                trainerRadio.isSelected()
                                        && listView.getSelectionModel().getSelectedItem() == null);
        listView.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, old, val) -> updateStartDisabled.run());
        opponentGroup
                .selectedToggleProperty()
                .addListener((obs, old, val) -> updateStartDisabled.run());
        updateStartDisabled.run();

        dialog.setResultConverter(
                buttonType -> {
                    if (buttonType != startType) {
                        return null;
                    }
                    Opponent opponent =
                            humanRadio.isSelected()
                                    ? Opponent.HUMAN
                                    : stockfishRadio.isSelected()
                                            ? Opponent.STOCKFISH
                                            : maiaRadio.isSelected()
                                                    ? Opponent.MAIA
                                                    : trainerRadio.isSelected()
                                                            ? Opponent.TRAINER
                                                            : endgameRadio.isSelected()
                                                                    ? Opponent.ENDGAME
                                                                    : Opponent.PUZZLE;
                    Side side = whiteRadio.isSelected() ? Side.WHITE : Side.BLACK;
                    OpeningLine opening =
                            opponent == Opponent.TRAINER
                                    ? listView.getSelectionModel().getSelectedItem()
                                    : null;
                    if (opponent == Opponent.TRAINER && opening == null) {
                        return null;
                    }
                    PuzzleDifficulty difficulty =
                            easierRadio.isSelected()
                                    ? PuzzleDifficulty.EASIER
                                    : harderRadio.isSelected()
                                            ? PuzzleDifficulty.HARDER
                                            : PuzzleDifficulty.NORMAL;
                    GameSetup setup =
                            new GameSetup(
                                            opponent,
                                            side,
                                            opening,
                                            hintsBox.isSelected(),
                                            chess960Box.isSelected(),
                                            difficulty,
                                            deviatesBox.isSelected())
                                    .withVariations(variationsBox.isSelected());
                    TimeControl clock =
                            TimeControl.ofChoice(
                                    clockChoice.getSelectionModel().getSelectedIndex());
                    return new Selection(
                            setup,
                            opening,
                            clock,
                            opponent == Opponent.ENDGAME ? endgameChoice.getValue() : null);
                });

        return dialog;
    }

    /** "10 min", "15 min + 10 s". */
    static String clockName(TimeControl control) {
        return control.increment() == 0
                ? Messages.get("clock_minutes_format", control.minutes())
                : Messages.get(
                        "clock_minutes_increment_format", control.minutes(), control.increment());
    }

    /** An endgame in the choice: its name, ticked once it was done. */
    private static final class EndgameCell extends ListCell<Endgame> {
        private final EndgameProgress progress;

        EndgameCell(EndgameProgress progress) {
            this.progress = progress;
        }

        @Override
        protected void updateItem(Endgame endgame, boolean empty) {
            super.updateItem(endgame, empty);
            if (empty || endgame == null) {
                setText(null);
                return;
            }
            String name = GameController.endgameName(endgame);
            boolean done = progress.isMastered(endgame);
            setText(done ? "✓ " + name : name);
            setAccessibleText(done ? Messages.get("endgame_done_accessible_format", name) : name);
        }
    }
}
