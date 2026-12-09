/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.Manifest
import android.app.Activity
import android.os.Bundle

class GlanceCalendarAccessActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (GlanceData.hasCalendarAccess(this)) {
            finish()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 0)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        GlanceUpdater.onCalendarAccessChanged(this)
        finish()
    }
}
