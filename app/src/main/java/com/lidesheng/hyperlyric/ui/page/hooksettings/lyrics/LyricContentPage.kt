// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplayPolicy
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.navigation.Route

private const val MAX_LYRIC_MARQUEE_DELAY_MS = 10_000

@Composable
fun LyricContentPage() {
    val prefs = rememberHookPrefs()
    val saveConfig = rememberHookConfigSaver(prefs)
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }

    var lyricAlignment by remember(prefs) {
        mutableStateOf(
            ContentLayoutAlignment.fromValue(
                RootConstants.normalizeHookContentAlignment(
                    prefs.getInt(
                        RootConstants.KEY_HOOK_LYRIC_ALIGNMENT,
                        RootConstants.DEFAULT_HOOK_LYRIC_ALIGNMENT
                    )
                )
            )
        )
    }
    var afterPauseBehavior by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE,
                RootConstants.DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE
            ).coerceIn(0, 1)
        )
    }
    var placeholderFormat by remember(prefs) {
        mutableStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT,
                RootConstants.DEFAULT_HOOK_PLACEHOLDER_FORMAT
            ).coerceIn(
                RootConstants.PLACEHOLDER_FORMAT_NONE,
                RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN_AMLL
            )
        )
    }
    var noLyricsBehavior by remember(prefs) {
        mutableStateOf(
            RootConstants.normalizeNoLyricsLyricBehavior(
                prefs.getInt(
                    RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_NO_LYRICS_LYRIC_BEHAVIOR
                )
            )
        )
    }
    var tailTimeoutBehavior by remember(prefs) {
        mutableStateOf(
            RootConstants.normalizeTailTimeoutBehavior(
                prefs.getInt(
                    RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR
                )
            )
        )
    }
    var tailTimeoutDelaySeconds by remember(prefs) {
        mutableIntStateOf(
            RootConstants.normalizeTailTimeoutDelaySeconds(
                prefs.getInt(
                    RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
                    RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_DELAY_SECONDS
                )
            )
        )
    }
    var showLongInterludeCountdown by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN,
                RootConstants.DEFAULT_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN
            )
        )
    }
    var placeholderMinDurationSeconds by remember(prefs) {
        mutableIntStateOf(
            RootConstants.normalizePlaceholderMinDurationSeconds(
                prefs.getInt(
                    RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
                    RootConstants.DEFAULT_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS
                )
            )
        )
    }
    var longInterludeMinGapSeconds by remember(prefs) {
        mutableIntStateOf(
            RootConstants.normalizeLongInterludeMinGapSeconds(
                prefs.getInt(
                    RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
                    RootConstants.DEFAULT_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS
                )
            )
        )
    }
    var lyricPreviewEnabled by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_PREVIEW,
                RootConstants.DEFAULT_HOOK_LYRIC_PREVIEW
            )
        )
    }
    var lyricContentDisplay by remember(prefs) {
        mutableStateOf(LyricContentDisplayPolicy.read(prefs))
    }
    var onlySecondary by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_ONLY_SECONDARY,
                RootConstants.DEFAULT_HOOK_ONLY_SECONDARY
            )
        )
    }
    var swapSecondary by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_SWAP_SECONDARY,
                RootConstants.DEFAULT_HOOK_SWAP_SECONDARY
            )
        )
    }
    var autoDuet by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_AUTO_DUET,
                RootConstants.DEFAULT_HOOK_LYRIC_AUTO_DUET
            )
        )
    }

    var marqueeMode by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_MODE
            )
        )
    }
    var marqueeSpeed by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_SPEED
            )
        )
    }
    var marqueeDelay by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_DELAY
            )
        )
    }
    var marqueeInfinite by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_INFINITE
            )
        )
    }
    var marqueeLoop by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_LOOP_DELAY
            )
        )
    }
    var marqueeStopEnd by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_STOP_END,
                RootConstants.DEFAULT_HOOK_MARQUEE_STOP_END
            )
        )
    }

    var showLyricContentSheet by remember { mutableStateOf(false) }
    var holdLyricContentSheet by remember { mutableStateOf(false) }
    var showTailTimeoutDelayDialog by remember { mutableStateOf(false) }
    var showPlaceholderMinDurationDialog by remember { mutableStateOf(false) }
    var showLongInterludeMinGapDialog by remember { mutableStateOf(false) }
    var showMarqueeSpeedDialog by remember { mutableStateOf(false) }
    var showMarqueeDelayDialog by remember { mutableStateOf(false) }
    var showMarqueeLoopDialog by remember { mutableStateOf(false) }

    LyricContentDisplayBottomSheet(
        show = showLyricContentSheet,
        currentSettings = lyricContentDisplay,
        onDismiss = { showLyricContentSheet = false },
        onDismissFinished = { if (!showLyricContentSheet) holdLyricContentSheet = false },
        onConfirm = { settings ->
            lyricContentDisplay = settings
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION,
                settings.showTranslation
            )
            saveConfig(RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA, settings.showRoma)
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SHOW_NEXT_LINE,
                settings.showNextLyric
            )
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SHOW_BACKGROUND_VOCAL,
                settings.showBackgroundVocal
            )
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SHOW_OVERLAPPING_LINE,
                settings.showOverlappingLine
            )
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SHOW_AUTO_WRAP,
                settings.showAutoWrap
            )
            saveConfig(
                RootConstants.KEY_HOOK_LYRIC_SECONDARY_ORDER,
                LyricContentDisplayPolicy.encodeOrder(settings.order)
            )
        }
    )

    NumberInputDialog(
        show = showTailTimeoutDelayDialog,
        title = stringResource(id = R.string.title_tail_timeout_delay),
        label = stringResource(id = R.string.label_tail_timeout_delay_range),
        summary = stringResource(id = R.string.summary_tail_timeout_delay_brief),
        initialValue = tailTimeoutDelaySeconds,
        min = RootConstants.MIN_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
        max = RootConstants.MAX_HOOK_TAIL_TIMEOUT_DELAY_SECONDS,
        onDismiss = { showTailTimeoutDelayDialog = false },
        onConfirm = { value ->
            tailTimeoutDelaySeconds = value
            PrefsBridge.putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_DELAY_SECONDS, value)
        }
    )
    NumberInputDialog(
        show = showPlaceholderMinDurationDialog,
        title = stringResource(id = R.string.title_placeholder_min_duration),
        label = stringResource(id = R.string.label_placeholder_min_duration_range),
        summary = stringResource(id = R.string.summary_placeholder_min_duration),
        initialValue = placeholderMinDurationSeconds,
        min = RootConstants.MIN_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
        max = RootConstants.MAX_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS,
        onDismiss = { showPlaceholderMinDurationDialog = false },
        onConfirm = { value ->
            placeholderMinDurationSeconds = value
            PrefsBridge.putInt(RootConstants.KEY_HOOK_PLACEHOLDER_MIN_DURATION_SECONDS, value)
        }
    )
    NumberInputDialog(
        show = showLongInterludeMinGapDialog,
        title = stringResource(id = R.string.title_long_interlude_min_gap),
        label = stringResource(id = R.string.label_long_interlude_min_gap_range),
        summary = stringResource(id = R.string.summary_long_interlude_min_gap),
        initialValue = longInterludeMinGapSeconds,
        min = RootConstants.MIN_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
        max = RootConstants.MAX_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS,
        onDismiss = { showLongInterludeMinGapDialog = false },
        onConfirm = { value ->
            longInterludeMinGapSeconds = value
            PrefsBridge.putInt(RootConstants.KEY_HOOK_LONG_INTERLUDE_MIN_GAP_SECONDS, value)
        }
    )
    NumberInputDialog(
        show = showMarqueeSpeedDialog,
        title = stringResource(id = R.string.title_marquee_speed),
        label = stringResource(id = R.string.label_marquee_speed_range),
        initialValue = marqueeSpeed,
        min = 5,
        max = 100,
        onDismiss = { showMarqueeSpeedDialog = false },
        onConfirm = { value ->
            marqueeSpeed = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_SPEED, value)
        }
    )
    NumberInputDialog(
        show = showMarqueeDelayDialog,
        title = stringResource(id = R.string.title_marquee_delay),
        label = stringResource(id = R.string.label_marquee_delay_range),
        initialValue = marqueeDelay,
        min = 0,
        max = MAX_LYRIC_MARQUEE_DELAY_MS,
        onDismiss = { showMarqueeDelayDialog = false },
        onConfirm = { value ->
            marqueeDelay = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_DELAY, value)
        }
    )
    NumberInputDialog(
        show = showMarqueeLoopDialog,
        title = stringResource(id = R.string.title_marquee_loop),
        label = stringResource(id = R.string.label_marquee_loop_range),
        initialValue = marqueeLoop,
        min = 0,
        max = MAX_LYRIC_MARQUEE_DELAY_MS,
        onDismiss = { showMarqueeLoopDialog = false },
        onConfirm = { value ->
            marqueeLoop = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY, value)
        }
    )

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.LyricContentSettings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "lc_alignment", "lc_auto_duet" -> 1
                "lc_double_line_content", "lc_only_secondary", "lc_swap_secondary" -> 2
                "lc_behavior_after_pause", "lc_placeholder_format", "lc_placeholder_min_duration",
                "lc_long_interlude_countdown", "lc_long_interlude_min_gap", "lc_preview",
                "lc_no_lyrics_behavior", "lc_tail_timeout_behavior", "lc_tail_timeout_delay" -> 4
                "lc_marquee", "lc_marquee_speed", "lc_marquee_delay", "lc_infinite_loop",
                "lc_marquee_loop", "lc_stop_at_end" -> 6
                else -> null
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "lc_tail_timeout_delay" -> !geekMode || tailTimeoutBehavior == RootConstants.TAIL_TIMEOUT_BEHAVIOR_KEEP
                "lc_marquee_speed", "lc_marquee_delay", "lc_infinite_loop",
                "lc_marquee_loop", "lc_stop_at_end" -> !marqueeMode
                else -> false
            }
        },
    )

    XposedLyricSettingPage(
        title = stringResource(id = R.string.title_content_layout_lyric),
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        lyricContentSettingsSections(
            geekMode = geekMode,
            lyricAlignment = lyricAlignment,
            onLyricAlignmentChange = {
                lyricAlignment = it
                PrefsBridge.putInt(RootConstants.KEY_HOOK_LYRIC_ALIGNMENT, it.value)
            },
            afterPauseBehavior = afterPauseBehavior,
            onAfterPauseBehaviorChange = {
                afterPauseBehavior = it
                saveConfig(RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE, it)
            },
            placeholderFormat = placeholderFormat,
            onPlaceholderFormatChange = {
                placeholderFormat = it
                PrefsBridge.putInt(RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT, it)
            },
            placeholderMinDurationSeconds = placeholderMinDurationSeconds,
            onPlaceholderMinDurationClick = { showPlaceholderMinDurationDialog = true },
            noLyricsBehavior = noLyricsBehavior,
            onNoLyricsBehaviorChange = {
                noLyricsBehavior = it
                PrefsBridge.putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR, it)
            },
            tailTimeoutBehavior = tailTimeoutBehavior,
            onTailTimeoutBehaviorChange = {
                tailTimeoutBehavior = it
                PrefsBridge.putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR, it)
            },
            tailTimeoutDelaySeconds = tailTimeoutDelaySeconds,
            onTailTimeoutDelayClick = { showTailTimeoutDelayDialog = true },
            lyricPreviewEnabled = lyricPreviewEnabled,
            onLyricPreviewEnabledChange = {
                lyricPreviewEnabled = it
                PrefsBridge.putBoolean(RootConstants.KEY_HOOK_LYRIC_PREVIEW, it)
            },
            showLongInterludeCountdown = showLongInterludeCountdown,
            onLongInterludeCountdownChange = {
                showLongInterludeCountdown = it
                PrefsBridge.putBoolean(
                    RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN,
                    it
                )
            },
            longInterludeMinGapSeconds = longInterludeMinGapSeconds,
            onLongInterludeMinGapClick = { showLongInterludeMinGapDialog = true },
            lyricContentDisplay = lyricContentDisplay,
            onEditLyricContent = { holdLyricContentSheet = true; showLyricContentSheet = true },
            lyricContentSheetVisible = holdLyricContentSheet,
            onlySecondary = onlySecondary,
            onOnlySecondaryChange = {
                onlySecondary = it
                saveConfig(RootConstants.KEY_HOOK_ONLY_SECONDARY, it)
                if (it && swapSecondary) {
                    swapSecondary = false
                    saveConfig(RootConstants.KEY_HOOK_SWAP_SECONDARY, false)
                }
            },
            swapSecondary = swapSecondary,
            onSwapSecondaryChange = {
                swapSecondary = it
                saveConfig(RootConstants.KEY_HOOK_SWAP_SECONDARY, it)
                if (it && onlySecondary) {
                    onlySecondary = false
                    saveConfig(RootConstants.KEY_HOOK_ONLY_SECONDARY, false)
                }
            },
            autoDuet = autoDuet,
            onAutoDuetChange = {
                autoDuet = it
                saveConfig(RootConstants.KEY_HOOK_LYRIC_AUTO_DUET, it)
            },
            onVerbatimLyricClick = { navigator.navigate(Route.VerbatimLyric) },
            onLyricAnimationClick = { navigator.navigate(Route.LyricAnimation) },
            marqueeMode = marqueeMode,
            onMarqueeModeChange = {
                marqueeMode = it
                saveConfig(RootConstants.KEY_HOOK_MARQUEE_MODE, it)
            },
            marqueeSpeed = marqueeSpeed,
            onMarqueeSpeedClick = { showMarqueeSpeedDialog = true },
            marqueeDelay = marqueeDelay,
            onMarqueeDelayClick = { showMarqueeDelayDialog = true },
            marqueeInfinite = marqueeInfinite,
            onMarqueeInfiniteChange = {
                marqueeInfinite = it
                saveConfig(RootConstants.KEY_HOOK_MARQUEE_INFINITE, it)
            },
            marqueeLoop = marqueeLoop,
            onMarqueeLoopClick = { showMarqueeLoopDialog = true },
            marqueeStopEnd = marqueeStopEnd,
            onMarqueeStopEndChange = {
                marqueeStopEnd = it
                saveConfig(RootConstants.KEY_HOOK_MARQUEE_STOP_END, it)
            }
        )
    }
}
