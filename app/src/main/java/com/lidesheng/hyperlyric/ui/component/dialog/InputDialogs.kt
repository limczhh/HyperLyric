// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
data class MultiSelectDialogOption(
    val key: String,
    val title: String
)

@Composable
fun MultiSelectDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    options: List<MultiSelectDialogOption>,
    selectedKeys: Set<String>,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (Set<String>) -> Unit
) {
    var draftSelection by remember { mutableStateOf(selectedKeys) }
    LaunchedEffect(show) { if (show) draftSelection = selectedKeys }

    AdaptiveDialog(
        title = title,
        summary = summary,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
    ) {
        val isGlass = LocalGlassDialog.current
        Column(modifier = Modifier.fillMaxWidth()) {
            Card(
                modifier = Modifier
                    .padding(bottom = dialogContentToButtonSpacing())
                    .fillMaxWidth(),
                colors = CardDefaults.defaultColors(
                    color = if (isGlass) Color.Transparent else MiuixTheme.colorScheme.surface,
                    contentColor = MiuixTheme.colorScheme.onSurface
                )
            ) {
                Column {
                    options.forEach { option ->
                        CheckboxPreference(
                            title = option.title,
                            checked = option.key in draftSelection,
                            onCheckedChange = { checked ->
                                draftSelection = if (checked) {
                                    draftSelection + option.key
                                } else {
                                    draftSelection - option.key
                                }
                            },
                            checkboxLocation = CheckboxLocation.End
                        )
                    }
                }
            }
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    onConfirm(draftSelection)
                        onDismiss()
                },
            )
        }
    }
}

@Composable
fun NumberInputDialog(
    show: Boolean,
    title: String,
    label: String,
    summary: String? = null,
    initialValue: Int,
    min: Int,
    max: Int,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (Int) -> Unit
) {
    val inputState = rememberTextFieldState(initialValue.toString())
    LaunchedEffect(show) {
        if (show) {
            inputState.setTextAndPlaceCursorAtEnd(initialValue.toString())
        }
    }

    AdaptiveDialog(
        title = title,
        summary = summary,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
    ) {
        val inputFocusModifier = rememberDialogInputFocusModifier()
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = inputState,
                label = label,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = DigitsOnlyInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = inputFocusModifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
            )
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    inputState.text.toString().toIntOrNull()?.let {
                            onConfirm(it.coerceIn(min, max))
                            onDismiss()
                        }
                },
            )
        }
    }
}

@Composable
fun TextInputDialog(
    show: Boolean,
    title: String,
    initialValue: String,
    label: String = title,
    summary: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    confirmText: String = stringResource(id = R.string.confirm),
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (String) -> Unit
) {
    val inputState = rememberTextFieldState(initialValue)
    LaunchedEffect(show) {
        if (show) inputState.setTextAndPlaceCursorAtEnd(initialValue)
    }

    AdaptiveDialog(
        title = title,
        summary = summary,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
    ) {
        val inputFocusModifier = rememberDialogInputFocusModifier()
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = inputState,
                label = label,
                keyboardOptions = keyboardOptions,
                modifier = inputFocusModifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 15),
            )
            DialogActionButtons(
                confirmText = confirmText,
                onDismiss = onDismiss,
                onConfirm = { onConfirm(inputState.text.toString()); onDismiss() },
            )
        }
    }
}

@Composable
fun SimpleDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    confirmText: String = stringResource(id = R.string.confirm),
    cancelText: String = stringResource(id = R.string.cancel),
    confirmRole: AdaptiveDialogButtonRole = AdaptiveDialogButtonRole.Primary,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: () -> Unit
) {

    AdaptiveDialog(
        title = title,
        summary = summary,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
    ) {
        DialogActionButtons(
            dismissText = cancelText,
            confirmText = confirmText,
            onDismiss = onDismiss,
            onConfirm = {
                onConfirm()
                    onDismiss()
            },
            confirmRole = confirmRole,
        )
    }
}

@Composable
fun FloatInputDialog(
    show: Boolean,
    title: String,
    label: String,
    summary: String? = null,
    initialValue: Float,
    min: Float,
    max: Float,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (Float) -> Unit
) {
    val inputState = rememberTextFieldState(initialValue.toString())
    LaunchedEffect(show) {
        if (show) {
            inputState.setTextAndPlaceCursorAtEnd(initialValue.toString())
        }
    }

    AdaptiveDialog(
        title = title,
        summary = summary,
        show = show,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
    ) {
        val inputFocusModifier = rememberDialogInputFocusModifier()
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = inputState,
                label = label,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = inputFocusModifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
            )
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    inputState.text.toString().toFloatOrNull()?.let {
                            onConfirm(it.coerceIn(min, max))
                            onDismiss()
                        }
                },
            )
        }
    }
}

internal fun String.isValidDecimalInput(): Boolean {
    if (isEmpty() || this == "-" || this == "." || this == "-.") return true
    var decimalPointCount = 0
    var digitCount = 0
    for ((index, character) in withIndex()) {
        when {
            character == '-' && index == 0 -> Unit
            character == '.' && decimalPointCount++ == 0 -> Unit
            character.isDigit() -> digitCount++
            else -> return false
        }
    }
    return digitCount > 0
}

@Composable
fun PaddingInputDialog(
    show: Boolean,
    title: String,
    initialLeft: Int,
    initialRight: Int,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (Int, Int) -> Unit
) {
    val leftState = rememberTextFieldState(initialLeft.toString())
    val rightState = rememberTextFieldState(initialRight.toString())
    LaunchedEffect(show) {
        if (show) {
            leftState.setTextAndPlaceCursorAtEnd(initialLeft.toString())
            rightState.setTextAndPlaceCursorAtEnd(initialRight.toString())
        }
    }

    AdaptiveDialog(title = title, show = show, onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = leftState,
                label = stringResource(id = R.string.label_left_padding),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = SignedIntegerInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))
            AdaptiveTextField(
                state = rightState,
                label = stringResource(id = R.string.label_right_padding),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = SignedIntegerInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(24.dp))
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val l = leftState.text.toString().toIntOrNull() ?: 0
                        val r = rightState.text.toString().toIntOrNull() ?: 0
                        onConfirm(l.coerceIn(-50, 100), r.coerceIn(-50, 100))
                        onDismiss()
                },
            )
        }
    }
}

