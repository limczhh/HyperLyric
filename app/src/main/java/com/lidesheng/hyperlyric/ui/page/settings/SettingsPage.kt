// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.settings

import com.lidesheng.hyperlyric.ui.utils.AppIconManager
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.SearchHighlightController
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun setExcludeFromRecents(context: Context, exclude: Boolean) {
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        am.appTasks?.forEach { it.setExcludeFromRecents(exclude) }
    } catch (_: Exception) {
    }
}

@Composable
fun SettingsPage() {
    val navigator = LocalNavigator.current

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.Settings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "app_exclude_recents", "app_hide_icon", "app_update_restart_prompt" -> 1
                "app_backup", "app_restore" -> 3
                "app_log_level", "app_view_logs" -> 5
                else -> null
            }
        }
    )
    val snackbarHostState = remember { SnackbarHostState() }
    val backupRestoreHelper =
        com.lidesheng.hyperlyric.ui.utils.rememberBackupRestoreHelper(snackbarHostState)

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_settings_page),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = lazyListState.canScrollBackward,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val top = innerPadding.calculateTopPadding()
        val bottom = innerPadding.calculateBottomPadding()
        val contentPadding = pageContentPadding(innerPadding, extraBottom = 16.dp)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            ProvideSearchHighlight(highlight) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .pageScrollModifiers(
                        enableScrollEndHaptic = true,
                        showTopAppBar = true,
                        topAppBarScrollBehavior = topAppBarScrollBehavior
                    ),
                contentPadding = contentPadding,
            ) {
                settingsSections(backupRestoreHelper, highlight)
            }
            }
        }
    }
}

private fun LazyListScope.settingsSections(
    backupRestoreHelper: com.lidesheng.hyperlyric.ui.utils.BackupRestoreHelper,
    highlight: SearchHighlightController? = null,
) {
    item(key = "personalization_title") {
        SmallTitle(text = stringResource(R.string.title_personalization))
    }
    item(key = "personalization_content") {
        val context = LocalContext.current
        val navigator = com.lidesheng.hyperlyric.ui.navigation.LocalNavigator.current
        val prefs =
            remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }

        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(R.string.title_theme_settings),
                    onClick = { navigator.navigate(Route.ThemeSettings) }
                )
                var excludeFromRecents by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_EXCLUDE_FROM_RECENTS,
                            UIConstants.DEFAULT_EXCLUDE_FROM_RECENTS
                        )
                    )
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_exclude_recents"),
                    title = stringResource(R.string.title_exclude_from_recents),
                    checked = excludeFromRecents,
                    onCheckedChange = {
                        excludeFromRecents = it; prefs.edit {
                        putBoolean(
                            UIConstants.KEY_EXCLUDE_FROM_RECENTS,
                            it
                        )
                    }; setExcludeFromRecents(context, it)
                    })
                var hideLauncherIcon by remember {
                    mutableStateOf(AppIconManager.isHidden(context))
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_hide_icon"),
                    title = stringResource(R.string.title_hide_launcher_icon),
                    checked = hideLauncherIcon,
                    onCheckedChange = { isHidden ->
                        hideLauncherIcon = isHidden
                        AppIconManager.setHidden(context, isHidden)
                    }
                )
                var updateRestartPrompt by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_UPDATE_RESTART_PROMPT,
                            UIConstants.DEFAULT_UPDATE_RESTART_PROMPT
                        )
                    )
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_update_restart_prompt"),
                    title = stringResource(R.string.title_update_restart_prompt),
                    checked = updateRestartPrompt,
                    onCheckedChange = {
                        updateRestartPrompt = it
                        prefs.edit {
                            putBoolean(UIConstants.KEY_UPDATE_RESTART_PROMPT, it)
                        }
                    }
                )
            }
        }
    }
    item(key = "config_management_title") {
        SmallTitle(text = stringResource(R.string.title_config_management))
    }
    item(key = "config_management_content") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("app_backup"),
                    title = stringResource(R.string.title_backup),
                    onClick = { backupRestoreHelper.launchBackup() })
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("app_restore"),
                    title = stringResource(R.string.title_restore),
                    onClick = { backupRestoreHelper.launchRestore() })
            }
        }
    }
    item(key = "debug_info_title") {
        SmallTitle(text = stringResource(R.string.title_debug_info))
    }
    item(key = "debug_info_content") {
        val navigator = LocalNavigator.current
        val context = LocalContext.current
        val prefs =
            remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
        var logLevel by remember {
            mutableIntStateOf(
                prefs.getInt(
                    UIConstants.KEY_LOG_LEVEL,
                    UIConstants.DEFAULT_LOG_LEVEL
                )
            )
        }
        val logLevelOptions = listOf(
            stringResource(R.string.log_level_normal),
            stringResource(R.string.log_level_verbose)
        )
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("app_log_level"),
                    title = stringResource(R.string.title_log_level),
                    items = logLevelOptions,
                    selectedIndex = logLevel,
                    onSelectedIndexChange = {
                        logLevel = it
                        prefs.edit { putInt(UIConstants.KEY_LOG_LEVEL, it) }
                        PrefsBridge.putInt(UIConstants.KEY_LOG_LEVEL, it)
                    }
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("app_view_logs"),
                    title = stringResource(R.string.title_view_logs),
                    onClick = {
                        navigator.navigate(Route.Log)
                    }
                )
            }
        }
    }
}
