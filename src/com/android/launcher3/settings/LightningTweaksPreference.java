/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.ConstantItem;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;

public class LightningTweaksPreference extends LightningBlockPreference {

    private static final class Tweak {
        final ConstantItem<Boolean> item;
        final int icon;
        final int title;
        final boolean restart;

        Tweak(ConstantItem<Boolean> item, int icon, int title, boolean restart) {
            this.item = item;
            this.icon = icon;
            this.title = title;
            this.restart = restart;
        }
    }

    private static final Tweak[] TWEAKS = {
            new Tweak(LauncherPrefs.ALLAPPS_THEMED_ICONS, R.drawable.ic_ls_format_paint,
                    R.string.ls_tweak_themed, false),
            new Tweak(LauncherPrefs.SHOW_HOTSEAT_BG, R.drawable.ic_ls_dock_to_bottom,
                    R.string.ls_tweak_dock, true),
            new Tweak(LauncherPrefs.DRAWER_BLUR, R.drawable.ic_ls_blur_on,
                    R.string.ls_tweak_blur, false),
            new Tweak(LauncherPrefs.SHOW_DESKTOP_LABELS, R.drawable.ic_ls_label,
                    R.string.ls_tweak_labels, true),
    };

    public LightningTweaksPreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_LAUNCHER);
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        final LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(LightningStyle.label(context,
                context.getString(R.string.ls_quick_tweaks_label), tone.accent));
        final int side = LightningStyle.dp(context, 16);
        final int gap = LightningStyle.dp(context, 8);
        LinearLayout line = null;
        for (int i = 0; i < TWEAKS.length; i++) {
            if (i % 2 == 0) {
                line = new LinearLayout(context);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setBaselineAligned(false);
                final LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, LightningStyle.dp(context, 112));
                lineParams.setMarginStart(side);
                lineParams.setMarginEnd(side);
                if (i > 0) {
                    lineParams.topMargin = gap;
                }
                column.addView(line, lineParams);
            }
            final LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i % 2 == 1) {
                cardParams.setMarginStart(gap);
            }
            line.addView(card(context, tone, TWEAKS[i]), cardParams);
        }
        block.addView(column);
    }

    private View card(Context context, LightningStyle.Tone tone, Tweak tweak) {
        final boolean on = tweak.item.get(context);
        final int fg = on ? tone.onContainer : context.getColor(R.color.ls_on_surface);
        final FrameLayout card = new FrameLayout(context);
        card.setBackground(LightningStyle.pressable(context, LightningStyle.round(
                on ? tone.container : context.getColor(R.color.ls_container),
                LightningStyle.dp(context, on ? 32 : 20))));
        final int pad = LightningStyle.dp(context, 16);
        card.setPadding(pad, LightningStyle.dp(context, 14), pad, LightningStyle.dp(context, 14));
        card.setClickable(true);
        card.setFocusable(true);

        final ImageView icon = LightningStyle.icon(context, tweak.icon, 26, fg);
        card.addView(icon, new FrameLayout.LayoutParams(LightningStyle.dp(context, 26),
                LightningStyle.dp(context, 26), Gravity.TOP | Gravity.START));

        final LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        final TextView title = LightningStyle.text(context, context.getString(tweak.title), 16,
                720, fg);
        title.setMaxLines(1);
        texts.addView(title);
        final TextView state = LightningStyle.text(context,
                context.getString(on ? R.string.ls_on : R.string.ls_off), 13, 450, fg);
        state.setAlpha(0.8f);
        texts.addView(state);
        card.addView(texts, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START));

        card.setContentDescription(context.getString(tweak.title));
        card.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCheckable(true);
                info.setChecked(on);
            }
        });
        card.setOnClickListener(v -> {
            LauncherPrefs.get(context).put(tweak.item, !tweak.item.get(context));
            if (tweak.restart) {
                LauncherAppState.INSTANCE.executeIfCreated(app -> app.setNeedsRestart());
            }
            notifyChanged();
        });
        return card;
    }
}
