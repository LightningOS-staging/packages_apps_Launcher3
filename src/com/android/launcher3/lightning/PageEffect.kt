/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.lightning

import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object PageEffect {
    private const val CAMERA_DP = 8000f
    private const val WAVE_HEIGHT = 0.08f

    @JvmStatic
    fun apply(page: View, progress: Float, effect: String, spacing: Int) {
        if (effect == "slide") return
        val p = progress.coerceIn(-1f, 1f)
        val distance = (page.width + spacing).toFloat()
        var x = 0f
        var y = 0f
        var scale = 1f
        var rotation = 0f
        var rotationY = 0f
        var alpha = 1f
        page.resetPivot()
        if (p != 0f) {
            when (effect) {
                "cube" -> {
                    page.pivotX = if (p < 0) 0f else page.width.toFloat()
                    rotationY = -90f * p
                }
                "flip" -> {
                    x = p * distance
                    rotationY = -180f * p
                    alpha = if (abs(p) < 0.5f) 1f else 0f
                }
                "wave" -> {
                    y = sin(abs(p) * PI.toFloat()) * page.height * WAVE_HEIGHT
                    rotation = -8f * p
                }
                "fade" -> {
                    x = p * distance
                    scale = 1f - 0.08f * abs(p)
                    alpha = 1f - abs(p)
                }
            }
        }
        page.cameraDistance = CAMERA_DP * page.resources.displayMetrics.density
        page.translationX = x
        page.translationY = y
        page.scaleX = scale
        page.scaleY = scale
        page.rotation = rotation
        page.rotationY = rotationY
        page.transitionAlpha = alpha
    }
}
