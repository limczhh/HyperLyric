package com.lidesheng.hyperlyric.common

object RootConstants {
    // ================= HOOK & SUPER ISLAND KEYS =================
    const val KEY_HOOK_ENABLE = "key_hook_enable"
    const val KEY_HOOK_LYRIC_TYPE = "key_hook_lyric_type"
    const val KEY_HOOK_ENABLE_DYNAMIC_ISLAND = "key_hook_enable_dynamic_island"
    const val KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER =
        "key_hook_status_bar_lyric_insertion_order"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED =
        "key_hook_status_bar_lyric_icon_enabled"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE =
        "key_hook_status_bar_lyric_icon_style"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER =
        "key_hook_status_bar_lyric_icon_order"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP =
        "key_hook_status_bar_lyric_icon_size_dp"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP =
        "key_hook_status_bar_lyric_icon_spacing_dp"
    const val KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH =
        "key_hook_status_bar_lyric_portrait_dynamic_max_width"
    const val KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH =
        "key_hook_status_bar_lyric_landscape_dynamic_max_width"
    const val KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP =
        "key_hook_status_bar_lyric_padding_left_dp"
    const val KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP =
        "key_hook_status_bar_lyric_padding_right_dp"
    const val KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR =
        "key_hook_status_bar_lyric_clock_hide_behavior"
    const val KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR =
        "key_hook_status_bar_lyric_notification_icon_hide_behavior"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR =
        "key_hook_status_bar_lyric_island_hide_behavior"
    const val KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE =
        "key_hook_status_bar_lyric_content_mode"
    const val KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND =
        "key_hook_status_bar_lyric_adjust_width_for_super_island"
    const val KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN =
        "key_hook_status_bar_lyric_hide_on_lock_screen"
    const val KEY_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION =
        "key_hook_status_bar_lyric_double_tap_action"
    const val KEY_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION =
        "key_hook_status_bar_lyric_long_press_action"
    const val KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION =
        "key_hook_status_bar_lyric_swipe_left_action"
    const val KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION =
        "key_hook_status_bar_lyric_swipe_right_action"
    const val KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED =
        "key_hook_status_bar_lyric_gesture_enabled"
    const val KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK =
        "key_hook_status_bar_lyric_gesture_haptic_feedback"
    const val KEY_HOOK_LYRIC_MODE = "key_hook_lyric_mode"
    const val KEY_HOOK_LYRIC_SOURCE = "key_hook_lyric_source"
    const val DEFAULT_HOOK_LYRIC_SOURCE = "lyricon"
    const val KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX = "key_hook_lyricon_provider_delay_"


    const val KEY_HOOK_ISLAND_ALBUM_COVER_STYLE = "key_hook_island_album_cover_style"
    const val KEY_HOOK_ISLAND_CONTENT_LEFT = "key_hook_island_content_left"
    const val KEY_HOOK_ISLAND_CONTENT_RIGHT = "key_hook_island_content_right"
    const val KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE =
        "key_hook_island_music_info_first_line"
    const val KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE =
        "key_hook_island_music_info_second_line"
    const val KEY_HOOK_ISLAND_MUSIC_INFO_SEPARATOR =
        "key_hook_island_music_info_separator"
    const val KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS =
        "key_hook_island_music_info_hide_title_alias"
    const val KEY_HOOK_ISLAND_LEFT_PADDING_LEFT = "key_hook_island_left_padding_left"
    const val KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT = "key_hook_island_left_padding_right"
    const val KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT = "key_hook_island_right_padding_left"
    const val KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT = "key_hook_island_right_padding_right"
    const val KEY_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH = "key_hook_island_right_content_max_width"
    const val KEY_HOOK_ISLAND_WIDTH_MODE = "key_hook_island_width_mode"
    const val KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH = "key_hook_island_dynamic_min_width"
    const val KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH = "key_hook_island_dynamic_max_width"
    const val KEY_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS = "key_hook_island_dynamic_width_basis"
    const val KEY_HOOK_ISLAND_DISABLE_WIDTH_LIMIT = "key_hook_island_disable_width_limit"
    const val KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE = "key_hook_island_behavior_after_pause"
    const val KEY_HOOK_ISLAND_LONG_PRESS_BEHAVIOR = "key_hook_island_long_press_behavior"
    const val KEY_HOOK_ISLAND_SWIPE_BEHAVIOR = "key_hook_island_swipe_behavior"
    const val KEY_HOOK_ISLAND_SWIPE_THRESHOLD_DP = "key_hook_island_swipe_threshold_dp"
    const val KEY_HOOK_ISLAND_MODIFICATION_SCOPE = "key_hook_island_modification_scope"
    const val KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE =
        "key_hook_notification_media_ambient_flow_mode"
    const val KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE =
        "key_hook_notification_media_remove_ambient_flow_on_pause"
    const val KEY_HOOK_CONTROL_CENTER_MEDIA_SQUARE_COVER =
        "key_hook_control_center_media_square_cover"
    const val DEFAULT_HOOK_CONTROL_CENTER_MEDIA_SQUARE_COVER = false
    const val KEY_HOOK_CONTROL_CENTER_MEDIA_PROGRESS_HEAD_GLOW =
        "key_hook_control_center_media_progress_head_glow"
    const val DEFAULT_HOOK_CONTROL_CENTER_MEDIA_PROGRESS_HEAD_GLOW = false
    const val KEY_HOOK_CONTROL_CENTER_MEDIA_CUSTOM_ACTIONS =
        "key_hook_control_center_media_custom_actions"
    const val DEFAULT_HOOK_CONTROL_CENTER_MEDIA_CUSTOM_ACTIONS = false
    const val KEY_HOOK_CONTROL_CENTER_MEDIA_COVER_FLIP = "key_hook_control_center_media_cover_flip"
    const val CONTROL_CENTER_MEDIA_COVER_FLIP_DEFAULT = 0
    const val CONTROL_CENTER_MEDIA_COVER_FLIP_DISABLED = 1
    const val CONTROL_CENTER_MEDIA_COVER_FLIP_ENABLED = 2
    const val DEFAULT_HOOK_CONTROL_CENTER_MEDIA_COVER_FLIP = CONTROL_CENTER_MEDIA_COVER_FLIP_DEFAULT
    const val KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED =
        "key_hook_notification_media_card_switcher_enabled"
    const val KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE =
        "key_hook_notification_media_card_switcher_mode"
    const val KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT =
        "key_hook_notification_media_card_switcher_max_count"
    const val KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED =
        "key_hook_island_media_card_switcher_enabled"
    const val KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE =
        "key_hook_island_media_card_switcher_mode"
    const val KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT =
        "key_hook_island_media_card_switcher_max_count"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE =
        "key_hook_island_expanded_media_ambient_flow_mode"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE =
        "key_hook_island_expanded_media_remove_ambient_flow_on_pause"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE =
        "key_hook_island_expanded_media_layout_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME =
        "key_hook_notification_media_card_theme"
    const val KEY_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING =
        "key_hook_aod_disable_media_card_collapsing"
    const val KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE =
        "key_hook_notification_media_layout_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE =
        "key_hook_notification_media_cover_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE =
        "key_hook_notification_media_hide_cover_source"
    const val KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW =
        "key_hook_notification_media_hide_cover_shadow"
    const val KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH =
        "key_hook_notification_media_hide_device_switch"
    const val KEY_HOOK_NOTIFICATION_MEDIA_HIDE_TIME =
        "key_hook_notification_media_hide_time"
    const val KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS =
        "key_hook_notification_media_hide_custom_actions"
    const val KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP =
        "key_hook_notification_media_disable_cover_flip"
    const val KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE =
        "key_hook_notification_media_progress_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW =
        "key_hook_notification_media_progress_head_glow"
    const val KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE =
        "key_hook_notification_media_thumb_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT =
        "key_hook_notification_media_action_align_left"
    const val KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER =
        "key_hook_notification_media_action_order"
    const val KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE =
        "key_hook_notification_media_background_style"
    const val KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR =
        "key_hook_notification_media_background_blur"
    const val KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION =
        "key_hook_notification_media_background_color_animation"
    const val KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT =
        "key_hook_notification_media_background_auto_invert"
    const val KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE =
        "key_hook_notification_media_soft_cover_tone"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME =
        "key_hook_island_expanded_media_card_theme"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE =
        "key_hook_island_expanded_media_cover_style"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE =
        "key_hook_island_expanded_media_hide_cover_source"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH =
        "key_hook_island_expanded_media_hide_device_switch"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_TIME =
        "key_hook_island_expanded_media_hide_time"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS =
        "key_hook_island_expanded_media_hide_custom_actions"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP =
        "key_hook_island_expanded_media_disable_cover_flip"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE =
        "key_hook_island_expanded_media_progress_style"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW =
        "key_hook_island_expanded_media_progress_head_glow"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE =
        "key_hook_island_expanded_media_thumb_style"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT =
        "key_hook_island_expanded_media_action_align_left"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER =
        "key_hook_island_expanded_media_action_order"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE =
        "key_hook_island_expanded_media_background_style"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR =
        "key_hook_island_expanded_media_background_blur"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION =
        "key_hook_island_expanded_media_background_color_animation"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT =
        "key_hook_island_expanded_media_background_auto_invert"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE =
        "key_hook_island_expanded_media_soft_cover_tone"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_SIZE =
        "key_hook_island_expanded_media_ios_cover_size"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_TOP =
        "key_hook_island_expanded_media_ios_cover_top"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_START =
        "key_hook_island_expanded_media_ios_cover_start"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_TITLE_TOP =
        "key_hook_island_expanded_media_ios_title_top"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_INFO_START_GAP =
        "key_hook_island_expanded_media_ios_info_start_gap"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ARTIST_GAP =
        "key_hook_island_expanded_media_ios_artist_gap"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_SIZE =
        "key_hook_island_expanded_media_ios_music_wave_size"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_TOP =
        "key_hook_island_expanded_media_ios_music_wave_top"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_END =
        "key_hook_island_expanded_media_ios_music_wave_end"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_TOP_GAP =
        "key_hook_island_expanded_media_ios_progress_top_gap"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_HEIGHT =
        "key_hook_island_expanded_media_ios_progress_height"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_TIME_GAP =
        "key_hook_island_expanded_media_ios_progress_time_gap"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_TIME_OUTER_MARGIN =
        "key_hook_island_expanded_media_ios_time_outer_margin"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_WIDTH =
        "key_hook_island_expanded_media_ios_action_width"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_HEIGHT =
        "key_hook_island_expanded_media_ios_action_height"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_BOTTOM =
        "key_hook_island_expanded_media_ios_action_bottom"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_OUTER_MARGIN =
        "key_hook_island_expanded_media_ios_action_outer_margin"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_SCALE_PERCENT =
        "key_hook_island_expanded_media_ios_action_scale_percent"
    const val KEY_HOOK_ISLAND_EXPANDED_MEDIA_IOS_DEVICE_SWITCH_SCALE_PERCENT =
        "key_hook_island_expanded_media_ios_device_switch_scale_percent"

    const val KEY_HOOK_REMOVE_FOCUS_WHITELIST = "key_hook_remove_focus_whitelist"
    const val KEY_HOOK_REMOVE_ISLAND_WHITELIST = "key_hook_remove_island_whitelist"

    // ================= STYLE & TYPOGRAPHY KEYS =================
    const val KEY_HOOK_TEXT_SIZE = "key_hook_text_size"
    const val KEY_HOOK_TEXT_SIZE_RATIO = "key_hook_text_size_ratio"
    const val KEY_HOOK_MULTI_LINE_SCALE = "key_hook_multi_line_scale"
    const val KEY_HOOK_FONT_WEIGHT = "key_hook_font_weight"
    const val KEY_HOOK_FONT_ITALIC = "key_hook_font_italic"
    const val KEY_HOOK_FADING_EDGE_LENGTH = "key_hook_fading_edge_length"
    const val KEY_HOOK_GRADIENT_PROGRESS = "key_hook_gradient_progress"
    const val KEY_HOOK_WORD_EFFECT = "key_hook_word_effect"
    const val KEY_HOOK_WORD_REVEAL_ANIMATION = "key_hook_word_reveal_animation"
    const val KEY_HOOK_WORD_REVEAL_SPEED_RATE = "key_hook_word_reveal_speed_rate"
    const val KEY_HOOK_LYRIC_ALIGNMENT = "key_hook_lyric_alignment"
    const val KEY_HOOK_MUSIC_INFO_ALIGNMENT = "key_hook_music_info_alignment"
    const val KEY_HOOK_PLACEHOLDER_FORMAT = "key_hook_placeholder_format"
    const val KEY_HOOK_LYRIC_PREVIEW = "key_hook_lyric_preview"
    const val KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN =
        "key_hook_lyric_long_interlude_countdown"
    const val KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL =
        "key_hook_disable_builtin_lyricon_central"
    const val KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR = "key_hook_no_lyrics_lyric_behavior"
    const val KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR = "key_hook_tail_timeout_behavior"
    const val KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS = "key_hook_tail_timeout_delay_seconds"
    const val KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS = "key_hook_placeholder_min_duration_seconds"
    const val KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS = "key_hook_long_interlude_min_gap_seconds"
    const val KEY_HOOK_ISLAND_MUSIC_WAVE_STYLE = "key_hook_island_music_wave_style"

    // ================= ANIMATION & MARQUEE KEYS =================
    const val KEY_HOOK_ANIM_ENABLE = "key_hook_anim_enable"
    const val KEY_HOOK_ANIM_ID = "key_hook_anim_id"
    const val ANIM_USER_ID_PREFIX = "user:"
    fun isUserAnimId(id: String?): Boolean = id?.startsWith(ANIM_USER_ID_PREFIX) == true
    const val KEY_HOOK_ANIM_SPEED_RATE = "key_hook_anim_speed_rate"
    /** 极客：是否使用自定义动画草稿（[KEY_HOOK_ANIM_CUSTOM_DRAFT]）。 */
    const val KEY_HOOK_ANIM_CUSTOM_ENABLED = "key_hook_anim_custom_enabled"
    /** 极客：已应用的自定义动画草稿（JSON）。 */
    const val KEY_HOOK_ANIM_CUSTOM_DRAFT = "key_hook_anim_custom_draft"
    /** 极客：用户保存的自定义动画列表（JSON 数组，最多 10 个）。 */
    const val KEY_HOOK_ANIM_USER_LIST = "key_hook_anim_user_list"
    const val KEY_HOOK_MARQUEE_MODE = "key_hook_marquee_mode"
    const val KEY_HOOK_MARQUEE_SPEED = "key_hook_marquee_speed"
    const val KEY_HOOK_MARQUEE_DELAY = "key_hook_marquee_delay"
    const val KEY_HOOK_MARQUEE_LOOP_DELAY = "key_hook_marquee_loop_delay"
    const val KEY_HOOK_MARQUEE_INFINITE = "key_hook_marquee_infinite"
    const val KEY_HOOK_MARQUEE_STOP_END = "key_hook_marquee_stop_end"
    const val KEY_HOOK_MARQUEE_METADATA_SPEED = "key_hook_marquee_metadata_speed"
    const val KEY_HOOK_MARQUEE_METADATA_MODE = "key_hook_marquee_metadata_mode"
    const val KEY_HOOK_MARQUEE_METADATA_DELAY = "key_hook_marquee_metadata_delay"
    const val KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY = "key_hook_marquee_metadata_loop_delay"
    const val KEY_HOOK_MARQUEE_METADATA_INFINITE = "key_hook_marquee_metadata_infinite"

    // ================= SYLLABLE KEYS =================
    const val KEY_HOOK_SYLLABLE_RELATIVE = "key_hook_syllable_relative"
    const val KEY_HOOK_SYLLABLE_HIGHLIGHT = "key_hook_syllable_highlight"
    const val KEY_HOOK_SYLLABLE_LINE_DISPLAY = "key_hook_syllable_line_display"

    // ================= LYRIC CONTENT KEYS =================
    const val KEY_HOOK_ONLY_SECONDARY = "key_hook_only_secondary"
    const val KEY_HOOK_SWAP_SECONDARY = "key_hook_swap_secondary"
    const val KEY_HOOK_LYRIC_SHOW_TRANSLATION = "key_hook_lyric_show_translation"
    const val KEY_HOOK_LYRIC_SHOW_ROMA = "key_hook_lyric_show_roma"
    const val KEY_HOOK_LYRIC_SHOW_NEXT_LINE = "key_hook_lyric_show_next_line"
    const val KEY_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL = "key_hook_lyric_show_background_vocal"
    const val KEY_HOOK_LYRIC_SHOW_OVERLAPPING_LINE = "key_hook_lyric_show_overlapping_line"
    const val KEY_HOOK_LYRIC_SHOW_AUTO_WRAP = "key_hook_lyric_show_auto_wrap"
    const val KEY_HOOK_LYRIC_SECONDARY_ORDER = "key_hook_lyric_secondary_order"
    const val KEY_HOOK_LYRIC_AUTO_DUET = "key_hook_lyric_auto_duet"

    // ================= LYRIC ENHANCEMENT KEYS =================
    const val KEY_HOOK_AI_TRANS_ENABLE = "key_hook_ai_trans_enable"
    const val KEY_HOOK_AI_TRANS_SKIP_LANGUAGES = "key_hook_ai_trans_skip_languages"
    const val KEY_HOOK_AI_TRANS_SKIP_LANGUAGES_ENABLED =
        "key_hook_ai_trans_skip_languages_enabled"
    const val KEY_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION =
        "key_hook_ai_trans_skip_existing_translation"
    const val KEY_HOOK_AI_TRANS_FORCE_OVERRIDE = "key_hook_ai_trans_force_override"
    const val KEY_HOOK_AI_TRANS_PROVIDER = "key_hook_ai_trans_provider"
    const val KEY_HOOK_AI_TRANS_API_KEY = "key_hook_ai_trans_api_key"
    const val KEY_HOOK_AI_TRANS_MODEL = "key_hook_ai_trans_model"
    const val KEY_HOOK_AI_TRANS_BASE_URL = "key_hook_ai_trans_base_url"
    const val KEY_HOOK_AI_TRANS_TARGET_LANG = "key_hook_ai_trans_target_lang"
    const val KEY_HOOK_AI_TRANS_PROMPT = "key_hook_ai_trans_prompt"
    const val KEY_HOOK_AI_TRANS_TEMPERATURE = "key_hook_ai_trans_temperature"
    const val KEY_HOOK_AI_TRANS_TOP_P = "key_hook_ai_trans_top_p"
    const val KEY_HOOK_AI_TRANS_MAX_TOKENS = "key_hook_ai_trans_max_tokens"
    const val KEY_HOOK_AMLL_TTML_ENABLE = "key_hook_amll_ttml_enable"
    const val KEY_HOOK_AMLL_TTML_PLATFORM_PROBE = "key_hook_amll_ttml_platform_probe"
    const val KEY_HOOK_AMLL_TTML_API_BASE_URL = "key_hook_amll_ttml_api_base_url"
    const val KEY_HOOK_AMLL_TTML_DUET_PERFORMANCE = "key_hook_amll_ttml_duet_performance"
    const val KEY_HOOK_AMLL_TTML_SHOW_AUTHOR = "key_hook_amll_ttml_show_author"
    const val KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES = "key_hook_amll_ttml_cache_max_entries"
    const val KEY_HOOK_AI_TRANS_CACHE_MAX_ENTRIES = "key_hook_ai_trans_cache_max_entries"

    // ================= COLOR KEYS =================
    const val KEY_HOOK_TEXT_COLOR_STYLE = "key_hook_text_color_style"
    const val KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE = "key_hook_island_adaptive_bg_tone"
    const val KEY_HOOK_GEEK_SETTINGS_ACTIVE = "key_hook_geek_settings_active"
    const val KEY_HOOK_PRIMARY_TEXT_OPACITY = "key_hook_primary_text_opacity"
    const val KEY_HOOK_SECONDARY_TEXT_OPACITY = "key_hook_secondary_text_opacity"
    const val KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG = "key_hook_primary_text_opacity_dark_bg"
    const val KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG = "key_hook_primary_text_opacity_light_bg"
    const val KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG = "key_hook_secondary_text_opacity_dark_bg"
    const val KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG = "key_hook_secondary_text_opacity_light_bg"
    const val KEY_HOOK_PRIMARY_TEXT_COLOR = "key_hook_primary_text_color"
    const val KEY_HOOK_SECONDARY_TEXT_COLOR = "key_hook_secondary_text_color"
    const val KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG = "key_hook_primary_text_color_dark_bg"
    const val KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG = "key_hook_primary_text_color_light_bg"
    const val KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG = "key_hook_secondary_text_color_dark_bg"
    const val KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG = "key_hook_secondary_text_color_light_bg"
    const val KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE = "key_hook_primary_text_color_style"
    const val KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE = "key_hook_secondary_text_color_style"
    const val KEY_HOOK_ISLAND_GLOW_COLOR_MODE = "key_hook_island_glow_color_mode"
    const val KEY_HOOK_ISLAND_PROGRESS_GLOW = "key_hook_island_progress_glow"
    const val KEY_HOOK_ISLAND_PROGRESS_STYLE = "key_hook_island_progress_style"

    // ================= FONT KEYS =================
    const val KEY_HOOK_CUSTOM_FONT_PATH = "key_hook_custom_font_path"
    const val KEY_HOOK_NARROW_LATIN_FONT = "key_hook_narrow_latin_font"

    // ================= WORD MOTION KEYS =================
    const val KEY_HOOK_WORD_MOTION_ENABLED = "key_hook_word_motion_enabled"
    const val KEY_HOOK_WORD_MOTION_CJK_LIFT = "key_hook_word_motion_cjk_lift"
    const val KEY_HOOK_WORD_MOTION_CJK_WAVE = "key_hook_word_motion_cjk_wave"
    const val KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER =
        "key_hook_word_motion_latin_by_character"
    const val KEY_HOOK_WORD_MOTION_LATIN_LIFT = "key_hook_word_motion_latin_lift"
    const val KEY_HOOK_WORD_MOTION_LATIN_WAVE = "key_hook_word_motion_latin_wave"

    // ================= WORD HIGHLIGHT KEYS =================
    const val KEY_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY =
        "key_hook_word_highlight_unsung_opacity"
    const val KEY_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY =
        "key_hook_word_highlight_sung_opacity"

    // ================= DEFAULTS =================
    const val MIN_HOOK_WORD_MOTION_LIFT = 0f
    const val MAX_HOOK_WORD_MOTION_LIFT = 0.20f
    const val MIN_HOOK_WORD_MOTION_WAVE = 0f
    const val MAX_HOOK_WORD_MOTION_WAVE = 2f
    const val DEFAULT_HOOK_LYRIC_MODE = 0
    const val DEFAULT_HOOK_LYRICON_PROVIDER_DELAY = 0
    const val MIN_HOOK_LYRICON_PROVIDER_DELAY = -5000
    const val MAX_HOOK_LYRICON_PROVIDER_DELAY = 5000

    const val DEFAULT_HOOK_ENABLE = false
    const val LYRIC_TYPE_SUPER_ISLAND = 0
    const val LYRIC_TYPE_STATUS_BAR = 1
    const val DEFAULT_HOOK_LYRIC_TYPE = LYRIC_TYPE_SUPER_ISLAND
    const val DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND = false
    const val STATUS_BAR_LYRIC_INSERTION_BEFORE_CLOCK = 0
    const val STATUS_BAR_LYRIC_INSERTION_AFTER_CLOCK = 1
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER =
        STATUS_BAR_LYRIC_INSERTION_AFTER_CLOCK
    const val STATUS_BAR_LYRIC_ICON_MUSIC_COVER = 1
    const val STATUS_BAR_LYRIC_ICON_CIRCLE_COVER = 2
    const val STATUS_BAR_LYRIC_ICON_ROTATING_COVER = 3
    const val STATUS_BAR_LYRIC_ICON_APP = 4
    const val STATUS_BAR_LYRIC_ICON_MONOCHROME = 5
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED = false
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_STYLE = STATUS_BAR_LYRIC_ICON_MUSIC_COVER
    const val STATUS_BAR_LYRIC_ICON_BEFORE_LYRIC = 0
    const val STATUS_BAR_LYRIC_ICON_AFTER_LYRIC = 1
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ORDER = STATUS_BAR_LYRIC_ICON_BEFORE_LYRIC
    const val STATUS_BAR_LYRIC_ICON_MIN_SIZE_DP = 10
    const val STATUS_BAR_LYRIC_ICON_MAX_SIZE_DP = 24
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP = 16
    const val STATUS_BAR_LYRIC_ICON_MIN_SPACING_DP = 0
    const val STATUS_BAR_LYRIC_ICON_MAX_SPACING_DP = 16
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP = 3
    const val STATUS_BAR_LYRIC_PORTRAIT_MAX_WIDTH_DP = 200
    const val STATUS_BAR_LYRIC_LANDSCAPE_MAX_WIDTH_DP = 400
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH = 150
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH = 200
    const val DEFAULT_STATUS_BAR_LYRIC_TEXT_SIZE_SP = 13
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP = 0f
    const val MIN_HOOK_STATUS_BAR_LYRIC_PADDING_DP = -32f
    const val MAX_HOOK_STATUS_BAR_LYRIC_PADDING_DP = 32f
    const val STATUS_BAR_LYRIC_CLOCK_HIDE_NONE = 0
    const val STATUS_BAR_LYRIC_CLOCK_HIDE_WHILE_PLAYING = 1
    const val STATUS_BAR_LYRIC_CLOCK_HIDE_WHEN_ISLAND_PRESENT = 2
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR =
        STATUS_BAR_LYRIC_CLOCK_HIDE_WHILE_PLAYING
    const val STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_NONE = 0
    const val STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_WHILE_PLAYING = 1
    const val STATUS_BAR_LYRIC_NOTIFICATION_ICON_MOVE_RIGHT_WHILE_PLAYING = 2
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR =
        STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_WHILE_PLAYING
    const val STATUS_BAR_LYRIC_ISLAND_HIDE_NONE = 0
    const val STATUS_BAR_LYRIC_ISLAND_HIDE_WHILE_PLAYING = 1
    const val STATUS_BAR_LYRIC_ISLAND_HIDE_ALWAYS = 2
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR =
        STATUS_BAR_LYRIC_ISLAND_HIDE_NONE
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND = true
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN = true
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_NONE = 0
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_PLAYBACK = 1
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_CLOCK = 2
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP = 3
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_HIDE_LYRIC = 4
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP_FREEFORM = 5
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_CONTENT_MODE = 6
    const val STATUS_BAR_LYRIC_GESTURE_ACTION_HIDE_LYRIC = 7
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION =
        STATUS_BAR_LYRIC_GESTURE_ACTION_NONE
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION =
        STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_PLAYBACK
    const val STATUS_BAR_LYRIC_GESTURE_SWIPE_NONE = 0
    const val STATUS_BAR_LYRIC_GESTURE_SWIPE_PREVIOUS = 1
    const val STATUS_BAR_LYRIC_GESTURE_SWIPE_NEXT = 2
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION =
        STATUS_BAR_LYRIC_GESTURE_SWIPE_NEXT
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION =
        STATUS_BAR_LYRIC_GESTURE_SWIPE_PREVIOUS
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED = true
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK = true
    const val STATUS_BAR_LYRIC_GESTURE_SWIPE_THRESHOLD_DP = 50
    const val ISLAND_ALBUM_COVER_STYLE_DEFAULT = 0
    const val ISLAND_ALBUM_COVER_STYLE_CIRCLE = 1
    const val ISLAND_ALBUM_COVER_STYLE_APP_ICON = 2
    const val ISLAND_ALBUM_COVER_STYLE_ROTATING_CIRCLE = 3
    const val ISLAND_ALBUM_COVER_STYLE_HIDDEN = 4
    const val ISLAND_ALBUM_COVER_STYLE_MONOCHROME = 5
    const val DEFAULT_HOOK_ISLAND_ALBUM_COVER_STYLE = ISLAND_ALBUM_COVER_STYLE_DEFAULT
    const val DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST = false
    const val DEFAULT_HOOK_REMOVE_ISLAND_WHITELIST = false
    const val ISLAND_CONTENT_MODE_NONE = 0
    const val ISLAND_CONTENT_MODE_LYRIC = 7
    const val ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO = 8
    const val DEFAULT_HOOK_ISLAND_CONTENT_LEFT = ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
    const val DEFAULT_HOOK_ISLAND_CONTENT_RIGHT = ISLAND_CONTENT_MODE_LYRIC
    const val DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE = ISLAND_CONTENT_MODE_LYRIC
    const val DEFAULT_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE = "title"
    const val DEFAULT_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE = "artist"
    const val DEFAULT_HOOK_ISLAND_MUSIC_INFO_SEPARATOR = "hyphen"
    const val DEFAULT_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS = false
    const val DEFAULT_HOOK_ISLAND_LEFT_PADDING_LEFT = 2
    const val DEFAULT_HOOK_ISLAND_LEFT_PADDING_RIGHT = 0
    const val DEFAULT_HOOK_ISLAND_RIGHT_PADDING_LEFT = 0
    const val DEFAULT_HOOK_ISLAND_RIGHT_PADDING_RIGHT = 0
    const val DEFAULT_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH = 72
    const val ISLAND_WIDTH_MODE_FIXED = 0
    const val ISLAND_WIDTH_MODE_DYNAMIC = 1
    const val DEFAULT_HOOK_ISLAND_WIDTH_MODE = ISLAND_WIDTH_MODE_FIXED
    const val DEFAULT_HOOK_ISLAND_DYNAMIC_MIN_WIDTH = 22
    const val DEFAULT_HOOK_ISLAND_DYNAMIC_MAX_WIDTH = DEFAULT_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH
    const val ISLAND_DYNAMIC_WIDTH_BASIS_ALL = 0
    const val ISLAND_DYNAMIC_WIDTH_BASIS_LYRIC_ONLY = 1
    const val DEFAULT_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS = ISLAND_DYNAMIC_WIDTH_BASIS_ALL
    const val DEFAULT_HOOK_ISLAND_DISABLE_WIDTH_LIMIT = false
    const val DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE = 0
    const val ISLAND_LONG_PRESS_BEHAVIOR_LYRIC_SHARE = 0
    const val ISLAND_LONG_PRESS_BEHAVIOR_TOGGLE_PLAYBACK = 1
    const val ISLAND_LONG_PRESS_BEHAVIOR_DEFAULT = 2
    const val DEFAULT_HOOK_ISLAND_LONG_PRESS_BEHAVIOR =
        ISLAND_LONG_PRESS_BEHAVIOR_DEFAULT
    const val ISLAND_SWIPE_BEHAVIOR_DEFAULT = 0
    const val ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH = 1
    const val ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH_REVERSED = 2
    const val DEFAULT_HOOK_ISLAND_SWIPE_BEHAVIOR = ISLAND_SWIPE_BEHAVIOR_DEFAULT
    const val MIN_HOOK_ISLAND_SWIPE_THRESHOLD_DP = 50
    const val MAX_HOOK_ISLAND_SWIPE_THRESHOLD_DP = 150
    const val STEP_HOOK_ISLAND_SWIPE_THRESHOLD_DP = 5
    const val DEFAULT_HOOK_ISLAND_SWIPE_THRESHOLD_DP = 50
    const val ISLAND_MODIFICATION_SCOPE_ALL_MEDIA = 0
    const val ISLAND_MODIFICATION_SCOPE_INJECTED_LYRIC = 1
    const val DEFAULT_HOOK_ISLAND_MODIFICATION_SCOPE = ISLAND_MODIFICATION_SCOPE_ALL_MEDIA
    const val NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED = 0
    const val NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DYNAMIC = 1
    const val NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR = 2
    const val NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL = 3
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE =
        NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED = false
    const val NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_SINGLE = 0
    const val NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_MULTI = 1
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE =
        NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_MULTI
    const val MIN_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT = 2
    const val MAX_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT = 6
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT = 3
    const val DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED = false
    const val ISLAND_MEDIA_CARD_SWITCHER_MODE_SINGLE =
        NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_SINGLE
    const val ISLAND_MEDIA_CARD_SWITCHER_MODE_MULTI =
        NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_MULTI
    const val DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE =
        ISLAND_MEDIA_CARD_SWITCHER_MODE_MULTI
    const val MIN_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT =
        MIN_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
    const val MAX_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT =
        MAX_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
    const val DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT =
        DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
    const val ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DISABLED = 1
    const val ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR = 2
    const val ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL = 3
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE =
        ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE = false
    const val MEDIA_CARD_THEME_FOLLOW_SYSTEM = 0
    const val MEDIA_CARD_THEME_ALWAYS_LIGHT = 1
    const val MEDIA_CARD_THEME_ALWAYS_DARK = 2
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_THEME = MEDIA_CARD_THEME_FOLLOW_SYSTEM
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME = MEDIA_CARD_THEME_ALWAYS_DARK
    const val DEFAULT_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING = false
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM = 0
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS = 1
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS = 2
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI = 3
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI = 4
    const val NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL = 5
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE =
        NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM = 0
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_IOS = 1
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_COLOROS = 2
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_ONEUI = 3
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_MIUI = 4
    const val ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_PIXEL = 5
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE =
        ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM
    const val NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT = 0
    const val NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE = 1
    const val NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE = 2
    const val NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN = 3
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_COVER_STYLE =
        NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_TIME = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP = false
    const val NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT = 0
    const val NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE = 1
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE = NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW = false
    const val NOTIFICATION_MEDIA_THUMB_STYLE_DEFAULT = 0
    const val NOTIFICATION_MEDIA_THUMB_STYLE_VERTICAL = 1
    const val NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN = 2
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE = NOTIFICATION_MEDIA_THUMB_STYLE_DEFAULT
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT = false
    const val NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT = 0
    const val NOTIFICATION_MEDIA_ACTION_ORDER_CUSTOM_RIGHT = 1
    const val NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT = 2
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER = NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT
    const val MEDIA_SOFT_COVER_TONE_LIGHT = 0
    const val MEDIA_SOFT_COVER_TONE_DARK = 1
    const val MEDIA_SOFT_COVER_TONE_FOLLOW_SYSTEM = 2

    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT = 0
    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_COVER_ART = 1
    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER = 2
    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_RADIAL_GRADIENT = 3
    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT = 4
    const val NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER = 5
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE =
        NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR = 10
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT = false
    const val DEFAULT_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE = MEDIA_SOFT_COVER_TONE_DARK
    const val ISLAND_EXPANDED_MEDIA_COVER_STYLE_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_COVER_STYLE_CIRCLE = 1
    const val ISLAND_EXPANDED_MEDIA_COVER_STYLE_ROTATING_CIRCLE = 2
    const val ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN = 3
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE =
        ISLAND_EXPANDED_MEDIA_COVER_STYLE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_TIME = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP = false
    const val ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_WAVE = 1
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE = ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW = true
    const val ISLAND_EXPANDED_MEDIA_THUMB_STYLE_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_THUMB_STYLE_VERTICAL = 1
    const val ISLAND_EXPANDED_MEDIA_THUMB_STYLE_HIDDEN = 2
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE = ISLAND_EXPANDED_MEDIA_THUMB_STYLE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT = false
    const val ISLAND_EXPANDED_MEDIA_ACTION_ORDER_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_ACTION_ORDER_CUSTOM_RIGHT = 1
    const val ISLAND_EXPANDED_MEDIA_ACTION_ORDER_PLAY_LEFT = 2
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER = ISLAND_EXPANDED_MEDIA_ACTION_ORDER_DEFAULT
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT = 0
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_COVER_ART = 1
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_BLURRED_COVER = 2
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_RADIAL_GRADIENT = 3
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT = 4
    const val ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_SOFT_COVER = 5
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE =
        ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR = 10
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT = false
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE = MEDIA_SOFT_COVER_TONE_DARK
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_SIZE = 50f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_TOP = 15f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_COVER_START = 15f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_TITLE_TOP = 19f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_INFO_START_GAP = 12f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ARTIST_GAP = 3f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_SIZE = 24f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_TOP = 24f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_MUSIC_WAVE_END = 24f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_TOP_GAP = 5f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_HEIGHT = 38f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_PROGRESS_TIME_GAP = 0f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_TIME_OUTER_MARGIN = 12f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_WIDTH = 60f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_HEIGHT = 50f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_BOTTOM = 12f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_OUTER_MARGIN = 6f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_ACTION_SCALE_PERCENT = 100f
    const val DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_IOS_DEVICE_SWITCH_SCALE_PERCENT = 90f


    const val DEFAULT_HOOK_TEXT_SIZE = 12
    const val DEFAULT_HOOK_TEXT_SIZE_RATIO = 0.7f
    const val DEFAULT_HOOK_MULTI_LINE_SCALE = 1.0f
    const val MIN_HOOK_MULTI_LINE_SCALE = 0.30f
    const val MAX_HOOK_MULTI_LINE_SCALE = 1.20f
    const val DEFAULT_HOOK_FONT_WEIGHT = 600
    const val DEFAULT_HOOK_FONT_ITALIC = false
    const val DEFAULT_HOOK_NARROW_LATIN_FONT = false
    const val DEFAULT_HOOK_FADING_EDGE_LENGTH = 15
    const val DEFAULT_HOOK_GRADIENT_PROGRESS = true
    const val WORD_EFFECT_HIGHLIGHT = 0
    const val WORD_EFFECT_REVEAL = 1
    const val DEFAULT_HOOK_WORD_EFFECT = WORD_EFFECT_HIGHLIGHT
    const val DEFAULT_HOOK_WORD_REVEAL_ANIMATION = 0
    const val CONTENT_ALIGNMENT_LEFT = 0
    const val CONTENT_ALIGNMENT_CENTER = 1
    const val CONTENT_ALIGNMENT_RIGHT = 2
    const val DEFAULT_HOOK_LYRIC_ALIGNMENT = CONTENT_ALIGNMENT_LEFT
    const val DEFAULT_HOOK_MUSIC_INFO_ALIGNMENT = CONTENT_ALIGNMENT_LEFT

    fun normalizeHookContentAlignment(value: Int): Int {
        return value.takeIf {
            it in CONTENT_ALIGNMENT_LEFT..CONTENT_ALIGNMENT_RIGHT
        } ?: CONTENT_ALIGNMENT_LEFT
    }

    const val PLACEHOLDER_FORMAT_NONE = 0
    const val PLACEHOLDER_FORMAT_TITLE_ARTIST = 1
    const val PLACEHOLDER_FORMAT_TITLE = 2
    const val PLACEHOLDER_FORMAT_COUNTDOWN = 3
    const val PLACEHOLDER_FORMAT_COUNTDOWN_AMLL = 4
    const val DEFAULT_HOOK_PLACEHOLDER_FORMAT = PLACEHOLDER_FORMAT_COUNTDOWN
    const val DEFAULT_HOOK_LYRIC_PREVIEW = false
    const val DEFAULT_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN = true
    const val DEFAULT_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL = false

    const val NO_LYRICS_LYRIC_BEHAVIOR_KEEP = 0
    const val NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO = 1
    const val NO_LYRICS_LYRIC_BEHAVIOR_RESTORE_DEFAULT = 2
    const val DEFAULT_HOOK_NO_LYRICS_LYRIC_BEHAVIOR = NO_LYRICS_LYRIC_BEHAVIOR_KEEP

    fun normalizeNoLyricsLyricBehavior(value: Int): Int {
        return value.takeIf {
            it in NO_LYRICS_LYRIC_BEHAVIOR_KEEP..NO_LYRICS_LYRIC_BEHAVIOR_RESTORE_DEFAULT
        } ?: DEFAULT_HOOK_NO_LYRICS_LYRIC_BEHAVIOR
    }

    /**
     * 尾奏超时行为：最后一句歌词越过后仍没有新内容时接管展示。
     * 与"无歌词/纯音乐歌词行为"共用取值语义，但没有"替换为空"。
     */
    const val TAIL_TIMEOUT_BEHAVIOR_KEEP = 0
    const val TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO = 1
    const val TAIL_TIMEOUT_BEHAVIOR_RESTORE_DEFAULT = 2
    const val DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR = TAIL_TIMEOUT_BEHAVIOR_KEEP

    fun normalizeTailTimeoutBehavior(value: Int): Int {
        return value.takeIf {
            it in TAIL_TIMEOUT_BEHAVIOR_KEEP..TAIL_TIMEOUT_BEHAVIOR_RESTORE_DEFAULT
        } ?: DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR
    }

    /**
     * 尾奏超时时长（秒），记为 n：拥有结束时间的歌词在最后一句结束后 n 秒触发，
     * 只有开始时间的歌词在最后一句开始后 n + [TAIL_TIMEOUT_BEGIN_ONLY_EXTRA_SECONDS] 秒触发。
     */
    const val DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS = 3
    const val MIN_HOOK_TAIL_TIMEOUT_DELAY_SECONDS = 0
    const val MAX_HOOK_TAIL_TIMEOUT_DELAY_SECONDS = 30

    /** 只有开始时间的歌词，超时点相对"有结束时间"额外多等的秒数。 */
    const val TAIL_TIMEOUT_BEGIN_ONLY_EXTRA_SECONDS = 5

    fun normalizeTailTimeoutDelaySeconds(value: Int): Int =
        value.coerceIn(
            MIN_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
            MAX_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
        )

    const val DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS = 3
    const val MIN_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS = 0
    const val MAX_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS = 30

    fun normalizePlaceholderMinDurationSeconds(value: Int): Int =
        value.coerceIn(
            MIN_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
            MAX_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
        )

    const val DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS = 4
    const val MIN_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS = 1
    const val MAX_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS = 30

    fun normalizeLongInterludeMinGapSeconds(value: Int): Int =
        value.coerceIn(
            MIN_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
            MAX_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
        )

    const val ISLAND_MUSIC_WAVE_STYLE_DEFAULT = 0
    const val ISLAND_MUSIC_WAVE_STYLE_COVER_COLOR = 1
    const val ISLAND_MUSIC_WAVE_STYLE_COVER_GRADIENT = 2
    const val ISLAND_MUSIC_WAVE_STYLE_HIDDEN = 3
    const val DEFAULT_HOOK_ISLAND_MUSIC_WAVE_STYLE = ISLAND_MUSIC_WAVE_STYLE_DEFAULT
    const val DEFAULT_HOOK_ANIM_ENABLE = false
    const val DEFAULT_HOOK_ANIM_ID = "fade"
    const val DEFAULT_HOOK_ANIM_CUSTOM_ENABLED = false
    const val DEFAULT_HOOK_ANIM_SPEED_RATE = 100
    const val DEFAULT_HOOK_WORD_REVEAL_SPEED_RATE = 100
    val HOOK_ANIM_SPEED_RATES = listOf(75, 100, 125, 150, 175, 200, 300)
    val HOOK_WORD_REVEAL_SPEED_RATES = listOf(50, 75, 100, 125, 150, 175, 200)

    fun normalizeHookWordRevealSpeedRate(value: Int): Int =
        value.takeIf { it in HOOK_WORD_REVEAL_SPEED_RATES }
            ?: DEFAULT_HOOK_WORD_REVEAL_SPEED_RATE

    fun hookAnimSpeedLabel(rate: Int): String = when (rate) {
        50 -> "0.5"
        75 -> "0.75"
        100 -> "1"
        125 -> "1.25"
        150 -> "1.5"
        175 -> "1.75"
        200 -> "2"
        300 -> "3"
        else -> rate.toString()
    }

    fun normalizeHookAnimSpeedRate(value: Int): Int {
        return value.takeIf { it in HOOK_ANIM_SPEED_RATES } ?: DEFAULT_HOOK_ANIM_SPEED_RATE
    }

    const val DEFAULT_HOOK_MARQUEE_MODE = false
    const val DEFAULT_HOOK_MARQUEE_SPEED = 30
    const val DEFAULT_HOOK_MARQUEE_DELAY = 1500
    const val DEFAULT_HOOK_MARQUEE_LOOP_DELAY = 1000
    const val DEFAULT_HOOK_MARQUEE_INFINITE = false
    const val DEFAULT_HOOK_MARQUEE_STOP_END = true
    const val DEFAULT_HOOK_MARQUEE_METADATA_SPEED = 10
    const val DEFAULT_HOOK_MARQUEE_METADATA_MODE = true
    const val DEFAULT_HOOK_MARQUEE_METADATA_DELAY = 4000
    const val DEFAULT_HOOK_MARQUEE_METADATA_LOOP_DELAY = 5000
    const val DEFAULT_HOOK_MARQUEE_METADATA_INFINITE = true

    const val DEFAULT_HOOK_SYLLABLE_RELATIVE = true
    const val DEFAULT_HOOK_SYLLABLE_HIGHLIGHT = false
    const val DEFAULT_HOOK_SYLLABLE_LINE_DISPLAY = false

    const val DEFAULT_HOOK_ONLY_SECONDARY = false
    const val DEFAULT_HOOK_SWAP_SECONDARY = false
    const val DEFAULT_HOOK_LYRIC_SHOW_TRANSLATION = true
    const val DEFAULT_HOOK_LYRIC_SHOW_ROMA = false
    const val DEFAULT_HOOK_LYRIC_SHOW_NEXT_LINE = false
    const val DEFAULT_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL = true
    const val DEFAULT_HOOK_LYRIC_SHOW_OVERLAPPING_LINE = true
    const val DEFAULT_HOOK_LYRIC_SHOW_AUTO_WRAP = false
    const val DEFAULT_HOOK_LYRIC_SECONDARY_ORDER =
        "background_vocal,overlapping_line,translation,next_line,roma,auto_wrap"
    const val DEFAULT_HOOK_LYRIC_AUTO_DUET = true
    const val DEFAULT_HOOK_AI_TRANS_ENABLE = false
    val DEFAULT_HOOK_AI_TRANS_SKIP_LANGUAGES: Set<String> = emptySet()
    const val DEFAULT_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION = false
    const val DEFAULT_HOOK_AI_TRANS_FORCE_OVERRIDE = false
    const val AI_TRANS_PROVIDER_OPENAI = "OPENAI"
    const val AI_TRANS_PROVIDER_ANTHROPIC = "ANTHROPIC"
    const val DEFAULT_HOOK_AI_TRANS_PROVIDER = AI_TRANS_PROVIDER_OPENAI
    const val DEFAULT_HOOK_AI_TRANS_MODEL = "mimo-v2.5"
    const val DEFAULT_HOOK_AI_TRANS_BASE_URL = "https://api.xiaomimimo.com/v1/"
    const val DEFAULT_HOOK_AI_TRANS_TARGET_LANG = "中文"
    const val DEFAULT_HOOK_AI_TRANS_PROMPT =
        "你是一名专业的歌词翻译者。请忠实传达原意，使用自然、优美、符合目标语言习惯的表达，保留歌曲的情绪、意象与节奏感，避免生硬直译。"
    const val DEFAULT_HOOK_AI_TRANS_TEMPERATURE = 1f
    const val DEFAULT_HOOK_AI_TRANS_TOP_P = 1f
    const val DEFAULT_HOOK_AI_TRANS_MAX_TOKENS = 0L
    const val DEFAULT_HOOK_AMLL_TTML_ENABLE = false
    const val DEFAULT_HOOK_AMLL_TTML_PLATFORM_PROBE = true
    const val DEFAULT_HOOK_AMLL_TTML_API_BASE_URL = "https://api.amll.dev/"
    const val DEFAULT_HOOK_AMLL_TTML_DUET_PERFORMANCE = true
    const val DEFAULT_HOOK_AMLL_TTML_SHOW_AUTHOR = true
    const val DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES = 9_394
    const val MIN_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES = 1
    const val MAX_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES = 100_000

    fun normalizeLyricEnhancementCacheMaxEntries(value: Int): Int = value.coerceIn(
        MIN_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES,
        MAX_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
    )
    const val TEXT_COLOR_STYLE_DEFAULT = 0
    const val TEXT_COLOR_STYLE_COVER_COLOR = 1
    const val TEXT_COLOR_STYLE_COVER_GRADIENT = 2
    const val TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR = 3
    const val DEFAULT_HOOK_TEXT_COLOR_STYLE = TEXT_COLOR_STYLE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE = false
    const val DEFAULT_HOOK_GEEK_SETTINGS_ACTIVE = true
    const val LINE_TEXT_COLOR_STYLE_DEFAULT = 0
    const val LINE_TEXT_COLOR_STYLE_COVER_COLOR = 1
    const val LINE_TEXT_COLOR_STYLE_COVER_GRADIENT = 2
    const val LINE_TEXT_COLOR_STYLE_CUSTOM = 3
    const val DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE = LINE_TEXT_COLOR_STYLE_DEFAULT
    const val MIN_HOOK_TEXT_OPACITY = 0f
    const val MAX_HOOK_TEXT_OPACITY = 1f
    const val DEFAULT_HOOK_PRIMARY_TEXT_OPACITY = 1f
    const val DEFAULT_HOOK_SECONDARY_TEXT_OPACITY = 1f
    /** 0 表示未自定义，仅用于兼容旧单色偏好键。 */
    const val DEFAULT_HOOK_PRIMARY_TEXT_COLOR = 0
    /** 0 表示未自定义，仅用于兼容旧单色偏好键。 */
    const val DEFAULT_HOOK_SECONDARY_TEXT_COLOR = 0
    /** 深色背景自定义文字默认色：纯白 #FFFFFF。 */
    const val DEFAULT_HOOK_TEXT_COLOR_DARK_BG = 0xFFFFFFFF.toInt()
    /** 浅色背景自定义文字默认色：纯黑 #000000。 */
    const val DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG = 0xFF000000.toInt()
    const val ISLAND_GLOW_COLOR_MODE_DEFAULT = 0
    const val ISLAND_GLOW_COLOR_MODE_COVER = 1
    const val ISLAND_GLOW_COLOR_MODE_COVER_GRADIENT = 2
    const val DEFAULT_HOOK_ISLAND_GLOW_COLOR_MODE = ISLAND_GLOW_COLOR_MODE_DEFAULT
    const val DEFAULT_HOOK_ISLAND_PROGRESS_GLOW = false
    const val ISLAND_PROGRESS_STYLE_TOP_CLOCKWISE = 0
    const val ISLAND_PROGRESS_STYLE_RIGHT_CLOCKWISE = 1
    const val ISLAND_PROGRESS_STYLE_BOTTOM_CLOCKWISE = 2
    const val ISLAND_PROGRESS_STYLE_LEFT_CLOCKWISE = 3
    const val ISLAND_PROGRESS_STYLE_LEFT_BIDIRECTIONAL = 4
    const val ISLAND_PROGRESS_STYLE_TOP_BIDIRECTIONAL = 5
    const val ISLAND_PROGRESS_STYLE_BOTTOM_BIDIRECTIONAL = 6
    const val DEFAULT_HOOK_ISLAND_PROGRESS_STYLE = ISLAND_PROGRESS_STYLE_TOP_CLOCKWISE
    const val DEFAULT_HOOK_WORD_MOTION_ENABLED = false
    const val DEFAULT_HOOK_WORD_MOTION_CJK_LIFT = 0.12f
    const val DEFAULT_HOOK_WORD_MOTION_CJK_WAVE = 0.9f
    const val DEFAULT_HOOK_WORD_MOTION_LATIN_BY_CHARACTER = false
    const val DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT = 0.12f
    const val DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE = 0.8f
    /** 未演唱歌词的不透明度：0.00 为完全透明，1.00 为与已演唱歌词一致。 */
    const val MIN_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY = 0f
    const val MAX_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY = 1f
    const val DEFAULT_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY = 0.50f
    /** 已演唱歌词的不透明度：0.00 为完全透明，1.00 为完全不透明。 */
    const val MIN_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY = 0f
    const val MAX_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY = 1f
    const val DEFAULT_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY = 1f
}
