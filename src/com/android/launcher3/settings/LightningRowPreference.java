/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher3.R;

public class LightningRowPreference extends Preference {

    private final int mTone;
    private boolean mFirst = true;
    private boolean mLast = true;
    private int mIndex;

    public LightningRowPreference(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTone = LightningStyle.readTone(context, attrs, LightningStyle.TONE_HOME);
        setLayoutResource(R.layout.ls_pref_row);
    }

    void setPosition(int index, boolean first, boolean last) {
        mIndex = index;
        mFirst = first;
        mLast = last;
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        final Context context = getContext();
        final LightningStyle.Tone tone = new LightningStyle.Tone(context, mTone);
        holder.itemView.setBackground(null);
        final View row = holder.findViewById(R.id.ls_row);
        final float big = LightningStyle.dp(context, 28);
        final float small = LightningStyle.dp(context, 8);
        row.setBackground(LightningStyle.pressable(context, LightningStyle.corners(
                context.getColor(R.color.ls_surface), mFirst ? big : small, mLast ? big : small)));
        row.setClickable(false);
        row.setDuplicateParentStateEnabled(true);
        final View icon = holder.findViewById(android.R.id.icon);
        if (icon instanceof ImageView) {
            final ImageView image = (ImageView) icon;
            image.setImageTintList(ColorStateList.valueOf(tone.onContainer));
            image.setBackground(LightningStyle.round(tone.container,
                    LightningStyle.dp(context, mIndex % 2 == 0 ? 14 : 20)));
        }
    }
}
