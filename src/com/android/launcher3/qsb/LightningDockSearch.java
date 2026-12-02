/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.qsb;

import static com.android.launcher3.anim.AnimatorListeners.forSuccessCallback;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.speech.RecognizerIntent;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.android.launcher3.ExtendedEditText;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.R;

public class LightningDockSearch extends LinearLayout {

    private static final String LENS_PACKAGE = "com.google.ar.lens";

    public LightningDockSearch(Context context) {
        this(context, null);
    }

    public LightningDockSearch(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public static LightningDockSearch inflate(ViewGroup parent) {
        return (LightningDockSearch) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.dock_search, parent, false);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        setOnClickListener(v -> openSearch());

        final PackageManager pm = getContext().getPackageManager();
        final Intent voice = new Intent(RecognizerIntent.ACTION_WEB_SEARCH)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        bind(findViewById(R.id.dock_search_voice),
                voice.resolveActivity(pm) != null ? voice : null);
        final Intent lens = pm.getLaunchIntentForPackage(LENS_PACKAGE);
        bind(findViewById(R.id.dock_search_lens), lens);
    }

    private void bind(View button, @Nullable Intent intent) {
        if (intent == null) {
            button.setVisibility(GONE);
            return;
        }
        button.setOnClickListener(v -> {
            try {
                getContext().startActivity(intent);
            } catch (ActivityNotFoundException | SecurityException e) {
                button.setVisibility(GONE);
            }
        });
    }

    private void openSearch() {
        final Launcher launcher;
        try {
            launcher = Launcher.getLauncher(getContext());
        } catch (IllegalArgumentException e) {
            return;
        }
        launcher.getStateManager().goToState(LauncherState.ALL_APPS, true,
                forSuccessCallback(() -> {
                    final ExtendedEditText input =
                            launcher.getAppsView().getSearchUiManager().getEditText();
                    if (input != null) {
                        input.showKeyboard();
                    }
                }));
    }
}
