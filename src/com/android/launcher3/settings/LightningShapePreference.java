/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.graphics.PathParser;

import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.graphics.ThemeManager;
import com.android.launcher3.shapes.IconShapeModel;
import com.android.launcher3.shapes.ShapesProvider;

public class LightningShapePreference extends LightningBlockPreference {

    public LightningShapePreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_LAUNCHER);
    }

    static String currentKey(Context context) {
        final String key = ThemeManager.PREF_ICON_SHAPE.get(context);
        return TextUtils.isEmpty(key) ? ShapesProvider.DEFAULT_KEY : key;
    }

    @Nullable
    static Path currentPath(Context context) {
        final String key = currentKey(context);
        for (IconShapeModel model : ShapesProvider.INSTANCE.getIconShapes()) {
            if (model.getKey().equals(key)) {
                return parse(model.getPathString());
            }
        }
        return null;
    }

    @Nullable
    private static Path parse(String data) {
        try {
            return PathParser.createPathFromPathData(data);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(LightningStyle.label(context,
                context.getString(R.string.ls_icon_shape_label), tone.accent));

        final HorizontalScrollView scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setBackground(LightningStyle.round(context.getColor(R.color.ls_surface),
                LightningStyle.dp(context, 32)));
        scroller.setClipToOutline(true);
        final LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setPadding(LightningStyle.dp(context, 10), LightningStyle.dp(context, 14),
                LightningStyle.dp(context, 10), LightningStyle.dp(context, 12));

        final String current = currentKey(context);
        final int idle = context.getColor(R.color.ls_container_high);
        for (IconShapeModel model : ShapesProvider.INSTANCE.getIconShapes()) {
            final boolean selected = model.getKey().equals(current);
            final LinearLayout option = new LinearLayout(context);
            option.setOrientation(LinearLayout.VERTICAL);
            option.setGravity(Gravity.CENTER_HORIZONTAL);
            option.setClickable(true);
            option.setFocusable(true);
            option.setSelected(selected);
            final CharSequence name = context.getString(model.getTitleId());
            option.setContentDescription(name);

            final FrameLayout frame = new FrameLayout(context);
            if (selected) {
                final GradientDrawable ring = LightningStyle.round(0,
                        LightningStyle.dp(context, 16));
                ring.setStroke(LightningStyle.dp(context, 2), tone.accent);
                frame.setBackground(ring);
            }
            final ShapeView shape = new ShapeView(context, parse(model.getPathString()),
                    selected ? tone.accent : idle);
            final int shapeSize = LightningStyle.dp(context, 40);
            frame.addView(shape, new FrameLayout.LayoutParams(shapeSize, shapeSize,
                    Gravity.CENTER));
            final int frameSize = LightningStyle.dp(context, 52);
            option.addView(frame, new LinearLayout.LayoutParams(frameSize, frameSize));

            final TextView label = LightningStyle.text(context, name, 11, 650,
                    context.getColor(R.color.ls_on_surface_variant));
            label.setMaxLines(1);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(Gravity.CENTER);
            final LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    LightningStyle.dp(context, 64), ViewGroup.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin = LightningStyle.dp(context, 6);
            option.addView(label, labelParams);

            final String key = model.getKey();
            option.setOnClickListener(v -> {
                if (!key.equals(currentKey(context))) {
                    LauncherPrefs.get(context).put(ThemeManager.PREF_ICON_SHAPE, key);
                    notifyChanged();
                }
            });
            row.addView(option, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        scroller.addView(row);
        final LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollerParams.setMarginStart(LightningStyle.dp(context, 16));
        scrollerParams.setMarginEnd(LightningStyle.dp(context, 16));
        column.addView(scroller, scrollerParams);
        block.addView(column);
    }

    private static final class ShapeView extends View {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mScaled = new Path();
        private final Matrix mMatrix = new Matrix();
        @Nullable private final Path mPath;

        ShapeView(Context context, @Nullable Path path, int color) {
            super(context);
            mPath = path;
            mPaint.setColor(color);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float size = Math.min(getWidth(), getHeight());
            if (mPath == null) {
                canvas.drawOval(0, 0, size, size, mPaint);
                return;
            }
            mMatrix.setScale(size / 100f, size / 100f);
            mScaled.reset();
            mPath.transform(mMatrix, mScaled);
            canvas.drawPath(mScaled, mPaint);
        }
    }
}
