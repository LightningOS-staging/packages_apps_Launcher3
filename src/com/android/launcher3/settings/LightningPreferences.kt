/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.text.format.DateFormat
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.PathParser
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.shapes.ShapesProvider

private val GRIDS = arrayOf("4_by_5", "5_by_5", "5_by_6", "6_by_6")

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

private fun currentShapeKey(context: Context): String =
    LauncherPrefs.get(context).get(ThemeManager.PREF_ICON_SHAPE)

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

class LsGridPreviewView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var columns = 4
    private var rows = 5

    fun setGrid(columns: Int, rows: Int) {
        this.columns = columns
        this.rows = rows
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val stroke = context.dp(3f)
        val radius = context.dp(24f)
        paint.style = Paint.Style.FILL
        paint.color = context.getColor(R.color.materialColorSurfaceContainerHighest)
        canvas.drawRoundRect(0f, 0f, w, h, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = context.getColor(R.color.materialColorOnSurface)
        canvas.drawRoundRect(
            stroke / 2,
            stroke / 2,
            w - stroke / 2,
            h - stroke / 2,
            radius - stroke / 2,
            radius - stroke / 2,
            paint,
        )

        val inset = context.dp(9f)
        paint.style = Paint.Style.FILL
        paint.textSize = context.dp(12f)
        paint.typeface = Typeface.create(Typeface.DEFAULT, 650, false)
        canvas.drawText(
            DateFormat.format(context.getString(R.string.ls_glance_date_format), System.currentTimeMillis())
                .toString(),
            inset,
            context.dp(28f),
            paint,
        )

        val path: Path = PathParser.createPathFromPathData(shapePath(currentShapeKey(context)))
        val tones = toneColors(context, R.array.ls_folder_tone_accent)
        val cell = (w - inset * 2) / columns
        val size = minOf(cell * 0.78f, context.dp(22f))
        val gap = context.dp(8f)
        for (i in 0 until columns * (rows - 1)) {
            val cx = inset + cell * (i % columns + 0.5f)
            val top = context.dp(42f) + (i / columns) * (size + gap)
            canvas.save()
            canvas.translate(cx - size / 2, top)
            canvas.scale(size / 100f, size / 100f)
            paint.color = tones[i % tones.size]
            canvas.drawPath(path, paint)
            canvas.restore()
        }

        val dock = context.dp(30f)
        paint.color = context.getColor(R.color.ls_dock)
        canvas.drawRoundRect(
            context.dp(6f),
            h - context.dp(8f) - dock,
            w - context.dp(6f),
            h - context.dp(8f),
            dock / 2,
            dock / 2,
            paint,
        )
    }
}

class LsGridPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.ls_settings_grid
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val idp = InvariantDeviceProfile.INSTANCE.get(context)
        (holder.findViewById(R.id.ls_grid_label) as TextView).text =
            context.getString(R.string.ls_settings_grid_size, idp.numColumns, idp.numRows)
        (holder.findViewById(R.id.ls_grid_preview) as LsGridPreviewView).setGrid(
            idp.numColumns,
            idp.numRows,
        )
        val options = holder.findViewById(R.id.ls_grid_options) as GridLayout
        options.removeAllViews()
        for (name in GRIDS) {
            val (columns, rows) = name.split("_by_").map(String::toInt)
            val selected = columns == idp.numColumns && rows == idp.numRows
            val button =
                TextView(context).apply {
                    text = context.getString(R.string.ls_settings_grid_size, columns, rows)
                    gravity = Gravity.CENTER
                    textSize = 14f
                    typeface = Typeface.create(Typeface.DEFAULT, 700, false)
                    setTextColor(
                        context.getColor(
                            if (selected) R.color.materialColorOnTertiary
                            else R.color.materialColorOnSurface
                        )
                    )
                    background =
                        roundRect(
                            context.getColor(
                                if (selected) R.color.materialColorTertiary
                                else R.color.materialColorSurfaceContainerHighest
                            ),
                            context.dp(if (selected) 20f else 12f),
                        )
                    isSelected = selected
                    setOnClickListener {
                        idp.setCurrentGrid(name)
                        post { notifyChanged() }
                    }
                }
            val margin = context.dp(3f).toInt()
            options.addView(
                button,
                GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED),
                        GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    )
                    .apply {
                        width = 0
                        height = context.dp(40f).toInt()
                        setMargins(margin, margin, margin, margin)
                    },
            )
        }
    }
}

class LsShapePreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.ls_settings_shapes
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val container = holder.itemView as LinearLayout
        container.removeAllViews()
        val current = currentShapeKey(context)
        val accent = context.getColor(R.color.materialColorTertiary)
        for (shape in ShapesProvider.iconShapes.take(6)) {
            val selected = shape.key == current
            val ring =
                FrameLayout(context).apply {
                    background =
                        GradientDrawable().apply {
                            cornerRadius = context.dp(16f)
                            if (selected) setStroke(context.dp(2f).toInt(), accent)
                        }
                    addView(
                        View(context).apply {
                            background =
                                shapeDrawable(
                                    shape.pathString,
                                    if (selected) accent
                                    else context.getColor(R.color.materialColorSurfaceContainerHighest),
                                )
                        },
                        FrameLayout.LayoutParams(
                            context.dp(40f).toInt(),
                            context.dp(40f).toInt(),
                            Gravity.CENTER,
                        ),
                    )
                }
            val label =
                TextView(context).apply {
                    setText(shape.titleId)
                    textSize = 11f
                    typeface = Typeface.create(Typeface.DEFAULT, 650, false)
                    setTextColor(context.getColor(R.color.materialColorOnSurfaceVariant))
                    gravity = Gravity.CENTER
                }
            val item =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    contentDescription = context.getString(shape.titleId)
                    isSelected = selected
                    addView(ring, LinearLayout.LayoutParams(context.dp(48f).toInt(), context.dp(48f).toInt()))
                    addView(
                        label,
                        LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                            )
                            .apply { topMargin = context.dp(6f).toInt() },
                    )
                    setOnClickListener {
                        LauncherPrefs.get(context).put(ThemeManager.PREF_ICON_SHAPE, shape.key)
                        notifyChanged()
                    }
                }
            container.addView(
                item,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
    }
}

class LsTweaksPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private class Tweak(
        val icon: Int,
        val title: Int,
        val onText: Int,
        val get: () -> Boolean,
        val set: (Boolean) -> Unit,
    )

    private val tweaks =
        listOf(
            Tweak(
                R.drawable.ic_ls_format_paint,
                R.string.ls_tweak_themed,
                R.string.ls_settings_on,
                { ThemeManager.INSTANCE.get(context).isMonoThemeEnabled },
                { ThemeManager.INSTANCE.get(context).isMonoThemeEnabled = it },
            ),
            Tweak(
                R.drawable.ic_ls_dock,
                R.string.ls_tweak_dock,
                R.string.ls_settings_pill,
                { LauncherPrefs.get(context).get(LauncherPrefs.SHOW_HOTSEAT_BG) },
                {
                    LauncherPrefs.get(context).put(LauncherPrefs.SHOW_HOTSEAT_BG, it)
                    LauncherAppState.INSTANCE.executeIfCreated { app -> app.setNeedsRestart() }
                },
            ),
            Tweak(
                R.drawable.ic_ls_search,
                R.string.ls_tweak_dock_search,
                R.string.ls_settings_on,
                { LauncherPrefs.get(context).get(LauncherPrefs.SHOW_QSB_ON_HOMESCREEN) },
                { LauncherPrefs.get(context).put(LauncherPrefs.SHOW_QSB_ON_HOMESCREEN, it) },
            ),
            Tweak(
                R.drawable.ic_ls_blur,
                R.string.ls_tweak_blur,
                R.string.ls_settings_on,
                { LauncherPrefs.get(context).get(LauncherPrefs.DRAWER_BLUR) },
                { LauncherPrefs.get(context).put(LauncherPrefs.DRAWER_BLUR, it) },
            ),
        )

    init {
        layoutResource = R.layout.ls_settings_tweaks
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val grid = holder.itemView as GridLayout
        grid.removeAllViews()
        for (tweak in tweaks) {
            val on = tweak.get()
            val fg =
                context.getColor(
                    if (on) R.color.materialColorOnTertiaryContainer else R.color.materialColorOnSurface
                )
            val card =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val padH = context.dp(16f).toInt()
                    val padV = context.dp(14f).toInt()
                    setPadding(padH, padV, padH, padV)
                    background =
                        roundRect(
                            context.getColor(
                                if (on) R.color.materialColorTertiaryContainer
                                else R.color.materialColorSurfaceContainerHigh
                            ),
                            context.dp(if (on) 32f else 20f),
                        )
                    addView(
                        ImageView(context).apply {
                            setImageResource(tweak.icon)
                            setColorFilter(fg)
                        },
                        LinearLayout.LayoutParams(context.dp(26f).toInt(), context.dp(26f).toInt()),
                    )
                    addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))
                    addView(
                        TextView(context).apply {
                            setText(tweak.title)
                            textSize = 16f
                            typeface = Typeface.create(Typeface.DEFAULT, 720, false)
                            setTextColor(fg)
                        }
                    )
                    addView(
                        TextView(context).apply {
                            setText(if (on) tweak.onText else R.string.ls_settings_off)
                            textSize = 13f
                            alpha = 0.8f
                            setTextColor(fg)
                        }
                    )
                    isSelected = on
                    setOnClickListener {
                        tweak.set(!on)
                        notifyChanged()
                    }
                }
            val margin = context.dp(4f).toInt()
            grid.addView(
                card,
                GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED),
                        GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    )
                    .apply {
                        width = 0
                        height = context.dp(112f).toInt()
                        setMargins(margin, margin, margin, margin)
                    },
            )
        }
    }
}

class LsRecentsStageView(context: Context, private val stack: Boolean) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val night = (context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val r = context.dp(10f)
        val card = context.getColor(R.color.materialColorSurfaceBright)
        val accent = context.getColor(R.color.materialColorTertiary)
        paint.color = if (night) 0xFF14161B.toInt() else 0xFF3B4250.toInt()
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), context.dp(16f), context.dp(16f), paint)
        canvas.save()
        canvas.clipRect(0, 0, width, height)
        val cx = width / 2f
        if (stack) {
            val w = context.dp(56f)
            val h = context.dp(92f)
            val top = (height - h) / 2
            for (i in 0..2) {
                val left = cx - context.dp(56f) + i * context.dp(28f)
                paint.color = if (i == 2) accent else card
                paint.setShadowLayer(context.dp(6f), -context.dp(4f), 0f, 0x55000000)
                canvas.drawRoundRect(left, top, left + w, top + h, r, r, paint)
            }
            paint.clearShadowLayer()
        } else {
            val bigW = context.dp(62f)
            val bigH = context.dp(102f)
            val w = context.dp(50f)
            val h = context.dp(90f)
            paint.color = card
            canvas.drawRoundRect(cx - bigW / 2 - context.dp(14f) - w, (height - h) / 2, cx - bigW / 2 - context.dp(14f), (height + h) / 2, r, r, paint)
            canvas.drawRoundRect(cx + bigW / 2 + context.dp(14f), (height - h) / 2, cx + bigW / 2 + context.dp(14f) + w, (height + h) / 2, r, r, paint)
            paint.color = accent
            canvas.drawRoundRect(cx - bigW / 2, (height - bigH) / 2, cx + bigW / 2, (height + bigH) / 2, r, r, paint)
        }
        canvas.restore()
    }
}

class LsRecentsStylePreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    init {
        layoutResource = R.layout.ls_settings_recents
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val container = holder.itemView as LinearLayout
        container.removeAllViews()
        val stackOn = LauncherPrefs.get(context).get(LauncherPrefs.RECENTS_CARD_STACK)
        val accent = context.getColor(R.color.materialColorTertiary)
        for (stack in listOf(false, true)) {
            val selected = stack == stackOn
            val option =
                FrameLayout(context).apply {
                    background =
                        roundRect(
                            context.getColor(
                                if (selected) R.color.materialColorTertiaryContainer
                                else R.color.materialColorSurfaceContainerHigh
                            ),
                            context.dp(24f),
                        ).apply { if (selected) setStroke(context.dp(2f).toInt(), accent) }
                    val pad = context.dp(12f).toInt()
                    setPadding(pad, pad, pad, pad)
                    isSelected = selected
                    val column =
                        LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            addView(
                                LsRecentsStageView(context, stack),
                                LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    context.dp(118f).toInt(),
                                ),
                            )
                            addView(
                                TextView(context).apply {
                                    setText(if (stack) R.string.ls_recents_stack else R.string.ls_recents_regular)
                                    textSize = 15f
                                    typeface = Typeface.create(Typeface.DEFAULT, 720, false)
                                    setTextColor(
                                        context.getColor(
                                            if (selected) R.color.materialColorOnTertiaryContainer
                                            else R.color.materialColorOnSurface
                                        )
                                    )
                                },
                                LinearLayout.LayoutParams(
                                        ViewGroup.LayoutParams.WRAP_CONTENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT,
                                    )
                                    .apply { topMargin = context.dp(10f).toInt() },
                            )
                            addView(
                                TextView(context).apply {
                                    setText(
                                        if (stack) R.string.ls_recents_stack_summary
                                        else R.string.ls_recents_regular_summary
                                    )
                                    textSize = 12f
                                    setTextColor(
                                        context.getColor(
                                            if (selected) R.color.materialColorOnTertiaryContainer
                                            else R.color.materialColorOnSurfaceVariant
                                        )
                                    )
                                }
                            )
                        }
                    addView(column)
                    if (selected) {
                        addView(
                            ImageView(context).apply {
                                setImageResource(R.drawable.ic_ls_check)
                                setColorFilter(context.getColor(R.color.materialColorOnTertiary))
                                background = shapeDrawable(shapePath(ShapesProvider.CIRCLE_KEY), accent)
                                val p = context.dp(4f).toInt()
                                setPadding(p, p, p, p)
                            },
                            FrameLayout.LayoutParams(
                                context.dp(26f).toInt(),
                                context.dp(26f).toInt(),
                                Gravity.TOP or Gravity.END,
                            ),
                        )
                    }
                    setOnClickListener {
                        LauncherPrefs.get(context).put(LauncherPrefs.RECENTS_CARD_STACK, stack)
                        notifyChanged()
                    }
                }
            val margin = context.dp(5f).toInt()
            container.addView(
                option,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(margin, margin, margin, margin)
                },
            )
        }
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
