// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.content

import android.text.TextPaint
import android.view.View
import com.lidesheng.hyperlyric.lyric.policy.METADATA_KEY_AMLL_TTML_SOURCE
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.policy.METADATA_RESOLVED_SECONDARY_CONTENT
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_AUTO_WRAP
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_SECONDARY_PLACEHOLDER
import com.lidesheng.hyperlyric.lyric.policy.LyricPresentation
import com.lidesheng.hyperlyric.lyric.policy.LyricPresentationResolver
import com.lidesheng.hyperlyric.lyric.policy.RichLyricLineSplitter
import com.lidesheng.hyperlyric.lyric.policy.LyricSecondaryContent
import com.lidesheng.hyperlyric.lyric.policy.LyricSecondaryContentTransformer
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import com.lidesheng.hyperlyric.lyric.view.METADATA_NEXT_LINE_PREVIEW
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.sameLyricRow
import com.lidesheng.hyperlyric.lyric.view.isCountdownLine
import com.lidesheng.hyperlyric.lyric.view.isTitleLine
import com.lidesheng.hyperlyric.lyric.policy.METADATA_KEY_AUTHOR_CREDIT
import com.lidesheng.hyperlyric.lyric.view.animation.LyricSwitchAnimator
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.view.IslandLyricViewController
import java.util.Collections
import java.util.WeakHashMap

internal object IslandLyricContentAssembler {
    private val pendingTransitionSignatures = Collections.synchronizedMap(WeakHashMap<View, String>())

    fun hasCommittedPlaceholder(view: View): Boolean = appliedPresentation(view)?.hasPlaceholder() == true

    fun hasPendingTransition(view: View): Boolean = pendingTransitionSignatures.containsKey(view)

    fun updateCombinedSignature(
        view: View,
        primary: IRichLyricLine?,
        secondary: IRichLyricLine?,
        styleSignature: String
    ) {
        val presentationSignature = presentationSignature(LyricPresentation(primary, secondary))
        IslandSlotContentSignatureCache.set(
            view,
            "music_info_lyric|$presentationSignature|$styleSignature"
        )
    }

    fun isPlaceholderPresentation(
        view: View,
        config: IslandSlotRuntimeConfig,
        forceUnsplit: Boolean,
        allowNoLyricsPlaceholder: Boolean
    ): Boolean = resolvePresentation(view, config, forceUnsplit, allowNoLyricsPlaceholder).hasPlaceholder()

    private fun LyricPresentation.hasPlaceholder(): Boolean =
        primary.isTitleLine() || secondary.isTitleLine()

    private fun resolvePresentation(
        view: View,
        config: IslandSlotRuntimeConfig,
        forceUnsplit: Boolean,
        allowNoLyricsPlaceholder: Boolean
    ): LyricPresentation = if (forceUnsplit) {
        processedPresentation(config, allowNoLyricsPlaceholder)
    } else {
        buildSlotLyricPresentation(view, config, isLeft = view.tag == IslandProbeUtils.LEFT_TEST_VIEW_TAG)
    }

    fun apply(
        view: View,
        config: IslandSlotRuntimeConfig,
        force: Boolean,
        playbackActive: Boolean,
        playbackClock: LyriconDataBridge.PlaybackClockReading,
        suppressAnimation: Boolean,
        onLineWillApply: ((Float) -> Boolean)?,
        onLineApplied: (() -> Unit)?,
        onLineCancelled: (() -> Unit)?,
        forceUnsplit: Boolean = false,
        allowNoLyricsPlaceholder: Boolean = false,
        preserveOuterTransition: Boolean = false,
        preserveUnchangedEntry: Boolean = false,
        combinedPrimaryLine: IRichLyricLine? = null,
        isCombinedMusicInfoLyric: Boolean = false
    ): Boolean {
        val targetPresentation = if (isCombinedMusicInfoLyric) {
            val lyricPrimary = processedPresentation(
                config = config.copy(swapSecondary = false),
                allowNoLyricsPlaceholder = false
            ).primary
            LyricPresentation(
                primary = combinedPrimaryLine,
                secondary = lyricPrimary
            )
        } else {
            resolvePresentation(view, config, forceUnsplit, allowNoLyricsPlaceholder)
        }
        val targetLine = targetPresentation.primary
        val nextLinePreviewEnabledForView = !isCombinedMusicInfoLyric && (
            targetLine?.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true ||
                    targetPresentation.secondary?.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true
        )
        val targetLineSignature = presentationSignature(targetPresentation)
        val signaturePrefix = if (isCombinedMusicInfoLyric) "music_info_lyric" else "lyric"
        val effectiveStyleSignature = config.styleSignatureForMode(
            if (isCombinedMusicInfoLyric) {
                RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
            } else {
                RootConstants.ISLAND_CONTENT_MODE_LYRIC
            }
        )
        val signature = "$signaturePrefix|$targetLineSignature|$effectiveStyleSignature"
        val useSharedMarqueeClock = config.lyricMarqueeEnabled && LyriconDataBridge.isTextMode
        val marqueeClockOriginActiveTimeMs = if (useSharedMarqueeClock) {
            LyriconDataBridge.currentPlainTextMarqueeOriginActiveTimeMs()
        } else {
            0L
        }
        val isPendingSameTransition = pendingTransitionSignatures[view] == signature ||
                pendingInternalPresentation(view)?.let(::presentationSignature) == targetLineSignature
        if (!force && IslandSlotContentSignatureCache.get(view) == signature &&
            (appliedLineSignature(view) == targetLineSignature || isPendingSameTransition)
        ) {
            IslandLyricViewController.useSharedMarqueeClock(
                view,
                useSharedMarqueeClock,
                marqueeClockOriginActiveTimeMs
            )
            // Keep the outgoing row untouched while its exit phase or next-line promotion is running.
            if (!isPendingSameTransition) {
                applyPlaybackSnapshot(view, playbackActive, playbackClock)
            }
            return false
        }

        val suppressContentAnimation = suppressAnimation || nextLinePreviewEnabledForView ||
                view.parent == null || !view.isAttachedToWindow
        val transitionScope = transitionScope(view, targetPresentation)
        val shouldAnimate = config.lyricAnimationEnabled && !suppressContentAnimation &&
                transitionScope != LyricTransitionScope.NONE
        val keepEntry = preserveUnchangedEntry && transitionScope == LyricTransitionScope.NONE
        if (!preserveOuterTransition && !keepEntry) {
            resetTransitionAnimations(view)
        }
        val lyricVersion = LyriconDataBridge.versionCounter.get()
        val songAtSubmission = LyriconDataBridge.currentSong
        val applyLine: (View) -> Unit = { target ->
            pendingTransitionSignatures.remove(target)
            // A non-animated creation/restoration owns the initial active state. Once a View is
            // live, playback callbacks remain authoritative; delayed line commits must never
            // replay a state captured before their animation or width preflight.
            if (!shouldAnimate) {
                IslandLyricViewController.setPlaybackActive(target, playbackActive)
            }

            var lineSubmissionInProgress = true
            val onCommitted: () -> Unit = {
                // Dynamic-width preflight and next-line promotion can both defer the real line
                // commit even when the outer content animation is disabled. Anchor media time
                // only after the renderer has accepted the new line, otherwise the seek applies
                // to the old renderer and the new renderer draws one stale frame.
                val clockAtCommit = if (shouldAnimate || !lineSubmissionInProgress) {
                    LyriconDataBridge.currentPlaybackClock()
                } else {
                    playbackClock
                }
                IslandLyricViewController.useSharedMarqueeClock(
                    target,
                    useSharedMarqueeClock,
                    marqueeClockOriginActiveTimeMs
                )
                IslandLyricViewController.synchronizePosition(
                    target,
                    clockAtCommit.positionMs,
                    clockAtCommit.playbackSpeed,
                    clockAtCommit.activeTimeMs,
                    onlyChangedRows = true
                )
                if (config.lyricMarqueeEnabled) {
                    target.post {
                        if (LyriconDataBridge.versionCounter.get() == lyricVersion &&
                            LyriconDataBridge.currentSong === songAtSubmission &&
                            IslandSlotContentSignatureCache.get(target) == signature
                        ) {
                            when (target) {
                                is RichLyricLineView -> target.requestStartMarquee()
                                is SpaceGateRichLyricLineView -> target.requestStartMarquee()
                            }
                        }
                    }
                }
                onLineApplied?.invoke()
            }
            when (target) {
                is RichLyricLineView -> {
                    target.setLineWithCallbacks(
                        targetLine,
                        onMainLineWillApply = onLineWillApply,
                        onMainLineApplied = onCommitted,
                        onMainLineCancelled = onLineCancelled,
                        secondaryLine = targetPresentation.secondary
                    )
                }

                is SpaceGateRichLyricLineView -> {
                    target.setLineWithCallbacks(
                        targetLine,
                        onMainLineWillApply = onLineWillApply,
                        onMainLineApplied = onCommitted,
                        onMainLineCancelled = onLineCancelled,
                        secondaryLine = targetPresentation.secondary
                    )
                }
            }
            lineSubmissionInProgress = false
        }

        if (shouldAnimate) {
            val spec = config.lyricAnimationSpec
            val speedRate = config.lyricAnimationSpeedRate
            val outPhase = spec.out.scaledForSpeed(speedRate)
            val inPhase = spec.into.scaledForSpeed(speedRate)
            when (view) {
                is RichLyricLineView, is SpaceGateRichLyricLineView -> {
                    // 对唱行有自己的时间轴:它换行时另一行还在唱,整块一起播会把仍在唱的那一行
                    // 也淡出再淡入。只对**变了的那一行**播换行预设,另一行原样留在屏上。
                    val transitionView = when (transitionScope) {
                        LyricTransitionScope.MAIN_ROW -> mainRowOf(view) ?: view
                        LyricTransitionScope.SECONDARY_ROW -> secondaryRowOf(view) ?: view
                        else -> view
                    }
                    pendingTransitionSignatures[view] = signature
                    LyricSwitchAnimator.switchContent(
                        transitionView,
                        outPhase,
                        inPhase
                    ) {
                        if (LyriconDataBridge.versionCounter.get() == lyricVersion &&
                            LyriconDataBridge.currentSong === songAtSubmission
                        ) {
                            applyLine(view)
                        } else {
                            resetTransitionAnimations(view)
                        }
                    }
                }

                else -> applyLine(view)
            }
        } else {
            applyLine(view)
        }
        IslandSlotContentSignatureCache.set(view, signature)
        return true
    }

    private fun buildSlotLyricPresentation(
        view: View,
        config: IslandSlotRuntimeConfig,
        isLeft: Boolean
    ): LyricPresentation {
        val rawPresentation = processedPresentation(config)
        val rawLine = rawPresentation.primary
        if (!config.isSplitMode || rawLine == null) return rawPresentation
        if (rawLine.text.isNullOrEmpty() && rawLine.isCountdownLine()) {
            return if (isLeft) {
                LyricPresentation(primary = null)
            } else {
                rawPresentation
            }
        }

        val useDuetSlots = config.autoDuet && LyriconDataBridge.currentSongHasDuet &&
                (config.amllDuetPerformance ||
                        rawLine.metadata?.getBoolean(METADATA_KEY_AMLL_TTML_SOURCE) != true)
        val previewLine = if (useDuetSlots &&
            rawLine.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true
        ) {
            LyriconDataBridge.currentNextLyricLine?.let { next ->
                LyricPresentationResolver.resolve(
                    activeLines = listOf(next),
                    nextLine = null,
                    songLines = LyriconDataBridge.currentSong?.lyrics,
                    settings = config.lyricContentDisplay,
                    autoDuet = true
                ).primary
            }
        } else {
            null
        }
        val density = view.resources.displayMetrics.density
        val fallbackPaint by lazy {
            TextPaint().apply { textSize = config.textSizeSp.toFloat() * density }
        }
        val textPaint by lazy {
            when (view) {
                is RichLyricLineView -> TextPaint(view.main.textPaint)
                is SpaceGateRichLyricLineView -> TextPaint(view.main.textPaint)
                else -> fallbackPaint
            }.takeIf { it.textSize > 0f } ?: fallbackPaint
        }
        val secondaryPaint by lazy {
            when (view) {
                is RichLyricLineView -> TextPaint(view.secondary.textPaint)
                is SpaceGateRichLyricLineView -> TextPaint(view.secondary.textPaint)
                else -> TextPaint(textPaint).apply {
                    textSize *= config.textSizeRatio
                }
            }.takeIf { it.textSize > 0f } ?: TextPaint(textPaint).apply {
                textSize *= config.textSizeRatio
            }
        }

        val displaySettings = config.lyricContentDisplay
        val rawHasSecondaryContent = rawPresentation.secondary != null ||
                rawLine.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true ||
                (displaySettings.showBackgroundVocal && !rawLine.secondary.isNullOrEmpty()) ||
                (displaySettings.showTranslation && !rawLine.translation.isNullOrEmpty()) ||
                (displaySettings.showRoma && !rawLine.roma.isNullOrEmpty())

        val validMultiLineScale = if (config.multiLineScale.isFinite() && config.multiLineScale > 0f) {
            config.multiLineScale
        } else {
            1f
        }
        fun physicalContentWidthPx(widthDp: Int, parentName: String): Float {
            val wrapperWidthPx = widthDp * density
            val paddingPx = config.geometry.paddingLeftPx(view, parentName) +
                    config.geometry.paddingRightPx(view, parentName)
            return (wrapperWidthPx - paddingPx).coerceAtLeast(1f)
        }

        val physicalLeftMaxPx = physicalContentWidthPx(
            config.geometry.leftMaxWidthDp, IslandProbeUtils.LEFT_PARENT_NAME
        )
        val physicalRightMaxPx = physicalContentWidthPx(
            config.geometry.rightMaxWidthDp, IslandProbeUtils.RIGHT_PARENT_NAME
        )
        val physicalTotalMaxPx = physicalLeftMaxPx + physicalRightMaxPx
        // Align with RichLyricLineView: evaluate AUTO_WRAP against the current line's *actual*
        // rendered secondary content, not the song-level lane (so a translationless line inside a
        // translated song can still wrap to the secondary row).
        val actualFallbackContent = when {
            rawPresentation.secondary != null -> LyricSecondaryContent.OVERLAPPING_LINE
            rawLine.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true ->
                LyricSecondaryContent.NEXT_LINE
            rawPresentation.secondaryContent == LyricSecondaryContent.TRANSLATION &&
                    displaySettings.showTranslation &&
                    (!rawLine.translation.isNullOrBlank() || !rawLine.translationWords.isNullOrEmpty()) ->
                LyricSecondaryContent.TRANSLATION
            rawPresentation.secondaryContent == LyricSecondaryContent.ROMA &&
                    displaySettings.showRoma &&
                    !rawLine.roma.isNullOrBlank() ->
                LyricSecondaryContent.ROMA
            rawPresentation.secondaryContent == LyricSecondaryContent.BACKGROUND_VOCAL &&
                    displaySettings.showBackgroundVocal &&
                    (!rawLine.secondary.isNullOrBlank() || !rawLine.secondaryWords.isNullOrEmpty()) ->
                LyricSecondaryContent.BACKGROUND_VOCAL
            else -> null
        }
        val canAutoWrap = !useDuetSlots &&
                !rawLine.text.isNullOrEmpty() &&
                !rawLine.isTitleLine() &&
                rawLine.metadata?.getBoolean(METADATA_KEY_AUTHOR_CREDIT) != true &&
                !rawLine.isCountdownLine() &&
                displaySettings.autoWrapOutranks(actualFallbackContent)
        val wrappedPair = if (canAutoWrap) {
            val wrapBaseLine = if (rawLine.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true) {
                rawLine.toRichCopy(
                    metadata = rawLine.metadata?.filterKeys { it != METADATA_NEXT_LINE_PREVIEW }
                        ?.let { com.lidesheng.hyperlyric.lyric.model.LyricMetadata(it) },
                    secondary = null,
                    secondaryWords = null
                )
            } else {
                rawLine
            }
            RichLyricLineSplitter.wrapToTwoRows(
                line = wrapBaseLine,
                primaryPaint = textPaint,
                secondaryPaint = secondaryPaint,
                singleLineMaxWidthPx = physicalTotalMaxPx,
                wrappedLeftMaxWidthPx = (physicalLeftMaxPx / validMultiLineScale).coerceAtLeast(1f),
                wrappedRightMaxWidthPx = (physicalRightMaxPx / validMultiLineScale).coerceAtLeast(1f),
                partitionUntimedTimeline = config.syllableRelative
            )
        } else {
            null
        }

        val hasMultiLine = wrappedPair != null || rawHasSecondaryContent
        val activeScale = if (hasMultiLine) validMultiLineScale else 1f
        fun contentWidthPx(widthDp: Int, parentName: String): Float {
            // SpaceGateRichLyricLineView scales the whole multi-line canvas by multiLineScale,
            // so the unscaled textPaint effectively sees (physicalWidth / activeScale).
            return (physicalContentWidthPx(widthDp, parentName) / activeScale).coerceAtLeast(1f)
        }

        val containerWidthSpec by lazy {
            val leftMaxContentPx = contentWidthPx(
                config.geometry.leftMaxWidthDp, IslandProbeUtils.LEFT_PARENT_NAME
            )
            val rightMaxContentPx = contentWidthPx(
                config.geometry.rightMaxWidthDp, IslandProbeUtils.RIGHT_PARENT_NAME
            )
            if (config.geometry.isDynamicWidth) {
                RichLyricLineSplitter.ContainerWidthSpec.Dynamic(
                    leftMinWidthPx = contentWidthPx(
                        config.geometry.leftMinWidthDp, IslandProbeUtils.LEFT_PARENT_NAME
                    ),
                    leftMaxWidthPx = leftMaxContentPx,
                    rightMinWidthPx = contentWidthPx(
                        config.geometry.rightMinWidthDp, IslandProbeUtils.RIGHT_PARENT_NAME
                    ),
                    rightMaxWidthPx = rightMaxContentPx
                )
            } else {
                RichLyricLineSplitter.ContainerWidthSpec.Fixed(
                    leftWidthPx = leftMaxContentPx,
                    rightWidthPx = rightMaxContentPx
                )
            }
        }
        fun splitRow(line: IRichLyricLine, isSecondary: Boolean): RichLyricLineSplitter.SplitLineResult {
            val isPreview = line.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW) == true
            return RichLyricLineSplitter.split(
                line = line,
                // Previews use the main row's split boundary so promotion doesn't move text.
                primaryPaint = if (isSecondary && !isPreview) secondaryPaint else textPaint,
                secondaryPaint = if (isPreview) textPaint else secondaryPaint,
                containerWidthSpec = containerWidthSpec,
                partitionUntimedTimeline = config.syllableRelative
            )
        }
        fun splitLine(line: IRichLyricLine, isSecondary: Boolean): IRichLyricLine {
            val split = splitRow(line, isSecondary)
            return if (isLeft) split.left else split.right
        }

        if (wrappedPair != null) {
            val leftWrapWidthPx = (physicalLeftMaxPx / validMultiLineScale).coerceAtLeast(1f)
            val rightWrapWidthPx = (physicalRightMaxPx / validMultiLineScale).coerceAtLeast(1f)
            val wrapWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(
                leftWidthPx = leftWrapWidthPx,
                rightWidthPx = rightWrapWidthPx
            )
            // First row uses LEFT fill order (left slot full -> right slot full) so neither slot
            // overflows or scrolls; overflow past both slots has already moved to secondRow.
            val firstSplit = RichLyricLineSplitter.split(
                line = wrappedPair.firstRow,
                primaryPaint = textPaint,
                secondaryPaint = secondaryPaint,
                containerWidthSpec = wrapWidthSpec,
                partitionUntimedTimeline = config.syllableRelative
            )
            val secondSplit = splitRow(wrappedPair.secondRow, isSecondary = true)
            val leftPrimary = firstSplit.left
            val rightPrimary = firstSplit.right
            val leftSecondary = secondSplit.left
            val rightSecondary = secondSplit.right
            val leftHasSub = !leftSecondary.text.isNullOrEmpty()
            val rightHasSub = !rightSecondary.text.isNullOrEmpty()
            val primaryHere = (if (isLeft) {
                leftPrimary.withSecondaryPlaceholderIf(!leftHasSub && rightHasSub)
            } else {
                rightPrimary.withSecondaryPlaceholderIf(!rightHasSub && leftHasSub)
            }).withAutoWrapMarker()
            val secondaryHere = (if (isLeft) leftSecondary else rightSecondary)
                .takeIf { !it.text.isNullOrEmpty() }
                ?.withAutoWrapMarker()
            return LyricPresentation(
                primary = primaryHere,
                secondary = secondaryHere,
                secondaryContent = LyricSecondaryContent.AUTO_WRAP
            )
        }

        IslandSplitDuetPresentationResolver.resolve(
            presentation = rawPresentation,
            enabled = useDuetSlots,
            isLeft = isLeft,
            songLines = LyriconDataBridge.currentSong?.lyrics,
            nextLine = previewLine,
            splitLine = ::splitLine
        )?.let { return it }
        if (rawLine.text.isNullOrEmpty()) return rawPresentation

        val primarySplit = splitRow(rawLine, isSecondary = false)
        val secondarySplit = rawPresentation.secondary?.let { splitRow(it, isSecondary = true) }
        val primaryHere = if (isLeft) primarySplit.left else primarySplit.right
        val secondaryHere = secondarySplit?.let { if (isLeft) it.left else it.right }
        val needsIndependentPlaceholder = secondarySplit != null &&
                secondaryHere?.text.isNullOrEmpty() &&
                !(if (isLeft) secondarySplit.right.text else secondarySplit.left.text).isNullOrEmpty()
        return LyricPresentation(
            primary = primaryHere.withSecondaryPlaceholderIf(needsIndependentPlaceholder),
            secondary = secondaryHere?.takeIf { !it.text.isNullOrEmpty() },
            secondaryContent = rawPresentation.secondaryContent
        )
    }

    private fun processedPresentation(
        config: IslandSlotRuntimeConfig,
        allowNoLyricsPlaceholder: Boolean = false
    ): LyricPresentation {
        if (!LyriconDataBridge.hasSourceLyrics()) {
            return if (allowNoLyricsPlaceholder) {
                LyriconDataBridge.noLyricsPlaceholderLine()?.let { line ->
                    LyricPresentation(primary = line)
                } ?: LyricPresentation(null)
            } else {
                LyricPresentation(null)
            }
        }
        val rawLine = LyriconDataBridge.currentLyricLine ?: return LyricPresentation(null)
        val displaySettings = config.lyricContentDisplay
        val sourceLines = LyriconDataBridge.currentLyricLines.ifEmpty { listOf(rawLine) }
        val nextLine = LyriconDataBridge.currentNextLyricLine
        val resolved = LyricPresentationResolver.resolve(
            activeLines = sourceLines,
            nextLine = nextLine,
            songLines = LyriconDataBridge.currentSong?.lyrics,
            settings = displaySettings,
            autoDuet = config.autoDuet,
            position = LyriconDataBridge.currentPosition
        )
        val primaryLine = resolved.primary ?: return resolved
        val selectedContent = resolved.secondaryContent
        if (selectedContent == LyricSecondaryContent.NEXT_LINE) {
            return resolved.copy(primary = primaryLine.withNextLinePreview(nextLine))
        }

        val onlySecondary = config.onlySecondary
        val swapSecondary = config.swapSecondary
        val resolvedLine = selectedContent
            ?.takeUnless {
                it == LyricSecondaryContent.NEXT_LINE ||
                        it == LyricSecondaryContent.OVERLAPPING_LINE
            }
            ?.let { primaryLine.withResolvedSecondaryContent(it) }
            ?: primaryLine
        val transformedPrimary = if (selectedContent == LyricSecondaryContent.OVERLAPPING_LINE) {
            // An independently timed overlap is already the secondary source. Applying the
            // legacy only/swap transform to the primary here would duplicate or discard rows.
            primaryLine
        } else {
            LyricSecondaryContentTransformer.apply(
                line = resolvedLine,
                settings = displaySettings,
                onlySecondary = onlySecondary,
                swapSecondary = swapSecondary,
                songLines = LyriconDataBridge.currentSong?.lyrics
            )
        }
        return resolved.copy(
            primary = transformedPrimary,
            secondary = resolved.secondary?.takeIf {
                selectedContent == LyricSecondaryContent.OVERLAPPING_LINE
            }
        )
    }

    private fun applyPlaybackSnapshot(
        view: View,
        playbackActive: Boolean,
        playbackClock: LyriconDataBridge.PlaybackClockReading
    ) {
        // Identical content (notably A ending while B continues) is an ordinary time sample,
        // not a reason to seek both renderers again.
        IslandLyricViewController.synchronizePosition(
            view,
            playbackClock.positionMs,
            playbackClock.playbackSpeed,
            playbackClock.activeTimeMs,
            onlyChangedRows = true
        )
        IslandLyricViewController.setPlaybackActive(view, playbackActive)
    }

    private fun lineContentSignature(line: IRichLyricLine?): Int {
        if (line == null) return 0
        return listOf(
            line.begin,
            line.end,
            line.duration,
            line.text,
            line.words,
            line.secondary,
            line.secondaryWords,
            line.translation,
            line.translationWords,
            line.roma,
            line.isAlignedRight,
            line.metadata
        ).hashCode()
    }

    private fun presentationSignature(presentation: LyricPresentation): Int = listOf(
        lineContentSignature(presentation.primary),
        lineContentSignature(presentation.secondary)
    ).hashCode()

    private fun appliedLineSignature(view: View): Int? =
        appliedPresentation(view)?.let(::presentationSignature)

    private fun appliedPresentation(view: View): LyricPresentation? = when (view) {
        is RichLyricLineView -> LyricPresentation(view.committedLine, view.committedSecondaryLine)
        is SpaceGateRichLyricLineView -> LyricPresentation(view.committedLine, view.committedSecondaryLine)
        else -> null
    }

    private fun pendingInternalPresentation(view: View): LyricPresentation? = when (view) {
        is RichLyricLineView ->
            if (view.isTransitionOrPreflightPending) {
                LyricPresentation(view.rawLine, view.rawSecondaryLine)
            } else {
                null
            }

        is SpaceGateRichLyricLineView ->
            if (view.isTransitionOrPreflightPending) {
                LyricPresentation(view.rawLine, view.rawSecondaryLine)
            } else {
                null
            }

        else -> null
    }

    /**
     * 换行预设落在哪一行:并发行(独立行)只让它自己播,另一行原样留在屏上。整块一起播只在
     * 副行是主行的从属内容(翻译/罗马音/和声/下一句预览)或两行同时换了内容时才正确。
     */
    private fun transitionScope(view: View, target: LyricPresentation): LyricTransitionScope {
        val applied = appliedPresentation(view) ?: return LyricTransitionScope.PROJECTION
        val independent = applied.secondary != null || target.secondary != null
        val secondaryChanged = if (independent) {
            !sameLyricRow(applied.secondary, target.secondary, main = false)
        } else {
            derivedSecondarySignature(applied.primary) != derivedSecondarySignature(target.primary)
        }
        return resolveLyricTransitionScope(
            secondaryIsIndependent = independent,
            mainRowChanged = !sameLyricRow(applied.primary, target.primary, main = true),
            secondaryRowChanged = secondaryChanged
        )
    }

    private fun derivedSecondarySignature(line: IRichLyricLine?): Int = listOf(
        line?.secondary, line?.secondaryWords, line?.translation, line?.translationWords,
        line?.roma, line?.metadata?.getString(METADATA_RESOLVED_SECONDARY_CONTENT),
        line?.metadata?.getBoolean(METADATA_NEXT_LINE_PREVIEW)
    ).hashCode()

    private fun mainRowOf(view: View): View? = when (view) {
        is RichLyricLineView -> view.main
        is SpaceGateRichLyricLineView -> view.main
        else -> null
    }

    private fun secondaryRowOf(view: View): View? = when (view) {
        is RichLyricLineView -> view.secondary
        is SpaceGateRichLyricLineView -> view.secondary
        else -> null
    }

    private fun resetTransitionAnimations(view: View) {
        pendingTransitionSignatures.remove(view)
        when (view) {
            is RichLyricLineView -> view.resetTransitionAnimations()
            is SpaceGateRichLyricLineView -> view.resetTransitionAnimations()
        }
    }

    private fun IRichLyricLine.withAutoWrapMarker(): IRichLyricLine {
        if (metadata?.getBoolean(METADATA_SPLIT_AUTO_WRAP) == true) return this
        val entries = metadata?.entries
            ?.filter { it.key != METADATA_SPLIT_AUTO_WRAP }
            ?.map { it.key to it.value }
            .orEmpty()
        return toRichCopy(
            metadata = lyricMetadataOf(
                *entries.toTypedArray(),
                METADATA_SPLIT_AUTO_WRAP to "true"
            )
        )
    }

    private fun IRichLyricLine.withSecondaryPlaceholderIf(needed: Boolean): IRichLyricLine {
        if (!needed || metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true) return this
        val entries = metadata?.entries
            ?.filter { it.key != METADATA_SPLIT_SECONDARY_PLACEHOLDER }
            ?.map { it.key to it.value }
            .orEmpty()
        return toRichCopy(
            metadata = lyricMetadataOf(
                *entries.toTypedArray(),
                METADATA_SPLIT_SECONDARY_PLACEHOLDER to "true"
            )
        )
    }

    private fun IRichLyricLine.toRichCopy(
        metadata: com.lidesheng.hyperlyric.lyric.model.LyricMetadata? = this.metadata,
        secondary: String? = this.secondary,
        secondaryWords: List<com.lidesheng.hyperlyric.lyric.model.LyricWord>? = this.secondaryWords
    ): RichLyricLine = RichLyricLine(
        begin = begin,
        end = end,
        duration = duration,
        isAlignedRight = isAlignedRight,
        metadata = metadata,
        text = text,
        words = words,
        secondary = secondary,
        secondaryWords = secondaryWords,
        translation = translation,
        translationWords = translationWords,
        roma = roma
    )

    private fun IRichLyricLine.withNextLinePreview(nextLine: IRichLyricLine?): IRichLyricLine {
        val nextText = nextLine?.text?.takeIf { it.isNotBlank() }
            ?: nextLine?.words?.joinToString("") { it.text.orEmpty() }
                ?.takeIf { it.isNotBlank() }
        return RichLyricLine(
            begin = begin,
            end = end,
            duration = duration,
            isAlignedRight = isAlignedRight,
            metadata = lyricMetadataOf(
                *(metadata?.entries?.map { it.key to it.value } ?: emptyList()).toTypedArray(),
                METADATA_NEXT_LINE_PREVIEW to "true"
            ),
            text = text,
            words = words,
            secondary = nextText,
            secondaryWords = emptyList(),
            translation = null,
            translationWords = null,
            roma = null
        )
    }

    private fun IRichLyricLine.withResolvedSecondaryContent(
        content: LyricSecondaryContent
    ): IRichLyricLine {
        val metadata = lyricMetadataOf(
            *(metadata?.entries?.filter {
                it.key != METADATA_RESOLVED_SECONDARY_CONTENT
            }?.map { it.key to it.value } ?: emptyList()).toTypedArray(),
            METADATA_RESOLVED_SECONDARY_CONTENT to content.preferenceValue
        )
        return RichLyricLine(
            begin = begin,
            end = end,
            duration = duration,
            isAlignedRight = isAlignedRight,
            metadata = metadata,
            text = text,
            words = words,
            secondary = secondary,
            secondaryWords = secondaryWords,
            translation = translation,
            translationWords = translationWords,
            roma = roma
        )
    }
}
