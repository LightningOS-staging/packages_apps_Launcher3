/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.folder

import android.annotation.SuppressLint
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.android.internal.lightning.LightningMaterial
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@SuppressLint("ViewConstructor")
class RadialFolder
private constructor(
    private val launcher: Launcher,
    private val folder: Folder,
    private val apps: List<WorkspaceItemInfo>,
    private val style: String,
) : AbstractFloatingView(launcher, null) {
    private val canvas = FrameLayout(launcher)
    private val band = View(launcher)
    private val controls = LinearLayout(launcher)
    private val tiles = ArrayList<BubbleTextView>()
    private val slop = ViewConfiguration.get(launcher).scaledTouchSlop
    private val speed = LauncherPrefs.get(launcher).get(LauncherPrefs.FOLDER_FLICK_SPEED)
    private val distance = LauncherPrefs.get(launcher).get(LauncherPrefs.FOLDER_FLICK_DISTANCE)
    private val haptics = LauncherPrefs.get(launcher).get(LauncherPrefs.FOLDER_HAPTICS)
    private val iconSize = launcher.deviceProfile.workspaceProfile.iconSizePx
    private val cell = iconSize + dp(8f)
    private val scale =
        when (LauncherPrefs.get(launcher).get(LauncherPrefs.FOLDER_POPUP_SIZE)) {
            "small" -> 0.85f
            "large" -> 1.15f
            else -> 1f
        }
    private var fling: SpringAnimation? = null
    private var tracker: VelocityTracker? = null
    private var offset = 0f
    private var lastTick = 0
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false
    private var centerX = 0f
    private var centerY = 0f
    private var radius = 0f
    private var spacing = 0f

    private fun build(anchor: View) {
        addView(canvas, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        canvas.addView(band)
        val inflater = LayoutInflater.from(context)
        for (app in apps) {
            val tile = inflater.inflate(R.layout.app_icon, canvas, false) as BubbleTextView
            tile.setCenterVertically(false)
            tile.applyFromWorkspaceItem(app)
            tile.text = null
            tile.compoundDrawablePadding = 0
            tile.setPadding(0, (cell - iconSize) / 2, 0, 0)
            tile.applyDotState(app, false)
            tile.setOnClickListener(launcher.itemOnClickListener)
            tiles.add(tile)
            canvas.addView(tile, FrameLayout.LayoutParams(cell, cell))
        }

        val material = LightningMaterial.get(context)
        val color =
            material.color(
                context,
                context.getColor(R.color.materialColorSurfaceContainerHigh),
                LightningMaterial.isBlurAvailable(context),
            )
        addControl("\u2039", R.string.ls_folder_turn_left) { spinTo(Math.round(offset) - 1f, 0f) }
        addControl("\u25A6", R.string.ls_folder_show_grid) {
            close(false)
            folder.animateOpen()
        }
        addControl("\u203A", R.string.ls_folder_turn_right) { spinTo(Math.round(offset) + 1f, 0f) }
        controls.background = shape(color, dp(22f).toFloat())
        canvas.addView(
            controls,
            FrameLayout.LayoutParams(dp(132f), dp(44f), Gravity.TOP or Gravity.LEFT),
        )

        val dragLayer = launcher.dragLayer
        val icon = Rect()
        dragLayer.getDescendantRectRelativeToSelf(anchor, icon)
        val insets = dragLayer.insets
        val width = dragLayer.width.toFloat()
        val pad = dp(8f)
        radius = min(dp(if (style == ARC) 118f else 108f) * scale, width / 2 - cell / 2 - pad)
        spacing = min(dp(60f) * scale, (width - dp(32f) - cell) / (FAN - 1))
        val halfBand = cell / 2f + dp(16f)
        val bandHeight =
            when (style) {
                CIRCULAR -> 2 * (radius + halfBand)
                ARC -> radius * (1 - cos(2 * ARC_STEP)) + 2 * halfBand
                else -> 2 * halfBand
            }
        val bandWidth =
            when (style) {
                CIRCULAR -> bandHeight
                ARC -> 2 * (radius * sin(2 * ARC_STEP) + halfBand)
                else -> width - dp(32f)
            }.coerceAtMost(width - 2 * pad)
        val below = if (style == CIRCULAR) 0 else dp(56f)
        val minTop = insets.top + pad.toFloat()
        val maxTop = dragLayer.height - insets.bottom - pad - bandHeight - below
        val top = (icon.exactCenterY() - bandHeight / 2).coerceIn(minTop, max(minTop, maxTop))
        centerX = width / 2
        centerY =
            when (style) {
                ARC -> top + halfBand + radius
                else -> top + bandHeight / 2
            }

        val box =
            if (style == ARC) {
                val big = bandWidth / 2
                val small = dp(40f).toFloat()
                shape(color, 0f).apply {
                    cornerRadii = floatArrayOf(big, big, big, big, small, small, small, small)
                }
            } else {
                shape(color, bandHeight / 2)
            }
        band.background = box
        band.layoutParams = FrameLayout.LayoutParams(bandWidth.roundToInt(), bandHeight.roundToInt())
        band.translationX = centerX - bandWidth / 2
        band.translationY = top
        controls.translationX = centerX - dp(132f) / 2
        controls.translationY =
            if (style == CIRCULAR) centerY - dp(22f) else top + bandHeight + pad
        place()
    }

    private fun addControl(label: String, description: Int, action: () -> Unit) {
        val button = TextView(context)
        button.text = label
        button.textSize = 22f
        button.gravity = Gravity.CENTER
        button.setTextColor(context.getColor(R.color.materialColorOnSurface))
        button.contentDescription = context.getString(description)
        button.setOnClickListener { action() }
        controls.addView(button, LinearLayout.LayoutParams(dp(44f), dp(44f)))
    }

    private fun shape(color: Int, corner: Float) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = corner
        }

    private fun place() {
        val count = tiles.size
        val shown = if (style == CIRCULAR) min(count, RING) else min(count, FAN)
        tiles.forEachIndexed { index, tile ->
            var slot = (index - offset + 0.5f).mod(count.toFloat()) - 0.5f
            val alpha = min(slot + 1f, shown - slot).coerceIn(0f, 1f)
            if (style == CIRCULAR && count <= RING) slot = (index - offset).mod(count.toFloat())
            val x: Float
            val y: Float
            when (style) {
                CIRCULAR -> {
                    val angle = slot * 2 * PI.toFloat() / shown
                    x = centerX + radius * sin(angle)
                    y = centerY - radius * cos(angle)
                }
                ARC -> {
                    val angle = (slot - (shown - 1) / 2f) * ARC_STEP
                    x = centerX + radius * sin(angle)
                    y = centerY - radius * cos(angle)
                }
                else -> {
                    x = centerX + (slot - (shown - 1) / 2f) * spacing
                    val lift = if (shown > 1) sin(PI.toFloat() * slot / (shown - 1)) else 0f
                    y = centerY - max(0f, lift) * dp(14f)
                }
            }
            val visible = if (style == CIRCULAR && count <= RING) 1f else alpha
            tile.translationX = x - cell / 2f
            tile.translationY = y - cell / 2f
            tile.alpha = visible
            tile.visibility = if (visible > 0f) View.VISIBLE else View.INVISIBLE
        }
        val tick = Math.round(offset)
        if (tick != lastTick) {
            lastTick = tick
            if (haptics) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    private fun spinTo(target: Float, velocity: Float) {
        fling?.cancel()
        fling =
            SpringAnimation(FloatValueHolder(offset)).apply {
                spring =
                    SpringForce(target)
                        .setStiffness(20f + speed * 4f)
                        .setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY)
                minimumVisibleChange = 0.002f
                setStartVelocity(velocity)
                addUpdateListener { _, value, _ ->
                    offset = value
                    place()
                }
                start()
            }
    }

    override fun onControllerInterceptTouchEvent(ev: MotionEvent) = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP && !dragging) close(true)
        return true
    }

    private var seen = 0L

    private fun track(ev: MotionEvent) {
        val stamp = ev.eventTime * 8 + ev.actionMasked
        if (stamp == seen) return
        seen = stamp
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fling?.cancel()
                dragging = false
                downX = ev.x
                lastX = ev.x
                tracker?.recycle()
                tracker = VelocityTracker.obtain()
                tracker?.addMovement(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(ev)
                if (!dragging && abs(ev.x - downX) > slop) {
                    dragging = true
                    lastX = ev.x
                }
                if (dragging) {
                    offset -= (ev.x - lastX) / spacing
                    lastX = ev.x
                    place()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    tracker?.computeCurrentVelocity(1000)
                    val velocity = -(tracker?.xVelocity ?: 0f) / spacing
                    val target = Math.round(offset + velocity * distance / 500f).toFloat()
                    spinTo(target, velocity)
                }
                tracker?.recycle()
                tracker = null
            }
        }
    }

    private fun blur(on: Boolean) {
        val effect =
            if (on) {
                val size = dp(16f).toFloat()
                RenderEffect.createBlurEffect(size, size, Shader.TileMode.CLAMP)
            } else {
                null
            }
        launcher.workspace.setRenderEffect(effect)
        launcher.hotseat.setRenderEffect(effect)
    }

    private fun open() {
        val params =
            BaseDragLayer.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        params.ignoreInsets = true
        launcher.dragLayer.addView(this, params)
        mIsOpen = true
        if (LauncherPrefs.get(context).get(LauncherPrefs.FOLDER_BACKGROUND_BLUR)) blur(true)
        alpha = 0f
        scaleX = 0.92f
        scaleY = 0.92f
        pivotX = centerX
        pivotY = centerY
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start()
        announceAccessibilityChanges()
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        mIsOpen = false
        fling?.cancel()
        blur(false)
        val remove = Runnable { launcher.dragLayer.removeView(this) }
        if (animate) {
            animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(150)
                .withEndAction(remove).start()
        } else {
            remove.run()
        }
    }

    override fun isOfType(type: Int) = type and TYPE_RADIAL_FOLDER != 0

    override fun getAccessibilityTarget(): android.util.Pair<View, String> =
        android.util.Pair.create(this, folder.mInfo.title?.toString().orEmpty())

    private fun dp(value: Float) = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val CIRCULAR = "circular"
        private const val ARC = "arc"
        private const val GRID = "grid"
        private const val RING = 9
        private const val FAN = 5
        private val ARC_STEP = (36 * PI / 180).toFloat()

        @JvmStatic
        fun show(anchor: View, folder: Folder): Boolean {
            val context: Any? = (anchor as? FolderIcon)?.mActivity
            val launcher = context as? Launcher ?: return false
            val style = LauncherPrefs.get(launcher).get(LauncherPrefs.FOLDER_POPUP_STYLE)
            if (style == GRID) return false
            val contents = folder.mInfo.getContents()
            val apps = contents.filterIsInstance<WorkspaceItemInfo>()
            if (apps.isEmpty() || apps.size != contents.size) return false
            AbstractFloatingView.closeAllOpenViews(launcher)
            val view = RadialFolder(launcher, folder, apps, style)
            view.build(anchor)
            view.open()
            return true
        }
    }
}
