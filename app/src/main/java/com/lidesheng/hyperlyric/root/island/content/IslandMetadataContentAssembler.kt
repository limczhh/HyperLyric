// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.content

import android.content.SharedPreferences
import android.view.View
import com.lidesheng.hyperlyric.common.MusicInfoLayoutPolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaMetadataHelper
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import java.util.WeakHashMap
import kotlin.math.roundToInt

internal object IslandMetadataContentAssembler {

    internal enum class MetadataLineSelection {
        BOTH,
        FIRST,
        SECOND
    }

    private val dynamicFields = setOf(
        MusicInfoLayoutPolicy.FIELD_ELAPSED,
        MusicInfoLayoutPolicy.FIELD_REMAINING,
        MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT
    )
    private val metadataStates = WeakHashMap<View, MetadataState>()

    private data class MetadataMarqueeState(
        val enabled: Boolean,
        val speed: Int,
        val delay: Int,
        val loopDelay: Int,
        val infinite: Boolean
    )

    /** Metadata owns both rows explicitly; lyric secondary-content settings must not filter them. */
    private data class MetadataLineContent(
        val primary: IRichLyricLine?,
        val secondary: IRichLyricLine?
    )

    private data class MetadataState(
        val mode: Int,
        val lineSelection: MetadataLineSelection,
        val firstLineFields: List<String>,
        val secondLineFields: List<String>,
        val dynamicFieldOrder: List<String>,
        val separator: String,
        val fieldValues: MutableMap<String, String>,
        val durationMs: Long,
        val marquee: MetadataMarqueeState?,
        val combinedStyleSignature: String? = null,
        var dynamicSignature: String,
        var lastElapsedSecond: Long,
        var lastRemainingSecond: Long,
        var lastProgressPercent: Int
    )

    data class ConfiguredMusicInfoLines(
        val firstLine: String,
        val secondLine: String
    )

    /**
     * Resolves the same user-defined music information lines used by the metadata renderer.
     * This is also used by drag-share so its Title and Content stay aligned with the island.
     */
    fun buildConfiguredMusicInfoLines(
        prefs: SharedPreferences,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackPosition: Long = LyriconDataBridge.currentPlaybackClock().positionMs,
        playbackDuration: Long = mediaInfo.duration
    ): ConfiguredMusicInfoLines {
        val songName = resolveSongName(prefs, mediaInfo)
        val durationText = mediaInfo.duration.takeIf { it > 0L }
            ?.let { formatMediaTime(it, it) }
            .orEmpty()
        val resolvedDuration = playbackDuration.takeIf { it > 0L } ?: mediaInfo.duration
        val firstLineFields = MusicInfoLayoutPolicy.readFields(
            prefs,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
            MusicInfoLayoutPolicy.defaultFirstLine
        )
        val secondLineFields = MusicInfoLayoutPolicy.readFields(
            prefs,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE,
            MusicInfoLayoutPolicy.defaultSecondLine
        )
        val dynamicFieldOrder = readDynamicFields(firstLineFields, secondLineFields)
        val fieldValues = linkedMapOf(
            MusicInfoLayoutPolicy.FIELD_TITLE to songName,
            MusicInfoLayoutPolicy.FIELD_ARTIST to mediaInfo.artist,
            MusicInfoLayoutPolicy.FIELD_ALBUM to mediaInfo.album,
            MusicInfoLayoutPolicy.FIELD_DURATION to durationText
        ).apply {
            if (dynamicFieldOrder.isNotEmpty()) {
                putAll(buildPlaybackFieldValues(playbackPosition, resolvedDuration))
            }
        }
        val separator = MusicInfoLayoutPolicy.separatorValue(
            MusicInfoLayoutPolicy.readEffectiveSeparator(prefs)
        )
        return ConfiguredMusicInfoLines(
            firstLine = joinFields(firstLineFields, fieldValues, separator),
            secondLine = joinFields(secondLineFields, fieldValues, separator)
        )
    }

    fun apply(
        view: View,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mode: Int,
        force: Boolean,
        lineSelection: MetadataLineSelection = MetadataLineSelection.BOTH,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackPosition: Long = LyriconDataBridge.currentPlaybackClock().positionMs,
        playbackDuration: Long = mediaInfo.duration
    ): Boolean {
        val songName = resolveSongName(prefs, mediaInfo)
        val artistName = mediaInfo.artist
        val albumName = mediaInfo.album
        val durationText = mediaInfo.duration.takeIf { it > 0L }
            ?.let { formatMediaTime(it, it) }
            .orEmpty()
        val resolvedDuration = playbackDuration.takeIf { it > 0L } ?: mediaInfo.duration
        val customLayout = mode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
        val firstLineFields = if (customLayout) {
            MusicInfoLayoutPolicy.readFields(
                prefs,
                RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
                MusicInfoLayoutPolicy.defaultFirstLine
            )
        } else {
            emptyList()
        }
        val secondLineFields = if (customLayout) {
            MusicInfoLayoutPolicy.readFields(
                prefs,
                RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE,
                MusicInfoLayoutPolicy.defaultSecondLine
            )
        } else {
            emptyList()
        }
        val separator = if (customLayout) {
            MusicInfoLayoutPolicy.readEffectiveSeparator(prefs)
        } else {
            RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_SEPARATOR
        }
        val dynamicFieldOrder = readDynamicFields(firstLineFields, secondLineFields)
        val fieldValues = linkedMapOf(
            MusicInfoLayoutPolicy.FIELD_TITLE to songName,
            MusicInfoLayoutPolicy.FIELD_ARTIST to artistName,
            MusicInfoLayoutPolicy.FIELD_ALBUM to albumName,
            MusicInfoLayoutPolicy.FIELD_DURATION to durationText
        ).apply {
            if (dynamicFieldOrder.isNotEmpty()) {
                putAll(buildPlaybackFieldValues(playbackPosition, resolvedDuration))
            }
        }
        val marquee = MetadataMarqueeState(
            enabled = config.metadataMarqueeEnabled,
            speed = config.metadataMarqueeSpeed,
            delay = config.metadataMarqueeDelay,
            loopDelay = config.metadataMarqueeLoopDelay,
            infinite = config.metadataMarqueeInfinite
        )
        val state = MetadataState(
            mode = mode,
            lineSelection = lineSelection,
            firstLineFields = firstLineFields,
            secondLineFields = secondLineFields,
            dynamicFieldOrder = dynamicFieldOrder,
            separator = separator,
            fieldValues = fieldValues,
            durationMs = resolvedDuration,
            marquee = marquee,
            dynamicSignature = dynamicSignature(
                dynamicFieldOrder,
                fieldValues
            ),
            lastElapsedSecond = elapsedDisplaySecond(playbackPosition),
            lastRemainingSecond = remainingDisplaySecond(playbackPosition, resolvedDuration),
            lastProgressPercent = progressDisplayPercent(playbackPosition, resolvedDuration)
        )
        val newContent = if (customLayout) {
            buildCustomLine(
                firstLineFields = firstLineFields,
                secondLineFields = secondLineFields,
                fieldValues = fieldValues,
                separator = separator,
                lineSelection = lineSelection
            )
        } else {
            null
        }
        val previousState = synchronized(metadataStates) { metadataStates[view] }
        val signature = buildSignature(state)
        synchronized(metadataStates) {
            metadataStates[view] = state
        }

        if (!force && IslandSlotContentSignatureCache.get(view) == signature &&
            appliedContent(view) == newContent
        ) {
            if (previousState?.dynamicSignature != state.dynamicSignature) {
                applyLine(view, newContent, preserveMarquee = true)
                applyMarquee(view, marquee)
                return true
            }
            return false
        }

        applyLine(view, newContent)
        applyMarquee(view, marquee)
        IslandSlotContentSignatureCache.set(view, signature)
        return true
    }

    /**
     * Resolves only the first configured music-info line for combined status-bar mode and caches
     * its dynamic playback fields so [updatePlaybackProgress] can refresh row 1 without disturbing
     * the independent lyric row in row 2.
     */
    fun preparePrimaryLineForCombinedMode(
        view: View,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        playbackPosition: Long = LyriconDataBridge.currentPlaybackClock().positionMs,
        playbackDuration: Long = mediaInfo.duration
    ): IRichLyricLine? {
        val songName = resolveSongName(prefs, mediaInfo)
        val durationText = mediaInfo.duration.takeIf { it > 0L }
            ?.let { formatMediaTime(it, it) }
            .orEmpty()
        val resolvedDuration = playbackDuration.takeIf { it > 0L } ?: mediaInfo.duration
        val firstLineFields = MusicInfoLayoutPolicy.readFields(
            prefs,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
            MusicInfoLayoutPolicy.defaultFirstLine
        )
        val separator = MusicInfoLayoutPolicy.readEffectiveSeparator(prefs)
        val dynamicFieldOrder = readDynamicFields(firstLineFields, emptyList())
        val fieldValues = linkedMapOf(
            MusicInfoLayoutPolicy.FIELD_TITLE to songName,
            MusicInfoLayoutPolicy.FIELD_ARTIST to mediaInfo.artist,
            MusicInfoLayoutPolicy.FIELD_ALBUM to mediaInfo.album,
            MusicInfoLayoutPolicy.FIELD_DURATION to durationText
        ).apply {
            if (dynamicFieldOrder.isNotEmpty()) {
                putAll(buildPlaybackFieldValues(playbackPosition, resolvedDuration))
            }
        }
        // Combined mode shares the lyric marquee settings configured via LyricStyleHelper.
        val state = MetadataState(
            mode = RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC,
            lineSelection = MetadataLineSelection.FIRST,
            firstLineFields = firstLineFields,
            secondLineFields = emptyList(),
            dynamicFieldOrder = dynamicFieldOrder,
            separator = separator,
            fieldValues = fieldValues,
            durationMs = resolvedDuration,
            marquee = null,
            combinedStyleSignature = config.styleSignatureForMode(
                RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
            ),
            dynamicSignature = dynamicSignature(dynamicFieldOrder, fieldValues),
            lastElapsedSecond = elapsedDisplaySecond(playbackPosition),
            lastRemainingSecond = remainingDisplaySecond(playbackPosition, resolvedDuration),
            lastProgressPercent = progressDisplayPercent(playbackPosition, resolvedDuration)
        )
        synchronized(metadataStates) {
            metadataStates[view] = state
        }
        return buildCustomLine(
            firstLineFields = firstLineFields,
            secondLineFields = emptyList(),
            fieldValues = fieldValues,
            separator = separator,
            lineSelection = MetadataLineSelection.FIRST
        )?.primary
    }

    /**
     * 解析用于展示的歌名：优先取媒体元数据标题，空白时回退歌词桥歌名；
     * 开启“隐藏歌名别名”后移除成对括号内的别名。
     */
    private fun resolveSongName(
        prefs: SharedPreferences,
        mediaInfo: MediaMetadataHelper.MediaInfo
    ): String {
        val raw = mediaInfo.title.takeIf { it.isNotBlank() }
            ?: LyriconDataBridge.currentSongName.orEmpty()
        return if (MusicInfoLayoutPolicy.readEffectiveHideTitleAlias(prefs)) {
            MusicInfoLayoutPolicy.stripTitleAlias(raw)
        } else {
            raw
        }
    }

    /**
     * Updates only the dynamic fields of one already-rendered music-info view.
     * The metadata snapshot and field order come from the last full metadata update.
     */
    fun updatePlaybackProgress(view: View, position: Long): Boolean {
        val state = synchronized(metadataStates) { metadataStates[view] } ?: return false
        if (state.mode != RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO &&
            state.mode != RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
        ) return false

        if (state.dynamicFieldOrder.isEmpty()) return false
        if (state.mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC) {
            val lyricView = view as? RichLyricLineView ?: return false
            // Defer row-1 dynamic text refreshes while row 2 is mid-transition so the pending
            // lyric animation/preflight callback is never cancelled.
            if (IslandLyricContentAssembler.hasPendingTransition(view) ||
                lyricView.isTransitionOrPreflightPending
            ) return false
        }

        val timeFormatReference = if (
            MusicInfoLayoutPolicy.FIELD_ELAPSED in state.dynamicFieldOrder ||
            MusicInfoLayoutPolicy.FIELD_REMAINING in state.dynamicFieldOrder
        ) {
            maxOf(position, state.durationMs, 0L)
        } else {
            0L
        }
        var contentChanged = false

        if (MusicInfoLayoutPolicy.FIELD_ELAPSED in state.dynamicFieldOrder) {
            val elapsedSecond = elapsedDisplaySecond(position)
            if (elapsedSecond != state.lastElapsedSecond) {
                state.lastElapsedSecond = elapsedSecond
                val elapsed = if (elapsedSecond == INVALID_DISPLAY_SECOND) {
                    ""
                } else {
                    formatMediaTime(position, timeFormatReference)
                }
                if (state.fieldValues[MusicInfoLayoutPolicy.FIELD_ELAPSED] != elapsed) {
                    state.fieldValues[MusicInfoLayoutPolicy.FIELD_ELAPSED] = elapsed
                    contentChanged = true
                }
            }
        }

        if (MusicInfoLayoutPolicy.FIELD_REMAINING in state.dynamicFieldOrder) {
            val remainingSecond = remainingDisplaySecond(position, state.durationMs)
            if (remainingSecond != state.lastRemainingSecond) {
                state.lastRemainingSecond = remainingSecond
                val remaining = if (remainingSecond == INVALID_DISPLAY_SECOND) {
                    ""
                } else {
                    formatMediaTime(
                        (state.durationMs - position).coerceAtLeast(0L),
                        timeFormatReference
                    )
                }
                if (state.fieldValues[MusicInfoLayoutPolicy.FIELD_REMAINING] != remaining) {
                    state.fieldValues[MusicInfoLayoutPolicy.FIELD_REMAINING] = remaining
                    contentChanged = true
                }
            }
        }

        if (MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT in state.dynamicFieldOrder) {
            val progressPercent = progressDisplayPercent(position, state.durationMs)
            if (progressPercent != state.lastProgressPercent) {
                state.lastProgressPercent = progressPercent
                val progress = if (progressPercent == INVALID_PROGRESS_PERCENT) {
                    ""
                } else {
                    "$progressPercent%"
                }
                if (state.fieldValues[MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT] != progress) {
                    state.fieldValues[MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT] = progress
                    contentChanged = true
                }
            }
        }

        if (!contentChanged) return false

        state.dynamicSignature = dynamicSignature(
            state.dynamicFieldOrder,
            state.fieldValues
        )
        val updatedContent = buildCustomLine(
            firstLineFields = state.firstLineFields,
            secondLineFields = state.secondLineFields,
            fieldValues = state.fieldValues,
            separator = state.separator,
            lineSelection = state.lineSelection
        )
        if (state.mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC) {
            val lyricView = view as? RichLyricLineView ?: return false
            lyricView.updatePrimaryRowPreservingSecondary(updatedContent?.primary)
            state.combinedStyleSignature?.let { styleSig ->
                IslandLyricContentAssembler.updateCombinedSignature(
                    view,
                    updatedContent?.primary,
                    lyricView.rawSecondaryLine,
                    styleSig
                )
            }
            return true
        }
        applyLine(view, updatedContent, preserveMarquee = true)
        IslandSlotContentSignatureCache.set(view, buildSignature(state))
        return true
    }

    private fun buildSignature(state: MetadataState): String {
        return listOf(
            "metadata",
            state.mode,
            state.lineSelection,
            state.fieldValues[MusicInfoLayoutPolicy.FIELD_TITLE].orEmpty(),
            state.fieldValues[MusicInfoLayoutPolicy.FIELD_ARTIST].orEmpty(),
            state.fieldValues[MusicInfoLayoutPolicy.FIELD_ALBUM].orEmpty(),
            state.fieldValues[MusicInfoLayoutPolicy.FIELD_DURATION].orEmpty(),
            state.firstLineFields.joinToString(","),
            state.secondLineFields.joinToString(","),
            state.separator,
            state.marquee?.enabled ?: false,
            state.marquee?.speed ?: 0,
            state.marquee?.delay ?: 0,
            state.marquee?.loopDelay ?: 0,
            state.marquee?.infinite ?: false
        ).joinToString("|")
    }

    private fun buildPlaybackFieldValues(
        position: Long,
        duration: Long
    ): Map<String, String> {
        val timeFormatReference = maxOf(position, duration, 0L)
        val elapsed = formatMediaTime(position, timeFormatReference)
        val remaining = if (position >= 0L && duration > 0L) {
            formatMediaTime((duration - position).coerceAtLeast(0L), timeFormatReference)
        } else {
            ""
        }
        val progressPercent = if (position >= 0L && duration > 0L) {
            val fraction = (position.toDouble() / duration.toDouble()).coerceIn(0.0, 1.0)
            "${(fraction * 100.0).roundToInt()}%"
        } else {
            ""
        }
        return mapOf(
            MusicInfoLayoutPolicy.FIELD_ELAPSED to elapsed,
            MusicInfoLayoutPolicy.FIELD_REMAINING to remaining,
            MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT to progressPercent
        )
    }

    private fun dynamicSignature(
        dynamicFieldOrder: List<String>,
        fieldValues: Map<String, String>
    ): String {
        return dynamicFieldOrder
            .joinToString("|") { field -> "$field=${fieldValues[field].orEmpty()}" }
    }

    private fun readDynamicFields(
        firstLineFields: List<String>,
        secondLineFields: List<String>
    ): List<String> {
        return (firstLineFields + secondLineFields)
            .filter { it in dynamicFields }
            .distinct()
    }

    private fun elapsedDisplaySecond(position: Long): Long {
        return if (position >= 0L) position / 1_000L else INVALID_DISPLAY_SECOND
    }

    private fun remainingDisplaySecond(position: Long, duration: Long): Long {
        return if (position >= 0L && duration > 0L) {
            (duration - position).coerceAtLeast(0L) / 1_000L
        } else {
            INVALID_DISPLAY_SECOND
        }
    }

    private fun progressDisplayPercent(position: Long, duration: Long): Int {
        if (position < 0L || duration <= 0L) return INVALID_PROGRESS_PERCENT
        val fraction = (position.toDouble() / duration.toDouble()).coerceIn(0.0, 1.0)
        return (fraction * 100.0).roundToInt()
    }

    private fun buildCustomLine(
        firstLineFields: List<String>,
        secondLineFields: List<String>,
        fieldValues: Map<String, String>,
        separator: String,
        lineSelection: MetadataLineSelection
    ): MetadataLineContent? {
        val separatorValue = MusicInfoLayoutPolicy.separatorValue(separator)
        val firstLine = joinFields(firstLineFields, fieldValues, separatorValue)
        val secondLine = joinFields(secondLineFields, fieldValues, separatorValue)

        return when (lineSelection) {
            MetadataLineSelection.FIRST -> firstLine.takeIf { it.isNotBlank() }?.let {
                MetadataLineContent(
                    primary = RichLyricLine(text = it, words = emptyList()),
                    secondary = null
                )
            }

            MetadataLineSelection.SECOND -> secondLine.takeIf { it.isNotBlank() }?.let {
                MetadataLineContent(
                    primary = RichLyricLine(text = it, words = emptyList()),
                    secondary = null
                )
            }

            MetadataLineSelection.BOTH -> when {
                firstLine.isNotBlank() -> RichLyricLine(
                    text = firstLine,
                    words = emptyList(),
                ).let { primary ->
                    MetadataLineContent(
                        primary = primary,
                        secondary = secondLine.takeIf { it.isNotBlank() }?.let { secondary ->
                            RichLyricLine(text = secondary, words = emptyList())
                        }
                    )
                }

                secondLine.isNotBlank() -> MetadataLineContent(
                    primary = RichLyricLine(
                        text = secondLine,
                        words = emptyList()
                    ),
                    secondary = null
                )

                else -> null
            }
        }
    }

    private fun joinFields(
        fields: List<String>,
        fieldValues: Map<String, String>,
        separator: String
    ): String {
        return fields.mapNotNull { field ->
            fieldValues[field]?.takeIf { it.isNotBlank() }
        }.joinToString(separator)
    }

    private fun applyLine(
        view: View,
        content: MetadataLineContent?,
        preserveMarquee: Boolean = false
    ) {
        when (view) {
            is RichLyricLineView -> if (preserveMarquee) {
                view.updateMetadataLine(content?.primary, content?.secondary)
            } else {
                view.setMetadataLine(content?.primary, content?.secondary)
            }

            is SpaceGateRichLyricLineView -> if (preserveMarquee) {
                view.updateMetadataLine(content?.primary, content?.secondary)
            } else {
                view.setMetadataLine(content?.primary, content?.secondary)
            }
        }
    }

    private fun appliedContent(view: View): MetadataLineContent? {
        val content = when (view) {
            is RichLyricLineView -> MetadataLineContent(view.rawLine, view.rawSecondaryLine)
            is SpaceGateRichLyricLineView ->
                MetadataLineContent(view.rawLine, view.rawSecondaryLine)

            else -> return null
        }
        return content.takeIf { it.primary != null || it.secondary != null }
    }

    private fun applyMarquee(view: View, marquee: MetadataMarqueeState) {
        when (view) {
            is RichLyricLineView -> applyMarquee(view, marquee)
            is SpaceGateRichLyricLineView -> applyMarquee(view, marquee)
        }
    }

    private fun formatMediaTime(valueMs: Long, referenceDurationMs: Long): String {
        if (valueMs < 0L) return ""

        val totalSeconds = valueMs / 1_000L
        val seconds = totalSeconds % 60L
        val showHours = referenceDurationMs >= HOUR_MS
        val minutes = if (showHours) {
            (totalSeconds / 60L) % 60L
        } else {
            totalSeconds / 60L
        }

        return if (showHours) {
            "${(totalSeconds / 3_600L).twoDigits()}:${minutes.twoDigits()}:${seconds.twoDigits()}"
        } else {
            "${minutes.twoDigits()}:${seconds.twoDigits()}"
        }
    }

    private fun Long.twoDigits(): String = toString().padStart(2, '0')

    private const val HOUR_MS = 3_600_000L
    private const val INVALID_DISPLAY_SECOND = Long.MIN_VALUE
    private const val INVALID_PROGRESS_PERCENT = Int.MIN_VALUE

    fun invalidate(view: View? = null) {
        IslandSlotContentSignatureCache.invalidate(view)
        synchronized(metadataStates) {
            if (view == null) {
                metadataStates.clear()
            } else {
                metadataStates.remove(view)
            }
        }
    }

    private fun applyMarquee(view: RichLyricLineView, marquee: MetadataMarqueeState) {
        if (!marquee.enabled) return
        view.setMetadataMarqueeConfig(
            marquee.speed.toFloat(),
            marquee.delay,
            marquee.loopDelay,
            if (marquee.infinite) -1 else 1,
            true
        )
        view.main.setPeerLineWidth(view.secondary.lineWidth)
        view.secondary.setPeerLineWidth(view.main.lineWidth)
        view.post { view.requestStartMarquee() }
    }

    private fun applyMarquee(
        view: SpaceGateRichLyricLineView,
        marquee: MetadataMarqueeState
    ) {
        if (!marquee.enabled) return
        view.setMetadataMarqueeConfig(
            marquee.speed.toFloat(),
            marquee.delay,
            marquee.loopDelay,
            if (marquee.infinite) -1 else 1,
            true
        )
        view.main.setPeerLineWidth(view.secondary.lineWidth)
        view.secondary.setPeerLineWidth(view.main.lineWidth)
        view.post { view.requestStartMarquee() }
    }
}
