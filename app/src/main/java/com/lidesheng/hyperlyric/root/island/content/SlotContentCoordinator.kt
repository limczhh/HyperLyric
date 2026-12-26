package com.lidesheng.hyperlyric.root.island.content

import android.content.Context
import android.content.SharedPreferences
import android.view.View
import java.util.WeakHashMap
import java.util.Collections
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.isCountdownLine
import com.lidesheng.hyperlyric.lyric.view.isTitleLine
import com.lidesheng.hyperlyric.lyric.view.animation.FloatRange
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimPhase
import com.lidesheng.hyperlyric.lyric.view.animation.LyricEasing
import com.lidesheng.hyperlyric.lyric.view.animation.LyricSwitchAnimator
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaMetadataHelper
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.view.IslandLyricViewController
import com.lidesheng.hyperlyric.root.media.CurrentMediaInfoResolver
import com.lidesheng.hyperlyric.root.utils.HookLogger

/**
 * Applies one scheduled presentation to a slot and owns transitions between renderers.
 * Lyric and metadata assemblers only update content within their own display mode.
 */
internal object SlotContentCoordinator {
    private val renderedModes = Collections.synchronizedMap(WeakHashMap<View, Int>())
    private val pendingModeTransitions = Collections.synchronizedMap(WeakHashMap<View, ModeTransition>())

    private val fallbackOutPhase = LyricAnimPhase(
        durationMs = FALLBACK_OUT_DURATION_MS,
        easing = LyricEasing.ACCELERATE,
        alpha = FloatRange(1f, 0f),
    )
    private val fallbackInPhase = LyricAnimPhase(
        durationMs = FALLBACK_IN_DURATION_MS,
        easing = LyricEasing.STANDARD,
        alpha = FloatRange(0f, 1f),
    )

    fun invalidate(view: View? = null) {
        if (view == null) {
            val pendingViews = synchronized(pendingModeTransitions) {
                pendingModeTransitions.keys.toList()
            }
            pendingViews.forEach(LyricSwitchAnimator::cancelAnimation)
            renderedModes.clear()
            pendingModeTransitions.clear()
        } else {
            renderedModes.remove(view)
            pendingModeTransitions.remove(view)
        }
        view?.let(IslandLyricViewController::stopRecursively)
        IslandMetadataContentAssembler.invalidate(view)
        IslandSlotStyleAssembler.invalidate(view)
    }

    /**
     * Clears cached content/style state so the next scheduled presentation is re-applied,
     * without dropping which mode each slot currently shows. Mode-switch transitions need the
     * committed mode to tell a real mode change from a first render.
     */
    fun invalidateContent(view: View? = null) {
        IslandMetadataContentAssembler.invalidate(view)
        IslandSlotStyleAssembler.invalidate(view)
    }

    fun configureView(
        view: View,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mode: Int,
        mediaInfo: MediaMetadataHelper.MediaInfo = currentMediaInfo(view.context),
        force: Boolean = false,
        coverPaletteBackgroundIsDark: Boolean = true
    ) {
        val resolvedMode = renderedModes[view] ?: config.resolveContentMode(mode)
        val usePlainTextLyricClock = resolvedMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC &&
                config.lyricMarqueeEnabled && LyriconDataBridge.isTextMode
        IslandLyricViewController.useSharedMarqueeClock(
            view,
            resolvedMode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO ||
                    usePlainTextLyricClock,
            if (usePlainTextLyricClock) {
                LyriconDataBridge.currentPlainTextMarqueeOriginActiveTimeMs()
            } else {
                0L
            }
        )
        IslandSlotStyleAssembler.configureView(
            view = view,
            prefs = prefs,
            config = config,
            mode = resolvedMode,
            mediaInfo = mediaInfo,
            force = force,
            coverPaletteBackgroundIsDark = coverPaletteBackgroundIsDark
        )
    }

    fun applySlotContent(
        view: View,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mode: Int,
        force: Boolean = false,
        playbackActive: Boolean,
        suppressAnimation: Boolean = false,
        mediaInfo: MediaMetadataHelper.MediaInfo = currentMediaInfo(view.context),
        playbackClock: LyriconDataBridge.PlaybackClockReading =
            LyriconDataBridge.currentPlaybackClock(),
        playbackDuration: Long = mediaInfo.duration,
        onLineWillApply: ((Float) -> Boolean)? = null,
        onLineApplied: (() -> Unit)? = null,
        onLineCancelled: (() -> Unit)? = null,
        forceUnsplit: Boolean = false,
        allowNoLyricsPlaceholder: Boolean = false,
        coverPaletteBackgroundIsDark: Boolean = true
    ): Boolean {
        val resolvedMode = config.resolveContentMode(mode)
        val previousMode = renderedModes[view]
        val request = SlotRequest(
            prefs = prefs,
            config = config,
            resolvedMode = resolvedMode,
            force = force,
            mediaInfo = mediaInfo,
            playbackDuration = playbackDuration,
            onLineWillApply = onLineWillApply,
            onLineApplied = onLineApplied,
            onLineCancelled = onLineCancelled,
            forceUnsplit = forceUnsplit,
            allowNoLyricsPlaceholder = allowNoLyricsPlaceholder && config.presentation.hasPlaceholder,
            coverPaletteBackgroundIsDark = coverPaletteBackgroundIsDark,
        )
        val pending = pendingModeTransitions[view]
        val canAnimate = canAnimateModeSwitch(view, suppressAnimation)
        val continuing = pending != null && canAnimate &&
                pending.request.resolvedMode == resolvedMode && pending.isCurrentSong()
        if (pending != null && !continuing) LyricSwitchAnimator.cancelAnimation(view)

        if (previousMode != null && previousMode != resolvedMode && canAnimate &&
            isLyricMusicInfoMode(previousMode) && isLyricMusicInfoMode(resolvedMode) &&
            !isPlaceholderContentSwitch(view, config, resolvedMode, forceUnsplit, allowNoLyricsPlaceholder)
        ) {
            if (pending != null && continuing) {
                pending.request = request
                return false
            }
            return startModeTransition(view, previousMode, request)
        }

        if (previousMode != resolvedMode) {
            IslandLyricViewController.stopRecursively(view)
            IslandMetadataContentAssembler.invalidate(view)
        }
        return request.applyContent(
            view, playbackActive, playbackClock, suppressAnimation,
            preserveEntry = continuing && previousMode == resolvedMode,
        )
    }

    private fun SlotRequest.applyContent(
        view: View,
        playbackActive: Boolean,
        playbackClock: LyriconDataBridge.PlaybackClockReading,
        suppressAnimation: Boolean,
        committingTransition: Boolean = false,
        preserveEntry: Boolean = false,
    ): Boolean {
        renderedModes[view] = resolvedMode
        configureView(
            view = view,
            prefs = prefs,
            config = config,
            mode = resolvedMode,
            mediaInfo = mediaInfo,
            force = force,
            coverPaletteBackgroundIsDark = coverPaletteBackgroundIsDark
        )
        return if (resolvedMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC) {
            IslandLyricContentAssembler.apply(
                view = view,
                config = config,
                force = force,
                playbackActive = playbackActive,
                playbackClock = playbackClock,
                suppressAnimation = suppressAnimation,
                onLineWillApply = onLineWillApply,
                onLineApplied = onLineApplied,
                onLineCancelled = onLineCancelled,
                forceUnsplit = forceUnsplit,
                allowNoLyricsPlaceholder = allowNoLyricsPlaceholder,
                preserveOuterTransition = committingTransition,
                preserveUnchangedEntry = preserveEntry,
            )
        } else if (resolvedMode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO) {
            val changed = IslandMetadataContentAssembler.apply(
                view = view,
                prefs = prefs,
                config = config,
                mode = resolvedMode,
                force = force,
                lineSelection = resolveMetadataLineSelection(view, config, resolvedMode),
                mediaInfo = mediaInfo,
                playbackPosition = playbackClock.positionMs,
                playbackDuration = playbackDuration
            )
            IslandLyricViewController.applyPlaybackSnapshot(
                view = view,
                position = playbackClock.positionMs,
                playbackSpeed = playbackClock.playbackSpeed,
                activeTimeMs = playbackClock.activeTimeMs,
                active = playbackActive
            )
            if (committingTransition) onLineApplied?.invoke()
            changed
        } else {
            when (view) {
                is RichLyricLineView -> view.setMetadataLine(null)
                is SpaceGateRichLyricLineView -> view.setMetadataLine(null)
            }
            false
        }
    }

    fun updatePlaybackProgress(view: View, position: Long): Boolean {
        return IslandMetadataContentAssembler.updatePlaybackProgress(view, position)
    }

    private fun startModeTransition(
        view: View,
        previousMode: Int,
        request: SlotRequest,
    ): Boolean {
        val config = request.config
        IslandLyricViewController.stopRecursively(view)
        IslandMetadataContentAssembler.invalidate(view)
        configureView(
            view = view,
            prefs = request.prefs,
            config = config,
            mode = previousMode,
            mediaInfo = request.mediaInfo,
            force = request.force,
            coverPaletteBackgroundIsDark = request.coverPaletteBackgroundIsDark,
        )
        val hasVisibleContent = hasRenderableCommittedContent(view)
        val (outPhase, inPhase) = resolveModeSwitchPhases(config)
        val transition = ModeTransition(request)
        pendingModeTransitions[view] = transition
        LyricSwitchAnimator.switchContent(
            target = view,
            outPhase = outPhase.takeIf { hasVisibleContent },
            inPhase = inPhase,
            onFinished = { pendingModeTransitions.remove(view, transition) },
        ) { target ->
            if (!transition.isCurrentSong()) {
                resetTransitionAnimations(target)
                return@switchContent
            }
            transition.request.copy(force = true).applyContent(
                view = target,
                playbackActive = LyriconDataBridge.isPlaybackActive(),
                playbackClock = LyriconDataBridge.currentPlaybackClock(),
                suppressAnimation = true,
                committingTransition = true,
            )
        }
        return true
    }

    private fun resolveModeSwitchPhases(
        config: IslandSlotRuntimeConfig
    ): Pair<LyricAnimPhase, LyricAnimPhase> {
        if (!config.lyricAnimationEnabled) return fallbackOutPhase to fallbackInPhase
        val spec = config.lyricAnimationSpec
        val speedRate = config.lyricAnimationSpeedRate
        return spec.out.scaledForSpeed(speedRate) to spec.into.scaledForSpeed(speedRate)
    }

    private fun canAnimateModeSwitch(view: View, suppressAnimation: Boolean): Boolean =
        !suppressAnimation && view.parent != null && view.isAttachedToWindow

    private fun isLyricMusicInfoMode(mode: Int): Boolean =
        mode == RootConstants.ISLAND_CONTENT_MODE_LYRIC ||
                mode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO

    private fun isPlaceholderContentSwitch(
        view: View,
        config: IslandSlotRuntimeConfig,
        resolvedMode: Int,
        forceUnsplit: Boolean,
        allowNoLyricsPlaceholder: Boolean
    ): Boolean {
        if (hasPlaceholderCommittedContent(view)) return true
        if (resolvedMode != RootConstants.ISLAND_CONTENT_MODE_LYRIC) return false
        return IslandLyricContentAssembler.isPlaceholderPresentation(
            view = view,
            config = config,
            forceUnsplit = forceUnsplit,
            allowNoLyricsPlaceholder =
                allowNoLyricsPlaceholder && config.presentation.hasPlaceholder
        )
    }

    private fun hasPlaceholderCommittedContent(view: View): Boolean {
        val (primary, secondary) = when (view) {
            is RichLyricLineView -> view.committedLine to view.committedSecondaryLine
            is SpaceGateRichLyricLineView -> view.committedLine to view.committedSecondaryLine
            else -> return false
        }
        return primary?.isTitleLine() == true || secondary?.isTitleLine() == true
    }

    private fun hasRenderableCommittedContent(view: View): Boolean {
        val (primary, secondary) = when (view) {
            is RichLyricLineView -> view.committedLine to view.committedSecondaryLine
            is SpaceGateRichLyricLineView -> view.committedLine to view.committedSecondaryLine
            else -> return false
        }
        return isRenderableLine(primary) || isRenderableLine(secondary)
    }

    private fun isRenderableLine(line: IRichLyricLine?): Boolean =
        line != null && (
                !line.text.isNullOrBlank() ||
                        !line.words.isNullOrEmpty() ||
                        line.isCountdownLine()
                )

    private fun resetTransitionAnimations(view: View) {
        when (view) {
            is RichLyricLineView -> view.resetTransitionAnimations()
            is SpaceGateRichLyricLineView -> view.resetTransitionAnimations()
        }
    }

    private fun resolveMetadataLineSelection(
        view: View,
        config: IslandSlotRuntimeConfig,
        resolvedMode: Int
    ): IslandMetadataContentAssembler.MetadataLineSelection {
        if (resolvedMode != RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO) {
            return IslandMetadataContentAssembler.MetadataLineSelection.BOTH
        }
        if (config.resolveContentMode(config.leftMode) !=
            RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO ||
            config.resolveContentMode(config.rightMode) !=
            RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
        ) {
            return IslandMetadataContentAssembler.MetadataLineSelection.BOTH
        }
        return when (view.tag?.toString()) {
            IslandProbeUtils.LEFT_TEST_VIEW_TAG ->
                IslandMetadataContentAssembler.MetadataLineSelection.FIRST

            IslandProbeUtils.RIGHT_TEST_VIEW_TAG ->
                IslandMetadataContentAssembler.MetadataLineSelection.SECOND

            else -> IslandMetadataContentAssembler.MetadataLineSelection.BOTH
        }
    }

    private fun currentMediaInfo(context: Context): MediaMetadataHelper.MediaInfo {
        val targetPkg = LyriconDataBridge.currentLyricPackageName ?: ""
        return CurrentMediaInfoResolver.getMediaInfo(context, targetPkg, HookLogger)
    }

    private class ModeTransition(var request: SlotRequest) {
        private val songGeneration = LyriconDataBridge.songGeneration

        fun isCurrentSong(): Boolean = songGeneration == LyriconDataBridge.songGeneration
    }

    private data class SlotRequest(
        val prefs: SharedPreferences,
        val config: IslandSlotRuntimeConfig,
        val resolvedMode: Int,
        val force: Boolean,
        val mediaInfo: MediaMetadataHelper.MediaInfo,
        val playbackDuration: Long,
        val onLineWillApply: ((Float) -> Boolean)?,
        val onLineApplied: (() -> Unit)?,
        val onLineCancelled: (() -> Unit)?,
        val forceUnsplit: Boolean,
        val allowNoLyricsPlaceholder: Boolean,
        val coverPaletteBackgroundIsDark: Boolean,
    )

    private const val FALLBACK_OUT_DURATION_MS = 200
    private const val FALLBACK_IN_DURATION_MS = 250
}
