package com.lidesheng.hyperlyric.ui.page

import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.lidesheng.hyperlyric.ui.utils.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.utils.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.utils.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.lidesheng.hyperlyric.ui.utils.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.lidesheng.hyperlyric.ui.utils.AdaptiveOverlayDropdownPreference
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
    val snackbarHostState = remember { SnackbarHostState() }
    val backupRestoreHelper =
        com.lidesheng.hyperlyric.utils.rememberBackupRestoreHelper(snackbarHostState)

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
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.pageScrollModifiers(
                    enableScrollEndHaptic = true,
                    showTopAppBar = true,
                    topAppBarScrollBehavior = topAppBarScrollBehavior
                ),
                contentPadding = contentPadding,
            ) {
                settingsSections(backupRestoreHelper)
            }
        }
    }
}

private fun LazyListScope.settingsSections(
    backupRestoreHelper: com.lidesheng.hyperlyric.utils.BackupRestoreHelper
) {
    item(key = "personalization_title") {
        SmallTitle(text = stringResource(R.string.title_personalization))
    }
    item(key = "personalization_content") {
        val context = LocalContext.current
        val activity = androidx.activity.compose.LocalActivity.current
        val prefs =
            remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
        var themeMode by remember {
            mutableIntStateOf(
                prefs.getInt(
                    UIConstants.KEY_THEME_MODE,
                    UIConstants.DEFAULT_THEME_MODE
                )
            )
        }
        val themeOptions = listOf(
            stringResource(R.string.theme_system),
            stringResource(R.string.theme_light),
            stringResource(R.string.theme_dark),
            stringResource(R.string.theme_system_monet),
            stringResource(R.string.theme_light_monet),
            stringResource(R.string.theme_dark_monet)
        )
        var appLanguage by remember {
            mutableIntStateOf(
                prefs.getInt(
                    UIConstants.KEY_APP_LANGUAGE,
                    UIConstants.DEFAULT_APP_LANGUAGE
                )
            )
        }
        val uiStyle = com.lidesheng.hyperlyric.ui.utils.LocalUiStyle.current
        val uiStyleOptions = listOf(
            stringResource(R.string.ui_style_follow_system),
            stringResource(R.string.ui_style_os3),
            stringResource(R.string.ui_style_os4),
        )
        val languageOptions = listOf(
            stringResource(R.string.language_system),
            stringResource(R.string.language_simplified_chinese),
            stringResource(R.string.language_english),
            stringResource(R.string.language_arabic)
        )

        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                AdaptiveOverlayDropdownPreference(
                    title = stringResource(R.string.title_theme),
                    items = themeOptions,
                    selectedIndex = themeMode,
                    onSelectedIndexChange = {
                        themeMode = it; prefs.edit { putInt(UIConstants.KEY_THEME_MODE, it) }
                    })
                AdaptiveOverlayDropdownPreference(
                    title = stringResource(R.string.title_app_language),
                    items = languageOptions,
                    selectedIndex = appLanguage,
                    onSelectedIndexChange = {
                        if (appLanguage == it) return@AdaptiveOverlayDropdownPreference
                        appLanguage = it
                        prefs.edit { putInt(UIConstants.KEY_APP_LANGUAGE, it) }
                    }
                )
                AdaptiveOverlayDropdownPreference(
                    title = stringResource(R.string.title_ui_style),
                    items = uiStyleOptions,
                    selectedIndex = uiStyle,
                    onSelectedIndexChange = { prefs.edit { putInt(UIConstants.KEY_UI_STYLE, it) } },
                )
                var floatingNavBarEnabled by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_FLOATING_NAV_BAR,
                            UIConstants.DEFAULT_FLOATING_NAV_BAR
                        )
                    )
                }
                if (!LocalGlassStyle.current) {
                    SwitchPreference(
                        title = stringResource(R.string.title_floating_nav),
                        checked = floatingNavBarEnabled,
                        onCheckedChange = {
                            floatingNavBarEnabled = it; prefs.edit {
                            putBoolean(
                                UIConstants.KEY_FLOATING_NAV_BAR,
                                it
                            )
                        }
                        })
                }
                AnimatedVisibility(visible = themeMode >= 3) {
                    var monetColorIndex by remember {
                        mutableIntStateOf(
                            prefs.getInt(
                                UIConstants.KEY_MONET_COLOR,
                                UIConstants.DEFAULT_MONET_COLOR
                            )
                        )
                    }
                    val monetOptions = listOf(
                        stringResource(R.string.monet_default),
                        stringResource(R.string.monet_blue),
                        stringResource(R.string.monet_green),
                        stringResource(R.string.monet_red),
                        stringResource(R.string.monet_yellow),
                        stringResource(R.string.monet_orange),
                        stringResource(R.string.monet_purple),
                        stringResource(R.string.monet_pink)
                    )
                    AdaptiveOverlayDropdownPreference(
                        title = stringResource(R.string.title_monet),
                        items = monetOptions,
                        selectedIndex = monetColorIndex,
                        onSelectedIndexChange = {
                            monetColorIndex = it; prefs.edit {
                            putInt(
                                UIConstants.KEY_MONET_COLOR,
                                it
                            )
                        }
                        })
                }
                var enableBlur by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_ENABLE_BLUR,
                            UIConstants.DEFAULT_ENABLE_BLUR
                        )
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.title_enable_blur),
                    checked = enableBlur,
                    onCheckedChange = {
                        enableBlur = it; prefs.edit { putBoolean(UIConstants.KEY_ENABLE_BLUR, it) }
                    }
                )
                var predictiveBackGestureEnabled by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_PREDICTIVE_BACK_GESTURE,
                            UIConstants.DEFAULT_PREDICTIVE_BACK_GESTURE
                        )
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.title_predictive_back),
                    checked = predictiveBackGestureEnabled,
                    onCheckedChange = {
                        predictiveBackGestureEnabled = it
                        prefs.edit {
                            putBoolean(
                                UIConstants.KEY_PREDICTIVE_BACK_GESTURE,
                                it
                            )
                        }
                        com.lidesheng.hyperlyric.ui.utils.AppUtils.applyPredictiveBackGesture(context, it)
                        activity?.recreate()
                    })
                var excludeFromRecents by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_EXCLUDE_FROM_RECENTS,
                            UIConstants.DEFAULT_EXCLUDE_FROM_RECENTS
                        )
                    )
                }
                SwitchPreference(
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
                    mutableStateOf(
                        context.packageManager.getComponentEnabledSetting(
                            android.content.ComponentName(
                                context,
                                "${com.lidesheng.hyperlyric.BuildConfig.APPLICATION_ID}.launcher"
                            )
                        ) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.title_hide_launcher_icon),
                    checked = hideLauncherIcon,
                    onCheckedChange = { isHidden ->
                        hideLauncherIcon = isHidden
                        context.packageManager.setComponentEnabledSetting(
                            android.content.ComponentName(
                                context,
                                "${com.lidesheng.hyperlyric.BuildConfig.APPLICATION_ID}.launcher"
                            ),
                            if (isHidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                )
                var hideHomePoetryCard by remember {
                    mutableStateOf(
                        prefs.getBoolean(
                            UIConstants.KEY_HIDE_HOME_POETRY_CARD,
                            UIConstants.DEFAULT_HIDE_HOME_POETRY_CARD
                        )
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.title_hide_home_poetry_card),
                    checked = hideHomePoetryCard,
                    onCheckedChange = {
                        hideHomePoetryCard = it
                        prefs.edit {
                            putBoolean(UIConstants.KEY_HIDE_HOME_POETRY_CARD, it)
                        }
                    }
                )
                var disableBuiltinCentral by remember {
                    mutableStateOf(
                        com.lidesheng.hyperlyric.common.PrefsBridge.getBoolean(
                            com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
                            com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL
                        )
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.disable_builtin_lyricon_central_title),
                    checked = disableBuiltinCentral,
                    onCheckedChange = {
                        disableBuiltinCentral = it
                        com.lidesheng.hyperlyric.common.PrefsBridge.putBoolean(
                            com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
                            it
                        )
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
                    title = stringResource(R.string.title_backup),
                    onClick = { backupRestoreHelper.launchBackup() })
                ArrowPreference(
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
                    title = stringResource(R.string.title_view_logs),
                    onClick = {
                        navigator.navigate(Route.Log)
                    }
                )
            }
        }
    }
}
