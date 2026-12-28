package com.lidesheng.hyperlyric.ui.page.notification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.feature.lyric.commonMusicApps
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

fun LazyListScope.notificationOverviewSections(
    state: NotificationLyricUiState,
    actions: NotificationLyricActions,
    onNotificationSettingsClick: () -> Unit,
    onWhitelistClick: () -> Unit
) {
    // 启用 + 歌词源 + 通知类型
    item(key = "enable_and_source") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                SwitchPreference(
                    title = stringResource(R.string.title_enable),
                    checked = state.dynamicIslandEnabled,
                    onCheckedChange = actions::onDynamicIslandToggle
                )

                val lyricSourceOptions = remember {
                    listOf(
                        R.string.option_service_lyric_source_auto,
                        R.string.option_service_lyric_source_online,
                        R.string.lyric_source_lyricon,
                        R.string.lyric_source_superlyric
                    )
                }.map { stringResource(id = it) }

                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_source"),
                    title = stringResource(R.string.title_service_lyric_source),
                    items = lyricSourceOptions,
                    selectedIndex = ServiceConstants.normalizeLyricSource(state.lyricSource),
                    onSelectedIndexChange = actions::onLyricSourceChange
                )

                val notificationTypeOptions = remember {
                    listOf(R.string.option_notification_live, R.string.option_notification_focus)
                }.map { stringResource(id = it) }

                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_type"),
                    title = stringResource(R.string.title_notification_type),
                    items = notificationTypeOptions,
                    selectedIndex = state.notificationType,
                    onSelectedIndexChange = actions::onNotificationTypeChange
                )
            }
        }
    }

    // 子页面入口：通知设置 & 歌词白名单
    item(key = "subpage_entries") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(R.string.title_notification_settings),
                    onClick = onNotificationSettingsClick
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_whitelist"),
                    title = stringResource(R.string.title_lyric_whitelist),
                    onClick = onWhitelistClick
                )
            }
        }
    }

    // 高级功能
    item(key = "advanced_features_title") {
        SmallTitle(text = stringResource(R.string.title_advanced_features))
    }

    item(key = "advanced_features_content") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(R.string.title_autostart),
                    onClick = actions::onAutostartClick
                )
                ArrowPreference(
                    title = stringResource(R.string.title_battery_optimization),
                    onClick = actions::onBatteryOptimizationClick
                )
                AnimatedVisibility(visible = state.notificationType == 1) {
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("dyn_bypass_limit"),
                        title = stringResource(R.string.title_bypass_focus_limit),
                        summary = stringResource(R.string.summary_bypass_focus_limit),
                        checked = state.bypassFocusLimitEnabled,
                        onCheckedChange = actions::onBypassFocusLimitToggle
                    )
                }
            }
        }
    }
}

fun LazyListScope.islandSettingsSections(
    state: NotificationLyricUiState,
    actions: NotificationLyricActions
) {
    item(key = "island_settings_content") {
        IslandSettingsCard(state = state, actions = actions)
    }
}

fun LazyListScope.notificationSettingsSections(
    state: NotificationLyricUiState,
    actions: NotificationLyricActions
) {
    item(key = "notification_settings_content") {
        NotificationSettingsCard(state = state, actions = actions)
    }
}

@Composable
private fun IslandSettingsCard(
    state: NotificationLyricUiState,
    actions: NotificationLyricActions
) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            val iconStyleOptions = remember(state.notificationType) {
                if (state.notificationType == 1) {
                    listOf(
                        R.string.option_icon_style_note,
                        R.string.option_icon_style_rounded,
                        R.string.option_icon_style_circular,
                        R.string.option_icon_style_none
                    )
                } else {
                    listOf(
                        R.string.option_icon_style_note,
                        R.string.option_icon_style_rounded,
                        R.string.option_icon_style_circular
                    )
                }
            }.map { stringResource(id = it) }

            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("dyn_left_icon"),
                title = stringResource(R.string.title_island_left_icon),
                items = iconStyleOptions,
                selectedIndex = state.islandLeftIconStyle,
                onSelectedIndexChange = actions::onIslandLeftIconStyleChange
            )

            AnimatedVisibility(visible = state.notificationType == 1 && state.islandLeftIconStyle in 0..2) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_disable_split"),
                    title = stringResource(R.string.title_disable_lyric_split),
                    checked = state.disableLyricSplitEnabled,
                    onCheckedChange = actions::onDisableLyricSplitToggle
                )
            }

            AnimatedVisibility(visible = state.notificationType == 1) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_highlight_color"),
                    title = stringResource(R.string.title_lyric_highlight_color),
                    checked = state.highlightColorEnabled,
                    onCheckedChange = actions::onHighlightColorToggle
                )
            }

            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("dyn_limit_width"),
                title = stringResource(R.string.title_limit_width),
                summary = stringResource(R.string.summary_experimental),
                checked = state.limitWidthEnabled,
                onCheckedChange = actions::onLimitWidthToggle
            )

            AnimatedVisibility(visible = state.limitWidthEnabled) {
                var sliderDragValue by remember(state.maxWidth) { mutableIntStateOf(state.maxWidth) }
                BasicComponent(
                    title = stringResource(R.string.title_limit_width_desc),
                    summary = stringResource(R.string.summary_limit_width),
                    endActions = {
                        Text(
                            "$sliderDragValue",
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    bottomAction = {
                        Slider(
                            value = sliderDragValue.toFloat(),
                            onValueChange = {
                                sliderDragValue = it.toInt()
                            },
                            onValueChangeFinished = {
                                actions.onMaxWidthChange(sliderDragValue)
                            },
                            valueRange = 100f..720f
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun NotificationSettingsCard(
    state: NotificationLyricUiState,
    actions: NotificationLyricActions
) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            AnimatedVisibility(visible = state.notificationType == 1) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_focus_show"),
                    title = stringResource(R.string.title_focus_show_notification),
                    summary = stringResource(R.string.summary_focus_show_notification),
                    checked = state.focusShowNotificationEnabled,
                    onCheckedChange = actions::onFocusShowNotificationToggle
                )
            }
            val clickOptions = remember {
                listOf(
                    R.string.option_click_pause,
                    R.string.option_click_open_app,
                    R.string.option_click_open_media
                )
            }.map { stringResource(id = it) }
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("dyn_notif_click"),
                title = stringResource(R.string.title_notification_click),
                items = clickOptions,
                selectedIndex = state.notificationClickAction,
                onSelectedIndexChange = actions::onNotificationClickActionChange
            )

            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("dyn_show_progress"),
                title = stringResource(R.string.title_show_progress),
                summary = stringResource(R.string.summary_show_progress),
                checked = state.showProgressEnabled,
                onCheckedChange = actions::onShowProgressToggle
            )

            AnimatedVisibility(visible = state.showProgressEnabled) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_progress_color"),
                    title = stringResource(R.string.title_progress_color),
                    summary = stringResource(R.string.summary_progress_color),
                    checked = state.progressColorEnabled,
                    onCheckedChange = actions::onProgressColorToggle
                )
            }

            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("dyn_show_album_art"),
                title = stringResource(R.string.title_show_album_art),
                checked = state.showAlbumArtEnabled,
                onCheckedChange = actions::onShowAlbumArtToggle
            )

            val focusStyleOptions = remember { listOf("OS2", "OS3") }
            AnimatedVisibility(visible = state.notificationType == 1) {
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_focus_style"),
                    title = stringResource(R.string.title_focus_style),
                    items = focusStyleOptions,
                    selectedIndex = 1 - state.focusNotificationType,
                    onSelectedIndexChange = { index ->
                        actions.onFocusNotificationTypeChange(1 - index)
                    }
                )
            }

            val normalTitleOptions = remember {
                listOf(
                    R.string.option_info_none,
                    R.string.option_info_title,
                    R.string.option_info_artist,
                    R.string.option_info_album,
                    R.string.option_info_title_artist,
                    R.string.option_info_artist_title,
                    R.string.option_info_artist_album
                )
            }.map { stringResource(id = it) }
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("dyn_song_info"),
                title = stringResource(R.string.title_song_info),
                items = normalTitleOptions,
                selectedIndex = state.normalNotificationTitleStyle,
                onSelectedIndexChange = actions::onNormalNotificationTitleStyleChange
            )

            AnimatedVisibility(visible = state.notificationType == 1) {
                SwitchPreference(
                    title = stringResource(R.string.title_song_info_highlight_color),
                    checked = state.songInfoHighlightColorEnabled,
                    onCheckedChange = actions::onSongInfoHighlightColorToggle
                )
            }
        }
    }
}

fun LazyListScope.whitelistSections(
    whitelist: List<String>,
    onAddClick: () -> Unit,
    showAddDialog: Boolean,
    onDeleteClick: (String) -> Unit,
    showDeleteDialog: Boolean,
    packageToDelete: String
) {
    item(key = "add_whitelist_button") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            ArrowPreference(
                title = stringResource(R.string.title_add_whitelist),
                onClick = onAddClick,
                holdDownState = showAddDialog
            )
        }
    }

    item(key = "added_apps_title") {
        SmallTitle(text = stringResource(R.string.title_added_apps))
    }

    if (whitelist.isNotEmpty()) {
        whitelist.forEach { packageName ->
            item(key = packageName) {
                val appName = commonMusicApps[packageName]
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp)
                        .fillMaxWidth()
                ) {
                    BasicComponent(
                        title = appName ?: packageName,
                        summary = if (appName != null) packageName else null,
                        endActions = {
                            IconButton(onClick = { onDeleteClick(packageName) }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            }
                        },
                        onClick = { onDeleteClick(packageName) },
                        holdDownState = showDeleteDialog && packageToDelete == packageName
                    )
                }
            }
        }
    } else {
        item(key = "no_whitelist") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                BasicComponent(
                    title = stringResource(R.string.title_no_whitelist),
                )
            }
        }
    }
    item(key = "whitelist_bottom_spacer") {
        Spacer(modifier = Modifier.height(20.dp))
    }
}
