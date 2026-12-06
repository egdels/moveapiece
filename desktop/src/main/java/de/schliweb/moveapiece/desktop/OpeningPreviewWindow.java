/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningLinePlayer;
import de.schliweb.moveapiece.training.OpeningVariations;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

/**
 * Read-only step-through viewer for a single {@link OpeningLine}: a non-interactive board plus
 * Previous/Next controls, backed by {@link OpeningLinePlayer}. Opened from {@link
 * OpeningLibraryWindow}. Ported from the Android app's {@code ui.OpeningPreviewActivity}.
 */
final class OpeningPreviewWindow {

    private OpeningPreviewWindow() {}

    /**
     * Opens the page of {@code shown}'s opening, on {@code shown} itself: the opening's main line,
     * or the variation a search found.
     */
    static void show(Stage owner, OpeningLine shown) {
        OpeningLine opening = OpeningVariations.openingOf(shown);
        // One element, replaced when another variation is chosen.
        OpeningLinePlayer[] current = {new OpeningLinePlayer(shown)};

        BoardCanvas board = new BoardCanvas();
        board.setInteractive(false);

        Label progressLabel = new Label();
        progressLabel.getStyleClass().add("training-progress-label");
        TextArea moveListArea = new TextArea(fullSan(shown));
        moveListArea.setEditable(false);
        moveListArea.setWrapText(true);
        moveListArea.setPrefRowCount(4);
        moveListArea.getStyleClass().add("move-list");

        Button previousButton = new Button("◀ " + Messages.get("action_previous_move"));
        Button nextButton = new Button(Messages.get("action_next_move") + " ▶");

        Runnable refresh =
                () -> {
                    OpeningLinePlayer player = current[0];
                    ChessGame game = player.gameAtCurrentPly();
                    Piece[] pieces = new Piece[64];
                    for (int i = 0; i < 64; i++) {
                        pieces[i] = game.pieceAt(Square.squareAt(i));
                    }
                    board.setBoard(pieces);
                    Square[] lastMove = player.lastMoveSquares();
                    board.setLastMove(
                            lastMove == null ? null : lastMove[0],
                            lastMove == null ? null : lastMove[1]);
                    progressLabel.setText(
                            Messages.get(
                                    "opening_preview_progress_format",
                                    // Moves as chess counts them: a white and a black half-move.
                                    (player.ply() + 1) / 2,
                                    (player.totalPlies() + 1) / 2));
                    previousButton.setDisable(!player.hasPrevious());
                    nextButton.setDisable(!player.hasNext());
                };

        previousButton.setOnAction(
                e -> {
                    current[0].previous();
                    refresh.run();
                });
        nextButton.setOnAction(
                e -> {
                    current[0].next();
                    refresh.run();
                });

        // The opening's variations; choosing one keeps the position as far as the lines agree.
        ComboBox<OpeningLine> variationBox = new ComboBox<>();
        variationBox.getItems().setAll(OpeningVariations.library(opening));
        variationBox.setConverter(
                new StringConverter<>() {
                    @Override
                    public String toString(OpeningLine line) {
                        return line == null ? "" : OpeningNames.variationName(line);
                    }

                    @Override
                    public OpeningLine fromString(String name) {
                        return null;
                    }
                });
        variationBox.getSelectionModel().select(shown);
        variationBox.setMaxWidth(Double.MAX_VALUE);
        variationBox.setAccessibleText(Messages.get("opening_variation_label"));
        variationBox
                .valueProperty()
                .addListener(
                        (obs, old, line) -> {
                            if (line != null) {
                                current[0] = new OpeningLinePlayer(line, current[0]);
                                moveListArea.setText(fullSan(line));
                                refresh.run();
                            }
                        });

        StackPane boardHolder = new StackPane(board);
        boardHolder.getStyleClass().add("card");
        // In a low window the board gives way, so that the moves stay in sight below it.
        boardHolder.setMinSize(160, 160);
        moveListArea.setMinHeight(64);
        boardHolder.widthProperty().addListener((obs, old, val) -> resizeBoard(board, boardHolder));
        boardHolder
                .heightProperty()
                .addListener((obs, old, val) -> resizeBoard(board, boardHolder));

        HBox navBox = new HBox(8, previousButton, nextButton);
        navBox.setAlignment(Pos.CENTER);

        Label movesHeading = new Label(Messages.get("move_history_title"));
        movesHeading.getStyleClass().add("section-label");

        VBox root =
                new VBox(
                        10,
                        variationBox,
                        boardHolder,
                        progressLabel,
                        navBox,
                        movesHeading,
                        moveListArea);
        VBox.setVgrow(boardHolder, Priority.ALWAYS);
        root.setPadding(new Insets(16));
        root.setAlignment(Pos.TOP_CENTER);

        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.setTitle(OpeningNames.displayName(opening));
        Scene scene = new Scene(root, 420, 640);
        Styles.apply(scene);
        DocumentWindow.closeOnEscapeOrShortcutW(scene, stage);
        stage.setScene(scene);
        stage.setMinWidth(300);
        stage.setMinHeight(480);

        refresh.run();
        stage.show();
    }

    private static final double BOARD_HOLDER_PADDING = 16;

    private static void resizeBoard(BoardCanvas board, StackPane holder) {
        double size =
                Math.max(
                        0,
                        Math.min(holder.getWidth(), holder.getHeight()) - 2 * BOARD_HOLDER_PADDING);
        board.setSize(size);
    }

    private static String fullSan(OpeningLine line) {
        ChessGame game = new ChessGame();
        for (String uci : line.uciMoves()) {
            game.applyUciMove(uci);
        }
        // Shown only, never read back: in the language's piece letters.
        return LocalNotation.san(game.toSan());
    }
}
