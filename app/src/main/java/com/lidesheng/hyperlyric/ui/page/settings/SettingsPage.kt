package com.lidesheng.hyperlyric.ui.page.settings

import com.lidesheng.hyperlyric.ui.utils.AppIconManager
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.dialogButtonSpacing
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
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
                "app_exclude_recents", "app_hide_icon", "app_geek_mode" -> 1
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
                var geekMode by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_GEEK_MODE,
                            UIConstants.DEFAULT_GEEK_MODE
                        )
                    )
                }
                var showDisableGeekModeDialog by remember { mutableStateOf(false) }
                var showGeekModeInfoSheet by remember { mutableStateOf(false) }
                AdaptiveDialog(
                    title = stringResource(R.string.dialog_disable_geek_mode_title),
                    summary = stringResource(R.string.dialog_disable_geek_mode_summary),
                    show = showDisableGeekModeDialog,
                    onDismissRequest = { showDisableGeekModeDialog = false },
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AdaptiveDialogButton(
                            text = stringResource(R.string.action_keep_active),
                            onClick = {
                                showDisableGeekModeDialog = false
                                PrefsBridge.putBoolean(
                                    com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                    true
                                )
                                geekMode = false
                                prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            role = AdaptiveDialogButtonRole.Primary,
                        )
                        AdaptiveDialogButton(
                            text = stringResource(R.string.action_keep_inactive),
                            onClick = {
                                showDisableGeekModeDialog = false
                                PrefsBridge.putBoolean(
                                    com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                    false
                                )
                                geekMode = false
                                prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AdaptiveDialogButton(
                            text = stringResource(R.string.action_reset),
                            onClick = {
                                showDisableGeekModeDialog = false
                                GeekModePolicy.resetSettings(PrefsBridge.getPrefs())
                                PrefsBridge.putBoolean(
                                    com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                    true
                                )
                                geekMode = false
                                prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentColor = MiuixTheme.colorScheme.error,
                        )
                    }
                }
                AdaptiveBottomSheet(
                    show = showGeekModeInfoSheet,
                    title = stringResource(R.string.title_geek_mode),
                    onDismissRequest = { showGeekModeInfoSheet = false },
                ) { innerPadding ->
                    val rawLines = stringResource(R.string.summary_geek_mode_contents)
                        .lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val introLines = rawLines.filter { !it.contains("：") && !it.contains(":") }
                    val itemPairs = rawLines.mapNotNull { line ->
                        val parts = line.split("：", ":", limit = 2)
                        if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(innerPadding)
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        introLines.forEach { intro ->
                            Text(
                                text = intro,
                                modifier = Modifier.padding(horizontal = 4.dp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                        if (itemPairs.isNotEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = adaptiveBottomSheetCardColors(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemPairs.forEach { (title, summary) ->
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(
                                                    SpanStyle(
                                                        fontWeight = FontWeight.Medium,
                                                        color = MiuixTheme.colorScheme.onSurface,
                                                    )
                                                ) {
                                                    append(title)
                                                }
                                                append("  ")
                                                withStyle(
                                                    SpanStyle(
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                ) {
                                                    append(summary)
                                                }
                                            },
                                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                                            lineHeight = 20.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_geek_mode"),
                    title = stringResource(R.string.title_geek_mode),
                    endActions = {
                        // Match Miuix Switch track height (28.dp) without press shadow or stretching the row.
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { showGeekModeInfoSheet = true },
                                ),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(
                                    symbol = MiuixIcons.Symbol.Help,
                                    defaultSize = 28.dp,
                                ),
                                contentDescription = stringResource(R.string.title_geek_mode),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    },
                    checked = geekMode,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            geekMode = true
                            prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, true) }
                            PrefsBridge.putBoolean(
                                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                true
                            )
                        } else if (GeekModePolicy.hasNonDefaultSettings(PrefsBridge.getPrefs())) {
                            showDisableGeekModeDialog = true
                        } else {
                            geekMode = false
                            prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                            PrefsBridge.putBoolean(
                                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                true
                            )
                        }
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
