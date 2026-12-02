/*
 * Copyright (C) 2026 The LightningOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.lock;

import static com.android.launcher3.util.Executors.MAIN_EXECUTOR;
import static com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR;

import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.launcher3.R;
import com.android.launcher3.allapps.AlphabeticalAppsList;
import com.android.launcher3.allapps.FloatingHeaderRow;
import com.android.launcher3.allapps.FloatingHeaderView;
import com.android.launcher3.anim.AlphaUpdateListener;
import com.android.launcher3.views.ActivityContext;

import java.util.HashMap;
import java.util.Map;

public class LockChipsRow extends LinearLayout implements FloatingHeaderRow {

    private static final long RECENT_WINDOW_MS = 24 * 60 * 60 * 1000L;

    private final ActivityContext mActivityContext;
    private final TextView mAllChip;
    private final TextView mRecentChip;
    private final TextView mLockedChip;
    private FloatingHeaderView mParent;
    private int mRecentRequest;

    public LockChipsRow(@NonNull Context context) {
        this(context, null);
    }

    public LockChipsRow(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mActivityContext = ActivityContext.lookupContext(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.lock_chip_row_padding);
        setPadding(pad, 0, pad, 0);

        mAllChip = createChip(R.string.lock_chip_all, R.drawable.ic_ls_apps);
        mRecentChip = createChip(R.string.drawer_chip_recent, R.drawable.ic_ls_schedule);
        mLockedChip = createChip(R.string.lock_chip_locked, R.drawable.ic_ls_lock);
        mAllChip.setSelected(true);
        mAllChip.setOnClickListener(v -> selectAll());
        mRecentChip.setOnClickListener(v -> selectRecent());
        mLockedChip.setOnClickListener(v -> LockPrompt.authenticate(getContext(),
                getContext().getString(R.string.lock_chip_locked), this::selectLocked));
        addView(mAllChip);
        addView(mRecentChip);
        addView(mLockedChip);
        updateLockedChip();
    }

    private TextView createChip(int labelRes, int iconRes) {
        TextView chip = new TextView(getContext());
        chip.setText(labelRes);
        chip.setTextSize(14);
        chip.setGravity(Gravity.CENTER);
        chip.setBackgroundResource(R.drawable.bg_drawer_chip);
        ColorStateList content = getContext().getColorStateList(R.color.drawer_chip_content);
        chip.setTextColor(content);
        Drawable icon = getContext().getDrawable(iconRes).mutate();
        int iconSize = getResources().getDimensionPixelSize(R.dimen.drawer_chip_icon_size);
        icon.setBounds(0, 0, iconSize, iconSize);
        chip.setCompoundDrawablesRelative(icon, null, null, null);
        chip.setCompoundDrawableTintList(content);
        chip.setCompoundDrawablePadding(
                getResources().getDimensionPixelSize(R.dimen.drawer_chip_icon_padding));
        int horizontal = getResources().getDimensionPixelSize(R.dimen.lock_chip_horizontal_padding);
        chip.setPadding(horizontal, 0, horizontal, 0);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT,
                getResources().getDimensionPixelSize(R.dimen.lock_chip_height));
        lp.setMarginEnd(getResources().getDimensionPixelSize(R.dimen.lock_chip_spacing));
        chip.setLayoutParams(lp);
        return chip;
    }

    private void setSelectedChip(TextView selected) {
        mAllChip.setSelected(selected == mAllChip);
        mRecentChip.setSelected(selected == mRecentChip);
        mLockedChip.setSelected(selected == mLockedChip);
    }

    private void selectAll() {
        mRecentRequest++;
        setSelectedChip(mAllChip);
        AlphabeticalAppsList list = mActivityContext.getAppsView().getPersonalAppList();
        list.setRecentUsage(null);
        list.setLockedOnly(false);
    }

    private void selectLocked() {
        mRecentRequest++;
        setSelectedChip(mLockedChip);
        AlphabeticalAppsList list = mActivityContext.getAppsView().getPersonalAppList();
        list.setRecentUsage(null);
        list.setLockedOnly(true);
    }

    private void selectRecent() {
        setSelectedChip(mRecentChip);
        final int request = ++mRecentRequest;
        final Context context = getContext().getApplicationContext();
        UI_HELPER_EXECUTOR.execute(() -> {
            Map<String, Long> usage = queryRecentUsage(context);
            MAIN_EXECUTOR.execute(() -> {
                if (request != mRecentRequest) {
                    return;
                }
                AlphabeticalAppsList list =
                        mActivityContext.getAppsView().getPersonalAppList();
                list.setLockedOnly(false);
                list.setRecentUsage(usage);
            });
        });
    }

    private static Map<String, Long> queryRecentUsage(Context context) {
        Map<String, Long> usage = new HashMap<>();
        UsageStatsManager manager = context.getSystemService(UsageStatsManager.class);
        if (manager == null) {
            return usage;
        }
        long now = System.currentTimeMillis();
        String self = context.getPackageName();
        try {
            for (UsageStats stats : manager.queryAndAggregateUsageStats(
                    now - RECENT_WINDOW_MS, now).values()) {
                if (stats.getTotalTimeInForeground() > 0
                        && stats.getLastTimeUsed() >= now - RECENT_WINDOW_MS
                        && !self.equals(stats.getPackageName())) {
                    usage.put(stats.getPackageName(), stats.getLastTimeUsed());
                }
            }
        } catch (SecurityException e) {
            usage.clear();
        }
        return usage;
    }

    private void updateLockedChip() {
        boolean configured = new LockStore(getContext()).isConfigured();
        mLockedChip.setVisibility(configured ? VISIBLE : GONE);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateLockedChip();
        if (mLockedChip.getVisibility() == GONE && mLockedChip.isSelected()) {
            selectAll();
        }
        if (mParent != null) {
            mParent.onHeightUpdated();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(getExpectedHeight(),
                MeasureSpec.EXACTLY));
    }

    @Override
    public void setup(FloatingHeaderView parent, FloatingHeaderRow[] allRows, boolean tabsHidden) {
        mParent = parent;
    }

    @Override
    public int getExpectedHeight() {
        if (getVisibility() == GONE) {
            return 0;
        }
        return getResources().getDimensionPixelSize(R.dimen.lock_chip_row_height);
    }

    @Override
    public boolean shouldDraw() {
        return getVisibility() != GONE;
    }

    @Override
    public boolean hasVisibleContent() {
        return getVisibility() != GONE;
    }

    @Override
    public void setVerticalScroll(int scroll, boolean isScrolledOut) {
        if (!isScrolledOut) {
            setTranslationY(scroll);
        }
        setAlpha(isScrolledOut ? 0 : 1);
        if (getVisibility() != GONE) {
            AlphaUpdateListener.updateVisibility(this);
        }
    }

    @Override
    public Class<LockChipsRow> getTypeClass() {
        return LockChipsRow.class;
    }

    @Override
    public View getFocusedChild() {
        return mAllChip;
    }
}
