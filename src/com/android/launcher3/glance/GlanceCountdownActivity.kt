/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.EditText
import com.android.launcher3.R
import java.time.LocalDate

class GlanceCountdownActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id =
            intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val theme = android.R.style.Theme_DeviceDefault_Dialog_Alert
        val name = EditText(android.view.ContextThemeWrapper(this, theme))
        name.setSingleLine()
        name.setHint(R.string.ls_countdown_name_hint)
        AlertDialog.Builder(this, theme)
            .setTitle(R.string.ls_countdown_label)
            .setView(name)
            .setPositiveButton(android.R.string.ok) { _, _ -> pickDate(id, name.text.toString()) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun pickDate(id: Int, title: String) {
        val today = LocalDate.now()
        val picker =
            DatePickerDialog(
                this,
                android.R.style.Theme_DeviceDefault_Dialog_Alert,
                { _, year, month, day ->
                    GlanceCards.saveCountdown(this, id, title, LocalDate.of(year, month + 1, day))
                    GlanceUpdater.refresh(this)
                },
                today.year,
                today.monthValue - 1,
                today.dayOfMonth,
            )
        picker.setOnDismissListener { finish() }
        picker.show()
    }
}
