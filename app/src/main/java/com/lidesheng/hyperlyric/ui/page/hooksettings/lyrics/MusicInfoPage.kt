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
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.common.MusicInfoLayoutPolicy
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog

private const val MAX_METADATA_MARQUEE_DELAY_MS = 20_000

@Composable
fun MusicInfoPage() {
    val prefs = rememberHookPrefs()
    val saveConfig = rememberHookConfigSaver(prefs)
    val context = LocalContext.current
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }

    var firstLine by remember(prefs) {
        mutableStateOf(
            readFields(
                prefs = prefs,
                key = RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
                defaultFields = MusicInfoLayoutPolicy.defaultFirstLine
            )
        )
    }
    var secondLine by remember(prefs) {
        mutableStateOf(
            readFields(
                prefs = prefs,
                key = RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE,
                defaultFields = MusicInfoLayoutPolicy.defaultSecondLine
            )
        )
    }
    var separator by remember(prefs) {
        mutableStateOf(
            ContentLayoutSeparator.values().firstOrNull {
                it.key == MusicInfoLayoutPolicy.readSeparator(prefs)
            } ?: ContentLayoutSeparator.Hyphen
        )
    }
    var musicInfoAlignment by remember(prefs) {
        mutableStateOf(
            ContentLayoutAlignment.fromValue(
                RootConstants.normalizeHookContentAlignment(
                    prefs.getInt(
                        RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT,
                        RootConstants.DEFAULT_HOOK_MUSIC_INFO_ALIGNMENT
                    )
                )
            )
        )
    }
    var hideTitleAlias by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS,
                RootConstants.DEFAULT_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS
            )
        )
    }

    var marqueeMetadataMode by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_MODE
            )
        )
    }
    var marqueeMetadataSpeed by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_SPEED
            )
        )
    }
    var marqueeMetadataDelay by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_DELAY
            )
        )
    }
    var marqueeMetadataInfinite by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_INFINITE
            )
        )
    }
    var marqueeMetadataLoopDelay by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_LOOP_DELAY
            )
        )
    }

    var editingRow by remember { mutableStateOf<Int?>(null) }
    var showEditingSheet by remember { mutableStateOf(false) }
    var showMarqueeMetadataSpeedDialog by remember { mutableStateOf(false) }
    var showMarqueeMetadataDelayDialog by remember { mutableStateOf(false) }
    var showMarqueeMetadataLoopDialog by remember { mutableStateOf(false) }

    val currentEditingRow = editingRow
    val currentFields = when (currentEditingRow) {
        0 -> firstLine
        1 -> secondLine
        else -> emptyList()
    }
    val availableFields = ContentLayoutField.values().toList()

    ContentLayoutEditorBottomSheet(
        show = showEditingSheet,
        title = stringResource(
            id = if (currentEditingRow == 1) {
                R.string.title_content_layout_second_line
            } else {
                R.string.title_content_layout_first_line
            }
        ),
        currentFields = currentFields,
        availableFields = availableFields,
        requireSelection = currentEditingRow == 0,
        onDismiss = { showEditingSheet = false },
        onDismissFinished = { if (!showEditingSheet) editingRow = null },
        onConfirm = { selectedFields ->
            when (currentEditingRow) {
                0 -> {
                    if (selectedFields.isNotEmpty()) {
                        firstLine = selectedFields
                        PrefsBridge.putString(
                            RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE,
                            selectedFields.joinToString(",") { it.key }
                        )
                    }
                }

                1 -> {
                    secondLine = selectedFields
                    PrefsBridge.putString(
                        RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE,
                        selectedFields.joinToString(",") { it.key }
                    )
                }
            }
        }
    )

    NumberInputDialog(
        show = showMarqueeMetadataSpeedDialog,
        title = stringResource(id = R.string.title_marquee_metadata_speed),
        label = stringResource(id = R.string.label_marquee_speed_range),
        initialValue = marqueeMetadataSpeed,
        min = 5,
        max = 100,
        onDismiss = { showMarqueeMetadataSpeedDialog = false },
        onConfirm = { value ->
            marqueeMetadataSpeed = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED, value)
        }
    )
    NumberInputDialog(
        show = showMarqueeMetadataDelayDialog,
        title = stringResource(id = R.string.title_marquee_metadata_delay),
        label = stringResource(id = R.string.label_marquee_metadata_delay_range),
        initialValue = marqueeMetadataDelay,
        min = 0,
        max = MAX_METADATA_MARQUEE_DELAY_MS,
        onDismiss = { showMarqueeMetadataDelayDialog = false },
        onConfirm = { value ->
            marqueeMetadataDelay = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY, value)
        }
    )
    NumberInputDialog(
        show = showMarqueeMetadataLoopDialog,
        title = stringResource(id = R.string.title_marquee_metadata_loop),
        label = stringResource(id = R.string.label_marquee_metadata_loop_range),
        initialValue = marqueeMetadataLoopDelay,
        min = 0,
        max = MAX_METADATA_MARQUEE_DELAY_MS,
        onDismiss = { showMarqueeMetadataLoopDialog = false },
        onConfirm = { value ->
            marqueeMetadataLoopDelay = value
            saveConfig(RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY, value)
        }
    )

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.MusicInfoSettings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "mi_alignment", "mi_hide_alias" -> 1
                "mi_first_line", "mi_second_line", "mi_separator" -> 2
                "mi_marquee_mode", "mi_marquee_speed", "mi_marquee_delay",
                "mi_marquee_infinite", "mi_marquee_loop" -> 4
                else -> null
            }
        }
    )

    XposedLyricSettingPage(
        title = stringResource(id = R.string.title_content_layout_music_info),
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        musicInfoSettingsSections(
            geekMode = geekMode,
            firstLine = firstLine,
            secondLine = secondLine,
            separator = separator,
            onEditField = { editingRow = it; showEditingSheet = true },
            onSeparatorChange = {
                separator = it
                PrefsBridge.putString(
                    RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SEPARATOR,
                    it.key
                )
            },
            musicInfoAlignment = musicInfoAlignment,
            onMusicInfoAlignmentChange = {
                musicInfoAlignment = it
                PrefsBridge.putInt(RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT, it.value)
            },
            hideTitleAlias = hideTitleAlias,
            onHideTitleAliasChange = {
                hideTitleAlias = it
                PrefsBridge.putBoolean(
                    RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_HIDE_TITLE_ALIAS,
                    it
                )
            },
            marqueeMetadataMode = marqueeMetadataMode,
            onMarqueeMetadataModeChange = {
                marqueeMetadataMode = it
                saveConfig(RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE, it)
            },
            marqueeMetadataSpeed = marqueeMetadataSpeed,
            onMarqueeMetadataSpeedClick = { showMarqueeMetadataSpeedDialog = true },
            marqueeMetadataDelay = marqueeMetadataDelay,
            onMarqueeMetadataDelayClick = { showMarqueeMetadataDelayDialog = true },
            marqueeMetadataInfinite = marqueeMetadataInfinite,
            onMarqueeMetadataInfiniteChange = {
                marqueeMetadataInfinite = it
                saveConfig(RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE, it)
            },
            marqueeMetadataLoopDelay = marqueeMetadataLoopDelay,
            onMarqueeMetadataLoopClick = { showMarqueeMetadataLoopDialog = true }
        )
    }
}

private fun readFields(
    prefs: android.content.SharedPreferences,
    key: String,
    defaultFields: List<String>
): List<ContentLayoutField> {
    return MusicInfoLayoutPolicy.readFields(prefs, key, defaultFields)
        .mapNotNull { storedKey ->
            ContentLayoutField.values().firstOrNull { it.key == storedKey }
        }
}
