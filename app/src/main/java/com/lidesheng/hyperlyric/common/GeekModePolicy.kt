package com.lidesheng.hyperlyric.common

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.color.LyricColorSettings
import kotlin.math.abs

/**
 * 极客模式涵盖的进阶配置检测与重置策略。
 *
 * 范围：
 * 1. 主/副行颜色与不透明度（超级岛 + 状态栏两套独立存储键）
 * 2. 深浅背景自适应开关
 * 3. 逐字歌词不透明度（未演唱 / 已演唱）
 * 4. 逐字动效微调项（中/英文上浮系数与波长系数）
 */
object GeekModePolicy {
    private const val FLOAT_EPSILON = 0.0001f

    fun hasNonDefaultSettings(prefs: SharedPreferences): Boolean {
        val islandColors = LyricColorSettings.read(prefs)
        val statusBarColors = LyricColorSettings.read(StatusBarLyricPreferences.scoped(prefs))
        if (hasNonDefaultLineColors(islandColors) || hasNonDefaultLineColors(statusBarColors)) {
            return true
        }
        if (islandColors.adaptiveBackgroundTone) return true

        val wordHighlight = WordHighlightPreferencePolicy.read(prefs)
        if (!approxEquals(wordHighlight.unsungOpacity, RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY)) {
            return true
        }
        if (!approxEquals(wordHighlight.sungOpacity, RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY)) {
            return true
        }

        val wordMotion = WordMotionPreferencePolicy.read(prefs)
        if (!approxEquals(wordMotion.cjkLiftFactor, RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT)) return true
        if (!approxEquals(wordMotion.cjkWaveFactor, RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE)) return true
        if (!approxEquals(wordMotion.latinLiftFactor, RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT)) return true
        if (!approxEquals(wordMotion.latinWaveFactor, RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE)) return true

        return false
    }

    fun resetSettings(prefs: SharedPreferences) {
        val editor = prefs.edit()
        resetLineColors(editor, keyMapper = { it })
        resetLineColors(editor, keyMapper = { StatusBarLyricPreferences.scopedKey(it) })

        editor.putBoolean(
            RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE,
            RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY,
            RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY,
            RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT,
            RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE,
            RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT,
            RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE,
            RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE
        )
        editor.apply()
        PrefsBridge.syncAllToRemote()
    }

    private fun hasNonDefaultLineColors(settings: LyricColorSettings): Boolean {
        return settings.primary.style != RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE ||
                settings.primary.darkBgColor != RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG ||
                settings.primary.lightBgColor != RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG ||
                !approxEquals(settings.primary.darkBgOpacity, RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY) ||
                !approxEquals(settings.primary.lightBgOpacity, RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY) ||
                settings.secondary.style != RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE ||
                settings.secondary.darkBgColor != RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG ||
                settings.secondary.lightBgColor != RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG ||
                !approxEquals(settings.secondary.darkBgOpacity, RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY) ||
                !approxEquals(settings.secondary.lightBgOpacity, RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY)
    }

    private fun resetLineColors(
        editor: SharedPreferences.Editor,
        keyMapper: (String) -> String,
    ) {
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE),
            RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE),
            RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR),
            RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_COLOR
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR),
            RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_COLOR
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG),
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG),
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG),
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG
        )
        editor.putInt(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG),
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY),
            RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY),
            RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG),
            RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG),
            RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG),
            RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY
        )
        editor.putFloat(
            keyMapper(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG),
            RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY
        )
    }

    private fun approxEquals(a: Float, b: Float): Boolean = abs(a - b) <= FLOAT_EPSILON
}
