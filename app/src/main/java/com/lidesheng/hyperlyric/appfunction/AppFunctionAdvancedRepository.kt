// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import android.content.Context
import android.content.SharedPreferences
import androidx.appfunctions.AppFunctionInvalidArgumentException
import com.lidesheng.hyperlyric.common.FloatPreferencePolicy
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.LyricTypePreference
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimSpecCodec
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimationPresets
import com.lidesheng.hyperlyric.root.RootApplication

/**
 * 扩展的 HyperLyric AppFunctions 配置读写网关。
 *
 * 覆盖极客模式、自定义动画 JSON、跑马灯、逐字细节与动效、主/副行颜色、歌词时序、
 * 状态栏/超级岛进阶布局与手势、媒体卡片进阶与控制中心/AOD、非敏感歌词增强进阶、
 * Lyricon 延迟以及非 Root 通知型歌词（`ServiceConstants`）。
 *
 * 明确排除：AI API Key、AI Base URL、System Prompt、AMLL Base URL、
 * 自定义媒体布局编辑器 JSON 以及除极客模式外的 App 界面设置。
 */
internal class AppFunctionAdvancedRepository(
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
) {
    // region 极客模式与 Lyricon 延迟

    suspend fun setGeekModeEnabled(
        enabled: Boolean,
        disableBehavior: String = "keep_inactive",
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        if (enabled) {
            prefs.edit()
                .putBoolean(UIConstants.KEY_GEEK_MODE, true)
                .putBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, true)
                .apply()
            return finalizeUpdate(listOf("geekModeEnabled=true", "geekSettingsActive=true"))
        }

        val normalizedBehavior = disableBehavior.trim().lowercase().ifEmpty { "keep_inactive" }
        return when (normalizedBehavior) {
            "keep_active" -> {
                prefs.edit()
                    .putBoolean(UIConstants.KEY_GEEK_MODE, false)
                    .putBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, true)
                    .apply()
                finalizeUpdate(listOf("geekModeEnabled=false", "geekSettingsActive=true"))
            }
            "keep_inactive" -> {
                prefs.edit()
                    .putBoolean(UIConstants.KEY_GEEK_MODE, false)
                    .putBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, false)
                    .apply()
                finalizeUpdate(listOf("geekModeEnabled=false", "geekSettingsActive=false"))
            }
            "reset" -> {
                GeekModePolicy.resetSettings(prefs)
                prefs.edit()
                    .putBoolean(UIConstants.KEY_GEEK_MODE, false)
                    .putBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, true)
                    .apply()
                finalizeUpdate(listOf("geekModeEnabled=false", "geekSettingsReset", "geekSettingsActive=true"))
            }
            else -> throw AppFunctionInvalidArgumentException(
                "disableBehavior 必须为 keep_inactive、keep_active 或 reset。"
            )
        }
    }

    suspend fun setLyriconProviderDelay(providerPackage: String, delayMs: Int): ConfigUpdateResult {
        val pkg = providerPackage.trim()
        if (pkg.isEmpty() || pkg.length > 128) {
            throw AppFunctionInvalidArgumentException("providerPackage 必须为 1～128 个非空字符。")
        }
        val normalizedDelay = delayMs.coerceIn(
            RootConstants.MIN_HOOK_LYRICON_PROVIDER_DELAY,
            RootConstants.MAX_HOOK_LYRICON_PROVIDER_DELAY
        )
        val prefs = prefsProvider()
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + pkg, normalizedDelay)
            .apply()
        return finalizeUpdate(
            appliedFields = listOf("lyriconProviderDelay:$pkg=$normalizedDelay"),
            touchedGeekFields = listOf("lyriconProviderDelay"),
        )
    }

    // endregion

    // region 动画、自定义动画 JSON 与跑马灯

    fun listCustomLyricAnimations(): CustomLyricAnimationsResult {
        val prefs = prefsProvider()
        val draftRaw = prefs.getString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, null)
            ?.takeIf { it.isNotBlank() }
        val saved = LyricAnimSpecCodec.decodeList(
            prefs.getString(RootConstants.KEY_HOOK_ANIM_USER_LIST, null)
        ).map { spec ->
            CustomLyricAnimationItem(
                id = spec.id,
                name = spec.name,
                json = LyricAnimSpecCodec.encode(spec)
            )
        }
        return CustomLyricAnimationsResult(
            animEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_ENABLE,
                RootConstants.DEFAULT_HOOK_ANIM_ENABLE
            ),
            activeAnimId = prefs.getString(
                RootConstants.KEY_HOOK_ANIM_ID,
                RootConstants.DEFAULT_HOOK_ANIM_ID
            ) ?: RootConstants.DEFAULT_HOOK_ANIM_ID,
            customDraftEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
                RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED
            ),
            customDraftJson = draftRaw,
            presetIds = LyricAnimationPresets.ids,
            savedAnimations = saved,
        )
    }

    suspend fun updateLyricAnimationSettings(
        animEnabled: Boolean? = null,
        animId: String? = null,
        animSpeedRate: Int? = null,
        customEnabled: Boolean? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        animEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, it)
            applied += "animEnabled"
        }
        animId?.let {
            val trimmed = it.trim()
            if (trimmed.isEmpty()) {
                throw AppFunctionInvalidArgumentException("animId 不能为空。")
            }
            val isPreset = LyricAnimationPresets.getById(trimmed) != null
            val isUser = LyricAnimSpecCodec.isUserId(trimmed)
            if (!isPreset && !isUser) {
                throw AppFunctionInvalidArgumentException(
                    "animId 必须是内置预设（${LyricAnimationPresets.ids.joinToString(", ")}）或以 user: 开头的自定义动画 ID。"
                )
            }
            editor.putString(RootConstants.KEY_HOOK_ANIM_ID, trimmed)
            applied += "animId"
        }
        animSpeedRate?.let {
            if (it !in RootConstants.HOOK_ANIM_SPEED_RATES) {
                throw AppFunctionInvalidArgumentException(
                    "animSpeedRate 必须为以下值之一：${RootConstants.HOOK_ANIM_SPEED_RATES.joinToString(", ")}。"
                )
            }
            editor.putInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, it)
            applied += "animSpeedRate"
        }
        customEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, it)
            applied += "customEnabled"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val touchedGeek = applied.filter {
            it == "customEnabled" || (it == "animId" && animId?.startsWith("user:") == true)
        }
        return finalizeUpdate(applied, touchedGeek)
    }

    suspend fun applyCustomLyricAnimation(
        animationJson: String,
        enableAnimation: Boolean = true,
        saveToList: Boolean = false,
        activateSaved: Boolean = false,
    ): ApplyCustomAnimationResult {
        val decoded = LyricAnimSpecCodec.decode(animationJson)
            ?: throw AppFunctionInvalidArgumentException(
                "animationJson 无法解析，必须为包含 out 和 in 对象的合法 JSON。"
            )
        val spec = decoded.let {
            if (saveToList && !LyricAnimSpecCodec.isUserId(it.id)) {
                it.copy(id = LyricAnimSpecCodec.newUserId())
            } else {
                it
            }
        }.clamped()
        val encoded = LyricAnimSpecCodec.encode(spec)

        val prefs = prefsProvider()
        val editor = prefs.edit()
        editor.putString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, encoded)
        editor.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, !activateSaved)
        if (enableAnimation) {
            editor.putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, true)
        }

        var actuallySaved = false
        if (saveToList) {
            val currentList = LyricAnimSpecCodec.decodeList(
                prefs.getString(RootConstants.KEY_HOOK_ANIM_USER_LIST, null)
            ).toMutableList()
            val existingIndex = currentList.indexOfFirst { it.id == spec.id }
            if (existingIndex >= 0) {
                currentList[existingIndex] = spec
            } else {
                if (currentList.size >= LyricAnimSpecCodec.MAX_USER_ANIMATIONS) {
                    currentList.removeAt(0)
                }
                currentList.add(spec)
            }
            editor.putString(
                RootConstants.KEY_HOOK_ANIM_USER_LIST,
                LyricAnimSpecCodec.encodeList(currentList)
            )
            if (activateSaved) {
                editor.putString(RootConstants.KEY_HOOK_ANIM_ID, spec.id)
                editor.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, false)
            }
            actuallySaved = true
        }
        editor.apply()

        val synced = syncToXposedAction()
        val geekInactiveHint = if (!GeekModePolicy.isActive(prefs)) {
            " 注意：当前极客模式配置未生效（geekSettingsActive=false），需调用 setGeekModeEnabled(enabled=true) 或在关闭时选择 keep_active 才会应用。"
        } else {
            ""
        }
        return ApplyCustomAnimationResult(
            animationId = spec.id,
            animationName = spec.name,
            normalizedJson = encoded,
            savedToList = actuallySaved,
            syncedToXposed = synced,
            message = if (synced) {
                "已应用自定义歌词动画「${spec.name}」并同步到 Xposed 远程偏好。$geekInactiveHint"
            } else {
                "已将自定义歌词动画「${spec.name}」写入本地；当前 Xposed 远程服务未连接。$geekInactiveHint"
            }
        )
    }

    suspend fun updateMarqueeSettings(
        lyricEnabled: Boolean? = null,
        lyricSpeed: Int? = null,
        lyricDelayMs: Int? = null,
        lyricLoopDelayMs: Int? = null,
        lyricInfinite: Boolean? = null,
        lyricStopAtEnd: Boolean? = null,
        metadataEnabled: Boolean? = null,
        metadataSpeed: Int? = null,
        metadataDelayMs: Int? = null,
        metadataLoopDelayMs: Int? = null,
        metadataInfinite: Boolean? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        lyricEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_MARQUEE_MODE, it)
            applied += "lyricEnabled"
        }
        lyricSpeed?.let {
            requireRange(it, 1, 200, "lyricSpeed")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_SPEED, it)
            applied += "lyricSpeed"
        }
        lyricDelayMs?.let {
            requireRange(it, 0, 20000, "lyricDelayMs")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_DELAY, it)
            applied += "lyricDelayMs"
        }
        lyricLoopDelayMs?.let {
            requireRange(it, 0, 20000, "lyricLoopDelayMs")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY, it)
            applied += "lyricLoopDelayMs"
        }
        lyricInfinite?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_MARQUEE_INFINITE, it)
            applied += "lyricInfinite"
        }
        lyricStopAtEnd?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_MARQUEE_STOP_END, it)
            applied += "lyricStopAtEnd"
        }
        metadataEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE, it)
            applied += "metadataEnabled"
        }
        metadataSpeed?.let {
            requireRange(it, 1, 200, "metadataSpeed")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED, it)
            applied += "metadataSpeed"
        }
        metadataDelayMs?.let {
            requireRange(it, 0, 20000, "metadataDelayMs")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY, it)
            applied += "metadataDelayMs"
        }
        metadataLoopDelayMs?.let {
            requireRange(it, 0, 20000, "metadataLoopDelayMs")
            editor.putInt(RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY, it)
            applied += "metadataLoopDelayMs"
        }
        metadataInfinite?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE, it)
            applied += "metadataInfinite"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        return finalizeUpdate(applied)
    }

    // endregion

    // region 歌词高级内容/时序、逐字细节与动效

    suspend fun updateLyricTimingAndAdvancedContent(
        onlySecondary: Boolean? = null,
        swapSecondary: Boolean? = null,
        secondaryOrder: String? = null,
        autoDuet: Boolean? = null,
        lyricPreview: Boolean? = null,
        disableBuiltinLyriconCentral: Boolean? = null,
        tailTimeoutBehavior: String? = null,
        tailTimeoutDelaySeconds: Int? = null,
        placeholderMinDurationSeconds: Int? = null,
        longInterludeMinGapSeconds: Int? = null,
        lyricMode: Int? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        onlySecondary?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ONLY_SECONDARY, it)
            applied += "onlySecondary"
        }
        swapSecondary?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_SWAP_SECONDARY, it)
            applied += "swapSecondary"
        }
        secondaryOrder?.let {
            val allowed = setOf("background_vocal", "overlapping_line", "translation", "next_line", "roma")
            val parts = it.split(",").map { part -> part.trim() }.filter { part -> part.isNotEmpty() }
            if (parts.isEmpty() || parts.any { part -> part !in allowed }) {
                throw AppFunctionInvalidArgumentException(
                    "secondaryOrder 仅支持逗号分隔的：${allowed.joinToString(", ")}。"
                )
            }
            editor.putString(RootConstants.KEY_HOOK_LYRIC_SECONDARY_ORDER, parts.distinct().joinToString(","))
            applied += "secondaryOrder"
        }
        autoDuet?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_AUTO_DUET, it)
            applied += "autoDuet"
        }
        lyricPreview?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_LYRIC_PREVIEW, it)
            applied += "lyricPreview"
        }
        disableBuiltinLyriconCentral?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL, it)
            applied += "disableBuiltinLyriconCentral"
        }
        tailTimeoutBehavior?.let {
            val code = when (it.trim().lowercase()) {
                "keep" -> RootConstants.TAIL_TIMEOUT_BEHAVIOR_KEEP
                "music_info" -> RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO
                "restore_default" -> RootConstants.TAIL_TIMEOUT_BEHAVIOR_RESTORE_DEFAULT
                else -> throw AppFunctionInvalidArgumentException(
                    "tailTimeoutBehavior 必须为 keep、music_info 或 restore_default。"
                )
            }
            editor.putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR, code)
            applied += "tailTimeoutBehavior"
        }
        tailTimeoutDelaySeconds?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
                RootConstants.normalizeTailTimeoutDelaySeconds(it)
            )
            applied += "tailTimeoutDelaySeconds"
        }
        placeholderMinDurationSeconds?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
                RootConstants.normalizePlaceholderMinDurationSeconds(it)
            )
            applied += "placeholderMinDurationSeconds"
        }
        longInterludeMinGapSeconds?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
                RootConstants.normalizeLongInterludeMinGapSeconds(it)
            )
            applied += "longInterludeMinGapSeconds"
        }
        lyricMode?.let {
            requireRange(it, 0, 5, "lyricMode")
            editor.putInt(RootConstants.KEY_HOOK_LYRIC_MODE, it)
            applied += "lyricMode"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val geekKeys = setOf(
            "onlySecondary",
            "swapSecondary",
            "tailTimeoutDelaySeconds",
            "placeholderMinDurationSeconds",
            "longInterludeMinGapSeconds",
        )
        return finalizeUpdate(applied, applied.filter { it in geekKeys })
    }

    suspend fun updateWordEffectAndMotionSettings(
        wordEffect: String? = null,
        wordRevealAnimation: Int? = null,
        wordRevealSpeedRate: Int? = null,
        syllableRelative: Boolean? = null,
        syllableHighlight: Boolean? = null,
        syllableLineDisplay: Boolean? = null,
        unsungOpacity: Float? = null,
        sungOpacity: Float? = null,
        wordMotionEnabled: Boolean? = null,
        cjkLift: Float? = null,
        cjkWave: Float? = null,
        latinByCharacter: Boolean? = null,
        latinLift: Float? = null,
        latinWave: Float? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        wordEffect?.let {
            val code = when (it.trim().lowercase()) {
                "highlight" -> RootConstants.WORD_EFFECT_HIGHLIGHT
                "reveal" -> RootConstants.WORD_EFFECT_REVEAL
                else -> throw AppFunctionInvalidArgumentException("wordEffect 必须为 highlight 或 reveal。")
            }
            editor.putInt(RootConstants.KEY_HOOK_WORD_EFFECT, code)
            applied += "wordEffect"
        }
        wordRevealAnimation?.let {
            requireRange(it, 0, 10, "wordRevealAnimation")
            editor.putInt(RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION, it)
            applied += "wordRevealAnimation"
        }
        wordRevealSpeedRate?.let {
            if (it !in RootConstants.HOOK_WORD_REVEAL_SPEED_RATES) {
                throw AppFunctionInvalidArgumentException(
                    "wordRevealSpeedRate 必须为以下值之一：${RootConstants.HOOK_WORD_REVEAL_SPEED_RATES.joinToString(", ")}。"
                )
            }
            editor.putInt(RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE, it)
            applied += "wordRevealSpeedRate"
        }
        syllableRelative?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_SYLLABLE_RELATIVE, it)
            applied += "syllableRelative"
        }
        syllableHighlight?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_SYLLABLE_HIGHLIGHT, it)
            applied += "syllableHighlight"
        }
        syllableLineDisplay?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_SYLLABLE_LINE_DISPLAY, it)
            applied += "syllableLineDisplay"
        }
        unsungOpacity?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY, it)
            applied += "unsungOpacity"
        }
        sungOpacity?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY, it)
            applied += "sungOpacity"
        }
        wordMotionEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_WORD_MOTION_ENABLED, it)
            applied += "wordMotionEnabled"
        }
        cjkLift?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT, it)
            applied += "cjkLift"
        }
        cjkWave?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE, it)
            applied += "cjkWave"
        }
        latinByCharacter?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER, it)
            applied += "latinByCharacter"
        }
        latinLift?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT, it)
            applied += "latinLift"
        }
        latinWave?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE, it)
            applied += "latinWave"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val geekKeys = setOf("unsungOpacity", "sungOpacity", "cjkLift", "cjkWave", "latinLift", "latinWave")
        return finalizeUpdate(applied, applied.filter { it in geekKeys })
    }

    // endregion

    // region 高级排版、对齐、字体与主/副行颜色

    suspend fun updateLyricTypographyExtras(
        target: String = "current",
        textSizeRatio: Float? = null,
        fadingEdgeLength: Int? = null,
        narrowLatinFont: Boolean? = null,
        customFontPath: String? = null,
        lyricAlignment: String? = null,
        musicInfoAlignment: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val scopedPrefs = resolveScopedPrefs(target, prefs)
        val scopedEditor = scopedPrefs.edit()
        val rootEditor = prefs.edit()
        val applied = mutableListOf<String>()

        textSizeRatio?.let {
            val storedKey = StatusBarLyricPreferences.resolveStoredKey(
                scopedPrefs,
                RootConstants.KEY_HOOK_TEXT_SIZE_RATIO
            )
            val normalized = FloatPreferencePolicy.normalizeStoredFloat(storedKey, it) ?: it
            scopedEditor.putFloat(RootConstants.KEY_HOOK_TEXT_SIZE_RATIO, normalized)
            applied += "textSizeRatio"
        }
        fadingEdgeLength?.let {
            requireRange(it, 0, 100, "fadingEdgeLength")
            scopedEditor.putInt(RootConstants.KEY_HOOK_FADING_EDGE_LENGTH, it)
            applied += "fadingEdgeLength"
        }
        narrowLatinFont?.let {
            scopedEditor.putBoolean(RootConstants.KEY_HOOK_NARROW_LATIN_FONT, it)
            applied += "narrowLatinFont"
        }
        customFontPath?.let {
            scopedEditor.putString(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH, it.trim())
            applied += "customFontPath"
        }
        lyricAlignment?.let {
            rootEditor.putInt(RootConstants.KEY_HOOK_LYRIC_ALIGNMENT, parseAlignment(it))
            applied += "lyricAlignment"
        }
        musicInfoAlignment?.let {
            rootEditor.putInt(RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT, parseAlignment(it))
            applied += "musicInfoAlignment"
        }

        if (applied.isEmpty()) return emptyResult()
        scopedEditor.apply()
        rootEditor.apply()
        return finalizeUpdate(applied)
    }

    suspend fun updateLyricLineColorSettings(
        target: String = "current",
        adaptiveBackgroundTone: Boolean? = null,
        primaryColorStyle: String? = null,
        secondaryColorStyle: String? = null,
        primaryDarkBgColor: Int? = null,
        primaryLightBgColor: Int? = null,
        secondaryDarkBgColor: Int? = null,
        secondaryLightBgColor: Int? = null,
        primaryDarkBgOpacity: Float? = null,
        primaryLightBgOpacity: Float? = null,
        secondaryDarkBgOpacity: Float? = null,
        secondaryLightBgOpacity: Float? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val scopedPrefs = resolveScopedPrefs(target, prefs)
        val scopedEditor = scopedPrefs.edit()
        val rootEditor = prefs.edit()
        val applied = mutableListOf<String>()

        adaptiveBackgroundTone?.let {
            rootEditor.putBoolean(RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE, it)
            applied += "adaptiveBackgroundTone"
        }
        primaryColorStyle?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE, parseLineColorStyle(it))
            applied += "primaryColorStyle"
        }
        secondaryColorStyle?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE, parseLineColorStyle(it))
            applied += "secondaryColorStyle"
        }
        primaryDarkBgColor?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG, it)
            applied += "primaryDarkBgColor"
        }
        primaryLightBgColor?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG, it)
            applied += "primaryLightBgColor"
        }
        secondaryDarkBgColor?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG, it)
            applied += "secondaryDarkBgColor"
        }
        secondaryLightBgColor?.let {
            scopedEditor.putInt(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG, it)
            applied += "secondaryLightBgColor"
        }
        primaryDarkBgOpacity?.let {
            putScopedFloat(scopedPrefs, scopedEditor, RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG, it)
            applied += "primaryDarkBgOpacity"
        }
        primaryLightBgOpacity?.let {
            putScopedFloat(scopedPrefs, scopedEditor, RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG, it)
            applied += "primaryLightBgOpacity"
        }
        secondaryDarkBgOpacity?.let {
            putScopedFloat(scopedPrefs, scopedEditor, RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG, it)
            applied += "secondaryDarkBgOpacity"
        }
        secondaryLightBgOpacity?.let {
            putScopedFloat(scopedPrefs, scopedEditor, RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG, it)
            applied += "secondaryLightBgOpacity"
        }

        if (applied.isEmpty()) return emptyResult()
        scopedEditor.apply()
        rootEditor.apply()
        return finalizeUpdate(applied, applied)
    }

    // endregion

    // region 状态栏进阶 & 超级岛进阶

    suspend fun updateStatusBarLyricSettings(
        insertionOrder: String? = null,
        contentMode: String? = null,
        musicInfoTopLine: Boolean? = null,
        swapMusicInfoLyricStyle: Boolean? = null,
        portraitMaxWidthDp: Int? = null,
        landscapeMaxWidthDp: Int? = null,
        paddingLeftDp: Float? = null,
        paddingRightDp: Float? = null,
        adjustForIsland: Boolean? = null,
        hideOnLockScreen: Boolean? = null,
        clockHideBehavior: String? = null,
        notificationIconBehavior: String? = null,
        islandHideBehavior: String? = null,
        iconEnabled: Boolean? = null,
        iconStyle: String? = null,
        iconOrder: String? = null,
        iconSizeDp: Int? = null,
        iconSpacingDp: Int? = null,
        gestureEnabled: Boolean? = null,
        gestureHapticFeedback: Boolean? = null,
        doubleTapAction: String? = null,
        longPressAction: String? = null,
        swipeLeftAction: String? = null,
        swipeRightAction: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        insertionOrder?.let {
            val code = when (it.trim().lowercase()) {
                "before_clock" -> RootConstants.STATUS_BAR_LYRIC_INSERTION_BEFORE_CLOCK
                "after_clock" -> RootConstants.STATUS_BAR_LYRIC_INSERTION_AFTER_CLOCK
                else -> throw AppFunctionInvalidArgumentException("insertionOrder 必须为 before_clock 或 after_clock。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER, code)
            applied += "insertionOrder"
        }
        contentMode?.let {
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE, parseContentMode(it))
            applied += "contentMode"
        }
        musicInfoTopLine?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE, it)
            applied += "musicInfoTopLine"
        }
        swapMusicInfoLyricStyle?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE, it)
            applied += "swapMusicInfoLyricStyle"
        }
        portraitMaxWidthDp?.let {
            requireRange(it, 0, RootConstants.STATUS_BAR_LYRIC_PORTRAIT_MAX_WIDTH_DP, "portraitMaxWidthDp")
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH, it)
            applied += "portraitMaxWidthDp"
        }
        landscapeMaxWidthDp?.let {
            requireRange(it, 0, RootConstants.STATUS_BAR_LYRIC_LANDSCAPE_MAX_WIDTH_DP, "landscapeMaxWidthDp")
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH, it)
            applied += "landscapeMaxWidthDp"
        }
        paddingLeftDp?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP, it)
            applied += "paddingLeftDp"
        }
        paddingRightDp?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP, it)
            applied += "paddingRightDp"
        }
        adjustForIsland?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND, it)
            applied += "adjustForIsland"
        }
        hideOnLockScreen?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN, it)
            applied += "hideOnLockScreen"
        }
        clockHideBehavior?.let {
            val code = when (it.trim().lowercase()) {
                "none" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_NONE
                "while_playing" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHILE_PLAYING
                "when_island_present" -> RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHEN_ISLAND_PRESENT
                else -> throw AppFunctionInvalidArgumentException("clockHideBehavior 必须为 none、while_playing 或 when_island_present。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR, code)
            applied += "clockHideBehavior"
        }
        notificationIconBehavior?.let {
            val code = when (it.trim().lowercase()) {
                "none" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_NONE
                "hide_while_playing" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_WHILE_PLAYING
                "move_right_while_playing" -> RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_MOVE_RIGHT_WHILE_PLAYING
                else -> throw AppFunctionInvalidArgumentException("notificationIconBehavior 必须为 none、hide_while_playing 或 move_right_while_playing。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR, code)
            applied += "notificationIconBehavior"
        }
        islandHideBehavior?.let {
            val code = when (it.trim().lowercase()) {
                "none" -> RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_NONE
                "while_playing" -> RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_WHILE_PLAYING
                "always" -> RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_ALWAYS
                else -> throw AppFunctionInvalidArgumentException("islandHideBehavior 必须为 none、while_playing 或 always。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR, code)
            applied += "islandHideBehavior"
        }
        iconEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED, it)
            applied += "iconEnabled"
        }
        iconStyle?.let {
            val code = when (it.trim().lowercase()) {
                "music_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER
                "circle_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_CIRCLE_COVER
                "rotating_cover" -> RootConstants.STATUS_BAR_LYRIC_ICON_ROTATING_COVER
                "app_icon" -> RootConstants.STATUS_BAR_LYRIC_ICON_APP
                "monochrome" -> RootConstants.STATUS_BAR_LYRIC_ICON_MONOCHROME
                else -> throw AppFunctionInvalidArgumentException("iconStyle 无效。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE, code)
            applied += "iconStyle"
        }
        iconOrder?.let {
            val code = when (it.trim().lowercase()) {
                "before_lyric" -> RootConstants.STATUS_BAR_LYRIC_ICON_BEFORE_LYRIC
                "after_lyric" -> RootConstants.STATUS_BAR_LYRIC_ICON_AFTER_LYRIC
                else -> throw AppFunctionInvalidArgumentException("iconOrder 必须为 before_lyric 或 after_lyric。")
            }
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER, code)
            applied += "iconOrder"
        }
        iconSizeDp?.let {
            requireRange(
                it,
                RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SIZE_DP,
                RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SIZE_DP,
                "iconSizeDp"
            )
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP, it)
            applied += "iconSizeDp"
        }
        iconSpacingDp?.let {
            requireRange(
                it,
                RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SPACING_DP,
                RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SPACING_DP,
                "iconSpacingDp"
            )
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP, it)
            applied += "iconSpacingDp"
        }
        gestureEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED, it)
            applied += "gestureEnabled"
        }
        gestureHapticFeedback?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK, it)
            applied += "gestureHapticFeedback"
        }
        doubleTapAction?.let {
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION, parseStatusBarTapAction(it))
            applied += "doubleTapAction"
        }
        longPressAction?.let {
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION, parseStatusBarTapAction(it))
            applied += "longPressAction"
        }
        swipeLeftAction?.let {
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION, parseStatusBarSwipeAction(it))
            applied += "swipeLeftAction"
        }
        swipeRightAction?.let {
            editor.putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION, parseStatusBarSwipeAction(it))
            applied += "swipeRightAction"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val geekKeys = setOf(
            "insertionOrder",
            "contentMode",
            "paddingLeftDp",
            "paddingRightDp",
            "iconOrder",
            "iconSpacingDp",
        )
        return finalizeUpdate(applied, applied.filter { it in geekKeys })
    }

    suspend fun updateSuperIslandSettings(
        contentLeft: String? = null,
        contentRight: String? = null,
        musicInfoFirstLine: String? = null,
        musicInfoSecondLine: String? = null,
        musicInfoSeparator: String? = null,
        musicInfoHideTitleAlias: Boolean? = null,
        leftPaddingLeft: Int? = null,
        leftPaddingRight: Int? = null,
        rightPaddingLeft: Int? = null,
        rightPaddingRight: Int? = null,
        rightContentMaxWidth: Int? = null,
        widthMode: String? = null,
        dynamicMinWidthDp: Int? = null,
        dynamicMaxWidthDp: Int? = null,
        dynamicWidthBasis: String? = null,
        disableWidthLimit: Boolean? = null,
        swipeThresholdDp: Int? = null,
        modificationScope: String? = null,
        progressStyle: Int? = null,
        progressGlow: Boolean? = null,
        glowColorMode: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        contentLeft?.let {
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_CONTENT_LEFT, parseContentMode(it))
            applied += "contentLeft"
        }
        contentRight?.let {
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_CONTENT_RIGHT, parseContentMode(it))
            applied += "contentRight"
        }
        musicInfoFirstLine?.let {
            editor.putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE, it.trim())
            applied += "musicInfoFirstLine"
        }
        musicInfoSecondLine?.let {
            editor.putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE, it.trim())
            applied += "musicInfoSecondLine"
        }
        musicInfoSeparator?.let {
            editor.putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SEPARATOR, it.trim())
            applied += "musicInfoSeparator"
        }
        musicInfoHideTitleAlias?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS, it)
            applied += "musicInfoHideTitleAlias"
        }
        leftPaddingLeft?.let {
            requireRange(it, -32, 64, "leftPaddingLeft")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_LEFT, it)
            applied += "leftPaddingLeft"
        }
        leftPaddingRight?.let {
            requireRange(it, -32, 64, "leftPaddingRight")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT, it)
            applied += "leftPaddingRight"
        }
        rightPaddingLeft?.let {
            requireRange(it, -32, 64, "rightPaddingLeft")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT, it)
            applied += "rightPaddingLeft"
        }
        rightPaddingRight?.let {
            requireRange(it, -32, 64, "rightPaddingRight")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT, it)
            applied += "rightPaddingRight"
        }
        rightContentMaxWidth?.let {
            requireRange(it, 22, 170, "rightContentMaxWidth")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH, it)
            applied += "rightContentMaxWidth"
        }
        widthMode?.let {
            val code = when (it.trim().lowercase()) {
                "fixed" -> RootConstants.ISLAND_WIDTH_MODE_FIXED
                "dynamic" -> RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
                else -> throw AppFunctionInvalidArgumentException("widthMode 必须为 fixed 或 dynamic。")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE, code)
            applied += "widthMode"
        }
        dynamicMinWidthDp?.let {
            requireRange(it, 22, 170, "dynamicMinWidthDp")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH, it)
            applied += "dynamicMinWidthDp"
        }
        dynamicMaxWidthDp?.let {
            requireRange(it, 22, 170, "dynamicMaxWidthDp")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH, it)
            applied += "dynamicMaxWidthDp"
        }
        dynamicWidthBasis?.let {
            val code = when (it.trim().lowercase()) {
                "all" -> RootConstants.ISLAND_DYNAMIC_WIDTH_BASIS_ALL
                "lyric_only" -> RootConstants.ISLAND_DYNAMIC_WIDTH_BASIS_LYRIC_ONLY
                else -> throw AppFunctionInvalidArgumentException("dynamicWidthBasis 必须为 all 或 lyric_only。")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS, code)
            applied += "dynamicWidthBasis"
        }
        disableWidthLimit?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ISLAND_DISABLE_WIDTH_LIMIT, it)
            applied += "disableWidthLimit"
        }
        swipeThresholdDp?.let {
            requireRange(
                it,
                RootConstants.MIN_HOOK_ISLAND_SWIPE_THRESHOLD_DP,
                RootConstants.MAX_HOOK_ISLAND_SWIPE_THRESHOLD_DP,
                "swipeThresholdDp"
            )
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_SWIPE_THRESHOLD_DP, it)
            applied += "swipeThresholdDp"
        }
        modificationScope?.let {
            val code = when (it.trim().lowercase()) {
                "all_media" -> RootConstants.ISLAND_MODIFICATION_SCOPE_ALL_MEDIA
                "injected_lyric" -> RootConstants.ISLAND_MODIFICATION_SCOPE_INJECTED_LYRIC
                else -> throw AppFunctionInvalidArgumentException("modificationScope 必须为 all_media 或 injected_lyric。")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_MODIFICATION_SCOPE, code)
            applied += "modificationScope"
        }
        progressStyle?.let {
            requireRange(it, 0, 6, "progressStyle")
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_PROGRESS_STYLE, it)
            applied += "progressStyle"
        }
        progressGlow?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_ISLAND_PROGRESS_GLOW, it)
            applied += "progressGlow"
        }
        glowColorMode?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.ISLAND_GLOW_COLOR_MODE_DEFAULT
                "cover" -> RootConstants.ISLAND_GLOW_COLOR_MODE_COVER
                "cover_gradient" -> RootConstants.ISLAND_GLOW_COLOR_MODE_COVER_GRADIENT
                else -> throw AppFunctionInvalidArgumentException("glowColorMode 必须为 default、cover 或 cover_gradient。")
            }
            editor.putInt(RootConstants.KEY_HOOK_ISLAND_GLOW_COLOR_MODE, code)
            applied += "glowColorMode"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val geekKeys = setOf(
            "musicInfoSeparator",
            "musicInfoHideTitleAlias",
            "leftPaddingLeft",
            "leftPaddingRight",
            "rightPaddingLeft",
            "rightPaddingRight",
            "dynamicWidthBasis",
        )
        return finalizeUpdate(applied, applied.filter { it in geekKeys })
    }

    // endregion

    // region 媒体卡片进阶、控制中心与 AOD

    suspend fun updateMediaCardDetailSettings(
        target: String,
        removeAmbientFlowOnPause: Boolean? = null,
        hideCoverSource: Boolean? = null,
        hideCoverShadow: Boolean? = null,
        disableCoverFlip: Boolean? = null,
        hideDeviceSwitch: Boolean? = null,
        hideCustomActions: Boolean? = null,
        progressStyle: String? = null,
        progressHeadGlow: Boolean? = null,
        thumbStyle: String? = null,
        actionAlignLeft: Boolean? = null,
        actionOrder: String? = null,
        backgroundBlur: Int? = null,
        backgroundColorAnimation: Boolean? = null,
        backgroundAutoInvert: Boolean? = null,
        softCoverTone: String? = null,
        switcherEnabled: Boolean? = null,
        switcherMode: String? = null,
        switcherMaxCount: Int? = null,
    ): ConfigUpdateResult {
        val isNotification = when (target.trim().lowercase()) {
            "notification" -> true
            "island_expanded" -> false
            else -> throw AppFunctionInvalidArgumentException("target 必须为 notification 或 island_expanded。")
        }
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        removeAmbientFlowOnPause?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                it
            )
            applied += "removeAmbientFlowOnPause"
        }
        hideCoverSource?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE,
                it
            )
            applied += "hideCoverSource"
        }
        hideCoverShadow?.let {
            if (isNotification) {
                editor.putBoolean(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW, it)
                applied += "hideCoverShadow"
            }
        }
        disableCoverFlip?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP,
                it
            )
            applied += "disableCoverFlip"
        }
        hideDeviceSwitch?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH,
                it
            )
            applied += "hideDeviceSwitch"
        }
        hideCustomActions?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS,
                it
            )
            applied += "hideCustomActions"
        }
        progressStyle?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT
                "wave" -> RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE
                else -> throw AppFunctionInvalidArgumentException("progressStyle 必须为 default 或 wave。")
            }
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
                code
            )
            applied += "progressStyle"
        }
        progressHeadGlow?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW,
                it
            )
            applied += "progressHeadGlow"
        }
        thumbStyle?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_DEFAULT
                "vertical" -> RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_VERTICAL
                "hidden" -> RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN
                else -> throw AppFunctionInvalidArgumentException("thumbStyle 必须为 default、vertical 或 hidden。")
            }
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE,
                code
            )
            applied += "thumbStyle"
        }
        actionAlignLeft?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT,
                it
            )
            applied += "actionAlignLeft"
        }
        actionOrder?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT
                "custom_right" -> RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_CUSTOM_RIGHT
                "play_left" -> RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT
                else -> throw AppFunctionInvalidArgumentException("actionOrder 必须为 default、custom_right 或 play_left。")
            }
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER,
                code
            )
            applied += "actionOrder"
        }
        backgroundBlur?.let {
            requireRange(it, 1, 20, "backgroundBlur")
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR,
                it
            )
            applied += "backgroundBlur"
        }
        backgroundColorAnimation?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION,
                it
            )
            applied += "backgroundColorAnimation"
        }
        backgroundAutoInvert?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT,
                it
            )
            applied += "backgroundAutoInvert"
        }
        softCoverTone?.let {
            val code = when (it.trim().lowercase()) {
                "light" -> RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT
                "dark" -> RootConstants.MEDIA_SOFT_COVER_TONE_DARK
                "follow_system" -> RootConstants.MEDIA_SOFT_COVER_TONE_FOLLOW_SYSTEM
                else -> throw AppFunctionInvalidArgumentException("softCoverTone 必须为 light、dark 或 follow_system。")
            }
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE
                else RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE,
                code
            )
            applied += "softCoverTone"
        }
        switcherEnabled?.let {
            editor.putBoolean(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_ENABLED
                else RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_ENABLED,
                it
            )
            applied += "switcherEnabled"
        }
        switcherMode?.let {
            val code = when (it.trim().lowercase()) {
                "single" -> RootConstants.NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_SINGLE
                "multi" -> RootConstants.NOTIFICATION_MEDIA_CARD_SWITCHER_MODE_MULTI
                else -> throw AppFunctionInvalidArgumentException("switcherMode 必须为 single 或 multi。")
            }
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MODE
                else RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MODE,
                code
            )
            applied += "switcherMode"
        }
        switcherMaxCount?.let {
            requireRange(
                it,
                RootConstants.MIN_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                RootConstants.MAX_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT,
                "switcherMaxCount"
            )
            editor.putInt(
                if (isNotification) RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_SWITCHER_MAX_COUNT
                else RootConstants.KEY_HOOK_ISLAND_MEDIA_CARD_SWITCHER_MAX_COUNT,
                it
            )
            applied += "switcherMaxCount"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        return finalizeUpdate(applied, applied.filter { it == "switcherMaxCount" })
    }

    suspend fun updateControlCenterAndAodSettings(
        squareCover: Boolean? = null,
        progressHeadGlow: Boolean? = null,
        customActions: Boolean? = null,
        coverFlip: String? = null,
        aodDisableMediaCardCollapsing: Boolean? = null,
        aodRefreshRate: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        squareCover?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_CONTROL_CENTER_MEDIA_SQUARE_COVER, it)
            applied += "squareCover"
        }
        progressHeadGlow?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_CONTROL_CENTER_MEDIA_PROGRESS_HEAD_GLOW, it)
            applied += "progressHeadGlow"
        }
        customActions?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_CONTROL_CENTER_MEDIA_CUSTOM_ACTIONS, it)
            applied += "customActions"
        }
        coverFlip?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.CONTROL_CENTER_MEDIA_COVER_FLIP_DEFAULT
                "disabled" -> RootConstants.CONTROL_CENTER_MEDIA_COVER_FLIP_DISABLED
                "enabled" -> RootConstants.CONTROL_CENTER_MEDIA_COVER_FLIP_ENABLED
                else -> throw AppFunctionInvalidArgumentException("coverFlip 必须为 default、disabled 或 enabled。")
            }
            editor.putInt(RootConstants.KEY_HOOK_CONTROL_CENTER_MEDIA_COVER_FLIP, code)
            applied += "coverFlip"
        }
        aodDisableMediaCardCollapsing?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING, it)
            applied += "aodDisableMediaCardCollapsing"
        }
        aodRefreshRate?.let {
            val code = when (it.trim().lowercase()) {
                "default" -> RootConstants.AOD_REFRESH_RATE_DEFAULT
                "per_minute" -> RootConstants.AOD_REFRESH_RATE_PER_MINUTE
                "every_30s" -> RootConstants.AOD_REFRESH_RATE_30S
                "every_10s" -> RootConstants.AOD_REFRESH_RATE_10S
                "realtime" -> RootConstants.AOD_REFRESH_RATE_REALTIME
                else -> throw AppFunctionInvalidArgumentException("aodRefreshRate 必须为 default、per_minute、every_30s、every_10s 或 realtime。")
            }
            editor.putInt(RootConstants.KEY_HOOK_AOD_REFRESH_RATE, code)
            applied += "aodRefreshRate"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        return finalizeUpdate(applied)
    }

    // endregion

    // region 歌词增强进阶（严格排除 Key / Base URL / Prompt）

    suspend fun updateLyricEnhancementAdvancedSettings(
        amllTtmlEnabled: Boolean? = null,
        amllPlatformProbe: Boolean? = null,
        amllDuetPerformance: Boolean? = null,
        amllShowAuthor: Boolean? = null,
        amllCacheMaxEntries: Int? = null,
        aiTranslationEnabled: Boolean? = null,
        aiProvider: String? = null,
        aiModel: String? = null,
        aiTargetLang: String? = null,
        aiSkipExisting: Boolean? = null,
        aiSkipLanguagesEnabled: Boolean? = null,
        aiSkipLanguagesCsv: String? = null,
        aiForceOverride: Boolean? = null,
        aiTemperature: Float? = null,
        aiTopP: Float? = null,
        aiMaxTokens: Long? = null,
        aiCacheMaxEntries: Int? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        amllTtmlEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AMLL_TTML_ENABLE, it)
            applied += "amllTtmlEnabled"
        }
        amllPlatformProbe?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AMLL_TTML_PLATFORM_PROBE, it)
            applied += "amllPlatformProbe"
        }
        amllDuetPerformance?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AMLL_TTML_DUET_PERFORMANCE, it)
            applied += "amllDuetPerformance"
        }
        amllShowAuthor?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AMLL_TTML_SHOW_AUTHOR, it)
            applied += "amllShowAuthor"
        }
        amllCacheMaxEntries?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES,
                RootConstants.normalizeLyricEnhancementCacheMaxEntries(it)
            )
            applied += "amllCacheMaxEntries"
        }
        aiTranslationEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_ENABLE, it)
            applied += "aiTranslationEnabled"
        }
        aiProvider?.let {
            val normalized = when (it.trim().uppercase()) {
                RootConstants.AI_TRANS_PROVIDER_OPENAI -> RootConstants.AI_TRANS_PROVIDER_OPENAI
                RootConstants.AI_TRANS_PROVIDER_ANTHROPIC -> RootConstants.AI_TRANS_PROVIDER_ANTHROPIC
                else -> throw AppFunctionInvalidArgumentException("aiProvider 必须为 OPENAI 或 ANTHROPIC。")
            }
            editor.putString(RootConstants.KEY_HOOK_AI_TRANS_PROVIDER, normalized)
            applied += "aiProvider"
        }
        aiModel?.let {
            val trimmed = it.trim()
            if (trimmed.isEmpty() || trimmed.length > 128) {
                throw AppFunctionInvalidArgumentException("aiModel 必须为 1～128 个非空字符。")
            }
            editor.putString(RootConstants.KEY_HOOK_AI_TRANS_MODEL, trimmed)
            applied += "aiModel"
        }
        aiTargetLang?.let {
            val trimmed = it.trim()
            if (trimmed.isEmpty() || trimmed.length > 32) {
                throw AppFunctionInvalidArgumentException("aiTargetLang 必须为 1～32 个非空字符。")
            }
            editor.putString(RootConstants.KEY_HOOK_AI_TRANS_TARGET_LANG, trimmed)
            applied += "aiTargetLang"
        }
        aiSkipExisting?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_SKIP_EXISTING_TRANSLATION, it)
            applied += "aiSkipExisting"
        }
        aiSkipLanguagesEnabled?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_SKIP_LANGUAGES_ENABLED, it)
            applied += "aiSkipLanguagesEnabled"
        }
        aiSkipLanguagesCsv?.let {
            val set = it.split(",").map { s -> s.trim().lowercase() }.filter { s -> s.isNotEmpty() }.toSet()
            editor.putStringSet(RootConstants.KEY_HOOK_AI_TRANS_SKIP_LANGUAGES, set)
            applied += "aiSkipLanguages"
        }
        aiForceOverride?.let {
            editor.putBoolean(RootConstants.KEY_HOOK_AI_TRANS_FORCE_OVERRIDE, it)
            applied += "aiForceOverride"
        }
        aiTemperature?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_AI_TRANS_TEMPERATURE, it)
            applied += "aiTemperature"
        }
        aiTopP?.let {
            putNormalizedFloat(editor, RootConstants.KEY_HOOK_AI_TRANS_TOP_P, it)
            applied += "aiTopP"
        }
        aiMaxTokens?.let {
            if (it < 0L || it > 1_000_000L) {
                throw AppFunctionInvalidArgumentException("aiMaxTokens 必须介于 0 和 1000000 之间。")
            }
            editor.putLong(RootConstants.KEY_HOOK_AI_TRANS_MAX_TOKENS, it)
            applied += "aiMaxTokens"
        }
        aiCacheMaxEntries?.let {
            editor.putInt(
                RootConstants.KEY_HOOK_AI_TRANS_CACHE_MAX_ENTRIES,
                RootConstants.normalizeLyricEnhancementCacheMaxEntries(it)
            )
            applied += "aiCacheMaxEntries"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        val geekKeys = setOf(
            "amllCacheMaxEntries",
            "aiCacheMaxEntries",
            "aiTemperature",
            "aiTopP",
            "aiMaxTokens",
        )
        return finalizeUpdate(applied, applied.filter { it in geekKeys })
    }

    // endregion

    // region 非 Root 通知型歌词（ServiceConstants）

    fun getNotificationLyricSettings(): NotificationLyricSettingsResult {
        val prefs = prefsProvider()
        val whitelist = runCatching {
            prefs.getStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, emptySet()).orEmpty()
        }.getOrDefault(emptySet()).sorted()
        return NotificationLyricSettingsResult(
            enabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
                RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
            ),
            notificationType = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_TYPE,
                ServiceConstants.DEFAULT_NOTIFICATION_TYPE
            ),
            focusStyle = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE,
                ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_STYLE
            ),
            focusShow = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW,
                ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_SHOW
            ),
            leftIcon = prefs.getInt(
                ServiceConstants.KEY_ISLAND_LEFT_ICON,
                ServiceConstants.DEFAULT_ISLAND_LEFT_ICON
            ),
            leftIconNormal = prefs.getInt(
                ServiceConstants.KEY_ISLAND_LEFT_ICON_NORMAL,
                ServiceConstants.DEFAULT_ISLAND_LEFT_ICON
            ),
            leftIconFocus = prefs.getInt(
                ServiceConstants.KEY_ISLAND_LEFT_ICON_FOCUS,
                ServiceConstants.DEFAULT_ISLAND_LEFT_ICON
            ),
            titleStyle = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE,
                ServiceConstants.DEFAULT_NOTIFICATION_TITLE_STYLE
            ),
            clickAction = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_CLICK_ACTION,
                ServiceConstants.DEFAULT_NOTIFICATION_CLICK_ACTION
            ),
            showProgress = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE,
                ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE
            ) != ServiceConstants.PROGRESS_STYLE_HIDDEN,
            progressColor = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE,
                ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE
            ) == ServiceConstants.PROGRESS_STYLE_COVER_COLOR,
            showAlbum = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_ALBUM,
                ServiceConstants.DEFAULT_NOTIFICATION_ALBUM
            ),
            disableLyricSplit = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT,
                ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT
            ),
            limitWidth = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH,
                ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH
            ),
            maxWidth = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH,
                ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_MAX_WIDTH
            ),
            highlightColor = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR,
                ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR
            ),
            songInfoHighlightColor = prefs.getBoolean(
                ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR,
                ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR
            ),
            bypassFocusNotificationLimit = prefs.getBoolean(
                ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT,
                ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT
            ),
            serviceLyricSource = prefs.getInt(
                ServiceConstants.KEY_SERVICE_LYRIC_SOURCE,
                ServiceConstants.DEFAULT_SERVICE_LYRIC_SOURCE
            ),
            whitelistPackages = whitelist,
        )
    }

    suspend fun updateNotificationLyricSettings(
        notificationType: Int? = null,
        focusStyle: Int? = null,
        focusShow: Boolean? = null,
        leftIcon: Int? = null,
        leftIconNormal: Int? = null,
        leftIconFocus: Int? = null,
        titleStyle: Int? = null,
        clickAction: Int? = null,
        showProgress: Boolean? = null,
        progressColor: Boolean? = null,
        showAlbum: Boolean? = null,
        disableLyricSplit: Boolean? = null,
        limitWidth: Boolean? = null,
        maxWidth: Int? = null,
        highlightColor: Boolean? = null,
        songInfoHighlightColor: Boolean? = null,
        bypassFocusNotificationLimit: Boolean? = null,
        serviceLyricSource: Int? = null,
        whitelistPackagesCsv: String? = null,
    ): ConfigUpdateResult {
        val prefs = prefsProvider()
        val editor = prefs.edit()
        val applied = mutableListOf<String>()

        notificationType?.let {
            requireRange(it, 0, 5, "notificationType")
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_TYPE, it)
            applied += "notificationType"
        }
        focusStyle?.let {
            requireRange(it, 0, 10, "focusStyle")
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE, it)
            applied += "focusStyle"
        }
        focusShow?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW, it)
            applied += "focusShow"
        }
        leftIcon?.let {
            requireRange(it, 0, 3, "leftIcon")
            editor.putInt(ServiceConstants.KEY_ISLAND_LEFT_ICON, it)
            applied += "leftIcon"
        }
        leftIconNormal?.let {
            requireRange(it, 0, 3, "leftIconNormal")
            editor.putInt(ServiceConstants.KEY_ISLAND_LEFT_ICON_NORMAL, it)
            applied += "leftIconNormal"
        }
        leftIconFocus?.let {
            requireRange(it, 0, 3, "leftIconFocus")
            editor.putInt(ServiceConstants.KEY_ISLAND_LEFT_ICON_FOCUS, it)
            applied += "leftIconFocus"
        }
        titleStyle?.let {
            requireRange(it, 0, 10, "titleStyle")
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE, it)
            applied += "titleStyle"
        }
        clickAction?.let {
            requireRange(it, 0, 5, "clickAction")
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_CLICK_ACTION, it)
            applied += "clickAction"
        }
        if (showProgress != null || progressColor != null) {
            val currentStyle = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE,
                ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE
            )
            val nextShow = showProgress ?: (currentStyle != ServiceConstants.PROGRESS_STYLE_HIDDEN)
            val nextColor = progressColor ?: (currentStyle == ServiceConstants.PROGRESS_STYLE_COVER_COLOR)
            val nextStyle = when {
                !nextShow -> ServiceConstants.PROGRESS_STYLE_HIDDEN
                nextColor -> ServiceConstants.PROGRESS_STYLE_COVER_COLOR
                else -> ServiceConstants.PROGRESS_STYLE_DEFAULT
            }
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE, nextStyle)
            if (showProgress != null) applied += "showProgress"
            if (progressColor != null) applied += "progressColor"
        }
        showAlbum?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_ALBUM, it)
            applied += "showAlbum"
        }
        disableLyricSplit?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT, it)
            applied += "disableLyricSplit"
        }
        limitWidth?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH, it)
            applied += "limitWidth"
        }
        maxWidth?.let {
            requireRange(it, 100, 2000, "maxWidth")
            editor.putInt(ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH, it)
            applied += "maxWidth"
        }
        highlightColor?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, it)
            applied += "highlightColor"
        }
        songInfoHighlightColor?.let {
            editor.putBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, it)
            applied += "songInfoHighlightColor"
        }
        bypassFocusNotificationLimit?.let {
            editor.putBoolean(ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT, it)
            applied += "bypassFocusNotificationLimit"
        }
        serviceLyricSource?.let {
            requireRange(it, ServiceConstants.LYRIC_SOURCE_METADATA, ServiceConstants.LYRIC_SOURCE_SUPERLYRIC, "serviceLyricSource")
            editor.putInt(ServiceConstants.KEY_SERVICE_LYRIC_SOURCE, it)
            applied += "serviceLyricSource"
        }
        whitelistPackagesCsv?.let {
            val packages = it.split(",").map { s -> s.trim() }.filter { s -> s.isNotEmpty() }.toSet()
            editor.putStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, packages)
            applied += "whitelistPackages"
        }

        if (applied.isEmpty()) return emptyResult()
        editor.apply()
        return finalizeUpdate(applied)
    }

    // endregion

    private suspend fun finalizeUpdate(
        appliedFields: List<String>,
        touchedGeekFields: List<String> = emptyList(),
    ): ConfigUpdateResult {
        val synced = syncToXposedAction()
        val geekInactiveHint = if (touchedGeekFields.isNotEmpty() && !GeekModePolicy.isActive(prefsProvider())) {
            " 注意：以下字段属于极客模式 [${touchedGeekFields.joinToString(", ")}]，当前 geekSettingsActive=false，数值已保存但不会生效；如需生效请调用 setGeekModeEnabled(enabled=true)。"
        } else {
            ""
        }
        val message = if (synced) {
            "已更新 ${appliedFields.joinToString(", ")} 并同步到 Xposed 远程偏好。$geekInactiveHint"
        } else {
            "已将 ${appliedFields.joinToString(", ")} 写入本地；当前 Xposed 远程服务未连接。$geekInactiveHint"
        }
        return ConfigUpdateResult(
            appliedFields = appliedFields,
            syncedToXposed = synced,
            message = message
        )
    }

    private fun emptyResult(): ConfigUpdateResult =
        ConfigUpdateResult(emptyList(), xposedConnectedProvider(), "未传入任何需要修改的字段。")

    private fun resolveScopedPrefs(target: String, prefs: SharedPreferences): SharedPreferences =
        when (target.trim().lowercase()) {
            "", "current" -> if (LyricTypePreference.read(prefs) == RootConstants.LYRIC_TYPE_STATUS_BAR) {
                StatusBarLyricPreferences.scoped(prefs)
            } else {
                prefs
            }
            "super_island" -> prefs
            "status_bar" -> StatusBarLyricPreferences.scoped(prefs)
            else -> throw AppFunctionInvalidArgumentException("target 必须为 current、super_island 或 status_bar。")
        }

    companion object {
        private fun ensurePrefsInitialized(context: Context) {
            try {
                PrefsBridge.getPrefs()
            } catch (_: IllegalStateException) {
                PrefsBridge.init(context.applicationContext)
            }
        }

        private fun requireRange(value: Int, min: Int, max: Int, name: String) {
            if (value !in min..max) {
                throw AppFunctionInvalidArgumentException("$name 必须介于 $min 和 $max 之间。")
            }
        }

        private fun putNormalizedFloat(editor: SharedPreferences.Editor, key: String, value: Float) {
            val normalized = FloatPreferencePolicy.normalizeStoredFloat(key, value) ?: value
            editor.putFloat(key, normalized)
        }

        private fun putScopedFloat(
            scopedPrefs: SharedPreferences,
            scopedEditor: SharedPreferences.Editor,
            key: String,
            value: Float,
        ) {
            val storedKey = StatusBarLyricPreferences.resolveStoredKey(scopedPrefs, key)
            val normalized = FloatPreferencePolicy.normalizeStoredFloat(storedKey, value) ?: value
            scopedEditor.putFloat(key, normalized)
        }

        private fun parseAlignment(value: String): Int = when (value.trim().lowercase()) {
            "left" -> RootConstants.CONTENT_ALIGNMENT_LEFT
            "center" -> RootConstants.CONTENT_ALIGNMENT_CENTER
            "right" -> RootConstants.CONTENT_ALIGNMENT_RIGHT
            else -> throw AppFunctionInvalidArgumentException("对齐方式必须为 left、center 或 right。")
        }

        private fun parseLineColorStyle(value: String): Int = when (value.trim().lowercase()) {
            "default" -> RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT
            "cover_color" -> RootConstants.LINE_TEXT_COLOR_STYLE_COVER_COLOR
            "cover_gradient" -> RootConstants.LINE_TEXT_COLOR_STYLE_COVER_GRADIENT
            "custom" -> RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
            else -> throw AppFunctionInvalidArgumentException("行颜色样式必须为 default、cover_color、cover_gradient 或 custom。")
        }

        private fun parseContentMode(value: String): Int = when (value.trim().lowercase()) {
            "none" -> RootConstants.ISLAND_CONTENT_MODE_NONE
            "lyric" -> RootConstants.ISLAND_CONTENT_MODE_LYRIC
            "music_info" -> RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
            else -> throw AppFunctionInvalidArgumentException("内容模式必须为 none、lyric 或 music_info。")
        }

        private fun parseStatusBarTapAction(value: String): Int = when (value.trim().lowercase()) {
            "none" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_NONE
            "toggle_playback" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_PLAYBACK
            "temporary_clock" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_CLOCK
            "open_media_app" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP
            "temporary_hide_lyric" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_HIDE_LYRIC
            "open_media_app_freeform" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP_FREEFORM
            "toggle_content_mode" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_CONTENT_MODE
            "hide_lyric" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_HIDE_LYRIC
            else -> throw AppFunctionInvalidArgumentException("不支持的状态栏点击/长按手势动作：$value。")
        }

        private fun parseStatusBarSwipeAction(value: String): Int = when (value.trim().lowercase()) {
            "none" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_NONE
            "previous" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_PREVIOUS
            "next" -> RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_NEXT
            else -> throw AppFunctionInvalidArgumentException("状态栏滑动手势必须为 none、previous 或 next。")
        }
    }
}
