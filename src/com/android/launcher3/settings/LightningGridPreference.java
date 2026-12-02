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
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.launcher3.InvariantDeviceProfile;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.deviceprofile.parser.GridOption;

import java.util.ArrayList;
import java.util.List;

public class LightningGridPreference extends LightningBlockPreference {

    public LightningGridPreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_LAUNCHER);
    }

    private static List<GridOption> options(Context context, InvariantDeviceProfile idp) {
        final List<GridOption> result = new ArrayList<>();
        try {
            for (GridOption option : idp.parseAllGridOptions(context)) {
                if (option.numColumns >= 4 && option.numRows >= 5
                        && !option.name.startsWith("fixed")) {
                    result.add(option);
                }
            }
        } catch (RuntimeException e) {
            result.clear();
        }
        return result;
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        final InvariantDeviceProfile idp = InvariantDeviceProfile.INSTANCE.get(context);
        final List<GridOption> options = options(context, idp);
        final String saved = LauncherPrefs.get(context).get(LauncherPrefs.GRID_NAME);
        String current = saved;
        int columns = idp.numColumns;
        int rows = idp.numRows;
        for (GridOption option : options) {
            if (option.name.equals(current)) {
                columns = option.numColumns;
                rows = option.numRows;
            }
        }
        if (current == null) {
            for (GridOption option : options) {
                if (option.numColumns == columns && option.numRows == rows) {
                    current = option.name;
                }
            }
        }

        final LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBaselineAligned(false);
        final int pad = LightningStyle.dp(context, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(LightningStyle.round(context.getColor(R.color.ls_surface),
                LightningStyle.dp(context, 32)));

        final LightningGridPreview preview = new LightningGridPreview(context);
        preview.set(columns, rows, LightningShapePreference.currentPath(context),
                LauncherPrefs.SHOW_HOTSEAT_BG.get(context));
        card.addView(preview, new LinearLayout.LayoutParams(LightningStyle.dp(context, 128),
                LightningStyle.dp(context, 244)));

        final LinearLayout side = new LinearLayout(context);
        side.setOrientation(LinearLayout.VERTICAL);
        final TextView kicker = LightningStyle.text(context,
                context.getString(R.string.ls_grid_label).toUpperCase(), 11, 800,
                context.getColor(R.color.ls_on_surface_variant));
        kicker.setLetterSpacing(0.15f);
        side.addView(kicker);
        final TextView size = LightningStyle.text(context,
                context.getString(R.string.ls_grid_size, columns, rows), 34, 720,
                context.getColor(R.color.ls_on_surface));
        size.setFontVariationSettings("'wght' 720, 'wdth' 115");
        side.addView(size);
        side.addView(LightningStyle.text(context, context.getString(R.string.ls_grid_hint), 13,
                400, context.getColor(R.color.ls_on_surface_variant)));

        final LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = null;
        for (int i = 0; i < options.size(); i++) {
            if (i % 2 == 0) {
                line = new LinearLayout(context);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setBaselineAligned(false);
                final LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, LightningStyle.dp(context, 40));
                if (i > 0) {
                    lineParams.topMargin = LightningStyle.dp(context, 6);
                }
                buttons.addView(line, lineParams);
            }
            final GridOption option = options.get(i);
            final boolean selected = option.name.equals(current);
            final Button button = new Button(context);
            button.setAllCaps(false);
            button.setMinWidth(0);
            button.setMinHeight(0);
            button.setMinimumWidth(0);
            button.setMinimumHeight(0);
            button.setPadding(0, 0, 0, 0);
            button.setStateListAnimator(null);
            button.setGravity(Gravity.CENTER);
            button.setText(context.getString(R.string.ls_grid_size, option.numColumns,
                    option.numRows));
            button.setTextSize(14);
            button.setTypeface(LightningStyle.font());
            button.setFontVariationSettings("'wght' 700");
            button.setTextColor(selected ? tone.onAccent : context.getColor(R.color.ls_on_surface));
            button.setBackground(LightningStyle.pressable(context, LightningStyle.round(
                    selected ? tone.accent : context.getColor(R.color.ls_container),
                    LightningStyle.dp(context, selected ? 20 : 12))));
            button.setSelected(selected);
            final String name = option.name;
            button.setOnClickListener(v -> {
                if (!name.equals(saved)) {
                    InvariantDeviceProfile.INSTANCE.get(context).setCurrentGrid(name);
                    notifyChanged();
                }
            });
            final LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i % 2 == 1) {
                buttonParams.setMarginStart(LightningStyle.dp(context, 6));
            }
            line.addView(button, buttonParams);
        }
        if (line != null && options.size() % 2 == 1) {
            final LinearLayout.LayoutParams spacer = new LinearLayout.LayoutParams(0, 1, 1f);
            spacer.setMarginStart(LightningStyle.dp(context, 6));
            line.addView(new View(context), spacer);
        }
        final LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        side.addView(new View(context), buttonsParams);
        side.addView(buttons, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final LinearLayout.LayoutParams sideParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        sideParams.setMarginStart(pad);
        card.addView(side, sideParams);

        final FrameLayout.LayoutParams frameParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameParams.setMarginStart(pad);
        frameParams.setMarginEnd(pad);
        frameParams.topMargin = LightningStyle.dp(context, 8);
        block.addView(card, frameParams);
    }
}
