// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalScrollBarApi::class)

package com.lidesheng.hyperlyric.ui.page.main

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import top.yukonga.miuix.kmp.material.GlassShadows
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.utils.ShellUtils
import com.lidesheng.hyperlyric.service.LiveLyricService
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.SearchHighlightState
import com.lidesheng.hyperlyric.ui.search.SettingsSearchHistory
import com.lidesheng.hyperlyric.ui.search.SettingsSearchOverlay
import com.lidesheng.hyperlyric.ui.page.main.AboutPage
import com.lidesheng.hyperlyric.ui.page.main.HomePage
import com.lidesheng.hyperlyric.ui.component.rememberNavPagerState
import com.lidesheng.hyperlyric.ui.data.QuotesData
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import com.lidesheng.hyperlyric.ui.utils.rememberExternalLinkOpener
import com.lidesheng.hyperlyric.ui.data.MigrationData
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDate
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import com.lidesheng.hyperlyric.ui.utils.rememberAdaptiveBottomBarBandBrush
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.InfoFill
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.dialogButtonSpacing

@Composable
fun MainPage() {
    val context = LocalContext.current
    val isWideScreen = com.lidesheng.hyperlyric.ui.utils.isWideAppWindow()
    val navigationRailState = rememberNavigationRailState()
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // --- pager ---
    val pagerState = rememberPagerState(pageCount = { 2 })
    val mainPagerState = rememberNavPagerState(pagerState)

    // --- quote ---
    var randomQuote by rememberSaveable { mutableStateOf(QuotesData.list.random()) }
    val dateSpecificQuote = remember { QuotesData.quoteFor(LocalDate.now()) }

    // --- toast messages ---
    val msgNoRoot = stringResource(R.string.toast_no_root)

    // --- prefs & state ---
    val prefs =
        remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
    var floatingNavBarEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_FLOATING_NAV_BAR,
                UIConstants.DEFAULT_FLOATING_NAV_BAR
            )
        )
    }
    var hideHomePoetryCard by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_HIDE_HOME_POETRY_CARD,
                UIConstants.DEFAULT_HIDE_HOME_POETRY_CARD
            )
        )
    }
    var updateRestartPromptEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_UPDATE_RESTART_PROMPT,
                UIConstants.DEFAULT_UPDATE_RESTART_PROMPT
            )
        )
    }
    // --- dialogs ---
    var showRestartDialog by remember { mutableStateOf(false) }

    // --- settings search ---
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchOpenFresh by rememberSaveable { mutableStateOf(false) }
    var searchHistory by remember { mutableStateOf(SettingsSearchHistory.load(prefs)) }
    var searchGeekModeEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
        )
    }

    // --- pref listener ---
    val listener = remember {
        SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            when (key) {
                UIConstants.KEY_FLOATING_NAV_BAR ->
                    floatingNavBarEnabled = p.getBoolean(
                        UIConstants.KEY_FLOATING_NAV_BAR,
                        UIConstants.DEFAULT_FLOATING_NAV_BAR
                    )
                UIConstants.KEY_HIDE_HOME_POETRY_CARD ->
                    hideHomePoetryCard = p.getBoolean(
                        UIConstants.KEY_HIDE_HOME_POETRY_CARD,
                        UIConstants.DEFAULT_HIDE_HOME_POETRY_CARD
                    )
                UIConstants.KEY_UPDATE_RESTART_PROMPT ->
                    updateRestartPromptEnabled = p.getBoolean(
                        UIConstants.KEY_UPDATE_RESTART_PROMPT,
                        UIConstants.DEFAULT_UPDATE_RESTART_PROMPT
                    )
            }
        }
    }

    DisposableEffect(prefs) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        updateRestartPromptEnabled = prefs.getBoolean(
            UIConstants.KEY_UPDATE_RESTART_PROMPT,
            UIConstants.DEFAULT_UPDATE_RESTART_PROMPT
        )
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        val hasListenerPermission = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
        val isDynamicIslandEnabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
            RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
        )
        if (hasListenerPermission && isDynamicIslandEnabled) {
            LiveLyricService.ensureListenerBound(context)
        }
    }

    // --- system back ---
    BackHandler(enabled = mainPagerState.selectedPage != 0) {
        mainPagerState.animateToPage(0)
    }

    // --- migration check ---
    var migrationNotes by remember {
        mutableStateOf<List<com.lidesheng.hyperlyric.ui.data.MigrationNote>>(
            emptyList()
        )
    }
    var showMigrationDialog by remember { mutableStateOf(false) }
    var pendingUpdateRestart by rememberSaveable { mutableStateOf(false) }
    var handledUpdateRestart by rememberSaveable { mutableStateOf(false) }
    val xposedConnected by RootApplication.xposedConnected.collectAsState()
    val migrationTitle = stringResource(R.string.migration_dialog_title)
    LaunchedEffect(Unit) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersion = PackageInfoCompat.getLongVersionCode(pInfo)
            val lastSeen = prefs.getLong(UIConstants.KEY_LAST_SEEN_VERSION, 0L)
            if (currentVersion != lastSeen) {
                val matched =
                    MigrationData.notes.filter { it.versionCode.toLong() == currentVersion }
                if (matched.isNotEmpty()) {
                    migrationNotes = matched
                    showMigrationDialog = true
                }
            }
            if (lastSeen == 0L) {
                prefs.edit { putLong(UIConstants.KEY_LAST_SEEN_VERSION, currentVersion) }
            } else if (
                lastSeen != currentVersion &&
                prefs.getBoolean(
                    UIConstants.KEY_SETUP_COMPLETED,
                    UIConstants.DEFAULT_SETUP_COMPLETED
                )
            ) {
                pendingUpdateRestart = true
            }
        } catch (_: Exception) {
        }
    }

    val showUpdateRestartDialog = pendingUpdateRestart &&
            updateRestartPromptEnabled &&
            xposedConnected &&
            !showMigrationDialog &&
            !handledUpdateRestart
    val currentVersionForRestart = remember {
        runCatching {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            )
        }.getOrDefault(0L)
    }
    val ignoreUpdateRestart: () -> Unit = {
        handledUpdateRestart = true
        if (currentVersionForRestart != 0L) {
            prefs.edit { putLong(UIConstants.KEY_LAST_SEEN_VERSION, currentVersionForRestart) }
        }
    }

    // --- about page data ---
    val aboutAppVersion: String? = remember {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val versionName = pInfo.versionName ?: return@remember null
            "${PackageInfoCompat.getLongVersionCode(pInfo)}-$versionName"
        } catch (_: Exception) {
            null
        }
    }
    val aboutDeviceModel = remember { getSystemProperty("ro.product.marketname") ?: Build.MODEL }
    val aboutOsVersion =
        remember { getSystemProperty("ro.build.version.incremental") ?: Build.DISPLAY }
    val aboutAndroidVersion = Build.VERSION.RELEASE

    // --- nav items ---
    val homeLabel = stringResource(R.string.home)
    val aboutLabel = stringResource(R.string.about)
    val navItems = remember(homeLabel, aboutLabel) {
        listOf(
            NavigationItem(homeLabel, MiuixIcons.Symbol.HomeFill.toImageVector()),
            NavigationItem(aboutLabel, MiuixIcons.Symbol.InfoFill.toImageVector())
        )
    }

    // --- outer backdrop (bottom bar blur) ---
    val outerBackdrop = rememberBlurBackdrop()
    val glassStyle = LocalGlassStyle.current
    val glassNavItems = remember(navItems) {
        navItems.map { GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.label) }
    }
    val outerBlurActive = outerBackdrop != null
    val outerBarColor = if (outerBlurActive) Color.Transparent else MiuixTheme.colorScheme.surface

    // --- dialogs at outer level ---
    SimpleDialog(
        show = showRestartDialog,
        title = stringResource(R.string.dialog_restart_title),
        summary = stringResource(R.string.dialog_restart_summary),
        onDismiss = { showRestartDialog = false },
        onConfirm = {
            showRestartDialog = false
            scope.launch {
                val success = ShellUtils.restartSystemUI()
                if (!success) {
                    snackbarHostState.showSnackbar(
                        message = msgNoRoot,
                        duration = SnackbarDuration.Custom(2000L)
                    )
                }
            }
        }
    )

    AdaptiveDialog(
        show = showUpdateRestartDialog,
        title = stringResource(R.string.dialog_restart_title),
        summary = stringResource(R.string.dialog_update_restart_summary),
        onDismissRequest = ignoreUpdateRestart,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AdaptiveDialogButton(
                text = stringResource(R.string.action_restart_system_ui),
                role = AdaptiveDialogButtonRole.Primary,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    ignoreUpdateRestart()
                    scope.launch {
                        val success = ShellUtils.restartSystemUI()
                        if (!success) {
                            snackbarHostState.showSnackbar(
                                message = msgNoRoot,
                                duration = SnackbarDuration.Custom(2000L)
                            )
                        }
                    }
                },
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_ignore_update_restart),
                modifier = Modifier.fillMaxWidth(),
                onClick = ignoreUpdateRestart,
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_never_restart_prompt),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    handledUpdateRestart = true
                    updateRestartPromptEnabled = false
                    prefs.edit { putBoolean(UIConstants.KEY_UPDATE_RESTART_PROMPT, false) }
                },
            )
        }
    }

    // --- migration dialog ---
    val migrationSnackbarHostState = remember { SnackbarHostState() }
    val onOpenMigrationLink = rememberExternalLinkOpener(migrationSnackbarHostState)
    val migrationDialogBlurActive = LocalBlurEnabled.current && isRuntimeShaderSupported() && LocalAppBackdrop.current != null
    AdaptiveDialog(
            title = migrationTitle,
            show = showMigrationDialog,
            onDismissRequest = {},
            onDismissFinished = { if (!showMigrationDialog) migrationNotes = emptyList() },
        ) {
            Box {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = when {
                            glassStyle && migrationDialogBlurActive -> GlassCardDefaults.colors()
                            glassStyle -> GlassCardDefaults.colors(color = MiuixTheme.colorScheme.surfaceContainer)
                            else -> CardDefaults.defaultColors(
                                color = MiuixTheme.colorScheme.surfaceContainer,
                                contentColor = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    ) {
                        Column {
                            migrationNotes.flatMap { it.items }.forEach { item ->
                                if (item.url != null) {
                                    BasicComponent(
                                        title = item.text,
                                        summary = item.summary,
                                        onClick = {
                                            onOpenMigrationLink(item.url)
                                        }
                                    )
                                } else {
                                    BasicComponent(title = item.text, summary = item.summary)
                                }
                            }
                        }
                    }
                    AdaptiveDialogButton(
                        text = stringResource(R.string.confirm),
                        role = AdaptiveDialogButtonRole.Primary,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                            val currentVersion = PackageInfoCompat.getLongVersionCode(pInfo)
                            prefs.edit { putLong(UIConstants.KEY_LAST_SEEN_VERSION, currentVersion) }
                            showMigrationDialog = false
                        }
                    )
                }
                SnackbarHost(
                    state = migrationSnackbarHostState,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            val bottomSystemInset = with(LocalDensity.current) {
                maxOf(
                    WindowInsets.navigationBars.getBottom(this),
                    WindowInsets.captionBar.getBottom(this),
                ).toDp()
            }
            val bottomBarMargin = maxOf(20.dp, bottomSystemInset + 4.dp)
            val gradientBrush = rememberAdaptiveBottomBarBandBrush()
            val shadowOverhang = 16.dp
            val totalMaskHeight = GlassNavigationBarDefaults.Height + bottomBarMargin + shadowOverhang
            AnimatedVisibility(
                visible = !isWideScreen && glassStyle,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalMaskHeight)
                        .background(gradientBrush)
                        .padding(bottom = bottomBarMargin)
                        .windowInsetsPadding(
                            WindowInsets.displayCutout
                                .union(WindowInsets.navigationBars)
                                .only(WindowInsetsSides.Horizontal)
                        ),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    GlassNavigationBar(
                        items = glassNavItems,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(max = GlassNavigationBarDefaults.ContentPaddingHorizontal * 2 + 80.dp * glassNavItems.size),
                        selectedIndex = mainPagerState.selectedPage,
                        onSelect = { mainPagerState.animateToPage(it) },
                        backdrop = outerBackdrop,
                        defaultWindowInsetsPadding = false,
                    )
                }
            }
            AnimatedVisibility(
                visible = !isWideScreen && !glassStyle && !floatingNavBarEnabled,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Box(
                    modifier = Modifier
                        .then(
                            if (outerBlurActive) {
                                Modifier.textureBlur(
                                    backdrop = outerBackdrop,
                                    shape = RectangleShape,
                                    blurRadius = 25f,
                                    colors = BlurColors(
                                        blendColors = listOf(
                                            BlendColorEntry(
                                                color = MiuixTheme.colorScheme.surface.copy(
                                                    0.8f
                                                )
                                            ),
                                        ),
                                    ),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .background(outerBarColor)
                ) {
                    NavigationBar(
                        color = outerBarColor
                    ) {
                        navItems.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = mainPagerState.selectedPage == index,
                                onClick = { mainPagerState.animateToPage(index) },
                                icon = item.icon,
                                label = item.label
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = !isWideScreen && !glassStyle && floatingNavBarEnabled,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                val floatingBarColor =
                    if (outerBlurActive) Color.Transparent else MiuixTheme.colorScheme.surfaceContainer
                val floatingBarShape = RoundedCornerShape(FloatingToolbarDefaults.CornerRadius)
                val isDark = com.lidesheng.hyperlyric.ui.utils.LocalAppDarkTheme.current
                val floatingHighlight = remember(isDark) {
                    if (isDark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight
                }
                FloatingNavigationBar(
                    modifier = (if (outerBlurActive) {
                        Modifier
                            .textureBlur(
                                backdrop = outerBackdrop,
                                shape = floatingBarShape,
                                blurRadius = 25f,
                                colors = BlurColors(
                                    blendColors = listOf(
                                        BlendColorEntry(
                                            color = MiuixTheme.colorScheme.surfaceContainer.copy(
                                                0.6f
                                            )
                                        ),
                                    ),
                                ),
                            ).edgeStroke(shape = floatingBarShape, stroke = floatingHighlight)
                    } else {
                        Modifier
                    }).padding(horizontal = 12.dp),
                    color = floatingBarColor,
                ) {
                    navItems.forEachIndexed { index, item ->
                        FloatingNavigationBarItem(
                            selected = mainPagerState.selectedPage == index,
                            onClick = { mainPagerState.animateToPage(index) },
                            icon = item.icon,
                            label = item.label
                        )
                        if (index < navItems.size - 1) {
                            Spacer(Modifier.width(12.dp))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(state = navigationRailState) {
                    navItems.forEachIndexed { index, item ->
                        NavigationRailItem(
                            selected = mainPagerState.selectedPage == index,
                            onClick = { mainPagerState.animateToPage(index) },
                            icon = item.icon,
                            label = item.label
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .then(if (isWideScreen) Modifier.consumeWindowInsets(
                        WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)
                    ) else Modifier)
                    .then(if (outerBackdrop != null) Modifier.layerBackdrop(outerBackdrop) else Modifier)
            ) {
                CompositionLocalProvider(com.lidesheng.hyperlyric.ui.utils.LocalPageStartReserved provides isWideScreen) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize().imePadding(),
                        overscrollEffect = null,
                        beyondViewportPageCount = 1,
                        verticalAlignment = Alignment.Top,
                    ) { page ->
                        if (page == 0) {
                            HomePage(
                                outerPadding = innerPadding,
                                quote = dateSpecificQuote ?: randomQuote,
                                isDateSpecificQuote = dateSpecificQuote != null,
                                hidePoetryCard = hideHomePoetryCard,
                                onQuoteClick = { randomQuote = QuotesData.list.random() },
                                onQuoteLongPress = { navigator.navigate(Route.Poetry) },
                                onLyricSourceClick = { navigator.navigate(Route.LyricSource) },
                                onSuperIslandConfigClick = { navigator.navigate(Route.HookSettings) },
                                onMediaCardConfigClick = { navigator.navigate(Route.MediaCardSettings) },
                                onSpecialFeaturesClick = { navigator.navigate(Route.SpecialFeatures) },
                                onRestartClick = { showRestartDialog = true },
                                onAppSettingsClick = { navigator.navigate(Route.Settings) },
                                onSearchClick = {
                                    searchQuery = ""
                                    searchHistory = SettingsSearchHistory.load(prefs)
                                    searchGeekModeEnabled = prefs.getBoolean(
                                        UIConstants.KEY_GEEK_MODE,
                                        UIConstants.DEFAULT_GEEK_MODE
                                    )
                                    searchOpenFresh = true
                                    searchExpanded = true
                                },
                            )
                        } else {
                            AboutPage(
                                outerPadding = innerPadding,
                                aboutAppVersion = aboutAppVersion,
                                aboutDeviceModel = aboutDeviceModel,
                                aboutOsVersion = aboutOsVersion,
                                aboutAndroidVersion = aboutAndroidVersion,
                                onHelpClick = { navigator.navigate(Route.Help) },
                                onLicensesClick = { navigator.navigate(Route.Licenses) },
                                onChangelogClick = { navigator.navigate(Route.Changelog) },
                                onContributorsClick = { navigator.navigate(Route.Contributors) },
                            )
                        }
                    }
                }
            }
        }
    }

    SettingsSearchOverlay(
        expanded = searchExpanded,
        query = searchQuery,
        openFresh = searchOpenFresh,
        onFreshOpenConsumed = { searchOpenFresh = false },
        onQueryChange = { searchQuery = it },
        geekModeEnabled = searchGeekModeEnabled,
        history = searchHistory,
        onRecordHistory = { searchHistory = SettingsSearchHistory.record(prefs, it) },
        onClearHistory = { searchHistory = SettingsSearchHistory.clear(prefs) },
        onResultClick = { item, query ->
            searchHistory = SettingsSearchHistory.record(prefs, query)
            searchExpanded = false
            if (!item.isPageEntry) {
                SearchHighlightState.request(item.targetRoute, item.id)
            }
            navigator.navigate(item.targetRoute)
        },
        onDismissRequest = { searchExpanded = false },
    )
}

private fun getSystemProperty(key: String): String? {
    return try {
        val process = Runtime.getRuntime().exec("getprop $key")
        BufferedReader(InputStreamReader(process.inputStream)).use {
            val line = it.readLine()
            if (line.isNullOrEmpty()) null else line
        }
    } catch (_: Exception) {
        null
    }
}
