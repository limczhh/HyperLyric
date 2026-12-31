// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.isWideAppWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.IconButtonDefaults
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowColors
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

private val LocalBarBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
private val LocalInGlassBar = staticCompositionLocalOf { false }
private val LocalInGlassBottomContent = staticCompositionLocalOf { false }
private val LocalBarScrollBehavior = staticCompositionLocalOf<ScrollBehavior?> { null }
private val LocalBarContentScrolled = staticCompositionLocalOf { false }

@Composable
fun BlurredBar(
    backdrop: LayerBackdrop? = null,
    blurEnabled: Boolean = LocalBlurEnabled.current,
    content: @Composable () -> Unit,
) {
    val actualBlurEnabled = blurEnabled && LocalBlurEnabled.current
    val actualBackdrop = if (actualBlurEnabled) {
        backdrop ?: LocalBarBackdrop.current ?: LocalAppBackdrop.current
    } else {
        null
    }
    Box {
        if (!LocalGlassStyle.current && actualBlurEnabled && actualBackdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .textureBlur(
                        backdrop = actualBackdrop,
                        shape = RectangleShape,
                        blurRadius = 25f,
                        colors = BlurColors(
                            blendColors = listOf(
                                BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.85f)),
                            ),
                        ),
                    ),
            )
        }
        CompositionLocalProvider(LocalBarBackdrop provides actualBackdrop) { content() }
    }
}

/** One shared scroll owner and one bar, selected by the application style. */
@Composable
fun AdaptiveTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val wide = isWideAppWindow()
    val contentScrolled by remember(scrollBehavior, isContentScrolled) {
        derivedStateOf {
            (isContentScrolled ?: ((scrollBehavior?.state?.contentOffset ?: 0f) < -1f)) ||
                (scrollBehavior?.state?.overscrollOffset ?: 0f) < -1f
        }
    }
    if (LocalGlassStyle.current) {
        val rawBackdrop = LocalBarBackdrop.current
        val isBlurActive = rawBackdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()
        val backdrop = if (isBlurActive) rawBackdrop else null
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val resolvedBackgroundAlpha: () -> Float = if (!isBlurActive || scrollBehavior != null || contentScrolled) {
            { 1f }
        } else {
            { 0f }
        }
        val scrolledProgress by animateFloatAsState(
            targetValue = if (contentScrolled) 1f else 0f,
            animationSpec = tween(durationMillis = 100, easing = LinearEasing),
            label = "glassTopBarFallbackMask",
        )
        val fallbackGradient = remember { ProgressiveBlur.Top.copy(curve = 0.6f) }
        val fallbackScrimBrush = remember(surfaceColor) {
            Brush.verticalGradient(
                0f to surfaceColor.copy(alpha = 0.56f),
                0.25f to surfaceColor.copy(alpha = 0.48f),
                0.5f to surfaceColor.copy(alpha = 0.34f),
                0.75f to surfaceColor.copy(alpha = 0.16f),
                0.9f to surfaceColor.copy(alpha = 0.05f),
                1f to Color.Transparent,
            )
        }
        val fallbackBandAlpha by remember(backdrop, wide, scrollBehavior) {
            derivedStateOf {
                if (backdrop == null || wide || scrollBehavior == null) {
                    0f
                } else {
                    val collapsed = scrollBehavior.state.collapsedFraction.coerceIn(0f, 1f)
                    scrolledProgress * (1f - collapsed)
                }
            }
        }
        Box {
            if (backdrop != null && fallbackBandAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = fallbackBandAlpha }
                        .progressiveTextureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            gradient = fallbackGradient,
                            blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                            enabled = true,
                        )
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = fallbackScrimBrush)
                        },
                )
            }
            GlassTopAppBar(
                title = title,
                contentScrolled,
                modifier = modifier,
                contentModifier = contentModifier,
                expandable = !wide,
                progressiveBlur = isBlurActive,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                backgroundAlpha = resolvedBackgroundAlpha,
                bandBrush = bandBrush,
                bandOverhang = GlassTopAppBarDefaults.BandOverhang,
                navigationIcon = { CompositionLocalProvider(LocalInGlassBar provides true) { navigationIcon() } },
                actions = { CompositionLocalProvider(LocalInGlassBar provides true) { actions() } },
                bottomContent = {
                    CompositionLocalProvider(
                        LocalBarBackdrop provides backdrop,
                        LocalInGlassBottomContent provides true,
                        LocalBarScrollBehavior provides scrollBehavior,
                        LocalBarContentScrolled provides contentScrolled,
                    ) { bottomContent() }
                },
            )
        }
    } else {
        val resolvedColor = if (color != Color.Unspecified && color != Color.Transparent) {
            color
        } else if (LocalBlurEnabled.current && LocalBarBackdrop.current != null) {
            if (!contentScrolled) MiuixTheme.colorScheme.surface else Color.Transparent
        } else {
            MiuixTheme.colorScheme.surface
        }
        TopAppBar(
            title = title,
            modifier = modifier.then(contentModifier),
            expandable = !wide,
            color = resolvedColor,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

@Composable
fun AdaptiveSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Transparent,
    titleColor: Color = Color.Unspecified,
    titleAlpha: (() -> Float)? = null,
    subtitle: String = "",
    subtitleColor: Color = Color.Unspecified,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    isContentScrolled: Boolean? = null,
    defaultWindowInsetsPadding: Boolean = true,
    bottomContent: (@Composable () -> Unit)? = null,
) {
    val contentScrolled by remember(scrollBehavior, isContentScrolled) {
        derivedStateOf {
            (isContentScrolled ?: ((scrollBehavior?.state?.contentOffset ?: 0f) < -1f)) ||
                (scrollBehavior?.state?.overscrollOffset ?: 0f) < -1f
        }
    }
    if (LocalGlassStyle.current) {
        val rawBackdrop = LocalBarBackdrop.current
        val isBlurActive = rawBackdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()
        val backdrop = if (isBlurActive) rawBackdrop else null
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val resolvedTitleAlpha: () -> Float = if (titleAlpha != null) {
            titleAlpha
        } else if (titleColor != Color.Unspecified && titleColor.alpha < 1f) {
            { titleColor.alpha }
        } else {
            { 1f }
        }
        val resolvedBackgroundAlpha: () -> Float = if (!isBlurActive || scrollBehavior != null || contentScrolled) {
            { 1f }
        } else {
            { 0f }
        }
        GlassTopAppBar(
            title = title,
            contentScrolled,
            modifier = modifier,
            expandable = false,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            progressiveBlur = isBlurActive,
            titleAlpha = resolvedTitleAlpha,
            backgroundAlpha = resolvedBackgroundAlpha,
            bandBrush = bandBrush,
            bandOverhang = GlassTopAppBarDefaults.BandOverhang,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            navigationIcon = { CompositionLocalProvider(LocalInGlassBar provides true) { navigationIcon() } },
            actions = { CompositionLocalProvider(LocalInGlassBar provides true) { actions() } },
            bottomContent = {
                if (bottomContent != null) {
                    CompositionLocalProvider(
                        LocalBarBackdrop provides backdrop,
                        LocalInGlassBottomContent provides true,
                        LocalBarScrollBehavior provides scrollBehavior,
                        LocalBarContentScrolled provides contentScrolled,
                    ) { bottomContent() }
                }
            },
        )
    } else {
        val resolvedColor = if (color != Color.Transparent) {
            color
        } else if (LocalBlurEnabled.current && LocalBarBackdrop.current != null) {
            if (!contentScrolled) MiuixTheme.colorScheme.surface else Color.Transparent
        } else {
            MiuixTheme.colorScheme.surface
        }
        if (bottomContent != null) {
            TopAppBar(
                title = title,
                modifier = modifier,
                expandable = false,
                color = resolvedColor,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                bottomContent = bottomContent,
            )
        } else {
            top.yukonga.miuix.kmp.basic.SmallTopAppBar(
                title = title,
                modifier = modifier,
                color = resolvedColor,
                titleColor = if (titleColor != Color.Unspecified) titleColor else MiuixTheme.colorScheme.onSurface,
                subtitle = subtitle,
                subtitleColor = if (subtitleColor != Color.Unspecified) subtitleColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            )
        }
    }
}

@Composable
fun AdaptiveIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdDownState: Boolean = false,
    backgroundColor: Color = Color.Unspecified,
    cornerRadius: Dp = IconButtonDefaults.CornerRadius,
    minHeight: Dp = IconButtonDefaults.MinHeight,
    minWidth: Dp = IconButtonDefaults.MinWidth,
    surfaceAlpha: Float = 1f,
    shadow: GlassShadow? = GlassShadows.Regular,
    content: @Composable () -> Unit,
) {
    if (LocalInGlassBar.current && enabled && !holdDownState && backgroundColor == Color.Unspecified &&
        cornerRadius == IconButtonDefaults.CornerRadius && minHeight == IconButtonDefaults.MinHeight && minWidth == IconButtonDefaults.MinWidth) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
            surfaceAlpha = surfaceAlpha,
            shadow = shadow,
            content = content,
        )
    } else {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, holdDownState = holdDownState,
            backgroundColor = backgroundColor, cornerRadius = cornerRadius, minHeight = minHeight, minWidth = minWidth, content = content)
    }
}

@Composable
fun adaptiveTopBarIconSize(
    glassStyle: Boolean = LocalGlassStyle.current,
): Dp = if (glassStyle) 28.dp else 24.dp

@Composable
fun AdaptiveTopBarIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    glassSymbol: VariableSymbol? = null,
    weight: Float = SymbolWeights.Regular,
    tint: Color = LocalContentColor.current,
) {
    val isGlassStyle = LocalGlassStyle.current
    val iconSize = adaptiveTopBarIconSize(isGlassStyle)
    Icon(
        painter = rememberSymbolPainter(
            symbol = if (isGlassStyle && glassSymbol != null) glassSymbol else symbol,
            weight = weight,
            defaultSize = iconSize,
        ),
        contentDescription = contentDescription,
        modifier = Modifier.size(iconSize).then(modifier),
        tint = tint,
    )
}

@Composable
fun adaptiveBackIcon(): ImageVector {
    val isGlassStyle = LocalGlassStyle.current
    val iconSize = adaptiveTopBarIconSize(isGlassStyle)
    return remember(isGlassStyle, iconSize) {
        (if (isGlassStyle) MiuixIcons.Symbol.ChevronBackward else MiuixIcons.Symbol.Back)
            .toImageVector(defaultSize = iconSize)
    }
}

private object NoOpBackdrop : Backdrop {
    override val isCoordinatesDependent: Boolean = false
    override fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBackdrop(
        density: androidx.compose.ui.unit.Density,
        coordinates: androidx.compose.ui.layout.LayoutCoordinates?,
        layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {}
}

@Composable
fun AdaptiveTabRow(
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    colors: TabRowColors = TabRowDefaults.tabRowColors(),
) {
    if (LocalGlassStyle.current) {
        val inBar = LocalInGlassBar.current || LocalInGlassBottomContent.current || LocalBarScrollBehavior.current != null
        val rawBackdrop = if (inBar) LocalBarBackdrop.current else null
        val isBlurActive = rawBackdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()
        val backdrop = if (isBlurActive) rawBackdrop else NoOpBackdrop
        val surfaceAlpha = if (inBar && isBlurActive && LocalBarContentScrolled.current) 1f else 0f

        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedTabIndex,
            onSelect = onTabSelected,
            backdrop = backdrop,
            surfaceAlpha = surfaceAlpha,
            modifier = modifier,
        )
    } else {
        TabRow(
            tabs = tabs,
            selectedTabIndex = selectedTabIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
            colors = colors,
        )
    }
}

@Stable
class NavPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    var selectedIndex by mutableIntStateOf(pagerState.currentPage)
        private set

    val selectedPage: Int
        get() = selectedIndex

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedIndex) return

        navJob?.cancel()
        selectedIndex = targetIndex
        isNavigating = true

        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.scroll(MutatePriority.UserInput) {
                    val distance = abs(targetIndex - pagerState.currentPage).coerceAtLeast(2)
                    val duration = 100 * distance + 100
                    val layoutInfo = pagerState.layoutInfo
                    val pageSize = layoutInfo.pageSize + layoutInfo.pageSpacing
                    val currentDistanceInPages =
                        targetIndex - pagerState.currentPage - pagerState.currentPageOffsetFraction
                    val scrollPixels = currentDistanceInPages * pageSize

                    var previousValue = 0f
                    animate(
                        initialValue = 0f,
                        targetValue = scrollPixels,
                        animationSpec = tween(easing = EaseInOut, durationMillis = duration),
                    ) { currentValue, _ ->
                        previousValue += scrollBy(currentValue - previousValue)
                    }
                }

                if (pagerState.currentPage != targetIndex) {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedIndex = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun scrollToPage(targetIndex: Int) {
        if (targetIndex == selectedIndex) return

        navJob?.cancel()
        selectedIndex = targetIndex
        isNavigating = false

        coroutineScope.launch {
            pagerState.scrollToPage(targetIndex)
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedIndex != pagerState.currentPage) {
            selectedIndex = pagerState.currentPage
        }
    }
}

@Composable
fun rememberNavPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
): NavPagerState {
    val state = remember(pagerState, coroutineScope) {
        NavPagerState(pagerState, coroutineScope)
    }
    LaunchedEffect(pagerState.currentPage) {
        state.syncPage()
    }
    return state
}

/** One floating action button, switching between glass and ordinary style. */
@Composable
fun AdaptiveFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    contentColor: Color = Color.White,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        if (LocalGlassStyle.current) {
            val rawBackdrop = backdrop ?: LocalAppBackdrop.current
            val isBlurActive = rawBackdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()
            GlassFloatingActionButton(
                onClick = onClick,
                modifier = modifier,
                backdrop = if (isBlurActive) rawBackdrop else null,
                content = content,
            )
        } else {
            FloatingActionButton(
                onClick = onClick,
                modifier = modifier,
                content = content,
            )
        }
    }
}
