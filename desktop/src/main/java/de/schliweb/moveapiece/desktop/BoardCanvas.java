/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Square;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Renders an 8x8 chess board and turns clicks into move requests. Holds no chess rules itself: it
 * asks {@link MoveSource} for legal destinations and reports chosen moves to {@link
 * OnMoveListener}, both driven by whoever owns the {@link de.schliweb.moveapiece.logic.ChessGame}
 * ({@link GameController}). Ported from the Android app's {@code ui.BoardView} (same
 * square/highlight model, same piece artwork), redrawn with JavaFX's Canvas/GraphicsContext instead
 * of {@code android.graphics.Canvas}.
 */
public class BoardCanvas extends Canvas {

    public interface MoveSource {
        List<Square> legalDestinationsFrom(Square from);

        boolean hasOwnPieceOn(Square square);

        /** Whether moving from {@code from} to {@code to} captures, to mark it with a ring. */
        boolean isCapture(Square from, Square to);
    }

    public interface OnMoveListener {
        void onMoveChosen(Square from, Square to);
    }

    // Same colors as app/src/main/res/values/colors.xml, converted from
    // Android's #AARRGGBB to JavaFX's #RRGGBBAA where an alpha channel is used.
    private static final Color LIGHT = Color.web("#F0D9B5");
    private static final Color DARK = Color.web("#B58863");
    private static final Color SELECTED = Color.web("#F6F669");
    private static final Color LEGAL_MOVE = Color.web("#6DC46E8A");
    private static final Color LAST_MOVE = Color.web("#CCCC33A6");
    private static final Color CHECK = Color.web("#553030E0");
    private static final Color TRAINING_HINT = Color.web("#3399CCA6");
    private static final Color MISMATCH = Color.web("#E0303090");

    private static final EnumMap<Piece, Image> PIECE_IMAGES = loadPieceImages();

    private Piece[] boardState = new Piece[64];
    private boolean flipped = false;
    private Square selected = null;
    private List<Square> legalDestinations = new ArrayList<>();
    private Square lastMoveFrom = null;
    private Square lastMoveTo = null;
    private Square checkedKingSquare = null;
    private Square trainingHintFrom = null;
    private Square trainingHintTo = null;
    private Set<Square> mismatchSquares = EnumSet.noneOf(Square.class);

    private MoveSource moveSource;
    private OnMoveListener onMoveListener;
    private boolean interactive = true;

    /** The square a piece is being dragged from, or null; and where the pointer is meanwhile. */
    private Square dragFrom = null;

    /** The piece the last press picked up, which alone can be dragged; null if it took none. */
    private Square pickedUp = null;

    private double dragX;
    private double dragY;

    /** Whether the drag ended on the board: the click JavaFX sends after it is not a tap. */
    private boolean dropped = false;

    public BoardCanvas() {
        for (int i = 0; i < boardState.length; i++) {
            boardState[i] = Piece.NONE;
        }
        setOnMouseClicked(this::handleClick);
        setOnMousePressed(this::handlePress);
        setOnMouseDragged(this::handleDrag);
        setOnMouseReleased(this::handleRelease);
        // Drawn, so it has no parts a screen reader could read: it says what it shows instead.
        setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        updateAccessibleText();
    }

    /** The board's description for screen readers, after every change of what it shows. */
    private void updateAccessibleText() {
        setAccessibleText(
                BoardDescription.describe(
                        boardState,
                        lastMoveFrom,
                        lastMoveTo,
                        trainingHintFrom,
                        trainingHintTo,
                        checkedKingSquare));
    }

    private static EnumMap<Piece, Image> loadPieceImages() {
        EnumMap<Piece, Image> images = new EnumMap<>(Piece.class);
        images.put(Piece.WHITE_KING, loadImage("piece_wk.png"));
        images.put(Piece.WHITE_QUEEN, loadImage("piece_wq.png"));
        images.put(Piece.WHITE_ROOK, loadImage("piece_wr.png"));
        images.put(Piece.WHITE_BISHOP, loadImage("piece_wb.png"));
        images.put(Piece.WHITE_KNIGHT, loadImage("piece_wn.png"));
        images.put(Piece.WHITE_PAWN, loadImage("piece_wp.png"));
        images.put(Piece.BLACK_KING, loadImage("piece_bk.png"));
        images.put(Piece.BLACK_QUEEN, loadImage("piece_bq.png"));
        images.put(Piece.BLACK_ROOK, loadImage("piece_br.png"));
        images.put(Piece.BLACK_BISHOP, loadImage("piece_bb.png"));
        images.put(Piece.BLACK_KNIGHT, loadImage("piece_bn.png"));
        images.put(Piece.BLACK_PAWN, loadImage("piece_bp.png"));
        return images;
    }

    private static Image loadImage(String resourceName) {
        return new Image(BoardCanvas.class.getResourceAsStream("pieces/" + resourceName));
    }

    public void setMoveSource(MoveSource moveSource) {
        this.moveSource = moveSource;
    }

    public void setOnMoveListener(OnMoveListener listener) {
        this.onMoveListener = listener;
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        if (!interactive) {
            clearSelection();
        }
    }

    public void setFlipped(boolean flipped) {
        this.flipped = flipped;
        draw();
    }

    public void setLastMove(Square from, Square to) {
        this.lastMoveFrom = from;
        this.lastMoveTo = to;
        draw();
    }

    public void setCheckedKingSquare(Square square) {
        this.checkedKingSquare = square;
        draw();
    }

    /**
     * Squares on which the connected physical board disagrees with this position - the same ones
     * its LEDs show; an empty collection clears the highlight.
     */
    public void setMismatchSquares(Collection<Square> squares) {
        Set<Square> next = EnumSet.noneOf(Square.class);
        next.addAll(squares);
        if (next.equals(mismatchSquares)) {
            return;
        }
        this.mismatchSquares = next;
        draw();
    }

    /** The opening trainer's next expected move, or {@code null, null} to clear it. */
    public void setTrainingHint(Square from, Square to) {
        this.trainingHintFrom = from;
        this.trainingHintTo = to;
        draw();
    }

    /**
     * @param pieces indexed by {@link Square#ordinal()}, {@link Piece#NONE} for empty squares
     */
    public void setBoard(Piece[] pieces) {
        this.boardState = pieces;
        draw();
    }

    public void clearSelection() {
        selected = null;
        dragFrom = null;
        legalDestinations = new ArrayList<>();
        draw();
    }

    /**
     * Resizes the (always square) canvas to {@code size}x{@code size} device pixels and redraws.
     */
    public void setSize(double size) {
        setWidth(size);
        setHeight(size);
        draw();
    }

    @Override
    public boolean isResizable() {
        return false;
    }

    private void draw() {
        updateAccessibleText();
        double squareSize = getWidth() / 8.0;
        if (squareSize <= 0) {
            return;
        }
        GraphicsContext gc = getGraphicsContext2D();
        gc.clearRect(0, 0, getWidth(), getHeight());
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Square square = squareAt(row, col);
                boolean isLight = (row + col) % 2 == 0;
                double left = col * squareSize;
                double top = row * squareSize;

                gc.setFill(isLight ? LIGHT : DARK);
                gc.fillRect(left, top, squareSize, squareSize);
                drawCoordinateLabels(gc, row, col, left, top, squareSize, isLight);

                if (square == lastMoveFrom || square == lastMoveTo) {
                    gc.setFill(LAST_MOVE);
                    gc.fillRect(left, top, squareSize, squareSize);
                }
                if (square == trainingHintFrom || square == trainingHintTo) {
                    gc.setFill(TRAINING_HINT);
                    gc.fillRect(left, top, squareSize, squareSize);
                }
                if (square == checkedKingSquare) {
                    gc.setFill(CHECK);
                    gc.fillRect(left, top, squareSize, squareSize);
                }
                if (mismatchSquares.contains(square)) {
                    gc.setFill(MISMATCH);
                    gc.fillRect(left, top, squareSize, squareSize);
                    gc.setStroke(MISMATCH);
                    gc.setLineWidth(squareSize * 0.08);
                    double inset = squareSize * 0.04;
                    gc.strokeRect(
                            left + inset,
                            top + inset,
                            squareSize - 2 * inset,
                            squareSize - 2 * inset);
                }
                if (square == selected) {
                    gc.setFill(SELECTED);
                    gc.fillRect(left, top, squareSize, squareSize);
                }

                Piece piece = boardState[square.ordinal()];
                if (piece != null && piece != Piece.NONE && square != dragFrom) {
                    Image img = PIECE_IMAGES.get(piece);
                    if (img != null) {
                        gc.drawImage(img, left, top, squareSize, squareSize);
                    }
                }

                if (legalDestinations.contains(square)) {
                    double cx = left + squareSize / 2;
                    double cy = top + squareSize / 2;
                    boolean capture = moveSource.isCapture(selected, square);
                    if (capture) {
                        double radius = squareSize * 0.46;
                        gc.setStroke(LEGAL_MOVE);
                        gc.setLineWidth(squareSize * 0.08);
                        gc.strokeOval(cx - radius, cy - radius, radius * 2, radius * 2);
                    } else {
                        double radius = squareSize * 0.16;
                        gc.setFill(LEGAL_MOVE);
                        gc.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
                    }
                }
            }
        }
        if (dragFrom != null) {
            Image img = PIECE_IMAGES.get(boardState[dragFrom.ordinal()]);
            if (img != null) {
                gc.drawImage(
                        img,
                        dragX - squareSize / 2,
                        dragY - squareSize / 2,
                        squareSize,
                        squareSize);
            }
        }
    }

    /**
     * File letter (bottom row only, bottom-right corner) and rank number (left column only,
     * top-left corner) for the square at {@code (row, col)}, honoring {@code flipped} the same way
     * {@link #squareAt} does. Reuses the board's own two colors swapped (dark text on light
     * squares, light text on dark squares) so the labels always read clearly.
     */
    private void drawCoordinateLabels(
            GraphicsContext gc,
            int row,
            int col,
            double left,
            double top,
            double squareSize,
            boolean isLight) {
        gc.setFill(isLight ? DARK : LIGHT);
        gc.setFont(Font.font(squareSize * 0.22));
        double padding = squareSize * 0.06;
        if (row == 7) {
            char fileChar = (char) ('a' + (flipped ? 7 - col : col));
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.fillText(
                    String.valueOf(fileChar),
                    left + squareSize - padding,
                    top + squareSize - padding);
        }
        if (col == 0) {
            int rankNumber = (flipped ? row : 7 - row) + 1;
            gc.setTextAlign(TextAlignment.LEFT);
            gc.fillText(
                    String.valueOf(rankNumber), left + padding, top + squareSize * 0.22 + padding);
        }
    }

    private void handleClick(javafx.scene.input.MouseEvent event) {
        if (dropped) {
            dropped = false; // the drag played the move or put the piece back
            return;
        }
        if (!event.isStillSincePress()) {
            // The mouse moved between press and release without carrying a piece (pressed beside
            // it): that is no click on the square it was let go on.
            return;
        }
        Square square = squareOf(event);
        if (square != null) {
            handleTap(square);
        }
    }

    /** The square under the pointer, or null off the board or while the board takes no moves. */
    private Square squareOf(javafx.scene.input.MouseEvent event) {
        double squareSize = getWidth() / 8.0;
        if (!interactive || squareSize <= 0) {
            return null;
        }
        int col = (int) Math.floor(event.getX() / squareSize);
        int row = (int) Math.floor(event.getY() / squareSize);
        if (col < 0 || col > 7 || row < 0 || row > 7) {
            return null;
        }
        return squareAt(row, col);
    }

    /**
     * Pressing on a piece of the side to move picks it up at once, so that it can also be dragged
     * to its square, as in most chess programs; a click without moving the mouse does as before.
     */
    private void handlePress(javafx.scene.input.MouseEvent event) {
        dropped = false;
        dragFrom = null;
        pickedUp = null;
        if (event.getButton() != javafx.scene.input.MouseButton.PRIMARY) {
            return;
        }
        Square square = squareOf(event);
        if (square == null || moveSource == null) {
            return;
        }
        if (selected != null && legalDestinations.contains(square)) {
            return; // the click that follows plays the move
        }
        if (moveSource.hasOwnPieceOn(square)) {
            selected = square;
            pickedUp = square;
            legalDestinations = moveSource.legalDestinationsFrom(square);
            draw();
        }
    }

    private void handleDrag(javafx.scene.input.MouseEvent event) {
        // Only a piece picked up by this press is dragged: a press beside it, on an empty or a
        // target square, does not carry the piece selected before.
        if (!interactive
                || selected == null
                || selected != pickedUp
                || !event.isPrimaryButtonDown()) {
            return;
        }
        if (dragFrom == null) {
            if (event.isStillSincePress()) {
                return;
            }
            dragFrom = selected;
        }
        dragX = event.getX();
        dragY = event.getY();
        draw();
    }

    private void handleRelease(javafx.scene.input.MouseEvent event) {
        if (dragFrom == null) {
            return;
        }
        Square from = dragFrom;
        dragFrom = null;
        dropped = true;
        Square target = squareOf(event);
        if (target != null && target != from && legalDestinations.contains(target)) {
            handleTap(target);
        } else {
            draw(); // back on its square, still picked up
        }
    }

    private void handleTap(Square tapped) {
        if (selected != null && legalDestinations.contains(tapped)) {
            Square from = selected;
            clearSelection();
            if (onMoveListener != null) {
                onMoveListener.onMoveChosen(from, tapped);
            }
            return;
        }

        if (moveSource != null && moveSource.hasOwnPieceOn(tapped)) {
            selected = tapped;
            legalDestinations = moveSource.legalDestinationsFrom(tapped);
        } else {
            clearSelection();
        }
        draw();
    }

    // ---- For a trial run (see TrialDriver), which clicks where a player would ----------------

    /** The middle of {@code square} in this canvas's coordinates, the board's flip considered. */
    javafx.geometry.Point2D centerOf(Square square) {
        double squareSize = getWidth() / 8.0;
        int file = square.getFile().ordinal();
        int rank = square.getRank().ordinal();
        int col = flipped ? 7 - file : file;
        int row = flipped ? rank : 7 - rank;
        return new javafx.geometry.Point2D((col + 0.5) * squareSize, (row + 0.5) * squareSize);
    }

    Square selected() {
        return selected;
    }

    Square hintFrom() {
        return trainingHintFrom;
    }

    Square hintTo() {
        return trainingHintTo;
    }

    boolean isInteractive() {
        return interactive;
    }

    private Square squareAt(int row, int col) {
        int file = flipped ? 7 - col : col;
        int rank = flipped ? row : 7 - row;
        int ordinal = rank * 8 + file;
        return Square.squareAt(ordinal);
    }
}
