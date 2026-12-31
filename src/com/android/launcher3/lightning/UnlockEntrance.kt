/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.lightning

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.view.View
import android.view.animation.PathInterpolator
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.LauncherState
import com.android.launcher3.util.ScreenOnTracker.ScreenOnListener

class UnlockEntrance(private val launcher: Launcher) : ScreenOnListener {

    private class Saved(val view: View) {
        val alpha = view.alpha
        val translationY = view.translationY
        val scaleX = view.scaleX
        val scaleY = view.scaleY
        val rotation = view.rotation

        fun apply(style: String, fraction: Float) {
            val rest = 1f - fraction
            view.alpha = alpha * fraction.coerceIn(0f, 1f)
            when (style) {
                "rise" ->
                    view.translationY =
                        translationY + rest * RISE_DP * view.resources.displayMetrics.density
                "zoom" -> {
                    view.scaleX = scaleX * (1f + 0.7f * rest)
                    view.scaleY = scaleY * (1f + 0.7f * rest)
                }
                "spiral" -> {
                    view.rotation = rotation - 140f * rest
                    view.scaleX = scaleX * (0.2f + 0.8f * fraction)
                    view.scaleY = scaleY * (0.2f + 0.8f * fraction)
                }
            }
        }
    }

    private var saved = emptyList<Saved>()
    private var style = OFF
    private var animator: ValueAnimator? = null

    override fun onScreenOnChanged(isOn: Boolean) {
        if (!isOn) prepare() else playIfUnlocked()
    }

    override fun onUserPresent() = play()

    fun playIfUnlocked() {
        val keyguard = launcher.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked != true) play()
    }

    private fun prepare() {
        animator?.cancel()
        restore()
        style = LauncherPrefs.get(launcher).get(LauncherPrefs.UNLOCK_ENTRANCE)
        if (style == OFF || !launcher.isInState(LauncherState.NORMAL)) return
        val workspace = launcher.workspace
        val page = workspace.getChildAt(workspace.currentPage) as? CellLayout ?: return
        val icons = page.shortcutsAndWidgets
        saved = (0 until icons.childCount).map { Saved(icons.getChildAt(it)) }
        saved.forEach { it.apply(style, 0f) }
    }

    private fun play() {
        if (saved.isEmpty() || animator != null) return
        val interpolator = PathInterpolator(0.2f, 0.9f, 0.2f, 1.1f)
        val total = DURATION + STAGGER * saved.size
        animator =
            ValueAnimator.ofFloat(0f, total).apply {
                duration = total.toLong()
                setInterpolator(null)
                addUpdateListener {
                    val time = it.animatedValue as Float
                    saved.forEachIndexed { index, item ->
                        val progress = ((time - index * STAGGER) / DURATION).coerceIn(0f, 1f)
                        item.apply(style, interpolator.getInterpolation(progress))
                    }
                }
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            animator = null
                            restore()
                        }
                    }
                )
                start()
            }
    }

    private fun restore() {
        saved.forEach { it.apply(style, 1f) }
        saved = emptyList()
    }

    private companion object {
        const val OFF = "off"
        const val DURATION = 480f
        const val STAGGER = 45f
        const val RISE_DP = 60f
    }
}
