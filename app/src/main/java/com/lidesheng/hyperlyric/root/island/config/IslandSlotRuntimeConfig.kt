// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.config

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.LyricTextColorStylePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimSpec
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplaySettings
import com.lidesheng.hyperlyric.root.statusbar.StatusBarTextColorHooker
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.sizing.IslandSlotGeometryConfig
import com.lidesheng.hyperlyric.root.presentation.LyricPresentationScheduler

internal data class IslandSlotRuntimeConfig(
    val activeMode: Int,
    val leftMode: Int,
    val rightMode: Int,
    val geometry: IslandSlotGeometryConfig,
    val dynamicWidthBasis: Int,
    val pauseBehavior: Int,
    val textSizeSp: Int,
    val textSizeRatio: Float,
    val multiLineScale: Float = RootConstants.DEFAULT_HOOK_MULTI_LINE_SCALE,
    val fontWeight: Int,
    val fontItalic: Boolean,
    val fadingEdgeLength: Int,
    val gradientProgress: Boolean,
    val wordEffect: Int,
    val wordRevealAnimation: Int,
    val wordRevealSpeedRate: Int,
    val lyricAlignment: Int,
    val musicInfoAlignment: Int,
    val lyricAnimationEnabled: Boolean,
    val lyricAnimationSpec: LyricAnimSpec,
    val lyricAnimationSpeedRate: Int,
    val lyricMarqueeEnabled: Boolean,
    val lyricMarqueeSpeed: Int,
    val lyricMarqueeDelay: Int,
    val lyricMarqueeLoopDelay: Int,
    val lyricMarqueeInfinite: Boolean,
    val lyricMarqueeStopEnd: Boolean,
    val metadataMarqueeEnabled: Boolean,
    val metadataMarqueeSpeed: Int,
    val metadataMarqueeDelay: Int,
    val metadataMarqueeLoopDelay: Int,
    val metadataMarqueeInfinite: Boolean,
    val syllableRelative: Boolean,
    val syllableHighlight: Boolean,
    val syllableLineDisplay: Boolean,
    val onlySecondary: Boolean,
    val swapSecondary: Boolean,
    val autoDuet: Boolean,
    val amllDuetPerformance: Boolean,
    val lyricContentDisplay: LyricContentDisplaySettings,
    val textColorStyle: Int,
    val useLineColorStyles: Boolean = false,
    val adaptiveBackgroundTone: Boolean = RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE,
    val primaryTextOpacity: Float = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
    val secondaryTextOpacity: Float = RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY,
    val primaryTextOpacityDarkBg: Float = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
    val primaryTextOpacityLightBg: Float = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
    val secondaryTextOpacityDarkBg: Float = RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY,
    val secondaryTextOpacityLightBg: Float = RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY,
    val primaryTextColor: Int = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_COLOR,
    val secondaryTextColor: Int = RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_COLOR,
    val primaryTextColorDarkBg: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG,
    val primaryTextColorLightBg: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG,
    val secondaryTextColorDarkBg: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG,
    val secondaryTextColorLightBg: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG,
    val primaryTextColorStyle: Int = RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE,
    val secondaryTextColorStyle: Int = RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE,
    val customFontPath: String,
    val narrowLatinFont: Boolean,
    val wordMotionEnabled: Boolean,
    val wordMotionCjkLift: Float,
    val wordMotionCjkWave: Float,
    val wordMotionLatinByCharacter: Boolean,
    val wordMotionLatinLift: Float,
    val wordMotionLatinWave: Float,
    val wordHighlightUnsungOpacity: Float,
    val wordHighlightSungOpacity: Float,
    val statusBarMusicInfoTopLine: Boolean =
        RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
    val swapMusicInfoLyricStyle: Boolean =
        RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
    val presentation: LyricPresentationScheduler.Presentation
) {
    val isSplitMode: Boolean
        get() = activeMode == 1

    val extractCoverTextColor: Boolean
        get() = LyricTextColorStylePolicy.usesCoverColor(textColorStyle) ||
                LyricTextColorStylePolicy.lineStyleUsesCoverColor(primaryTextColorStyle) ||
                LyricTextColorStylePolicy.lineStyleUsesCoverColor(secondaryTextColorStyle)

    val extractCoverTextGradient: Boolean
        get() = LyricTextColorStylePolicy.usesCoverGradient(textColorStyle) ||
                LyricTextColorStylePolicy.lineStyleUsesCoverGradient(primaryTextColorStyle) ||
                LyricTextColorStylePolicy.lineStyleUsesCoverGradient(secondaryTextColorStyle)

    val followStatusBarTextColor: Boolean
        get() = LyricTextColorStylePolicy.followsStatusBar(textColorStyle)

    val effectiveBackgroundIsDark: Boolean
        get() = if (adaptiveBackgroundTone) {
            StatusBarTextColorHooker.currentBackgroundIsDark()
        } else {
            true
        }

    val styleSignature: String = listOf(
        activeMode,
        textSizeSp,
        textSizeRatio,
        multiLineScale,
        fontWeight,
        fontItalic,
        fadingEdgeLength,
        gradientProgress,
        wordEffect,
        wordRevealAnimation,
        wordRevealSpeedRate,
        lyricAlignment,
        musicInfoAlignment,
        lyricAnimationEnabled,
        lyricAnimationSpec.signature,
        lyricAnimationSpeedRate,
        lyricMarqueeEnabled,
        lyricMarqueeSpeed,
        lyricMarqueeDelay,
        lyricMarqueeLoopDelay,
        lyricMarqueeInfinite,
        lyricMarqueeStopEnd,
        metadataMarqueeEnabled,
        metadataMarqueeSpeed,
        metadataMarqueeDelay,
        metadataMarqueeLoopDelay,
        metadataMarqueeInfinite,
        syllableRelative,
        syllableHighlight,
        syllableLineDisplay,
        onlySecondary,
        swapSecondary,
        autoDuet,
        amllDuetPerformance,
        lyricContentDisplay.showTranslation,
        lyricContentDisplay.showRoma,
        lyricContentDisplay.showNextLyric,
        lyricContentDisplay.showBackgroundVocal,
        lyricContentDisplay.showOverlappingLine,
        lyricContentDisplay.showAutoWrap,
        lyricContentDisplay.order,
        customFontPath,
        narrowLatinFont,
        wordMotionEnabled,
        wordMotionCjkLift,
        wordMotionCjkWave,
        wordMotionLatinByCharacter,
        wordMotionLatinLift,
        wordMotionLatinWave,
        wordHighlightUnsungOpacity,
        wordHighlightSungOpacity,
        primaryTextOpacity,
        secondaryTextOpacity,
        primaryTextOpacityDarkBg,
        primaryTextOpacityLightBg,
        secondaryTextOpacityDarkBg,
        secondaryTextOpacityLightBg,
        primaryTextColor,
        secondaryTextColor,
        primaryTextColorDarkBg,
        primaryTextColorLightBg,
        secondaryTextColorDarkBg,
        secondaryTextColorLightBg,
        primaryTextColorStyle,
        secondaryTextColorStyle,
        useLineColorStyles,
        adaptiveBackgroundTone
    ).joinToString("|")

    fun styleSignatureForMode(mode: Int): String =
        if (mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC) {
            "$styleSignature|combined|$swapMusicInfoLyricStyle"
        } else {
            styleSignature
        }

    fun modeForTag(tag: String): Int {
        return resolveContentMode(
            if (tag == IslandProbeUtils.LEFT_TEST_VIEW_TAG) leftMode else rightMode
        )
    }

    fun resolveContentMode(configuredMode: Int): Int = presentation.resolveContentMode(configuredMode)

    fun isLeftTag(tag: String): Boolean {
        return tag == IslandProbeUtils.LEFT_TEST_VIEW_TAG
    }

    companion object {
        fun from(prefs: SharedPreferences): IslandSlotRuntimeConfig =
            IslandSlotRuntimeConfigReader.read(prefs)
    }
}
