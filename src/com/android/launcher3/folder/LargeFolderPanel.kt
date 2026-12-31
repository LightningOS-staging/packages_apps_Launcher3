/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.folder

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import com.android.internal.lightning.LightningMaterial
import com.android.launcher3.BubbleTextView
import com.android.launcher3.CellLayout
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import kotlin.math.min
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor")
class LargeFolderPanel(private val icon: FolderIcon) : FrameLayout(icon.context) {
    private val tiles = ArrayList<View>()
    private val box = GradientDrawable()
    private var side = 0

    init {
        setBackground(box)
        layoutParams = LayoutParams(0, 0, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
    }

    fun bind() {
        removeAllViews()
        tiles.clear()
        val contents = icon.mInfo.getContents()
        val apps = contents.filterIsInstance<WorkspaceItemInfo>()
        val shown =
            if (apps.size == contents.size && apps.size <= TILES) apps else apps.take(TILES - 1)
        val inflater = LayoutInflater.from(context)
        for (app in shown) {
            val tile = inflater.inflate(R.layout.app_icon, this, false) as BubbleTextView
            tile.setCenterVertically(false)
            tile.applyFromWorkspaceItem(app)
            tile.text = null
            tile.compoundDrawablePadding = 0
            tile.setOnClickListener {
                if (icon.mInfo.hasOption(FolderInfo.FLAG_LOCKED)) icon.performClick()
                else icon.mActivity.itemOnClickListener.onClick(it)
            }
            tile.setOnLongClickListener { icon.performLongClick() }
            tile.verifyHighRes()
            add(tile)
        }
        if (contents.size > shown.size) {
            val more = moreTile(apps.drop(shown.size).take(TILES), contents.size - shown.size)
            more.setOnClickListener { icon.performClick() }
            more.setOnLongClickListener { icon.performLongClick() }
            add(more)
        }
        applyColor()
        place()
    }

    private fun moreTile(rest: List<WorkspaceItemInfo>, count: Int): View {
        val label = context.getString(R.string.ls_folder_more, count)
        if (rest.isEmpty()) {
            return TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 18f
                setTextColor(context.getColor(R.color.materialColorOnSurface))
            }
        }
        val size = icon.mActivity.deviceProfile.workspaceProfile.iconSizePx
        val mini = (size * MINI).roundToInt()
        val corners =
            intArrayOf(
                Gravity.TOP or Gravity.LEFT,
                Gravity.TOP or Gravity.RIGHT,
                Gravity.BOTTOM or Gravity.LEFT,
                Gravity.BOTTOM or Gravity.RIGHT,
            )
        val cluster = FrameLayout(context)
        rest.forEachIndexed { index, app ->
            val image = ImageView(context)
            image.setImageDrawable(app.newIcon(context))
            cluster.addView(image, LayoutParams(mini, mini, corners[index]))
        }
        return FrameLayout(context).apply {
            contentDescription = label
            addView(cluster, LayoutParams(size, size, Gravity.CENTER))
        }
    }

    private fun add(tile: View) {
        tiles.add(tile)
        addView(tile)
    }

    fun fit(width: Int, height: Int) {
        val label = icon.mFolderName
        val labelHeight =
            if (label.shouldShowLabel()) {
                val metrics = label.paint.fontMetrics
                (metrics.bottom - metrics.top).roundToInt() + dp(LABEL_GAP_DP)
            } else {
                0
            }
        val newSide = (min(width, height - labelHeight) - 2 * dp(MARGIN_DP)).coerceAtLeast(0)
        val top = ((height - newSide - labelHeight) / 2).coerceAtLeast(0)
        (label.layoutParams as LayoutParams).topMargin = top + newSide + dp(LABEL_GAP_DP)
        val params = layoutParams as LayoutParams
        params.width = newSide
        params.height = newSide
        params.topMargin = top
        if (newSide != side) {
            side = newSide
            box.cornerRadius = side * CORNER
            place()
        }
    }

    private fun place() {
        if (side == 0) return
        val cell = side / 2
        val iconSize = icon.mActivity.deviceProfile.workspaceProfile.iconSizePx
        tiles.forEachIndexed { index, tile ->
            val params = LayoutParams(cell, cell)
            params.leftMargin = (index % 2) * cell
            params.topMargin = (index / 2) * cell
            tile.layoutParams = params
            if (tile is BubbleTextView) {
                tile.setPadding(0, ((cell - iconSize) / 2).coerceAtLeast(0), 0, 0)
            }
        }
    }

    fun refreshDots() {
        for (tile in tiles) {
            if (tile is BubbleTextView) {
                tile.applyDotState(tile.tag as WorkspaceItemInfo, true)
            }
        }
    }

    private fun applyColor() {
        val material = LightningMaterial.get(context)
        val tone = icon.mInfo.tone
        val base =
            if (tone == 0) {
                val attrs = context.theme.obtainStyledAttributes(R.styleable.FolderIconPreview)
                val color = attrs.getColor(R.styleable.FolderIconPreview_folderPreviewColor, 0)
                attrs.recycle()
                color
            } else {
                val tones = resources.obtainTypedArray(R.array.ls_folder_tone_bg)
                val color = tones.getColor(min(tone, tones.length() - 1), 0)
                tones.recycle()
                color
            }
        box.setColor(
            material.color(context, base, LightningMaterial.isBlurAvailable(context))
        )
        if (!material.isStock) {
            box.setStroke(
                (material.rimWidthDp() * resources.displayMetrics.density).roundToInt(),
                material.rimColors(context)[0],
            )
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val TILES = 4
        private const val SPAN = 2
        private const val MARGIN_DP = 4
        private const val LABEL_GAP_DP = 4
        private const val CORNER = 0.2f
        private const val MINI = 0.45f

        @JvmStatic
        fun isLarge(info: FolderInfo) =
            info.container == CONTAINER_DESKTOP && info.spanX == SPAN && info.spanY == SPAN

        fun toggleSize(icon: FolderIcon) {
            val info = icon.mInfo
            val layout = icon.parent?.parent as? CellLayout ?: return
            val params = icon.layoutParams as CellLayoutLayoutParams
            val span = if (isLarge(info)) 1 else SPAN
            val x = params.cellX
            val y = params.cellY
            layout.markCellsAsUnoccupiedForView(icon)
            var cell: IntArray? =
                listOf(x to y, x - 1 to y, x to y - 1, x - 1 to y - 1)
                    .firstOrNull { layout.isRegionVacant(it.first, it.second, span, span) }
                    ?.let { intArrayOf(it.first, it.second) }
            if (cell == null) {
                val found = IntArray(2)
                if (layout.findCellForSpan(found, span, span)) cell = found
            }
            if (cell == null) {
                layout.markCellsAsOccupiedForView(icon)
                Toast.makeText(icon.context, R.string.ls_folder_no_room, Toast.LENGTH_SHORT).show()
                return
            }
            params.cellX = cell[0]
            params.cellY = cell[1]
            params.cellHSpan = span
            params.cellVSpan = span
            icon.mActivity.modelWriter.modifyItemInDatabase(
                info,
                info.container,
                info.screenId,
                cell[0],
                cell[1],
                span,
                span,
            )
            layout.markCellsAsOccupiedForView(icon)
            icon.syncLargeFolder()
            icon.requestLayout()
            icon.invalidate()
        }

        fun nextColor(icon: FolderIcon) {
            val tones = icon.resources.obtainTypedArray(R.array.ls_folder_tone_bg)
            val count = tones.length()
            tones.recycle()
            icon.mInfo.setTone((icon.mInfo.tone + 1) % count, icon.mActivity.modelWriter)
            icon.syncLargeFolder()
        }
    }
}
