/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.customview.widget.ExploreByTouchHelper;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.R;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Renders an 8x8 chess board and turns taps into move requests. Holds no chess rules itself: it
 * asks {@link MoveSource} for legal destinations and reports chosen moves to {@link
 * OnMoveListener}, both driven by whoever owns the {@link de.schliweb.moveapiece.logic.ChessGame}
 * (MainActivity).
 */
public class BoardView extends View {

    /** Supplies legal destination squares for a given origin, so the view can highlight them. */
    public interface MoveSource {
        List<Square> legalDestinationsFrom(Square from);

        boolean hasOwnPieceOn(Square square);

        /** Whether moving from {@code from} to {@code to} captures, to mark it with a ring. */
        boolean isCapture(Square from, Square to);
    }

    public interface OnMoveListener {
        void onMoveChosen(Square from, Square to);
    }

    private final Paint lightPaint = new Paint();
    private final Paint darkPaint = new Paint();
    private final Paint selectedPaint = new Paint();
    private final Paint legalMovePaint = new Paint();
    private final Paint legalCaptureRingPaint = new Paint();
    private final Paint lastMovePaint = new Paint();
    private final Paint checkPaint = new Paint();
    private final Paint trainingHintPaint = new Paint();
    private final Paint mismatchPaint = new Paint();
    private final Paint mismatchStrokePaint = new Paint();
    private final Paint piecePaint = new Paint();

    /** File/rank labels in the squares' corners, in the other square color, as on the desktop. */
    private final Paint coordPaint = new Paint();

    private int lightColor;
    private int darkColor;

    private final RectF reusablePieceRect = new RectF();

    private final EnumMap<Piece, Integer> pieceDrawableIds = new EnumMap<>(Piece.class);
    private final EnumMap<Piece, Bitmap> pieceBitmaps = new EnumMap<>(Piece.class);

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

    private float squareSize;

    /** Exposes the 64 squares to screen readers such as TalkBack, see {@link SquareHelper}. */
    private final SquareHelper accessibilityHelper;

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
        accessibilityHelper = new SquareHelper(this);
        ViewCompat.setAccessibilityDelegate(this, accessibilityHelper);
    }

    private void init() {
        lightPaint.setColor(getResources().getColor(R.color.board_light, null));
        darkPaint.setColor(getResources().getColor(R.color.board_dark, null));
        selectedPaint.setColor(getResources().getColor(R.color.board_selected, null));
        legalMovePaint.setColor(getResources().getColor(R.color.board_legal_move, null));
        legalMovePaint.setAntiAlias(true);
        legalCaptureRingPaint.setColor(getResources().getColor(R.color.board_legal_move, null));
        legalCaptureRingPaint.setAntiAlias(true);
        legalCaptureRingPaint.setStyle(Paint.Style.STROKE);
        lastMovePaint.setColor(getResources().getColor(R.color.board_last_move, null));
        checkPaint.setColor(getResources().getColor(R.color.board_check, null));
        trainingHintPaint.setColor(getResources().getColor(R.color.board_training_hint, null));
        mismatchPaint.setColor(getResources().getColor(R.color.board_mismatch, null));
        mismatchStrokePaint.setColor(getResources().getColor(R.color.board_mismatch, null));
        mismatchStrokePaint.setStyle(Paint.Style.STROKE);
        mismatchStrokePaint.setAntiAlias(true);
        // The board's own two colors swapped, as on the desktop and the Mac: calm, and the
        // bold, larger type keeps them readable.
        lightColor = getResources().getColor(R.color.board_light, null);
        darkColor = getResources().getColor(R.color.board_dark, null);
        coordPaint.setAntiAlias(true);
        coordPaint.setTypeface(Typeface.DEFAULT_BOLD);
        // Piece bitmaps are fixed 256x256 sources scaled to whatever the board's
        // current square size is; without filtering, that scale (almost never an
        // exact match) produces visibly jagged/pixelated edges on curves like the
        // knight's mane.
        piecePaint.setFilterBitmap(true);
        piecePaint.setAntiAlias(true);

        pieceDrawableIds.put(Piece.WHITE_KING, R.drawable.piece_wk);
        pieceDrawableIds.put(Piece.WHITE_QUEEN, R.drawable.piece_wq);
        pieceDrawableIds.put(Piece.WHITE_ROOK, R.drawable.piece_wr);
        pieceDrawableIds.put(Piece.WHITE_BISHOP, R.drawable.piece_wb);
        pieceDrawableIds.put(Piece.WHITE_KNIGHT, R.drawable.piece_wn);
        pieceDrawableIds.put(Piece.WHITE_PAWN, R.drawable.piece_wp);
        pieceDrawableIds.put(Piece.BLACK_KING, R.drawable.piece_bk);
        pieceDrawableIds.put(Piece.BLACK_QUEEN, R.drawable.piece_bq);
        pieceDrawableIds.put(Piece.BLACK_ROOK, R.drawable.piece_br);
        pieceDrawableIds.put(Piece.BLACK_BISHOP, R.drawable.piece_bb);
        pieceDrawableIds.put(Piece.BLACK_KNIGHT, R.drawable.piece_bn);
        pieceDrawableIds.put(Piece.BLACK_PAWN, R.drawable.piece_bp);

        for (EnumMap.Entry<Piece, Integer> entry : pieceDrawableIds.entrySet()) {
            Bitmap bmp = BitmapFactory.decodeResource(getResources(), entry.getValue());
            pieceBitmaps.put(entry.getKey(), bmp);
        }
    }

    public void setMoveSource(MoveSource moveSource) {
        this.moveSource = moveSource;
    }

    public void setOnMoveListener(OnMoveListener listener) {
        this.onMoveListener = listener;
    }

    /**
     * Receives taps on squares instead of the move handling, see {@link #setOnSquareTapListener}.
     */
    public interface OnSquareTapListener {
        void onSquareTapped(Square square);
    }

    private OnSquareTapListener onSquareTapListener;

    /**
     * With a listener set, a tap on a square is reported to it and nothing else happens - for
     * boards that are edited rather than played on. {@code null} restores the move handling.
     */
    public void setOnSquareTapListener(OnSquareTapListener listener) {
        this.onSquareTapListener = listener;
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        if (!interactive) {
            clearSelection();
        } else {
            boardChanged();
        }
    }

    public void setFlipped(boolean flipped) {
        this.flipped = flipped;
        boardChanged();
    }

    public void setLastMove(Square from, Square to) {
        this.lastMoveFrom = from;
        this.lastMoveTo = to;
        boardChanged();
    }

    public void setCheckedKingSquare(Square square) {
        this.checkedKingSquare = square;
        boardChanged();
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
        boardChanged();
    }

    /** The opening trainer's next expected move, or {@code null,null} to clear it. */
    public void setTrainingHint(Square from, Square to) {
        this.trainingHintFrom = from;
        this.trainingHintTo = to;
        boardChanged();
    }

    /**
     * @param pieces indexed by {@link Square#ordinal()}, {@link Piece#NONE} for empty squares
     */
    public void setBoard(Piece[] pieces) {
        this.boardState = pieces;
        boardChanged();
    }

    public void clearSelection() {
        selected = null;
        legalDestinations = new ArrayList<>();
        boardChanged();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        squareSize = Math.min(w, h) / 8f;
        // A share of the square, but never below 10sp so it grows with the system font size on
        // small boards; capped so a label never reaches the middle of its square.
        float minTextSize =
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP, 10f, getResources().getDisplayMetrics());
        coordPaint.setTextSize(
                Math.min(Math.max(squareSize * 0.26f, minTextSize), squareSize * 0.34f));
        accessibilityHelper.invalidateRoot();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        // Inside a ScrollView the height spec is UNSPECIFIED (size 0), since
        // the container lets its content size itself; fall back to the
        // width alone so the board still renders as a square there.
        int size;
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            size = width;
        } else {
            size = Math.min(width, MeasureSpec.getSize(heightMeasureSpec));
        }
        if (maxSize > 0) {
            size = Math.min(size, maxSize);
        }
        setMeasuredDimension(size, size);
    }

    /** At most this many pixels wide and high; 0 for no limit beyond the space given. */
    private int maxSize;

    /**
     * Limits the board's size, so that what the screen shows below it (buttons, the move list)
     * still fits where the window is nearly square (a foldable, split screen).
     */
    public void setMaxSize(int pixels) {
        if (pixels != maxSize) {
            maxSize = pixels;
            requestLayout();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (squareSize <= 0) {
            return;
        }
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Square square = squareAt(row, col);
                boolean isLight = (row + col) % 2 == 0;
                Paint base = isLight ? lightPaint : darkPaint;
                float left = col * squareSize;
                float top = row * squareSize;
                canvas.drawRect(left, top, left + squareSize, top + squareSize, base);

                if (square == lastMoveFrom || square == lastMoveTo) {
                    canvas.drawRect(left, top, left + squareSize, top + squareSize, lastMovePaint);
                }
                if (square == trainingHintFrom || square == trainingHintTo) {
                    canvas.drawRect(
                            left, top, left + squareSize, top + squareSize, trainingHintPaint);
                }
                if (square == checkedKingSquare) {
                    canvas.drawRect(left, top, left + squareSize, top + squareSize, checkPaint);
                }
                if (mismatchSquares.contains(square)) {
                    canvas.drawRect(left, top, left + squareSize, top + squareSize, mismatchPaint);
                    float inset = squareSize * 0.04f;
                    mismatchStrokePaint.setStrokeWidth(squareSize * 0.08f);
                    canvas.drawRect(
                            left + inset,
                            top + inset,
                            left + squareSize - inset,
                            top + squareSize - inset,
                            mismatchStrokePaint);
                }
                if (square == selected) {
                    canvas.drawRect(left, top, left + squareSize, top + squareSize, selectedPaint);
                }
                // Above the highlights, so their tint does not wash the labels out.
                drawCoordinateLabels(canvas, row, col, left, top, isLight);

                Piece piece = boardState[square.ordinal()];
                if (piece != null && piece != Piece.NONE) {
                    Bitmap bmp = pieceBitmaps.get(piece);
                    if (bmp != null) {
                        reusablePieceRect.set(left, top, left + squareSize, top + squareSize);
                        canvas.drawBitmap(bmp, null, reusablePieceRect, piecePaint);
                    }
                }

                if (legalDestinations.contains(square)) {
                    float cx = left + squareSize / 2f;
                    float cy = top + squareSize / 2f;
                    boolean capture = moveSource.isCapture(selected, square);
                    float radius = capture ? squareSize * 0.46f : squareSize * 0.16f;
                    if (capture) {
                        legalCaptureRingPaint.setStrokeWidth(squareSize * 0.08f);
                        canvas.drawCircle(cx, cy, radius, legalCaptureRingPaint);
                    } else {
                        canvas.drawCircle(cx, cy, radius, legalMovePaint);
                    }
                }
            }
        }
    }

    /**
     * File letter (bottom row only, bottom-right corner) and rank number (left column only,
     * top-left corner) for the square at {@code (row, col)}, honoring {@link #flipped} the same way
     * {@link #squareAt} does.
     */
    private void drawCoordinateLabels(
            Canvas canvas, int row, int col, float left, float top, boolean isLight) {
        Paint paint = coordPaint;
        paint.setColor(isLight ? darkColor : lightColor);
        float padding = squareSize * 0.06f;
        if (row == 7) {
            char fileChar = (char) ('a' + (flipped ? 7 - col : col));
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(
                    String.valueOf(fileChar),
                    left + squareSize - padding,
                    top + squareSize - padding,
                    paint);
        }
        if (col == 0) {
            int rankNumber = (flipped ? row : 7 - row) + 1;
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(
                    String.valueOf(rankNumber), left + padding, top + paint.getTextSize(), paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!interactive || event.getAction() != MotionEvent.ACTION_DOWN || squareSize <= 0) {
            return interactive;
        }
        int col = (int) (event.getX() / squareSize);
        int row = (int) (event.getY() / squareSize);
        if (col < 0 || col > 7 || row < 0 || row > 7) {
            return true;
        }
        tapSquare(squareAt(row, col));
        performClick();
        return true;
    }

    /** What a tap on {@code square} does, for a finger and for a screen reader's click alike. */
    private void tapSquare(Square square) {
        if (onSquareTapListener != null) {
            onSquareTapListener.onSquareTapped(square);
        } else {
            handleTap(square);
        }
    }

    /** Redraws the board and tells screen readers that the squares' descriptions changed. */
    private void boardChanged() {
        invalidate();
        // Null only while the constructor runs.
        if (accessibilityHelper != null) {
            accessibilityHelper.invalidateRoot();
        }
    }

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        return accessibilityHelper.dispatchHoverEvent(event) || super.dispatchHoverEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return accessibilityHelper.dispatchKeyEvent(event) || super.dispatchKeyEvent(event);
    }

    @Override
    protected void onFocusChanged(
            boolean gainFocus, int direction, @Nullable Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        accessibilityHelper.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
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
        boardChanged();
    }

    private Square squareAt(int row, int col) {
        int file = flipped ? 7 - col : col;
        int rank = flipped ? row : 7 - row;
        int ordinal = rank * 8 + file;
        return Square.squareAt(ordinal);
    }

    /** The display row of {@code square}: the inverse of {@link #squareAt}, with {@link #colOf}. */
    private int rowOf(Square square) {
        int rank = square.ordinal() / 8;
        return flipped ? rank : 7 - rank;
    }

    private int colOf(Square square) {
        int file = square.ordinal() % 8;
        return flipped ? 7 - file : file;
    }

    /** "white knight", or "empty" for {@code null} and {@link Piece#NONE}. */
    private String describePiece(@Nullable Piece piece) {
        int id = R.string.board_a11y_empty;
        if (piece != null) {
            switch (piece) {
                case WHITE_KING -> id = R.string.board_a11y_white_king;
                case WHITE_QUEEN -> id = R.string.board_a11y_white_queen;
                case WHITE_ROOK -> id = R.string.board_a11y_white_rook;
                case WHITE_BISHOP -> id = R.string.board_a11y_white_bishop;
                case WHITE_KNIGHT -> id = R.string.board_a11y_white_knight;
                case WHITE_PAWN -> id = R.string.board_a11y_white_pawn;
                case BLACK_KING -> id = R.string.board_a11y_black_king;
                case BLACK_QUEEN -> id = R.string.board_a11y_black_queen;
                case BLACK_ROOK -> id = R.string.board_a11y_black_rook;
                case BLACK_BISHOP -> id = R.string.board_a11y_black_bishop;
                case BLACK_KNIGHT -> id = R.string.board_a11y_black_knight;
                case BLACK_PAWN -> id = R.string.board_a11y_black_pawn;
                default -> id = R.string.board_a11y_empty;
            }
        }
        return getResources().getString(id);
    }

    /** The highlights on {@code square} in words, or {@code null} when it has none. */
    @Nullable
    private String describeState(Square square) {
        List<String> states = new ArrayList<>();
        if (square == selected) {
            states.add(getResources().getString(R.string.board_a11y_state_selected));
        }
        if (selected != null && legalDestinations.contains(square)) {
            boolean capture = moveSource != null && moveSource.isCapture(selected, square);
            states.add(
                    getResources()
                            .getString(
                                    capture
                                            ? R.string.board_a11y_state_capture
                                            : R.string.board_a11y_state_move));
        }
        if (square == checkedKingSquare) {
            states.add(getResources().getString(R.string.board_a11y_state_check));
        }
        if (square == trainingHintFrom || square == trainingHintTo) {
            states.add(getResources().getString(R.string.board_a11y_state_hint));
        }
        if (square == lastMoveFrom || square == lastMoveTo) {
            states.add(getResources().getString(R.string.board_a11y_state_last_move));
        }
        if (mismatchSquares.contains(square)) {
            states.add(getResources().getString(R.string.board_a11y_state_mismatch));
        }
        return states.isEmpty() ? null : String.join(", ", states);
    }

    /**
     * One virtual view per square, its id the square's {@link Square#ordinal()}, so a screen reader
     * can explore the board square by square ("e4, white knight") and its click does what a finger
     * tap on that square does. Without {@link #interactive} the squares can still be read but offer
     * no click.
     */
    private final class SquareHelper extends ExploreByTouchHelper {

        private final Rect reusableBounds = new Rect();

        SquareHelper(View host) {
            super(host);
        }

        @Override
        protected int getVirtualViewAt(float x, float y) {
            if (squareSize <= 0 || x < 0 || y < 0) {
                return INVALID_ID;
            }
            int col = (int) (x / squareSize);
            int row = (int) (y / squareSize);
            if (col > 7 || row > 7) {
                return INVALID_ID;
            }
            return squareAt(row, col).ordinal();
        }

        @Override
        protected void getVisibleVirtualViews(List<Integer> virtualViewIds) {
            // In the reading order of the board as drawn: top row first, left to right.
            for (int row = 0; row < 8; row++) {
                for (int col = 0; col < 8; col++) {
                    virtualViewIds.add(squareAt(row, col).ordinal());
                }
            }
        }

        @Override
        protected void onPopulateNodeForVirtualView(
                int virtualViewId, @NonNull AccessibilityNodeInfoCompat node) {
            Square square = Square.squareAt(virtualViewId);
            String name = square.value().toLowerCase(Locale.ROOT);
            node.setContentDescription(
                    getResources()
                            .getString(
                                    R.string.board_a11y_square_format,
                                    name,
                                    describePiece(boardState[virtualViewId])));
            node.setStateDescription(describeState(square));
            node.setSelected(square == selected);
            int left = Math.round(colOf(square) * squareSize);
            int top = Math.round(rowOf(square) * squareSize);
            int size = Math.max(1, Math.round(squareSize));
            reusableBounds.set(left, top, left + size, top + size);
            setBoundsInScreenFromBoundsInParent(node, reusableBounds);
            if (interactive) {
                node.setClickable(true);
                node.addAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK);
            }
        }

        @Override
        protected boolean onPerformActionForVirtualView(
                int virtualViewId, int action, @Nullable Bundle arguments) {
            if (action != AccessibilityNodeInfoCompat.ACTION_CLICK || !interactive) {
                return false;
            }
            tapSquare(Square.squareAt(virtualViewId));
            invalidateVirtualView(virtualViewId);
            sendEventForVirtualView(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED);
            return true;
        }
    }
}
