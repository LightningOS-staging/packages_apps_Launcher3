/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

public class LightningLabelPreference extends LightningBlockPreference {

    public LightningLabelPreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, LightningStyle.TONE_LAUNCHER);
    }

    @Override
    void build(Context context, ViewGroup block, LightningStyle.Tone tone) {
        final CharSequence title = getTitle();
        if (title != null) {
            block.addView(LightningStyle.label(context, title, tone.accent));
        }
    }
}
