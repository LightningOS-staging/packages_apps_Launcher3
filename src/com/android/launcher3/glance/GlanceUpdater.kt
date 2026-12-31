/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.android.internal.util.android.OmniJawsClient
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR
import com.android.launcher3.util.Themes

object GlanceUpdater : OmniJawsClient.OmniJawsObserver {

    private var appContext: Context? = null
    private var textColor = 0xFFFFFFFF.toInt()
    private var started = false

    private val timeReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh(context)
        }

    private val calendarObserver =
        object : ContentObserver(MAIN_EXECUTOR.handler) {
            override fun onChange(selfChange: Boolean) {
                appContext?.let { refresh(it) }
            }
        }

    fun start(launcher: Context) {
        val context = launcher.applicationContext
        appContext = context
        textColor = Themes.getAttrColor(launcher, R.attr.workspaceTextColor)
        if (!started) {
            started = true
            context.registerReceiver(
                timeReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_TICK)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                },
                Context.RECEIVER_NOT_EXPORTED,
            )
            OmniJawsClient.get().addObserver(context, this)
            observeCalendar(context)
            GlanceCards.start(context)
        }
        refresh(context)
    }

    fun stop() {
        val context = appContext ?: return
        if (!started) return
        started = false
        context.unregisterReceiver(timeReceiver)
        OmniJawsClient.get().removeObserver(context, this)
        context.contentResolver.unregisterContentObserver(calendarObserver)
        GlanceCards.stop(context)
    }

    fun onCalendarAccessChanged(context: Context) {
        if (started) observeCalendar(context.applicationContext)
        refresh(context)
    }

    private fun observeCalendar(context: Context) {
        if (!GlanceData.hasCalendarAccess(context)) return
        try {
            context.contentResolver.unregisterContentObserver(calendarObserver)
            context.contentResolver.registerContentObserver(
                CalendarContract.CONTENT_URI,
                true,
                calendarObserver,
            )
        } catch (e: SecurityException) {
            return
        }
    }

    override fun weatherUpdated() {
        appContext?.let { refresh(it) }
    }

    override fun weatherError(errorReason: Int) {
        appContext?.let { refresh(it) }
    }

    fun refresh(context: Context) {
        val app = context.applicationContext
        UI_HELPER_EXECUTOR.execute { update(app) }
    }

    private fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        GlanceCards.update(context, manager)
        val glanceIds = manager.getAppWidgetIds(ComponentName(context, GlanceWidgetProvider::class.java))
        val weatherIds = manager.getAppWidgetIds(ComponentName(context, GlanceWeatherProvider::class.java))
        val calendarIds =
            manager.getAppWidgetIds(ComponentName(context, GlanceCalendarProvider::class.java))
        val iconSize = context.resources.getDimensionPixelSize(R.dimen.ls_glance_icon_size)
        val weather =
            if (glanceIds.isNotEmpty() || weatherIds.isNotEmpty()) {
                GlanceData.loadWeather(context, iconSize)
            } else null
        val event =
            if (glanceIds.isNotEmpty() || calendarIds.isNotEmpty()) {
                GlanceData.loadNextEvent(context)
            } else null
        if (glanceIds.isNotEmpty()) {
            manager.updateAppWidget(glanceIds, buildGlance(context, weather, event))
        }
        if (weatherIds.isNotEmpty()) {
            manager.updateAppWidget(weatherIds, buildWeather(context, weather))
        }
        if (calendarIds.isNotEmpty()) {
            manager.updateAppWidget(calendarIds, buildCalendar(context, event))
        }
    }

    private fun buildWeather(context: Context, weather: GlanceWeather?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.ls_glance_weather)
        views.setOnClickPendingIntent(
            R.id.ls_glance_weather_root,
            activity(context, 3, weatherIntent(context)),
        )
        if (weather == null) return views
        views.setImageViewBitmap(R.id.ls_glance_weather_icon, weather.icon)
        views.setTextViewText(
            R.id.ls_glance_weather_temp,
            context.getString(R.string.ls_glance_temp, weather.temperature),
        )
        if (weather.high != null && weather.low != null) {
            views.setTextViewText(
                R.id.ls_glance_weather_range,
                context.getString(R.string.ls_glance_temp_range, weather.high, weather.low),
            )
        } else {
            views.setViewVisibility(R.id.ls_glance_weather_range, View.GONE)
        }
        return views
    }

    private fun buildCalendar(context: Context, event: GlanceEvent?): RemoteViews {
        val pad = (12 * context.resources.displayMetrics.density).toInt()
        val compact =
            calendarViews(context, event).apply {
                setViewVisibility(R.id.ls_glance_calendar_chip, View.GONE)
                setViewPadding(R.id.ls_glance_calendar_root, pad, pad, pad, pad)
                setTextViewTextSize(R.id.ls_glance_calendar_day, TypedValue.COMPLEX_UNIT_SP, 34f)
            }
        return RemoteViews(
            mapOf(
                SizeF(110f, 1f) to compact,
                SizeF(110f, 150f) to calendarViews(context, event),
            )
        )
    }

    private fun calendarViews(context: Context, event: GlanceEvent?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.ls_glance_calendar)
        views.setOnClickPendingIntent(
            R.id.ls_glance_calendar_root,
            activity(context, 4, calendarAppIntent()),
        )
        when {
            !GlanceData.hasCalendarAccess(context) -> {
                views.setTextViewText(
                    R.id.ls_glance_calendar_title,
                    context.getString(R.string.ls_glance_calendar_access),
                )
                views.setOnClickPendingIntent(
                    R.id.ls_glance_calendar_chip,
                    activity(
                        context,
                        5,
                        Intent(context, GlanceCalendarAccessActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    ),
                )
            }
            event != null -> {
                views.setTextViewText(R.id.ls_glance_calendar_title, event.title)
                views.setTextViewText(
                    R.id.ls_glance_calendar_time,
                    DateUtils.formatDateRange(
                        context,
                        event.begin,
                        event.end,
                        DateUtils.FORMAT_SHOW_TIME,
                    ),
                )
                views.setViewVisibility(R.id.ls_glance_calendar_time, View.VISIBLE)
                views.setOnClickPendingIntent(
                    R.id.ls_glance_calendar_chip,
                    activity(context, 6, eventIntent(event)),
                )
            }
        }
        return views
    }

    private fun buildGlance(
        context: Context,
        weather: GlanceWeather?,
        event: GlanceEvent?,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.ls_glance_widget)
        val secondary = ColorUtils.setAlphaComponent(textColor, 0xCC)
        views.setTextColor(R.id.ls_glance_date, textColor)
        views.setOnClickPendingIntent(R.id.ls_glance_date, activity(context, 0, calendarAppIntent()))

        views.setViewVisibility(R.id.ls_glance_weather, if (weather != null) View.VISIBLE else View.GONE)
        if (weather != null) {
            views.setImageViewBitmap(R.id.ls_glance_weather_icon, weather.icon)
            views.setTextViewText(
                R.id.ls_glance_weather_temp,
                context.getString(R.string.ls_glance_temp, weather.temperature),
            )
            views.setTextColor(R.id.ls_glance_weather_temp, secondary)
            views.setOnClickPendingIntent(
                R.id.ls_glance_weather,
                activity(context, 1, weatherIntent(context)),
            )
        }

        views.setViewVisibility(R.id.ls_glance_event, if (event != null) View.VISIBLE else View.GONE)
        if (event != null) {
            views.setTextViewText(R.id.ls_glance_event_text, eventLabel(context, event))
            views.setTextColor(R.id.ls_glance_event_text, secondary)
            views.setColorStateList(
                R.id.ls_glance_event_icon,
                "setImageTintList",
                ColorStateList.valueOf(secondary),
            )
            views.setOnClickPendingIntent(
                R.id.ls_glance_event,
                activity(context, 2, eventIntent(event)),
            )
        }

        views.setViewVisibility(
            R.id.ls_glance_dot,
            if (weather != null && event != null) View.VISIBLE else View.GONE,
        )
        views.setColorStateList(R.id.ls_glance_dot, "setImageTintList", ColorStateList.valueOf(secondary))
        return views
    }

    private fun eventLabel(context: Context, event: GlanceEvent): String {
        val now = System.currentTimeMillis()
        val minutes = ((event.begin - now) / 60_000L).toInt()
        return when {
            event.begin <= now -> context.getString(R.string.ls_glance_event_now, event.title)
            minutes < 60 ->
                context.getString(R.string.ls_glance_event_in, event.title, maxOf(minutes, 1))
            else ->
                context.getString(
                    R.string.ls_glance_event_at,
                    event.title,
                    DateFormat.getTimeFormat(context).format(event.begin),
                )
        }
    }

    private fun calendarAppIntent(): Intent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun weatherIntent(context: Context): Intent =
        OmniJawsClient.get().getWeatherActivityIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun eventIntent(event: GlanceEvent): Intent =
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun activity(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
