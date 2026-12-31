// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.notification

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.component.rememberNavPagerState
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DynamicIslandNotificationSettingsPage() {
    val navigator = LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val islandListState = rememberLazyListState()
    val notificationListState = rememberLazyListState()
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetSnackbarHostState = remember { SnackbarHostState() }

    val stateHolder = rememberNotificationLyricStateHolder(
        snackbarHostState = snackbarHostState,
        sheetSnackbarHostState = sheetSnackbarHostState
    )
    val uiState = stateHolder.uiState

    val tabs = listOf(
        stringResource(R.string.title_island_settings),
        stringResource(R.string.title_notification_settings)
    )
    val pagerState = rememberPagerState { tabs.size }
    val navPagerState = rememberNavPagerState(pagerState)

    val isContentScrolled by remember(pagerState, islandListState, notificationListState) {
        derivedStateOf {
            val activeState = if (pagerState.currentPage == 0) islandListState else notificationListState
            activeState.canScrollBackward
        }
    }

    val highlight = rememberSearchHighlightController(
        route = Route.DynamicIslandNotificationSettings,
        listState = if (pagerState.currentPage == 0) islandListState else notificationListState,
        itemIndexForSetting = { id ->
            when (id) {
                "dyn_left_icon", "dyn_disable_split", "dyn_highlight_color", "dyn_limit_width",
                "dyn_limit_width_max",
                "dyn_focus_show", "dyn_notif_click", "dyn_show_progress",
                "dyn_show_album_art", "dyn_focus_style", "dyn_song_info",
                "dyn_song_info_highlight_color" -> 0
                else -> null
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "dyn_disable_split" -> !(uiState.notificationType == 1 && uiState.islandLeftIconStyle in 0..2)
                "dyn_highlight_color", "dyn_focus_show", "dyn_focus_style",
                "dyn_song_info_highlight_color" -> uiState.notificationType != 1
                "dyn_limit_width_max" -> !uiState.limitWidthEnabled
                else -> false
            }
        },
        onPrepareSetting = { id ->
            val targetPage = when (id) {
                "dyn_left_icon", "dyn_disable_split", "dyn_highlight_color", "dyn_limit_width",
                "dyn_limit_width_max" -> 0
                else -> 1
            }
            if (pagerState.currentPage != targetPage) {
                pagerState.scrollToPage(targetPage)
            }
        }
    )

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_notification_settings),
                    scrollBehavior = scrollBehavior,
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
                        AdaptiveTabRow(
                            tabs = tabs,
                            selectedTabIndex = navPagerState.selectedIndex,
                            onTabSelected = { navPagerState.animateToPage(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            colors = TabRowDefaults.tabRowColors(backgroundColor = Color.Transparent)
                        )
                    }
                )
            }
        }
    ) { padding ->
        val contentPadding = pageContentPadding(padding, extraBottom = 16.dp)

        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true,
                overscrollEffect = null,
                beyondViewportPageCount = 1
            ) { page ->
                ProvideSearchHighlight(highlight) {
                    when (page) {
                        0 -> {
                            LazyColumn(
                                state = islandListState,
                                modifier = Modifier.pageScrollModifiers(
                                    enableScrollEndHaptic = true,
                                    showTopAppBar = true,
                                    topAppBarScrollBehavior = scrollBehavior
                                ),
                                contentPadding = contentPadding
                            ) {
                                islandSettingsSections(state = uiState, actions = stateHolder)
                            }
                        }

                        1 -> {
                            LazyColumn(
                                state = notificationListState,
                                modifier = Modifier.pageScrollModifiers(
                                    enableScrollEndHaptic = true,
                                    showTopAppBar = true,
                                    topAppBarScrollBehavior = scrollBehavior
                                ),
                                contentPadding = contentPadding
                            ) {
                                notificationSettingsSections(state = uiState, actions = stateHolder)
                            }
                        }
                    }
                }
            }
        }
    }
}
