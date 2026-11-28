/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Side;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.TrainingProgress;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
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

    private ProgressWindow() {}

    /**
     * @param puzzleRating the current puzzle rating, read again after a reset
     * @param progress the current opening progress, read again after a reset
     * @param variations whether the trainee drills variations (the remembered setup): the page then
     *     counts an opening's variations, otherwise its main line
     * @param resetPuzzles puts the puzzle rating back to its start
     * @param resetOpenings forgets the opening progress
     */
    static void show(
            Stage owner,
            Supplier<PuzzleRating> puzzleRating,
            Supplier<TrainingProgress> progress,
            Supplier<Boolean> variations,
            Runnable resetPuzzles,
            Runnable resetOpenings) {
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
        ColumnConstraints whiteColumn = new ColumnConstraints();
        whiteColumn.setHalignment(HPos.LEFT);
        ColumnConstraints blackColumn = new ColumnConstraints();
        blackColumn.setHalignment(HPos.LEFT);
        table.getColumnConstraints().setAll(nameColumn, whiteColumn, blackColumn);
        Button resetOpeningsButton = new Button(Messages.get("progress_reset_openings"));

        Runnable refresh =
                () -> {
                    PuzzleRating rating = puzzleRating.get();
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
                        Label name = new Label(OpeningNames.displayName(opening));
                        name.setWrapText(true);
                        table.add(name, 0, row);
                        table.add(
                                new Label(
                                        statusText(
                                                current.summary(
                                                        opening, Side.WHITE, variations.get()))),
                                1,
                                row);
                        table.add(
                                new Label(
                                        statusText(
                                                current.summary(
                                                        opening, Side.BLACK, variations.get()))),
                                2,
                                row);
                        row++;
                    }
                };

        resetPuzzlesButton.setOnAction(
                e -> {
                    if (confirmed(stage, Messages.get("progress_reset_puzzles"))) {
                        resetPuzzles.run();
                        refresh.run();
                    }
                });
        resetOpeningsButton.setOnAction(
                e -> {
                    if (confirmed(stage, Messages.get("progress_reset_openings"))) {
                        resetOpenings.run();
                        refresh.run();
                    }
                });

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
                        resetOpeningsButton);
        VBox.setMargin(openingsHeading, new Insets(16, 0, 0, 0));
        VBox.setMargin(resetOpeningsButton, new Insets(8, 0, 0, 0));
        content.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);

        Scene scene = new Scene(scroll, 460, 640);
        Styles.apply(scene);
        stage.setScene(scene);
        // Back from the game window, the page shows what was played meanwhile.
        stage.focusedProperty()
                .addListener(
                        (obs, was, focused) -> {
                            if (focused) {
                                refresh.run();
                            }
                        });
        stage.setOnHidden(e -> open = null);
        open = stage;
        refresh.run();
        stage.show();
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
