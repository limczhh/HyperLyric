// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.source.SourceManager
import com.lidesheng.hyperlyric.root.SystemUiEnhancementGate
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfigReader
import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.statusbar.StatusBarTextColorHooker
import com.lidesheng.hyperlyric.root.island.renderer.BaseIslandRenderer
import com.lidesheng.hyperlyric.root.island.renderer.IslandSettingsRefreshCoordinator
import com.lidesheng.hyperlyric.root.island.renderer.SystemUiLyricRenderer
import com.lidesheng.hyperlyric.common.source.LyriconSource
import com.lidesheng.hyperlyric.root.statusbar.StatusBarLyricRenderer
import com.lidesheng.hyperlyric.root.utils.HookLogger

/**
 * 集中分发 Xposed RemotePreferences 变更事件，避免 HookEntry 堆积数百行偏好分支。
 */
internal class HookPrefDispatcher(
    private val prefs: SharedPreferences,
    private val lyriconSource: LyriconSource,
    private val getRuntimeApp: () -> Application?,
    private val getSourceManager: () -> SourceManager?,
    private val getActiveMode: () -> Int,
    private val setActiveMode: (Int) -> Unit,
    private val onLyricMasterSwitchChanged: (Boolean) -> Unit,
) : SharedPreferences.OnSharedPreferenceChangeListener {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        IslandSlotRuntimeConfigReader.invalidateCache()
        if (key == UIConstants.KEY_LOG_LEVEL) {
            HookLogger.refreshLogLevel()
            HookLogger.d(TAG, "日志配置已刷新: level=${prefs.getInt(key, UIConstants.DEFAULT_LOG_LEVEL)}")
            return
        }
        if (key?.startsWith(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX) == true) {
            lyriconSource.onPreferenceChanged(key)
        }
        if (StatusBarLyricPreferences.isStatusBarPreferenceKey(key)) {
            StatusBarTextColorHooker.setFollowStatusBarEnabled(
                StatusBarLyricPreferences.shouldFollowStatusBarTextColor(prefs)
            )
            mainHandler.post {
                StatusBarLyricRenderer.onPreferenceChanged()
            }
            return
        }

        when (key) {
            RootConstants.KEY_HOOK_LYRIC_SOURCE -> handleLyricSourceChange(key)
            RootConstants.KEY_HOOK_LYRIC_MODE -> handleLyricModeChange(key)
            RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT -> handlePlaceholderFormatChange(key)
            RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL -> {
                SystemUiEnhancementGate.applyBuiltinLyriconCentralPolicy(
                    app = getRuntimeApp(),
                    prefs = prefs,
                    hotReload = false
                )
            }
            RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN -> {
                val enabled = prefs.getBoolean(
                    key,
                    RootConstants.DEFAULT_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN
                )
                refreshLyricIfChanged("长间奏倒计时设置未变化") {
                    LyriconDataBridge.updateLongInterludeCountdownEnabled(enabled)
                }
            }
            RootConstants.KEY_HOOK_LYRIC_PREVIEW -> {
                val enabled = prefs.getBoolean(key, RootConstants.DEFAULT_HOOK_LYRIC_PREVIEW)
                refreshLyricIfChanged("歌词预览设置未变化") {
                    LyriconDataBridge.updateLyricPreviewEnabled(enabled)
                }
            }
            RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
            RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
            RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS -> handleTailTimeoutChange(key)
            RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS -> {
                val seconds = GeekModePolicy.readEffectivePlaceholderMinDurationSeconds(prefs)
                refreshLyricIfChanged("占位符时长设置未变化") {
                    LyriconDataBridge.updatePlaceholderMinDurationSeconds(seconds)
                }
            }
            RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS -> {
                val seconds = GeekModePolicy.readEffectiveLongInterludeMinGapSeconds(prefs)
                refreshLyricIfChanged("长间奏时长设置未变化") {
                    LyriconDataBridge.updateLongInterludeMinGapSeconds(seconds)
                }
            }
            RootConstants.KEY_HOOK_AMLL_TTML_SHOW_AUTHOR -> {
                val enabled = prefs.getBoolean(key, RootConstants.DEFAULT_HOOK_AMLL_TTML_SHOW_AUTHOR)
                refreshLyricIfChanged("歌词作者署名行设置未变化") {
                    LyriconDataBridge.updateShowLyricAuthorEnabled(enabled)
                }
            }
            RootConstants.KEY_HOOK_ENABLE -> {
                mainHandler.post {
                    onLyricMasterSwitchChanged(SystemUiEnhancementGate.isLyricEnabled(prefs))
                }
            }
            RootConstants.KEY_HOOK_LYRIC_TYPE -> {
                StatusBarTextColorHooker.setFollowStatusBarEnabled(
                    StatusBarLyricPreferences.shouldFollowStatusBarTextColor(prefs)
                )
                mainHandler.post {
                    IslandSettingsRefreshCoordinator.request()
                    SystemUiLyricRenderer.updateLyricLine()
                }
            }
            RootConstants.KEY_HOOK_ISLAND_ALBUM_COVER_STYLE -> {
                mainHandler.post {
                    IslandAlbumCoverStyleHooker.refresh()
                    IslandSettingsRefreshCoordinator.request()
                }
            }
            RootConstants.KEY_HOOK_ISLAND_MODIFICATION_SCOPE -> {
                mainHandler.post {
                    IslandAlbumCoverStyleHooker.refresh()
                    IslandMusicWaveColorHooker.refresh()
                    IslandSettingsRefreshCoordinator.request()
                }
            }
            RootConstants.KEY_HOOK_ISLAND_MUSIC_WAVE_STYLE -> {
                mainHandler.post {
                    IslandMusicWaveColorHooker.refresh()
                    IslandSettingsRefreshCoordinator.request()
                }
            }
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS -> {
                mainHandler.post {
                    SystemUiLyricRenderer.updateMetadata()
                }
            }
            UIConstants.KEY_GEEK_MODE -> {
                mainHandler.post {
                    IslandSettingsRefreshCoordinator.request()
                    BaseIslandRenderer.updateTextColors()
                    StatusBarLyricRenderer.onPreferenceChanged()
                }
            }
            RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE -> {
                lyriconSource.onPreferenceChanged(key)
                handleTailTimeoutChange(key)
                val placeholderSeconds = GeekModePolicy.readEffectivePlaceholderMinDurationSeconds(prefs)
                val interludeSeconds = GeekModePolicy.readEffectiveLongInterludeMinGapSeconds(prefs)
                mainHandler.post {
                    LyriconDataBridge.updatePlaceholderMinDurationSeconds(placeholderSeconds)
                    LyriconDataBridge.updateLongInterludeMinGapSeconds(interludeSeconds)
                    IslandSettingsRefreshCoordinator.request()
                    SystemUiLyricRenderer.updateMetadata()
                    BaseIslandRenderer.updateTextColors()
                    StatusBarLyricRenderer.onPreferenceChanged()
                }
            }
            RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE -> {
                mainHandler.post {
                    BaseIslandRenderer.updateTextColors()
                }
            }
            RootConstants.KEY_HOOK_TEXT_COLOR_STYLE -> {
                StatusBarTextColorHooker.setFollowStatusBarEnabled(
                    StatusBarLyricPreferences.shouldFollowStatusBarTextColor(prefs)
                )
                mainHandler.post {
                    SystemUiLyricRenderer.updateTextColors()
                }
            }
            in SUPER_ISLAND_RUNTIME_REFRESH_KEYS -> {
                mainHandler.post {
                    IslandSettingsRefreshCoordinator.request()
                    StatusBarLyricRenderer.updateLyricLine()
                }
            }
        }
    }

    private fun handleLyricSourceChange(key: String) {
        val newSourceId = prefs.getString(key, RootConstants.DEFAULT_HOOK_LYRIC_SOURCE)
            ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
        if (!SystemUiEnhancementGate.isLyricEnabled(prefs)) {
            HookLogger.d(TAG, "配置未生效: key=$key, reason=lyric_targets_disabled")
            return
        }
        mainHandler.post {
            val manager = getSourceManager()
            HookLogger.d(TAG, "收到歌词源切换请求: target=$newSourceId, current=${manager?.getActiveSource()?.id}")
            manager?.switchSource(newSourceId)
            HookLogger.d(TAG, "歌词源切换结果: requested=$newSourceId, active=${manager?.getActiveSource()?.id}")
        }
    }

    private fun handleLyricModeChange(key: String) {
        val newMode = prefs.getInt(key, RootConstants.DEFAULT_HOOK_LYRIC_MODE)
        if (newMode == getActiveMode()) {
            HookLogger.d(TAG, "配置未生效: key=$key, value=$newMode, reason=value_unchanged")
            return
        }
        mainHandler.post {
            setActiveMode(newMode)
            IslandSettingsRefreshCoordinator.request()
            HookLogger.d(TAG, "歌词模式切换完成: mode=$newMode")
        }
    }

    private fun handlePlaceholderFormatChange(key: String) {
        val format = prefs.getInt(key, RootConstants.DEFAULT_HOOK_PLACEHOLDER_FORMAT)
        refreshLyricIfChanged("配置未生效: key=$key, value=$format, reason=value_unchanged_or_no_active_lyric") {
            LyriconDataBridge.updatePlaceholderFormat(format)
        }
    }

    private fun handleTailTimeoutChange(key: String) {
        val tailDelaySeconds = GeekModePolicy.readEffectiveTailTimeoutDelaySeconds(prefs)
        val tailBehavior = RootConstants.normalizeTailTimeoutBehavior(
            prefs.getInt(
                RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR
            )
        )
        mainHandler.post {
            val tailDelayChanged = LyriconDataBridge.updateTailTimeoutDelaySeconds(tailDelaySeconds)
            val behaviorChanged = LyriconDataBridge.updateTailTimeoutBehavior(tailBehavior)
            if (key != RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS ||
                tailDelayChanged || behaviorChanged
            ) {
                refreshLyricAndClock()
            } else {
                HookLogger.d(TAG, "无歌词/纯音乐与尾奏超时设置未变化")
            }
        }
    }

    private fun refreshLyricIfChanged(unchangedLog: String, updater: () -> Boolean) {
        mainHandler.post {
            if (updater()) {
                refreshLyricAndClock()
            } else {
                HookLogger.d(TAG, unchangedLog)
            }
        }
    }

    private fun refreshLyricAndClock() {
        SystemUiLyricRenderer.updateLyricLine()
        val playbackClock = LyriconDataBridge.currentPlaybackClock()
        SystemUiLyricRenderer.updatePosition(
            playbackClock.positionMs,
            playbackClock.playbackSpeed
        )
    }

    companion object {
        private const val TAG = "HookPrefDispatcher"

        private val SUPER_ISLAND_RUNTIME_REFRESH_KEYS = setOf(
            RootConstants.KEY_HOOK_ISLAND_CONTENT_LEFT,
            RootConstants.KEY_HOOK_ISLAND_CONTENT_RIGHT,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE,
            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SEPARATOR,
            RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_LEFT,
            RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT,
            RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT,
            RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT,
            RootConstants.KEY_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH,
            RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH,
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH,
            RootConstants.KEY_HOOK_ISLAND_DISABLE_WIDTH_LIMIT,
            RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE,
            RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
            RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
            RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
            RootConstants.KEY_HOOK_ISLAND_GLOW_COLOR_MODE,
            RootConstants.KEY_HOOK_ISLAND_PROGRESS_GLOW,
            RootConstants.KEY_HOOK_TEXT_SIZE,
            RootConstants.KEY_HOOK_TEXT_SIZE_RATIO,
            RootConstants.KEY_HOOK_MULTI_LINE_SCALE,
            RootConstants.KEY_HOOK_FONT_WEIGHT,
            RootConstants.KEY_HOOK_FONT_ITALIC,
            RootConstants.KEY_HOOK_FADING_EDGE_LENGTH,
            RootConstants.KEY_HOOK_GRADIENT_PROGRESS,
            RootConstants.KEY_HOOK_WORD_EFFECT,
            RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION,
            RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE,
            RootConstants.KEY_HOOK_LYRIC_ALIGNMENT,
            RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT,
            RootConstants.KEY_HOOK_ANIM_ENABLE,
            RootConstants.KEY_HOOK_ANIM_ID,
            RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
            RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT,
            RootConstants.KEY_HOOK_ANIM_USER_LIST,
            RootConstants.KEY_HOOK_ANIM_SPEED_RATE,
            RootConstants.KEY_HOOK_MARQUEE_MODE,
            RootConstants.KEY_HOOK_MARQUEE_SPEED,
            RootConstants.KEY_HOOK_MARQUEE_DELAY,
            RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY,
            RootConstants.KEY_HOOK_MARQUEE_INFINITE,
            RootConstants.KEY_HOOK_MARQUEE_STOP_END,
            RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE,
            RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED,
            RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY,
            RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY,
            RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE,
            RootConstants.KEY_HOOK_SYLLABLE_RELATIVE,
            RootConstants.KEY_HOOK_SYLLABLE_HIGHLIGHT,
            RootConstants.KEY_HOOK_SYLLABLE_LINE_DISPLAY,
            RootConstants.KEY_HOOK_ONLY_SECONDARY,
            RootConstants.KEY_HOOK_SWAP_SECONDARY,
            RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION,
            RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA,
            RootConstants.KEY_HOOK_LYRIC_SHOW_NEXT_LINE,
            RootConstants.KEY_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL,
            RootConstants.KEY_HOOK_LYRIC_SHOW_OVERLAPPING_LINE,
            RootConstants.KEY_HOOK_LYRIC_SHOW_AUTO_WRAP,
            RootConstants.KEY_HOOK_LYRIC_SECONDARY_ORDER,
            RootConstants.KEY_HOOK_LYRIC_AUTO_DUET,
            RootConstants.KEY_HOOK_CUSTOM_FONT_PATH,
            RootConstants.KEY_HOOK_NARROW_LATIN_FONT,
            RootConstants.KEY_HOOK_WORD_MOTION_ENABLED,
            RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT,
            RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE,
            RootConstants.KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER,
            RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT,
            RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE,
            RootConstants.KEY_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY,
            RootConstants.KEY_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG,
            RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE,
            RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE,
        )
    }
}
