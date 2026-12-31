/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

open class GlanceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        GlanceUpdater.refresh(context)
    }
}

class GlanceWeatherProvider : GlanceWidgetProvider()

class GlanceCalendarProvider : GlanceWidgetProvider()

class GlanceMusicProvider : GlanceWidgetProvider()

class GlanceClockProvider : AppWidgetProvider()

class GlanceCountdownProvider : GlanceWidgetProvider() {

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        GlanceCards.removeCountdowns(context, appWidgetIds)
    }
}
