// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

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
 * 5. AI 翻译参数（温度 / Top-P / 词元最大值）
 * 6. Lyricon 歌词源时间偏移（所有 provider 动态前缀键）
 * 7. 音乐信息「隐藏歌名别名」「字段连接符」
 * 8. 歌词显示「仅显示翻译/罗马音」「原词和翻译/罗马音对调位置」「尾奏超时时长」「占位符时长」「长间奏时长」
 * 9. 歌词增强缓存上限（AMLL TTML / AI 翻译）
 * 10. 状态栏歌词「图标插入位置」「布局插入位置」「显示内容」
 * 11. 歌词切换动画自定义（自定义开关、草稿；已保存的自定义动画列表重置时保留）
 * 12. 媒体卡片自定义布局（当前生效的自定义布局规格；已保存的布局预设列表重置时保留）
 */
object GeekModePolicy {
    private const val FLOAT_EPSILON = 0.0001f

    fun isActive(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(
            RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
            RootConstants.DEFAULT_HOOK_GEEK_SETTINGS_ACTIVE
        )

    fun readEffectiveTailTimeoutDelaySeconds(prefs: SharedPreferences): Int {
        if (!isActive(prefs)) {
            return RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
        }
        return RootConstants.normalizeTailTimeoutDelaySeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
                RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
            )
        )
    }

    fun readEffectivePlaceholderMinDurationSeconds(prefs: SharedPreferences): Int {
        if (!isActive(prefs)) {
            return RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
        }
        return RootConstants.normalizePlaceholderMinDurationSeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
                RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
            )
        )
    }

    fun readEffectiveLongInterludeMinGapSeconds(prefs: SharedPreferences): Int {
        if (!isActive(prefs)) {
            return RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
        }
        return RootConstants.normalizeLongInterludeMinGapSeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
                RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
            )
        )
    }

    fun readEffectiveAmllCacheMaxEntries(prefs: SharedPreferences): Int {
        if (!isActive(prefs)) {
            return RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
        }
        return RootConstants.normalizeLyricEnhancementCacheMaxEntries(
            prefs.getInt(
                RootConstants.KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES,
                RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
            )
        )
    }

    fun readEffectiveAiTranslationCacheMaxEntries(prefs: SharedPreferences): Int {
        if (!isActive(prefs)) {
            return RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
        }
        return RootConstants.normalizeLyricEnhancementCacheMaxEntries(
            prefs.getInt(
                RootConstants.KEY_HOOK_AI_TRANS_CACHE_MAX_ENTRIES,
                RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
            )
        )
    }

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

        val temperature = getFloatCompat(
            prefs,
            RootConstants.KEY_HOOK_AI_TRANS_TEMPERATURE,
            RootConstants.DEFAULT_HOOK_AI_TRANS_TEMPERATURE
        )
        if (!approxEquals(temperature, RootConstants.DEFAULT_HOOK_AI_TRANS_TEMPERATURE)) return true

        val topP = getFloatCompat(
            prefs,
            RootConstants.KEY_HOOK_AI_TRANS_TOP_P,
            RootConstants.DEFAULT_HOOK_AI_TRANS_TOP_P
        )
        if (!approxEquals(topP, RootConstants.DEFAULT_HOOK_AI_TRANS_TOP_P)) return true

        val maxTokens = prefs.getLong(
            RootConstants.KEY_HOOK_AI_TRANS_MAX_TOKENS,
            RootConstants.DEFAULT_HOOK_AI_TRANS_MAX_TOKENS
        )
        if (maxTokens != RootConstants.DEFAULT_HOOK_AI_TRANS_MAX_TOKENS) return true

        val hasNonDefaultDelay = prefs.all.any { (key, value) ->
            key.startsWith(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX) &&
                    ((value as? Number)?.toInt() ?: RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY) !=
                    RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
        }
        if (hasNonDefaultDelay) return true

        if (MusicInfoLayoutPolicy.readSeparator(prefs) != RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_SEPARATOR) {
            return true
        }
        if (MusicInfoLayoutPolicy.readHideTitleAlias(prefs) != RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS) {
            return true
        }

        if (prefs.getBoolean(RootConstants.KEY_HOOK_ONLY_SECONDARY, RootConstants.DEFAULT_HOOK_ONLY_SECONDARY) !=
            RootConstants.DEFAULT_HOOK_ONLY_SECONDARY
        ) {
            return true
        }
        if (prefs.getBoolean(RootConstants.KEY_HOOK_SWAP_SECONDARY, RootConstants.DEFAULT_HOOK_SWAP_SECONDARY) !=
            RootConstants.DEFAULT_HOOK_SWAP_SECONDARY
        ) {
            return true
        }
        val tailTimeoutDelay = RootConstants.normalizeTailTimeoutDelaySeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
                RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
            )
        )
        if (tailTimeoutDelay != RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS) {
            return true
        }
        val placeholderMinDuration = RootConstants.normalizePlaceholderMinDurationSeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
                RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
            )
        )
        if (placeholderMinDuration != RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS) {
            return true
        }
        val longInterludeMinGap = RootConstants.normalizeLongInterludeMinGapSeconds(
            prefs.getInt(
                RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
                RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
            )
        )
        if (longInterludeMinGap != RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS) {
            return true
        }
        val amllCacheMax = RootConstants.normalizeLyricEnhancementCacheMaxEntries(
            prefs.getInt(
                RootConstants.KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES,
                RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
            )
        )
        if (amllCacheMax != RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES) {
            return true
        }
        val aiCacheMax = RootConstants.normalizeLyricEnhancementCacheMaxEntries(
            prefs.getInt(
                RootConstants.KEY_HOOK_AI_TRANS_CACHE_MAX_ENTRIES,
                RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
            )
        )
        if (aiCacheMax != RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ORDER
            ) != RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ORDER
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER
            ) != RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE
            ) != RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP
            ) != RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP
        ) {
            return true
        }
        if (!approxEquals(
                prefs.getFloat(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
                ),
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
            )
        ) {
            return true
        }
        if (!approxEquals(
                prefs.getFloat(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
                ),
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
            )
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_LEFT,
                RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_LEFT
            ) != RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_LEFT
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT,
                RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_RIGHT
            ) != RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_RIGHT
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT,
                RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_LEFT
            ) != RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_LEFT
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT,
                RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_RIGHT
            ) != RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_RIGHT
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS,
                RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS
            ) != RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
            ) != RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
        ) {
            return true
        }
        if (prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
                RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT
            ) != RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT
        ) {
            return true
        }

        if (prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
                RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED
            ) != RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED ||
            RootConstants.isUserAnimId(prefs.getString(RootConstants.KEY_HOOK_ANIM_ID, null))
        ) {
            return true
        }

        if (!prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null).isNullOrBlank() ||
            !prefs.getString(RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC, null).isNullOrBlank() ||
            !prefs.getString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, null).isNullOrBlank()
        ) {
            return true
        }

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
        editor.putFloat(
            RootConstants.KEY_HOOK_AI_TRANS_TEMPERATURE,
            RootConstants.DEFAULT_HOOK_AI_TRANS_TEMPERATURE
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_AI_TRANS_TOP_P,
            RootConstants.DEFAULT_HOOK_AI_TRANS_TOP_P
        )
        editor.putLong(
            RootConstants.KEY_HOOK_AI_TRANS_MAX_TOKENS,
            RootConstants.DEFAULT_HOOK_AI_TRANS_MAX_TOKENS
        )
        prefs.all.keys
            .filter { it.startsWith(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX) }
            .forEach { key ->
                editor.putInt(key, RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY)
            }
        editor.putString(
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SEPARATOR,
            RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_SEPARATOR
        )
        editor.putBoolean(
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS,
            RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS
        )
        editor.putBoolean(
            RootConstants.KEY_HOOK_ONLY_SECONDARY,
            RootConstants.DEFAULT_HOOK_ONLY_SECONDARY
        )
        editor.putBoolean(
            RootConstants.KEY_HOOK_SWAP_SECONDARY,
            RootConstants.DEFAULT_HOOK_SWAP_SECONDARY
        )
        editor.putInt(
            RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
            RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
        )
        editor.putInt(
            RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
            RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
        )
        editor.putInt(
            RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
            RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
        )
        editor.putInt(
            RootConstants.KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES,
            RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
        )
        editor.putInt(
            RootConstants.KEY_HOOK_AI_TRANS_CACHE_MAX_ENTRIES,
            RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
        )
        editor.putInt(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ORDER
        )
        editor.putInt(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER
        )
        editor.putInt(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE
        )
        editor.putInt(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
        )
        editor.putFloat(
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_LEFT,
            RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_LEFT
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT,
            RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_RIGHT
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT,
            RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_LEFT
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT,
            RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_RIGHT
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS,
            RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS
        )
        editor.putInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
        )
        editor.putInt(
            RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
            RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT
        )
        editor.putBoolean(
            RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
            RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED
        )
        editor.remove(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT)
        // 已保存的自定义动画列表属于用户资产，重置时保留；仅当当前选中项是自定义动画时回退默认预设。
        if (RootConstants.isUserAnimId(prefs.getString(RootConstants.KEY_HOOK_ANIM_ID, null))) {
            editor.putString(RootConstants.KEY_HOOK_ANIM_ID, RootConstants.DEFAULT_HOOK_ANIM_ID)
        }
        // 已保存的媒体卡片布局预设属于用户资产，重置时保留；仅清除当前生效的自定义布局规格。
        editor.remove(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC)
        editor.remove(RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC)
        editor.remove(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC)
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