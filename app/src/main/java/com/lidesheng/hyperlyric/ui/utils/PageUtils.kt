// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.utils

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.search.LocalSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightViewport
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun Modifier.pageScrollModifiers(
    enableScrollEndHaptic: Boolean,
    showTopAppBar: Boolean,
    topAppBarScrollBehavior: ScrollBehavior,
    nestedScrollBeforeTopBar: NestedScrollConnection? = null,
): Modifier {
    val state = topAppBarScrollBehavior.state
    val onOffsetChanged: (Float) -> Unit = remember(state) { { state.overscrollOffset = it } }
    val highlightController = LocalSearchHighlightController.current
    return this
        .then(if (highlightController != null) Modifier.searchHighlightViewport(highlightController) else Modifier)
        .then(if (enableScrollEndHaptic) Modifier.scrollEndHaptic() else Modifier)
        .overScrollVertical(onOffsetChanged = if (showTopAppBar) onOffsetChanged else null)
        .then(if (nestedScrollBeforeTopBar != null) Modifier.nestedScroll(nestedScrollBeforeTopBar) else Modifier)
        .then(if (showTopAppBar) Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection) else Modifier)
        .fillMaxHeight()
}

val LocalPageStartReserved = staticCompositionLocalOf { false }

@Composable
fun pageContentPadding(
    innerPadding: PaddingValues,
    outerPadding: PaddingValues = PaddingValues(0.dp),
    extraTop: Dp = 0.dp,
    extraStart: Dp = 0.dp,
    extraEnd: Dp = 0.dp,
    extraBottom: Dp = 0.dp,
    includeDefaultTopSpacing: Boolean = true,
): PaddingValues {
    val safe = WindowInsets.systemBars.union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout).asPaddingValues()
    val startReserved = LocalPageStartReserved.current
    val defaultTop = if (includeDefaultTopSpacing) 4.dp else 0.dp
    return remember(innerPadding, outerPadding, safe, startReserved, extraTop, extraStart, extraEnd, extraBottom, defaultTop) {
        object : PaddingValues {
            override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp {
                val reserved = startReserved && layoutDirection == LayoutDirection.Ltr
                val safeSide = if (reserved) 0.dp else safe.calculateLeftPadding(layoutDirection)
                return (if (reserved) 0.dp else maxOf(innerPadding.calculateLeftPadding(layoutDirection),
                    outerPadding.calculateLeftPadding(layoutDirection), safeSide)) +
                    if (layoutDirection == LayoutDirection.Ltr) extraStart else extraEnd
            }
            override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp {
                val reserved = startReserved && layoutDirection == LayoutDirection.Rtl
                val safeSide = if (reserved) 0.dp else safe.calculateRightPadding(layoutDirection)
                return (if (reserved) 0.dp else maxOf(innerPadding.calculateRightPadding(layoutDirection),
                    outerPadding.calculateRightPadding(layoutDirection), safeSide)) +
                    if (layoutDirection == LayoutDirection.Rtl) extraStart else extraEnd
            }
            override fun calculateTopPadding(): Dp = maxOf(innerPadding.calculateTopPadding(),
                outerPadding.calculateTopPadding(), safe.calculateTopPadding()) + defaultTop + extraTop
            override fun calculateBottomPadding(): Dp = maxOf(innerPadding.calculateBottomPadding(),
                outerPadding.calculateBottomPadding(), safe.calculateBottomPadding()) + extraBottom
        }
    }
}

@Composable
fun rememberBlurBackdrop(): LayerBackdrop? {
    if (!isRuntimeShaderSupported()) return null
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(
            UIConstants.PREF_NAME,
            android.content.Context.MODE_PRIVATE
        )
    }

    var isBlurEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_ENABLE_BLUR,
                UIConstants.DEFAULT_ENABLE_BLUR
            )
        )
    }

    val listener = remember {
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == UIConstants.KEY_ENABLE_BLUR) {
                isBlurEnabled = p.getBoolean(
                    key,
                    UIConstants.DEFAULT_ENABLE_BLUR
                )
            }
        }
    }

    DisposableEffect(prefs) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    if (!isBlurEnabled) return null

    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

val LocalAppBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Same window-size policy as the ordinary Example navigation shell. */
@Composable
fun isWideAppWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        val width = size.width.toDp()
        val height = size.height.toDp()
        width >= 840.dp || (width >= 600.dp && width > 0.dp && height / width < 1.2f)
    }
}

object GlassBottomBarDefaults {
    const val MAX_ALPHA: Float = 0.90f
    private val stops = List(17) { it / 16f }
    private val opacities = stops.map { t ->
        val fade = t * t * t * (t * (t * 6f - 15f) + 10f)
        MAX_ALPHA * fade
    }

    fun bandBrush(color: Color): Brush {
        val colorStops = stops.zip(opacities).map { (stop, opacity) ->
            stop to color.copy(alpha = color.alpha * opacity)
        }.toTypedArray()
        return Brush.verticalGradient(*colorStops)
    }
}

@Composable
fun rememberAdaptiveBottomBarBandBrush(): Brush {
    val color = MiuixTheme.colorScheme.surface
    return remember(color) { GlassBottomBarDefaults.bandBrush(color) }
}
