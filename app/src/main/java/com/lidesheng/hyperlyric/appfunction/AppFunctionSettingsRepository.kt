// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import android.content.Context
import android.content.SharedPreferences
import androidx.appfunctions.AppFunctionInvalidArgumentException
import com.lidesheng.hyperlyric.common.FloatPreferencePolicy
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.LyricTextColorStylePolicy
import com.lidesheng.hyperlyric.common.LyricTypePreference
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.SuperIslandContentStylePolicy
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.getFloatCompat
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.service.LiveLyricService

/**
 * Read/write gateway for HyperLyric AppFunctions.
 *
 * All mutations validate arguments strictly, write to local [SharedPreferences] via [PrefsBridge],
 * await LSPosed binding briefly on cold starts, and report whether remote sync succeeded.
 */
internal class AppFunctionSettingsRepository(
    private val context: Context,
    private val prefsProvider: () -> SharedPreferences = {
        ensurePrefsInitialized(context)
        PrefsBridge.getPrefs()
    },
    private val xposedConnectedProvider: () -> Boolean = {
        RootApplication.xposedService != null
    },
    private val syncToXposedAction: suspend () -> Boolean = {
        val service = RootApplication.awaitXposedServiceReady()
        if (service != null) {
            RootApplication.syncAllPreferences()
            true
        } else {
            false
        }
    },
    private val hotReloadAction: suspend (String) -> HotReloadRequestResult = { reason ->
        val service = RootApplication.awaitXposedServiceReady()
        if (service == null) {
            HotReloadRequestResult(
                dispatched = false,
                xposedConnected = false,
                message = "Xposed service is not connected; hot reload was not dispatched."
            )
        } else {
            val dispatched = RootApplication.requestSystemUiHotReload(reason)
            HotReloadRequestResult(
                dispatched = dispatched,
                xposedConnected = true,
                message = if (dispatched) {
                    "SystemUI hot reload request scheduled (reason=$reason)."
                } else {
                    "Active Xposed framework does not support API 102 hot reload."
                }
            )
        }
    },
    private val ensureNotificationListenerAction: (Context) -> Unit = { ctx ->
        LiveLyricService.ensureListenerBound(ctx)
    },
) {
    fun getStatus(): HyperLyricStatusResult {
        val prefs = prefsProvider()
        return HyperLyricStatusResult(
            workMode = prefs.getInt(UIConstants.KEY_WORK_MODE, UIConstants.DEFAULT_WORK_MODE),
            xposedConnected = xposedConnectedProvider(),
            hookLyricEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ENABLE,
                RootConstants.DEFAULT_HOOK_ENABLE
            ),
            lyricType = lyricTypeToName(LyricTypePreference.read(prefs)),
            hookLyricSource = prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE,
            notificationLyricEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
                RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
            ),
            geekModeEnabled = prefs.getBoolean(
                UIConstants.KEY_GEEK_MODE,
                UIConstants.DEFAULT_GEEK_MODE
            ),
            geekSettingsActive = GeekModePolicy.isActive(prefs),
            hasNonDefaultGeekSettings = GeekModePolicy.hasNonDefaultSettings(prefs),
            removeFocusWhitelist = prefs.getBoolean(
                RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST,
                RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST
            ),
            removeIslandWhitelist = prefs.getBoolean(
                RootConstants.KEY_HOOK_REMOVE_ISLAND_WHITELIST,
                RootConstants.DEFAULT_HOOK_REMOVE_ISLAND_WHITELIST
            ),
        )
    }

    fun getSettingsSummary(target: String = "current"): LyricSettingsSummaryResult {
        val prefs = prefsProvider()
        val resolvedScope = resolveScopeName(target, prefs)
        val scopedPrefs = if (resolvedScope == SCOPE_STATUS_BAR) {
            StatusBarLyricPreferences.scoped(prefs)
        } else {
            prefs
        }

        return LyricSettingsSummaryResult(
            scope = resolvedScope,
            hookLyricEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ENABLE,
                RootConstants.DEFAULT_HOOK_ENABLE
            ),
            lyricType = lyricTypeToName(LyricTypePreference.read(prefs)),
            hookLyricSource = prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE,
            showTranslation = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_TRANSLATION
            ),
            showRoma = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_ROMA
            ),
            showNextLine = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_NEXT_LINE,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_NEXT_LINE
            ),
            showBackgroundVocal = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL
            ),
            showOverlappingLine = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_OVERLAPPING_LINE,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_OVERLAPPING_LINE
            ),
            showAutoWrap = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_AUTO_WRAP,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_AUTO_WRAP
            ),
            longInterludeCountdown = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN,
                RootConstants.DEFAULT_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN
            ),
            placeholderFormat = placeholderFormatToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT,
                    RootConstants.DEFAULT_HOOK_PLACEHOLDER_FORMAT
                )
            ),
            noLyricsBehavior = noLyricsBehaviorToName(
                RootConstants.normalizeNoLyricsLyricBehavior(
                    prefs.getInt(
                        RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                        RootConstants.DEFAULT_HOOK_NO_LYRICS_LYRIC_BEHAVIOR
                    )
                )
            ),
            behaviorAfterPause = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE,
                RootConstants.DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE
            ),
            textSize = scopedPrefs.getInt(
                RootConstants.KEY_HOOK_TEXT_SIZE,
                if (resolvedScope == SCOPE_STATUS_BAR) {
                    RootConstants.DEFAULT_STATUS_BAR_LYRIC_TEXT_SIZE_SP
                } else {
                    RootConstants.DEFAULT_HOOK_TEXT_SIZE
                }
            ),
            multiLineScale = getFloatCompat(
                scopedPrefs,
                RootConstants.KEY_HOOK_MULTI_LINE_SCALE,
                RootConstants.DEFAULT_HOOK_MULTI_LINE_SCALE
            ),
            fontWeight = scopedPrefs.getInt(
                RootConstants.KEY_HOOK_FONT_WEIGHT,
                RootConstants.DEFAULT_HOOK_FONT_WEIGHT
            ),
            fontItalic = scopedPrefs.getBoolean(
                RootConstants.KEY_HOOK_FONT_ITALIC,
                RootConstants.DEFAULT_HOOK_FONT_ITALIC
            ),
            textColorStyle = textColorStyleToName(LyricTextColorStylePolicy.read(scopedPrefs)),
            gradientProgress = prefs.getBoolean(
                RootConstants.KEY_HOOK_GRADIENT_PROGRESS,
                RootConstants.DEFAULT_HOOK_GRADIENT_PROGRESS
            ),
            wordEffect = wordEffectToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_WORD_EFFECT,
                    RootConstants.DEFAULT_HOOK_WORD_EFFECT
                )
            ),
            animEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_ENABLE,
                RootConstants.DEFAULT_HOOK_ANIM_ENABLE
            ),
            statusBarPortraitMaxWidthDp = prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH
            ),
            statusBarLandscapeMaxWidthDp = prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH
            ),
            statusBarAdjustForIsland = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND
            ),
            statusBarHideOnLockScreen = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN
            ),
            statusBarClockHideBehavior = clockHideBehaviorToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR
                )
            ),
            statusBarNotificationIconBehavior = notificationIconBehaviorToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR
                )
            ),
            statusBarIconEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED
            ),
            statusBarIconStyle = statusBarIconStyleToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE,
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_STYLE
                )
            ),
            statusBarMusicInfoTopLine = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE
            ),
            statusBarSwapMusicInfoLyricStyle = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE
            ),
            islandWidthMode = islandWidthModeToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
                    RootConstants.DEFAULT_HOOK_ISLAND_WIDTH_MODE
                )
            ),
            islandDynamicMinWidthDp = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH,
                RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_MIN_WIDTH
            ),
            islandDynamicMaxWidthDp = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH,
                RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_MAX_WIDTH
            ),
            islandAlbumCoverStyle = islandAlbumCoverStyleToName(
                SuperIslandContentStylePolicy.readAlbumCoverStyle(prefs)
            ),
            islandMusicWaveStyle = islandMusicWaveStyleToName(
                SuperIslandContentStylePolicy.readMusicWaveStyle(prefs)
            ),
            islandLongPressBehavior = islandLongPressBehaviorToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_LONG_PRESS_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_ISLAND_LONG_PRESS_BEHAVIOR
                )
            ),
            islandSwipeBehavior = islandSwipeBehaviorToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_SWIPE_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_ISLAND_SWIPE_BEHAVIOR
                )
            ),
            amllTtmlEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_AMLL_TTML_ENABLE,
                RootConstants.DEFAULT_HOOK_AMLL_TTML_ENABLE
            ),
            aiTranslationEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_AI_TRANS_ENABLE,
                RootConstants.DEFAULT_HOOK_AI_TRANS_ENABLE
            ),
            aiTranslationTargetLang = prefs.getString(
                RootConstants.KEY_HOOK_AI_TRANS_TARGET_LANG,
                RootConstants.DEFAULT_HOOK_AI_TRANS_TARGET_LANG
            ) ?: RootConstants.DEFAULT_HOOK_AI_TRANS_TARGET_LANG,
            aiTranslationSkipExisting = prefs.getBoolean(
                RootConstants.KEY_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION,
                RootConstants.DEFAULT_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION
            ),
            removeFocusWhitelist = prefs.getBoolean(
                RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST,
                RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST
            ),
            removeIslandWhitelist = prefs.getBoolean(
                RootConstants.KEY_HOOK_REMOVE_ISLAND_WHITELIST,
                RootConstants.DEFAULT_HOOK_REMOVE_ISLAND_WHITELIST
            ),
            notificationMediaCardLayout = mediaCardLayoutToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                    RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
                )
            ),
            islandMediaCardLayout = mediaCardLayoutToName(
                prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE,
                    RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE
                )
            ),
        )
    }

    suspend fun setHookLyricEnabled(enabled: Boolean): ConfigUpdateResult {
        val prefs = prefsProvider()
        prefs.edit().putBoolean(RootConstants.KEY_HOOK_ENABLE, enabled).apply()
        return finalizeUpdate(listOf("hookLyricEnabled"))
    }

    suspend fun setLyricDisplayType(lyricType: String): ConfigUpdateResult {
        val code = parseLyricType(lyricType)
        val prefs = prefsProvider()
        prefs.edit().putInt(RootConstants.KEY_HOOK_LYRIC_TYPE, code).apply()
        return finalizeUpdate(listOf("lyricType"))
    }

    suspend fun setHookLyricSource(source: String): ConfigUpdateResult {
        val normalized = parseHookLyricSource(source)
        val prefs = prefsProvider()
        prefs.edit().putString(RootConstants.KEY_HOOK_LYRIC_SOURCE, normalized).apply()
        return finalizeUpdate(listOf("hookLyricSource"))
    }

    suspend fun setNotificationLyricEnabled(enabled: Boolean): ConfigUpdateResult {
        val prefs = prefsProvider()
        prefs.edit().putBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, enabled).apply()
        if (enabled) {
            ensureNotificationListenerAction(context)
        }
        return finalizeUpdate(listOf("notificationLyricEnabled"))
    }

    suspend fun updateLyricContentSettings(
        showTranslation: Boolean? = null,
        showRoma: Boolean? = null,
        showNextLine: Boolean? = null,
        showBackgroundVocal: Boolean? = null,
        showOverlappingLine: Boolean? = null,
        showAutoWrap: Boolean? = null,
        longInterludeCountdown: Boolean? = null,
        placeholderFormat: String? = null,
        noLyricsBehavior: String? = null,
        behaviorAfterPause: Int? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        showTranslation?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION, it)
            applied += "showTranslation"
        }
        showRoma?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA, it)
            applied += "showRoma"
        }
        showNextLine?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_NEXT_LINE, it)
            applied += "showNextLine"
        }
        showBackgroundVocal?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL, it)
            applied += "showBackgroundVocal"
        }
        showOverlappingLine?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_OVERLAPPING_LINE, it)
            applied += "showOverlappingLine"
        }
        showAutoWrap?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_AUTO_WRAP, it)
            applied += "showAutoWrap"
        }
        longInterludeCountdown?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN, it)
            applied += "longInterludeCountdown"
        }
        placeholderFormat?.let {
            editor.putInt(RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT, parsePlaceholderFormat(it))
            applied += "placeholderFormat"
        }
        noLyricsBehavior?.let {
            editor.putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR, parseNoLyricsBehavior(it))
            applied += "noLyricsBehavior"
        }
        behaviorAfterPause?.let {
            if (it !in 0..2) {
                throw AppFunctionInvalidArgumentException("behaviorAfterPause must be between 0 and 2.")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE, it)
            applied += "behaviorAfterPause"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        editor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateLyricAppearanceSettings(
        target: String = "current",
        textSize: Int? = null,
        multiLineScale: Float? = null,
        fontWeight: Int? = null,
        fontItalic: Boolean? = null,
        textColorStyle: String? = null,
        gradientProgress: Boolean? = null,
        wordEffect: String? = null,
        animEnabled: Boolean? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val resolvedScope = resolveScopeName(target, prefs)
        val scopedPrefs = if (resolvedScope == SCOPE_STATUS_BAR) {
            StatusBarLyricPreferences.scoped(prefs)
        } else {
            prefs
        }
        val scopedEditor = scopedPrefs.edit()
        val rootEditor = prefs.edit()
        val applied = mutableListOf<String>()

        textSize?.let {
            if (it !in 8..32) {
                throw AppFunctionInvalidArgumentException("textSize must be between 8 and 32 sp.")
            }
            scopedEditor.putInt(RootConstants.KEY_HOOK_TEXT_SIZE, it)
            applied += "textSize"
        }
        multiLineScale?.let {
            if (!it.isFinite() ||
                it < RootConstants.MIN_HOOK_MULTI_LINE_SCALE ||
                it > RootConstants.MAX_HOOK_MULTI_LINE_SCALE
            ) {
                throw AppFunctionInvalidArgumentException(
                    "multiLineScale must be between ${RootConstants.MIN_HOOK_MULTI_LINE_SCALE} and ${RootConstants.MAX_HOOK_MULTI_LINE_SCALE}."
                )
            }
            val storedKey = StatusBarLyricPreferences.resolveStoredKey(
                scopedPrefs,
                RootConstants.KEY_HOOK_MULTI_LINE_SCALE
            )
            val normalized = FloatPreferencePolicy.normalizeStoredFloat(storedKey, it) ?: it
            scopedEditor.putFloat(RootConstants.KEY_HOOK_MULTI_LINE_SCALE, normalized)
            applied += "multiLineScale"
        }
        fontWeight?.let {
            if (it !in 100..900) {
                throw AppFunctionInvalidArgumentException("fontWeight must be between 100 and 900.")
            }
            scopedEditor.putInt(RootConstants.KEY_HOOK_FONT_WEIGHT, it)
            applied += "fontWeight"
        }
        fontItalic?.let {
            scopedEditor.putBoolean(RootConstants.KEY_HOOK_FONT_ITALIC, it)
            applied += "fontItalic"
        }
        textColorStyle?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_TEXT_COLOR_STYLE, parseTextColorStyle(it))
            applied += "textColorStyle"
        }
        gradientProgress?.let {
            rootEditor.putBoolean(RootConstants.KEY_HOOK_GRADIENT_PROGRESS, it)
            applied += "gradientProgress"
        }
        wordEffect?.let {
            rootEditor.putInt(RootConstants.KEY_HOOK_WORD_EFFECT, parseWordEffect(it))
            applied += "wordEffect"
        }
        animEnabled?.let {
            rootEditor.putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, it)
            applied += "animEnabled"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        scopedEditor.apply()
        rootEditor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateLyricLayoutSettings(
        statusBarPortraitMaxWidthDp: Int? = null,
        statusBarLandscapeMaxWidthDp: Int? = null,
        statusBarAdjustForIsland: Boolean? = null,
        statusBarHideOnLockScreen: Boolean? = null,
        statusBarClockHideBehavior: String? = null,
        statusBarNotificationIconBehavior: String? = null,
        statusBarIconEnabled: Boolean? = null,
        statusBarIconStyle: String? = null,
        islandWidthMode: String? = null,
        islandDynamicMinWidthDp: Int? = null,
        islandDynamicMaxWidthDp: Int? = null,
        islandAlbumCoverStyle: String? = null,
        islandMusicWaveStyle: String? = null,
        islandLongPressBehavior: String? = null,
        islandSwipeBehavior: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        statusBarPortraitMaxWidthDp?.let {
            if (it !in 0..RootConstants.STATUS_BAR_LYRIC_PORTRAIT_MAX_WIDTH_DP) {
                throw AppFunctionInvalidArgumentException(
                    "statusBarPortraitMaxWidthDp must be between 0 and ${RootConstants.STATUS_BAR_LYRIC_PORTRAIT_MAX_WIDTH_DP}."
                )
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH, it)
            applied += "statusBarPortraitMaxWidthDp"
        }
        statusBarLandscapeMaxWidthDp?.let {
            if (it !in 0..RootConstants.STATUS_BAR_LYRIC_LANDSCAPE_MAX_WIDTH_DP) {
                throw AppFunctionInvalidArgumentException(
                    "statusBarLandscapeMaxWidthDp must be between 0 and ${RootConstants.STATUS_BAR_LYRIC_LANDSCAPE_MAX_WIDTH_DP}."
                )
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH, it)
            applied += "statusBarLandscapeMaxWidthDp"
        }
        statusBarAdjustForIsland?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND, it)
            applied += "statusBarAdjustForIsland"
        }
        statusBarHideOnLockScreen?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN, it)
            applied += "statusBarHideOnLockScreen"
        }
        statusBarClockHideBehavior?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR,
                parseClockHideBehavior(it)
            )
            applied += "statusBarClockHideBehavior"
        }
        statusBarNotificationIconBehavior?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR,
                parseNotificationIconBehavior(it)
            )
            applied += "statusBarNotificationIconBehavior"
        }
        statusBarIconEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED, it)
            applied += "statusBarIconEnabled"
        }
        statusBarIconStyle?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE,
                parseStatusBarIconStyle(it)
            )
            applied += "statusBarIconStyle"
        }
        islandWidthMode?.let {
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE, parseIslandWidthMode(it))
            applied += "islandWidthMode"
        }
        islandDynamicMinWidthDp?.let {
            if (it !in 22..170) {
                throw AppFunctionInvalidArgumentException("islandDynamicMinWidthDp must be between 22 and 170.")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH, it)
            applied += "islandDynamicMinWidthDp"
        }
        islandDynamicMaxWidthDp?.let {
            if (it !in 22..170) {
                throw AppFunctionInvalidArgumentException("islandDynamicMaxWidthDp must be between 22 and 170.")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH, it)
            applied += "islandDynamicMaxWidthDp"
        }
        islandAlbumCoverStyle?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_ISLAND_ALBUM_COVER_STYLE,
                parseIslandAlbumCoverStyle(it)
            )
            applied += "islandAlbumCoverStyle"
        }
        islandMusicWaveStyle?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_ISLAND_MUSIC_WAVE_STYLE,
                parseIslandMusicWaveStyle(it)
            )
            applied += "islandMusicWaveStyle"
        }
        islandLongPressBehavior?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_ISLAND_LONG_PRESS_BEHAVIOR,
                parseIslandLongPressBehavior(it)
            )
            applied += "islandLongPressBehavior"
        }
        islandSwipeBehavior?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_ISLAND_SWIPE_BEHAVIOR,
                parseIslandSwipeBehavior(it)
            )
            applied += "islandSwipeBehavior"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        editor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateLyricEnhancementToggles(
        amllTtmlEnabled: Boolean? = null,
        aiTranslationEnabled: Boolean? = null,
        aiTranslationTargetLang: String? = null,
        aiTranslationSkipExisting: Boolean? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        amllTtmlEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AMLL_TTML_ENABLE, it)
            applied += "amllTtmlEnabled"
        }
        aiTranslationEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_ENABLE, it)
            applied += "aiTranslationEnabled"
        }
        aiTranslationTargetLang?.let {
            val trimmed = it.trim()
            if (trimmed.isEmpty() || trimmed.length > 32) {
                throw AppFunctionInvalidArgumentException("aiTranslationTargetLang must be 1..32 non-blank characters.")
            }
            editor.putString(RootConstants.KEY_HOOK_AI_TRANS_TARGET_LANG, trimmed)
            applied += "aiTranslationTargetLang"
        }
        aiTranslationSkipExisting?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION, it)
            applied += "aiTranslationSkipExisting"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        editor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateMediaCardStyle(
        target: String,
        layoutStyle: String? = null,
        backgroundStyle: String? = null,
        coverStyle: String? = null,
        ambientFlowMode: String? = null,
        themeMode: String? = null,
    ): ConfigUpdateResult {
        val normalizedTarget = target.trim().lowercase()
        val isNotification = when (normalizedTarget) {
            "notification" -> true
            "island_expanded" -> false
            else -> throw AppFunctionInvalidArgumentException(
                "target must be \"notification\" or \"island_expanded\"."
            )
        }
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        layoutStyle?.let {
            val code = parseMediaCardLayout(it)
            val key = if (isNotification) {
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
            } else {
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE
            }
            editor.putInt(key, code)
            applied += "layoutStyle"
        }
        backgroundStyle?.let {
            val code = parseMediaCardBackground(it)
            val key = if (isNotification) {
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE
            } else {
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE
            }
            editor.putInt(key, code)
            applied += "backgroundStyle"
        }
        coverStyle?.let {
            val code = parseMediaCardCover(it)
            val key = if (isNotification) {
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE
            } else {
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE
            }
            editor.putInt(key, code)
            applied += "coverStyle"
        }
        ambientFlowMode?.let {
            val code = parseAmbientFlowMode(it, isNotification)
            val key = if (isNotification) {
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE
            } else {
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE
            }
            editor.putInt(key, code)
            applied += "ambientFlowMode"
        }
        themeMode?.let {
            val code = parseMediaCardTheme(it)
            val key = if (isNotification) {
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME
            } else {
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME
            }
            editor.putInt(key, code)
            applied += "themeMode"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        editor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateWhitelistBypassSettings(
        removeFocusWhitelist: Boolean? = null,
        removeIslandWhitelist: Boolean? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        removeFocusWhitelist?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, it)
            applied += "removeFocusWhitelist"
        }
        removeIslandWhitelist?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_REMOVE_ISLAND_WHITELIST, it)
            applied += "removeIslandWhitelist"
        }

        if (applied.isEmpty()) {
            return ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "No fields provided.")
        }
        editor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun requestSystemUiHotReload(reason: String): HotReloadRequestResult {
        val normalizedReason = reason.trim().ifEmpty { "app_function" }.take(64)
        return hotReloadAction(normalizedReason)
    }

    private suspend fun finalizeUpdate(appliedFields: List<String>): ConfigUpdateResult {
        val synced = syncToXposedAction()
        val message = if (synced) {
            "Updated ${appliedFields.joinToString(", ")} and synced to Xposed remote preferences."
        } else {
            "Updated ${appliedFields.joinToString(", ")} locally; Xposed remote service is not currently connected."
        }
        return ConfigUpdateResult(
            appliedFields = appliedFields,
            syncedToXposed = synced,
            message = message
        )
    }

    private fun resolveScopeName(target: String, prefs: SharedPreferences): String =
        when (target.trim().lowercase()) {
            "", "current" -> lyricTypeToName(LyricTypePreference.read(prefs))
            SCOPE_SUPER_ISLAND -> SCOPE_SUPER_ISLAND
            SCOPE_STATUS_BAR -> SCOPE_STATUS_BAR
            else -> throw AppFunctionInvalidArgumentException(
                "target must be \"current\", \"super_island\", or \"status_bar\"."
            )
        }

    companion object {
        private const val SCOPE_SUPER_ISLAND = "super_island"
        private const val SCOPE_STATUS_BAR = "status_bar"

        private fun ensurePrefsInitialized(context: Context) {
            try {
                PrefsBridge.getPrefs()
            } catch (_: IllegalStateException) {
                PrefsBridge.init(context.applicationContext)
            }
        }

        private fun lyricTypeToName(code: Int): String =
            if (code == RootConstants.LYRIC_TYPE_STATUS_BAR) SCOPE_STATUS_BAR else SCOPE_SUPER_ISLAND

        private fun parseLyricType(value: String): Int = when (value.trim().lowercase()) {
            SCOPE_SUPER_ISLAND -> RootConstants.LYRIC_TYPE_SUPER_ISLAND
            SCOPE_STATUS_BAR -> RootConstants.LYRIC_TYPE_STATUS_BAR
            else -> throw AppFunctionInvalidArgumentException(
                "lyricType must be \"super_island\" or \"status_bar\"."
            )
        }

        private fun parseHookLyricSource(value: String): String = when (value.trim().lowercase()) {
            "lyricon" -> "lyricon"
            "superlyric" -> "superlyric"
            "lyricinfo" -> "lyricinfo"
            else -> throw AppFunctionInvalidArgumentException(
                "source must be \"lyricon\", \"superlyric\", or \"lyricinfo\"."
            )
        }

        private fun placeholderFormatToName(code: Int): String = when (code) {
            RootConstants.PLACEHOLDER_FORMAT_NONE -> "none"
            RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST -> "title_artist"
            RootConstants.PLACEHOLDER_FORMAT_TITLE -> "title"
            RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN -> "countdown"
            RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN_AMLL -> "countdown_amll"
            else -> "countdown"
        }

        private fun parsePlaceholderFormat(value: String): Int = when (value.trim().lowercase()) {
            "none" -> RootConstants.PLACEHOLDER_FORMAT_NONE
            "title_artist" -> RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST
            "title" -> RootConstants.PLACEHOLDER_FORMAT_TITLE
            "countdown" -> RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN
            "countdown_amll" -> RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN_AMLL
            else -> throw AppFunctionInvalidArgumentException(
                "placeholderFormat must be one of: none, title_artist, title, countdown, countdown_amll."
            )
        }

        private fun noLyricsBehaviorToName(code: Int): String = when (code) {
            RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP -> "keep"
            RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO -> "music_info"
            RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_RESTORE_DEFAULT -> "restore_default"
            else -> "keep"
        }

        private fun parseNoLyricsBehavior(value: String): Int = when (value.trim().lowercase()) {
            "keep" -> RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP
            "music_info" -> RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO
            "restore_default" -> RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_RESTORE_DEFAULT
            else -> throw AppFunctionInvalidArgumentException(
                "noLyricsBehavior must be one of: keep, music_info, restore_default."
            )
        }

        private fun textColorStyleToName(code: Int): String = when (code) {
            RootConstants.TEXT_COLOR_STYLE_DEFAULT -> "default"
            RootConstants.TEXT_COLOR_STYLE_COVER_COLOR -> "cover_color"
            RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT -> "cover_gradient"
            RootConstants.TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR -> "follow_status_bar"
            else -> "default"
        }

        private fun parseTextColorStyle(value: String): Int = when (value.trim().lowercase()) {
            "default" -> RootConstants.TEXT_COLOR_STYLE_DEFAULT
            "cover_color" -> RootConstants.TEXT_COLOR_STYLE_COVER_COLOR
            "cover_gradient" -> RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT
            "follow_status_bar" -> RootConstants.TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR
            else -> throw AppFunctionInvalidArgumentException(
                "textColorStyle must be one of: default, cover_color, cover_gradient, follow_status_bar."
            )
        }

        private fun wordEffectToName(code: Int): String = when (code) {
            RootConstants.WORD_EFFECT_REVEAL -> "reveal"
            else -> "highlight"
        }

        private fun parseWordEffect(value: String): Int = when (value.trim().lowercase()) {
            "highlight" -> RootConstants.WORD_EFFECT_HIGHLIGHT
            "reveal" -> RootConstants.WORD_EFFECT_REVEAL
            else -> throw AppFunctionInvalidArgumentException(
                "wordEffect must be \"highlight\" or \"reveal\"."
            )
        }

        private fun clockHideBehaviorToName(code: Int): String = when (code) {
            RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_NONE -> "none"
            RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHILE_PLAYING -> "while_playing"
            RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHEN_ISLAND_PRESENT -> "when_island_present"
            else -> "while_playing"
        }

        private fun parseClockHideBehavior(value: String): Int = when (value.trim().lowercase()) {
            "none" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_NONE
            "while_playing" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHILE_PLAYING
            "when_island_present" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHEN_ISLAND_PRESENT
            else -> throw AppFunctionInvalidArgumentException(
                "statusBarClockHideBehavior must be one of: none, while_playing, when_island_present."
            )
        }

        private fun notificationIconBehaviorToName(code: Int): String = when (code) {
            RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_NONE -> "none"
            RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_WHILE_PLAYING -> "hide_while_playing"
            RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_MOVE_RIGHT_WHILE_PLAYING -> "move_right_while_playing"
            else -> "hide_while_playing"
        }

        private fun parseNotificationIconBehavior(value: String): Int =
            when (value.trim().lowercase()) {
                "none" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_NONE
                "hide_while_playing" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_WHILE_PLAYING
                "move_right_while_playing" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_MOVE_RIGHT_WHILE_PLAYING
                else -> throw AppFunctionInvalidArgumentException(
                    "statusBarNotificationIconBehavior must be one of: none, hide_while_playing, move_right_while_playing."
                )
            }

        private fun statusBarIconStyleToName(code: Int): String = when (code) {
            RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER -> "music_cover"
            RootConstants.STATUS_BAR_LYRIC_ICON_CIRCLE_COVER -> "circle_cover"
            RootConstants.STATUS_BAR_LYRIC_ICON_ROTATING_COVER -> "rotating_cover"
            RootConstants.STATUS_BAR_LYRIC_ICON_APP -> "app_icon"
            RootConstants.STATUS_BAR_LYRIC_ICON_MONOCHROME -> "monochrome"
            else -> "music_cover"
        }

        private fun parseStatusBarIconStyle(value: String): Int = when (value.trim().lowercase()) {
            "music_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER
            "circle_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_CIRCLE_COVER
            "rotating_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_ROTATING_COVER
            "app_icon" -> RootConstants.STATUS_BAR_LYRIC_ICON_APP
            "monochrome" -> RootConstants.STATUS_BAR_LYRIC_ICON_MONOCHROME
            else -> throw AppFunctionInvalidArgumentException(
                "statusBarIconStyle must be one of: music_cover, circle_cover, rotating_cover, app_icon, monochrome."
            )
        }

        private fun islandWidthModeToName(code: Int): String =
            if (code == RootConstants.ISLAND_WIDTH_MODE_DYNAMIC) "dynamic" else "fixed"

        private fun parseIslandWidthMode(value: String): Int = when (value.trim().lowercase()) {
            "fixed" -> RootConstants.ISLAND_WIDTH_MODE_FIXED
            "dynamic" -> RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
            else -> throw AppFunctionInvalidArgumentException(
                "islandWidthMode must be \"fixed\" or \"dynamic\"."
            )
        }

        private fun islandAlbumCoverStyleToName(code: Int): String = when (code) {
            RootConstants.ISLAND_ALBUM_COVER_STYLE_DEFAULT -> "default"
            RootConstants.ISLAND_ALBUM_COVER_STYLE_CIRCLE -> "circle"
            RootConstants.ISLAND_ALBUM_COVER_STYLE_APP_ICON -> "app_icon"
            RootConstants.ISLAND_ALBUM_COVER_STYLE_ROTATING_CIRCLE -> "rotating_circle"
            RootConstants.ISLAND_ALBUM_COVER_STYLE_HIDDEN -> "hidden"
            RootConstants.ISLAND_ALBUM_COVER_STYLE_MONOCHROME -> "monochrome"
            else -> "default"
        }

        private fun parseIslandAlbumCoverStyle(value: String): Int =
            when (value.trim().lowercase()) {
                "default" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_DEFAULT
                "circle" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_CIRCLE
                "app_icon" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_APP_ICON
                "rotating_circle" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_ROTATING_CIRCLE
                "hidden" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_HIDDEN
                "monochrome" -> RootConstants.ISLAND_ALBUM_COVER_STYLE_MONOCHROME
                else -> throw AppFunctionInvalidArgumentException(
                    "islandAlbumCoverStyle must be one of: default, circle, app_icon, rotating_circle, hidden, monochrome."
                )
            }

        private fun islandMusicWaveStyleToName(code: Int): String = when (code) {
            RootConstants.ISLAND_MUSIC_WAVE_STYLE_DEFAULT -> "default"
            RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_COLOR -> "cover_color"
            RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_GRADIENT -> "cover_gradient"
            RootConstants.ISLAND_MUSIC_WAVE_STYLE_HIDDEN -> "hidden"
            else -> "default"
        }

        private fun parseIslandMusicWaveStyle(value: String): Int =
            when (value.trim().lowercase()) {
                "default" -> RootConstants.ISLAND_MUSIC_WAVE_STYLE_DEFAULT
                "cover_color" -> RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_COLOR
                "cover_gradient" -> RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_GRADIENT
                "hidden" -> RootConstants.ISLAND_MUSIC_WAVE_STYLE_HIDDEN
                else -> throw AppFunctionInvalidArgumentException(
                    "islandMusicWaveStyle must be one of: default, cover_color, cover_gradient, hidden."
                )
            }

        private fun islandLongPressBehaviorToName(code: Int): String = when (code) {
            RootConstants.ISLAND_LONG_PRESS_BEHAVIOR_LYRIC_SHARE -> "lyric_share"
            RootConstants.ISLAND_LONG_PRESS_BEHAVIOR_TOGGLE_PLAYBACK -> "toggle_playback"
            else -> "default"
        }

        private fun parseIslandLongPressBehavior(value: String): Int =
            when (value.trim().lowercase()) {
                "lyric_share" -> RootConstants.ISLAND_LONG_PRESS_BEHAVIOR_LYRIC_SHARE
                "toggle_playback" -> RootConstants.ISLAND_LONG_PRESS_BEHAVIOR_TOGGLE_PLAYBACK
                "default" -> RootConstants.ISLAND_LONG_PRESS_BEHAVIOR_DEFAULT
                else -> throw AppFunctionInvalidArgumentException(
                    "islandLongPressBehavior must be one of: lyric_share, toggle_playback, default."
                )
            }

        private fun islandSwipeBehaviorToName(code: Int): String = when (code) {
            RootConstants.ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH -> "track_switch"
            RootConstants.ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH_REVERSED -> "track_switch_reversed"
            else -> "default"
        }

        private fun parseIslandSwipeBehavior(value: String): Int =
            when (value.trim().lowercase()) {
                "default" -> RootConstants.ISLAND_SWIPE_BEHAVIOR_DEFAULT
                "track_switch" -> RootConstants.ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH
                "track_switch_reversed" -> RootConstants.ISLAND_SWIPE_BEHAVIOR_TRACK_SWITCH_REVERSED
                else -> throw AppFunctionInvalidArgumentException(
                    "islandSwipeBehavior must be one of: default, track_switch, track_switch_reversed."
                )
            }

        private fun mediaCardLayoutToName(code: Int): String = when (code) {
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS -> "ios"
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS -> "coloros"
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI -> "oneui"
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI -> "miui"
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL -> "pixel"
            else -> "system"
        }

        private fun parseMediaCardLayout(value: String): Int = when (value.trim().lowercase()) {
            "system" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
            "ios" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS
            "coloros" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS
            "oneui" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI
            "miui" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI
            "pixel" -> RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
            else -> throw AppFunctionInvalidArgumentException(
                "layoutStyle must be one of: system, ios, coloros, oneui, miui, pixel."
            )
        }

        private fun parseMediaCardBackground(value: String): Int =
            when (value.trim().lowercase()) {
                "default" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT
                "cover_art" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_COVER_ART
                "blurred_cover" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER
                "radial_gradient" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_RADIAL_GRADIENT
                "linear_gradient" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT
                "soft_cover" -> RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER
                else -> throw AppFunctionInvalidArgumentException(
                    "backgroundStyle must be one of: default, cover_art, blurred_cover, radial_gradient, linear_gradient, soft_cover."
                )
            }

        private fun parseMediaCardCover(value: String): Int = when (value.trim().lowercase()) {
            "default" -> RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT
            "circle" -> RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE
            "rotating_circle" -> RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE
            "hidden" -> RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN
            else -> throw AppFunctionInvalidArgumentException(
                "coverStyle must be one of: default, circle, rotating_circle, hidden."
            )
        }

        private fun parseAmbientFlowMode(value: String, isNotification: Boolean): Int =
            when (value.trim().lowercase()) {
                "disabled" -> if (isNotification) {
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
                } else {
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DISABLED
                }
                "default", "dynamic" -> if (isNotification) {
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DYNAMIC
                } else {
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DEFAULT
                }
                "cover_color" -> if (isNotification) {
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR
                } else {
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR
                }
                "custom_full" -> if (isNotification) {
                    RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
                } else {
                    RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
                }
                else -> throw AppFunctionInvalidArgumentException(
                    "ambientFlowMode must be one of: default, dynamic, disabled, cover_color, custom_full."
                )
            }

        private fun parseMediaCardTheme(value: String): Int = when (value.trim().lowercase()) {
            "follow_system" -> RootConstants.MEDIA_CARD_THEME_FOLLOW_SYSTEM
            "always_light" -> RootConstants.MEDIA_CARD_THEME_ALWAYS_LIGHT
            "always_dark" -> RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK
            else -> throw AppFunctionInvalidArgumentException(
                "themeMode must be one of: follow_system, always_light, always_dark."
            )
        }
    }
}
