/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.qsb;

import static com.android.launcher3.LauncherState.ALL_APPS;
import static com.android.launcher3.anim.AnimatorListeners.forSuccessCallback;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.speech.RecognizerIntent;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

import com.android.internal.lightning.LightningMaterial;
import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.ExtendedEditText;
import com.android.launcher3.Launcher;
import com.android.launcher3.R;

public class LightningDockSearch extends LinearLayout {

    private static final String LENS_PACKAGE = "com.google.android.googlequicksearchbox";
    private static final Uri LENS_URI = Uri.parse("google://lens");

    private Drawable mBase;

    public LightningDockSearch(Context context) {
        this(context, null);
    }

    public LightningDockSearch(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mBase = getBackground();
        setOnClickListener(v -> openDrawerSearch());
        findViewById(R.id.ls_dock_search_mic).setOnClickListener(v -> startVoiceSearch());
        View lens = findViewById(R.id.ls_dock_search_lens);
        lens.setVisibility(lensIntent().resolveActivity(getContext().getPackageManager()) != null
                ? VISIBLE : GONE);
        lens.setOnClickListener(v -> launch(lensIntent()));
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE || mBase == null) {
            return;
        }
        final int left = getPaddingLeft();
        final int top = getPaddingTop();
        final int right = getPaddingRight();
        final int bottom = getPaddingBottom();
        setBackground(LightningMaterial.get(getContext()).decorate(getContext(), mBase,
                LightningMaterial.isBlurAvailable(getContext())));
        setPadding(left, top, right, bottom);
    }

    private void openDrawerSearch() {
        Launcher launcher = Launcher.getLauncher(getContext());
        AbstractFloatingView.closeAllOpenViews(launcher);
        launcher.getStateManager().goToState(ALL_APPS, true, forSuccessCallback(() -> {
            ExtendedEditText input = launcher.getAppsView().getSearchUiManager().getEditText();
            if (input != null) {
                input.showKeyboard();
            }
        }));
    }

    private void startVoiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH);
        if (intent.resolveActivity(getContext().getPackageManager()) == null) {
            intent = new Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE);
        }
        launch(intent);
    }

    private Intent lensIntent() {
        return new Intent(Intent.ACTION_VIEW, LENS_URI).setPackage(LENS_PACKAGE);
    }

    private void launch(Intent intent) {
        try {
            getContext().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException ignored) {
        }
    }
}
