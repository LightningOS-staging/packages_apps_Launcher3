/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.allapps;

import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher3.R;
import com.android.launcher3.anim.AlphaUpdateListener;
import com.android.launcher3.lineage.trust.db.TrustDatabaseHelper;
import com.android.launcher3.model.data.ItemInfo;

import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public class DrawerChipsRow extends LinearLayout implements FloatingHeaderRow {

    public static final int ALL = 0;
    public static final int RECENT = 1;
    public static final int LOCKED = 2;
    public static final int WORK = 3;

    private static final int[] LABELS = {R.string.ls_chip_all, R.string.ls_chip_recent,
            R.string.ls_chip_locked, R.string.ls_chip_work};
    private static final int[] ICONS = {R.drawable.ic_ls_apps, R.drawable.ic_ls_schedule,
            R.drawable.ic_ls_lock, R.drawable.ic_ls_work};
    private static final int[] SECTIONS = {R.string.all_apps_label, R.string.ls_section_recent,
            R.string.ls_section_locked, R.string.ls_section_work};

    private FloatingHeaderView mParent;
    private int mSelected = ALL;

    public DrawerChipsRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.ls_drawer_chips_padding);
        setPaddingRelative(padding, 0, padding, 0);
        setGravity(Gravity.BOTTOM);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        LayoutInflater inflater = LayoutInflater.from(getContext());
        int iconSize = getResources().getDimensionPixelSize(R.dimen.ls_drawer_chip_icon);
        for (int i = 0; i < LABELS.length; i++) {
            TextView chip = (TextView) inflater.inflate(R.layout.ls_drawer_chip, this, false);
            chip.setText(LABELS[i]);
            Drawable icon = getContext().getDrawable(ICONS[i]);
            icon.setBounds(0, 0, iconSize, iconSize);
            chip.setCompoundDrawablesRelative(icon, null, null, null);
            int index = i;
            chip.setOnClickListener(v -> select(index));
            addView(chip);
        }
        updateChips();
    }

    public int getSectionLabel() {
        return SECTIONS[mSelected];
    }

    public int getSelected() {
        return mSelected;
    }

    void reset() {
        mSelected = ALL;
        updatePinned();
    }

    void onPageChanged(boolean workPage) {
        if (workPage != (mSelected == WORK)) {
            mSelected = workPage ? WORK : ALL;
            updatePinned();
        }
    }

    private void select(int index) {
        if (mParent == null || index == mSelected) {
            return;
        }
        mSelected = index;
        updatePinned();
        ((ActivityAllAppsContainerView<?>) mParent.getParent()).setDrawerChip(index);
        for (int i = 0; i < mParent.getChildCount(); i++) {
            mParent.getChildAt(i).invalidate();
        }
    }

    private void updatePinned() {
        updateChips();
        PinnedAppsRow pinned =
                mParent == null ? null : mParent.findFixedRowByType(PinnedAppsRow.class);
        if (pinned != null) {
            pinned.updateVisibility();
        }
    }

    private void updateChips() {
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setSelected(i == mSelected);
        }
    }

    static Predicate<ItemInfo> createFilter(Context context, int chip) {
        if (chip == RECENT) {
            Set<String> used = usedToday(context);
            return info -> used.contains(info.getTargetPackage());
        }
        if (chip == LOCKED) {
            TrustDatabaseHelper db = TrustDatabaseHelper.getInstance(context);
            Map<String, Boolean> locked = new HashMap<>();
            return info -> {
                String pkg = info.getTargetPackage();
                return pkg != null && locked.computeIfAbsent(pkg, db::isPackageProtected);
            };
        }
        return null;
    }

    private static Set<String> usedToday(Context context) {
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        long start = day.getTimeInMillis();
        Set<String> used = new HashSet<>();
        UsageStatsManager usm = context.getSystemService(UsageStatsManager.class);
        if (usm == null) {
            return used;
        }
        for (UsageStats stats : usm.queryAndAggregateUsageStats(
                start, System.currentTimeMillis()).values()) {
            if (stats.getLastTimeUsed() >= start && stats.getTotalTimeInForeground() > 0) {
                used.add(stats.getPackageName());
            }
        }
        return used;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(getExpectedHeight(), MeasureSpec.EXACTLY));
    }

    @Override
    public void setup(FloatingHeaderView parent, FloatingHeaderRow[] allRows, boolean tabsHidden) {
        mParent = parent;
        getChildAt(WORK).setVisibility(tabsHidden ? GONE : VISIBLE);
        updateChips();
    }

    @Override
    public int getExpectedHeight() {
        return getResources().getDimensionPixelSize(R.dimen.ls_drawer_chips_row_height);
    }

    @Override
    public boolean shouldDraw() {
        return getVisibility() != GONE;
    }

    @Override
    public boolean hasVisibleContent() {
        return true;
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
    public Class<DrawerChipsRow> getTypeClass() {
        return DrawerChipsRow.class;
    }

    @Override
    public View getFocusedChild() {
        return null;
    }
}
