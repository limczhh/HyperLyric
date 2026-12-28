package com.lidesheng.hyperlyric.ui.page.hooksettings

import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.LyricTypePreference
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.component.PreferenceStartIcon
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Rocket
import top.yukonga.miuix.kmp.icon.symbol.Translate
import com.lidesheng.hyperlyric.ui.search.SearchHighlightController
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HookSettingsPage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val prefs =
        remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
    var lyricSource by remember {
        mutableStateOf(
            prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: "lyricon"
        )
    }
    var islandWidthMode by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
                RootConstants.DEFAULT_HOOK_ISLAND_WIDTH_MODE
            ).coerceIn(
                RootConstants.ISLAND_WIDTH_MODE_FIXED,
                RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
            )
        )
    }
    var outputTarget by remember {
        mutableIntStateOf(LyricTypePreference.read(prefs))
    }
    var hookEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(RootConstants.KEY_HOOK_ENABLE, RootConstants.DEFAULT_HOOK_ENABLE)
        )
    }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            when (key) {
                RootConstants.KEY_HOOK_LYRIC_SOURCE -> {
                    lyricSource = sharedPreferences.getString(
                        RootConstants.KEY_HOOK_LYRIC_SOURCE,
                        RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
                    ) ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
                }

                RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE -> {
                    islandWidthMode = sharedPreferences.getInt(
                        RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
                        RootConstants.DEFAULT_HOOK_ISLAND_WIDTH_MODE
                    ).coerceIn(
                        RootConstants.ISLAND_WIDTH_MODE_FIXED,
                        RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
                    )
                }

                RootConstants.KEY_HOOK_LYRIC_TYPE ->
                    outputTarget = LyricTypePreference.read(sharedPreferences)

                RootConstants.KEY_HOOK_ENABLE ->
                    hookEnabled = sharedPreferences.getBoolean(
                        RootConstants.KEY_HOOK_ENABLE,
                        RootConstants.DEFAULT_HOOK_ENABLE,
                    )
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    val lyricSourceLabel = when (lyricSource) {
        "superlyric" -> stringResource(R.string.lyric_source_superlyric)
        "lyricinfo" -> stringResource(R.string.lyric_source_lyricinfo)
        else -> stringResource(R.string.lyric_source_lyricon)
    }
    val widthModeLabel = if (
        islandWidthMode == RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
    ) {
        stringResource(R.string.option_super_island_width_dynamic)
    } else {
        stringResource(R.string.option_super_island_width_fixed)
    }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val xposedNotActiveMessage = stringResource(R.string.toast_xposed_module_not_active)
    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.HookSettings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "hook_enable", "hook_lyric_type" -> 0
                else -> null
            }
        }
    )
    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_lyric_settings),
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
                hookSettingsSections(
                    hookEnabled = hookEnabled,
                    lyricType = outputTarget,
                    onHookEnabledChange = { enabled ->
                        if (enabled) {
                            if (RootApplication.xposedService != null) {
                                hookEnabled = true
                                PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ENABLE, true)
                                RootApplication.requestSystemUiHotReload("hook_enable_on")
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = xposedNotActiveMessage,
                                        duration = SnackbarDuration.Custom(2000L)
                                    )
                                }
                            }
                        } else {
                            hookEnabled = false
                            PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ENABLE, false)
                            RootApplication.requestSystemUiHotReload("hook_enable_off")
                        }
                    },
                    onOutputTargetChange = { target ->
                        outputTarget = target
                        PrefsBridge.putInt(RootConstants.KEY_HOOK_LYRIC_TYPE, target)
                    },
                    lyricSourceLabel = lyricSourceLabel,
                    widthModeLabel = widthModeLabel,
                    highlight = highlight,
                )
            }
            }
        }
    }
}

private fun LazyListScope.hookSettingsSections(
    hookEnabled: Boolean,
    lyricType: Int,
    onHookEnabledChange: (Boolean) -> Unit,
    onOutputTargetChange: (Int) -> Unit,
    lyricSourceLabel: String,
    widthModeLabel: String,
    highlight: SearchHighlightController? = null,
) {
    item(key = "hook_enable") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("hook_enable"),
                    title = stringResource(R.string.title_enable),
                    checked = hookEnabled,
                    onCheckedChange = onHookEnabledChange,
                )
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("hook_lyric_type"),
                    title = stringResource(R.string.title_lyric_type),
                    items = listOf(
                        stringResource(R.string.option_lyric_type_super_island),
                        stringResource(R.string.option_lyric_type_status_bar),
                    ),
                    selectedIndex = lyricType.coerceIn(
                        RootConstants.LYRIC_TYPE_SUPER_ISLAND,
                        RootConstants.LYRIC_TYPE_STATUS_BAR,
                    ),
                    onSelectedIndexChange = { index ->
                        onOutputTargetChange(
                            index.coerceIn(
                                RootConstants.LYRIC_TYPE_SUPER_ISLAND,
                                RootConstants.LYRIC_TYPE_STATUS_BAR,
                            )
                        )
                    },
                )
            }
        }
    }
    item(key = "custom_config_content") {
        val navigator = LocalNavigator.current
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(R.string.title_lyric_source),
                    startAction = { PreferenceStartIcon(MiuixIcons.Symbol.CloudFill) },
                    endActions = {
                        Text(
                            text = lyricSourceLabel,
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = { navigator.navigate(Route.LyricSource) }
                )
                ArrowPreference(
                    title = stringResource(R.string.title_super_island),
                    startAction = {
                        PreferenceStartIcon(
                            painter = painterResource(R.drawable.ic_super_island_24),
                        )
                    },
                    endActions = {
                        Text(
                            text = widthModeLabel,
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    },
                    onClick = { navigator.navigate(Route.SuperIslandSettings) },
                )
                ArrowPreference(
                    title = stringResource(R.string.title_status_bar),
                    startAction = {
                        PreferenceStartIcon(
                            painter = painterResource(R.drawable.ic_status_bar_24),
                        )
                    },
                    onClick = { navigator.navigate(Route.StatusBarLyricSettings) },
                )
                ArrowPreference(
                    title = stringResource(R.string.title_text),
                    startAction = { PreferenceStartIcon(MiuixIcons.Symbol.Translate) },
                    onClick = {
                        navigator.navigate(
                            if (lyricType == RootConstants.LYRIC_TYPE_STATUS_BAR) {
                                Route.StatusBarLyricDisplay
                            } else {
                                Route.LyricDisplay
                            }
                        )
                    })
                ArrowPreference(
                    title = stringResource(R.string.title_content_layout_lyric),
                    startAction = { PreferenceStartIcon(MiuixIcons.Symbol.EditSubtitle) },
                    onClick = { navigator.navigate(Route.LyricContentSettings) })
                ArrowPreference(
                    title = stringResource(R.string.title_content_layout_music_info),
                    startAction = { PreferenceStartIcon(MiuixIcons.Symbol.Music2) },
                    onClick = { navigator.navigate(Route.MusicInfoSettings) })
                ArrowPreference(
                    title = stringResource(R.string.title_lyric_enhancement),
                    startAction = { PreferenceStartIcon(MiuixIcons.Symbol.Rocket) },
                    onClick = { navigator.navigate(Route.LyricEnhancement) })
            }
        }
    }
}
