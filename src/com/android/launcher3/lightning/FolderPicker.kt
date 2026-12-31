/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.lightning

import android.app.AlertDialog
import android.content.DialogInterface
import android.graphics.drawable.GradientDrawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.CellLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.pm.UserCache
import kotlin.math.roundToInt

object FolderPicker {
    private const val COLUMNS = 4

    fun show(launcher: Launcher) {
        val context = ContextThemeWrapper(launcher, android.R.style.Theme_DeviceDefault_DayNight)
        val users = UserCache.INSTANCE.get(launcher)
        val store = launcher.appsView?.appsStore ?: return
        val apps =
            store.apps
                .filter { it.componentName != null && !users.getUserInfo(it.user).isPrivate }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.toString() })
        val picked = LinkedHashSet<AppInfo>()
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        val adapter =
            object : BaseAdapter() {
                override fun getCount() = apps.size

                override fun getItem(position: Int) = apps[position]

                override fun getItemId(position: Int) = position.toLong()

                override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
                    val view =
                        recycled as? TextView
                            ?: TextView(context).apply {
                                gravity = Gravity.CENTER_HORIZONTAL
                                maxLines = 1
                                textSize = 12f
                                setPadding(dp(2), dp(8), dp(2), dp(8))
                            }
                    val app = apps[position]
                    val icon = app.bitmap.newIcon(context)
                    icon.setBounds(0, 0, dp(48), dp(48))
                    view.setCompoundDrawables(null, icon, null, null)
                    view.text = app.title
                    val selected = app in picked
                    view.isSelected = selected
                    view.background =
                        if (selected) {
                            GradientDrawable().apply {
                                cornerRadius = dp(20).toFloat()
                                setColor(context.getColor(R.color.materialColorPrimaryContainer))
                            }
                        } else {
                            null
                        }
                    view.setTextColor(
                        context.getColor(
                            if (selected) R.color.materialColorOnPrimaryContainer
                            else R.color.materialColorOnSurface
                        )
                    )
                    return view
                }
            }
        val grid = GridView(context)
        grid.numColumns = COLUMNS
        grid.adapter = adapter
        grid.setPadding(dp(12), dp(8), dp(12), 0)
        val dialog =
            AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.ls_folder_selected, 0))
                .setView(grid)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.ls_folder_create) { _, _ ->
                    create(launcher, picked.toList())
                }
                .create()
        grid.setOnItemClickListener { _, _, position, _ ->
            val app = apps[position]
            if (!picked.remove(app)) picked.add(app)
            adapter.notifyDataSetChanged()
            dialog.setTitle(context.getString(R.string.ls_folder_selected, picked.size))
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).isEnabled = picked.size > 1
        }
        dialog.show()
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).isEnabled = false
    }

    private fun create(launcher: Launcher, apps: List<AppInfo>) {
        val workspace = launcher.workspace
        val pages =
            (listOf(workspace.currentPage) + (0 until workspace.childCount)).mapNotNull {
                workspace.getChildAt(it) as? CellLayout
            }
        val cell = IntArray(2)
        val page =
            pages.firstOrNull {
                workspace.getCellLayoutId(it) >= 0 && it.findCellForSpan(cell, 1, 1)
            }
        if (page == null) {
            Toast.makeText(launcher, R.string.ls_folder_no_space, Toast.LENGTH_SHORT).show()
            return
        }
        val folder =
            launcher
                .addFolder(
                    page,
                    CONTAINER_DESKTOP,
                    workspace.getCellLayoutId(page),
                    cell[0],
                    cell[1],
                )
                .folder
        apps.forEach { folder.addFolderContent(it.makeWorkspaceItem(launcher)) }
        workspace.snapToPage(workspace.indexOfChild(page))
    }
}
