// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPresets
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.root.utils.HookLogger
import kotlin.math.abs

internal object MediaCardRuntimeConfig {
    @Volatile
    var current: Snapshot = Snapshot.defaults()
        private set

    fun load(prefs: SharedPreferences) {
        val snapshot = Snapshot.from(prefs)
        current = snapshot
        val summary = "enabled=${snapshot.enabled}, " +
                "notification(layout=${snapshot.notification.layoutStyle}, " +
                "theme=${snapshot.notification.cardTheme}, " +
                "cover=${snapshot.notification.coverStyle}, " +
                "ambient=${snapshot.notification.ambientFlowMode}, " +
                "progress=${snapshot.notification.progressStyle}), " +
                "expanded(layout=${snapshot.islandExpanded.layoutStyle}, " +
                "theme=${snapshot.islandExpanded.cardTheme}, " +
                "cover=${snapshot.islandExpanded.coverStyle}, " +
                "switcher=${snapshot.islandExpanded.cardSwitcherEnabled}/" +
                "${snapshot.islandExpanded.cardSwitcherMode}/" +
                "${snapshot.islandExpanded.cardSwitcherMaxCount}, " +
                "ambient=${snapshot.islandExpanded.ambientFlowMode}, " +
                "progress=${snapshot.islandExpanded.progressStyle}), " +
                "aodCollapseDisabled=${snapshot.alwaysOnDisplay.disableMediaCardCollapsing}"
        HookLogger.dState(
            stateId = "MediaCardRuntimeConfig",
            tag = "MediaCardRuntimeConfig",
            state = summary
        ) {
            "媒体卡片实际配置: $summary"
        }
    }

    data class Snapshot(
        val enabled: Boolean,
        val notification: Notification,
        val islandExpanded: IslandExpanded,
        val alwaysOnDisplay: AlwaysOnDisplay
    ) {
        companion object {
            fun defaults() = Snapshot(
                enabled = true,
                notification = Notification.defaults(),
                islandExpanded = IslandExpanded.defaults(),
                alwaysOnDisplay = AlwaysOnDisplay.defaults()
            )

            fun from(prefs: SharedPreferences) = Snapshot(
                enabled = true,
                notification = Notification.from(prefs),
                islandExpanded = IslandExpanded.from(prefs),
                alwaysOnDisplay = AlwaysOnDisplay.from(prefs)
            )
        }
    }

    data class AlwaysOnDisplay(
        val disableMediaCardCollapsing: Boolean,
        val refreshRate: Int = RootConstants.DEFAULT_HOOK_AOD_REFRESH_RATE,
        val customLayoutSpec: MediaCardLayoutSpec? = null,
    ) {
        val hasCustomLayoutSpec: Boolean
            get() = customLayoutSpec != null

        companion object {
            fun defaults() = AlwaysOnDisplay(
                disableMediaCardCollapsing =
                    RootConstants.DEFAULT_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING,
                refreshRate = RootConstants.DEFAULT_HOOK_AOD_REFRESH_RATE,
                customLayoutSpec = null,
            )

            fun from(prefs: SharedPreferences) = AlwaysOnDisplay(
                disableMediaCardCollapsing = prefs.getBoolean(
                    RootConstants.KEY_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING,
                    RootConstants.DEFAULT_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING
                ),
                refreshRate = prefs.getInt(
                    RootConstants.KEY_HOOK_AOD_REFRESH_RATE,
                    RootConstants.DEFAULT_HOOK_AOD_REFRESH_RATE
                ).coerceIn(
                    RootConstants.AOD_REFRESH_RATE_DEFAULT,
                    RootConstants.AOD_REFRESH_RATE_10S
                ),
                customLayoutSpec = if (GeekModePolicy.isActive(prefs)) {
                    MediaCardLayoutSpecCodec.decode(
                        prefs.getString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, null)
                    )
                } else {
                    null
                },
            )
        }
    }

    data class Notification(
        val cardSwitcherEnabled: Boolean,
        val cardSwitcherMode: Int,
        val cardSwitcherMaxCount: Int,
        val layoutStyle: Int,
        val customLayoutSpec: MediaCardLayoutSpec?,
        val ambientFlowMode: Int,
        val removeAmbientFlowOnPause: Boolean,
        val cardTheme: Int,
        val coverStyle: Int,
        val progressStyle: Int,
        val progressHeadGlow: Boolean,
        val thumbStyle: Int,
        val hideCoverSource: Boolean,
        val hideDeviceSwitch: Boolean,
        val hideCustomActions: Boolean,
        val hideCoverShadow: Boolean,
        val disableCoverFlip: Boolean,
        val actionAlignLeft: Boolean,
        val actionOrder: Int,
        val backgroundStyle: Int,
        val backgroundBlur: Int,
        val backgroundColorAnimation: Boolean,
        val backgroundAutoInvert: Boolean,
        val softCoverTone: Int
    ) {
        val hasCustomLayoutSpec: Boolean
            get() = customLayoutSpec != null

        val effectiveLayoutSpec: MediaCardLayoutSpec
            get() = customLayoutSpec ?: MediaCardLayoutPresets.forStyle(
                layoutStyle,
                MediaCardHost.NOTIFICATION
            )

        val hasCustomCardHeight: Boolean
            get() = customLayoutSpec != null &&
                abs(customLayoutSpec.cardHeight - MediaCardHost.NOTIFICATION.defaultCardHeight) > 0.5f

        companion object {
            fun defaults() = Notification(
                cardSwitcherEnabled =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED,
                cardSwitcherMode =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE,
                cardSwitcherMaxCount =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                layoutStyle = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                customLayoutSpec = null,
                ambientFlowMode = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                removeAmbientFlowOnPause =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                cardTheme = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                coverStyle = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                progressStyle = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
                progressHeadGlow =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                thumbStyle = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
                hideCoverSource = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                hideDeviceSwitch = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH,
                hideCustomActions = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS,
                hideCoverShadow =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                disableCoverFlip =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                actionAlignLeft =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                actionOrder = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                backgroundStyle = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                backgroundBlur = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                backgroundColorAnimation =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                backgroundAutoInvert =
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                softCoverTone = RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE
            )

            fun from(prefs: SharedPreferences) = Notification(
                cardSwitcherEnabled = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED
                ),
                cardSwitcherMode = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_SINGLE,
                    RootConstants.NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_MULTI
                ),
                cardSwitcherMaxCount = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
                ).coerceIn(
                    RootConstants.MIN_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                    RootConstants.MAX_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
                ),
                layoutStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
                ).let { style ->
                    when (style) {
                        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS,
                        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS,
                        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI,
                        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI,
                        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL -> style

                        else -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
                    }
                },
                customLayoutSpec = if (GeekModePolicy.isActive(prefs)) {
                    MediaCardLayoutSpecCodec.decode(
                        prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null)
                    )
                } else {
                    null
                },
                ambientFlowMode = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED,
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
                ),
                removeAmbientFlowOnPause = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
                ),
                cardTheme = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_THEME
                ).coerceIn(
                    RootConstants.MEDIA_CARD_THEME_FOLLOW_SYSTEM,
                    RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK
                ),
                coverStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_COVER_STYLE
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT,
                    RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN
                ),
                progressStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE
                ).let { style ->
                    if (style == RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE) {
                        RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE
                    } else {
                        RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT
                    }
                },
                progressHeadGlow = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW
                ) || prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE
                ) == LEGACY_NOTIFICATION_MEDIA_PROGRESS_STYLE_GLOW,
                thumbStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_DEFAULT,
                    RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN
                ),
                hideCoverSource = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE
                ),
                hideDeviceSwitch = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH
                ),
                hideCustomActions = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS
                ),
                hideCoverShadow = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW
                ),
                disableCoverFlip = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP
                ),
                actionAlignLeft = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT
                ),
                actionOrder = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT,
                    RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT
                ),
                backgroundStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE
                ).coerceIn(
                    RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT,
                    RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER
                ),
                backgroundBlur = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR
                ).coerceIn(1, 20),
                backgroundColorAnimation = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION
                ),
                backgroundAutoInvert = prefs.getBoolean(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT
                ),
                softCoverTone = prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE
                ).coerceIn(
                    RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT,
                    RootConstants.MEDIA_SOFT_COVER_TONE_FOLLOW_SYSTEM
                )
            )
        }
    }

    data class IslandExpanded(
        val cardSwitcherEnabled: Boolean,
        val cardSwitcherMode: Int,
        val cardSwitcherMaxCount: Int,
        val layoutStyle: Int,
        val customLayoutSpec: MediaCardLayoutSpec?,
        val ambientFlowMode: Int,
        val removeAmbientFlowOnPause: Boolean,
        val cardTheme: Int,
        val coverStyle: Int,
        val progressStyle: Int,
        val progressHeadGlow: Boolean,
        val thumbStyle: Int,
        val hideCoverSource: Boolean,
        val hideDeviceSwitch: Boolean,
        val hideCustomActions: Boolean,
        val disableCoverFlip: Boolean,
        val actionAlignLeft: Boolean,
        val actionOrder: Int,
        val backgroundStyle: Int,
        val backgroundBlur: Int,
        val backgroundColorAnimation: Boolean,
        val backgroundAutoInvert: Boolean,
        val softCoverTone: Int
    ) {
        val hasCustomLayoutSpec: Boolean
            get() = customLayoutSpec != null

        val effectiveLayoutSpec: MediaCardLayoutSpec
            get() = customLayoutSpec ?: MediaCardLayoutPresets.forStyle(
                layoutStyle,
                MediaCardHost.ISLAND_EXPANDED
            )

        val hasCustomCardHeight: Boolean
            get() = customLayoutSpec != null &&
                abs(customLayoutSpec.cardHeight - MediaCardHost.ISLAND_EXPANDED.defaultCardHeight) > 0.5f

        companion object {
            fun defaults() = IslandExpanded(
                cardSwitcherEnabled =
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED,
                cardSwitcherMode =
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE,
                cardSwitcherMaxCount =
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
                layoutStyle = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE,
                customLayoutSpec = null,
                ambientFlowMode =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE,
                removeAmbientFlowOnPause =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                cardTheme = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME,
                coverStyle = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE,
                progressStyle = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
                progressHeadGlow =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW,
                thumbStyle = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE,
                hideCoverSource =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE,
                hideDeviceSwitch =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH,
                hideCustomActions =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS,
                disableCoverFlip =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP,
                actionAlignLeft =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT,
                actionOrder = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER,
                backgroundStyle =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE,
                backgroundBlur = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR,
                backgroundColorAnimation =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION,
                backgroundAutoInvert =
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT,
                softCoverTone = RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE
            )

            fun from(prefs: SharedPreferences) = IslandExpanded(
                cardSwitcherEnabled = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED,
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED
                ),
                cardSwitcherMode = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE,
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE
                ).coerceIn(
                    RootConstants.ISLAND_MEDIA_CARD_SWITCHER_MODE_SINGLE,
                    RootConstants.ISLAND_MEDIA_CARD_SWITCHER_MODE_MULTI
                ),
                cardSwitcherMaxCount = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
                    RootConstants.DEFAULT_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT
                ).coerceIn(
                    RootConstants.MIN_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
                    RootConstants.MAX_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT
                ),
                layoutStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE
                ).let { style ->
                    when (style) {
                        RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_IOS,
                        RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_COLOROS,
                        RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_ONEUI,
                        RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_MIUI,
                        RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_PIXEL -> style

                        else -> RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM
                    }
                },
                customLayoutSpec = if (GeekModePolicy.isActive(prefs)) {
                    MediaCardLayoutSpecCodec.decode(
                        prefs.getString(RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC, null)
                    )
                } else {
                    null
                },
                ambientFlowMode = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
                ),
                removeAmbientFlowOnPause = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
                ),
                cardTheme = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME
                ).coerceIn(
                    RootConstants.MEDIA_CARD_THEME_FOLLOW_SYSTEM,
                    RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK
                ),
                coverStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN
                ),
                progressStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_WAVE
                ),
                progressHeadGlow = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW
                ),
                thumbStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_THUMB_STYLE_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_THUMB_STYLE_HIDDEN
                ),
                hideCoverSource = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE
                ),
                hideDeviceSwitch = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH
                ),
                hideCustomActions = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS
                ),
                disableCoverFlip = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP
                ),
                actionAlignLeft = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT
                ),
                actionOrder = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_PLAY_LEFT
                ),
                backgroundStyle = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE
                ).coerceIn(
                    RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_DEFAULT,
                    RootConstants.ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE_SOFT_COVER
                ),
                backgroundBlur = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR
                ).coerceIn(1, 20),
                backgroundColorAnimation = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION
                ),
                backgroundAutoInvert = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT
                ),
                softCoverTone = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE
                ).coerceIn(
                    RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT,
                    RootConstants.MEDIA_SOFT_COVER_TONE_FOLLOW_SYSTEM
                )
            )
        }
    }

    private const val LEGACY_NOTIFICATION_MEDIA_PROGRESS_STYLE_GLOW = 2
}
