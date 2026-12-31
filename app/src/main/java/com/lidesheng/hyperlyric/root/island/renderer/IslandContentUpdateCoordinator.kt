// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.renderer

import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.common.LyricTextColorStylePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.SuperIslandContentStylePolicy
import com.lidesheng.hyperlyric.common.media.MediaMetadataHelper
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.content.SlotContentCoordinator
import com.lidesheng.hyperlyric.root.island.content.IslandSlotStyleAssembler
import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.island.host.IslandHostFacade
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.presentation.IslandPresentationCoordinator
import com.lidesheng.hyperlyric.root.island.sizing.IslandDynamicWidthCoordinator
import com.lidesheng.hyperlyric.root.media.CurrentMediaInfoResolver
import com.lidesheng.hyperlyric.root.utils.CoverColorHelper
import com.lidesheng.hyperlyric.root.utils.HookLogger

/**
 * Updates the content and visual style of already injected island slots.
 *
 * Host lifecycle and playback transitions stay in their own coordinators. This object only
 * translates the current lyric/media state into view updates and keeps the dynamic-width
 * preflight callbacks next to the content application that owns them.
 */
internal object IslandContentUpdateCoordinator {

    fun invalidate() {
        SlotContentCoordinator.invalidateContent()
    }

    fun updateContentForView(
        view: ViewGroup,
        packageName: String,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        playbackActive: Boolean,
        hostKind: IslandViewRegistry.HostKind,
        suppressAnimation: Boolean = false,
    ) {
        val mediaInfo = CurrentMediaInfoResolver.getMediaInfo(view.context, packageName, HookLogger)
        prepareSharedCoverPalette(mediaInfo, prefs)
        if (hostKind == IslandViewRegistry.HostKind.REAL) {
            IslandHostFacade.updateHostGlow(view, prefs)
            IslandHostFacade.updateProgressGlow(view, packageName, mediaInfo, prefs)
        }
        updateSlot(
            view,
            IslandProbeUtils.LEFT_TEST_VIEW_TAG,
            config.leftMode,
            prefs,
            config,
            mediaInfo,
            playbackActive,
            suppressAnimation
        )
        updateSlot(
            view,
            IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
            config.rightMode,
            prefs,
            config,
            mediaInfo,
            playbackActive,
            suppressAnimation
        )
        if (hostKind == IslandViewRegistry.HostKind.REAL) {
            IslandMusicWaveColorHooker.refresh()
        }
        updateMonochromeIconTextColor(view, config)
    }

    /**
     * Refreshes music-information slots, including scheduled replacements, after a metadata callback.
     * Lyric slots stay untouched so a player changing its title metadata cannot restart lyric
     * content or its transition state.
     */
    fun updateMetadataForView(
        view: ViewGroup,
        packageName: String,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        playbackActive: Boolean,
        hostKind: IslandViewRegistry.HostKind
    ) {
        val mediaInfo = CurrentMediaInfoResolver.getMediaInfo(view.context, packageName, HookLogger)
        prepareSharedCoverPalette(mediaInfo, prefs)
        if (hostKind == IslandViewRegistry.HostKind.REAL) {
            IslandHostFacade.updateHostGlow(view, prefs)
            IslandHostFacade.updateProgressGlow(view, packageName, mediaInfo, prefs)
        }
        updateMetadataSlot(
            view = view,
            tag = IslandProbeUtils.LEFT_TEST_VIEW_TAG,
            mode = config.leftMode,
            prefs = prefs,
            config = config,
            mediaInfo = mediaInfo,
            playbackActive = playbackActive
        )
        updateMetadataSlot(
            view = view,
            tag = IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
            mode = config.rightMode,
            prefs = prefs,
            config = config,
            mediaInfo = mediaInfo,
            playbackActive = playbackActive
        )
        if (hostKind == IslandViewRegistry.HostKind.REAL) {
            IslandMusicWaveColorHooker.refresh()
        }
        updateMonochromeIconTextColor(view, config)
    }

    /**
     * Updates only dynamic playback fields in already-rendered music-information slots.
     * This is called from the high-frequency position path and must not touch lyric content.
     */
    fun updatePlaybackProgressForViews(
        rootView: ViewGroup,
        slotViews: Iterable<View>,
        position: Long
    ) {
        var contentChanged = false
        slotViews.forEach { slotView ->
            if (!SlotContentCoordinator.updatePlaybackProgress(slotView, position)) {
                return@forEach
            }
            contentChanged = true
        }
        if (contentChanged) {
            IslandDynamicWidthCoordinator.requestRefresh(rootView)
        }
    }

    fun updateLyricContentForView(
        view: ViewGroup,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        playbackActive: Boolean
    ) {
        val currentPackage = LyriconDataBridge.currentLyricPackageName.orEmpty()
        val mediaInfo = LyriconDataBridge.currentResolvedMediaInfo?.takeIf {
            currentPackage.isEmpty() || it.identity.packageName == currentPackage
        } ?: CurrentMediaInfoResolver.getMediaInfo(
            view.context, currentPackage, HookLogger
        )
        updateLyricSlot(
            view,
            IslandProbeUtils.LEFT_TEST_VIEW_TAG,
            config.leftMode,
            prefs,
            config,
            mediaInfo,
            playbackActive
        )
        updateLyricSlot(
            view,
            IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
            config.rightMode,
            prefs,
            config,
            mediaInfo,
            playbackActive
        )
    }

    fun updateTextColorsForView(
        view: ViewGroup,
        packageName: String,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig
    ) {
        val mediaInfo = CurrentMediaInfoResolver.getMediaInfo(view.context, packageName, HookLogger)
        prepareSharedCoverPalette(mediaInfo, prefs)
        updateSlotColors(
            view,
            IslandProbeUtils.LEFT_TEST_VIEW_TAG,
            config.leftMode,
            prefs,
            config,
            mediaInfo
        )
        updateSlotColors(
            view,
            IslandProbeUtils.RIGHT_TEST_VIEW_TAG,
            config.rightMode,
            prefs,
            config,
            mediaInfo
        )
        updateMonochromeIconTextColor(view, config)
    }

    private fun updateMonochromeIconTextColor(
        view: ViewGroup,
        config: IslandSlotRuntimeConfig
    ) {
        val leftColor = if (config.leftMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC) {
            view.findViewWithTag<View>(IslandProbeUtils.LEFT_TEST_VIEW_TAG)
                ?.let(IslandSlotStyleAssembler::primaryTextColor)
        } else {
            null
        }
        val rightColor = if (config.rightMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC) {
            view.findViewWithTag<View>(IslandProbeUtils.RIGHT_TEST_VIEW_TAG)
                ?.let(IslandSlotStyleAssembler::primaryTextColor)
        } else {
            null
        }
        IslandAlbumCoverStyleHooker.updateLyricTextColor(view, leftColor ?: rightColor)
    }

    fun forEachActiveHost(
        update: (
            ViewGroup,
            String,
            SharedPreferences,
            IslandSlotRuntimeConfig
    ) -> Unit
    ) {
        if (!IslandPresentationCoordinator.shouldRenderInjectedIsland()) return
        val packageName = LyriconDataBridge.currentLyricPackageName
            ?.takeIf { it.isNotEmpty() }
            ?: return
        val expectedLyricVersion = LyriconDataBridge.versionCounter.get()
        val expectedPresentationRevision =
            IslandPresentationCoordinator.currentPresentationRevision()

        val hosts = IslandPresentationCoordinator.snapshotAttachedHosts(packageName)

        hosts.forEach { token ->
            if (!IslandPresentationCoordinator.isCurrentHost(token) ||
                !isColorUpdateCurrent(
                    packageName,
                    expectedLyricVersion,
                    expectedPresentationRevision
                )
            ) return@forEach
            val prefs = HookRuntimeContext.prefs ?: return@forEach
            update(
                token.root,
                packageName,
                prefs,
                IslandSlotRuntimeConfig.from(prefs)
            )
        }
    }

    private fun isColorUpdateCurrent(
        packageName: String,
        expectedLyricVersion: Int,
        expectedPresentationRevision: Long
    ): Boolean {
        return IslandPresentationCoordinator.isCurrentPresentation(
            expectedPresentationRevision
        ) &&
                LyriconDataBridge.versionCounter.get() == expectedLyricVersion &&
                LyriconDataBridge.currentLyricPackageName == packageName &&
                IslandPresentationCoordinator.shouldRenderInjectedIsland()
    }

    private fun updateLyricSlot(
        view: ViewGroup,
        tag: String,
        mode: Int,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackActive: Boolean
    ) {
        if (mode != RootConstants.ISLAND_CONTENT_MODE_LYRIC) return
        // Route each lyric refresh through the same mode/style resolver as an initial attach.
        // This retires metadata state on return to lyrics and activates real metadata rendering
        // when a no-lyrics or outro policy takes over.
        if (updateSlot(view, tag, mode, prefs, config, mediaInfo, playbackActive)) {
            IslandDynamicWidthCoordinator.requestRefresh(view)
        }
    }

    private fun updateSlot(
        view: ViewGroup,
        tag: String,
        mode: Int,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackActive: Boolean,
        suppressAnimation: Boolean = false,
    ): Boolean {
        val slotView = view.findViewWithTag<View>(tag) ?: return false
        val contentChanged = SlotContentCoordinator.applySlotContent(
            view = slotView,
            prefs = prefs,
            config = config,
            mode = mode,
            // Let applySlotContent configure the actual text paint first, then build the split
            // line from that paint. This keeps the split boundary in sync with custom fonts and
            // weight changes during a full island refresh.
            playbackActive = playbackActive,
            suppressAnimation = suppressAnimation,
            mediaInfo = mediaInfo,
            coverPaletteBackgroundIsDark = config.effectiveBackgroundIsDark,
            onLineWillApply = { contentWidthPx ->
                IslandDynamicWidthCoordinator.prepareLyricWidth(
                    view,
                    tag,
                    contentWidthPx
                )
            },
            onLineApplied = {
                IslandDynamicWidthCoordinator.clearPreflight(view, tag)
                IslandDynamicWidthCoordinator.refreshNow(view)
            },
            onLineCancelled = {
                IslandDynamicWidthCoordinator.clearPreflight(view, tag)
            }
        )
        if (config.resolveContentMode(mode) == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO) {
            // Styling or rebuilding a slot can change its width even when its text is unchanged.
            IslandDynamicWidthCoordinator.requestRefresh(view)
        }
        return contentChanged
    }

    private fun updateMetadataSlot(
        view: ViewGroup,
        tag: String,
        mode: Int,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackActive: Boolean
    ) {
        if (config.resolveContentMode(mode) !=
            RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
        ) return
        updateSlot(view, tag, mode, prefs, config, mediaInfo, playbackActive)
    }

    private fun updateSlotColors(
        view: ViewGroup,
        tag: String,
        mode: Int,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mediaInfo: MediaMetadataHelper.MediaInfo
    ) {
        if (mode == RootConstants.ISLAND_CONTENT_MODE_NONE) return
        val slotView = view.findViewWithTag<View>(tag) ?: return
        SlotContentCoordinator.configureView(
            view = slotView,
            prefs = prefs,
            config = config,
            mode = mode,
            mediaInfo = mediaInfo,
            coverPaletteBackgroundIsDark = config.effectiveBackgroundIsDark
        )
        IslandDynamicWidthCoordinator.requestRefresh(view)
    }

    /**
     * The MediaSession artwork is the only color source. Populate the shared palette before
     * individual consumers render so their color lifecycle does not depend on MusicWave
     * callbacks, which disappear when an external-device icon occupies that island slot.
     */
    private fun prepareSharedCoverPalette(
        mediaInfo: MediaMetadataHelper.MediaInfo,
        prefs: SharedPreferences
    ) {
        val primaryLineColorStyle = LyricTextColorStylePolicy.readLineStyle(
            prefs,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG
        )
        val secondaryLineColorStyle = LyricTextColorStylePolicy.readLineStyle(
            prefs,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG
        )
        val usesCoverPalette =
            LyricTextColorStylePolicy.usesCoverColor(
                LyricTextColorStylePolicy.read(prefs)
            ) ||
                    LyricTextColorStylePolicy.lineStyleUsesCoverColor(primaryLineColorStyle) ||
                    LyricTextColorStylePolicy.lineStyleUsesCoverColor(secondaryLineColorStyle) ||
                    SuperIslandContentStylePolicy.usesMusicWaveCoverColor(
                        SuperIslandContentStylePolicy.readMusicWaveStyle(prefs)
                    ) ||
                    prefs.getInt(
                        RootConstants.KEY_HOOK_ISLAND_GLOW_COLOR_MODE,
                        RootConstants.DEFAULT_HOOK_ISLAND_GLOW_COLOR_MODE
                    ) != RootConstants.ISLAND_GLOW_COLOR_MODE_DEFAULT
        if (!usesCoverPalette) return

        val rawAlbumArt = mediaInfo.albumArt
        val previousArtworkRevision = CoverColorHelper.currentArtworkRequest()?.revision
        val artworkRequest = CoverColorHelper.ensureArtworkColors(mediaInfo)
        if (rawAlbumArt == null || rawAlbumArt.isRecycled) {
            if (previousArtworkRevision != null &&
                CoverColorHelper.currentArtworkRequest() == null
            ) {
                IslandMusicWaveColorHooker.refresh()
            }
            return
        }
        if (artworkRequest != null && artworkRequest.revision != previousArtworkRevision) {
            IslandMusicWaveColorHooker.refresh()
        }
    }
}
