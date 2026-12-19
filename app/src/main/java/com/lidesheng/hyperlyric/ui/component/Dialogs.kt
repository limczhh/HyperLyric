package com.lidesheng.hyperlyric.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported


internal val LocalGlassDialog = staticCompositionLocalOf { false }

@Composable
internal fun dialogButtonSpacing(): Dp = if (LocalGlassDialog.current) 12.dp else 20.dp

@Composable
private fun dialogContentToButtonSpacing(): Dp = if (LocalGlassDialog.current) 12.dp else 16.dp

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
) {
    if (LocalGlassDialog.current) {
        val glassRole = when (role) {
            AdaptiveDialogButtonRole.Normal -> GlassDialogButtonRole.Normal
            AdaptiveDialogButtonRole.Primary -> GlassDialogButtonRole.Primary
            AdaptiveDialogButtonRole.Destructive -> GlassDialogButtonRole.Destructive
        }
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = glassRole,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        val colors = when (role) {
            AdaptiveDialogButtonRole.Normal -> ButtonDefaults.textButtonColors()
            AdaptiveDialogButtonRole.Primary -> ButtonDefaults.textButtonColorsPrimary()
            AdaptiveDialogButtonRole.Destructive -> ButtonDefaults.textButtonColors(
                textColor = MiuixTheme.colorScheme.error,
                disabledTextColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
            )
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
) {
    if (LocalGlassDialog.current) {
        GlassTextField(
            state = state,
            modifier = modifier,
            label = label,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            lineLimits = lineLimits,
        )
    } else {
        TextField(
            state = state,
            modifier = modifier,
            label = label,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            lineLimits = lineLimits,
        )
    }
}

private object DigitsOnlyInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
    }
}

private object SignedIntegerInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val text = asCharSequence().toString()
        if (text.isNotEmpty() && text != "-" && text.toIntOrNull() == null) {
            revertAllChanges()
        }
    }
}

private object DecimalInputTransformation : InputTransformation {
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.confirm),
                    onClick = {
                        onConfirm(draftSelection)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary
                )
            }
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.confirm),
                    onClick = {
                        inputState.text.toString().toIntOrNull()?.let {
                            onConfirm(it.coerceIn(min, max))
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary
                )
            }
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                AdaptiveDialogButton(
                    text = confirmText,
                    onClick = { onConfirm(inputState.text.toString()); onDismiss() },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary
                )
            }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing())
        ) {
            AdaptiveDialogButton(text = cancelText, onClick = onDismiss, modifier = Modifier.weight(1f))
            AdaptiveDialogButton(
                text = confirmText,
                role = confirmRole,
                modifier = Modifier.weight(1f),
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            )
        }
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = inputFocusModifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.confirm),
                    onClick = {
                        inputState.text.toString().toFloatOrNull()?.let {
                            onConfirm(it.coerceIn(min, max))
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary
                )
            }
        }
    }
}

private fun String.isValidDecimalInput(): Boolean {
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                AdaptiveDialogButton(
                    text = stringResource(id = R.string.confirm),
                    onClick = {
                        val l = leftState.text.toString().toIntOrNull() ?: 0
                        val r = rightState.text.toString().toIntOrNull() ?: 0
                        onConfirm(l.coerceIn(-50, 100), r.coerceIn(-50, 100))
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary
                )
            }
        }
    }
}
