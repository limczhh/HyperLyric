// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard

import com.lidesheng.hyperlyric.ui.page.mediacard.editor.MediaCardLayoutPresetDialogs

import com.lidesheng.hyperlyric.ui.page.mediacard.editor.rememberMediaCardLayoutPresetController

import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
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
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.ui.page.mediacard.preview.MediaPreviewCard
import com.lidesheng.hyperlyric.utils.ShellUtils
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.SearchHighlightState
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import com.lidesheng.hyperlyric.ui.component.rememberNavPagerState
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val LEGACY_NOTIFICATION_MEDIA_PROGRESS_STYLE_GLOW = 2

@Composable
fun NotificationCenterMediaCardPage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val prefs = remember {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }
    val geekUi = remember {
        prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }

    var notificationAmbientFlowMode by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE
            ).coerceIn(
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED,
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
            )
        )
    }
    var notificationRemoveAmbientFlowOnPause by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
            )
        )
    }
    var notificationBackgroundStyle by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE
            ).coerceIn(
                RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT,
                RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER
            )
        )
    }
    var notificationBackgroundColorAnimation by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION
            )
        )
    }
    var notificationBackgroundBlur by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR
            ).coerceIn(1, 20)
        )
    }
    var notificationBackgroundAutoInvert by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT
            )
        )
    }
    var notificationSoftCoverTone by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE
            ).coerceIn(
                RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT,
                RootConstants.MEDIA_SOFT_COVER_TONE_FOLLOW_SYSTEM
            )
        )
    }
    var notificationCardTheme by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_THEME
            ).coerceIn(
                RootConstants.MEDIA_CARD_THEME_FOLLOW_SYSTEM,
                RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK
            )
        )
    }
    var notificationCoverStyle by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_COVER_STYLE
            ).coerceIn(
                RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT,
                RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN
            )
        )
    }
    var hideNotificationCoverSource by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE
            )
        )
    }
    var hideNotificationDeviceSwitch by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH
            )
        )
    }
    var hideNotificationCustomActions by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS
            )
        )
    }
    var hideNotificationCoverShadow by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW
            )
        )
    }
    var disableNotificationCoverFlip by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP
            )
        )
    }
    val storedNotificationProgressStyle = remember(prefs) {
        prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE
        )
    }
    var notificationProgressStyle by remember {
        mutableIntStateOf(
            if (storedNotificationProgressStyle == RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE) {
                RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE
            } else {
                RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT
            }
        )
    }
    var notificationProgressHeadGlow by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW
            ) ||
                storedNotificationProgressStyle ==
                LEGACY_NOTIFICATION_MEDIA_PROGRESS_STYLE_GLOW
        )
    }
    var notificationThumbStyle by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE
            ).coerceIn(
                RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_DEFAULT,
                RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN
            )
        )
    }

    var notificationActionOrder by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER
            ).coerceIn(
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT,
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT
            )
        )
    }
    var notificationActionAlignLeft by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT
            )
        )
    }
    var notificationLayoutStyle by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
            ).takeIf { it in notificationMediaLayoutStyles }
                ?: RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
        )
    }
    var notificationCustomLayoutSpec by remember {
        mutableStateOf(
            MediaCardLayoutSpecCodec.decode(
                prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null)
            )
        )
    }
    var notificationLayoutPromptDismissed by remember {
        mutableStateOf(
            prefs.getBoolean("hide_notification_media_layout_prompt", false)
        )
    }

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()

    val tabs = listOf(
        stringResource(R.string.tab_background),
        stringResource(R.string.tab_elements),
        stringResource(R.string.tab_layout)
    )
    val pagerState = rememberPagerState { tabs.size }
    val navPagerState = rememberNavPagerState(pagerState)
    val coroutineScope = rememberCoroutineScope()

    val snackbarHostState = remember { SnackbarHostState() }
    var showRestartDialog by remember { mutableStateOf(false) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC) {
                notificationCustomLayoutSpec = MediaCardLayoutSpecCodec.decode(
                    prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null)
                )
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    fun applyNotificationCustomSpec(spec: MediaCardLayoutSpec) {
        val clamped = spec.clamped()
        notificationCustomLayoutSpec = clamped
        val encoded = MediaCardLayoutSpecCodec.encode(clamped)
        prefs.edit {
            putString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, encoded)
        }
        PrefsBridge.putString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, encoded)
    }

    fun clearNotificationCustomSpec(showToast: Boolean = true) {
        notificationCustomLayoutSpec = null
        prefs.edit {
            putString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, "")
        }
        PrefsBridge.putString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, "")
        if (showToast) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.toast_media_layout_tuning_reset),
                    duration = SnackbarDuration.Custom(1800L)
                )
            }
        }
    }

    val layoutPresetController = rememberMediaCardLayoutPresetController(
        prefs = prefs,
        presetsPrefKey = UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_PRESETS,
        activePresetPrefKey = UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_ACTIVE_PRESET_ID,
        isIsland = false,
        onApplyCustomSpec = ::applyNotificationCustomSpec,
        onClearCustomSpec = { clearNotificationCustomSpec(showToast = true) },
        onOpenEditorPage = { editPresetId ->
            navigator.navigate(
                Route.MediaCardLayoutEditor(
                    isIsland = false,
                    editPresetId = editPresetId,
                )
            )
        },
    )

    val backgroundListState = rememberLazyListState()
    val elementListState = rememberLazyListState()
    val layoutListState = rememberLazyListState()
    val pendingHighlightId = remember {
        SearchHighlightState.peekFor(Route.NotificationMediaCardSettings)?.settingId
    }
    val highlightTargetPage = when (pendingHighlightId) {
        "mcn_bg_style", "mcn_bg_theme", "mcn_ambient_flow", "mcn_remove_flow_pause",
        "mcn_soft_tone", "mcn_color_anim", "mcn_bg_blur", "mcn_auto_invert" -> 0
        "mcn_cover_style", "mcn_hide_source", "mcn_hide_shadow", "mcn_disable_flip",
        "mcn_progress_style", "mcn_progress_glow", "mcn_thumb_style" -> 1
        "mcn_layout_style", "mcn_align_left", "mcn_action_order" -> 2
        else -> pagerState.currentPage
    }
    val highlightTargetListState = when (highlightTargetPage) {
        0 -> backgroundListState
        1 -> elementListState
        else -> layoutListState
    }
    val highlight = rememberSearchHighlightController(
        route = Route.NotificationMediaCardSettings,
        listState = highlightTargetListState,
        itemIndexForSetting = { id ->
            when (id) {
                "mcn_align_left", "mcn_action_order" -> 2
                else -> 0
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "mcn_progress_glow" ->
                    notificationProgressStyle != RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_DEFAULT
                "mcn_thumb_style" ->
                    notificationProgressStyle != RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE
                "mcn_bg_theme", "mcn_ambient_flow" ->
                    notificationBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT
                "mcn_remove_flow_pause" ->
                    notificationBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT ||
                        notificationAmbientFlowMode == RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
                "mcn_soft_tone" ->
                    notificationBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER
                "mcn_color_anim" ->
                    notificationBackgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT
                "mcn_bg_blur" ->
                    notificationBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER
                "mcn_auto_invert" ->
                    notificationBackgroundStyle != RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT
                else -> false
            }
        },
        onPrepareSetting = {
            navPagerState.scrollToPage(highlightTargetPage)
        },
    )
    val isContentScrolled by remember(pagerState, backgroundListState, elementListState, layoutListState) {
        derivedStateOf {
            val activeState = when (pagerState.currentPage) {
                0 -> backgroundListState
                1 -> elementListState
                else -> layoutListState
            }
            activeState.canScrollBackward
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(id = R.string.title_notification_center),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = isContentScrolled,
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
                                    showShadow = !hideNotificationCoverShadow,
                                    coverStyle = notificationCoverStyle,
                                    hideCoverSource = hideNotificationCoverSource,
                                    hideDeviceSwitch = hideNotificationDeviceSwitch,
                                    hideCustomActions = hideNotificationCustomActions,
                                    disableCoverFlip = disableNotificationCoverFlip,
                                    actionOrder = notificationActionOrder,
                                    actionAlignLeft = notificationActionAlignLeft,
                                    layoutStyle = notificationLayoutStyle,
                                    customLayoutSpec = if (geekUi) notificationCustomLayoutSpec else null,
                                    isIslandPreview = false,
                                    cardTheme = notificationCardTheme,
                                    backgroundStyle = notificationBackgroundStyle,
                                    backgroundBlur = notificationBackgroundBlur,
                                    backgroundColorAnimation = notificationBackgroundColorAnimation,
                                    backgroundAutoInvert = notificationBackgroundAutoInvert,
                                    softCoverTone = notificationSoftCoverTone,
                                    ambientFlowMode = notificationAmbientFlowMode,
                                    removeAmbientFlowOnPause = notificationRemoveAmbientFlowOnPause,
                                    waveProgress =
                                        notificationProgressStyle ==
                                            RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE,
                                    progressHeadGlow = notificationProgressHeadGlow,
                                    verticalProgressThumb =
                                        notificationThumbStyle ==
                                            RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_VERTICAL,
                                    hideProgressThumb =
                                        notificationThumbStyle ==
                                            RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN,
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
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            HorizontalPager(
                state = pagerState,
                overscrollEffect = null,
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = 2
            ) { page ->
                val listState = when (page) {
                    0 -> backgroundListState
                    1 -> elementListState
                    else -> layoutListState
                }
                val contentPadding = pageContentPadding(innerPadding, extraBottom = 16.dp)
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
                            notificationCenterMediaBackgroundSection(
                                cardTheme = notificationCardTheme,
                                onCardThemeChange = { theme ->
                                    notificationCardTheme = theme
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                                            theme
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                                        theme
                                    )
                                },
                                backgroundStyle = notificationBackgroundStyle,
                                onBackgroundStyleChange = { style ->
                                    notificationBackgroundStyle = style
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                                            style
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                                        style
                                    )
                                },
                                backgroundColorAnimation = notificationBackgroundColorAnimation,
                                onBackgroundColorAnimationChange = { anim ->
                                    notificationBackgroundColorAnimation = anim
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                                            anim
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                                        anim
                                    )
                                },
                                backgroundBlur = notificationBackgroundBlur,
                                onBackgroundBlurChange = { blur ->
                                    notificationBackgroundBlur = blur
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                                            blur
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                                        blur
                                    )
                                },
                                backgroundAutoInvert = notificationBackgroundAutoInvert,
                                onBackgroundAutoInvertChange = { invert ->
                                    notificationBackgroundAutoInvert = invert
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                                            invert
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                                        invert
                                    )
                                },
                                softCoverTone = notificationSoftCoverTone,
                                onSoftCoverToneChange = { tone ->
                                    notificationSoftCoverTone = tone
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE,
                                            tone
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE,
                                        tone
                                    )
                                },
                                ambientFlowMode = notificationAmbientFlowMode,
                                onAmbientFlowModeChange = { mode ->
                                    notificationAmbientFlowMode = mode
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                                            mode
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                                        mode
                                    )
                                },
                                removeAmbientFlowOnPause = notificationRemoveAmbientFlowOnPause,
                                onRemoveAmbientFlowOnPauseChange = { enabled ->
                                    notificationRemoveAmbientFlowOnPause = enabled
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                                            enabled
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                                        enabled
                                    )
                                }
                            )
                        }

                        1 -> {
                            notificationCenterMediaElementSection(
                                coverStyle = notificationCoverStyle,
                                onCoverStyleChange = { style ->
                                    notificationCoverStyle = style
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                                            style
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                                        style
                                    )
                                },
                                hideCoverSource = hideNotificationCoverSource,
                                onHideCoverSourceChange = { hide ->
                                    hideNotificationCoverSource = hide
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                                            hide
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                                        hide
                                    )
                                },
                                hideCoverShadow = hideNotificationCoverShadow,
                                onHideCoverShadowChange = { hide ->
                                    hideNotificationCoverShadow = hide
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                                            hide
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                                        hide
                                    )
                                },
                                disableCoverFlip = disableNotificationCoverFlip,
                                onDisableCoverFlipChange = { disable ->
                                    disableNotificationCoverFlip = disable
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                                            disable
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                                        disable
                                    )
                                },
                                hideDeviceSwitch = hideNotificationDeviceSwitch,
                                onHideDeviceSwitchChange = { hide ->
                                    hideNotificationDeviceSwitch = hide
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH,
                                            hide
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH,
                                        hide
                                    )
                                },
                                hideCustomActions = hideNotificationCustomActions,
                                onHideCustomActionsChange = { hide ->
                                    hideNotificationCustomActions = hide
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS,
                                            hide
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS,
                                        hide
                                    )
                                },
                                progressStyle = notificationProgressStyle,
                                onProgressStyleChange = { style ->
                                    notificationProgressStyle = style
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
                                            style
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
                                        style
                                    )
                                },
                                progressHeadGlow = notificationProgressHeadGlow,
                                onProgressHeadGlowChange = { enabled ->
                                    notificationProgressHeadGlow = enabled
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                                            enabled
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                                        enabled
                                    )
                                },
                                thumbStyle = notificationThumbStyle,
                                onThumbStyleChange = { style ->
                                    notificationThumbStyle = style
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
                                            style
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
                                        style
                                    )
                                }
                            )
                        }

                        2 -> {
                            notificationCenterMediaLayoutSection(
                                layoutStyle = notificationLayoutStyle,
                                onLayoutStyleChange = { style ->
                                    layoutPresetController.clearActivePreset()
                                    if (notificationCustomLayoutSpec != null) {
                                        clearNotificationCustomSpec(showToast = false)
                                    }
                                    notificationLayoutStyle = style
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                                            style
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE,
                                        style
                                    )
                                },
                                geekUi = geekUi,
                                hasCustomSpec = geekUi && notificationCustomLayoutSpec != null,
                                onSelectCustomStyle = { layoutPresetController.selectCustomStyle() },
                                layoutPresetController = layoutPresetController,
                                layoutPromptDismissed = notificationLayoutPromptDismissed,
                                onLayoutPromptDismissed = {
                                    notificationLayoutPromptDismissed = true
                                    prefs.edit {
                                        putBoolean(
                                            "hide_notification_media_layout_prompt",
                                            true
                                        )
                                    }
                                },
                                actionAlignLeft = notificationActionAlignLeft,
                                onActionAlignLeftChange = { alignLeft ->
                                    notificationActionAlignLeft = alignLeft
                                    prefs.edit {
                                        putBoolean(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                                            alignLeft
                                        )
                                    }
                                    PrefsBridge.putBoolean(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                                        alignLeft
                                    )
                                },
                                actionOrder = notificationActionOrder,
                                onActionOrderChange = { order ->
                                    notificationActionOrder = order
                                    prefs.edit {
                                        putInt(
                                            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                                            order
                                        )
                                    }
                                    PrefsBridge.putInt(
                                        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                                        order
                                    )
                                }
                            )
                        }
                    }
                }
                }
            }
        }
    }

    MediaCardLayoutPresetDialogs(
        controller = layoutPresetController,
    )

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
                        duration = SnackbarDuration.Custom(2000L)
                    )
                }
            }
        }
    )
}

