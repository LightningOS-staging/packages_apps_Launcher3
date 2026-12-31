/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.allapps

import android.content.Context
import android.content.SharedPreferences
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.util.ComponentKey

object PinnedApps {

    const val KEY = "pref_drawer_pinned_apps"

    @JvmStatic
    fun get(context: Context): List<ComponentKey> =
        prefs(context)
            .getString(KEY, "")!!
            .split('\n')
            .filter { it.isNotEmpty() }
            .mapNotNull { ComponentKey.fromString(it) }

    @JvmStatic
    fun isShown(context: Context) = LauncherPrefs.DRAWER_TOP_ROW.get(context) == "pinned"

    @JvmStatic
    fun isPinned(context: Context, key: ComponentKey) = key in get(context)

    @JvmStatic
    fun toggle(context: Context, key: ComponentKey) {
        val keys = get(context).toMutableList()
        if (!keys.remove(key)) keys.add(key)
        prefs(context).edit().putString(KEY, keys.joinToString("\n")).apply()
    }

    private fun prefs(context: Context): SharedPreferences = LauncherPrefs.getPrefs(context)
}
