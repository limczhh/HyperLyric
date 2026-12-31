// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.lidesheng.hyperlyric.R
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.WordHighlightPreferencePolicy
import com.lidesheng.hyperlyric.common.WordMotionPreferencePolicy
import com.lidesheng.hyperlyric.ui.component.dialog.DualOpacityInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VerbatimLyricPage() {
    val prefs = rememberHookPrefs()
    val saveConfig = rememberHookConfigSaver(prefs)
    val context = LocalContext.current
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    val syllableSettings = remember(prefs) { SyllablePreferencePolicy.read(prefs) }
    val wordHighlightSettings = remember(prefs) { WordHighlightPreferencePolicy.read(prefs) }
    val wordMotionSettings = remember(prefs) { WordMotionPreferencePolicy.read(prefs) }
    var wordEffect by remember {
        mutableIntStateOf(prefs.getInt(
            RootConstants.KEY_HOOK_WORD_EFFECT,
            RootConstants.DEFAULT_HOOK_WORD_EFFECT
        ))
    }
    var wordRevealAnimation by remember {
        mutableIntStateOf(prefs.getInt(
            RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION,
            RootConstants.DEFAULT_HOOK_WORD_REVEAL_ANIMATION
        ))
    }
    var wordRevealSpeedRate by remember {
        mutableIntStateOf(
            RootConstants.normalizeHookWordRevealSpeedRate(
                prefs.getInt(
                    RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE,
                    RootConstants.DEFAULT_HOOK_WORD_REVEAL_SPEED_RATE
                )
            )
        )
    }

    var gradientStyle by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_GRADIENT_PROGRESS,
                RootConstants.DEFAULT_HOOK_GRADIENT_PROGRESS
            )
        )
    }
    var lineDisplay by remember {
        mutableStateOf(syllableSettings.lineDisplay)
    }
    var syllableRelative by remember {
        mutableStateOf(syllableSettings.relativeProgress)
    }
    var syllableHighlight by remember {
        mutableStateOf(syllableSettings.relativeHighlight)
    }
    var wordMotionEnabled by remember {
        mutableStateOf(wordMotionSettings.enabled)
    }
    var wordMotionLatinByCharacter by remember {
        mutableStateOf(wordMotionSettings.latinByCharacter)
    }
    var wordMotionCjkLift by remember {
        mutableFloatStateOf(wordMotionSettings.cjkLiftFactor)
    }
    var wordMotionCjkWave by remember {
        mutableFloatStateOf(wordMotionSettings.cjkWaveFactor)
    }
    var wordMotionLatinLift by remember {
        mutableFloatStateOf(wordMotionSettings.latinLiftFactor)
    }
    var wordMotionLatinWave by remember {
        mutableFloatStateOf(wordMotionSettings.latinWaveFactor)
    }
    var wordHighlightSungOpacity by remember {
        mutableFloatStateOf(wordHighlightSettings.sungOpacity)
    }
    var wordHighlightUnsungOpacity by remember {
        mutableFloatStateOf(wordHighlightSettings.unsungOpacity)
    }

    var showWordMotionCjkLiftDialog by remember { mutableStateOf(false) }
    var showWordMotionCjkWaveDialog by remember { mutableStateOf(false) }
    var showWordMotionLatinLiftDialog by remember { mutableStateOf(false) }
    var showWordMotionLatinWaveDialog by remember { mutableStateOf(false) }
    var showWordHighlightOpacityDialog by remember { mutableStateOf(false) }

    fun updateSyllableSettings(
        relativeProgress: Boolean = syllableRelative,
        relativeHighlight: Boolean = syllableHighlight,
        lineDisplayValue: Boolean = lineDisplay
    ) {
        val state = SyllablePreferencePolicy.normalize(
            relativeProgress = relativeProgress,
            relativeHighlight = relativeHighlight,
            lineDisplay = lineDisplayValue
        )
        lineDisplay = state.lineDisplay
        syllableRelative = state.relativeProgress
        syllableHighlight = state.relativeHighlight
        saveConfig(RootConstants.KEY_HOOK_SYLLABLE_LINE_DISPLAY, state.lineDisplay)
        saveConfig(RootConstants.KEY_HOOK_SYLLABLE_RELATIVE, state.relativeProgress)
        saveConfig(RootConstants.KEY_HOOK_SYLLABLE_HIGHLIGHT, state.relativeHighlight)
    }

    FloatInputDialog(
        show = showWordMotionCjkLiftDialog,
        title = stringResource(id = R.string.title_word_motion_cjk_lift),
        label = stringResource(id = R.string.label_word_motion_lift_range),
        initialValue = wordMotionCjkLift,
        min = RootConstants.MIN_HOOK_WORD_MOTION_LIFT,
        max = RootConstants.MAX_HOOK_WORD_MOTION_LIFT,
        onDismiss = { showWordMotionCjkLiftDialog = false },
        onConfirm = { value ->
            val normalized = WordMotionPreferencePolicy.normalizeLiftFactor(value)
            wordMotionCjkLift = normalized
            saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT, normalized)
        }
    )
    FloatInputDialog(
        show = showWordMotionCjkWaveDialog,
        title = stringResource(id = R.string.title_word_motion_cjk_wave),
        label = stringResource(id = R.string.label_word_motion_wave_range),
        initialValue = wordMotionCjkWave,
        min = RootConstants.MIN_HOOK_WORD_MOTION_WAVE,
        max = RootConstants.MAX_HOOK_WORD_MOTION_WAVE,
        onDismiss = { showWordMotionCjkWaveDialog = false },
        onConfirm = { value ->
            val normalized = WordMotionPreferencePolicy.normalizeWaveFactor(value)
            wordMotionCjkWave = normalized
            saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE, normalized)
        }
    )
    FloatInputDialog(
        show = showWordMotionLatinLiftDialog,
        title = stringResource(id = R.string.title_word_motion_latin_lift),
        label = stringResource(id = R.string.label_word_motion_lift_range),
        initialValue = wordMotionLatinLift,
        min = RootConstants.MIN_HOOK_WORD_MOTION_LIFT,
        max = RootConstants.MAX_HOOK_WORD_MOTION_LIFT,
        onDismiss = { showWordMotionLatinLiftDialog = false },
        onConfirm = { value ->
            val normalized = WordMotionPreferencePolicy.normalizeLiftFactor(value)
            wordMotionLatinLift = normalized
            saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT, normalized)
        }
    )
    FloatInputDialog(
        show = showWordMotionLatinWaveDialog,
        title = stringResource(id = R.string.title_word_motion_latin_wave),
        label = stringResource(id = R.string.label_word_motion_wave_range),
        initialValue = wordMotionLatinWave,
        min = RootConstants.MIN_HOOK_WORD_MOTION_WAVE,
        max = RootConstants.MAX_HOOK_WORD_MOTION_WAVE,
        onDismiss = { showWordMotionLatinWaveDialog = false },
        onConfirm = { value ->
            val normalized = WordMotionPreferencePolicy.normalizeWaveFactor(value)
            wordMotionLatinWave = normalized
            saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE, normalized)
        }
    )
    DualOpacityInputDialog(
        show = showWordHighlightOpacityDialog,
        title = stringResource(id = R.string.title_word_highlight_opacity),
        label = stringResource(id = R.string.label_word_highlight_sung_opacity_range),
        firstTabValue = wordHighlightUnsungOpacity,
        secondTabValue = wordHighlightSungOpacity,
        min = RootConstants.MIN_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY,
        max = RootConstants.MAX_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY,
        firstTabPreviewColor = MiuixTheme.colorScheme.onSurface,
        secondTabPreviewColor = MiuixTheme.colorScheme.onSurface,
        tabTitles = listOf(
            stringResource(id = R.string.tab_word_highlight_unsung),
            stringResource(id = R.string.tab_word_highlight_sung),
        ),
        onDismiss = { showWordHighlightOpacityDialog = false },
        onConfirm = { unsungValue, sungValue ->
            val normalizedSung = WordHighlightPreferencePolicy.normalizeSungOpacity(sungValue)
            val normalizedUnsung = WordHighlightPreferencePolicy.normalizeUnsungOpacity(unsungValue)
            wordHighlightSungOpacity = normalizedSung
            wordHighlightUnsungOpacity = normalizedUnsung
            saveConfig(RootConstants.KEY_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY, normalizedSung)
            saveConfig(RootConstants.KEY_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY, normalizedUnsung)
        }
    )

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.VerbatimLyric,
        listState = lazyListState,
        itemIndexForSetting = { 0 },
        isSettingCollapsed = { id ->
            when (id) {
                "vl_highlight_opacity", "vl_gradient", "vl_motion" ->
                    wordEffect != RootConstants.WORD_EFFECT_HIGHLIGHT
                "vl_latin_by_character" ->
                    wordEffect != RootConstants.WORD_EFFECT_HIGHLIGHT || !wordMotionEnabled
                "vl_cjk_lift", "vl_cjk_wave", "vl_latin_lift", "vl_latin_wave" ->
                    wordEffect != RootConstants.WORD_EFFECT_HIGHLIGHT || !wordMotionEnabled || !geekMode
                "vl_reveal_anim", "vl_anim_speed" ->
                    wordEffect != RootConstants.WORD_EFFECT_REVEAL
                else -> false
            }
        },
    )

    XposedLyricSettingPage(
        title = stringResource(id = R.string.title_verbatim_lyric),
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        verbatimLyricSections(
            wordEffect = wordEffect,
            onWordEffectChange = {
                wordEffect = it
                saveConfig(RootConstants.KEY_HOOK_WORD_EFFECT, it)
            },
            wordRevealAnimation = wordRevealAnimation,
            onWordRevealAnimationChange = {
                wordRevealAnimation = it
                saveConfig(RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION, it)
            },
            wordRevealSpeedRate = wordRevealSpeedRate,
            onWordRevealSpeedRateChange = {
                wordRevealSpeedRate = it
                saveConfig(RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE, it)
            },
            gradientStyle = gradientStyle,
            onGradientStyleChange = {
                gradientStyle = it
                saveConfig(RootConstants.KEY_HOOK_GRADIENT_PROGRESS, it)
            },
            wordHighlightSungOpacity = wordHighlightSungOpacity,
            wordHighlightUnsungOpacity = wordHighlightUnsungOpacity,
            onWordHighlightOpacityClick = {
                showWordHighlightOpacityDialog = true
            },
            geekMode = geekMode,
            lineDisplay = lineDisplay,
            onLineDisplayChange = {
                updateSyllableSettings(lineDisplayValue = it)
            },
            syllableRelative = syllableRelative,
            onSyllableRelativeChange = {
                updateSyllableSettings(relativeProgress = it)
            },
            syllableHighlight = syllableHighlight,
            onSyllableHighlightChange = {
                updateSyllableSettings(
                    relativeHighlight = it,
                    lineDisplayValue = if (it) false else lineDisplay
                )
            },
            wordMotionEnabled = wordMotionEnabled,
            onWordMotionEnabledChange = {
                wordMotionEnabled = it
                saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_ENABLED, it)
            },
            wordMotionLatinByCharacter = wordMotionLatinByCharacter,
            onWordMotionLatinByCharacterChange = {
                wordMotionLatinByCharacter = it
                saveConfig(RootConstants.KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER, it)
            },
            wordMotionCjkLift = wordMotionCjkLift,
            onWordMotionCjkLiftClick = { showWordMotionCjkLiftDialog = true },
            wordMotionCjkWave = wordMotionCjkWave,
            onWordMotionCjkWaveClick = { showWordMotionCjkWaveDialog = true },
            wordMotionLatinLift = wordMotionLatinLift,
            onWordMotionLatinLiftClick = { showWordMotionLatinLiftDialog = true },
            wordMotionLatinWave = wordMotionLatinWave,
            onWordMotionLatinWaveClick = { showWordMotionLatinWaveDialog = true }
        )
    }
}
