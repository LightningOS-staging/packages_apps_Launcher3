/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.glance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import java.time.LocalDate
import kotlin.math.abs

object GlanceCards {

    private const val PREFS = "ls_countdown"

    private var appContext: Context? = null
    private var watched: MediaController? = null

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener {
            appContext?.let {
                watchCurrent(it)
                GlanceUpdater.refresh(it)
            }
        }

    private val controllerCallback =
        object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                appContext?.let { GlanceUpdater.refresh(it) }
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                appContext?.let { GlanceUpdater.refresh(it) }
            }
        }

    fun start(context: Context) {
        appContext = context
        try {
            sessions(context)
                .addOnActiveSessionsChangedListener(sessionsListener, null, MAIN_EXECUTOR.handler)
        } catch (e: SecurityException) {
            return
        }
        watchCurrent(context)
    }

    fun stop(context: Context) {
        sessions(context).removeOnActiveSessionsChangedListener(sessionsListener)
        watched?.unregisterCallback(controllerCallback)
        watched = null
    }

    private fun sessions(context: Context) =
        context.getSystemService(MediaSessionManager::class.java)

    private fun current(context: Context): MediaController? =
        try {
            val active = sessions(context).getActiveSessions(null)
            active.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: active.firstOrNull()
        } catch (e: SecurityException) {
            null
        }

    private fun watchCurrent(context: Context) {
        watched?.unregisterCallback(controllerCallback)
        watched = current(context)
        watched?.registerCallback(controllerCallback, MAIN_EXECUTOR.handler)
    }

    fun update(context: Context, manager: AppWidgetManager) {
        val music = manager.getAppWidgetIds(ComponentName(context, GlanceMusicProvider::class.java))
        if (music.isNotEmpty()) manager.updateAppWidget(music, buildMusic(context))
        val countdowns =
            manager.getAppWidgetIds(ComponentName(context, GlanceCountdownProvider::class.java))
        for (id in countdowns) manager.updateAppWidget(id, buildCountdown(context, id))
    }

    fun saveCountdown(context: Context, id: Int, title: String, date: LocalDate) {
        prefs(context).edit().putString("title_$id", title).putLong("day_$id", date.toEpochDay()).apply()
    }

    fun removeCountdowns(context: Context, ids: IntArray) {
        val editor = prefs(context).edit()
        for (id in ids) editor.remove("title_$id").remove("day_$id")
        editor.apply()
    }

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun buildCountdown(context: Context, id: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.ls_glance_countdown)
        val setup =
            Intent(context, GlanceCountdownActivity::class.java)
                .setData(Uri.parse("countdown:$id"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        views.setOnClickPendingIntent(
            R.id.ls_glance_countdown_root,
            PendingIntent.getActivity(context, 0, setup, PendingIntent.FLAG_IMMUTABLE),
        )
        val prefs = prefs(context)
        if (!prefs.contains("day_$id")) return views
        val left = prefs.getLong("day_$id", 0) - LocalDate.now().toEpochDay()
        views.setTextViewText(R.id.ls_glance_countdown_title, prefs.getString("title_$id", ""))
        views.setTextViewText(R.id.ls_glance_countdown_number, abs(left).toString())
        views.setTextViewText(
            R.id.ls_glance_countdown_caption,
            context.getString(
                when {
                    left > 0 -> R.string.ls_countdown_days
                    left < 0 -> R.string.ls_countdown_past
                    else -> R.string.ls_countdown_today
                }
            ),
        )
        return views
    }

    private fun buildMusic(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.ls_glance_music)
        views.setOnClickPendingIntent(
            R.id.ls_glance_music_previous,
            key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS),
        )
        views.setOnClickPendingIntent(
            R.id.ls_glance_music_play,
            key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
        )
        views.setOnClickPendingIntent(
            R.id.ls_glance_music_next,
            key(context, KeyEvent.KEYCODE_MEDIA_NEXT),
        )
        val controller = current(context) ?: return views
        val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        views.setImageViewResource(
            R.id.ls_glance_music_play,
            if (playing) R.drawable.ic_ls_music_pause else R.drawable.ic_ls_music_play,
        )
        controller.sessionActivity?.let {
            views.setOnClickPendingIntent(R.id.ls_glance_music_root, it)
        }
        val metadata = controller.metadata ?: return views
        views.setTextViewText(
            R.id.ls_glance_music_title,
            metadata.getText(MediaMetadata.METADATA_KEY_TITLE),
        )
        views.setTextViewText(
            R.id.ls_glance_music_artist,
            metadata.getText(MediaMetadata.METADATA_KEY_ARTIST),
        )
        val art =
            metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (art != null) {
            val size = (58 * context.resources.displayMetrics.density).toInt()
            views.setImageViewBitmap(
                R.id.ls_glance_music_art,
                Bitmap.createScaledBitmap(art, size, size, true),
            )
            views.setViewVisibility(R.id.ls_glance_music_art, View.VISIBLE)
        }
        return views
    }

    private fun key(context: Context, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, GlanceMusicKeyReceiver::class.java).putExtra(Intent.EXTRA_KEY_EVENT, code),
            PendingIntent.FLAG_IMMUTABLE,
        )
}

class GlanceMusicKeyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getIntExtra(Intent.EXTRA_KEY_EVENT, 0)
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}
