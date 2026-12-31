// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.common.RootConstants
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.roundToInt

/**
 * 默认布局（SYSTEM）下的原生 `ConstraintSet` / `LayoutParams` 增量补丁器。
 *
 * 与绝对坐标布局引擎（[MediaCardContainerLayoutEngine]）严格隔离：
 * 只针对用户开启的普通开关（隐藏封面来源、隐藏封面、按钮左对齐、按钮顺序）
 * 修改对应的少量约束或可见性，完全保留原厂或修改版 SystemUI 的其余布局与自定义子 View。
 */
internal object NativeMediaConstraintPatcher {
    private const val CONSTRAINT_SET_CLASS = "androidx.constraintlayout.widget.ConstraintSet"
    private const val SIDE_LEFT = 1
    private const val SIDE_RIGHT = 2
    private const val SIDE_TOP = 3
    private const val SIDE_START = 6
    private const val SIDE_END = 7
    private const val DEFAULT_COVER_GONE_START_DP = 26f
    private const val DEFAULT_ACTIONS_GONE_TOP_DP = 67.5f
    private const val DEFAULT_ACTION0_GONE_TOP_DP = 78.5f
    private const val DEFAULT_FIRST_ACTION_START_DP = 6f

    private val apiCache = Collections.synchronizedMap(
        WeakHashMap<ClassLoader, ConstraintSetReflectionApi>()
    )

    internal data class HiddenCoverMargins(
        val textGoneStartPx: Int,
        val actionsGoneTopPx: Int,
        val action0GoneTopPx: Int,
    )

    fun resolveOrderedActionIndices(actionOrder: Int): List<Int> = when (actionOrder) {
        RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_CUSTOM_RIGHT,
        RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_CUSTOM_RIGHT -> listOf(1, 2, 3, 0, 4)

        RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT,
        RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_PLAY_LEFT -> listOf(2, 1, 3, 0, 4)

        else -> emptyList()
    }

    fun computeHiddenCoverMargins(
        density: Float,
        albumExtentPx: Int?,
        firstActionTopMarginPx: Int?,
    ): HiddenCoverMargins {
        val textGoneStartPx = (DEFAULT_COVER_GONE_START_DP * density).roundToInt()
        val fallbackActionsTop = (DEFAULT_ACTIONS_GONE_TOP_DP * density).roundToInt()
        val fallbackAction0Top = (DEFAULT_ACTION0_GONE_TOP_DP * density).roundToInt()
        if (albumExtentPx != null && albumExtentPx > 0) {
            val extraTop = (firstActionTopMarginPx ?: 0).coerceAtLeast(0)
            return HiddenCoverMargins(
                textGoneStartPx = textGoneStartPx,
                actionsGoneTopPx = albumExtentPx,
                action0GoneTopPx = albumExtentPx + extraTop,
            )
        }
        return HiddenCoverMargins(
            textGoneStartPx = textGoneStartPx,
            actionsGoneTopPx = fallbackActionsTop,
            action0GoneTopPx = fallbackAction0Top,
        )
    }

    fun patchConstraintSet(
        normalLayout: Any,
        normalAlbumLayout: Any?,
        context: Context,
        coverHidden: Boolean,
        hideCoverSource: Boolean,
        hideDeviceSwitch: Boolean = false,
        hideCustomActions: Boolean = false,
        actionAlignLeft: Boolean,
        actionOrder: Int,
    ) {
        val api = resolveApi(normalLayout.javaClass.classLoader) ?: return
        val density = context.resources.displayMetrics.density
        val ids = NativeIds.from(context)

        if (hideCoverSource && normalAlbumLayout != null && ids.coverSource != 0) {
            api.setVisibility(normalAlbumLayout, ids.coverSource, View.GONE)
        }

        if (coverHidden) {
            val albumExtent = api.readAlbumExtentPx(normalLayout, ids.albumArt)
            val action0TopMargin = api.readTopMarginPx(normalLayout, ids.action0)
            val margins = computeHiddenCoverMargins(density, albumExtent, action0TopMargin)
            if (ids.headerTitle != 0) {
                api.setGoneMargin(normalLayout, ids.headerTitle, SIDE_START, margins.textGoneStartPx)
            }
            if (ids.headerArtist != 0) {
                api.setGoneMargin(normalLayout, ids.headerArtist, SIDE_START, margins.textGoneStartPx)
            }
            if (ids.actions != 0) {
                api.setGoneMargin(normalLayout, ids.actions, SIDE_TOP, margins.actionsGoneTopPx)
            }
            if (ids.action0 != 0) {
                api.setGoneMargin(normalLayout, ids.action0, SIDE_TOP, margins.action0GoneTopPx)
            }
            if (ids.albumArt != 0) {
                api.setVisibility(normalLayout, ids.albumArt, View.GONE)
            }
        }

        if (hideDeviceSwitch) {
            val endMarginPx = (DEFAULT_COVER_GONE_START_DP * density).roundToInt()
            if (ids.mediaSeamless != 0) {
                api.setVisibility(normalLayout, ids.mediaSeamless, View.GONE)
            }
            if (ids.headerTitle != 0) {
                api.setGoneMargin(normalLayout, ids.headerTitle, SIDE_END, endMarginPx)
            }
            if (ids.headerArtist != 0) {
                api.setGoneMargin(normalLayout, ids.headerArtist, SIDE_END, endMarginPx)
            }
        }

        patchActionConstraints(
            api = api,
            normalLayout = normalLayout,
            ids = ids,
            density = density,
            hideCustomActions = hideCustomActions,
            actionAlignLeft = actionAlignLeft,
            actionOrder = actionOrder,
        )
    }

    /**
     * 当 `albumView` 已经完成测量/布局时，直接按实际封面尺寸同步 `LayoutParams` 的 `goneMargin`，
     * 避免修改版 SystemUI 调整过封面尺寸时按钮行上下错位。
     */
    fun applyHiddenCoverGoneMarginsToViews(
        player: ViewGroup,
        albumView: View,
        title: View?,
        artist: View?,
    ) {
        val density = player.resources.displayMetrics.density
        val albumHeight = albumView.height.takeIf { it > 0 }
            ?: albumView.layoutParams?.height?.takeIf { it > 0 }
        val albumTopMargin = (albumView.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin ?: 0
        val albumExtent = albumHeight?.let { it + albumTopMargin.coerceAtLeast(0) }

        val ids = NativeIds.from(player.context)
        val actionsAnchor = ids.actions.takeIf { it != 0 }?.let { player.findViewById<View>(it) }
        val firstAction = ids.action0.takeIf { it != 0 }?.let { player.findViewById<View>(it) }
        val firstActionTopMargin = (firstAction?.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin

        val margins = computeHiddenCoverMargins(
            density = density,
            albumExtentPx = albumExtent,
            firstActionTopMarginPx = firstActionTopMargin,
        )
        title?.setLayoutParamsGoneMargin("goneStartMargin", margins.textGoneStartPx)
        artist?.setLayoutParamsGoneMargin("goneStartMargin", margins.textGoneStartPx)
        actionsAnchor?.setLayoutParamsGoneMargin("goneTopMargin", margins.actionsGoneTopPx)
        firstAction?.setLayoutParamsGoneMargin("goneTopMargin", margins.action0GoneTopPx)
    }

    fun applyToPlayer(constraintSet: Any, player: Any) {
        val api = resolveApi(constraintSet.javaClass.classLoader) ?: return
        api.applyTo(constraintSet, player)
    }

    private fun patchActionConstraints(
        api: ConstraintSetReflectionApi,
        normalLayout: Any,
        ids: NativeIds,
        density: Float,
        hideCustomActions: Boolean,
        actionAlignLeft: Boolean,
        actionOrder: Int,
    ) {
        val orderedIndices = resolveOrderedActionIndices(actionOrder)
        if (orderedIndices.isNotEmpty() && ids.actions != 0 && ids.actionButtons.all { it != 0 }) {
            val orderedIds = orderedIndices.map { ids.actionButtons[it] }
            orderedIds.forEachIndexed { index, viewId ->
                val leftTarget = orderedIds.getOrNull(index - 1) ?: ids.actions
                val rightTarget = orderedIds.getOrNull(index + 1) ?: ids.actions
                val leftSide = if (index == 0) SIDE_LEFT else SIDE_RIGHT
                val rightSide = if (index == orderedIds.lastIndex) SIDE_RIGHT else SIDE_LEFT
                api.connect(normalLayout, viewId, SIDE_LEFT, leftTarget, leftSide)
                api.connect(normalLayout, viewId, SIDE_RIGHT, rightTarget, rightSide)
            }
            api.setMargin(normalLayout, ids.action0, SIDE_START, 0)
            api.setMargin(
                normalLayout,
                orderedIds.first(),
                SIDE_START,
                (DEFAULT_FIRST_ACTION_START_DP * density).roundToInt(),
            )
        }
        if (actionAlignLeft && ids.action4 != 0) {
            api.clear(normalLayout, ids.action4, SIDE_RIGHT)
        }
        if (hideCustomActions) {
            if (ids.action0 != 0) {
                api.setVisibility(normalLayout, ids.action0, View.INVISIBLE)
            }
            if (ids.action4 != 0) {
                api.setVisibility(normalLayout, ids.action4, View.INVISIBLE)
            }
        }
    }

    private fun View.setLayoutParamsGoneMargin(fieldName: String, value: Int) {
        val lp = layoutParams ?: return
        try {
            val field = lp.javaClass.getField(fieldName)
            if (field.getInt(lp) != value) {
                field.setInt(lp, value)
                layoutParams = lp
            }
        } catch (_: Throwable) {
        }
    }

    private fun resolveApi(classLoader: ClassLoader?): ConstraintSetReflectionApi? {
        classLoader ?: return null
        apiCache[classLoader]?.let { return it }
        return runCatching {
            ConstraintSetReflectionApi.create(classLoader)
        }.getOrNull()?.also { apiCache[classLoader] = it }
    }

    private data class NativeIds(
        val albumArt: Int,
        val headerTitle: Int,
        val headerArtist: Int,
        val actions: Int,
        val action0: Int,
        val action4: Int,
        val actionButtons: List<Int>,
        val coverSource: Int,
        val mediaSeamless: Int,
    ) {
        companion object {
            @Suppress("DiscouragedApi")
            fun from(context: Context): NativeIds {
                val res = context.resources
                val pkg = context.packageName
                fun find(name: String): Int = res.getIdentifier(name, "id", pkg)
                val buttons = (0..4).map { find("action$it") }
                return NativeIds(
                    albumArt = find("album_art"),
                    headerTitle = find("header_title"),
                    headerArtist = find("header_artist"),
                    actions = find("actions"),
                    action0 = buttons[0],
                    action4 = buttons[4],
                    actionButtons = buttons,
                    coverSource = find("icon"),
                    mediaSeamless = find("media_seamless"),
                )
            }
        }
    }

    private class ConstraintSetReflectionApi private constructor(
        private val connectMethod: Method,
        private val setMarginMethod: Method,
        private val setGoneMarginMethod: Method?,
        private val clearMethod: Method?,
        private val setVisibilityMethod: Method?,
        private val applyToMethod: Method?,
        private val mConstraintsField: Field?,
    ) {
        fun connect(layout: Any, startId: Int, startSide: Int, endId: Int, endSide: Int) {
            try {
                connectMethod.invoke(layout, startId, startSide, endId, endSide)
            } catch (_: Throwable) {
            }
        }

        fun setMargin(layout: Any, viewId: Int, side: Int, margin: Int) {
            try {
                setMarginMethod.invoke(layout, viewId, side, margin)
            } catch (_: Throwable) {
            }
        }

        fun setGoneMargin(layout: Any, viewId: Int, side: Int, margin: Int) {
            val method = setGoneMarginMethod ?: return
            try {
                method.invoke(layout, viewId, side, margin)
            } catch (_: Throwable) {
            }
        }

        fun clear(layout: Any, viewId: Int, side: Int) {
            val method = clearMethod ?: return
            try {
                method.invoke(layout, viewId, side)
            } catch (_: Throwable) {
            }
        }

        fun setVisibility(layout: Any, viewId: Int, visibility: Int) {
            val method = setVisibilityMethod ?: return
            try {
                method.invoke(layout, viewId, visibility)
            } catch (_: Throwable) {
            }
        }

        fun applyTo(layout: Any, player: Any) {
            val method = applyToMethod ?: return
            try {
                method.invoke(layout, player)
            } catch (_: Throwable) {
            }
        }

        fun readAlbumExtentPx(layout: Any, albumArtId: Int): Int? {
            if (albumArtId == 0) return null
            val layoutObj = readConstraintLayoutObject(layout, albumArtId) ?: return null
            val height = runCatching {
                layoutObj.javaClass.getField("mHeight").getInt(layoutObj)
            }.getOrNull()?.takeIf { it > 0 } ?: return null
            val topMargin = runCatching {
                layoutObj.javaClass.getField("topMargin").getInt(layoutObj)
            }.getOrDefault(0).coerceAtLeast(0)
            return height + topMargin
        }

        fun readTopMarginPx(layout: Any, viewId: Int): Int? {
            if (viewId == 0) return null
            val layoutObj = readConstraintLayoutObject(layout, viewId) ?: return null
            return runCatching {
                layoutObj.javaClass.getField("topMargin").getInt(layoutObj)
            }.getOrNull()
        }

        private fun readConstraintLayoutObject(constraintSet: Any, viewId: Int): Any? {
            val map = mConstraintsField?.let { f ->
                runCatching { f.get(constraintSet) as? Map<*, *> }.getOrNull()
            } ?: return null
            val constraint = map[viewId] ?: return null
            return runCatching {
                constraint.javaClass.getField("layout").get(constraint)
            }.getOrNull()
        }

        companion object {
            fun create(classLoader: ClassLoader): ConstraintSetReflectionApi {
                val cls = classLoader.loadClass(CONSTRAINT_SET_CLASS)
                val intType = requireNotNull(Int::class.javaPrimitiveType)
                val connect = cls.getDeclaredMethod("connect", intType, intType, intType, intType)
                    .apply { isAccessible = true }
                val setMargin = cls.getDeclaredMethod("setMargin", intType, intType, intType)
                    .apply { isAccessible = true }
                val setGoneMargin = runCatching {
                    cls.getDeclaredMethod("setGoneMargin", intType, intType, intType)
                        .apply { isAccessible = true }
                }.getOrNull()
                val clear = runCatching {
                    cls.getDeclaredMethod("clear", intType, intType)
                        .apply { isAccessible = true }
                }.getOrNull()
                val setVisibility = runCatching {
                    cls.getDeclaredMethod("setVisibility", intType, intType)
                        .apply { isAccessible = true }
                }.getOrNull()
                val applyTo = runCatching {
                    val constraintLayoutClass = classLoader.loadClass(
                        "androidx.constraintlayout.widget.ConstraintLayout"
                    )
                    cls.getDeclaredMethod("applyTo", constraintLayoutClass)
                        .apply { isAccessible = true }
                }.getOrNull()
                val mConstraintsField = runCatching {
                    cls.getDeclaredField("mConstraints").apply { isAccessible = true }
                }.getOrNull()
                return ConstraintSetReflectionApi(
                    connectMethod = connect,
                    setMarginMethod = setMargin,
                    setGoneMarginMethod = setGoneMargin,
                    clearMethod = clear,
                    setVisibilityMethod = setVisibility,
                    applyToMethod = applyTo,
                    mConstraintsField = mConstraintsField,
                )
            }
        }
    }
}
