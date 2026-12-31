// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import java.util.Locale
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.color.api.toHsv
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal object HexColorInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence()
        if (text.length > 9 ||
            (text.isNotEmpty() && text[0] != '#' && !text[0].isHexDigit()) ||
            text.drop(1).any { !it.isHexDigit() }
        ) {
            revertAllChanges()
        }
    }
}

private fun Char.isHexDigit(): Boolean =
    this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

internal fun formatHexArgb(color: Color, opacity: Float): String {
    val alpha = (opacity.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val rgb = color.copy(alpha = 1f).toArgb() and 0x00FFFFFF
    return String.format(Locale.US, "#%02X%06X", alpha, rgb)
}

internal data class ParsedHexColor(val rgb: Color, val opacity: Float?)

internal fun parseHexColor(input: String): ParsedHexColor? {
    val clean = input.trim().removePrefix("#")
    if (!clean.all { it.isHexDigit() }) return null
    return when (clean.length) {
        6 -> {
            val rgb = clean.toIntOrNull(16) ?: return null
            ParsedHexColor(rgb = Color(0xFF000000.toInt() or rgb), opacity = null)
        }
        8 -> {
            val argb = clean.toLongOrNull(16)?.toInt() ?: return null
            val alpha = ((argb ushr 24) and 0xFF) / 255f
            ParsedHexColor(
                rgb = Color(0xFF000000.toInt() or (argb and 0x00FFFFFF)),
                opacity = alpha.coerceIn(0f, 1f)
            )
        }
        else -> null
    }
}

private fun contrastContentColor(background: Color): Color =
    if (background.luminance() > 0.179f) Color.Black else Color.White

@Composable

fun DualColorPaletteDialog(
    show: Boolean,
    title: String,
    initialDarkBgColor: Int,
    initialDarkBgOpacity: Float = 1f,
    initialLightBgColor: Int,
    initialLightBgOpacity: Float = 1f,
    defaultDarkBgPreviewColor: Color = Color.White,
    defaultLightBgPreviewColor: Color = Color.Black,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (darkBgColor: Int, darkBgOpacity: Float, lightBgColor: Int, lightBgOpacity: Float) -> Unit,
) {
    val resolvedDarkInitialColor = (if (initialDarkBgColor != 0) Color(initialDarkBgColor) else defaultDarkBgPreviewColor)
        .copy(alpha = 1f)
    val resolvedDarkInitialOpacity = initialDarkBgOpacity.coerceIn(0f, 1f)
    val resolvedLightInitialColor = (if (initialLightBgColor != 0) Color(initialLightBgColor) else defaultLightBgPreviewColor)
        .copy(alpha = 1f)
    val resolvedLightInitialOpacity = initialLightBgOpacity.coerceIn(0f, 1f)

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var lightDraftColor by remember { mutableStateOf(resolvedLightInitialColor) }
    var lightDraftOpacity by remember { mutableStateOf(resolvedLightInitialOpacity) }
    var darkDraftColor by remember { mutableStateOf(resolvedDarkInitialColor) }
    var darkDraftOpacity by remember { mutableStateOf(resolvedDarkInitialOpacity) }
    val hexInputState = rememberTextFieldState(
        formatHexArgb(resolvedLightInitialColor, resolvedLightInitialOpacity)
    )
    var suppressHexSync by remember { mutableStateOf(false) }

    LaunchedEffect(
        show,
        initialDarkBgColor,
        initialDarkBgOpacity,
        initialLightBgColor,
        initialLightBgOpacity,
    ) {
        if (show) {
            val resetDarkColor = (if (initialDarkBgColor != 0) Color(initialDarkBgColor) else defaultDarkBgPreviewColor)
                .copy(alpha = 1f)
            val resetDarkOpacity = initialDarkBgOpacity.coerceIn(0f, 1f)
            val resetLightColor = (if (initialLightBgColor != 0) Color(initialLightBgColor) else defaultLightBgPreviewColor)
                .copy(alpha = 1f)
            val resetLightOpacity = initialLightBgOpacity.coerceIn(0f, 1f)
            selectedTabIndex = 0
            lightDraftColor = resetLightColor
            lightDraftOpacity = resetLightOpacity
            darkDraftColor = resetDarkColor
            darkDraftOpacity = resetDarkOpacity
            suppressHexSync = true
            hexInputState.setTextAndPlaceCursorAtEnd(formatHexArgb(resetLightColor, resetLightOpacity))
            suppressHexSync = false
        }
    }

    LaunchedEffect(show, hexInputState) {
        if (!show) return@LaunchedEffect
        snapshotFlow { hexInputState.text.toString() }.collect { text ->
            if (suppressHexSync) return@collect
            val parsed = parseHexColor(text) ?: return@collect
            if (selectedTabIndex == 0) {
                if (parsed.rgb.toArgb() != lightDraftColor.copy(alpha = 1f).toArgb()) {
                    lightDraftColor = parsed.rgb
                }
                if (parsed.opacity != null) {
                    lightDraftOpacity = parsed.opacity
                }
            } else {
                if (parsed.rgb.toArgb() != darkDraftColor.copy(alpha = 1f).toArgb()) {
                    darkDraftColor = parsed.rgb
                }
                if (parsed.opacity != null) {
                    darkDraftOpacity = parsed.opacity
                }
            }
        }
    }

    val isLightTab = selectedTabIndex == 0
    val previewRgb = (if (isLightTab) lightDraftColor else darkDraftColor).copy(alpha = 1f)
    val previewOpacity = if (isLightTab) lightDraftOpacity else darkDraftOpacity
    val previewColor = previewRgb.copy(alpha = previewOpacity)
    val confirmContentColor = contrastContentColor(
        previewColor.compositeOver(MiuixTheme.colorScheme.surface)
    )
    val hexSelectionColors = remember(previewRgb) {
        TextSelectionColors(
            handleColor = previewRgb,
            backgroundColor = previewRgb.copy(alpha = 0.35f),
        )
    }
    val tabs = listOf(
        stringResource(id = R.string.title_custom_text_color_light_bg),
        stringResource(id = R.string.title_custom_text_color_dark_bg),
    )

    AdaptiveDialog(
        title = title,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTabRow(
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { index ->
                    if (index != selectedTabIndex) {
                        selectedTabIndex = index
                        val targetColor = if (index == 0) lightDraftColor else darkDraftColor
                        val targetOpacity = if (index == 0) lightDraftOpacity else darkDraftOpacity
                        suppressHexSync = true
                        hexInputState.setTextAndPlaceCursorAtEnd(formatHexArgb(targetColor, targetOpacity))
                        suppressHexSync = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = TabRowDefaults.tabRowColors(backgroundColor = Color.Transparent),
            )
            ColorPalette(
                color = previewColor,
                showPreview = false,
                onColorChanged = { newColor ->
                    val opaque = newColor.copy(alpha = 1f)
                    val newOpacity = newColor.alpha.coerceIn(0f, 1f)
                    if (selectedTabIndex == 0) {
                        lightDraftColor = opaque
                        lightDraftOpacity = newOpacity
                    } else {
                        darkDraftColor = opaque
                        darkDraftOpacity = newOpacity
                    }
                    suppressHexSync = true
                    hexInputState.setTextAndPlaceCursorAtEnd(formatHexArgb(opaque, newOpacity))
                    suppressHexSync = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            )
            CompositionLocalProvider(LocalTextSelectionColors provides hexSelectionColors) {
                AdaptiveTextField(
                    state = hexInputState,
                    label = stringResource(id = R.string.label_hex_color),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    inputTransformation = HexColorInputTransformation,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    accentColor = previewRgb,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = dialogContentToButtonSpacing()),
                )
            }
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val finalDarkColor = 0xFF000000.toInt() or (darkDraftColor.toArgb() and 0x00FFFFFF)
                        val finalLightColor = 0xFF000000.toInt() or (lightDraftColor.toArgb() and 0x00FFFFFF)
                        onConfirm(finalDarkColor, darkDraftOpacity, finalLightColor, lightDraftOpacity)
                        onDismiss()
                },
                confirmContainerColor = previewColor,
                confirmContentColor = confirmContentColor,
            )
        }
    }
}
