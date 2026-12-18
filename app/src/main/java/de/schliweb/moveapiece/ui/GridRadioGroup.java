/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.widget.RadioGroup;
import de.schliweb.moveapiece.R;
import java.util.ArrayList;
import java.util.List;

/**
 * A {@link RadioGroup} that can put its buttons into several columns, where the height is short:
 * the buttons fill one column after the other, top to bottom, and every column is equally wide.
 * With one column (the default) it is a plain vertical RadioGroup. Only the placement differs: the
 * buttons stay the group's own children, so choosing one still clears the others.
 */
public class GridRadioGroup extends RadioGroup {
    private int columns = 1;
    private final List<Integer> rowHeights = new ArrayList<>();

    public GridRadioGroup(Context context) {
        super(context);
    }

    public GridRadioGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.GridRadioGroup);
        columns = Math.max(1, values.getInt(R.styleable.GridRadioGroup_columns, 1));
        values.recycle();
    }

    private List<View> shown() {
        List<View> shown = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                shown.add(child);
            }
        }
        return shown;
    }

    private static int rows(int count, int columns) {
        return (count + columns - 1) / columns;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (columns == 1 || MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int cellWidth = Math.max(0, (width - getPaddingLeft() - getPaddingRight()) / columns);
        List<View> shown = shown();
        int rows = rows(shown.size(), columns);
        rowHeights.clear();
        for (int row = 0; row < rows; row++) {
            rowHeights.add(0);
        }
        for (int i = 0; i < shown.size(); i++) {
            View child = shown.get(i);
            child.measure(
                    MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int row = i % rows;
            rowHeights.set(row, Math.max(rowHeights.get(row), child.getMeasuredHeight()));
        }
        int height = getPaddingTop() + getPaddingBottom();
        for (int rowHeight : rowHeights) {
            height += rowHeight;
        }
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (columns == 1 || rowHeights.isEmpty()) {
            super.onLayout(changed, left, top, right, bottom);
            return;
        }
        List<View> shown = shown();
        int rows = rows(shown.size(), columns);
        int cellWidth = (right - left - getPaddingLeft() - getPaddingRight()) / columns;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < shown.size(); i++) {
            int column = i / rows;
            int row = i % rows;
            int x = getPaddingLeft() + (rtl ? columns - 1 - column : column) * cellWidth;
            int y = getPaddingTop();
            for (int above = 0; above < row && above < rowHeights.size(); above++) {
                y += rowHeights.get(above);
            }
            View child = shown.get(i);
            // Centred in a row that another button made taller.
            int rowHeight = row < rowHeights.size() ? rowHeights.get(row) : 0;
            int offset = Math.max(0, (rowHeight - child.getMeasuredHeight()) / 2);
            child.layout(x, y + offset, x + cellWidth, y + offset + child.getMeasuredHeight());
        }
    }
}
