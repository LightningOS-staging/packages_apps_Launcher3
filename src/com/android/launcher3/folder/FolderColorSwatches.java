/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.folder;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.android.launcher3.R;

public class FolderColorSwatches extends LinearLayout {

    public interface Listener {
        void onColorPicked(int index);
    }

    private static final int[] SWATCH_COLORS = {
            0,
            R.color.folder_tone_violet_swatch,
            R.color.folder_tone_teal_swatch,
            R.color.folder_tone_coral_swatch,
            R.color.folder_tone_amber_swatch,
            R.color.folder_tone_blue_swatch,
            R.color.folder_tone_green_swatch,
    };

    public FolderColorSwatches(Context context) {
        this(context, null);
    }

    public FolderColorSwatches(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
    }

    public void bind(int selected, int ringColor, int defaultColor, Listener listener) {
        removeAllViews();
        final int size = getResources().getDimensionPixelSize(R.dimen.folder_swatch_size);
        final int ring = getResources().getDimensionPixelSize(R.dimen.folder_swatch_ring);
        for (int i = 0; i < FolderColorStore.COUNT; i++) {
            final boolean on = i == selected;
            final GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            if (i == FolderColorStore.DEFAULT) {
                dot.setColor(defaultColor);
                dot.setStroke(on ? ring : ring / 2, ringColor);
            } else {
                dot.setColor(getContext().getColor(SWATCH_COLORS[i]));
                if (on) {
                    dot.setStroke(ring, ringColor);
                }
            }

            final View swatch = new View(getContext());
            swatch.setBackground(dot);
            swatch.setContentDescription(getContext().getString(Folder.FOLDER_COLOR_NAMES[i]));
            swatch.setSelected(on);
            final int index = i;
            swatch.setOnClickListener(v -> listener.onColorPicked(index));

            final FrameLayout slot = new FrameLayout(getContext());
            slot.addView(swatch, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            addView(slot, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
    }
}
