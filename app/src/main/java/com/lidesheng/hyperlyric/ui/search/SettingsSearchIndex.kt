// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.search

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.LyricTypePreference
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.color.LyricColorSettings
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementConstants
import com.lidesheng.hyperlyric.ui.navigation.Route

enum class SearchPageGroup(
    val route: Route,
    @StringRes val titleRes: Int,
) {
    HOOK_SETTINGS(Route.HookSettings, R.string.title_lyric_settings),
    LYRIC_SOURCE(Route.LyricSource, R.string.title_lyric_source),
    SUPER_ISLAND(Route.SuperIslandSettings, R.string.title_super_island),
    STATUS_BAR(Route.StatusBarLyricSettings, R.string.title_status_bar),
    LYRIC_DISPLAY(Route.LyricDisplay, R.string.title_text),
    LYRIC_CONTENT(Route.LyricContentSettings, R.string.title_content_layout_lyric),
    VERBATIM_LYRIC(Route.VerbatimLyric, R.string.title_verbatim_lyric),
    LYRIC_ANIMATION(Route.LyricAnimation, R.string.title_lyric_anim),
    MUSIC_INFO(Route.MusicInfoSettings, R.string.title_content_layout_music_info),
    LYRIC_ENHANCEMENT(Route.LyricEnhancement, R.string.title_lyric_enhancement),
    AI_TRANSLATION(
        Route.LyricEnhancementSettings(LyricEnhancementConstants.AI_TRANSLATION_FEATURE_ID),
        R.string.title_openai_translation,
    ),
    AMLL_TTML(
        Route.LyricEnhancementSettings(LyricEnhancementConstants.AMLL_TTML_FEATURE_ID),
        R.string.title_amll_ttml,
    ),
    MEDIA_CARD(Route.MediaCardSettings, R.string.title_media_cards),
    MEDIA_CARD_NOTIFICATION(
        Route.NotificationMediaCardSettings,
        R.string.title_notification_center,
    ),
    MEDIA_CARD_SUPER_ISLAND(Route.SuperIslandMediaCardSettings, R.string.title_super_island),
    MEDIA_CARD_CONTROL_CENTER(Route.ControlCenterMediaCardSettings, R.string.title_control_center),
    ALWAYS_ON_DISPLAY(Route.AlwaysOnDisplaySettings, R.string.title_always_on_display),
    SPECIAL_FEATURES(Route.SpecialFeatures, R.string.title_special_features),
    DYNAMIC_ISLAND_NOTIFICATION(
        Route.DynamicIslandNotification,
        R.string.title_dynamic_island_lyrics,
    ),
    DYNAMIC_ISLAND_NOTIFICATION_SETTINGS(
        Route.DynamicIslandNotificationSettings,
        R.string.title_notification_settings,
    ),
    APP_SETTINGS(Route.Settings, R.string.title_settings_page),
    THEME_SETTINGS(Route.ThemeSettings, R.string.title_theme_settings),
    ABOUT_HELP(Route.Help, R.string.title_help),
    ABOUT_CHANGELOG(Route.Changelog, R.string.title_changelog),
    ABOUT_CONTRIBUTORS(Route.Contributors, R.string.title_contributors),
    ABOUT_LICENSES(Route.Licenses, R.string.title_licenses),
}

@Immutable
data class SearchableSetting(
    val id: String,
    val pageGroup: SearchPageGroup,
    @StringRes val titleRes: Int,
    @StringRes val pathResIds: List<Int>,
    val targetRoute: Route = pageGroup.route,
    val isPageEntry: Boolean = false,
    val requiresGeekMode: Boolean = false,
    val onlyWhenGeekModeOff: Boolean = false,
    val extraKeywords: List<String> = emptyList(),
)

@Immutable
data class ResolvedSearchSetting(
    val id: String,
    val pageGroup: SearchPageGroup,
    val title: String,
    val path: String,
    val targetRoute: Route,
    val isPageEntry: Boolean,
    val requiresGeekMode: Boolean,
    val onlyWhenGeekModeOff: Boolean,
    val extraKeywords: List<String>,
    val titleLower: String,
    val keywordsLower: List<String>,
)

@Immutable
data class SearchResultGroup(
    val pageGroup: SearchPageGroup,
    val items: List<ResolvedSearchSetting>,
)

object SettingsSearchIndex {
    val items: List<SearchableSetting> = buildList {
        fun pageEntry(
            id: String,
            group: SearchPageGroup,
            titleRes: Int = group.titleRes,
            pathResIds: List<Int>,
            targetRoute: Route = group.route,
            extraKeywords: List<String> = emptyList(),
        ) {
            add(
                SearchableSetting(
                    id = id,
                    pageGroup = group,
                    titleRes = titleRes,
                    pathResIds = pathResIds,
                    targetRoute = targetRoute,
                    isPageEntry = true,
                    extraKeywords = extraKeywords,
                )
            )
        }

        fun entry(
            id: String,
            group: SearchPageGroup,
            titleRes: Int,
            pathResIds: List<Int>,
            targetRoute: Route = group.route,
            requiresGeekMode: Boolean = false,
            onlyWhenGeekModeOff: Boolean = false,
            extraKeywords: List<String> = emptyList(),
        ) {
            add(
                SearchableSetting(
                    id = id,
                    pageGroup = group,
                    titleRes = titleRes,
                    pathResIds = pathResIds,
                    targetRoute = targetRoute,
                    requiresGeekMode = requiresGeekMode,
                    onlyWhenGeekModeOff = onlyWhenGeekModeOff,
                    extraKeywords = extraKeywords,
                )
            )
        }

        val sys = R.string.title_lyric_settings
        val media = R.string.title_media_cards
        val app = R.string.title_settings_page
        val about = R.string.about

        // ==================== 系统歌词（HookSettings） ====================
        pageEntry("hook_page", SearchPageGroup.HOOK_SETTINGS, pathResIds = listOf(sys))
        entry("hook_enable", SearchPageGroup.HOOK_SETTINGS, R.string.title_enable, listOf(sys, R.string.title_enable))
        entry("hook_lyric_type", SearchPageGroup.HOOK_SETTINGS, R.string.title_lyric_type, listOf(sys, R.string.title_lyric_type))

        // ==================== 歌词源 ====================
        val source = R.string.title_lyric_source
        pageEntry("lyric_source_page", SearchPageGroup.LYRIC_SOURCE, pathResIds = listOf(source))
        entry("lyric_source_select", SearchPageGroup.LYRIC_SOURCE, R.string.title_lyric_source, listOf(source, R.string.title_lyric_source), extraKeywords = listOf("Lyricon", "SuperLyric", "Metadata"))

        // ==================== 超级岛（系统歌词/超级岛） ====================
        val island = R.string.title_super_island
        pageEntry("super_island_page", SearchPageGroup.SUPER_ISLAND, pathResIds = listOf(sys, island))
        entry("island_width", SearchPageGroup.SUPER_ISLAND, R.string.title_super_island_width, listOf(sys, island, R.string.title_super_island_width))
        entry("island_dynamic_width_basis", SearchPageGroup.SUPER_ISLAND, R.string.title_dynamic_width_basis, listOf(sys, island, R.string.title_dynamic_width_basis), requiresGeekMode = true)
        entry("island_disable_width_limit", SearchPageGroup.SUPER_ISLAND, R.string.title_super_island_disable_width_limit, listOf(sys, island, R.string.title_super_island_disable_width_limit))
        entry("island_left_padding", SearchPageGroup.SUPER_ISLAND, R.string.title_left_padding, listOf(sys, island, R.string.title_left_padding), requiresGeekMode = true)
        entry("island_right_padding", SearchPageGroup.SUPER_ISLAND, R.string.title_right_padding, listOf(sys, island, R.string.title_right_padding), requiresGeekMode = true)
        entry("island_mod_scope", SearchPageGroup.SUPER_ISLAND, R.string.title_island_modification_scope, listOf(sys, island, R.string.title_island_modification_scope))
        entry("island_audio_cover", SearchPageGroup.SUPER_ISLAND, R.string.title_audio_cover, listOf(sys, island, R.string.title_audio_cover))
        entry("island_left", SearchPageGroup.SUPER_ISLAND, R.string.title_super_island_left, listOf(sys, island, R.string.title_super_island_left))
        entry("island_right", SearchPageGroup.SUPER_ISLAND, R.string.title_super_island_right, listOf(sys, island, R.string.title_super_island_right))
        entry("island_audio_rhythm", SearchPageGroup.SUPER_ISLAND, R.string.title_audio_rhythm, listOf(sys, island, R.string.title_audio_rhythm))
        entry("island_glow_cover_color", SearchPageGroup.SUPER_ISLAND, R.string.title_glow_cover_color, listOf(sys, island, R.string.title_glow_cover_color))
        entry("island_progress_glow", SearchPageGroup.SUPER_ISLAND, R.string.title_island_progress_glow, listOf(sys, island, R.string.title_island_progress_glow))
        entry("island_progress_style", SearchPageGroup.SUPER_ISLAND, R.string.title_island_progress_style, listOf(sys, island, R.string.title_island_progress_style))
        entry("island_split_lyric", SearchPageGroup.SUPER_ISLAND, R.string.title_split_lyric, listOf(sys, island, R.string.title_split_lyric))
        entry("island_swipe_behavior", SearchPageGroup.SUPER_ISLAND, R.string.title_island_swipe_behavior, listOf(sys, island, R.string.title_island_swipe_behavior))
        entry("island_swipe_threshold", SearchPageGroup.SUPER_ISLAND, R.string.title_island_swipe_threshold, listOf(sys, island, R.string.title_island_swipe_threshold))
        entry("island_long_press_behavior", SearchPageGroup.SUPER_ISLAND, R.string.title_island_long_press_behavior, listOf(sys, island, R.string.title_island_long_press_behavior))

        // ==================== 状态栏 ====================
        val statusBar = R.string.title_status_bar
        pageEntry("status_bar_page", SearchPageGroup.STATUS_BAR, pathResIds = listOf(sys, statusBar))
        entry("sb_icon", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_icon, listOf(sys, statusBar, R.string.title_status_bar_lyric_icon))
        entry("sb_icon_style", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_icon_style, listOf(sys, statusBar, R.string.title_status_bar_lyric_icon_style))
        entry("sb_icon_insert_order", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_insertion_order, listOf(sys, statusBar, R.string.title_status_bar_lyric_icon, R.string.title_status_bar_lyric_insertion_order), requiresGeekMode = true, extraKeywords = listOf("图标", "icon"))
        entry("sb_icon_size", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_icon_size, listOf(sys, statusBar, R.string.title_status_bar_lyric_icon_size))
        entry("sb_icon_spacing", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_icon_spacing, listOf(sys, statusBar, R.string.title_status_bar_lyric_icon_spacing), requiresGeekMode = true)
        entry("sb_interaction", SearchPageGroup.STATUS_BAR, R.string.title_interaction, listOf(sys, statusBar, R.string.title_interaction))
        entry("sb_gesture_custom", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_gesture_custom, listOf(sys, statusBar, R.string.title_status_bar_lyric_gesture_custom))
        entry("sb_avoid_island", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_adjust_width_for_super_island, listOf(sys, statusBar, R.string.title_status_bar_lyric_adjust_width_for_super_island))
        entry("sb_layout_insert_order", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_insertion_order, listOf(sys, statusBar, R.string.title_status_bar_lyric_layout, R.string.title_status_bar_lyric_insertion_order), requiresGeekMode = true, extraKeywords = listOf("布局", "layout"))
        entry("sb_portrait_width", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_portrait_width, listOf(sys, statusBar, R.string.title_status_bar_lyric_portrait_width))
        entry("sb_landscape_width", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_landscape_width, listOf(sys, statusBar, R.string.title_status_bar_lyric_landscape_width))
        entry("sb_padding", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_padding, listOf(sys, statusBar, R.string.title_status_bar_lyric_padding), requiresGeekMode = true)
        entry("sb_content", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_content, listOf(sys, statusBar, R.string.title_status_bar_lyric_content), requiresGeekMode = true)
        entry("sb_music_info_top_line", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_music_info_top_line, listOf(sys, statusBar, R.string.title_status_bar_lyric_music_info_top_line), extraKeywords = listOf("音乐信息", "主行", "副行", "常驻", "首行", "次行", "music info"))
        entry("sb_swap_music_info_lyric_style", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_swap_music_info_lyric_style, listOf(sys, statusBar, R.string.title_status_bar_lyric_swap_music_info_lyric_style), extraKeywords = listOf("样式", "互换", "交换", "主副行", "音乐信息", "style", "swap"))
        entry("sb_clock_hide", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_clock_hide_behavior, listOf(sys, statusBar, R.string.title_status_bar_lyric_clock_hide_behavior))
        entry("sb_notif_hide", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_notification_icon_hide_behavior, listOf(sys, statusBar, R.string.title_status_bar_lyric_notification_icon_hide_behavior))
        entry("sb_island_hide", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_island_hide_behavior, listOf(sys, statusBar, R.string.title_status_bar_lyric_island_hide_behavior))
        entry("sb_hide_lock", SearchPageGroup.STATUS_BAR, R.string.title_status_bar_lyric_hide_lock_screen, listOf(sys, statusBar, R.string.title_status_bar_lyric_hide_lock_screen))

        // ==================== 文字样式 ====================
        val text = R.string.title_text
        val primaryStyle = R.string.title_primary_text_style
        val secondaryStyle = R.string.title_secondary_text_style
        pageEntry("lyric_display_page", SearchPageGroup.LYRIC_DISPLAY, pathResIds = listOf(sys, text))
        entry("ld_multi_line_scale", SearchPageGroup.LYRIC_DISPLAY, R.string.title_multi_line_scale, listOf(sys, text, R.string.title_multi_line_scale))
        entry("ld_fading_edge", SearchPageGroup.LYRIC_DISPLAY, R.string.title_fading_edge, listOf(sys, text, R.string.title_fading_edge))
        entry("ld_text_color", SearchPageGroup.LYRIC_DISPLAY, R.string.title_text_color, listOf(sys, text, R.string.title_text_color), onlyWhenGeekModeOff = true)
        entry("ld_adaptive_bg", SearchPageGroup.LYRIC_DISPLAY, R.string.title_adaptive_background_tone, listOf(sys, text, R.string.title_adaptive_background_tone), requiresGeekMode = true)
        entry("ld_custom_font", SearchPageGroup.LYRIC_DISPLAY, R.string.title_custom_font, listOf(sys, text, R.string.title_custom_font))
        entry("ld_narrow_latin", SearchPageGroup.LYRIC_DISPLAY, R.string.title_narrow_latin_font, listOf(sys, text, R.string.title_narrow_latin_font))
        entry("ld_font_weight", SearchPageGroup.LYRIC_DISPLAY, R.string.title_font_weight, listOf(sys, text, R.string.title_font_weight))
        entry("ld_italic", SearchPageGroup.LYRIC_DISPLAY, R.string.title_italic, listOf(sys, text, R.string.title_italic))
        entry("ld_primary_size", SearchPageGroup.LYRIC_DISPLAY, R.string.title_size, listOf(sys, text, primaryStyle, R.string.title_size))
        entry("ld_primary_opacity", SearchPageGroup.LYRIC_DISPLAY, R.string.title_primary_text_opacity, listOf(sys, text, primaryStyle, R.string.title_text_opacity), requiresGeekMode = true)
        entry("ld_primary_color", SearchPageGroup.LYRIC_DISPLAY, R.string.title_primary_text_color, listOf(sys, text, primaryStyle, R.string.title_text_color_short), requiresGeekMode = true)
        entry("ld_primary_custom_color", SearchPageGroup.LYRIC_DISPLAY, R.string.title_custom_text_color, listOf(sys, text, primaryStyle, R.string.title_custom_text_color), requiresGeekMode = true, extraKeywords = listOf("自定义", "颜色", "主行"))
        entry("ld_secondary_size_ratio", SearchPageGroup.LYRIC_DISPLAY, R.string.title_text_size_ratio, listOf(sys, text, secondaryStyle, R.string.title_text_size_ratio))
        entry("ld_secondary_opacity", SearchPageGroup.LYRIC_DISPLAY, R.string.title_secondary_text_opacity, listOf(sys, text, secondaryStyle, R.string.title_text_opacity), requiresGeekMode = true)
        entry("ld_secondary_color", SearchPageGroup.LYRIC_DISPLAY, R.string.title_secondary_text_color, listOf(sys, text, secondaryStyle, R.string.title_text_color_short), requiresGeekMode = true)
        entry("ld_secondary_custom_color", SearchPageGroup.LYRIC_DISPLAY, R.string.title_custom_text_color, listOf(sys, text, secondaryStyle, R.string.title_custom_text_color), requiresGeekMode = true, extraKeywords = listOf("自定义", "颜色", "副行"))

        // ==================== 歌词内容与布局 ====================
        val lyricContent = R.string.title_content_layout_lyric
        pageEntry("lyric_content_page", SearchPageGroup.LYRIC_CONTENT, pathResIds = listOf(sys, lyricContent))
        entry("lc_alignment", SearchPageGroup.LYRIC_CONTENT, R.string.title_content_layout_alignment, listOf(sys, lyricContent, R.string.title_content_layout_alignment))
        entry("lc_auto_duet", SearchPageGroup.LYRIC_CONTENT, R.string.title_auto_duet, listOf(sys, lyricContent, R.string.title_auto_duet))
        entry("lc_double_line_content", SearchPageGroup.LYRIC_CONTENT, R.string.title_double_line_content, listOf(sys, lyricContent, R.string.title_double_line_content))
        entry("lc_only_secondary", SearchPageGroup.LYRIC_CONTENT, R.string.title_only_secondary_lyric, listOf(sys, lyricContent, R.string.title_only_secondary_lyric), requiresGeekMode = true)
        entry("lc_swap_secondary", SearchPageGroup.LYRIC_CONTENT, R.string.title_swap_secondary_lyric, listOf(sys, lyricContent, R.string.title_swap_secondary_lyric), requiresGeekMode = true)
        entry("lc_behavior_after_pause", SearchPageGroup.LYRIC_CONTENT, R.string.title_behavior_after_pause, listOf(sys, lyricContent, R.string.title_behavior_after_pause))
        entry("lc_placeholder_format", SearchPageGroup.LYRIC_CONTENT, R.string.title_placeholder_format, listOf(sys, lyricContent, R.string.title_placeholder_format))
        entry("lc_placeholder_min_duration", SearchPageGroup.LYRIC_CONTENT, R.string.title_placeholder_min_duration, listOf(sys, lyricContent, R.string.title_placeholder_min_duration), requiresGeekMode = true)
        entry("lc_long_interlude_countdown", SearchPageGroup.LYRIC_CONTENT, R.string.title_lyric_long_interlude_countdown, listOf(sys, lyricContent, R.string.title_lyric_long_interlude_countdown))
        entry("lc_long_interlude_min_gap", SearchPageGroup.LYRIC_CONTENT, R.string.title_long_interlude_min_gap, listOf(sys, lyricContent, R.string.title_long_interlude_min_gap), requiresGeekMode = true)
        entry("lc_preview", SearchPageGroup.LYRIC_CONTENT, R.string.title_lyric_preview, listOf(sys, lyricContent, R.string.title_lyric_preview))
        entry("lc_no_lyrics_behavior", SearchPageGroup.LYRIC_CONTENT, R.string.title_no_lyrics_lyric_behavior, listOf(sys, lyricContent, R.string.title_no_lyrics_lyric_behavior))
        entry("lc_tail_timeout_behavior", SearchPageGroup.LYRIC_CONTENT, R.string.title_tail_timeout_behavior, listOf(sys, lyricContent, R.string.title_tail_timeout_behavior))
        entry("lc_tail_timeout_delay", SearchPageGroup.LYRIC_CONTENT, R.string.title_tail_timeout_delay, listOf(sys, lyricContent, R.string.title_tail_timeout_delay), requiresGeekMode = true)
        entry("lc_marquee", SearchPageGroup.LYRIC_CONTENT, R.string.title_lyric_marquee, listOf(sys, lyricContent, R.string.title_lyric_marquee))
        entry("lc_marquee_speed", SearchPageGroup.LYRIC_CONTENT, R.string.title_marquee_speed, listOf(sys, lyricContent, R.string.title_marquee_speed))
        entry("lc_marquee_delay", SearchPageGroup.LYRIC_CONTENT, R.string.title_marquee_delay, listOf(sys, lyricContent, R.string.title_marquee_delay))
        entry("lc_infinite_loop", SearchPageGroup.LYRIC_CONTENT, R.string.title_infinite_loop, listOf(sys, lyricContent, R.string.title_infinite_loop))
        entry("lc_marquee_loop", SearchPageGroup.LYRIC_CONTENT, R.string.title_marquee_loop, listOf(sys, lyricContent, R.string.title_marquee_loop))
        entry("lc_stop_at_end", SearchPageGroup.LYRIC_CONTENT, R.string.title_stop_at_end, listOf(sys, lyricContent, R.string.title_stop_at_end))

        // ==================== 逐字歌词 ====================
        val verbatim = R.string.title_verbatim_lyric
        pageEntry("verbatim_page", SearchPageGroup.VERBATIM_LYRIC, pathResIds = listOf(sys, lyricContent, verbatim))
        entry("vl_syllable_line", SearchPageGroup.VERBATIM_LYRIC, R.string.title_syllable_line_display, listOf(sys, lyricContent, verbatim, R.string.title_syllable_line_display))
        entry("vl_syllable_relative", SearchPageGroup.VERBATIM_LYRIC, R.string.title_syllable_relative, listOf(sys, lyricContent, verbatim, R.string.title_syllable_relative))
        entry("vl_syllable_highlight", SearchPageGroup.VERBATIM_LYRIC, R.string.title_syllable_highlight, listOf(sys, lyricContent, verbatim, R.string.title_syllable_highlight))
        entry("vl_word_effect", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_effect, listOf(sys, lyricContent, verbatim, R.string.title_word_effect))
        entry("vl_highlight_opacity", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_highlight_opacity, listOf(sys, lyricContent, verbatim, R.string.title_word_highlight_opacity), requiresGeekMode = true)
        entry("vl_gradient", SearchPageGroup.VERBATIM_LYRIC, R.string.title_gradient_progress, listOf(sys, lyricContent, verbatim, R.string.title_gradient_progress))
        entry("vl_motion", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion, listOf(sys, lyricContent, verbatim, R.string.title_word_motion))
        entry("vl_latin_by_character", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion_latin_by_character, listOf(sys, lyricContent, verbatim, R.string.title_word_motion_latin_by_character))
        entry("vl_cjk_lift", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion_cjk_lift, listOf(sys, lyricContent, verbatim, R.string.title_word_motion_cjk_lift), requiresGeekMode = true)
        entry("vl_cjk_wave", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion_cjk_wave, listOf(sys, lyricContent, verbatim, R.string.title_word_motion_cjk_wave), requiresGeekMode = true)
        entry("vl_latin_lift", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion_latin_lift, listOf(sys, lyricContent, verbatim, R.string.title_word_motion_latin_lift), requiresGeekMode = true)
        entry("vl_latin_wave", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_motion_latin_wave, listOf(sys, lyricContent, verbatim, R.string.title_word_motion_latin_wave), requiresGeekMode = true)
        entry("vl_reveal_anim", SearchPageGroup.VERBATIM_LYRIC, R.string.title_word_reveal_animation, listOf(sys, lyricContent, verbatim, R.string.title_word_reveal_animation))
        entry("vl_anim_speed", SearchPageGroup.VERBATIM_LYRIC, R.string.title_anim_speed, listOf(sys, lyricContent, verbatim, R.string.title_anim_speed))

        // ==================== 歌词动画 ====================
        val anim = R.string.title_lyric_anim
        pageEntry("lyric_anim_page", SearchPageGroup.LYRIC_ANIMATION, pathResIds = listOf(sys, lyricContent, anim))
        entry("anim_enable", SearchPageGroup.LYRIC_ANIMATION, R.string.title_enable, listOf(sys, lyricContent, anim, R.string.title_enable), extraKeywords = listOf("动画", "开关"))
        entry("anim_speed", SearchPageGroup.LYRIC_ANIMATION, R.string.title_anim_speed, listOf(sys, lyricContent, anim, R.string.title_anim_speed))
        entry("anim_style", SearchPageGroup.LYRIC_ANIMATION, R.string.title_anim_style, listOf(sys, lyricContent, anim, R.string.title_anim_style))

        // ==================== 音乐信息 ====================
        val musicInfo = R.string.title_content_layout_music_info
        pageEntry("music_info_page", SearchPageGroup.MUSIC_INFO, pathResIds = listOf(sys, musicInfo))
        entry("mi_alignment", SearchPageGroup.MUSIC_INFO, R.string.title_content_layout_alignment, listOf(sys, musicInfo, R.string.title_content_layout_alignment))
        entry("mi_hide_alias", SearchPageGroup.MUSIC_INFO, R.string.title_hide_title_alias, listOf(sys, musicInfo, R.string.title_hide_title_alias), requiresGeekMode = true)
        entry("mi_first_line", SearchPageGroup.MUSIC_INFO, R.string.title_content_layout_first_line, listOf(sys, musicInfo, R.string.title_content_layout_first_line))
        entry("mi_second_line", SearchPageGroup.MUSIC_INFO, R.string.title_content_layout_second_line, listOf(sys, musicInfo, R.string.title_content_layout_second_line))
        entry("mi_separator", SearchPageGroup.MUSIC_INFO, R.string.title_content_layout_separator, listOf(sys, musicInfo, R.string.title_content_layout_separator), requiresGeekMode = true)
        entry("mi_marquee_mode", SearchPageGroup.MUSIC_INFO, R.string.title_marquee_metadata_mode, listOf(sys, musicInfo, R.string.title_marquee_metadata_mode))
        entry("mi_marquee_speed", SearchPageGroup.MUSIC_INFO, R.string.title_marquee_metadata_speed, listOf(sys, musicInfo, R.string.title_marquee_metadata_speed))
        entry("mi_marquee_delay", SearchPageGroup.MUSIC_INFO, R.string.title_marquee_metadata_delay, listOf(sys, musicInfo, R.string.title_marquee_metadata_delay))
        entry("mi_marquee_infinite", SearchPageGroup.MUSIC_INFO, R.string.title_marquee_metadata_infinite, listOf(sys, musicInfo, R.string.title_marquee_metadata_infinite))
        entry("mi_marquee_loop", SearchPageGroup.MUSIC_INFO, R.string.title_marquee_metadata_loop, listOf(sys, musicInfo, R.string.title_marquee_metadata_loop))

        // ==================== 歌词增强 ====================
        val enhancement = R.string.title_lyric_enhancement
        val aiTrans = R.string.title_openai_translation
        val amll = R.string.title_amll_ttml
        pageEntry("lyric_enhancement_page", SearchPageGroup.LYRIC_ENHANCEMENT, pathResIds = listOf(sys, enhancement))
        pageEntry("ai_trans_page", SearchPageGroup.AI_TRANSLATION, pathResIds = listOf(sys, enhancement, aiTrans))
        entry("ai_enable", SearchPageGroup.AI_TRANSLATION, R.string.title_enable, listOf(sys, enhancement, aiTrans, R.string.title_enable), extraKeywords = listOf("AI", "翻译", "开关"))
        entry("ai_target_lang", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_target_language, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_target_language))
        entry("ai_skip_langs", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_skip_languages, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_skip_languages))
        entry("ai_skip_existing", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_skip_existing, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_skip_existing))
        entry("ai_force_override", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_force_override, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_force_override))
        entry("ai_provider", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_provider, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_provider))
        entry("ai_base_url", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_base_url, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_base_url))
        entry("ai_api_key", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_api_key, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_api_key))
        entry("ai_model", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_model, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_model))
        entry("ai_prompt", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_prompt, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_prompt))
        entry("ai_temperature", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_temperature, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_temperature), requiresGeekMode = true)
        entry("ai_top_p", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_top_p, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_top_p), requiresGeekMode = true)
        entry("ai_max_tokens", SearchPageGroup.AI_TRANSLATION, R.string.title_ai_translation_max_tokens, listOf(sys, enhancement, aiTrans, R.string.title_ai_translation_max_tokens), requiresGeekMode = true)
        entry("ai_cache_limit", SearchPageGroup.AI_TRANSLATION, R.string.title_lyric_enhancement_cache_limit, listOf(sys, enhancement, aiTrans, R.string.title_lyric_enhancement_cache_limit), requiresGeekMode = true)
        entry("ai_cache_manage", SearchPageGroup.AI_TRANSLATION, R.string.title_lyric_enhancement_cache_manage, listOf(sys, enhancement, aiTrans, R.string.title_lyric_enhancement_cache_manage), targetRoute = Route.AiTranslationCache)

        pageEntry("amll_page", SearchPageGroup.AMLL_TTML, pathResIds = listOf(sys, enhancement, amll))
        entry("amll_enable", SearchPageGroup.AMLL_TTML, R.string.title_enable, listOf(sys, enhancement, amll, R.string.title_enable), extraKeywords = listOf("AMLL", "开关"))
        entry("amll_probe", SearchPageGroup.AMLL_TTML, R.string.title_amll_platform_probe, listOf(sys, enhancement, amll, R.string.title_amll_platform_probe))
        entry("amll_base_url", SearchPageGroup.AMLL_TTML, R.string.title_amll_api_base_url, listOf(sys, enhancement, amll, R.string.title_amll_api_base_url))
        entry("amll_duet", SearchPageGroup.AMLL_TTML, R.string.title_amll_duet_performance, listOf(sys, enhancement, amll, R.string.title_amll_duet_performance))
        entry("amll_show_author", SearchPageGroup.AMLL_TTML, R.string.title_amll_show_author, listOf(sys, enhancement, amll, R.string.title_amll_show_author))
        entry("amll_ready_playlist", SearchPageGroup.AMLL_TTML, R.string.title_amll_ready_playlist, listOf(sys, enhancement, amll, R.string.title_amll_ready_playlist))
        entry("amll_database", SearchPageGroup.AMLL_TTML, R.string.title_amll_ttml_database, listOf(sys, enhancement, amll, R.string.title_amll_ttml_database))
        entry("amll_cache_limit", SearchPageGroup.AMLL_TTML, R.string.title_lyric_enhancement_cache_limit, listOf(sys, enhancement, amll, R.string.title_lyric_enhancement_cache_limit), requiresGeekMode = true)
        entry("amll_cache_manage", SearchPageGroup.AMLL_TTML, R.string.title_lyric_enhancement_cache_manage, listOf(sys, enhancement, amll, R.string.title_lyric_enhancement_cache_manage), targetRoute = Route.AmllTtmlCache)

        // ==================== 媒体卡片 ====================
        pageEntry("media_card_page", SearchPageGroup.MEDIA_CARD, pathResIds = listOf(media))
        entry("mc_remove_island_whitelist", SearchPageGroup.MEDIA_CARD, R.string.title_remove_island_whitelist, listOf(media, R.string.title_remove_island_whitelist), extraKeywords = listOf("超级岛", "白名单"))
        entry("mc_switcher_notif_enable", SearchPageGroup.MEDIA_CARD, R.string.summary_notification_media_card_switcher, listOf(media, R.string.title_notification_media_card_switcher, R.string.summary_notification_media_card_switcher), extraKeywords = listOf("通知中心", "切换", "开关"))
        entry("mc_switcher_notif_mode", SearchPageGroup.MEDIA_CARD, R.string.title_notification_media_card_switcher_mode, listOf(media, R.string.summary_notification_media_card_switcher, R.string.title_notification_media_card_switcher_mode), extraKeywords = listOf("通知中心", "切换", "卡片"))
        entry("mc_switcher_notif_max", SearchPageGroup.MEDIA_CARD, R.string.title_notification_media_card_switcher_max_count, listOf(media, R.string.summary_notification_media_card_switcher, R.string.title_notification_media_card_switcher_max_count), requiresGeekMode = true, extraKeywords = listOf("通知中心", "上限"))
        entry("mc_switcher_island_enable", SearchPageGroup.MEDIA_CARD, R.string.summary_remove_island_whitelist, listOf(media, R.string.title_notification_media_card_switcher, R.string.summary_remove_island_whitelist), extraKeywords = listOf("超级岛", "切换", "开关"))
        entry("mc_switcher_island_mode", SearchPageGroup.MEDIA_CARD, R.string.title_notification_media_card_switcher_mode, listOf(media, R.string.summary_remove_island_whitelist, R.string.title_notification_media_card_switcher_mode), extraKeywords = listOf("超级岛", "切换", "卡片"))
        entry("mc_switcher_island_max", SearchPageGroup.MEDIA_CARD, R.string.title_notification_media_card_switcher_max_count, listOf(media, R.string.summary_remove_island_whitelist, R.string.title_notification_media_card_switcher_max_count), requiresGeekMode = true, extraKeywords = listOf("超级岛", "上限"))

        // 媒体卡片 / 通知中心
        val mcNotif = R.string.title_notification_center
        pageEntry("mc_notif_page", SearchPageGroup.MEDIA_CARD_NOTIFICATION, pathResIds = listOf(media, mcNotif))
        entry("mcn_cover_style", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_audio_cover_style, listOf(media, mcNotif, R.string.title_audio_cover_style))
        entry("mcn_hide_source", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_hide_audio_cover_source, listOf(media, mcNotif, R.string.title_hide_audio_cover_source))
        entry("mcn_hide_shadow", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_hide_audio_cover_shadow, listOf(media, mcNotif, R.string.title_hide_audio_cover_shadow))
        entry("mcn_disable_flip", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_disable_media_cover_flip, listOf(media, mcNotif, R.string.title_disable_media_cover_flip))
        entry("mcn_hide_device", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_hide_media_device_switch, listOf(media, mcNotif, R.string.title_hide_media_device_switch))
        entry("mcn_hide_actions", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_hide_media_custom_actions, listOf(media, mcNotif, R.string.title_hide_media_custom_actions))
        entry("mcn_progress_style", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_progress_style, listOf(media, mcNotif, R.string.title_media_progress_style))
        entry("mcn_progress_glow", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_progress_head_glow, listOf(media, mcNotif, R.string.title_media_progress_head_glow))
        entry("mcn_thumb_style", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_thumb_style, listOf(media, mcNotif, R.string.title_media_thumb_style))
        entry("mcn_bg_style", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_background_style, listOf(media, mcNotif, R.string.title_notification_media_background_style))
        entry("mcn_bg_theme", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_card_background_theme, listOf(media, mcNotif, R.string.title_media_card_background_theme))
        entry("mcn_ambient_flow", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_ambient_flow_mode, listOf(media, mcNotif, R.string.title_notification_media_ambient_flow_mode))
        entry("mcn_remove_flow_pause", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_remove_ambient_flow_on_pause, listOf(media, mcNotif, R.string.title_media_remove_ambient_flow_on_pause))
        entry("mcn_soft_tone", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_soft_cover_tone, listOf(media, mcNotif, R.string.title_media_soft_cover_tone))
        entry("mcn_color_anim", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_background_color_animation, listOf(media, mcNotif, R.string.title_notification_media_background_color_animation))
        entry("mcn_bg_blur", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_background_blur, listOf(media, mcNotif, R.string.title_notification_media_background_blur))
        entry("mcn_auto_invert", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_background_auto_invert, listOf(media, mcNotif, R.string.title_notification_media_background_auto_invert))
        entry("mcn_layout_style", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_notification_media_layout_style, listOf(media, mcNotif, R.string.title_notification_media_layout_style))
        entry("mcn_align_left", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_action_align_left, listOf(media, mcNotif, R.string.title_media_action_align_left))
        entry("mcn_action_order", SearchPageGroup.MEDIA_CARD_NOTIFICATION, R.string.title_media_action_order, listOf(media, mcNotif, R.string.title_media_action_order))

        // 媒体卡片 / 超级岛
        pageEntry("mc_island_page", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, pathResIds = listOf(media, island))
        entry("mci_cover_style", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_audio_cover_style, listOf(media, island, R.string.title_audio_cover_style))
        entry("mci_hide_source", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_hide_audio_cover_source, listOf(media, island, R.string.title_hide_audio_cover_source))
        entry("mci_disable_flip", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_disable_media_cover_flip, listOf(media, island, R.string.title_disable_media_cover_flip))
        entry("mci_hide_device", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_hide_media_device_switch, listOf(media, island, R.string.title_hide_media_device_switch))
        entry("mci_hide_actions", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_hide_media_custom_actions, listOf(media, island, R.string.title_hide_media_custom_actions))
        entry("mci_progress_style", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_progress_style, listOf(media, island, R.string.title_media_progress_style))
        entry("mci_progress_glow", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_progress_head_glow, listOf(media, island, R.string.title_media_progress_head_glow))
        entry("mci_thumb_style", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_thumb_style, listOf(media, island, R.string.title_media_thumb_style))
        entry("mci_bg_style", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_notification_media_background_style, listOf(media, island, R.string.title_notification_media_background_style))
        entry("mci_bg_theme", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_card_background_theme, listOf(media, island, R.string.title_media_card_background_theme))
        entry("mci_ambient_flow", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_island_media_ambient_flow_mode, listOf(media, island, R.string.title_island_media_ambient_flow_mode))
        entry("mci_remove_flow_pause", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_remove_ambient_flow_on_pause, listOf(media, island, R.string.title_media_remove_ambient_flow_on_pause))
        entry("mci_soft_tone", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_soft_cover_tone, listOf(media, island, R.string.title_media_soft_cover_tone))
        entry("mci_color_anim", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_notification_media_background_color_animation, listOf(media, island, R.string.title_notification_media_background_color_animation))
        entry("mci_bg_blur", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_notification_media_background_blur, listOf(media, island, R.string.title_notification_media_background_blur))
        entry("mci_auto_invert", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_notification_media_background_auto_invert, listOf(media, island, R.string.title_notification_media_background_auto_invert))
        entry("mci_layout_style", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_notification_media_layout_style, listOf(media, island, R.string.title_notification_media_layout_style))
        entry("mci_align_left", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_action_align_left, listOf(media, island, R.string.title_media_action_align_left))
        entry("mci_action_order", SearchPageGroup.MEDIA_CARD_SUPER_ISLAND, R.string.title_media_action_order, listOf(media, island, R.string.title_media_action_order))

        // 媒体卡片 / 控制中心
        val mcCc = R.string.title_control_center
        pageEntry("mc_cc_page", SearchPageGroup.MEDIA_CARD_CONTROL_CENTER, pathResIds = listOf(media, mcCc))
        entry("mcc_cover_flip", SearchPageGroup.MEDIA_CARD_CONTROL_CENTER, R.string.title_media_cover_flip_animation, listOf(media, mcCc, R.string.title_media_cover_flip_animation))
        entry("mcc_progress_glow", SearchPageGroup.MEDIA_CARD_CONTROL_CENTER, R.string.title_media_progress_head_glow, listOf(media, mcCc, R.string.title_media_progress_head_glow))
        entry("mcc_immersive", SearchPageGroup.MEDIA_CARD_CONTROL_CENTER, R.string.title_immersive_cover_layout, listOf(media, mcCc, R.string.title_immersive_cover_layout))
        entry("mcc_custom_actions", SearchPageGroup.MEDIA_CARD_CONTROL_CENTER, R.string.title_show_media_custom_actions, listOf(media, mcCc, R.string.title_show_media_custom_actions))

        // 媒体卡片 / 息屏显示
        val aod = R.string.title_always_on_display
        pageEntry("mc_aod_page", SearchPageGroup.ALWAYS_ON_DISPLAY, pathResIds = listOf(media, aod))
        entry("aod_disable_collapse", SearchPageGroup.ALWAYS_ON_DISPLAY, R.string.title_disable_media_card_collapsing, listOf(media, aod, R.string.title_disable_media_card_collapsing))
        entry("aod_refresh_rate", SearchPageGroup.ALWAYS_ON_DISPLAY, R.string.title_aod_refresh_rate, listOf(media, aod, R.string.title_aod_refresh_rate), extraKeywords = listOf("息屏", "AOD", "刷新", "频率", "进度"))
        entry("aod_layout_style", SearchPageGroup.ALWAYS_ON_DISPLAY, R.string.title_notification_media_layout_style, listOf(media, aod, R.string.tab_layout, R.string.title_notification_media_layout_style))

        // ==================== 特殊功能 ====================
        val special = R.string.title_special_features
        val dyn = R.string.title_dynamic_island_lyrics
        pageEntry("special_features_page", SearchPageGroup.SPECIAL_FEATURES, pathResIds = listOf(special))
        entry("special_remove_focus_whitelist", SearchPageGroup.SPECIAL_FEATURES, R.string.title_remove_focus_whitelist, listOf(special, R.string.title_remove_focus_whitelist))
        entry("app_disable_lyricon_central", SearchPageGroup.SPECIAL_FEATURES, R.string.disable_builtin_lyricon_central_title, listOf(special, R.string.disable_builtin_lyricon_central_title))
        entry("app_geek_mode", SearchPageGroup.SPECIAL_FEATURES, R.string.title_geek_mode, listOf(special, R.string.title_geek_mode))
        pageEntry("dyn_notif_page", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, pathResIds = listOf(special, dyn))
        entry("dyn_enable", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.title_enable, listOf(special, dyn, R.string.title_enable), extraKeywords = listOf("通知型歌词", "开关"))
        entry("dyn_source", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.option_service_lyric_source_online, listOf(special, dyn, R.string.option_service_lyric_source_online))
        entry("dyn_autostart", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.title_autostart, listOf(special, dyn, R.string.title_autostart))
        entry("dyn_battery_opt", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.title_battery_optimization, listOf(special, dyn, R.string.title_battery_optimization))
        entry("dyn_type", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.title_notification_type, listOf(special, dyn, R.string.title_notification_type))
        entry("dyn_left_icon", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_island_left_icon, listOf(special, dyn, R.string.title_notification_settings, R.string.title_island_left_icon))
        entry("dyn_disable_split", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_disable_lyric_split, listOf(special, dyn, R.string.title_notification_settings, R.string.title_disable_lyric_split))
        entry("dyn_highlight_color", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_lyric_highlight_color, listOf(special, dyn, R.string.title_notification_settings, R.string.title_lyric_highlight_color))
        entry("dyn_limit_width", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_limit_width, listOf(special, dyn, R.string.title_notification_settings, R.string.title_limit_width))
        entry("dyn_limit_width_max", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_limit_width_desc, listOf(special, dyn, R.string.title_notification_settings, R.string.title_limit_width, R.string.title_limit_width_desc), extraKeywords = listOf("最大宽度", "宽度", "width"))
        entry("dyn_focus_show", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_focus_show_notification, listOf(special, dyn, R.string.title_notification_settings, R.string.title_focus_show_notification))
        entry("dyn_notif_click", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_notification_click, listOf(special, dyn, R.string.title_notification_settings, R.string.title_notification_click))
        entry("dyn_show_progress", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_progress_bar, listOf(special, dyn, R.string.title_notification_settings, R.string.title_progress_bar))
        entry("dyn_show_album_art", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_show_album_art, listOf(special, dyn, R.string.title_notification_settings, R.string.title_show_album_art))
        entry("dyn_focus_style", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_focus_style, listOf(special, dyn, R.string.title_notification_settings, R.string.title_focus_style))
        entry("dyn_song_info", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_song_info, listOf(special, dyn, R.string.title_notification_settings, R.string.title_song_info))
        entry("dyn_song_info_highlight_color", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS, R.string.title_song_info_highlight_color, listOf(special, dyn, R.string.title_notification_settings, R.string.title_song_info_highlight_color))
        entry("dyn_bypass_limit", SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION, R.string.title_bypass_focus_limit, listOf(special, dyn, R.string.title_bypass_focus_limit))

        // ==================== 应用设置 ====================
        pageEntry("app_settings_page", SearchPageGroup.APP_SETTINGS, pathResIds = listOf(app))
        entry("app_exclude_recents", SearchPageGroup.APP_SETTINGS, R.string.title_exclude_from_recents, listOf(app, R.string.title_exclude_from_recents))
        entry("app_hide_icon", SearchPageGroup.APP_SETTINGS, R.string.title_hide_launcher_icon, listOf(app, R.string.title_hide_launcher_icon))
        entry("app_update_restart_prompt", SearchPageGroup.APP_SETTINGS, R.string.title_update_restart_prompt, listOf(app, R.string.title_update_restart_prompt))
        entry("app_backup", SearchPageGroup.APP_SETTINGS, R.string.title_backup, listOf(app, R.string.title_backup))
        entry("app_restore", SearchPageGroup.APP_SETTINGS, R.string.title_restore, listOf(app, R.string.title_restore))
        entry("app_log_level", SearchPageGroup.APP_SETTINGS, R.string.title_log_level, listOf(app, R.string.title_log_level))
        entry("app_view_logs", SearchPageGroup.APP_SETTINGS, R.string.title_view_logs, listOf(app, R.string.title_view_logs), targetRoute = Route.Log)

        // ==================== 外观与主题 ====================
        val theme = R.string.title_theme_settings
        pageEntry("theme_page", SearchPageGroup.THEME_SETTINGS, pathResIds = listOf(app, theme))
        entry("theme_follow_system", SearchPageGroup.THEME_SETTINGS, R.string.title_theme_follow_system, listOf(app, theme, R.string.title_theme_follow_system))
        entry("theme_monet_enable", SearchPageGroup.THEME_SETTINGS, R.string.title_theme_enable_monet, listOf(app, theme, R.string.title_theme_enable_monet))
        entry("theme_monet", SearchPageGroup.THEME_SETTINGS, R.string.title_monet, listOf(app, theme, R.string.title_monet))
        entry("theme_app_icon", SearchPageGroup.THEME_SETTINGS, R.string.title_app_icon, listOf(app, theme, R.string.title_app_icon))
        entry("theme_language", SearchPageGroup.THEME_SETTINGS, R.string.title_app_language, listOf(app, theme, R.string.title_app_language))
        entry("theme_ui_style", SearchPageGroup.THEME_SETTINGS, R.string.title_ui_style, listOf(app, theme, R.string.title_ui_style))
        entry("theme_floating_nav", SearchPageGroup.THEME_SETTINGS, R.string.title_floating_nav, listOf(app, theme, R.string.title_floating_nav))
        entry("theme_blur", SearchPageGroup.THEME_SETTINGS, R.string.title_enable_blur, listOf(app, theme, R.string.title_enable_blur))
        entry("theme_predictive_back", SearchPageGroup.THEME_SETTINGS, R.string.title_predictive_back, listOf(app, theme, R.string.title_predictive_back))
        entry("theme_hide_poetry", SearchPageGroup.THEME_SETTINGS, R.string.title_hide_home_poetry_card, listOf(app, theme, R.string.title_hide_home_poetry_card))

        // ==================== 关于 ====================
        pageEntry("about_help", SearchPageGroup.ABOUT_HELP, pathResIds = listOf(about, R.string.title_help))
        pageEntry("about_changelog", SearchPageGroup.ABOUT_CHANGELOG, pathResIds = listOf(about, R.string.title_changelog))
        pageEntry("about_contributors", SearchPageGroup.ABOUT_CONTRIBUTORS, pathResIds = listOf(about, R.string.title_contributors))
        pageEntry("about_licenses", SearchPageGroup.ABOUT_LICENSES, pathResIds = listOf(about, R.string.title_licenses))
    }

    fun isItemVisible(
        item: ResolvedSearchSetting,
        geekModeEnabled: Boolean,
        prefs: SharedPreferences? = null,
        isGlassStyle: Boolean = false,
    ): Boolean {
        if (item.requiresGeekMode && !geekModeEnabled) return false
        if (item.onlyWhenGeekModeOff && geekModeEnabled) return false
        if (prefs == null) return true

        val isStatusBar = LyricTypePreference.read(prefs) == RootConstants.LYRIC_TYPE_STATUS_BAR
        if (item.pageGroup == SearchPageGroup.SUPER_ISLAND && isStatusBar) return false
        if (item.pageGroup == SearchPageGroup.STATUS_BAR && !isStatusBar) return false
        val lyricDisplayPrefs = if (isStatusBar) StatusBarLyricPreferences.scoped(prefs) else prefs

        val wordEffect = prefs.getInt(
            RootConstants.KEY_HOOK_WORD_EFFECT,
            RootConstants.DEFAULT_HOOK_WORD_EFFECT,
        )
        val wordMotionEnabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_WORD_MOTION_ENABLED,
            RootConstants.DEFAULT_HOOK_WORD_MOTION_ENABLED,
        )
        val notifProgressStyle = prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
        )
        val islandProgressStyle = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
        )
        val notifBackgroundStyle = prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
        )
        val islandBackgroundStyle = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE,
        )
        val notifAmbientFlowMode = prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
        )
        val islandAmbientFlowMode = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE,
        )

        return when (item.id) {

            "dyn_disable_split" -> {
                val type = prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_TYPE,
                    ServiceConstants.DEFAULT_NOTIFICATION_TYPE,
                )
                val icon = prefs.getInt(
                    ServiceConstants.KEY_ISLAND_LEFT_ICON_FOCUS,
                    ServiceConstants.DEFAULT_ISLAND_LEFT_ICON,
                )
                type == 1 && icon in 0..2
            }

            "dyn_highlight_color", "dyn_focus_show", "dyn_focus_style",
            "dyn_song_info_highlight_color", "dyn_bypass_limit" ->
                prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_TYPE,
                    ServiceConstants.DEFAULT_NOTIFICATION_TYPE,
                ) == 1

            "theme_floating_nav" -> !isGlassStyle

            "island_dynamic_width_basis" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
                    RootConstants.DEFAULT_HOOK_ISLAND_WIDTH_MODE,
                ) == RootConstants.ISLAND_WIDTH_MODE_DYNAMIC

            "island_progress_style" ->
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_PROGRESS_GLOW,
                    false,
                )

            "island_swipe_threshold" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_SWIPE_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_ISLAND_SWIPE_BEHAVIOR,
                ) != RootConstants.ISLAND_SWIPE_BEHAVIOR_DEFAULT

            "lc_tail_timeout_delay" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                ) != RootConstants.TAIL_TIMEOUT_BEHAVIOR_KEEP

            "lc_marquee_speed", "lc_marquee_delay", "lc_infinite_loop",
            "lc_marquee_loop", "lc_stop_at_end" ->
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_MARQUEE_MODE,
                    false,
                )

            "ld_adaptive_bg" -> !isStatusBar

            "mc_switcher_notif_mode", "mc_switcher_notif_max" ->
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED,
                )

            "mc_switcher_island_mode", "mc_switcher_island_max" ->
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED,
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED,
                )

            "vl_latin_by_character" ->
                wordEffect == RootConstants.WORD_EFFECT_HIGHLIGHT && wordMotionEnabled

            "vl_highlight_opacity", "vl_gradient", "vl_motion" ->
                wordEffect == RootConstants.WORD_EFFECT_HIGHLIGHT

            "vl_cjk_lift", "vl_cjk_wave", "vl_latin_lift", "vl_latin_wave" ->
                wordEffect == RootConstants.WORD_EFFECT_HIGHLIGHT && wordMotionEnabled

            "vl_reveal_anim", "vl_anim_speed" ->
                wordEffect == RootConstants.WORD_EFFECT_REVEAL

            "island_left", "island_right" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_LYRIC_MODE,
                    RootConstants.DEFAULT_HOOK_LYRIC_MODE,
                ) != 1

            "ld_primary_custom_color" ->
                LyricColorSettings.read(lyricDisplayPrefs).primary.usesCustomColor

            "ld_secondary_custom_color" ->
                LyricColorSettings.read(lyricDisplayPrefs).secondary.usesCustomColor

            "theme_monet" ->
                prefs.getInt(
                    UIConstants.KEY_THEME_MODE,
                    UIConstants.DEFAULT_THEME_MODE,
                ) >= 3

            "mcc_custom_actions" ->
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_CONTROL_CENTER_MEDIA_SQUARE_COVER,
                    RootConstants.DEFAULT_HOOK_CONTROL_CENTER_MEDIA_SQUARE_COVER,
                )

            "mcn_progress_glow" ->
                notifProgressStyle == RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT

            "mcn_thumb_style" ->
                notifProgressStyle == RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE

            "mcn_bg_theme", "mcn_ambient_flow" ->
                notifBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT

            "mcn_remove_flow_pause" ->
                notifBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT &&
                    notifAmbientFlowMode != RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED

            "mcn_soft_tone" ->
                notifBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER

            "mcn_color_anim" ->
                notifBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT

            "mcn_bg_blur" ->
                notifBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER

            "mcn_auto_invert" ->
                notifBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT

            "mci_progress_glow" ->
                islandProgressStyle == RootConstants.ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_DEFAULT

            "mci_thumb_style" ->
                islandProgressStyle == RootConstants.ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_WAVE

            "mci_bg_theme", "mci_ambient_flow" ->
                islandBackgroundStyle == RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT

            "mci_remove_flow_pause" ->
                islandBackgroundStyle == RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT &&
                    islandAmbientFlowMode != RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DISABLED

            "mci_soft_tone" ->
                islandBackgroundStyle == RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_SOFT_COVER

            "mci_color_anim" ->
                islandBackgroundStyle != RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT

            "mci_bg_blur" ->
                islandBackgroundStyle == RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_BLURRED_COVER

            "mci_auto_invert" ->
                islandBackgroundStyle == RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT

            "sb_music_info_top_line" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                ) == RootConstants.ISLAND_CONTENT_MODE_LYRIC

            "sb_swap_music_info_lyric_style" ->
                prefs.getInt(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                ) == RootConstants.ISLAND_CONTENT_MODE_LYRIC &&
                    prefs.getBoolean(
                        RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                        RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                    )

            "dyn_limit_width_max" ->
                prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH,
                    ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH,
                )

            else -> true
        }
    }

    fun search(
        allItems: List<ResolvedSearchSetting>,
        query: String,
        geekModeEnabled: Boolean,
        prefs: SharedPreferences? = null,
        isGlassStyle: Boolean = false,
    ): List<SearchResultGroup> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lowerQuery = trimmed.lowercase()
        val tokens = lowerQuery.split(' ').filter { it.isNotEmpty() }

        val isStatusBar = prefs != null &&
            LyricTypePreference.read(prefs) == RootConstants.LYRIC_TYPE_STATUS_BAR
        val matched = allItems.filter { item ->
            if (!isItemVisible(item, geekModeEnabled, prefs, isGlassStyle)) return@filter false

            tokens.all { token ->
                item.titleLower.contains(token) ||
                    item.keywordsLower.any { it.contains(token) }
            }
        }.map { item ->
            if (item.pageGroup == SearchPageGroup.LYRIC_DISPLAY) {
                item.copy(
                    targetRoute = if (isStatusBar) {
                        Route.StatusBarLyricDisplay
                    } else {
                        Route.LyricDisplay
                    }
                )
            } else {
                item
            }
        }

        if (matched.isEmpty()) return emptyList()

        return matched
            .groupBy { it.pageGroup }
            .map { (group, groupItems) ->
                val ordered = groupItems.sortedWith(
                    compareByDescending<ResolvedSearchSetting> { it.isPageEntry }
                        .thenByDescending { it.titleLower.startsWith(lowerQuery) }
                        .thenByDescending { it.titleLower.contains(lowerQuery) }
                )
                SearchResultGroup(pageGroup = group, items = ordered)
            }
            .sortedWith(
                compareByDescending<SearchResultGroup> { group ->
                    group.items.any { it.isPageEntry && it.titleLower == lowerQuery }
                }.thenByDescending { group ->
                    group.items.any { it.isPageEntry }
                }.thenByDescending { group ->
                    group.items.any { it.titleLower.contains(lowerQuery) }
                }
            )
    }
}

@Composable
fun rememberResolvedSearchItems(): List<ResolvedSearchSetting> {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        val resources = context.resources
        SettingsSearchIndex.items.map { item ->
            val title = resources.getString(item.titleRes)
            val path = item.pathResIds.joinToString("/") { resources.getString(it) }
            ResolvedSearchSetting(
                id = item.id,
                pageGroup = item.pageGroup,
                title = title,
                path = path,
                targetRoute = item.targetRoute,
                isPageEntry = item.isPageEntry,
                requiresGeekMode = item.requiresGeekMode,
                onlyWhenGeekModeOff = item.onlyWhenGeekModeOff,
                extraKeywords = item.extraKeywords,
                titleLower = title.lowercase(),
                keywordsLower = item.extraKeywords.map { it.lowercase() },
            )
        }
    }
}
