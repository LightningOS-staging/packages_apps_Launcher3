/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.R;

public class LightningHeaderPreference extends LightningBlockPreference {

    private final int mShape;

    public LightningHeaderPreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_LAUNCHER);
        mShape = LightningStyle.readShape(context, attrs, R.drawable.ls_shape_cookie);
        setOrder(-1000);
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        LightningStyle.hideAppBar(context);
        final FrameLayout header = new FrameLayout(context);
        header.setClipChildren(true);
        header.setClipToOutline(true);
        final float radius = LightningStyle.dp(context, 44);
        header.setBackground(LightningStyle.corners(tone.container, 0, radius));

        final ImageView blob = new ImageView(context);
        blob.setImageResource(mShape);
        blob.setImageTintList(ColorStateList.valueOf(tone.accent));
        blob.setAlpha(0.45f);
        blob.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final int blobSize = LightningStyle.dp(context, 190);
        final FrameLayout.LayoutParams blobParams = new FrameLayout.LayoutParams(blobSize,
                blobSize, Gravity.TOP | Gravity.END);
        blobParams.setMarginEnd(-LightningStyle.dp(context, 46));
        blobParams.topMargin = -LightningStyle.dp(context, 30);
        header.addView(blob, blobParams);

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(LightningStyle.dp(context, 16), LightningStyle.dp(context, 14),
                LightningStyle.dp(context, 16), LightningStyle.dp(context, 26));

        final FrameLayout top = new FrameLayout(context);
        final ImageButton back = new ImageButton(context);
        back.setImageResource(R.drawable.ic_ls_arrow_back);
        back.setImageTintList(ColorStateList.valueOf(tone.onContainer));
        back.setBackground(LightningStyle.pressable(context, LightningStyle.round(
                context.getColor(R.color.ls_back_bg), LightningStyle.dp(context, 24))));
        back.setContentDescription(context.getString(R.string.ls_back));
        back.setOnClickListener(v -> {
            final Activity activity = LightningStyle.activity(context);
            if (activity != null) {
                activity.onBackPressed();
            }
        });
        final int backSize = LightningStyle.dp(context, 48);
        top.addView(back, new FrameLayout.LayoutParams(backSize, backSize,
                Gravity.START | Gravity.CENTER_VERTICAL));

        final FrameLayout badge = new FrameLayout(context);
        final ImageView badgeShape = new ImageView(context);
        badgeShape.setImageResource(mShape);
        badgeShape.setImageTintList(ColorStateList.valueOf(tone.accent));
        badge.addView(badgeShape, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final Drawable icon = getIcon();
        if (icon != null) {
            final ImageView glyph = new ImageView(context);
            glyph.setImageDrawable(icon.mutate());
            glyph.setImageTintList(ColorStateList.valueOf(tone.onAccent));
            final int glyphSize = LightningStyle.dp(context, 30);
            badge.addView(glyph, new FrameLayout.LayoutParams(glyphSize, glyphSize,
                    Gravity.CENTER));
        }
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final int badgeSize = LightningStyle.dp(context, 64);
        top.addView(badge, new FrameLayout.LayoutParams(badgeSize, badgeSize,
                Gravity.END | Gravity.CENTER_VERTICAL));
        content.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextView kicker = LightningStyle.text(context,
                context.getString(R.string.ls_kicker).toUpperCase(), 11, 800, tone.onContainer);
        kicker.setLetterSpacing(0.18f);
        kicker.setAlpha(0.72f);
        final LinearLayout.LayoutParams kickerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kickerParams.topMargin = LightningStyle.dp(context, 20);
        content.addView(kicker, kickerParams);

        final TextView title = LightningStyle.text(context, getTitle(), 44, 680,
                tone.onContainer);
        title.setFontVariationSettings("'wght' 680, 'wdth' 112, 'opsz' 144");
        title.setLetterSpacing(-0.02f);
        title.setMaxLines(2);
        title.setAccessibilityHeading(true);
        content.addView(title);

        final CharSequence summary = getSummary();
        if (summary != null) {
            final TextView sub = LightningStyle.text(context, summary, 15, 550,
                    tone.onContainer);
            sub.setAlpha(0.82f);
            final LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subParams.topMargin = LightningStyle.dp(context, 6);
            content.addView(sub, subParams);
        }
        header.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final FrameLayout.LayoutParams headerParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.bottomMargin = LightningStyle.dp(context, 6);
        block.addView(header, headerParams);
    }
}
