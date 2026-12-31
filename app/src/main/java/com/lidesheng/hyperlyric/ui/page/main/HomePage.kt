// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.main

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val HomeSearchBarTopPadding = 4.dp
private val HomeSearchBarHeight = 44.dp
private val HomeSearchBarBottomPadding = 8.dp
private val XiaomiSearchBarBgLight = Color(0x0F000000)

@Composable
fun HomePage(
    outerPadding: PaddingValues,
    quote: String,
    isDateSpecificQuote: Boolean,
    hidePoetryCard: Boolean,
    onQuoteClick: () -> Unit,
    onQuoteLongPress: () -> Unit,
    onLyricSourceClick: () -> Unit,
    onSuperIslandConfigClick: () -> Unit,
    onMediaCardConfigClick: () -> Unit,
    onSpecialFeaturesClick: () -> Unit,
    onRestartClick: () -> Unit,
    onAppSettingsClick: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
) {
    val backdrop = rememberBlurBackdrop()
    val context = LocalContext.current
    val homePrefs = remember(context) {
        context.getSharedPreferences(com.lidesheng.hyperlyric.common.UIConstants.PREF_NAME, android.content.Context.MODE_PRIVATE)
    }
    var homeLyricSource by remember {
        mutableStateOf(
            homePrefs.getString(
                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_LYRIC_SOURCE,
                com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
        )
    }
    var homeHookEnabled by remember {
        mutableStateOf(
            homePrefs.getBoolean(
                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_ENABLE,
                com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_ENABLE
            )
        )
    }
    var homeLyricType by remember {
        mutableIntStateOf(com.lidesheng.hyperlyric.common.LyricTypePreference.read(homePrefs))
    }
    androidx.compose.runtime.DisposableEffect(homePrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            when (key) {
                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_LYRIC_SOURCE -> {
                    homeLyricSource = sp.getString(
                        com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_LYRIC_SOURCE,
                        com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
                    ) ?: com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
                }

                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_ENABLE -> {
                    homeHookEnabled = sp.getBoolean(
                        com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_ENABLE,
                        com.lidesheng.hyperlyric.common.RootConstants.DEFAULT_HOOK_ENABLE
                    )
                }

                com.lidesheng.hyperlyric.common.RootConstants.KEY_HOOK_LYRIC_TYPE -> {
                    homeLyricType = com.lidesheng.hyperlyric.common.LyricTypePreference.read(sp)
                }
            }
        }
        homePrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { homePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val homeLyricSourceLabel = when (homeLyricSource) {
        "superlyric" -> stringResource(R.string.lyric_source_superlyric)
        "lyricinfo" -> stringResource(R.string.lyric_source_lyricinfo)
        else -> stringResource(R.string.lyric_source_lyricon)
    }
    val homeLyricTypeLabel = if (homeHookEnabled) {
        if (homeLyricType == com.lidesheng.hyperlyric.common.RootConstants.LYRIC_TYPE_STATUS_BAR) {
            stringResource(R.string.option_lyric_type_status_bar)
        } else {
            stringResource(R.string.option_lyric_type_super_island)
        }
    } else {
        null
    }
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val topPaddingPx = with(density) { HomeSearchBarTopPadding.toPx() }
    val fullBarHeightPx = with(density) { HomeSearchBarHeight.toPx() }
    val bottomPaddingPx = with(density) { HomeSearchBarBottomPadding.toPx() }
    val verticalPaddingTotalPx = topPaddingPx + bottomPaddingPx
    val maxCollapsePx = fullBarHeightPx + verticalPaddingTotalPx
    var searchCollapsePx by rememberSaveable { mutableFloatStateOf(0f) }
    val snapJobHolder = remember { arrayOfNulls<Job>(1) }

    val searchNestedScrollConnection = remember(onSearchClick, maxCollapsePx, scope, lazyListState, topAppBarScrollBehavior) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (onSearchClick == null || maxCollapsePx <= 0f) return Offset.Zero
                if (available.y < 0f && searchCollapsePx < maxCollapsePx) {
                    snapJobHolder[0]?.cancel()
                    val delta = (-available.y).coerceAtMost(maxCollapsePx - searchCollapsePx)
                    searchCollapsePx = (searchCollapsePx + delta).coerceIn(0f, maxCollapsePx)
                    return Offset(0f, -delta)
                }
                // Scrolling down while already at top (and TopAppBar expanded): expand BEFORE overScrollVertical consumes it.
                val atListTop = !lazyListState.canScrollBackward
                val topBarExpanded = topAppBarScrollBehavior.state.collapsedFraction <= 0.01f
                if (available.y > 0f && atListTop && topBarExpanded && searchCollapsePx > 0f) {
                    snapJobHolder[0]?.cancel()
                    val delta = available.y.coerceAtMost(searchCollapsePx)
                    searchCollapsePx = (searchCollapsePx - delta).coerceIn(0f, maxCollapsePx)
                    return Offset(0f, delta)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (onSearchClick == null || maxCollapsePx <= 0f) return Offset.Zero
                if (available.y > 0f && searchCollapsePx > 0f) {
                    snapJobHolder[0]?.cancel()
                    val delta = available.y.coerceAtMost(searchCollapsePx)
                    searchCollapsePx = (searchCollapsePx - delta).coerceIn(0f, maxCollapsePx)
                    return Offset(0f, delta)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (onSearchClick == null || maxCollapsePx <= 0f) return Velocity.Zero
                val current = searchCollapsePx
                if (current > 0f && current < maxCollapsePx) {
                    // Matched to Xiaomi NestedHeaderLayout$3#updateAdsorption: collapse threshold 0.33f.
                    val target = when {
                        available.y < -300f -> maxCollapsePx
                        available.y > 300f -> 0f
                        current >= maxCollapsePx * 0.33f -> maxCollapsePx
                        else -> 0f
                    }
                    snapJobHolder[0]?.cancel()
                    snapJobHolder[0] = scope.launch {
                        animate(
                            initialValue = current,
                            targetValue = target,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { value, _ ->
                            searchCollapsePx = value.coerceIn(0f, maxCollapsePx)
                        }
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val searchIcon = remember { MiuixIcons.Symbol.Search.toImageVector(defaultSize = 20.dp) }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = "HyperLyric",
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = lazyListState.canScrollBackward,
                    actions = {
                        AdaptiveIconButton(onClick = onRestartClick) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Refresh,
                                contentDescription = stringResource(id = R.string.dialog_restart_title),
                            )
                        }
                    },
                    bottomContent = {
                        if (onSearchClick != null) {
                            val searchLabel = stringResource(R.string.search_settings_hint)
                            val colors = MiuixTheme.colorScheme
                            val searchBarBg = if (colors.surface.luminance() < 0.5f) {
                                colors.surfaceContainerHigh
                            } else {
                                XiaomiSearchBarBgLight
                            }
                            val collapsed = searchCollapsePx.coerceIn(0f, maxCollapsePx)
                            // Phase 1: compress ONLY the pill height while keeping top (4dp) and bottom (8dp) constant.
                            // Phase 2: after the pill reaches 0, collapse both top and bottom spacing to 0 cleanly
                            // so only the list's unified 4dp top spacing remains.
                            val pillHeightPx = (fullBarHeightPx - collapsed).coerceIn(0f, fullBarHeightPx)
                            val paddingScale = if (verticalPaddingTotalPx > 0f) {
                                ((verticalPaddingTotalPx - (collapsed - fullBarHeightPx).coerceAtLeast(0f)) / verticalPaddingTotalPx)
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val remainingTopPx = topPaddingPx * paddingScale
                            val remainingBottomPx = bottomPaddingPx * paddingScale
                            val containerHeightPx = (remainingTopPx + pillHeightPx + remainingBottomPx)
                                .roundToInt()
                                .coerceAtLeast(0)
                            val pillProgress = if (fullBarHeightPx > 0f) {
                                (1f - pillHeightPx / fullBarHeightPx).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                            // Keep icon and text completely stationary (no scaling, no horizontal shift);
                            // simply fade them out smoothly as the pill compresses over them.
                            val contentAlpha = (1f - pillProgress / 0.5f).coerceIn(0f, 1f)
                            val fullBarHeightIntPx = fullBarHeightPx.roundToInt()
                            val topPaddingDp = with(density) { remainingTopPx.toDp() }
                            val bottomPaddingDp = with(density) { remainingBottomPx.toDp() }
                            val pillHeightDp = with(density) { pillHeightPx.toDp() }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clipToBounds()
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(
                                            constraints.copy(
                                                minHeight = containerHeightPx,
                                                maxHeight = containerHeightPx,
                                            ),
                                        )
                                        layout(placeable.width, containerHeightPx) {
                                            placeable.placeRelative(0, 0)
                                        }
                                    },
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                if (containerHeightPx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = 12.dp,
                                                end = 12.dp,
                                                top = topPaddingDp,
                                                bottom = bottomPaddingDp,
                                            ),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(pillHeightDp)
                                                .clip(RoundedCornerShape(50))
                                                .background(searchBarBg)
                                                .clickable(
                                                    enabled = pillProgress < 0.5f,
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    role = Role.Button,
                                                    onClick = onSearchClick,
                                                ),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (pillHeightPx > 0.5f) {
                                                // Measure inner content at full bar height, fixed X, fixed size;
                                                // vertically centered so compression never shifts or shrinks text.
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .layout { measurable, constraints ->
                                                            val placeable = measurable.measure(
                                                                Constraints(
                                                                    minWidth = constraints.minWidth,
                                                                    maxWidth = constraints.maxWidth,
                                                                    minHeight = fullBarHeightIntPx,
                                                                    maxHeight = fullBarHeightIntPx,
                                                                ),
                                                            )
                                                            val h = constraints.maxHeight
                                                            layout(placeable.width, h) {
                                                                placeable.placeRelative(
                                                                    x = 0,
                                                                    y = (h - placeable.height) / 2,
                                                                )
                                                            }
                                                        }
                                                        .graphicsLayer { alpha = contentAlpha }
                                                        .padding(horizontal = 16.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = searchIcon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(20.dp),
                                                        tint = colors.onSurfaceContainerHigh,
                                                    )
                                                    Text(
                                                        text = searchLabel,
                                                        color = colors.onSurfaceContainerHigh,
                                                        style = MiuixTheme.textStyles.body1.copy(
                                                            fontWeight = FontWeight.Medium,
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    ) { innerPadding ->
        val contentPadding = pageContentPadding(
            innerPadding = innerPadding,
            outerPadding = outerPadding,
            extraStart = 0.dp,
            extraEnd = 0.dp,
        )

        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .pageScrollModifiers(
                        enableScrollEndHaptic = true,
                        showTopAppBar = true,
                        topAppBarScrollBehavior = topAppBarScrollBehavior,
                        nestedScrollBeforeTopBar = searchNestedScrollConnection,
                    ),
                contentPadding = contentPadding,
            ) {
                homePageSections(
                    quote = quote,
                    isDateSpecificQuote = isDateSpecificQuote,
                    hidePoetryCard = hidePoetryCard,
                    onQuoteClick = onQuoteClick,
                    onQuoteLongPress = onQuoteLongPress,
                    lyricSourceLabel = homeLyricSourceLabel,
                    lyricTypeLabel = homeLyricTypeLabel,
                    onLyricSourceClick = onLyricSourceClick,
                    onSuperIslandConfigClick = onSuperIslandConfigClick,
                    onMediaCardConfigClick = onMediaCardConfigClick,
                    onSpecialFeaturesClick = onSpecialFeaturesClick,
                    onAppSettingsClick = onAppSettingsClick,
                )
            }
        }
    }
}
