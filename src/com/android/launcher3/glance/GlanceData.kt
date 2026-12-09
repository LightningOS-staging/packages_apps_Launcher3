/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.CalendarContract
import android.text.format.DateUtils
import com.android.internal.util.android.OmniJawsClient

data class GlanceWeather(
    val temperature: String,
    val high: String?,
    val low: String?,
    val icon: Bitmap?,
)

data class GlanceEvent(val id: Long, val title: String, val begin: Long, val end: Long)

object GlanceData {

    fun hasCalendarAccess(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun loadWeather(context: Context, iconSize: Int): GlanceWeather? {
        val client = OmniJawsClient.get()
        if (!client.isOmniJawsEnabled(context)) return null
        client.queryWeather(context)
        val info = client.weatherInfo ?: return null
        val today = info.forecasts?.firstOrNull()
        val icon =
            client.getWeatherConditionImage(context, info.conditionCode)?.let { drawable ->
                Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888).also {
                    drawable.setBounds(0, 0, iconSize, iconSize)
                    drawable.draw(Canvas(it))
                }
            }
        return GlanceWeather(info.temp, today?.high, today?.low, icon)
    }

    fun loadNextEvent(context: Context): GlanceEvent? {
        if (!hasCalendarAccess(context)) return null
        val now = System.currentTimeMillis()
        val endOfDay = DateUtils.DAY_IN_MILLIS + startOfDay(now)
        val uri =
            CalendarContract.Instances.CONTENT_URI.buildUpon()
                .also {
                    ContentUris.appendId(it, now)
                    ContentUris.appendId(it, endOfDay)
                }
                .build()
        val projection =
            arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
            )
        val selection =
            "${CalendarContract.Instances.ALL_DAY} = 0 AND " +
                "${CalendarContract.Instances.VISIBLE} = 1 AND " +
                "${CalendarContract.Instances.END} > ?"
        return try {
            context.contentResolver
                .query(uri, projection, selection, arrayOf(now.toString()),
                    "${CalendarContract.Instances.BEGIN} ASC")
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return null
                    GlanceEvent(
                        cursor.getLong(0),
                        cursor.getString(1).orEmpty(),
                        cursor.getLong(2),
                        cursor.getLong(3),
                    )
                }
        } catch (e: SecurityException) {
            null
        }
    }

    private fun startOfDay(time: Long): Long =
        java.util.Calendar.getInstance()
            .apply {
                timeInMillis = time
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            .timeInMillis
}
