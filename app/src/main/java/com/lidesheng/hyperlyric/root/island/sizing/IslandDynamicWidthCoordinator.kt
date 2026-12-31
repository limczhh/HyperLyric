// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.sizing

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.content.SlotContentCoordinator
import com.lidesheng.hyperlyric.root.island.host.IslandHostFacade
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.presentation.IslandNativeRefreshCoordinator
import com.lidesheng.hyperlyric.root.island.presentation.IslandPresentationCoordinator
import com.lidesheng.hyperlyric.root.island.view.MaxWidthFrameLayout
import java.util.WeakHashMap

/**
 * Owns the root-scoped state and UI scheduling for dynamic slot width updates.
 *
 * The actual width math stays in [IslandLyricWidthCalculator]. This coordinator only reads the
 * current lyric View state, retains preflight candidates until the line is committed, and asks
 * the SystemUI host to relayout after a wrapper width changes.
 */
internal object IslandDynamicWidthCoordinator {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val refreshPending = WeakHashMap<ViewGroup, Boolean>()
    private val relayoutPending = WeakHashMap<ViewGroup, Boolean>()
    private val preflightTargets = WeakHashMap<ViewGroup, MutableMap<String, Float>>()

    /** Cancel host-scoped width work before a module generation leaves the process. */
    fun prepareForHotReload() {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(refreshPending) { refreshPending.clear() }
        synchronized(relayoutPending) { relayoutPending.clear() }
        synchronized(preflightTargets) { preflightTargets.clear() }
    }

    fun requestRefresh(rootView: ViewGroup) {
        val hostToken = IslandViewRegistry.tokenFor(rootView) ?: return
        val shouldPost = synchronized(refreshPending) {
            if (refreshPending[rootView] == true) {
                false
            } else {
                refreshPending[rootView] = true
                true
            }
        }
        if (!shouldPost) return

        mainHandler.post {
            synchronized(refreshPending) {
                refreshPending.remove(rootView)
            }
            refreshNow(rootView, hostToken)
        }
    }

    fun refreshNow(
        rootView: ViewGroup,
        hostToken: IslandViewRegistry.HostToken? = IslandViewRegistry.tokenFor(rootView),
    ) {
        if (hostToken == null || !rootView.isAttachedToWindow ||
            !IslandPresentationCoordinator.isCurrentHost(hostToken)
        ) return
        if (!IslandPresentationCoordinator.isPlaybackActive()) return
        val prefs = HookRuntimeContext.prefs ?: return
        val config = IslandSlotRuntimeConfig.from(prefs)
        if (refreshDynamicSlotWidths(rootView, config)) {
            scheduleSystemRelayout(rootView, hostToken)
        }
    }

    /**
     * Applies the candidate line width before the candidate line is committed to the lyric View.
     * Candidates remain available until the corresponding line-application callback clears them.
     */
    fun prepareLyricWidth(
        rootView: ViewGroup,
        viewTag: String,
        contentWidthPx: Float
    ): Boolean {
        val prefs = HookRuntimeContext.prefs ?: return false
        val config = IslandSlotRuntimeConfig.from(prefs)
        if (!config.geometry.isDynamicWidth ||
            config.modeForTag(viewTag) != RootConstants.ISLAND_CONTENT_MODE_LYRIC
        ) return false
        if (!IslandPresentationCoordinator.isPlaybackActive()) return false
        val hostToken = IslandViewRegistry.tokenFor(rootView) ?: return false
        if (!rootView.isAttachedToWindow ||
            !IslandPresentationCoordinator.isCurrentHost(hostToken)
        ) return false

        synchronized(preflightTargets) {
            preflightTargets.getOrPut(rootView) { hashMapOf() }[viewTag] = contentWidthPx
        }
        val changed = refreshDynamicSlotWidths(rootView, config)
        if (changed) {
            scheduleSystemRelayout(rootView, hostToken)
        }
        return changed
    }

    fun clearPreflight(rootView: ViewGroup, viewTag: String) {
        synchronized(preflightTargets) {
            val rootTargets = preflightTargets[rootView] ?: return
            rootTargets.remove(viewTag)
            if (rootTargets.isEmpty()) {
                preflightTargets.remove(rootView)
            }
        }
    }

    private fun refreshDynamicSlotWidths(
        rootView: ViewGroup,
        config: IslandSlotRuntimeConfig
    ): Boolean {
        if (!config.geometry.isDynamicWidth) return false
        // Every refresh must preserve candidates that are waiting for their line commit.
        val contentWidthOverrides = synchronized(preflightTargets) {
            preflightTargets[rootView]?.toMap().orEmpty()
        }

        // 非分离模式保留原有对唱宽度锁定；分离模式按各槽位实际内容自适应。
        val lockedToMaxWidth = shouldLockToMaxWidth(rootView, config)
        val slotBaseWidthDp = if (lockedToMaxWidth) {
            config.geometry.rightMaxWidthDp.toFloat()
        } else {
            val lyricOnly = config.dynamicWidthBasis ==
                    RootConstants.ISLAND_DYNAMIC_WIDTH_BASIS_LYRIC_ONLY
            listOf(
                dynamicSlotBaseWidthDp(
                    rootView,
                    IslandProbeUtils.LEFT_PARENT_NAME,
                    IslandProbeUtils.LEFT_TEST_VIEW_TAG,
                    config,
                    contentWidthOverrides[IslandProbeUtils.LEFT_TEST_VIEW_TAG],
                    lyricOnly
                ),
                dynamicSlotBaseWidthDp(
                    rootView,
                    IslandProbeUtils.RIGHT_PARENT_NAME,
                    IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
                    config,
                    contentWidthOverrides[IslandProbeUtils.RIGHT_TEST_VIEW_TAG],
                    lyricOnly
                )
            ).filterNotNull().maxOrNull() ?: return false
        }
        val baseWidthDp = slotBaseWidthDp.coerceIn(
            config.geometry.rightMinWidthDp.toFloat(),
            config.geometry.rightMaxWidthDp.toFloat()
        )

        var changed = false
        if (config.leftMode != RootConstants.ISLAND_CONTENT_MODE_NONE) {
            changed = updateDynamicSlotWidth(
                rootView,
                IslandProbeUtils.LEFT_PARENT_NAME,
                IslandProbeUtils.LEFT_TEST_VIEW_TAG,
                config,
                baseWidthDp
            ) || changed
        }
        if (config.rightMode != RootConstants.ISLAND_CONTENT_MODE_NONE) {
            changed = updateDynamicSlotWidth(
                rootView,
                IslandProbeUtils.RIGHT_PARENT_NAME,
                IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
                config,
                baseWidthDp
            ) || changed
        }
        return changed
    }

    /**
     * 对唱宽度锁定判定：动态宽度模式 + 至少一个槽位为歌词模式 + 当前歌词存在对唱行
     * （任意行 isAlignedRight=true，解析器已透传到内部模型）→ 锁定为用户设定最大宽度。
     * 固定宽度和分离歌词模式忽略；每次刷新按当前歌词重新判定，切歌自动解除。
     */
    private fun visibleMode(rootView: ViewGroup, config: IslandSlotRuntimeConfig, tag: String): Int {
        val mode = config.modeForTag(tag)
        if (mode == RootConstants.ISLAND_CONTENT_MODE_NONE) return mode
        val slot = rootView.findViewWithTag<View>(tag) ?: return mode
        return SlotContentCoordinator.committedMode(slot) ?: mode
    }

    private fun shouldLockToMaxWidth(rootView: ViewGroup, config: IslandSlotRuntimeConfig): Boolean {
        if (!config.geometry.isDynamicWidth || config.isSplitMode) return false
        val hasLyricSlot = visibleMode(rootView, config, IslandProbeUtils.LEFT_TEST_VIEW_TAG) ==
                RootConstants.ISLAND_CONTENT_MODE_LYRIC ||
                visibleMode(rootView, config, IslandProbeUtils.RIGHT_TEST_VIEW_TAG) ==
                RootConstants.ISLAND_CONTENT_MODE_LYRIC
        if (!hasLyricSlot) return false
        return LyriconDataBridge.currentSong?.lyrics?.any { it.isAlignedRight } == true
    }

    private fun dynamicSlotBaseWidthDp(
        rootView: ViewGroup,
        parentName: String,
        viewTag: String,
        config: IslandSlotRuntimeConfig,
        contentWidthOverridePx: Float? = null,
        lyricOnly: Boolean = false
    ): Float? {
        val contentMode = visibleMode(rootView, config, viewTag)
        if (lyricOnly && contentMode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO) {
            return null
        }
        val view = rootView.findViewWithTag<View>(viewTag) ?: return null
        val contentWidthPx = when (contentMode) {
            RootConstants.ISLAND_CONTENT_MODE_LYRIC ->
                contentWidthOverridePx ?: renderedContentWidthPx(view)
            RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO -> renderedContentWidthPx(view)
            else -> null
        } ?: return null
        return IslandLyricWidthCalculator.baseWidthDp(
            contentWidthPx = contentWidthPx,
            spec = dynamicLyricWidthSpec(rootView, parentName, config)
        )
    }

    /** Row models already retain text widths; read the current view instead of a second cache. */
    private fun renderedContentWidthPx(view: View): Float? = when (view) {
        is RichLyricLineView ->
            (if (view.main.isWrappedMultiLine) {
                view.main.displayWidth
            } else {
                maxOf(view.main.displayWidth, view.secondary.lineWidth)
            }) * view.renderScale
        is SpaceGateRichLyricLineView ->
            maxOf(view.main.lineWidth, view.secondary.lineWidth) * view.renderScale
        else -> null
    }

    private fun updateDynamicSlotWidth(
        rootView: ViewGroup,
        parentName: String,
        viewTag: String,
        config: IslandSlotRuntimeConfig,
        baseWidthDp: Float
    ): Boolean {
        val targetWidthPx = IslandLyricWidthCalculator.targetWidthPx(
            baseWidthDp = baseWidthDp,
            spec = dynamicLyricWidthSpec(rootView, parentName, config)
        ) ?: return false
        val wrapper = rootView.findViewWithTag<View>("${viewTag}_WRAPPER")
            as? MaxWidthFrameLayout ?: return false
        val configuredMaxWidthPx = config.geometry.widthPx(rootView, parentName) ?: return false
        val widthChanged = wrapper.desiredWidthPx != targetWidthPx ||
                wrapper.maxWidthPx != configuredMaxWidthPx
        if (!widthChanged) return false

        wrapper.maxWidthPx = configuredMaxWidthPx
        wrapper.desiredWidthPx = targetWidthPx
        val contentMaxWidthPx = (configuredMaxWidthPx - wrapper.paddingLeft - wrapper.paddingRight)
            .coerceAtLeast(0)
        for (i in 0 until wrapper.childCount) {
            val child = wrapper.getChildAt(i)
            if (child is RichLyricLineView) {
                child.setAutoWrapMaxWidthPx(contentMaxWidthPx)
            }
        }
        // Keep MATCH_PARENT: desiredWidthPx participates in native pre-measurement,
        // while the final parent spec bounds the visible lyric viewport.
        wrapper.requestLayout()
        wrapper.parent?.requestLayout()
        rootView.requestLayout()
        return true
    }

    private fun scheduleSystemRelayout(
        rootView: ViewGroup,
        hostToken: IslandViewRegistry.HostToken
    ) {
        val shouldPost = synchronized(relayoutPending) {
            if (relayoutPending[rootView] == true) {
                false
            } else {
                relayoutPending[rootView] = true
                true
            }
        }
        if (!shouldPost) return

        mainHandler.post {
            try {
                if (!rootView.isAttachedToWindow ||
                    !IslandPresentationCoordinator.isCurrentHost(hostToken)
                ) return@post
                when (hostToken.kind) {
                    IslandViewRegistry.HostKind.REAL -> {
                        if (!IslandPresentationCoordinator.isPlaybackActive()) return@post
                        if (IslandHostFacade.hasDedicatedWidthRefresh(rootView)) {
                            IslandHostFacade.triggerSystemRelayout(rootView)
                            return@post
                        }
                        IslandNativeRefreshCoordinator.request(
                            onComplete = { refreshedRoot ->
                                // Xiaomi rebuilds the module hierarchy during the native update.
                                // Re-read the lyric width after that callback in case the rebuild
                                // replaced the injected wrapper or applied a newer lyric line.
                                requestRefresh(refreshedRoot)
                            },
                            targetToken = hostToken,
                            onUnavailable = {
                                if (rootView.isAttachedToWindow &&
                                    IslandPresentationCoordinator.isCurrentHost(hostToken) &&
                                    IslandPresentationCoordinator.isPlaybackActive()
                                ) {
                                    IslandHostFacade.triggerSystemRelayout(rootView)
                                }
                            }
                        )
                    }

                    IslandViewRegistry.HostKind.FAKE -> {
                        // Fake is owned by Xiaomi's animation tree. Its local wrapper must be
                        // measured, but it must not trigger the real window relayout protocol.
                        rootView.requestLayout()
                    }
                }
            } finally {
                synchronized(relayoutPending) {
                    relayoutPending.remove(rootView)
                }
            }
        }
    }

    private fun dynamicLyricWidthSpec(
        rootView: ViewGroup,
        parentName: String,
        config: IslandSlotRuntimeConfig
    ): IslandLyricWidthSpec {
        return IslandLyricWidthSpec(
            density = rootView.resources.displayMetrics.density,
            paddingLeftPx = config.geometry.paddingLeftPx(rootView, parentName),
            paddingRightPx = config.geometry.paddingRightPx(rootView, parentName),
            minWidthDp = config.geometry.minWidthDp(parentName),
            maxWidthDp = config.geometry.maxWidthDp(parentName),
            isLeft = config.geometry.isLeftParent(parentName),
            showAlbum = config.geometry.showAlbum,
            showRhythm = config.geometry.showRhythm
        )
    }
}
