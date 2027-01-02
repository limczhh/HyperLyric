// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.content

import android.content.SharedPreferences
import android.view.View
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaMetadataHelper
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.statusbar.StatusBarTextColorHooker
import com.lidesheng.hyperlyric.root.utils.CoverColorHelper
import com.lidesheng.hyperlyric.root.utils.LyricStyleHelper
import java.util.WeakHashMap

internal object IslandSlotStyleAssembler {
    private val lastStyleSignatures = WeakHashMap<View, String>()
    private val lastColorSignatures = WeakHashMap<View, String>()
    private val primaryTextColors = WeakHashMap<View, Int>()

    fun primaryTextColor(view: View): Int? = primaryTextColors[view]

    fun invalidate(view: View? = null) {
        if (view == null) {
            synchronized(lastStyleSignatures) { lastStyleSignatures.clear() }
            synchronized(lastColorSignatures) { lastColorSignatures.clear() }
            synchronized(primaryTextColors) { primaryTextColors.clear() }
            return
        }
        synchronized(lastStyleSignatures) { lastStyleSignatures.remove(view) }
        synchronized(lastColorSignatures) { lastColorSignatures.remove(view) }
        synchronized(primaryTextColors) { primaryTextColors.remove(view) }
    }

    fun configureView(
        view: View,
        prefs: SharedPreferences,
        config: IslandSlotRuntimeConfig,
        mode: Int,
        mediaInfo: MediaMetadataHelper.MediaInfo,
        force: Boolean,
        coverPaletteBackgroundIsDark: Boolean
    ) {
        val lyricContentDisplay = config.lyricContentDisplay
        val colorSession = CoverColorHelper.currentSession(mediaInfo)
        val albumBitmap = mediaInfo.albumArt
        val artworkRequest = if (config.extractCoverTextColor) {
            CoverColorHelper.ensureArtworkColors(mediaInfo)
        } else {
            null
        }
        val statusBarTextColor = if (config.followStatusBarTextColor) {
            StatusBarTextColorHooker.currentTextColor()
        } else {
            null
        }
        val styleSignature = listOf(
            config.styleSignatureForMode(mode),
            mode,
            mediaInfo.title,
            mediaInfo.artist,
            mediaInfo.album
        ).joinToString("|")
        val colorSignature = listOf(
            config.textColorStyle,
            config.useLineColorStyles,
            config.primaryTextColorStyle,
            config.secondaryTextColorStyle,
            config.primaryTextColor,
            config.secondaryTextColor,
            coverPaletteBackgroundIsDark,
            statusBarTextColor,
            colorSession?.revision,
            colorSession?.mediaKey,
            artworkRequest?.revision,
            albumBitmap?.generationId ?: 0
        ).joinToString("|")

        val styleChanged = force || lastStyleSignatures[view] != styleSignature
        val colorChanged = force || lastColorSignatures[view] != colorSignature
        if (!styleChanged && !colorChanged) return

        val style = LyricStyleHelper.buildStyle(
            prefs = prefs,
            res = view.resources,
            mode = mode,
            colorSession = colorSession,
            artworkRequest = artworkRequest,
            textColorOverride = statusBarTextColor,
            coverPaletteBackgroundIsDark = coverPaletteBackgroundIsDark,
            lyricAlignmentOverride = config.lyricAlignment.takeIf {
                mode == RootConstants.ISLAND_CONTENT_MODE_LYRIC ||
                    mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
            },
            swapMusicInfoLyricStyleOverride = config.swapMusicInfoLyricStyle.takeIf {
                mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
            }
        )
        val iconTintColors = if (
            mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC &&
            config.swapMusicInfoLyricStyle
        ) {
            style.secondary.color
        } else {
            style.primary.color
        }
        primaryTextColors[view] = iconTintColors.firstOrNull() ?: android.graphics.Color.WHITE
        when (view) {
            is RichLyricLineView -> {
                if (styleChanged) {
                    view.displayTranslation = lyricContentDisplay.showTranslation
                    view.displayRoma = lyricContentDisplay.showRoma
                    view.displayBackgroundVocal = lyricContentDisplay.showBackgroundVocal
                    view.secondaryContentOrder = lyricContentDisplay.order
                    view.setStyle(style)
                } else {
                    val secondaryHighlight = style.secondaryHighlight ?: style.highlight
                    val secondaryWordHighlight = style.secondaryWordHighlight ?: style.wordHighlight
                    view.main.wordHighlight = style.wordHighlight
                    view.secondary.wordHighlight = secondaryWordHighlight
                    view.main.updateColor(
                        style.primary.color,
                        style.highlight.background,
                        style.highlight.foreground
                    )
                    view.secondary.updateColor(
                        style.secondary.color,
                        secondaryHighlight.background,
                        secondaryHighlight.foreground
                    )
                    view.main.updateSecondaryWrapWordHighlight(secondaryWordHighlight)
                    view.main.updateSecondaryWrapColor(
                        style.secondary.color,
                        secondaryHighlight.background,
                        secondaryHighlight.foreground
                    )
                }
            }

            is SpaceGateRichLyricLineView -> {
                if (styleChanged) {
                    view.displayTranslation = lyricContentDisplay.showTranslation
                    view.displayRoma = lyricContentDisplay.showRoma
                    view.displayBackgroundVocal = lyricContentDisplay.showBackgroundVocal
                    view.secondaryContentOrder = lyricContentDisplay.order
                    view.setStyle(
                        style,
                        isLeftSplitSide = config.isLeftTag(view.tag as? String ?: ""),
                        useSplitAlignment = mode == RootConstants.ISLAND_CONTENT_MODE_LYRIC
                    )
                } else {
                    val secondaryHighlight = style.secondaryHighlight ?: style.highlight
                    view.main.wordHighlight = style.wordHighlight
                    view.secondary.wordHighlight = style.secondaryWordHighlight ?: style.wordHighlight
                    view.main.updateColor(
                        style.primary.color,
                        style.highlight.background,
                        style.highlight.foreground
                    )
                    view.secondary.updateColor(
                        style.secondary.color,
                        secondaryHighlight.background,
                        secondaryHighlight.foreground
                    )
                }
            }
        }
        lastStyleSignatures[view] = styleSignature
        lastColorSignatures[view] = colorSignature
    }
}
