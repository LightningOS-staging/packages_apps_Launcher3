/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.quickstep.views

import android.animation.ValueAnimator
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.anim.AnimatorListeners
import com.android.launcher3.util.RunnableList
import kotlin.math.abs

class RecentsStyleController(private val recentsView: RecentsView<*, *>) {
    private val pose = CardPose()
    private var style = RecentsStyle.CAROUSEL
    private var drawOrder: IntArray? = null
    private var settleAnimator: ValueAnimator? = null

    var settle = 1f
        private set

    private var closeAnim = RecentsCloseAnim.FLY_UP
    private var openAnim = RecentsOpenAnim.DEFAULT
    private var openAnimator: ValueAnimator? = null
    private var openTime = OPEN_TOTAL
    private var openSkipped: TaskView? = null

    val needsStaticTile
        get() = style.isSpatial || closeAnim != RecentsCloseAnim.FLY_UP

    fun touchOrder(): List<TaskView> {
        val views = recentsView.taskViews.toList()
        val order = drawOrder ?: return views
        return order
            .reversed()
            .mapNotNull { recentsView.getChildAt(it) as? TaskView }
            .filter { it.alpha > 0.5f }
    }

    fun isTouchable(taskView: TaskView) =
        drawOrder != null || recentsView.isTaskViewVisible(taskView)

    fun onGestureStart() {
        reset()
        settle = 0f
    }

    fun onGestureEnd(toOverview: Boolean) {
        if (toOverview) {
            animateSettle(1f, SETTLE_DURATION)
            open(recentsView.runningTaskView)
        } else {
            reset()
        }
    }

    fun open(skipped: TaskView? = null) {
        openAnimator?.cancel()
        if (openAnim == RecentsOpenAnim.DEFAULT) return
        openSkipped = skipped
        openTime = 0f
        openAnimator =
            ValueAnimator.ofFloat(0f, OPEN_TOTAL).apply {
                duration = OPEN_TOTAL.toLong()
                interpolator = null
                addUpdateListener {
                    openTime = it.animatedValue as Float
                    update()
                }
                start()
            }
        update()
    }

    fun reset() {
        settleAnimator?.cancel()
        settle = 1f
        openAnimator?.cancel()
        openTime = OPEN_TOTAL
        openSkipped = null
    }

    fun launchFlat(launch: () -> RunnableList?) {
        if (!style.isSpatial || drawOrder == null) {
            launch()
            return
        }
        if (settle < 1f) return
        animateSettle(0f, FLATTEN_DURATION) { if (launch() == null) reset() }
    }

    private fun animateSettle(target: Float, millis: Long, onEnd: (() -> Unit)? = null) {
        settleAnimator?.cancel()
        settleAnimator =
            ValueAnimator.ofFloat(settle, target).apply {
                duration = millis
                addUpdateListener {
                    settle = it.animatedValue as Float
                    update()
                }
                if (onEnd != null) {
                    addListener(AnimatorListeners.forSuccessCallback(Runnable { onEnd() }))
                }
                start()
            }
    }

    val isGrid
        get() = style == RecentsStyle.GRID

    fun refresh() {
        val prefs = LauncherPrefs.get(recentsView.context)
        style =
            RecentsStyle.of(
                prefs.get(LauncherPrefs.RECENTS_STYLE),
                prefs.get(LauncherPrefs.RECENTS_CARD_STACK),
            )
        openAnim = RecentsOpenAnim.of(prefs.get(LauncherPrefs.RECENTS_OPEN_ANIM))
        closeAnim = RecentsCloseAnim.of(prefs.get(LauncherPrefs.RECENTS_CLOSE_ANIM))
    }

    fun update() {
        val handler = recentsView.pagedOrientationHandler
        val enabled =
            !recentsView.showAsGrid() &&
                handler.isLayoutNaturalToLauncher &&
                !recentsView.isSplitSelectionActive
        val spacing =
            (recentsView.mLastComputedTaskSize.width() + recentsView.pageSpacing).toFloat()
        val amount = if (style.isSpatial) recentsView.styleAmount * settle else 1f
        val center = recentsView.scrollX + recentsView.width / 2f
        var index = 0
        for (taskView in recentsView.taskViews) {
            pose.reset()
            if (enabled && spacing > 0) {
                val offset =
                    (taskView.left + taskView.width / 2f + taskView.translationX -
                        taskView.styleTranslationX - center) / spacing
                style.pose(
                    offset,
                    older(offset),
                    index,
                    taskView.width.toFloat(),
                    taskView.height.toFloat(),
                    spacing,
                    pose,
                )
                pose.flatten(amount)
                if (openTime < OPEN_TOTAL && taskView !== openSkipped) {
                    val delay = abs(offset).coerceAtMost(3f) * OPEN_STAGGER
                    openAnim.apply(
                        ((openTime - delay) / OPEN_DURATION).coerceIn(0f, 1f),
                        offset,
                        taskView.height.toFloat(),
                        spacing,
                        pose,
                    )
                }
                if (taskView.isBeingDraggedForDismissal || taskView.isBeingDismissed) {
                    closeAnim.apply(
                        taskView.secondaryDismissTranslationProperty.get(taskView),
                        taskView.width.toFloat(),
                        taskView.height.toFloat(),
                        pose,
                    )
                }
            }
            taskView.applyStylePose(pose)
            index++
        }
        updateDrawOrder(enabled && style.isSpatial && amount > 0, center, spacing)
    }

    fun drawingIndex(childCount: Int, position: Int): Int {
        drawOrder?.let { if (it.size == childCount) return it[position] }
        return if (style == RecentsStyle.CARD_STACK && recentsView.isRtl) {
            childCount - 1 - position
        } else {
            position
        }
    }

    private fun older(offset: Float) = if (recentsView.isRtl) -offset else offset

    private fun updateDrawOrder(active: Boolean, center: Float, spacing: Float) {
        val order =
            if (!active) {
                null
            } else {
                (0 until recentsView.childCount)
                    .sortedBy {
                        val child = recentsView.getChildAt(it)
                        if (child is TaskView) {
                            val offset =
                                (child.left + child.width / 2f + child.translationX -
                                    child.styleTranslationX - center) / spacing
                            style.priority(offset, older(offset))
                        } else {
                            -Float.MAX_VALUE
                        }
                    }
                    .toIntArray()
            }
        if (!order.contentEquals(drawOrder)) {
            drawOrder = order
            recentsView.invalidate()
        }
    }

    private companion object {
        const val SETTLE_DURATION = 300L
        const val FLATTEN_DURATION = 150L
        const val OPEN_DURATION = 520f
        const val OPEN_STAGGER = 40f
        const val OPEN_TOTAL = OPEN_DURATION + 3 * OPEN_STAGGER
    }
}
