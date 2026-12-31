/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.allapps;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.android.launcher3.BubbleTextView;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.anim.AlphaUpdateListener;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.util.ComponentKey;
import com.android.launcher3.views.ActivityContext;

import java.util.ArrayList;
import java.util.List;

public class PinnedAppsRow extends LinearLayout implements FloatingHeaderRow,
        AllAppsStore.OnUpdateListener, SharedPreferences.OnSharedPreferenceChangeListener {

    private final ActivityContext mActivityContext;
    private final List<AppInfo> mApps = new ArrayList<>();
    private FloatingHeaderView mParent;
    private ViewGroup mAppsView;

    public PinnedAppsRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        mActivityContext = ActivityContext.lookupContext(context);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mAppsView = findViewById(R.id.ls_drawer_pinned_apps);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mActivityContext.getActivityComponent().getAppsStore().addUpdateListener(this);
        LauncherPrefs.getPrefs(getContext()).registerOnSharedPreferenceChangeListener(this);
        onAppsUpdated();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mActivityContext.getActivityComponent().getAppsStore().removeUpdateListener(this);
        LauncherPrefs.getPrefs(getContext()).unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (PinnedApps.KEY.equals(key)) {
            onAppsUpdated();
        }
    }

    @Override
    public void onAppsUpdated() {
        AllAppsStore store = mActivityContext.getActivityComponent().getAppsStore();
        int columns = mActivityContext.getDeviceProfile().getAllAppsProfile()
                .getNumShownAllAppsColumns();
        mApps.clear();
        for (ComponentKey key : PinnedApps.get(getContext())) {
            AppInfo app = store.getApp(key);
            if (app != null && mApps.size() < columns) {
                mApps.add(app);
            }
        }
        while (mAppsView.getChildCount() < columns) {
            BubbleTextView icon = (BubbleTextView) LayoutInflater.from(getContext())
                    .inflate(R.layout.all_apps_icon, mAppsView, false);
            icon.setOnClickListener(mActivityContext.getItemOnClickListener());
            icon.setOnLongClickListener(mActivityContext.getAllAppsItemLongClickListener());
            icon.setLongPressTimeoutFactor(1f);
            LayoutParams lp = new LayoutParams(0, mActivityContext.getDeviceProfile()
                    .getAllAppsProfile().getCellHeightPx(), 1);
            mAppsView.addView(icon, lp);
        }
        while (mAppsView.getChildCount() > columns) {
            mAppsView.removeViewAt(mAppsView.getChildCount() - 1);
        }
        for (int i = 0; i < mAppsView.getChildCount(); i++) {
            BubbleTextView icon = (BubbleTextView) mAppsView.getChildAt(i);
            icon.reset();
            if (i < mApps.size()) {
                icon.applyFromApplicationInfo(mApps.get(i));
                icon.setVisibility(VISIBLE);
            } else {
                icon.setVisibility(INVISIBLE);
            }
        }
        updateVisibility();
    }

    void updateVisibility() {
        setVisibility(hasVisibleContent() ? VISIBLE : GONE);
        if (mParent != null) {
            mParent.onHeightUpdated();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(getExpectedHeight(), MeasureSpec.EXACTLY));
    }

    @Override
    public void setup(FloatingHeaderView parent, FloatingHeaderRow[] allRows, boolean tabsHidden) {
        mParent = parent;
    }

    @Override
    public int getExpectedHeight() {
        if (!hasVisibleContent()) {
            return 0;
        }
        return getResources().getDimensionPixelSize(R.dimen.ls_drawer_pinned_label_height)
                + mAppsView.getPaddingTop() + mAppsView.getPaddingBottom()
                + mActivityContext.getDeviceProfile().getAllAppsProfile().getCellHeightPx();
    }

    @Override
    public boolean shouldDraw() {
        return getVisibility() != GONE;
    }

    @Override
    public boolean hasVisibleContent() {
        if (mApps.isEmpty() || !PinnedApps.isShown(getContext())) {
            return false;
        }
        DrawerChipsRow chips =
                mParent == null ? null : mParent.findFixedRowByType(DrawerChipsRow.class);
        int chip = chips == null ? DrawerChipsRow.ALL : chips.getSelected();
        return chip == DrawerChipsRow.ALL || chip == DrawerChipsRow.RECENT;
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
    public Class<PinnedAppsRow> getTypeClass() {
        return PinnedAppsRow.class;
    }

    @Override
    public View getFocusedChild() {
        return null;
    }
}
