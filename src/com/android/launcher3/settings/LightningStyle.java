/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

import com.android.launcher3.R;
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;

final class LightningStyle {

    static final int TONE_LAUNCHER = 0;
    static final int TONE_HOME = 1;
    static final int TONE_DRAWER = 2;
    static final int TONE_ICONS = 3;
    static final int TONE_RECENTS = 4;
    static final int TONE_MISC = 5;
    static final int TONE_MOTION = 6;

    private static final int[][] TONES = {
            {R.color.ls_launcher_container, R.color.ls_launcher_on_container,
                    R.color.ls_launcher_accent, R.color.ls_launcher_on_accent},
            {R.color.ls_home_container, R.color.ls_home_on_container,
                    R.color.ls_home_accent, R.color.ls_home_on_accent},
            {R.color.ls_drawer_container, R.color.ls_drawer_on_container,
                    R.color.ls_drawer_accent, R.color.ls_drawer_on_accent},
            {R.color.ls_icons_container, R.color.ls_icons_on_container,
                    R.color.ls_icons_accent, R.color.ls_icons_on_accent},
            {R.color.ls_recents_container, R.color.ls_recents_on_container,
                    R.color.ls_recents_accent, R.color.ls_recents_on_accent},
            {R.color.ls_misc_container, R.color.ls_misc_on_container,
                    R.color.ls_misc_accent, R.color.ls_misc_on_accent},
            {R.color.ls_motion_container, R.color.ls_motion_on_container,
                    R.color.ls_motion_accent, R.color.ls_motion_on_accent},
    };

    static final class Tone {
        final int container;
        final int onContainer;
        final int accent;
        final int onAccent;

        Tone(Context context, int tone) {
            final int[] ids = TONES[Math.max(0, Math.min(TONES.length - 1, tone))];
            container = context.getColor(ids[0]);
            onContainer = context.getColor(ids[1]);
            accent = context.getColor(ids[2]);
            onAccent = context.getColor(ids[3]);
        }
    }

    private LightningStyle() {}

    static int readTone(Context context, @Nullable AttributeSet attrs, int fallback) {
        if (attrs == null) {
            return fallback;
        }
        final TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.LightningSettingsTone);
        final int tone = a.getInt(R.styleable.LightningSettingsTone_lsTone, fallback);
        a.recycle();
        return tone;
    }

    static int readShape(Context context, @Nullable AttributeSet attrs, int fallback) {
        if (attrs == null) {
            return fallback;
        }
        final TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.LightningSettingsTone);
        final int shape = a.getResourceId(R.styleable.LightningSettingsTone_lsShape, fallback);
        a.recycle();
        return shape;
    }

    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    static Typeface font() {
        return Typeface.create("roboto-flex", Typeface.NORMAL);
    }

    static TextView text(Context context, CharSequence value, float sp, int weight, int color) {
        final TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTypeface(font());
        view.setFontVariationSettings("'wght' " + weight);
        view.setTextColor(color);
        return view;
    }

    static GradientDrawable round(int color, float radiusPx) {
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radiusPx);
        return shape;
    }

    static GradientDrawable corners(int color, float top, float bottom) {
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        return shape;
    }

    static Drawable pressable(Context context, Drawable shape) {
        final int ripple = context.getColor(R.color.ls_on_surface) & 0x1FFFFFFF;
        return new RippleDrawable(ColorStateList.valueOf(ripple), shape, shape);
    }

    static ImageView icon(Context context, int res, int sizeDp, int color) {
        final ImageView view = new ImageView(context);
        view.setImageResource(res);
        view.setImageTintList(ColorStateList.valueOf(color));
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp),
                dp(context, sizeDp)));
        return view;
    }

    static View label(Context context, CharSequence value, int accent) {
        final LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 24), dp(context, 18), dp(context, 24), dp(context, 8));
        final View dot = new View(context);
        dot.setBackground(round(accent, dp(context, 3)));
        dot.setRotation(45f);
        row.addView(dot, new LinearLayout.LayoutParams(dp(context, 9), dp(context, 9)));
        final TextView text = text(context, value.toString().toUpperCase(), 12, 800,
                context.getColor(R.color.ls_on_surface_variant));
        text.setLetterSpacing(0.15f);
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMarginStart(dp(context, 10));
        row.addView(text, params);
        return row;
    }

    @Nullable
    static Activity activity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }

    static void hideAppBar(Context context) {
        final Activity activity = activity(context);
        if (activity != null) {
            activity.getWindow().setBackgroundDrawable(
                    new ColorDrawable(context.getColor(R.color.ls_bg)));
        }
        if (activity instanceof CollapsingToolbarBaseActivity) {
            final View appBar = ((CollapsingToolbarBaseActivity) activity).getAppBarLayout();
            if (appBar != null && appBar.getVisibility() != View.GONE) {
                appBar.setVisibility(View.GONE);
            }
            final View frame = activity.findViewById(
                    com.android.settingslib.collapsingtoolbar.R.id.content_frame);
            if (frame != null
                    && frame.getLayoutParams() instanceof CoordinatorLayout.LayoutParams lp
                    && lp.getBehavior() != null) {
                lp.setBehavior(null);
                frame.setLayoutParams(lp);
            }
        }
    }
}
