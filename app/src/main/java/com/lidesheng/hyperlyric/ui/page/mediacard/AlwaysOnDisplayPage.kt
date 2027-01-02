// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard

import com.lidesheng.hyperlyric.ui.page.mediacard.editor.loadMediaPreviewStyleSnapshot
import com.lidesheng.hyperlyric.ui.page.mediacard.editor.mediaCardCustomLayoutPresetItems
import com.lidesheng.hyperlyric.ui.page.mediacard.editor.MediaCardLayoutPresetDialogs

import com.lidesheng.hyperlyric.ui.page.mediacard.editor.rememberMediaCardLayoutPresetController

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPresets
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.component.rememberNavPagerState
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.mediacard.preview.MediaPreviewCard
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.SearchHighlightState
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import com.lidesheng.hyperlyric.utils.ShellUtils
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 实测自 MiuiSystemUI (17.03.260226.r)：qs_media_session_height_expanded_fullAod (138dp) / expanded (185dp)
private const val FULL_AOD_HEIGHT_RATIO = 138f / 185f

@Composable
fun AlwaysOnDisplayPage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val prefs = remember {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }
    val geekMode = remember(prefs) {
        prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    var disableMediaCardCollapsing by remember {
        mutableStateOf(
            PrefsBridge.getBoolean(
                RootConstants.KEY_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING,
                RootConstants.DEFAULT_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING
            )
        )
    }
    var aodRefreshRate by remember {
        mutableIntStateOf(
            PrefsBridge.getInt(
                RootConstants.KEY_HOOK_AOD_REFRESH_RATE,
                RootConstants.DEFAULT_HOOK_AOD_REFRESH_RATE
            ).coerceIn(
                RootConstants.AOD_REFRESH_RATE_DEFAULT,
                RootConstants.AOD_REFRESH_RATE_10S
            )
        )
    }
    var aodCustomLayoutSpec by remember {
        mutableStateOf(
            MediaCardLayoutSpecCodec.decode(
                prefs.getString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, null)
            )
        )
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC) {
                aodCustomLayoutSpec = MediaCardLayoutSpecCodec.decode(
                    prefs.getString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, null)
                )
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun applyAodCustomSpec(spec: MediaCardLayoutSpec) {
        val clamped = spec.clamped()
        aodCustomLayoutSpec = clamped
        val encoded = MediaCardLayoutSpecCodec.encode(clamped)
        prefs.edit { putString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, encoded) }
        PrefsBridge.putString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, encoded)
    }

    fun clearAodCustomSpec() {
        aodCustomLayoutSpec = null
        prefs.edit { putString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, "") }
        PrefsBridge.putString(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC, "")
    }

    val layoutPresetController = rememberMediaCardLayoutPresetController(
        prefs = prefs,
        presetsPrefKey = UIConstants.KEY_AOD_MEDIA_LAYOUT_PRESETS,
        activePresetPrefKey = UIConstants.KEY_AOD_MEDIA_LAYOUT_ACTIVE_PRESET_ID,
        isIsland = false,
        onApplyCustomSpec = ::applyAodCustomSpec,
        onClearCustomSpec = ::clearAodCustomSpec,
        onOpenEditorPage = { editPresetId ->
            navigator.navigate(
                Route.MediaCardLayoutEditor(
                    isIsland = false,
                    editPresetId = editPresetId,
                    isAod = true,
                )
            )
        },
    )

    val previewSnapshot = remember(prefs) {
        loadMediaPreviewStyleSnapshot(prefs, isIsland = false)
    }
    val notificationLayoutStyle = remember(prefs) {
        prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
        )
    }
    val effectiveAodCustomSpec = if (geekMode) aodCustomLayoutSpec else null
    val notificationCustomSpec = remember(prefs, geekMode) {
        if (geekMode) {
            MediaCardLayoutSpecCodec.decode(
                prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null)
            )
        } else {
            null
        }
    }
    val baseNotificationSpec = remember(notificationLayoutStyle, notificationCustomSpec) {
        notificationCustomSpec ?: MediaCardLayoutPresets.forStyle(
            notificationLayoutStyle,
            MediaCardHost.NOTIFICATION
        )
    }
    // 严格对齐真机行为：
    // 1. 极客模式开启且有息屏独立自定义布局 → 直接预览息屏自定义布局；
    // 2. 开启「禁止媒体卡片折叠」→ 保持通知中心完整展开态与进度条；
    // 3. 否则（无论通知中心是否改了布局）→ 按 138/185 折叠高度并隐藏进度条与时间。
    val keepExpandedInAod = disableMediaCardCollapsing
    val previewIsCustomSpec = effectiveAodCustomSpec != null || notificationCustomSpec != null
    val previewSpec = remember(effectiveAodCustomSpec, baseNotificationSpec, keepExpandedInAod, previewIsCustomSpec) {
        when {
            effectiveAodCustomSpec != null -> effectiveAodCustomSpec
            keepExpandedInAod -> if (notificationCustomSpec != null) baseNotificationSpec else null
            else -> baseNotificationSpec.copy(
                cardHeight = (baseNotificationSpec.cardHeight * FULL_AOD_HEIGHT_RATIO).coerceAtLeast(100f),
                progressBar = baseNotificationSpec.progressBar.copy(visible = false),
                elapsedTime = baseNotificationSpec.elapsedTime.copy(visible = false),
                totalTime = baseNotificationSpec.totalTime.copy(visible = false),
            ).clamped()
        }
    }

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()

    val tabs = listOf(
        stringResource(R.string.tab_features),
        stringResource(R.string.tab_layout),
    )
    val pagerState = rememberPagerState { tabs.size }
    val navPagerState = rememberNavPagerState(pagerState)
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRestartDialog by remember { mutableStateOf(false) }

    val featuresListState = rememberLazyListState()
    val layoutListState = rememberLazyListState()
    val pendingHighlightId = remember {
        SearchHighlightState.peekFor(Route.AlwaysOnDisplaySettings)?.settingId
    }
    val highlightTargetPage = when (pendingHighlightId) {
        "aod_layout_style" -> 1
        "aod_disable_collapse", "aod_refresh_rate" -> 0
        else -> pagerState.currentPage
    }
    val highlightTargetListState = if (highlightTargetPage == 1) layoutListState else featuresListState
    LaunchedEffect(pendingHighlightId) {
        if (pendingHighlightId != null && highlightTargetPage != pagerState.currentPage) {
            navPagerState.scrollToPage(highlightTargetPage)
        }
    }
    val highlight = rememberSearchHighlightController(
        route = Route.AlwaysOnDisplaySettings,
        listState = highlightTargetListState,
        itemIndexForSetting = { id ->
            when (id) {
                "aod_disable_collapse", "aod_refresh_rate" -> 0
                "aod_layout_style" -> 0
                else -> null
            }
        },
    )

    val currentListState = if (pagerState.currentPage == 1) layoutListState else featuresListState
    val isUsingCustom = effectiveAodCustomSpec != null
    val layoutOptions = remember(geekMode) {
        if (geekMode) {
            listOf(
                R.string.option_notification_media_layout_system,
                R.string.option_media_layout_custom,
            )
        } else {
            listOf(R.string.option_notification_media_layout_system)
        }
    }
    val selectedLayoutIndex = if (geekMode && isUsingCustom) 1 else 0

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(id = R.string.title_always_on_display),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = currentListState.canScrollBackward,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(id = R.string.back)
                            )
                        }
                    },
                    actions = {
                        AdaptiveIconButton(onClick = { showRestartDialog = true }) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Refresh,
                                contentDescription = stringResource(id = R.string.dialog_restart_title),
                            )
                        }
                    },
                    bottomContent = {
                        Column {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides LayoutDirection.Ltr
                            ) {
                                MediaPreviewCard(
                                    showShadow = previewSnapshot.showShadow,
                                    coverStyle = previewSnapshot.coverStyle,
                                    hideCoverSource = previewSnapshot.hideCoverSource,
                                    disableCoverFlip = previewSnapshot.disableCoverFlip,
                                    actionOrder = previewSnapshot.actionOrder,
                                    actionAlignLeft = previewSnapshot.actionAlignLeft,
                                    layoutStyle = notificationLayoutStyle,
                                    customLayoutSpec = previewSpec,
                                    isIslandPreview = false,
                                    cardTheme = previewSnapshot.cardTheme,
                                    backgroundStyle = previewSnapshot.backgroundStyle,
                                    backgroundBlur = previewSnapshot.backgroundBlur,
                                    backgroundColorAnimation = previewSnapshot.backgroundColorAnimation,
                                    backgroundAutoInvert = previewSnapshot.backgroundAutoInvert,
                                    softCoverTone = previewSnapshot.softCoverTone,
                                    ambientFlowMode = previewSnapshot.ambientFlowMode,
                                    removeAmbientFlowOnPause = previewSnapshot.removeAmbientFlowOnPause,
                                    waveProgress = previewSnapshot.waveProgress,
                                    progressHeadGlow = previewSnapshot.progressHeadGlow,
                                    verticalProgressThumb = previewSnapshot.verticalProgressThumb,
                                    hideProgressThumb = previewSnapshot.hideProgressThumb,
                                    backdrop = backdrop
                                )
                            }
                            AdaptiveTabRow(
                                tabs = tabs,
                                selectedTabIndex = navPagerState.selectedIndex,
                                onTabSelected = { index ->
                                    navPagerState.scrollToPage(index)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                colors = TabRowDefaults.tabRowColors(backgroundColor = Color.Transparent)
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            HorizontalPager(
                state = pagerState,
                overscrollEffect = null,
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = 1
            ) { page ->
                val listState = if (page == 1) layoutListState else featuresListState
                val contentPadding = pageContentPadding(padding, extraBottom = 16.dp)
                ProvideSearchHighlight(if (page == highlightTargetPage) highlight else null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .pageScrollModifiers(
                                enableScrollEndHaptic = true,
                                showTopAppBar = true,
                                topAppBarScrollBehavior = topAppBarScrollBehavior
                            ),
                        contentPadding = contentPadding
                    ) {
                        when (page) {
                            0 -> {
                                item(key = "disable_media_card_collapsing") {
                                    Card(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp)
                                            .padding(bottom = 12.dp)
                                            .fillMaxWidth()
                                    ) {
                                        SwitchPreference(
                                            modifier = Modifier.searchHighlightTarget("aod_disable_collapse"),
                                            title = stringResource(
                                                id = R.string.title_disable_media_card_collapsing
                                            ),
                                            checked = disableMediaCardCollapsing,
                                            onCheckedChange = { disabled ->
                                                disableMediaCardCollapsing = disabled
                                                PrefsBridge.putBoolean(
                                                    RootConstants.KEY_HOOK_AOD_DISABLE_MEDIA_CARD_COLLAPSING,
                                                    disabled
                                                )
                                            }
                                        )
                                        val refreshRateValues = listOf(
                                            RootConstants.AOD_REFRESH_RATE_DEFAULT,
                                            RootConstants.AOD_REFRESH_RATE_10S,
                                            RootConstants.AOD_REFRESH_RATE_30S,
                                            RootConstants.AOD_REFRESH_RATE_PER_MINUTE,
                                            RootConstants.AOD_REFRESH_RATE_REALTIME,
                                        )
                                        AdaptiveOverlayDropdownPreference(
                                            modifier = Modifier.searchHighlightTarget("aod_refresh_rate"),
                                            title = stringResource(R.string.title_aod_refresh_rate),
                                            items = listOf(
                                                stringResource(R.string.option_aod_refresh_rate_default),
                                                stringResource(R.string.option_aod_refresh_rate_10s),
                                                stringResource(R.string.option_aod_refresh_rate_30s),
                                                stringResource(R.string.option_aod_refresh_rate_per_minute),
                                                stringResource(R.string.option_aod_refresh_rate_realtime),
                                            ),
                                            selectedIndex = refreshRateValues.indexOf(aodRefreshRate).coerceAtLeast(0),
                                            onSelectedIndexChange = { index ->
                                                val next = refreshRateValues[index]
                                                aodRefreshRate = next
                                                PrefsBridge.putInt(
                                                    RootConstants.KEY_HOOK_AOD_REFRESH_RATE,
                                                    next
                                                )
                                            },
                                        )
                                    }
                                }
                            }

                            else -> {
                                item(key = "aod_layout_style_card") {
                                    Card(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp)
                                            .padding(bottom = 12.dp)
                                            .fillMaxWidth()
                                    ) {
                                        AdaptiveOverlayDropdownPreference(
                                            modifier = Modifier.searchHighlightTarget("aod_layout_style"),
                                            title = stringResource(R.string.title_notification_media_layout_style),
                                            items = layoutOptions.map { stringResource(it) },
                                            selectedIndex = selectedLayoutIndex,
                                            onSelectedIndexChange = { index ->
                                                if (index == 0) {
                                                    layoutPresetController.clearActivePreset()
                                                    clearAodCustomSpec()
                                                } else if (geekMode) {
                                                    layoutPresetController.selectCustomStyle()
                                                }
                                            },
                                        )
                                    }
                                }

                                if (geekMode) {
                                    mediaCardCustomLayoutPresetItems(
                                        keyPrefix = "aod_media",
                                        controller = layoutPresetController,
                                        hasCustomSpec = aodCustomLayoutSpec != null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    MediaCardLayoutPresetDialogs(controller = layoutPresetController)

    SimpleDialog(
        show = showRestartDialog,
        title = stringResource(R.string.dialog_restart_title),
        summary = stringResource(R.string.dialog_restart_summary),
        onDismiss = { showRestartDialog = false },
        onConfirm = {
            showRestartDialog = false
            coroutineScope.launch {
                val success = ShellUtils.restartSystemUI()
                if (!success) {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.toast_no_root),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    )
}
