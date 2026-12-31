// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common

object UIConstants {
    const val PREF_NAME = "com.lidesheng.hyperlyric_preferences"

    // ================= APP CORE KEYS =================
    const val KEY_WORK_MODE = "key_work_mode"
    const val KEY_SETUP_COMPLETED = "key_setup_completed"
    const val KEY_THEME_MODE = "key_theme_mode"
    const val KEY_APP_LANGUAGE = "key_app_language"
    const val KEY_UI_STYLE = "key_ui_style"
    const val KEY_MONET_COLOR = "key_monet_color"
    const val KEY_PREDICTIVE_BACK_GESTURE = "key_predictive_back_gesture"
    const val KEY_FLOATING_NAV_BAR = "key_floating_nav_bar"
    const val KEY_EXCLUDE_FROM_RECENTS = "key_exclude_from_recents"
    const val KEY_ENABLE_BLUR = "key_enable_blur"
    const val KEY_HIDE_HOME_POETRY_CARD = "key_hide_home_poetry_card"
    const val KEY_GEEK_MODE = "key_geek_mode"
    const val KEY_APP_ICON = "key_app_icon"
    const val KEY_APP_ICON_MONET = "key_app_icon_monet"
    const val KEY_LOG_LEVEL = "key_log_level"
    const val KEY_LAST_SEEN_VERSION = "key_last_seen_version"
    const val KEY_UPDATE_RESTART_PROMPT = "key_update_restart_prompt"
    const val KEY_SEARCH_HISTORY = "key_search_history"
    const val KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_PRESETS = "key_island_expanded_media_layout_presets"
    const val KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_ACTIVE_PRESET_ID = "key_island_expanded_media_layout_active_preset_id"
    const val KEY_NOTIFICATION_MEDIA_LAYOUT_PRESETS = "key_notification_media_layout_presets"
    const val KEY_NOTIFICATION_MEDIA_LAYOUT_ACTIVE_PRESET_ID = "key_notification_media_layout_active_preset_id"
    const val KEY_AOD_MEDIA_LAYOUT_PRESETS = "key_aod_media_layout_presets"
    const val KEY_AOD_MEDIA_LAYOUT_ACTIVE_PRESET_ID = "key_aod_media_layout_active_preset_id"

    // ================= DEFAULTS =================
    const val DEFAULT_WORK_MODE = 0
    const val DEFAULT_SETUP_COMPLETED = false
    const val DEFAULT_THEME_MODE = 0
    const val DEFAULT_APP_LANGUAGE = 0
    const val UI_STYLE_FOLLOW_SYSTEM = 0
    const val UI_STYLE_OS3 = 1
    const val UI_STYLE_OS4 = 2
    const val DEFAULT_UI_STYLE = UI_STYLE_FOLLOW_SYSTEM
    const val DEFAULT_MONET_COLOR = 0
    const val DEFAULT_PREDICTIVE_BACK_GESTURE = false
    const val DEFAULT_FLOATING_NAV_BAR = false
    const val DEFAULT_EXCLUDE_FROM_RECENTS = false
    const val DEFAULT_ENABLE_BLUR = true
    const val DEFAULT_HIDE_HOME_POETRY_CARD = false
    const val DEFAULT_GEEK_MODE = false
    const val DEFAULT_APP_ICON = 1
    const val DEFAULT_APP_ICON_MONET = false
    const val DEFAULT_LOG_LEVEL = 0 // 0=一般日志(I+W+E), 1=调试日志(D+I+W+E)
    const val DEFAULT_UPDATE_RESTART_PROMPT = true
}
