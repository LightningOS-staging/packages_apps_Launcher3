/*
 * Copyright (C) 2016 The Android Open Source Project
 * Copyright (C) 2026 LightningOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.popup

import android.animation.LayoutTransition
import android.annotation.SuppressLint
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.view.InputDevice.SOURCE_MOUSE
import android.os.storage.StorageManager
import android.text.format.Formatter
import android.view.MotionEvent
import android.view.View
import android.view.View.OnClickListener
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.CallSuper
import androidx.annotation.LayoutRes
import com.android.launcher3.BubbleTextView
import com.android.launcher3.DragSource
import com.android.launcher3.Flags
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.dragndrop.DragController
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.popup.ui.PopupItem
import com.android.launcher3.shortcuts.DeepShortcutTextView
import com.android.launcher3.shortcuts.DeepShortcutView
import com.android.launcher3.util.Executors
import com.android.launcher3.util.ShortcutUtil
import com.android.launcher3.views.ActivityContext
import java.util.Optional
import java.util.stream.Collectors

/**
 * A container for shortcuts to deep links associated with an app.
 *
 * @param <T> The activity on with the popup shows </T>
 */
@SuppressLint("ViewConstructor")
class PopupContainerWithArrow<T : ActivityContext>
private constructor(
    context: Context,
    val originalIcon: View,
    itemInfo: ItemInfo,
    updateIconUi: Boolean,
    val requestFocusOnOpened: Boolean = true,
) :
    PopupContainer<T>(context, originalIcon, itemInfo, updateIconUi),
    DragSource,
    DragController.DragSessionListener,
    Popup {

    private val deepShortcuts: MutableList<DeepShortcutView> = ArrayList()
    private val interceptTouchDown = PointF()

    val itemClickListener: OnClickListener
        get() = OnClickListener { view: View? ->
            mActivityContext?.itemOnClickListener?.onClick(view)
        }

    private var containerWidth: Int = resources.getDimensionPixelSize(R.dimen.bg_popup_item_width)
    private var deepShortcutContainer: ViewGroup? = null

    var itemDragHandler: PopupItemDragHandler? = null

    var widgetContainer: ViewGroup? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) {
            interceptTouchDown[ev.x] = ev.y
        }
        // Mouse drags are instant and don't require touch slop. Intercepting them here will abort
        // the child's drag listeners.
        if (Flags.enableCursorDrivenWorkflows() && ev.isFromSource(SOURCE_MOUSE)) {
            return false
        }
        // Stop sending touch events to deep shortcut views if user moved beyond touch slop.
        return (Utilities.squaredHypot(interceptTouchDown.x - ev.x, interceptTouchDown.y - ev.y) >
            Utilities.squaredTouchSlop(context))
    }

    fun configureForLauncher(launcher: Launcher, itemInfo: ItemInfo) {
        addOnAttachStateChangeListener(
            LauncherPopupLiveUpdateHandler(launcher, this as PopupContainerWithArrow<Launcher>)
        )
        if (
            (itemInfo !is ItemInfoWithIcon) ||
                (itemInfo.runtimeStatusFlags and ItemInfoWithIcon.FLAG_NOT_PINNABLE) == 0
        ) {
            itemDragHandler = LauncherPopupItemDragHandler(launcher, this)
        }
        launcher.dragController.addDragSessionListener(this)
    }

    @CallSuper
    override fun showComposePopup(systemShortcuts: List<PopupItem>, deepShortcutCount: Int) {
        super.showComposePopup(systemShortcuts, deepShortcutCount)
        // TODO(b/469125127): UI views should not be triggering deep shortcut population.
        if (ShortcutUtil.supportsDeepShortcuts(itemInfo)) {
            loadAppShortcuts(itemInfo)
        }
    }

    override fun handleClose(animate: Boolean) {
        super.handleClose(animate)
        if (hasFocus() && originalView.isAttachedToWindow()) {
            originalView.requestFocus()
        }
    }

    override fun requestFocusOnOpened(): Boolean {
        return requestFocusOnOpened
    }

    /**
     * Populates and shows the popup container with only the provided system shortcuts.
     *
     * @param systemShortcuts List of system shortcuts to be displayed in the popup.
     */
    fun showSystemShortcuts(systemShortcuts: List<SystemShortcut<*>>) {
        if (systemShortcuts.isEmpty()) {
            return
        }
        containerWidth = resources.getDimensionPixelSize(R.dimen.bg_popup_item_width)
        addSystemShortcuts(
            systemShortcuts,
            R.layout.system_shortcut_rows_container,
            R.layout.system_shortcut,
        )
        show()
    }

    /**
     * Populate and show shortcuts for the Launcher U app shortcut design. Will inflate the
     * container and shortcut View instances for the popup container.
     *
     * @param deepShortcutCount Number of DeepShortcutView instances to add to container
     * @param systemShortcuts List of SystemShortcuts to add to container
     */
    fun populateAndShowRows(deepShortcutCount: Int, systemShortcuts: List<SystemShortcut<*>>) {
        populateAndShowRows(itemInfo, deepShortcutCount, systemShortcuts)
    }

    /**
     * Populate and show shortcuts for the Launcher U app shortcut design. Will inflate the
     * container and shortcut View instances for the popup container.
     *
     * @param itemInfo The info that is used to load app shortcuts
     * @param deepShortcutCount Number of DeepShortcutView instances to add to container
     * @param systemShortcuts List of SystemShortcuts to add to container
     */
    private fun populateAndShowRows(
        itemInfo: ItemInfo,
        deepShortcutCount: Int,
        systemShortcuts: List<SystemShortcut<*>>,
    ) {
        containerWidth = resources.getDimensionPixelSize(R.dimen.ls_popup_width)
        val card = inflateAndAdd<ViewGroup>(R.layout.ls_popup_card, this)
        bindPopupHeader(card, itemInfo)

        val actions = card.findViewById<ViewGroup>(R.id.ls_popup_actions)
        systemShortcuts.chunked(ACTIONS_PER_ROW).forEachIndexed { row, chunk ->
            val rowView =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = ACTIONS_PER_ROW.toFloat()
                }
            actions.addView(
                rowView,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    if (row > 0) topMargin = resources.getDimensionPixelSize(R.dimen.ls_popup_row_gap)
                },
            )
            if (row == 0) widgetContainer = rowView
            chunk.forEachIndexed { index, shortcut -> addPopupAction(rowView, shortcut, index) }
        }
        systemShortcutContainer = this
        actions.visibility = if (systemShortcuts.isEmpty()) GONE else VISIBLE

        val count = minOf(deepShortcutCount, PopupPopulator.MAX_SHORTCUTS)
        card.findViewById<View>(R.id.ls_popup_divider).visibility =
            if (count > 0 && systemShortcuts.isNotEmpty()) VISIBLE else GONE
        if (count > 0) {
            deepShortcutContainer = card
            repeat(count) {
                deepShortcuts.add(inflateAndAdd<DeepShortcutView>(R.layout.ls_popup_shortcut, card))
            }
        }
        show()
        loadAppShortcuts(itemInfo)
    }

    private fun bindPopupHeader(card: ViewGroup, itemInfo: ItemInfo) {
        card.findViewById<TextView>(R.id.ls_popup_title).text = itemInfo.title
        val subtitle = card.findViewById<TextView>(R.id.ls_popup_subtitle)
        val packageName = itemInfo.targetPackage ?: return
        val user = itemInfo.user
        val appContext = context.applicationContext
        Executors.THREAD_POOL_EXECUTOR.execute {
            val version =
                try {
                    appContext.packageManager.getPackageInfo(packageName, 0).versionName
                } catch (e: PackageManager.NameNotFoundException) {
                    null
                }
            val size =
                try {
                    val stats =
                        appContext
                            .getSystemService(StorageStatsManager::class.java)!!
                            .queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, user)
                    Formatter.formatShortFileSize(
                        appContext,
                        stats.appBytes + stats.dataBytes + stats.cacheBytes,
                    )
                } catch (e: Exception) {
                    null
                }
            val text =
                when {
                    version != null && size != null ->
                        appContext.getString(R.string.ls_popup_version_size, version, size)
                    version != null -> appContext.getString(R.string.ls_popup_version, version)
                    else -> null
                }
            if (text != null) {
                Executors.MAIN_EXECUTOR.execute {
                    subtitle.text = text
                    subtitle.visibility = VISIBLE
                }
            }
        }
    }

    private fun addPopupAction(container: ViewGroup, info: SystemShortcut<*>, index: Int) {
        val view = inflateAndAdd<ViewGroup>(R.layout.ls_popup_action, container)
        val icon = view.findViewById<ImageView>(R.id.ls_popup_action_icon)
        info.setIconAndContentDescriptionFor(icon)
        icon.background =
            GradientDrawable().apply {
                setColor(context.getColor(R.color.materialColorPrimaryContainer))
                cornerRadius =
                    resources.getDimension(
                        if (index % 2 == 0) R.dimen.ls_popup_action_radius_round
                        else R.dimen.ls_popup_action_radius_soft
                    )
            }
        view.findViewById<TextView>(R.id.ls_popup_action_label).setText(info.label.getText(context))
        view.contentDescription = icon.contentDescription
        icon.contentDescription = null
        view.tooltipText = view.contentDescription
        view.tag = info
        view.setOnClickListener(info)
    }

    override fun isShortcutOrWrapper(view: View): Boolean =
        super.isShortcutOrWrapper(view) && (view.parent as? View)?.id != R.id.ls_popup_card

    /** Animates and loads shortcuts on background thread for this popup container */
    private fun loadAppShortcuts(originalItemInfo: ItemInfo) {
        accessibilityPaneTitle = context.getString(R.string.action_deep_shortcut)
        // All views are added. Animate layout from now on.
        layoutTransition = LayoutTransition()

        if (Flags.expandableLongPressMenu()) {
            // Load the shortcuts on a background thread and update the container as it animates.
            Executors.MODEL_EXECUTOR.handler.postAtFrontOfQueue(
                PopupPopulator.createUpdateRunnable(
                    context,
                    originalItemInfo,
                    Handler(context.mainLooper),
                    viewModel::onDeepShortcutsLoaded,
                )
            )
        } else {
            // Load the shortcuts on a background thread and update the container as it animates.
            Executors.MODEL_EXECUTOR.handler.postAtFrontOfQueue(
                PopupPopulator.createUpdateRunnable(
                    mActivityContext,
                    originalItemInfo,
                    Handler(context.mainLooper),
                    this,
                    deepShortcuts,
                )
            )
        }
    }

    /**
     * Inflates the given systemShortcutContainerLayout as a container, and populates with the
     * systemShortcuts as views using the systemShortcutLayout
     *
     * @param systemShortcuts List of SystemShortcut to inflate as Views
     * @param systemShortcutContainerLayout Layout Resource for the Container of shortcut Views
     * @param systemShortcutLayout Layout Resource for the individual shortcut Views
     */
    private fun addSystemShortcuts(
        systemShortcuts: List<SystemShortcut<*>>,
        @LayoutRes systemShortcutContainerLayout: Int,
        @LayoutRes systemShortcutLayout: Int,
    ) {
        if (systemShortcuts.isEmpty()) {
            return
        }
        systemShortcutContainer = inflateAndAdd(systemShortcutContainerLayout, this)
        widgetContainer = systemShortcutContainer
        for (i in systemShortcuts.indices) {
            initializeSystemShortcut(
                systemShortcutLayout,
                systemShortcutContainer,
                systemShortcuts[i],
                i < systemShortcuts.size - 1,
            )
        }
    }

    fun initializeWidgetShortcut(container: ViewGroup?, info: SystemShortcut<*>) {
        val view = initializeSystemShortcut(R.layout.system_shortcut, container, info, false)
        view.layoutParams.width = containerWidth
    }

    /**
     * Initializes and adds View for given SystemShortcut to a container.
     *
     * @param resId Resource id to use for SystemShortcut View.
     * @param container ViewGroup to add the shortcut View to as a parent
     * @param info The SystemShortcut instance to create a View for.
     * @param shouldAppendSpacer If True, will add a spacer after the shortcut, when showing the
     *   SystemShortcut as an icon only. Used to space the shortcut icons evenly.
     * @return The view inflated for the SystemShortcut
     */
    private fun initializeSystemShortcut(
        resId: Int,
        container: ViewGroup?,
        info: SystemShortcut<*>,
        shouldAppendSpacer: Boolean,
    ): View {
        val view = inflateAndAdd<View>(resId, container)
        if (view is DeepShortcutView) {
            // System shortcut takes entire row with icon and text
            val shortcutView = view
            if (com.android.wm.shell.Flags.enableGsf()) {
                shortcutView.bubbleText.typeface =
                    Typeface.create(
                        DeepShortcutTextView.GOOGLE_SANS_FLEX_LABEL_LARGE,
                        Typeface.NORMAL,
                    )
            }
            info.setIconAndLabelFor(shortcutView.iconView, shortcutView.bubbleText)
        } else if (view is ImageView) {
            // System shortcut is just an icon
            info.setIconAndContentDescriptionFor(view)
            if (shouldAppendSpacer) inflateAndAdd<View>(R.layout.system_shortcut_spacer, container)
            view.setTooltipText(view.getContentDescription())
        }
        view.tag = info
        view.setOnClickListener(info)
        return view
    }

    companion object {
        private const val ACTIONS_PER_ROW = 5

        /** Returns true if we can show the container. */
        @Deprecated("Left here since some dependent projects are using this method")
        fun canShow(icon: View?, item: ItemInfo?): Boolean {
            return icon is BubbleTextView && ShortcutUtil.supportsShortcuts(item)
        }

        /**
         * Shows the popup specifically for the Private Space app. This is specifically special in
         * which no system shortcuts are shown for this icon.
         *
         * @param icon the app icon to show the popup for
         */
        @JvmStatic
        fun showForPrivateSpaceApp(icon: BubbleTextView) {
            val activityContext: ActivityContext = ActivityContext.lookupContext(icon.context)
            if (getOpen(ActivityContext.lookupContext(icon.context)) != null) {
                // There is already an items container open, so don't open this one.
                icon.clearFocus()
                return
            }
            val item = icon.tag as ItemInfo
            val deepShortcutCount =
                activityContext.activityComponent.popupDataProvider.getShortcutCountForItem(item)

            val container =
                create<Launcher>(context = icon.context, originalView = icon, itemInfo = item)
            if (Flags.expandableLongPressMenu()) {
                container.showComposePopup(emptyList(), deepShortcutCount)
            } else {
                container.populateAndShowRows(deepShortcutCount, emptyList())
            }
            container.requestFocus()
        }

        /**
         * Finds the first instance of the Widgets Shortcut from the SystemShortcut List
         *
         * @param systemShortcuts List of SystemShortcut instances to search
         * @return Optional Widgets SystemShortcut
         */
        private fun getWidgetShortcut(
            systemShortcuts: List<SystemShortcut<*>>
        ): Optional<SystemShortcut.Widgets<*>> {
            return systemShortcuts
                .stream()
                .filter { shortcut: SystemShortcut<*>? -> shortcut is SystemShortcut.Widgets<*> }
                .map { it as SystemShortcut.Widgets }
                .findFirst()
        }

        /**
         * Returns list of [systemShortcuts] without the non-collapsible shortcuts.
         *
         * @param systemShortcuts list of SystemShortcuts to filter from.
         * @return systemShortcuts without the Widgets Shortcut.
         */
        private fun getNonWidgetSystemShortcuts(
            systemShortcuts: List<SystemShortcut<*>>
        ): List<SystemShortcut<*>> {
            return systemShortcuts
                .stream()
                .filter { shortcut: SystemShortcut<*>? -> shortcut !is SystemShortcut.Widgets<*> }
                .collect(Collectors.toList())
        }

        /**
         * Creates a new instance of [PopupContainerWithArrow].
         *
         * @param context The context in which the popup will be created.
         * @param originalView The view that the popup is associated with.
         * @param updateIconUi Whether to update the icon UI during drag and drop.
         * @return A new instance of [PopupContainerWithArrow].
         */
        @JvmStatic
        @JvmOverloads
        fun <T : ActivityContext> create(
            context: Context,
            originalView: View,
            itemInfo: ItemInfo,
            updateIconUi: Boolean = true,
            requestFocusOnOpened: Boolean = true,
        ): PopupContainerWithArrow<T> {
            val container =
                PopupContainerWithArrow<T>(
                    context,
                    originalView,
                    itemInfo,
                    updateIconUi,
                    requestFocusOnOpened,
                )
            container.id = R.id.popup_container
            container.clipChildren = false
            container.clipToPadding = false
            container.orientation = VERTICAL
            container.layoutParams =
                LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
            return container
        }
    }
}
