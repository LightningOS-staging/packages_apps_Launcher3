/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.quickstep.views

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CardPose {
    var x = 0f
    var y = 0f
    var scale = 1f
    var rotation = 0f
    var rotationX = 0f
    var rotationY = 0f
    var alpha = 1f
    var blur = 0f

    fun reset() {
        x = 0f
        y = 0f
        scale = 1f
        rotation = 0f
        rotationX = 0f
        rotationY = 0f
        alpha = 1f
        blur = 0f
    }

    fun flatten(amount: Float) {
        x *= amount
        y *= amount
        scale = 1f + (scale - 1f) * amount
        rotation *= amount
        rotationX *= amount
        rotationY *= amount
        alpha = 1f + (alpha - 1f) * amount
    }
}

enum class RecentsStyle(val key: String) {
    CAROUSEL("carousel"),
    CARD_STACK("card_stack"),
    GRID("grid"),
    VERTICAL_LIST("vertical_list"),
    COVER_FLOW("cover_flow"),
    CUBE("cube"),
    WHEEL("wheel"),
    FAN("fan"),
    CYLINDER("cylinder"),
    TUNNEL("tunnel"),
    STAGGERED("staggered"),
    FLIP_BOOK("flip_book"),
    SLANT("slant"),
    WAVE("wave");

    val isSpatial
        get() = this != CAROUSEL && this != CARD_STACK

    fun priority(offset: Float, older: Float) =
        if (this == TUNNEL || this == FLIP_BOOK) -older else -abs(offset)

    fun pose(
        offset: Float,
        older: Float,
        index: Int,
        width: Float,
        height: Float,
        spacing: Float,
        out: CardPose,
    ) {
        if (this == CAROUSEL || width <= 0f || height <= 0f) return
        if (this == CARD_STACK) {
            if (offset < 0) {
                val behind = (-offset).coerceAtMost(3f)
                out.x = -offset * spacing * (1 - STACK_SPACING)
                out.scale = 1f - behind * STACK_SHRINK
                out.alpha = (3f + offset).coerceIn(0f, 1f)
            }
            return
        }
        val c = offset.coerceIn(-3f, 3f)
        val e = older.coerceIn(-3f, 3f)
        val camera = CAMERA * width
        var x = 0f
        var y = 0f
        var z = 0f
        var scale = 1f
        var alpha = (3f - abs(offset)).coerceIn(0f, 1f)
        when (this) {
            CAROUSEL, CARD_STACK -> {}
            GRID -> {
                val scrolled = (index - older - 1f).coerceAtLeast(1f) - 1f
                val page = (scrolled / 2f).toInt()
                val top = page + (scrolled - 2 * page - 1f).coerceAtLeast(0f)
                val rowOffset = index / 2 - top - 0.5f
                x = (if (index % 2 == 0) -0.26f else 0.26f) * width
                y = rowOffset * 0.5f * height
                scale = 0.46f
                alpha = (1.5f - abs(rowOffset)).coerceIn(0f, 1f)
            }
            VERTICAL_LIST -> {
                y = c * 0.34f * height
                scale = 0.32f
                alpha = ((1.5f - abs(offset)) * 2f).coerceIn(0f, 1f)
            }
            COVER_FLOW -> {
                val side = c.coerceIn(-1f, 1f)
                x = c * 0.59f * width
                z = -0.73f * width * abs(side)
                out.rotationY = -55f * side
            }
            CUBE -> {
                val angle = (c * 90f).coerceIn(-90f, 90f)
                x = 0.5f * width * (c + sinDeg(angle))
                z = 0.5f * width * (cosDeg(angle) - 1f)
                out.rotationY = angle
                alpha = (1.6f - abs(c)).coerceIn(0f, 1f)
            }
            WHEEL -> {
                val angle = c * 24f
                x = 0.955f * height * sinDeg(angle)
                y = 0.955f * height * (1f - cosDeg(angle))
                out.rotation = angle
            }
            FAN -> {
                x = c * 0.118f * width
                y = abs(c) * 0.027f * height
                out.rotation = c * 11f
            }
            CYLINDER -> {
                val angle = c * 42f
                x = 1.364f * width * sinDeg(angle)
                z = 1.364f * width * (cosDeg(angle) - 1f)
                out.rotationY = angle
            }
            TUNNEL -> {
                y = -e * 0.095f * height
                z = -e * 0.86f * width - e.coerceAtMost(0f) * 0.18f * width
                if (e < 0) alpha = (1f + e).coerceIn(0f, 1f)
            }
            STAGGERED -> {
                x = c * 0.78f * width
                y = (if (index % 2 != 0) 0.25f else -0.16f) * height
                scale = 0.68f
            }
            FLIP_BOOK -> {
                if (e < 0) {
                    val turn = (-e).coerceAtMost(1f)
                    val angle = -105f * turn
                    x = 0.5f * width * (cosDeg(angle) - 1f)
                    z = -0.5f * width * sinDeg(angle)
                    out.rotationY = angle
                    alpha = 1f - turn
                } else {
                    x = e * 0.041f * width
                    y = -e * 0.02f * height
                }
            }
            SLANT -> {
                x = c * 0.86f * width
                out.rotationY = -24f
                scale = 0.9f
            }
            WAVE -> {
                x = c * 0.91f * width
                y = sin(c * 1.6f) * 0.205f * height
                out.rotation = c * 5f
                scale = 1f - abs(c).coerceAtMost(2f) * 0.1f
            }
        }
        val depth = camera / (camera - z)
        out.x = x * depth - offset * spacing
        out.y = y * depth
        out.scale = scale * depth
        out.alpha = alpha
    }

    companion object {
        const val CAMERA = 4.5f
        private const val STACK_SPACING = 0.16f
        private const val STACK_SHRINK = 0.07f

        fun of(key: String, cardStack: Boolean) =
            entries.firstOrNull { it.key == key } ?: if (cardStack) CARD_STACK else CAROUSEL

        private fun sinDeg(degrees: Float) = sin(degrees * PI.toFloat() / 180f)

        private fun cosDeg(degrees: Float) = cos(degrees * PI.toFloat() / 180f)
    }
}

enum class RecentsOpenAnim(val key: String) {
    DEFAULT("default"),
    RISE("rise"),
    SPREAD("spread"),
    ZOOM_IN("zoom_in"),
    SWING("swing"),
    DROP("drop");

    fun apply(progress: Float, offset: Float, height: Float, spacing: Float, pose: CardPose) {
        val rest = (1f - progress) * (1f - progress) * (1f - progress)
        when (this) {
            DEFAULT -> {}
            RISE -> pose.y += rest * height * 1.2f
            SPREAD -> {
                pose.x -= rest * offset * spacing * 0.85f
                pose.alpha *= 1f - rest * 0.8f
            }
            ZOOM_IN -> {
                pose.scale *= 1f + rest * 0.5f
                pose.alpha *= 1f - rest
            }
            SWING -> {
                pose.rotationY += rest * 80f
                pose.alpha *= 1f - rest
            }
            DROP -> {
                val bounce = height * 0.055f
                pose.y +=
                    if (progress < DROP_LAND) {
                        val fall = progress / DROP_LAND
                        -height * 1.4f + (height * 1.4f + bounce) * fall * fall
                    } else {
                        bounce * (1f - progress) / (1f - DROP_LAND)
                    }
            }
        }
    }

    companion object {
        private const val DROP_LAND = 0.7f

        fun of(key: String) = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class RecentsCloseAnim(val key: String) {
    FLY_UP("fly_up"),
    SHRINK("shrink"),
    FOLD("fold"),
    FALL("fall"),
    FADE_OUT("fade_out");

    fun apply(dismiss: Float, width: Float, height: Float, pose: CardPose) {
        if (this == FLY_UP || dismiss >= 0f || height <= 0f) return
        val progress = (-dismiss / height).coerceAtMost(1f)
        pose.y -= dismiss
        when (this) {
            FLY_UP -> {}
            SHRINK -> {
                pose.scale *= 1f - progress
                pose.alpha *= 1f - progress
            }
            FOLD -> {
                pose.y -= progress * height * 0.27f
                pose.rotationX += progress * 95f
                pose.alpha *= 1f - progress
            }
            FALL -> {
                pose.x += progress * width * 0.55f
                pose.y += progress * height * 1.6f
                pose.rotation += progress * 38f
            }
            FADE_OUT -> {
                pose.alpha *= 1f - progress
                pose.blur = progress * width * 0.06f
            }
        }
    }

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: FLY_UP
    }
}
