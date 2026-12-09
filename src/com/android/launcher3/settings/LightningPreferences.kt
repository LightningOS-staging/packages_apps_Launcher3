/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.PathParser
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.launcher3.R
import com.android.launcher3.shapes.ShapesProvider

private fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

private fun Context.dp(value: Float) =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

private fun shapePath(key: String): String =
    (ShapesProvider.iconShapes.firstOrNull { it.key == key } ?: ShapesProvider.iconShapes[0])
        .pathString

private fun shapeDrawable(path: String, color: Int): Drawable =
    ShapeDrawable(PathShape(PathParser.createPathFromPathData(path), 100f, 100f)).apply {
        paint.color = color
    }

private fun roundRect(color: Int, radius: Float) =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

private fun toneColors(context: Context, array: Int): IntArray {
    val typed = context.resources.obtainTypedArray(array)
    val colors = IntArray(typed.length()) { typed.getColor(it, 0) }
    typed.recycle()
    return colors
}

class LsHeroPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.ls_settings_hero
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val clover = shapePath(ShapesProvider.CLOVER_KEY)
        val color = context.getColor(R.color.materialColorTertiary)
        holder.findViewById(R.id.ls_hero_shape)!!.background = shapeDrawable(clover, color)
        holder.findViewById(R.id.ls_hero_icon)!!.background = shapeDrawable(clover, color)
        holder.findViewById(R.id.ls_hero_back)!!.setOnClickListener {
            context.findActivity()?.finish()
        }
    }
}

class LsSectionPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.ls_settings_section
        isSelectable = false
    }
}

class LsRowPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private val chip: CharSequence?

    init {
        layoutResource = R.layout.ls_settings_row
        val a = context.obtainStyledAttributes(attrs, R.styleable.LsRowPreference)
        chip = a.getText(R.styleable.LsRowPreference_lsChip)
        a.recycle()
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val rows = parent?.let { p -> (0 until p.preferenceCount).map(p::getPreference) }
            ?.filter { it is LsRowPreference && it.isVisible }
            .orEmpty()
        val index = rows.indexOf(this).coerceAtLeast(0)
        val big = context.dp(28f)
        val small = context.dp(8f)
        val top = if (index == 0) big else small
        val bottom = if (index == rows.size - 1) big else small
        holder.findViewById(R.id.ls_row)!!.background =
            GradientDrawable().apply {
                setColor(context.getColor(R.color.materialColorSurfaceContainer))
                cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            }
        val bg = toneColors(context, R.array.ls_folder_tone_bg)
        val on = toneColors(context, R.array.ls_folder_tone_on)
        val icon = holder.findViewById(android.R.id.icon) as ImageView
        icon.background =
            roundRect(bg[index % bg.size], context.dp(if (index % 2 == 0) 14f else 20f))
        icon.setColorFilter(on[index % on.size])
        val chipView = holder.findViewById(R.id.ls_row_chip) as TextView
        chipView.text = chip
        chipView.visibility = if (chip.isNullOrEmpty()) View.GONE else View.VISIBLE
    }
}
