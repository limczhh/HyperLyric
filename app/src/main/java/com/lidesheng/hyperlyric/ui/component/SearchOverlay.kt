// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Error
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

object AppSearchOverlayDefaults {
    val BarBottomPadding: Dp = 12.dp
    val TopSpacer: Dp = 4.dp
    val CardBottomPadding: Dp = 12.dp
    val PillMaterialThreshold: Dp = BarBottomPadding + TopSpacer

    /** Dark mode uses Miuix's native `surfaceContainerHigh`; light mode keeps Xiaomi's composited pill fill. */
    @Composable
    fun restingPillFill(): Color {
        val colors = MiuixTheme.colorScheme
        return if (colors.surface.luminance() < 0.5f) {
            colors.surfaceContainerHigh
        } else {
            Color(0x0F000000).compositeOver(colors.surface)
        }
    }
}

@Stable
class AppSearchOverlayScope internal constructor(
    val contentPadding: PaddingValues,
    val horizontalInsets: WindowInsets,
    val setQuery: (String) -> Unit,
    val hideKeyboard: () -> Unit,
    val onOverscrollOffsetChanged: (Float) -> Unit,
)

private val SearchOverlayEasing: Easing = run {
    val tau = 2.0 * PI
    val omega = tau / 0.75
    val stiffness = (omega * omega).toFloat()
    val damping = (0.98 * 2.0 * omega).toFloat()
    val decay = -damping / 2f
    val frequency = sqrt(-(damping.toDouble() * damping - stiffness.toDouble() * 4)).toFloat() / 2f
    val sineCoefficient = decay / frequency
    Easing { fraction ->
        (
            1.0 + exp((decay * fraction).toDouble()) *
                (-cos((frequency * fraction).toDouble()) + sineCoefficient * sin((frequency * fraction).toDouble()))
            ).toFloat()
    }
}

private val SearchOverlayProgressiveGradient = ProgressiveBlur.Top.copy(curve = 0.5f)

/**
 * Shared full-screen search overlay used by both Settings Search and Poetry Search.
 *
 * Mirrors Miuix v0.9.5-rc08 `GlassSearchOverlay` motion, progressive blur band, and
 * `ScrollSearchPillBackground` layering while supporting external query write-back,
 * `ImeAction.Search`, and overscroll-triggered glass transition.
 */
@Composable
fun AppSearchOverlay(
    expanded: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onDismissRequest: () -> Unit,
    label: String,
    scrollOffset: () -> Float,
    modifier: Modifier = Modifier,
    openFresh: Boolean = expanded,
    onFreshOpenConsumed: () -> Unit = {},
    onSearch: (String) -> Unit = {},
    blurEnabled: Boolean = LocalBlurEnabled.current,
    content: @Composable AppSearchOverlayScope.(trimmedQuery: String) -> Unit,
) {
    val transition = updateTransition(expanded, label = "appSearch")
    val progress = transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchOverlayEasing) },
        label = "appSearchGeometry",
    ) { if (it) 1f else 0f }
    val cancelAlpha = transition.animateFloat(
        transitionSpec = { tween(150, delayMillis = if (targetState) 100 else 0, easing = LinearEasing) },
        label = "appSearchCancelAlpha",
    ) { if (it) 1f else 0f }

    val active by remember(expanded, progress) {
        derivedStateOf { expanded || progress.value > 1f / 255f }
    }
    val queryState = rememberTextFieldState(initialText = query)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val direction = LocalLayoutDirection.current

    LaunchedEffect(queryState) {
        snapshotFlow { queryState.text.toString() }
            .distinctUntilChanged()
            .collect { latest ->
                if (latest != currentQuery) {
                    currentOnQueryChange(latest)
                }
            }
    }

    LaunchedEffect(query) {
        if (queryState.text.toString() != query) {
            queryState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(expanded, openFresh) {
        if (expanded && openFresh) {
            focusRequester.requestFocus()
            keyboard?.show()
            onFreshOpenConsumed()
        } else if (!expanded && active) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    // Keep the back handler mounted outside `if (!active) return` so re-opening or returning
    // to the overlay never loses back interception to the Activity / launcher.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = expanded,
        onBackCompleted = onDismissRequest,
    )

    if (!active) return

    val safeInsets = WindowInsets.systemBars
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
    val topInsets = safeInsets.only(WindowInsetsSides.Top)
    val horizontalInsets = safeInsets.only(WindowInsetsSides.Horizontal)
    val bottomInsets = safeInsets.only(WindowInsetsSides.Bottom)

    val cancelDescription = stringResource(R.string.cancel)
    val searchIcon = remember { MiuixIcons.Symbol.Search.toImageVector(defaultSize = 20.dp) }
    val closeIcon = remember { MiuixIcons.Symbol.Close.toImageVector() }

    val colors = MiuixTheme.colorScheme
    val hintColor = colors.onSurfaceContainerHigh
    val restingPillFill = AppSearchOverlayDefaults.restingPillFill()
    val blurActive = blurEnabled && isRuntimeShaderSupported()
    val contentBackdrop = if (blurActive) rememberLayerBackdrop() else null

    var overscrollOffset by remember { mutableFloatStateOf(0f) }
    val currentScrollOffset by rememberUpdatedState(scrollOffset)
    val effectiveScrollOffsetProvider: () -> Float = {
        val overscrollPush = if (overscrollOffset < 0f) -overscrollOffset else 0f
        maxOf(currentScrollOffset(), overscrollPush)
    }

    val contentScrolled by remember { derivedStateOf { effectiveScrollOffsetProvider() > 0.5f } }
    val bandProgress = animateFloatAsState(
        targetValue = if (expanded && contentScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = LinearEasing),
        label = "appSearchHeaderMask",
    )

    val thresholdPx = with(LocalDensity.current) { AppSearchOverlayDefaults.PillMaterialThreshold.toPx() }
    val hasOverlap by remember(thresholdPx) {
        derivedStateOf { effectiveScrollOffsetProvider() > thresholdPx }
    }
    val pillMaterialProgress = if (contentBackdrop != null) {
        animateFloatAsState(
            targetValue = if (expanded && hasOverlap) 1f else 0f,
            animationSpec = tween(durationMillis = 450, easing = LinearEasing),
            label = "appSearchPillMaterial",
        )
    } else {
        null
    }

    val searchBarSpace = GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding +
        AppSearchOverlayDefaults.BarBottomPadding
    val baseBandHeight = searchBarSpace + GlassSearchOverlayDefaults.ProgressiveBlurOverhang
    val trimmedQuery = queryState.text.toString().trim()

    val contentPadding = PaddingValues(
        top = topInsets.asPaddingValues().calculateTopPadding() + searchBarSpace + AppSearchOverlayDefaults.TopSpacer,
        bottom = bottomInsets.asPaddingValues().calculateBottomPadding() + 16.dp,
    )
    val overlayScope = remember(contentPadding, horizontalInsets, keyboard) {
        AppSearchOverlayScope(
            contentPadding = contentPadding,
            horizontalInsets = horizontalInsets,
            setQuery = { value ->
                queryState.setTextAndPlaceCursorAtEnd(value)
                currentOnQueryChange(value)
            },
            hideKeyboard = { keyboard?.hide() },
            onOverscrollOffsetChanged = { overscrollOffset = it },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent {
                if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
                    onDismissRequest()
                    true
                } else {
                    false
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind { drawRect(colors.surface.copy(alpha = progress.value.coerceIn(0f, 1f))) }
                .clickable(interactionSource = null, indication = null) { keyboard?.hide() },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                    .background(colors.surface),
            ) {
                overlayScope.content(trimmedQuery)
            }

            // Progressive blur / fade header band behind the floating search pill.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val bandHeightPx = (topInsets.getTop(this) + baseBandHeight.roundToPx())
                            .coerceIn(0, constraints.maxHeight)
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = bandHeightPx, maxHeight = bandHeightPx),
                        )
                        layout(placeable.width, bandHeightPx) { placeable.placeRelative(0, 0) }
                    }
                    .graphicsLayer { alpha = bandProgress.value }
                    .then(
                        if (contentBackdrop != null) {
                            val blendColors = remember(colors.surface) {
                                listOf(BlendColorEntry(colors.surface.copy(alpha = 0.3f)))
                            }
                            val bandActive by remember { derivedStateOf { bandProgress.value > 0.001f } }
                            Modifier.progressiveTextureBlur(
                                backdrop = contentBackdrop,
                                shape = RectangleShape,
                                gradient = SearchOverlayProgressiveGradient,
                                blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                                colors = BlurDefaults.blurColors(blendColors = blendColors),
                                enabled = bandActive,
                            )
                        } else {
                            Modifier.drawWithCache {
                                val insetFraction = (topInsets.getTop(this).toFloat() / size.height.coerceAtLeast(1f))
                                    .coerceIn(0f, 0.8f)
                                val fadeBrush = Brush.verticalGradient(
                                    0f to colors.surface,
                                    insetFraction to colors.surface,
                                    0.82f to colors.surface.copy(alpha = 0.85f),
                                    1f to Color.Transparent,
                                )
                                onDrawBehind { drawRect(fadeBrush) }
                            }
                        },
                    ),
            )

            // Search bar & cancel button — aligned with Miuix GlassSearchOverlay scrolling pill transition.
            val pillShape = rememberSquircleShape(GlassCapsule)
            val glassMaterial = if (contentBackdrop != null) GlassSearchOverlayDefaults.material() else null
            val glassStroke = if (contentBackdrop != null) GlassSearchOverlayDefaults.stroke() else null
            val glassShadow = if (contentBackdrop != null) GlassSearchOverlayDefaults.shadow() else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(horizontalInsets)
                    .windowInsetsPadding(topInsets)
                    .padding(
                        start = GlassSearchOverlayDefaults.HorizontalPadding,
                        end = GlassSearchOverlayDefaults.HorizontalPadding,
                        top = GlassSearchOverlayDefaults.VerticalPadding,
                        bottom = AppSearchOverlayDefaults.BarBottomPadding,
                    )
                    .graphicsLayer { translationY = -topInsets.getTop(this) * (1f - progress.value) },
            ) {
                BasicTextField(
                    state = queryState,
                    enabled = expanded,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MiuixTheme.textStyles.body1.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = {
                        if (trimmedQuery.isNotEmpty()) {
                            onSearch(trimmedQuery)
                        }
                        keyboard?.hide()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val endSpace = (54.dp.toPx() * progress.value).toInt()
                            val width = (constraints.maxWidth - endSpace).coerceAtLeast(0)
                            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .height(GlassSearchOverlayDefaults.BarHeight)
                        .focusRequester(focusRequester),
                    decorator = { field ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (pillMaterialProgress == null) {
                                        Modifier.background(restingPillFill, pillShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            if (pillMaterialProgress != null && contentBackdrop != null && glassMaterial != null) {
                                ScrollSearchPillBackground(
                                    backdrop = contentBackdrop,
                                    shape = pillShape,
                                    fill = restingPillFill,
                                    style = GlassDefaults.Style,
                                    material = glassMaterial,
                                    stroke = glassStroke,
                                    shadow = glassShadow,
                                    progress = { pillMaterialProgress.value },
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = searchIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = hintColor,
                                )
                                Box(Modifier.weight(1f)) {
                                    if (queryState.text.isEmpty()) {
                                        Text(
                                            text = label,
                                            color = hintColor,
                                            style = MiuixTheme.textStyles.body1.copy(
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    field()
                                }
                                if (queryState.text.isNotEmpty()) {
                                    SearchClearButton(
                                        onClick = {
                                            queryState.clearText()
                                            onQueryChange("")
                                            focusRequester.requestFocus()
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    },
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .graphicsLayer {
                            val fraction = progress.value
                            translationX = 66.dp.toPx() * (1f - fraction) * if (direction == LayoutDirection.Ltr) 1f else -1f
                            scaleX = fraction
                            scaleY = fraction
                            alpha = cancelAlpha.value
                            val blur = 50f * (1f - cancelAlpha.value)
                            renderEffect = if (blurActive && blur > 0.5f) {
                                BlurEffect(blur, blur, TileMode.Decal)
                            } else {
                                null
                            }
                        },
                ) {
                    if (pillMaterialProgress != null && contentBackdrop != null && glassMaterial != null) {
                        ScrollSearchPillBackground(
                            backdrop = contentBackdrop,
                            shape = pillShape,
                            fill = restingPillFill,
                            style = GlassDefaults.Style,
                            material = glassMaterial,
                            stroke = glassStroke,
                            shadow = glassShadow,
                            progress = { pillMaterialProgress.value },
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    IconButton(
                        onClick = onDismissRequest,
                        enabled = expanded,
                        modifier = Modifier
                            .size(GlassSearchOverlayDefaults.BarHeight)
                            .then(
                                if (pillMaterialProgress == null) {
                                    Modifier.background(restingPillFill, pillShape)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Icon(
                            imageVector = closeIcon,
                            contentDescription = cancelDescription,
                            modifier = Modifier.size(28.dp),
                            tint = colors.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchEmptyState(
    text: String,
    modifier: Modifier = Modifier,
    symbol: VariableSymbol = MiuixIcons.Symbol.Error,
) {
    val emptyColor = MiuixTheme.colorScheme.onSurfaceSecondary
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.alpha(0.55f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = rememberSymbolPainter(
                    symbol = symbol,
                    defaultSize = 64.dp,
                ),
                contentDescription = null,
                tint = emptyColor,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = text,
                style = MiuixTheme.textStyles.headline1,
                color = emptyColor,
            )
        }
    }
}

/**
 * Highlights all case-insensitive occurrences of space-separated query tokens in [text].
 */
fun buildSearchHighlightedText(
    text: String,
    query: String,
    highlightColor: Color,
    normalColor: Color,
): AnnotatedString = buildAnnotatedString {
    val tokens = query.trim()
        .split(' ')
        .filter { it.isNotEmpty() }
        .distinct()
    if (tokens.isEmpty() || text.isEmpty()) {
        withStyle(SpanStyle(color = normalColor)) { append(text) }
        return@buildAnnotatedString
    }

    val matched = BooleanArray(text.length)
    val lowerText = text.lowercase()
    for (token in tokens) {
        val lowerToken = token.lowercase()
        var from = 0
        while (from < lowerText.length) {
            val idx = lowerText.indexOf(lowerToken, startIndex = from)
            if (idx == -1) break
            val end = (idx + lowerToken.length).coerceAtMost(text.length)
            for (i in idx until end) matched[i] = true
            from = idx + lowerToken.length
        }
    }

    var cursor = 0
    while (cursor < text.length) {
        val isHit = matched[cursor]
        var end = cursor + 1
        while (end < text.length && matched[end] == isHit) end++
        withStyle(SpanStyle(color = if (isHit) highlightColor else normalColor)) {
            append(text.substring(cursor, end))
        }
        cursor = end
    }
}

@Composable
private fun ScrollSearchPillBackground(
    backdrop: Backdrop,
    shape: GlassShape,
    fill: Color,
    style: GlassStyle,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    shadow: GlassShadow?,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val currentProgress by rememberUpdatedState(progress)
    val showGlass by remember { derivedStateOf { currentProgress() > 0.001f } }
    Box(modifier = modifier) {
        if (showGlass) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = currentProgress().coerceIn(0f, 1f) }
                    .glassShadow(shape, shadow, 1f),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(fill, shape),
        )
        if (showGlass) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = currentProgress().coerceIn(0f, 1f) }
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        style = style,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        }
    }
}
