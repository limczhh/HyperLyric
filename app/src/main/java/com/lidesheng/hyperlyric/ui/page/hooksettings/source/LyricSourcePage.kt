package com.lidesheng.hyperlyric.ui.page.hooksettings.source

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.ui.component.AdaptiveFloatingActionButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookConfigSaver
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookPrefs
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LyricSourcePage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val prefs = rememberHookPrefs()
    val saveConfig = rememberHookConfigSaver(prefs)
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var lyricSource by remember {
        mutableStateOf(
            prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
        )
    }
    val sourceOptions = listOf(
        stringResource(R.string.lyric_source_lyricon),
        stringResource(R.string.lyric_source_superlyric),
        stringResource(R.string.lyric_source_lyricinfo)
    )
    val sourceIds = listOf("lyricon", "superlyric", "lyricinfo")

    LaunchedEffect(Unit) {
        ConfigRepository.init(context)
    }
    val detectedMetadataTiers by ConfigRepository.detectedMetadataTiersState.collectAsState()
    val titleWhitelist by ConfigRepository.whitelistState.collectAsState()
    val lastActivePackage by ConfigRepository.lastActivePackageState.collectAsState()
    val geekModeEnabled = remember(prefs) {
        prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }

    var showAddWhitelistDialog by remember { mutableStateOf(false) }
    var tempWhitelistInput by remember { mutableStateOf("") }
    var showDeleteWhitelistDialog by remember { mutableStateOf(false) }
    var packageToDelete by remember { mutableStateOf("") }

    val msgAppExists = stringResource(R.string.toast_app_exists)
    val msgPkgEmpty = stringResource(R.string.toast_pkg_empty)

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lyriconListState = rememberLazyListState()
    val superLyricListState = rememberLazyListState()
    val metadataListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.LyricSource,
        listState = lyriconListState,
        isSettingCollapsed = { id ->
            id == "lyric_source_delay" && lyricSource != "lyricon"
        },
    )
    val selectedSourceIndex = sourceIds.indexOf(lyricSource).coerceAtLeast(0)
    val isContentScrolled by remember(
        lyricSource,
        lyriconListState,
        superLyricListState,
        metadataListState,
    ) {
        derivedStateOf {
            when (lyricSource) {
                "lyricon" -> lyriconListState.canScrollBackward
                "superlyric" -> superLyricListState.canScrollBackward
                else -> metadataListState.canScrollBackward
            }
        }
    }

    ProvideSearchHighlight(highlight) {
    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        floatingActionButton = {
            if (lyricSource == "lyricinfo" && geekModeEnabled) {
                AdaptiveFloatingActionButton(
                    onClick = {
                        ConfigRepository.init(context)
                        tempWhitelistInput = ConfigRepository.lastActivePackageState.value.ifBlank { lastActivePackage }
                        showAddWhitelistDialog = true
                    },
                    backdrop = backdrop,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                        contentDescription = stringResource(R.string.title_add_whitelist),
                        tint = Color.White
                    )
                }
            }
        },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_lyric_source),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    bottomContent = {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp)
                                .fillMaxWidth()
                        ) {
                            AdaptiveOverlayDropdownPreference(
                                modifier = Modifier.searchHighlightTarget("lyric_source_select"),
                                title = stringResource(R.string.title_lyric_source),
                                items = sourceOptions,
                                selectedIndex = selectedSourceIndex,
                                onSelectedIndexChange = { index ->
                                    sourceIds.getOrNull(index)?.let { newSource ->
                                        lyricSource = newSource
                                        saveConfig(
                                            RootConstants.KEY_HOOK_LYRIC_SOURCE,
                                            newSource
                                        )
                                    }
                                }
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
            when (lyricSource) {
                "lyricon" -> LyricProviderSection(
                    innerPadding = innerPadding,
                    topAppBarScrollBehavior = topAppBarScrollBehavior,
                    backdrop = backdrop,
                    listState = lyriconListState,
                    promptContent = { LyricSourcePromptCard(lyricSource) }
                )

                "superlyric" -> SuperLyricAppSection(
                    innerPadding = innerPadding,
                    topAppBarScrollBehavior = topAppBarScrollBehavior,
                    backdrop = backdrop,
                    listState = superLyricListState,
                    promptContent = { LyricSourcePromptCard(lyricSource) }
                )

                else -> MetadataAppSection(
                    innerPadding = innerPadding,
                    topAppBarScrollBehavior = topAppBarScrollBehavior,
                    backdrop = backdrop,
                    detectedTiers = detectedMetadataTiers,
                    titleWhitelist = titleWhitelist,
                    geekModeEnabled = geekModeEnabled,
                    onToggleTitleWhitelist = { pkg, enable ->
                        if (enable) {
                            ConfigRepository.addPackageToWhitelist(context, pkg)
                        } else if (pkg !in detectedMetadataTiers) {
                            packageToDelete = pkg
                            showDeleteWhitelistDialog = true
                        } else {
                            ConfigRepository.removePackageFromWhitelist(context, pkg)
                        }
                    },
                    listState = metadataListState,
                    promptContent = { LyricSourcePromptCard(lyricSource) }
                )
            }
    }
    }

    TextInputDialog(
        show = showAddWhitelistDialog,
        title = stringResource(R.string.title_metadata_title_apps),
        initialValue = tempWhitelistInput,
        label = stringResource(R.string.dialog_add_whitelist_hint),
        summary = stringResource(R.string.dialog_add_whitelist_summary),
        confirmText = stringResource(R.string.save),
        onDismiss = { showAddWhitelistDialog = false },
        onConfirm = { input ->
            if (input.isNotBlank()) {
                val success = ConfigRepository.addPackageToWhitelist(context, input)
                if (success) {
                    showAddWhitelistDialog = false
                } else {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            message = msgAppExists,
                            duration = SnackbarDuration.Custom(2000L)
                        )
                    }
                }
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = msgPkgEmpty,
                        duration = SnackbarDuration.Custom(2000L)
                    )
                }
            }
        }
    )

    SimpleDialog(
        show = showDeleteWhitelistDialog,
        title = stringResource(R.string.dialog_delete_whitelist_title),
        onDismiss = { showDeleteWhitelistDialog = false },
        onConfirm = {
            ConfigRepository.removePackageFromWhitelist(context, packageToDelete)
            showDeleteWhitelistDialog = false
        }
    )
}
