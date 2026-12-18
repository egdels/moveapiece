/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.endgame.Endgame;
import de.schliweb.moveapiece.endgame.EndgameProgress;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.TrainingProgress;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.scene.AccessibleRole;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The menu's "Progress" page: what the app has kept of the trainee's practice - the puzzle rating
 * and, for each opening and colour, how many of its lines are solid ({@link TrainingProgress}) -
 * and a button each to start over. It only shows and resets; nothing is set here. Mirrors the
 * Android app's {@code ProgressActivity}.
 */
final class ProgressWindow {

    /** The one window, while it is open: the menu brings it to the front instead of a second. */
    private static Stage open;

    /** Shows what is kept now, while the window is open; see {@link #refreshIfOpen}. */
    private static Runnable openRefresh;

    /**
     * Brings the open page up to date, if it is open and anything it shows has changed: a puzzle
     * solved or a drill finished in the game window beside it shows at once.
     */
    static void refreshIfOpen() {
        if (openRefresh != null) {
            openRefresh.run();
        }
    }

    private ProgressWindow() {}

    /**
     * @param puzzleRating the current puzzle rating, read again after a reset
     * @param progress the current opening progress, read again after a reset
     * @param variations whether the trainee drills variations (the remembered setup): the page then
     *     counts an opening's variations, otherwise its main line
     * @param resetPuzzles puts the puzzle rating back to its start
     * @param resetOpenings forgets the opening progress
     * @param endgames the endgames done so far, read again after a reset
     * @param resetEndgames forgets which endgames were done
     */
    static void show(
            Stage owner,
            Supplier<PuzzleRating> puzzleRating,
            Supplier<TrainingProgress> progress,
            Supplier<Boolean> variations,
            Runnable resetPuzzles,
            Runnable resetOpenings,
            Supplier<EndgameProgress> endgames,
            Runnable resetEndgames) {
        if (open != null) {
            open.setIconified(false);
            open.toFront();
            open.requestFocus();
            return;
        }
        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.setTitle(Messages.get("menu_progress"));

        Label puzzlesHeading = new Label(Messages.get("progress_puzzles_heading"));
        puzzlesHeading.getStyleClass().add("section-label");
        Label ratingLabel = new Label();
        Label playedLabel = new Label();
        Button resetPuzzlesButton = new Button(Messages.get("progress_reset_puzzles"));

        Label openingsHeading = new Label(Messages.get("progress_openings_heading"));
        openingsHeading.getStyleClass().add("section-label");
        Label explanation = new Label(Messages.get("progress_openings_explanation"));
        explanation.setWrapText(true);
        GridPane table = new GridPane();
        table.setHgap(16);
        table.setVgap(6);
        ColumnConstraints nameColumn = new ColumnConstraints();
        nameColumn.setHgrow(Priority.ALWAYS);
        // The short status words are never cut to "...": the opening names wrap instead.
        ColumnConstraints whiteColumn = new ColumnConstraints();
        whiteColumn.setHalignment(HPos.LEFT);
        whiteColumn.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints blackColumn = new ColumnConstraints();
        blackColumn.setHalignment(HPos.LEFT);
        blackColumn.setMinWidth(Region.USE_PREF_SIZE);
        table.getColumnConstraints().setAll(nameColumn, whiteColumn, blackColumn);
        Button resetOpeningsButton = new Button(Messages.get("progress_reset_openings"));

        Label endgamesHeading = new Label(Messages.get("mode_endgames"));
        endgamesHeading.getStyleClass().add("section-label");
        Label endgamesExplanation = new Label(Messages.get("progress_endgames_explanation"));
        endgamesExplanation.setWrapText(true);
        VBox endgameList = new VBox(6);
        Button resetEndgamesButton = new Button(Messages.get("progress_reset_endgames"));

        // The rating, progress, variations and endgames last shown.
        Object[] shown = new Object[4];
        Runnable refresh =
                () -> {
                    PuzzleRating rating = puzzleRating.get();
                    TrainingProgress kept = progress.get();
                    Boolean drillsVariations = variations.get();
                    EndgameProgress done = endgames.get();
                    if (rating.equals(shown[0])
                            && kept.equals(shown[1])
                            && drillsVariations.equals(shown[2])
                            && done.key().equals(shown[3])) {
                        return;
                    }
                    shown[0] = rating;
                    shown[1] = kept;
                    shown[2] = drillsVariations;
                    shown[3] = done.key();
                    resetEndgamesButton.setDisable(done.isEmpty());
                    endgameList.getChildren().clear();
                    for (Endgame endgame : Endgame.values()) {
                        String endgameName = GameController.endgameName(endgame);
                        boolean mastered = done.isMastered(endgame);
                        Label mark = new Label(mastered ? "✓" : "–");
                        mark.setMinWidth(16);
                        Label name = new Label(endgameName);
                        name.setWrapText(true);
                        HBox line = new HBox(8, mark, name);
                        // Read as one: the name, and whether it is done.
                        line.setAccessibleRole(AccessibleRole.TEXT);
                        line.setAccessibleText(
                                mastered
                                        ? Messages.get(
                                                "endgame_done_accessible_format", endgameName)
                                        : endgameName);
                        endgameList.getChildren().add(line);
                    }
                    ratingLabel.setText(
                            Messages.get("progress_puzzle_rating_format", rating.rating()));
                    playedLabel.setText(
                            Messages.get("progress_puzzles_played_format", rating.played()));
                    resetPuzzlesButton.setDisable(rating.equals(PuzzleRating.START));
                    TrainingProgress current = progress.get();
                    resetOpeningsButton.setDisable(current.isEmpty());
                    table.getChildren().clear();
                    Label white = new Label(Messages.get("color_white"));
                    white.getStyleClass().add("section-label");
                    Label black = new Label(Messages.get("color_black"));
                    black.getStyleClass().add("section-label");
                    table.add(white, 1, 0);
                    table.add(black, 2, 0);
                    int row = 1;
                    for (OpeningLine opening : OpeningRepository.ALL) {
                        String openingName = OpeningNames.displayName(opening);
                        Label name = new Label(openingName);
                        name.setWrapText(true);
                        name.setMinWidth(0);
                        table.add(name, 0, row);
                        table.add(
                                statusCell(
                                        openingName,
                                        Messages.get("color_white"),
                                        current.summary(opening, Side.WHITE, drillsVariations)),
                                1,
                                row);
                        table.add(
                                statusCell(
                                        openingName,
                                        Messages.get("color_black"),
                                        current.summary(opening, Side.BLACK, drillsVariations)),
                                2,
                                row);
                        row++;
                    }
                };

        VBox content =
                new VBox(
                        8,
                        puzzlesHeading,
                        ratingLabel,
                        playedLabel,
                        resetPuzzlesButton,
                        openingsHeading,
                        explanation,
                        table,
                        resetOpeningsButton,
                        endgamesHeading,
                        endgamesExplanation,
                        endgameList,
                        resetEndgamesButton);
        VBox.setMargin(openingsHeading, new Insets(16, 0, 0, 0));
        VBox.setMargin(resetOpeningsButton, new Insets(8, 0, 0, 0));
        VBox.setMargin(endgamesHeading, new Insets(16, 0, 0, 0));
        VBox.setMargin(resetEndgamesButton, new Insets(8, 0, 0, 0));
        content.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        // After a reset the page stays where it was, with the keyboard on the page instead of
        // the next button that can take it.
        Consumer<Runnable> keepPlace =
                r -> {
                    double place = scroll.getVvalue();
                    r.run();
                    scroll.requestFocus();
                    scroll.setVvalue(place);
                };

        resetPuzzlesButton.setOnAction(
                e -> {
                    if (confirmed(stage, Messages.get("progress_reset_puzzles"))) {
                        resetPuzzles.run();
                        keepPlace.accept(refresh);
                    }
                });
        resetEndgamesButton.setOnAction(
                e -> {
                    if (confirmed(stage, Messages.get("progress_reset_endgames"))) {
                        resetEndgames.run();
                        keepPlace.accept(refresh);
                    }
                });
        resetOpeningsButton.setOnAction(
                e -> {
                    if (confirmed(stage, Messages.get("progress_reset_openings"))) {
                        resetOpenings.run();
                        keepPlace.accept(refresh);
                    }
                });

        Scene scene = new Scene(scroll, 460, 640);
        Styles.apply(scene);
        DocumentWindow.closeOnEscapeOrShortcutW(scene, stage);
        stage.setScene(scene);
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        // Back from the game window, the page shows what was played meanwhile.
        stage.focusedProperty()
                .addListener(
                        (obs, was, focused) -> {
                            if (focused) {
                                refresh.run();
                            }
                        });
        stage.setOnHidden(
                e -> {
                    open = null;
                    openRefresh = null;
                });
        open = stage;
        openRefresh = refresh;
        refresh.run();
        stage.show();
        // Opened at the top, with the keyboard on the page, not on a reset button further down
        // (the first one that can take it), which would scroll the puzzles out of sight.
        scroll.requestFocus();
        scroll.setVvalue(0);
    }

    /** The smallest size of the window at which its texts still read. */
    private static final double MIN_WIDTH = 340;

    private static final double MIN_HEIGHT = 320;

    /** An opening's status for one colour; a screen reader hears the opening and colour too. */
    private static Label statusCell(
            String opening, String colour, TrainingProgress.Summary summary) {
        String status = statusText(summary);
        Label cell = new Label(status);
        cell.setMinWidth(Region.USE_PREF_SIZE);
        cell.setAccessibleText(
                Messages.get("progress_status_accessible_format", opening, colour, status));
        return cell;
    }

    /** "new", "shaky", "2 of 4" or "solid" for an opening's lines of one colour. */
    private static String statusText(TrainingProgress.Summary summary) {
        if (summary.isPartlySolid()) {
            return Messages.get("progress_status_some_format", summary.solid(), summary.total());
        }
        return switch (summary.status()) {
            case NEW -> Messages.get("progress_status_new");
            case SHAKY -> Messages.get("progress_status_shaky");
            case SOLID -> Messages.get("progress_status_solid");
        };
    }

    private static boolean confirmed(Stage owner, String title) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(Messages.get("progress_reset_confirm"));
        Styles.apply(alert.getDialogPane());
        Optional<ButtonType> choice = alert.showAndWait();
        return choice.isPresent() && choice.get() == ButtonType.OK;
    }
}
