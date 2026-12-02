/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.launcher3.R;

abstract class LightningBlockPreference extends Preference {

    protected final int mTone;

    LightningBlockPreference(Context context, @Nullable AttributeSet attrs, int fallbackTone) {
        super(context, attrs);
        mTone = LightningStyle.readTone(context, attrs, fallbackTone);
        setLayoutResource(R.layout.ls_pref_block);
        setSelectable(false);
        setPersistent(false);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.itemView.setClickable(false);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        final ViewGroup block = (ViewGroup) holder.itemView;
        block.removeAllViews();
        build(getContext(), block, new LightningStyle.Tone(getContext(), mTone));
    }

    abstract void build(Context context, ViewGroup block, LightningStyle.Tone tone);
}
