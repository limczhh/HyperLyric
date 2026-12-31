// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement

import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.*

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheEntry
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.enhancement.AiTranslationLanguageSettings
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementConstants
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.getFloatCompat
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.MultiSelectDialog
import com.lidesheng.hyperlyric.ui.component.dialog.MultiSelectDialogOption
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.utils.rememberExternalLinkOpener
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme


private const val AMLL_KEY_ENABLED = RootConstants.KEY_HOOK_AMLL_TTML_ENABLE
private const val AMLL_KEY_PLATFORM_PROBE = RootConstants.KEY_HOOK_AMLL_TTML_PLATFORM_PROBE
private const val AMLL_KEY_API_BASE_URL = RootConstants.KEY_HOOK_AMLL_TTML_API_BASE_URL
private const val AMLL_KEY_DUET_PERFORMANCE = RootConstants.KEY_HOOK_AMLL_TTML_DUET_PERFORMANCE
private const val AMLL_KEY_SHOW_AUTHOR = RootConstants.KEY_HOOK_AMLL_TTML_SHOW_AUTHOR
private const val AMLL_KEY_CACHE_MAX_ENTRIES = RootConstants.KEY_HOOK_AMLL_TTML_CACHE_MAX_ENTRIES

private const val AMLL_READY_PLAYLIST_URL = "https://music.163.com/m/playlist?id=13303023713"
private const val AMLL_TTML_DB_URL = "https://github.com/amll-dev/amll-ttml-db"

@Composable
internal fun AmllTtmlSettingsPage() {
    val prefs = rememberLyricEnhancementPrefs()
    val saveConfig = rememberLyricEnhancementConfigSaver(prefs)
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val onOpenLink = rememberExternalLinkOpener(snackbarHostState)
    var enabled by remember(prefs) {
        mutableStateOf(prefs.getBoolean(AMLL_KEY_ENABLED, false))
    }
    var platformProbe by remember(prefs) {
        mutableStateOf(prefs.getBoolean(AMLL_KEY_PLATFORM_PROBE, true))
    }
    var apiBaseUrl by remember(prefs) {
        mutableStateOf(
            prefs.getString(
                AMLL_KEY_API_BASE_URL,
                RootConstants.DEFAULT_HOOK_AMLL_TTML_API_BASE_URL
            ) ?: RootConstants.DEFAULT_HOOK_AMLL_TTML_API_BASE_URL
        )
    }
    var duetPerformance by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                AMLL_KEY_DUET_PERFORMANCE,
                RootConstants.DEFAULT_HOOK_AMLL_TTML_DUET_PERFORMANCE
            )
        )
    }
    var showAuthor by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                AMLL_KEY_SHOW_AUTHOR,
                RootConstants.DEFAULT_HOOK_AMLL_TTML_SHOW_AUTHOR
            )
        )
    }
    var cacheMaxEntries by remember(prefs) {
        mutableIntStateOf(
            RootConstants.normalizeLyricEnhancementCacheMaxEntries(
                prefs.getInt(
                    AMLL_KEY_CACHE_MAX_ENTRIES,
                    RootConstants.DEFAULT_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES
                )
            )
        )
    }
    var showApiBaseUrlDialog by remember { mutableStateOf(false) }
    var showCacheMaxDialog by remember { mutableStateOf(false) }
    var holdCacheMaxDialog by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.LyricEnhancementSettings(LyricEnhancementConstants.AMLL_TTML_FEATURE_ID),
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "amll_enable" -> 0
                "amll_probe", "amll_base_url", "amll_duet", "amll_show_author",
                "amll_ready_playlist", "amll_database" -> 1
                "amll_cache_limit", "amll_cache_manage" -> 3
                else -> null
            }
        }
    )

    XposedLyricSettingPage(
        title = stringResource(R.string.title_amll_ttml),
        snackbarHostState = snackbarHostState,
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        item(key = "amll_enable") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("amll_enable"),
                    title = stringResource(R.string.title_enable),
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        saveConfig(AMLL_KEY_ENABLED, it)
                    }
                )
            }
        }
        item(key = "amll_settings") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("amll_probe"),
                    title = stringResource(R.string.title_amll_platform_probe),
                    summary = stringResource(R.string.summary_amll_platform_probe),
                    enabled = enabled,
                    checked = platformProbe,
                    onCheckedChange = {
                        platformProbe = it
                        saveConfig(AMLL_KEY_PLATFORM_PROBE, it)
                    }
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("amll_base_url"),
                    title = stringResource(R.string.title_amll_api_base_url),
                    summary = apiBaseUrl,
                    onClick = { showApiBaseUrlDialog = true }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("amll_duet"),
                    title = stringResource(R.string.title_amll_duet_performance),
                    summary = stringResource(R.string.summary_amll_duet_performance),
                    enabled = enabled,
                    checked = duetPerformance,
                    onCheckedChange = {
                        duetPerformance = it
                        saveConfig(AMLL_KEY_DUET_PERFORMANCE, it)
                    }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("amll_show_author"),
                    title = stringResource(R.string.title_amll_show_author),
                    summary = stringResource(R.string.summary_amll_show_author),
                    enabled = enabled,
                    checked = showAuthor,
                    onCheckedChange = {
                        showAuthor = it
                        saveConfig(AMLL_KEY_SHOW_AUTHOR, it)
                    }
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("amll_ready_playlist"),
                    title = stringResource(R.string.title_amll_ready_playlist),
                    onClick = {
                        onOpenLink(AMLL_READY_PLAYLIST_URL)
                    }
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("amll_database"),
                    title = stringResource(R.string.title_amll_ttml_database),
                    onClick = {
                        onOpenLink(AMLL_TTML_DB_URL)
                    }
                )
            }
        }
        item(key = "amll_cache_title") {
            SmallTitle(text = stringResource(R.string.title_lyric_enhancement_cache))
        }
        item(key = "amll_cache") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                LyricEnhancementCacheSummaryContent(
                    featureId = LyricEnhancementConstants.AMLL_TTML_FEATURE_ID,
                    refreshTrigger = AmllTtmlCacheEntriesVersion.version
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                AnimatedVisibility(visible = geekMode) {
                    ArrowPreference(
                        modifier = Modifier.searchHighlightTarget("amll_cache_limit"),
                        title = stringResource(R.string.title_lyric_enhancement_cache_limit),
                        endActions = {
                            Text(
                                text = stringResource(R.string.unit_lyric_enhancement_cache_songs, cacheMaxEntries),
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        },
                        holdDownState = holdCacheMaxDialog,
                        onClick = { holdCacheMaxDialog = true; showCacheMaxDialog = true }
                    )
                }
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("amll_cache_manage"),
                    title = stringResource(R.string.title_lyric_enhancement_cache_manage),
                    summary = stringResource(R.string.summary_amll_ttml_cache),
                    onClick = { navigator.navigate(Route.AmllTtmlCache) }
                )
            }
        }
    }

    NumberInputDialog(
        show = showCacheMaxDialog,
        title = stringResource(R.string.title_lyric_enhancement_cache_limit),
        label = "",
        summary = stringResource(R.string.summary_lyric_enhancement_cache_limit),
        initialValue = cacheMaxEntries,
        min = RootConstants.MIN_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES,
        max = RootConstants.MAX_HOOK_LYRIC_ENHANCEMENT_CACHE_MAX_ENTRIES,
        onDismiss = { showCacheMaxDialog = false },
        onDismissFinished = { if (!showCacheMaxDialog) holdCacheMaxDialog = false },
        onConfirm = {
            val normalized = RootConstants.normalizeLyricEnhancementCacheMaxEntries(it)
            cacheMaxEntries = normalized
            saveConfig(AMLL_KEY_CACHE_MAX_ENTRIES, normalized)
        }
    )

    TextInputDialog(
        show = showApiBaseUrlDialog,
        title = stringResource(R.string.title_amll_api_base_url),
        summary = stringResource(R.string.summary_amll_api_base_url),
        initialValue = apiBaseUrl,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        onDismiss = { showApiBaseUrlDialog = false },
        onConfirm = {
            apiBaseUrl = it.trim()
            saveConfig(AMLL_KEY_API_BASE_URL, apiBaseUrl)
        }
    )
}

