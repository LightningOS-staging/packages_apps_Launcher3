/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.format.DateFormat;
import android.view.View;

import androidx.annotation.Nullable;

import com.android.launcher3.R;

import java.util.Date;

class LightningGridPreview extends View {

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mClip = new Path();
    private final Path mIcon = new Path();
    private final Matrix mMatrix = new Matrix();
    private final RectF mRect = new RectF();
    private final boolean mDark;

    private int mColumns = 4;
    private int mRows = 5;
    private boolean mDock = true;
    @Nullable private Path mShape;

    LightningGridPreview(Context context) {
        super(context);
        mDark = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void set(int columns, int rows, @Nullable Path shape, boolean dock) {
        mColumns = Math.max(1, columns);
        mRows = Math.max(2, rows);
        mShape = shape;
        mDock = dock;
        setContentDescription(getContext().getString(R.string.ls_grid_size, mColumns, mRows));
        invalidate();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        final Context context = getContext();
        final float radius = dp(24);
        final float stroke = dp(3);

        mRect.set(stroke / 2, stroke / 2, w - stroke / 2, h - stroke / 2);
        mClip.reset();
        mClip.addRoundRect(mRect, radius, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(mClip);
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                context.getColor(mDark ? android.R.color.system_accent1_800
                        : android.R.color.system_accent1_200),
                context.getColor(mDark ? android.R.color.system_accent3_800
                        : android.R.color.system_accent3_100),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(null);

        final int onWall = context.getColor(mDark ? android.R.color.system_neutral1_50
                : android.R.color.system_neutral1_900);
        mPaint.setColor(onWall);
        mPaint.setTextSize(dp(11));
        mPaint.setTypeface(LightningStyle.font());
        canvas.drawText(DateFormat.format("EEE, d MMM", new Date()).toString(), dp(12),
                dp(26), mPaint);

        final float sidePad = dp(10);
        final float top = dp(40);
        final float dockHeight = dp(30);
        final float bottom = h - dp(14) - dockHeight - dp(10);
        final int rows = mRows;
        final float cellW = (w - sidePad * 2) / mColumns;
        final float cellH = (bottom - top) / rows;
        final float size = Math.min(cellW, cellH) * 0.68f;
        final int iconColor = context.getColor(mDark ? android.R.color.system_accent1_300
                : android.R.color.system_accent1_600);
        mPaint.setColor(iconColor);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < mColumns; c++) {
                final float cx = sidePad + cellW * (c + 0.5f);
                final float cy = top + cellH * (r + 0.5f);
                drawIcon(canvas, cx - size / 2, cy - size / 2, size);
            }
        }

        if (mDock) {
            mPaint.setColor(mDark ? 0x991E222C : 0x99FFFFFF);
            mRect.set(dp(8), h - dp(14) - dockHeight, w - dp(8), h - dp(14));
            canvas.drawRoundRect(mRect, dockHeight / 2, dockHeight / 2, mPaint);
        }
        mPaint.setColor(iconColor);
        final float dockY = h - dp(14) - dockHeight / 2;
        for (int c = 0; c < mColumns; c++) {
            final float cx = sidePad + cellW * (c + 0.5f);
            drawIcon(canvas, cx - size / 2, dockY - size / 2, size);
        }
        canvas.restore();

        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(stroke);
        mPaint.setColor(context.getColor(R.color.ls_on_surface));
        canvas.drawPath(mClip, mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    private void drawIcon(Canvas canvas, float x, float y, float size) {
        if (mShape == null) {
            canvas.drawOval(x, y, x + size, y + size, mPaint);
            return;
        }
        mIcon.reset();
        mMatrix.setScale(size / 100f, size / 100f);
        mMatrix.postTranslate(x, y);
        mShape.transform(mMatrix, mIcon);
        canvas.drawPath(mIcon, mPaint);
    }
}
