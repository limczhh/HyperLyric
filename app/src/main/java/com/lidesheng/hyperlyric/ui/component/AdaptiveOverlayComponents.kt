// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component

import com.lidesheng.hyperlyric.ui.component.dialog.LocalGlassDialog
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownColors
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.layout.SheetMotion
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.popup.OverlayDropdownPopup
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

private val LocalBottomSheetBlurActive = staticCompositionLocalOf { false }

@Composable
fun AdaptiveBottomSheet(
    show: Boolean,
    title: String?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    enableNestedScroll: Boolean = true,
    allowDismiss: Boolean = true,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    scrollOffset: (() -> Float)? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val glassStyle = LocalGlassStyle.current
    if (glassStyle) {
        val rawBackdrop = LocalAppBackdrop.current
        val isBlurActive = LocalBlurEnabled.current && isRuntimeShaderSupported() && rawBackdrop != null
        GlassBottomSheet(
            onDismissRequest = onDismissRequest,
            show = show,
            backdrop = if (isBlurActive) rawBackdrop else null,
            modifier = modifier,
            enableNestedScroll = enableNestedScroll,
            allowDismiss = allowDismiss,
            progressiveBlur = isBlurActive,
            title = title,
            startAction = startAction,
            endAction = endAction,
            insideMargin = insideMargin,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            onDismissFinished = onDismissFinished,
            scrollOffset = scrollOffset,
            content = { innerPadding ->
                CompositionLocalProvider(
                    LocalGlassDialog provides true,
                    LocalBottomSheetBlurActive provides isBlurActive,
                ) {
                    content(innerPadding)
                }
            },
        )
    } else {
        OverlayBottomSheet(
            show = show,
            title = title,
            modifier = modifier,
            backgroundColor = MiuixTheme.colorScheme.surface,
            dimColor = MiuixTheme.colorScheme.windowDimming,
            insideMargin = insideMargin,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            allowDismiss = allowDismiss,
            enableNestedScroll = enableNestedScroll,
            startAction = startAction,
            endAction = endAction,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            motion = SheetMotion.Default,
            content = {
                CompositionLocalProvider(
                    LocalGlassDialog provides false,
                    LocalBottomSheetBlurActive provides false,
                ) {
                    content(PaddingValues(0.dp))
                }
            },
        )
    }
}

@Composable
fun AdaptiveBottomSheetIconButton(
    symbol: VariableSymbol,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalGlassStyle.current) {
        GlassIconButton(onClick = onClick, modifier = modifier) {
            Icon(
                imageVector = symbol.toImageVector(),
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    } else {
        AdaptiveIconButton(onClick = onClick, modifier = modifier) {
            AdaptiveTopBarIcon(
                symbol = symbol,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun adaptiveBottomSheetCardColors(): CardColors =
    if (LocalGlassStyle.current && LocalBottomSheetBlurActive.current) {
        GlassCardDefaults.colors()
    } else {
        CardDefaults.defaultColors()
    }

@Composable
fun AdaptiveOverlayDropdownPreference(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    dropdownColors: DropdownColors = DropdownDefaults.dropdownColors(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    maxHeight: Dp? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    val glassStyle = LocalGlassStyle.current
    val actualEnabled = enabled && items.isNotEmpty()
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var activePopupIsGlass by remember { mutableStateOf<Boolean?>(null) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val hapticFeedback = LocalHapticFeedback.current
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentOnSelectedIndexChange by rememberUpdatedState(onSelectedIndexChange)

    val setExpanded: (Boolean) -> Unit = remember {
        { next ->
            if (expanded != next) {
                expanded = next
                if (next) {
                    if (!mounted.value) {
                        activePopupIsGlass = glassStyle
                    }
                    mounted.value = true
                }
                currentOnExpandedChange?.invoke(next)
            }
        }
    }

    LaunchedEffect(actualEnabled) {
        if (!actualEnabled && expanded) {
            setExpanded(false)
        }
    }

    LaunchedEffect(expanded, mounted.value, activePopupIsGlass) {
        if (!expanded && mounted.value && activePopupIsGlass == true) {
            delay(420L)
            mounted.value = false
            activePopupIsGlass = null
        }
    }

    val actionColor = if (actualEnabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }

    val overlayEntry = remember(items, selectedIndex) {
        DropdownEntry(
            items.mapIndexed { index, item ->
                DropdownItem(
                    text = item,
                    selected = index == selectedIndex,
                    onClick = { currentOnSelectedIndexChange?.invoke(index) },
                )
            },
        )
    }

    BasicComponent(
        modifier = modifier.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                anchorBounds = coords.boundsInWindow()
            }
        },
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = {
            Row(
                modifier = if (glassStyle || activePopupIsGlass == true) {
                    Modifier.glassPopupAnchorValue(anchor)
                } else {
                    Modifier
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val value = items.getOrNull(selectedIndex)
                if (showValue && !value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
            if (items.isNotEmpty() && (!glassStyle || activePopupIsGlass == false)) {
                OverlayDropdownPopup(
                    entry = overlayEntry,
                    show = expanded && actualEnabled && activePopupIsGlass == false,
                    onDismiss = { setExpanded(false) },
                    onDismissFinished = {
                        mounted.value = false
                        if (activePopupIsGlass == false) {
                            activePopupIsGlass = null
                        }
                    },
                    maxHeight = maxHeight,
                    dropdownColors = dropdownColors,
                    renderInRootScaffold = renderInRootScaffold,
                )
            }
        },
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        onClick = {
            if (actualEnabled) {
                val next = !expanded
                setExpanded(next)
                if (next) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            }
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
        enabled = actualEnabled,
    )

    if (!mounted.value || activePopupIsGlass != true) return

    val rawBackdrop = LocalAppBackdrop.current
    val isBlurActive = rawBackdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()
    val resolvedBackdrop = if (isBlurActive) rawBackdrop else null
    val sizing = remember(maxHeight) {
        if (maxHeight == null) GlassPopupSizing() else GlassPopupSizing(maxHeight = maxHeight)
    }

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = expanded && actualEnabled,
                onDismissRequest = { setExpanded(false) },
                anchorBounds = anchorBounds,
                backdrop = resolvedBackdrop,
                anchor = anchor,
                sizing = sizing,
            ) {
                items.forEachIndexed { index, item ->
                    GlassPopupItem(
                        text = item,
                        selected = selectedIndex == index,
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            setExpanded(false)
                            currentOnSelectedIndexChange?.invoke(index)
                        },
                    )
                }
            }
        }
    }
}

/**
 * 与 Miuix `OverlayListPopup` / `GlassPopup` 保持完全一致的双主题悬浮容器样式。
 * - Glass 模式：采样 [backdrop] + `GlassPopupDefaults` 材质、高光描边、阴影与 Squircle 圆角；
 * - 普通 Miuix 模式：`surfaceContainer` 底色 + 柔和阴影 + Squircle 圆角。
 */
@Composable
fun Modifier.adaptiveFloatingSurface(
    cornerRadius: Dp,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    blurEnabled: Boolean = LocalBlurEnabled.current,
    shadowElevation: Dp = 8.dp,
): Modifier {
    val glassStyle = LocalGlassStyle.current
    return if (glassStyle) {
        val glassShape = remember(cornerRadius) { GlassShape(cornerRadius) }
        val rawBackdrop = backdrop ?: LocalAppBackdrop.current
        val isBlurActive = blurEnabled && isRuntimeShaderSupported() && rawBackdrop != null
        this.glassPanel(
            backdrop = if (isBlurActive) rawBackdrop else null,
            shape = glassShape,
            material = GlassPopupDefaults.material(),
            stroke = GlassPopupDefaults.stroke(),
            shadow = GlassShadows.Regular,
            shading = false,
            fallback = Modifier.background(GlassPopupDefaults.containerColor()),
        )
    } else {
        val roundedShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
        this
            .shadow(
                elevation = shadowElevation,
                shape = roundedShape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.12f),
            )
            .squircleSurface(
                color = MiuixTheme.colorScheme.surfaceContainer,
                cornerRadius = cornerRadius,
            )
    }
}
