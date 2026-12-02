/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;

public class LightningRecentsStylePreference extends LightningBlockPreference {

    public static final String STYLE_REGULAR = "regular";
    public static final String STYLE_STACK = "stack";

    public LightningRecentsStylePreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_RECENTS);
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        final String current = LauncherPrefs.get(context).get(LauncherPrefs.RECENTS_STYLE);
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(LightningStyle.label(context,
                context.getString(R.string.ls_recents_style_label), tone.accent));

        final LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setBaselineAligned(false);
        final LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lineParams.setMarginStart(LightningStyle.dp(context, 16));
        lineParams.setMarginEnd(LightningStyle.dp(context, 16));
        column.addView(line, lineParams);

        line.addView(option(context, tone, STYLE_REGULAR, R.string.ls_recents_regular,
                R.string.ls_recents_regular_summary, !STYLE_STACK.equals(current)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        second.setMarginStart(LightningStyle.dp(context, 8));
        line.addView(option(context, tone, STYLE_STACK, R.string.ls_recents_stack,
                R.string.ls_recents_stack_summary, STYLE_STACK.equals(current)), second);
        block.addView(column);
    }

    private View option(Context context, LightningStyle.Tone tone, String style, int title,
            int summary, boolean selected) {
        final LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        final int pad = LightningStyle.dp(context, 10);
        card.setPadding(pad, pad, pad, LightningStyle.dp(context, 14));
        final GradientDrawable shape = LightningStyle.round(
                selected ? tone.container : context.getColor(R.color.ls_container),
                LightningStyle.dp(context, 28));
        if (selected) {
            shape.setStroke(LightningStyle.dp(context, 2), tone.accent);
        }
        card.setBackground(LightningStyle.pressable(context, shape));
        card.setClickable(true);
        card.setFocusable(true);

        final FrameLayout stage = new FrameLayout(context);
        stage.setBackground(LightningStyle.round(context.getColor(R.color.ls_recents_stage),
                LightningStyle.dp(context, 20)));
        stage.setClipToOutline(true);
        stage.addView(new StyleArt(context, STYLE_STACK.equals(style),
                context.getColor(R.color.ls_recents_card), tone.accent),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                LightningStyle.dp(context, 120)));

        final int fg = selected ? tone.onContainer : context.getColor(R.color.ls_on_surface);
        final TextView name = LightningStyle.text(context, context.getString(title), 16, 720, fg);
        name.setMaxLines(1);
        final LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = LightningStyle.dp(context, 10);
        nameParams.setMarginStart(LightningStyle.dp(context, 6));
        card.addView(name, nameParams);
        final TextView hint = LightningStyle.text(context, context.getString(summary), 12, 450,
                selected ? tone.onContainer : context.getColor(R.color.ls_on_surface_variant));
        hint.setGravity(Gravity.START);
        final LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.setMarginStart(LightningStyle.dp(context, 6));
        hintParams.setMarginEnd(LightningStyle.dp(context, 6));
        card.addView(hint, hintParams);

        card.setContentDescription(context.getString(title));
        card.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                    AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCheckable(true);
                info.setChecked(selected);
            }
        });
        card.setOnClickListener(v -> {
            if (!selected) {
                LauncherPrefs.get(context).put(LauncherPrefs.RECENTS_STYLE, style);
                LauncherAppState.INSTANCE.executeIfCreated(app -> app.setNeedsRestart());
                notifyChanged();
            }
        });
        return card;
    }

    private static final class StyleArt extends View {
        private static final float[][] REGULAR = {
                {-34, 14, 50, 90, 0}, {30, 8, 62, 102, 1}, {106, 14, 50, 90, 0}};
        private static final float[][] STACK = {
                {6, 14, 56, 92, 0}, {34, 14, 56, 92, 0}, {62, 14, 56, 92, 1}};
        private static final float ART_WIDTH = 124f;

        private final boolean mStack;
        private final int mCard;
        private final int mAccent;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mRect = new RectF();
        private final Path mPath = new Path();

        StyleArt(Context context, boolean stack, int card, int accent) {
            super(context);
            mStack = stack;
            mCard = card;
            mAccent = accent;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (stack) {
                setLayerType(LAYER_TYPE_SOFTWARE, null);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float density = getResources().getDisplayMetrics().density;
            final float left = (getWidth() - ART_WIDTH * density) / 2f;
            final float top = (getHeight() - 120 * density) / 2f;
            final float radius = 12 * density;
            for (float[] c : mStack ? STACK : REGULAR) {
                mRect.set(left + c[0] * density, top + c[1] * density,
                        left + (c[0] + c[2]) * density, top + (c[1] + c[3]) * density);
                mPaint.setColor(c[4] > 0 ? mAccent : mCard);
                if (mStack) {
                    mPaint.setShadowLayer(10 * density, -6 * density, 0, 0x55000000);
                } else {
                    mPaint.clearShadowLayer();
                }
                mPath.reset();
                mPath.addRoundRect(mRect, radius, radius, Path.Direction.CW);
                canvas.drawPath(mPath, mPaint);
            }
        }
    }
}
