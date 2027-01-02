// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.color

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.LyricTextColorStylePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.WordHighlightPreferencePolicy

/**
 * 单行（主行或副行）颜色与双极性不透明度不可变快照。
 * 仅描述颜色与不透明度，不包含字号/比例等尺寸属性。
 */
data class LineColorSettings(
    val style: Int = RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE,
    val darkBgColor: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG,
    val lightBgColor: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG,
    val darkBgOpacity: Float = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
    val lightBgOpacity: Float = RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
) {
    val usesCoverColor: Boolean
        get() = LyricTextColorStylePolicy.lineStyleUsesCoverColor(style)

    val usesCoverGradient: Boolean
        get() = LyricTextColorStylePolicy.lineStyleUsesCoverGradient(style)

    val usesCustomColor: Boolean
        get() = LyricTextColorStylePolicy.lineStyleUsesCustomColor(style)

    val hasPolarityOpacityDiff: Boolean
        get() = darkBgOpacity != lightBgOpacity

    fun colorFor(isDarkBackground: Boolean): Int =
        if (isDarkBackground) darkBgColor else lightBgColor

    fun opacityFor(isDarkBackground: Boolean): Float =
        if (isDarkBackground) darkBgOpacity else lightBgOpacity

    val signature: String
        get() = "$style|$darkBgColor|$lightBgColor|$darkBgOpacity|$lightBgOpacity"
}

/**
 * 逐字歌词已演唱 / 未演唱不透明度快照。
 */
data class WordHighlightOpacitySettings(
    val unsungOpacity: Float = RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY,
    val sungOpacity: Float = RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY,
) {
    val signature: String
        get() = "$unsungOpacity|$sungOpacity"
}

/**
 * 歌词文字颜色与不透明度统一快照模型（不含字号等尺寸属性）。
 */
data class LyricColorSettings(
    val globalStyle: Int = RootConstants.DEFAULT_HOOK_TEXT_COLOR_STYLE,
    val adaptiveBackgroundTone: Boolean = RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE,
    val primary: LineColorSettings = LineColorSettings(),
    val secondary: LineColorSettings = LineColorSettings(),
    val wordHighlight: WordHighlightOpacitySettings = WordHighlightOpacitySettings(),
    val useLineColorStyles: Boolean = false,
) {
    val usesCoverColor: Boolean
        get() = LyricTextColorStylePolicy.usesCoverColor(globalStyle) ||
                primary.usesCoverColor ||
                secondary.usesCoverColor

    val usesCoverGradient: Boolean
        get() = LyricTextColorStylePolicy.usesCoverGradient(globalStyle) ||
                primary.usesCoverGradient ||
                secondary.usesCoverGradient

    val followsStatusBar: Boolean
        get() = LyricTextColorStylePolicy.followsStatusBar(globalStyle)

    fun needsBackgroundToneRefresh(effectiveGlobalStyle: Int = globalStyle): Boolean =
        (!useLineColorStyles && LyricTextColorStylePolicy.usesCoverColor(effectiveGlobalStyle)) ||
                primary.usesCoverColor ||
                secondary.usesCoverColor ||
                primary.usesCustomColor ||
                secondary.usesCustomColor ||
                primary.hasPolarityOpacityDiff ||
                secondary.hasPolarityOpacityDiff

    val signature: String
        get() = "$globalStyle|$useLineColorStyles|$adaptiveBackgroundTone|${primary.signature}|" +
                "${secondary.signature}|${wordHighlight.signature}"

    companion object {
        /**
         * 读取运行时生效的颜色快照：当极客配置被设为「保留但不生效」时，
         * 保留 globalStyle（普通模式基础颜色），其余极客项回退默认值；
         * 当极客模式开启，或主/副行存在非默认独立样式时，启用 [useLineColorStyles]
         * 隔离普通模式的 globalStyle，避免隐藏的旧值覆盖主/副行的「默认」。
         */
        fun readEffective(prefs: SharedPreferences): LyricColorSettings {
            if (!GeekModePolicy.isActive(prefs)) {
                return LyricColorSettings(
                    globalStyle = LyricTextColorStylePolicy.read(prefs),
                )
            }
            val geekModeEnabled = prefs.getBoolean(
                UIConstants.KEY_GEEK_MODE,
                UIConstants.DEFAULT_GEEK_MODE,
            )
            val settings = read(prefs)
            val useLineColorStyles = geekModeEnabled ||
                settings.primary.style != RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT ||
                settings.secondary.style != RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT
            return settings.copy(useLineColorStyles = useLineColorStyles)
        }

        fun read(prefs: SharedPreferences): LyricColorSettings {
            val wordHighlight = WordHighlightPreferencePolicy.read(prefs)
            return LyricColorSettings(
                globalStyle = LyricTextColorStylePolicy.read(prefs),
                adaptiveBackgroundTone = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE,
                    RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE
                ),
                primary = LineColorSettings(
                    style = LyricTextColorStylePolicy.readLineStyle(
                        prefs,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG
                    ),
                    darkBgColor = LyricTextColorStylePolicy.readLineCustomColor(
                        prefs,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
                        isDarkBackground = true
                    ),
                    lightBgColor = LyricTextColorStylePolicy.readLineCustomColor(
                        prefs,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
                        isDarkBackground = false
                    ),
                    darkBgOpacity = LyricTextColorStylePolicy.readLineOpacity(
                        prefs,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY,
                        RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
                        isDarkBackground = true
                    ),
                    lightBgOpacity = LyricTextColorStylePolicy.readLineOpacity(
                        prefs,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG,
                        RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY,
                        RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY,
                        isDarkBackground = false
                    ),
                ),
                secondary = LineColorSettings(
                    style = LyricTextColorStylePolicy.readLineStyle(
                        prefs,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG
                    ),
                    darkBgColor = LyricTextColorStylePolicy.readLineCustomColor(
                        prefs,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
                        isDarkBackground = true
                    ),
                    lightBgColor = LyricTextColorStylePolicy.readLineCustomColor(
                        prefs,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
                        isDarkBackground = false
                    ),
                    darkBgOpacity = LyricTextColorStylePolicy.readLineOpacity(
                        prefs,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY,
                        RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY,
                        isDarkBackground = true
                    ),
                    lightBgOpacity = LyricTextColorStylePolicy.readLineOpacity(
                        prefs,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG,
                        RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY,
                        RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY,
                        isDarkBackground = false
                    ),
                ),
                wordHighlight = WordHighlightOpacitySettings(
                    unsungOpacity = wordHighlight.unsungOpacity,
                    sungOpacity = wordHighlight.sungOpacity,
                ),
            )
        }
    }
}
