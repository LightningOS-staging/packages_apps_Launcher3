/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.lightning

import android.app.AlertDialog
import android.app.usage.UsageStatsManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.UserHandle
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.pm.UserCache
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

object HomeOrganizer {
    private const val COLUMNS = 5
    private const val USAGE_DAYS = 30L
    private const val DESKTOP = Favorites.CONTAINER_DESKTOP

    private enum class Mode(val label: Int) {
        CATEGORY(R.string.ls_organize_category),
        NAME(R.string.ls_organize_name),
        USAGE(R.string.ls_organize_usage),
    }

    private data class Item(
        val id: Int,
        val screen: Int,
        val x: Int,
        val y: Int,
        val title: String,
        val packageName: String,
        val user: UserHandle,
    )

    private data class Group(val label: String, val items: List<Item>)

    private data class Plan(val source: List<Item>, val folders: List<Group>, val loose: List<Item>)

    private data class Row(
        val container: Int,
        val screen: Int,
        val x: Int,
        val y: Int,
        val spanX: Int,
        val spanY: Int,
    )

    fun canUndo(context: Context) =
        LauncherPrefs.get(context).get(LauncherPrefs.ORGANIZER_UNDO).isNotEmpty()

    fun choose(context: Context, onChanged: Runnable) {
        if (!Utilities.isWorkspaceEditAllowed(context)) {
            toast(context, R.string.ls_organize_locked)
            return
        }
        val modes = Mode.entries
        AlertDialog.Builder(context)
            .setTitle(R.string.ls_organizer_title)
            .setItems(modes.map { context.getString(it.label) }.toTypedArray()) { _, which ->
                val app = context.applicationContext
                MODEL_EXECUTOR.execute {
                    val plan = plan(app, modes[which])
                    MAIN_EXECUTOR.execute { preview(context, modes[which], plan, onChanged) }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    fun undo(context: Context, onChanged: Runnable) {
        if (!Utilities.isWorkspaceEditAllowed(context)) {
            toast(context, R.string.ls_organize_locked)
            return
        }
        val app = context.applicationContext
        MODEL_EXECUTOR.execute {
            val restored = restore(app)
            if (restored) LauncherPrefs.get(app).put(LauncherPrefs.ORGANIZER_UNDO, "")
            MAIN_EXECUTOR.execute {
                toast(app, if (restored) R.string.ls_organize_undone else R.string.ls_organize_stale)
                onChanged.run()
            }
        }
    }

    private fun preview(context: Context, mode: Mode, plan: Plan, onChanged: Runnable) {
        if ((context as? android.app.Activity)?.isDestroyed == true) return
        if (plan.source.size < 2) {
            toast(context, R.string.ls_organize_nothing)
            return
        }
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        val list = LinearLayout(context)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(dp(24), dp(8), dp(24), dp(8))
        val looseLabel =
            context.getString(
                if (mode == Mode.CATEGORY) R.string.ls_organize_loose else mode.label
            )
        val groups =
            if (plan.loose.isEmpty()) plan.folders
            else plan.folders + Group(looseLabel, plan.loose)
        for (group in groups) {
            val header = TextView(context)
            header.text = group.label
            header.setPadding(0, dp(12), 0, dp(8))
            list.addView(header)
            val grid = GridLayout(context)
            grid.columnCount = COLUMNS
            for (item in group.items) {
                val icon = ImageView(context)
                icon.setImageDrawable(icon(context, item))
                icon.contentDescription = item.title
                val params = GridLayout.LayoutParams()
                params.width = dp(40)
                params.height = dp(40)
                params.setMargins(0, 0, dp(12), dp(12))
                grid.addView(icon, params)
            }
            list.addView(grid)
        }
        val scroll = ScrollView(context)
        scroll.addView(list)
        AlertDialog.Builder(context)
            .setTitle(mode.label)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.ls_organize_apply) { _, _ ->
                val app = context.applicationContext
                MODEL_EXECUTOR.execute {
                    val applied = apply(app, plan)
                    MAIN_EXECUTOR.execute {
                        if (!applied) toast(app, R.string.ls_organize_stale)
                        onChanged.run()
                    }
                }
            }
            .show()
    }

    private fun toast(context: Context, text: Int) =
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    private fun icon(context: Context, item: Item) =
        context.packageManager.let { packages ->
            val drawable =
                applicationInfo(context, item)?.loadIcon(packages) ?: packages.defaultActivityIcon
            packages.getUserBadgedIcon(drawable, item.user)
        }

    private fun applicationInfo(context: Context, item: Item): ApplicationInfo? =
        try {
            context
                .getSystemService(LauncherApps::class.java)!!
                .getApplicationInfo(item.packageName, 0, item.user)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    private fun database(context: Context): ModelDbController =
        LauncherAppState.INSTANCE.get(context).model.modelDbController

    private fun reload(context: Context) {
        LauncherAppState.INSTANCE.get(context).model.forceReload("HomeOrganizer")
    }

    private fun read(context: Context): List<Item> {
        val users = UserCache.INSTANCE.get(context)
        val items = ArrayList<Item>()
        database(context)
            .query(
                arrayOf(
                    Favorites._ID,
                    Favorites.SCREEN,
                    Favorites.CELLX,
                    Favorites.CELLY,
                    Favorites.TITLE,
                    Favorites.INTENT,
                    Favorites.PROFILE_ID,
                ),
                "${Favorites.CONTAINER} = $DESKTOP AND ${Favorites.ITEM_TYPE} IN " +
                    "(${Favorites.ITEM_TYPE_APPLICATION}, ${Favorites.ITEM_TYPE_DEEP_SHORTCUT})",
                null,
                null,
            )
            .use {
                while (it.moveToNext()) {
                    val intent = Intent.parseUri(it.getString(5) ?: continue, 0)
                    val packageName = intent.component?.packageName ?: intent.`package` ?: continue
                    items.add(
                        Item(
                            it.getInt(0),
                            it.getInt(1),
                            it.getInt(2),
                            it.getInt(3),
                            it.getString(4).orEmpty(),
                            packageName,
                            users.getUserForSerialNumber(it.getLong(6)),
                        )
                    )
                }
            }
        return items.sortedWith(compareBy({ it.screen }, { it.y }, { it.x }))
    }

    private fun plan(context: Context, mode: Mode): Plan {
        val source = read(context)
        val byName = source.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        return when (mode) {
            Mode.NAME -> Plan(source, emptyList(), byName)
            Mode.USAGE -> {
                val now = System.currentTimeMillis()
                val usage =
                    context
                        .getSystemService(UsageStatsManager::class.java)!!
                        .queryAndAggregateUsageStats(
                            now - TimeUnit.DAYS.toMillis(USAGE_DAYS),
                            now,
                        )
                val sorted =
                    byName.sortedByDescending { usage[it.packageName]?.totalTimeVisible ?: 0L }
                Plan(source, emptyList(), sorted)
            }
            Mode.CATEGORY -> {
                val groups =
                    byName
                        .groupBy { context.getString(category(applicationInfo(context, it))) }
                        .toSortedMap()
                        .map { Group(it.key, it.value) }
                Plan(
                    source,
                    groups.filter { it.items.size > 1 },
                    groups.filter { it.items.size == 1 }.flatMap { it.items },
                )
            }
        }
    }

    private fun category(info: ApplicationInfo?) =
        when (info?.category) {
            ApplicationInfo.CATEGORY_GAME -> R.string.ls_category_games
            ApplicationInfo.CATEGORY_AUDIO,
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE -> R.string.ls_category_media
            ApplicationInfo.CATEGORY_SOCIAL -> R.string.ls_category_communication
            ApplicationInfo.CATEGORY_NEWS -> R.string.ls_category_news
            ApplicationInfo.CATEGORY_MAPS -> R.string.ls_category_travel
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> R.string.ls_category_work
            else ->
                if (info != null && info.flags and ApplicationInfo.FLAG_SYSTEM != 0) {
                    R.string.ls_category_tools
                } else {
                    R.string.ls_category_other
                }
        }

    private fun position(container: Int, screen: Int, x: Int, y: Int) =
        ContentValues().apply {
            put(Favorites.CONTAINER, container)
            put(Favorites.SCREEN, screen)
            put(Favorites.CELLX, x)
            put(Favorites.CELLY, y)
        }

    private fun move(db: ModelDbController, id: Int, values: ContentValues) {
        db.update(values, "${Favorites._ID} = $id", null)
    }

    private fun apply(context: Context, plan: Plan): Boolean {
        if (read(context) != plan.source) return false
        val db = database(context)
        val users = UserCache.INSTANCE.get(context)
        val moved = JSONArray()
        val folders = JSONArray()
        fun record(item: Item, container: Int, screen: Int, x: Int, y: Int) {
            moved.put(JSONArray(listOf(item.id, item.screen, item.x, item.y, container, screen, x, y)))
        }
        db.newTransaction().use { transaction ->
            var next = 0
            for (folder in plan.folders) {
                val slot = plan.source[next++]
                val folderId = db.generateNewItemId()
                val values = position(DESKTOP, slot.screen, slot.x, slot.y)
                values.put(Favorites._ID, folderId)
                values.put(Favorites.ITEM_TYPE, Favorites.ITEM_TYPE_FOLDER)
                values.put(Favorites.TITLE, folder.label)
                values.put(Favorites.SPANX, 1)
                values.put(Favorites.SPANY, 1)
                values.put(
                    Favorites.PROFILE_ID,
                    users.getSerialNumberForUser(android.os.Process.myUserHandle()),
                )
                db.insert(values)
                folders.put(JSONArray(listOf(folderId, folder.items.size)))
                folder.items.forEachIndexed { rank, item ->
                    val member = position(folderId, 0, 0, 0)
                    member.put(Favorites.RANK, rank)
                    move(db, item.id, member)
                    record(item, folderId, 0, 0, 0)
                }
            }
            for (item in plan.loose) {
                val slot = plan.source[next++]
                move(db, item.id, position(DESKTOP, slot.screen, slot.x, slot.y))
                record(item, DESKTOP, slot.screen, slot.x, slot.y)
            }
            transaction.commit()
        }
        val undo = JSONObject().put("moved", moved).put("folders", folders)
        LauncherPrefs.get(context).put(LauncherPrefs.ORGANIZER_UNDO, undo.toString())
        reload(context)
        return true
    }

    private fun rows(db: ModelDbController): Map<Int, Row> {
        val rows = HashMap<Int, Row>()
        db.query(
                arrayOf(
                    Favorites._ID,
                    Favorites.CONTAINER,
                    Favorites.SCREEN,
                    Favorites.CELLX,
                    Favorites.CELLY,
                    Favorites.SPANX,
                    Favorites.SPANY,
                ),
                null,
                null,
                null,
            )
            .use {
                while (it.moveToNext()) {
                    rows[it.getInt(0)] =
                        Row(
                            it.getInt(1),
                            it.getInt(2),
                            it.getInt(3),
                            it.getInt(4),
                            it.getInt(5),
                            it.getInt(6),
                        )
                }
            }
        return rows
    }

    private fun restore(context: Context): Boolean {
        val saved = LauncherPrefs.get(context).get(LauncherPrefs.ORGANIZER_UNDO)
        if (saved.isEmpty()) return false
        val undo = JSONObject(saved)
        val moved = undo.getJSONArray("moved").let { a -> List(a.length()) { a.getJSONArray(it) } }
        val folders =
            undo.getJSONArray("folders").let { a -> List(a.length()) { a.getJSONArray(it) } }
        val db = database(context)
        val rows = rows(db)
        val unchanged =
            moved.all {
                val row = rows[it.getInt(0)]
                val container = it.getInt(4)
                row != null &&
                    row.container == container &&
                    (container != DESKTOP ||
                        (row.screen == it.getInt(5) &&
                            row.x == it.getInt(6) &&
                            row.y == it.getInt(7)))
            } &&
                folders.all { folder ->
                    rows.containsKey(folder.getInt(0)) &&
                        rows.values.count { it.container == folder.getInt(0) } == folder.getInt(1)
                }
        if (!unchanged) return false
        val ids = (moved.map { it.getInt(0) } + folders.map { it.getInt(0) }).toSet()
        val others = rows.filter { it.key !in ids && it.value.container == DESKTOP }.values
        val blocked =
            moved.any { old ->
                others.any {
                    it.screen == old.getInt(1) &&
                        old.getInt(2) >= it.x &&
                        old.getInt(2) < it.x + it.spanX &&
                        old.getInt(3) >= it.y &&
                        old.getInt(3) < it.y + it.spanY
                }
            }
        if (blocked) return false
        db.newTransaction().use { transaction ->
            for (old in moved) {
                val values = position(DESKTOP, old.getInt(1), old.getInt(2), old.getInt(3))
                values.put(Favorites.RANK, 0)
                move(db, old.getInt(0), values)
            }
            for (folder in folders) {
                db.delete("${Favorites._ID} = ${folder.getInt(0)}", null)
            }
            transaction.commit()
        }
        reload(context)
        return true
    }
}
