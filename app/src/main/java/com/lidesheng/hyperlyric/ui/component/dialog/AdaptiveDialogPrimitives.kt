// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal val LocalGlassDialog = staticCompositionLocalOf { false }

@Composable
internal fun dialogButtonSpacing(): Dp = if (LocalGlassDialog.current) 12.dp else 20.dp

@Composable
internal fun dialogContentToButtonSpacing(): Dp = if (LocalGlassDialog.current) 12.dp else 16.dp

@Composable
fun AdaptiveDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    modifier: Modifier = Modifier,
    maxWidth: Dp = DialogDefaults.MaxWidth,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val glassStyle = LocalGlassStyle.current
    val backdrop = LocalAppBackdrop.current
    val isBlurActive = LocalBlurEnabled.current && isRuntimeShaderSupported() && backdrop != null
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        modifier = modifier,
        dimColor = if (glassStyle) GlassDialogDefaults.ScrimColor else MiuixTheme.colorScheme.windowDimming,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        motion = if (glassStyle) DialogMotion.Glass else DialogMotion.Default,
        surface = if (glassStyle) glassDialogSurface(backdrop = if (isBlurActive) backdrop else null) else null,
        maxWidth = maxWidth,
    ) {
        CompositionLocalProvider(LocalGlassDialog provides glassStyle) {
            content()
        }
    }
}

enum class AdaptiveDialogButtonRole {
    Normal,
    Primary,
    Destructive,
}

@Composable
fun AdaptiveDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: AdaptiveDialogButtonRole = AdaptiveDialogButtonRole.Normal,
    containerColor: Color? = null,
    contentColor: Color? = null,
) {
    if (LocalGlassDialog.current) {
        val glassRole = when (role) {
            AdaptiveDialogButtonRole.Normal -> GlassDialogButtonRole.Normal
            AdaptiveDialogButtonRole.Primary -> GlassDialogButtonRole.Primary
            AdaptiveDialogButtonRole.Destructive -> GlassDialogButtonRole.Destructive
        }
        val baseColors = GlassDialogButtonDefaults.buttonColors(glassRole)
        val colors = if (containerColor != null || contentColor != null) {
            ButtonColors(
                color = containerColor ?: baseColors.color,
                disabledColor = baseColors.disabledColor,
                contentColor = contentColor ?: baseColors.contentColor,
                disabledContentColor = baseColors.disabledContentColor,
            )
        } else {
            baseColors
        }
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = glassRole,
            colors = colors,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        val baseColors = when (role) {
            AdaptiveDialogButtonRole.Normal -> ButtonDefaults.textButtonColors()
            AdaptiveDialogButtonRole.Primary -> ButtonDefaults.textButtonColorsPrimary()
            AdaptiveDialogButtonRole.Destructive -> ButtonDefaults.textButtonColors(
                textColor = MiuixTheme.colorScheme.error,
                disabledTextColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
            )
        }
        val colors = if (containerColor != null || contentColor != null) {
            baseColors.copy(
                color = containerColor ?: baseColors.color,
                textColor = contentColor ?: baseColors.textColor,
            )
        } else {
            baseColors
        }
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
        )
    }
}

@Composable
internal fun AdaptiveTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    inputTransformation: InputTransformation? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    accentColor: Color? = null,
) {
    if (LocalGlassDialog.current) {
        val colors = if (accentColor != null) {
            GlassTextFieldDefaults.textFieldColors(borderColor = accentColor)
        } else {
            GlassTextFieldDefaults.textFieldColors()
        }
        GlassTextField(
            state = state,
            modifier = modifier,
            colors = colors,
            label = label,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            lineLimits = lineLimits,
            cursorBrush = SolidColor(colors.borderColor),
        )
    } else {
        val colors = if (accentColor != null) {
            TextFieldDefaults.textFieldColors(borderColor = accentColor)
        } else {
            TextFieldDefaults.textFieldColors()
        }
        TextField(
            state = state,
            modifier = modifier,
            colors = colors,
            label = label,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            lineLimits = lineLimits,
            cursorBrush = SolidColor(colors.borderColor),
        )
    }
}

internal object DigitsOnlyInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
    }
}

internal object SignedIntegerInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence().toString()
        if (text.isNotEmpty() && text != "-" && text.toIntOrNull() == null) {
            revertAllChanges()
        }
    }
}

internal object DecimalInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().toString().isValidDecimalInput()) {
            revertAllChanges()
        }
    }
}

/** Attach only to the editable field in a single-input dialog. */
@Composable
internal fun rememberDialogInputFocusModifier(): Modifier {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequester, keyboardController) {
        withFrameNanos { }
        if (focusRequester.requestFocus()) keyboardController?.show()
    }

    return Modifier.focusRequester(focusRequester)
}


@Composable
internal fun DialogActionButtons(
    dismissText: String = stringResource(id = R.string.cancel),
    confirmText: String = stringResource(id = R.string.confirm),
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmRole: AdaptiveDialogButtonRole = AdaptiveDialogButtonRole.Primary,
    confirmContainerColor: Color? = null,
    confirmContentColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
        modifier = modifier.fillMaxWidth(),
    ) {
        AdaptiveDialogButton(
            text = dismissText,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
        )
        AdaptiveDialogButton(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.weight(1f),
            role = confirmRole,
            containerColor = confirmContainerColor,
            contentColor = confirmContentColor,
        )
    }
}
