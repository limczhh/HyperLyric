// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.animation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.lyric.view.animation.FloatRange
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimPhase
import com.lidesheng.hyperlyric.lyric.view.animation.LyricEasing
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveTextField
import com.lidesheng.hyperlyric.ui.component.dialog.DecimalInputTransformation
import com.lidesheng.hyperlyric.ui.component.dialog.DialogActionButtons
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.dialogContentToButtonSpacing
import com.lidesheng.hyperlyric.ui.component.dialog.rememberDialogInputFocusModifier
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private val EASING_ORDER = listOf(
    LyricEasing.LINEAR,
    LyricEasing.ACCELERATE,
    LyricEasing.DECELERATE,
    LyricEasing.STANDARD,
    LyricEasing.STRONG_DECELERATE,
    LyricEasing.OVERSHOOT
)

private sealed interface EditRequest {
    val title: String
    val summary: String

    class IntValue(
        override val title: String,
        override val summary: String,
        val value: Int,
        val min: Int,
        val max: Int,
        val apply: (Int) -> Unit
    ) : EditRequest

    class FloatValue(
        override val title: String,
        override val summary: String,
        val value: Float,
        val min: Float,
        val max: Float,
        val apply: (Float) -> Unit
    ) : EditRequest

    class PairValue(
        override val title: String,
        override val summary: String,
        val labelFrom: String,
        val labelTo: String,
        val from: Float,
        val to: Float,
        val min: Float,
        val max: Float,
        val apply: (Float, Float) -> Unit
    ) : EditRequest
}

internal fun formatAnimNumber(value: Float): String =
    String.format(Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.').ifEmpty { "0" }

@Composable
private fun easingLabel(easing: LyricEasing): String = stringResource(
    when (easing) {
        LyricEasing.LINEAR -> R.string.option_anim_easing_linear
        LyricEasing.ACCELERATE -> R.string.option_anim_easing_accelerate
        LyricEasing.DECELERATE -> R.string.option_anim_easing_decelerate
        LyricEasing.STANDARD -> R.string.option_anim_easing_standard
        LyricEasing.STRONG_DECELERATE -> R.string.option_anim_easing_strong_decelerate
        LyricEasing.OVERSHOOT -> R.string.option_anim_easing_overshoot
    }
)

@Composable
private fun AnimValueText(value: String) {
    Text(
        text = value,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions
    )
}

/** 单个阶段（退出/进入）的全部可调参数。 */
@Composable
internal fun AnimPhaseEditor(
    phase: LyricAnimPhase,
    onPhaseChange: (LyricAnimPhase) -> Unit
) {
    var request by remember { mutableStateOf<EditRequest?>(null) }
    val limits = LyricAnimPhase.Limits
    val durationSummary = stringResource(R.string.desc_anim_duration)
    val delaySummary = stringResource(R.string.desc_anim_delay)
    val tensionSummary = stringResource(R.string.desc_anim_tension)
    val pivotSummary = stringResource(R.string.desc_anim_pivot)
    val fromLabel = stringResource(R.string.label_anim_from)
    val toLabel = stringResource(R.string.label_anim_to)

    @Composable
    fun range(r: FloatRange) = stringResource(
        R.string.format_anim_range,
        formatAnimNumber(r.from),
        formatAnimNumber(r.to)
    )

    @Composable
    fun rangeRow(
        title: String,
        summary: String,
        value: FloatRange,
        min: Float,
        max: Float,
        update: (FloatRange) -> LyricAnimPhase
    ) {
        ArrowPreference(
            title = title,
            endActions = { AnimValueText(range(value)) },
            onClick = {
                request = EditRequest.PairValue(
                    title = title,
                    summary = summary,
                    labelFrom = fromLabel,
                    labelTo = toLabel,
                    from = value.from,
                    to = value.to,
                    min = min,
                    max = max,
                    apply = { f, t -> onPhaseChange(update(FloatRange(f, t)).clamped()) }
                )
            }
        )
    }

    Column {
        val durationTitle = stringResource(R.string.label_anim_duration)
        ArrowPreference(
            title = durationTitle,
            endActions = { AnimValueText("${phase.durationMs} ms") },
            onClick = {
                request = EditRequest.IntValue(
                    title = durationTitle,
                    summary = durationSummary,
                    value = phase.durationMs,
                    min = limits.DURATION_MIN,
                    max = limits.DURATION_MAX,
                    apply = { onPhaseChange(phase.copy(durationMs = it).clamped()) }
                )
            }
        )
        val delayTitle = stringResource(R.string.label_anim_delay)
        ArrowPreference(
            title = delayTitle,
            endActions = { AnimValueText("${phase.delayMs} ms") },
            onClick = {
                request = EditRequest.IntValue(
                    title = delayTitle,
                    summary = delaySummary,
                    value = phase.delayMs,
                    min = limits.DELAY_MIN,
                    max = limits.DELAY_MAX,
                    apply = { onPhaseChange(phase.copy(delayMs = it).clamped()) }
                )
            }
        )
        AdaptiveOverlayDropdownPreference(
            title = stringResource(R.string.title_anim_easing),
            items = EASING_ORDER.map { easingLabel(it) },
            selectedIndex = EASING_ORDER.indexOf(phase.easing).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                EASING_ORDER.getOrNull(index)?.let { onPhaseChange(phase.copy(easing = it)) }
            }
        )
        if (phase.easing == LyricEasing.OVERSHOOT) {
            val tensionTitle = stringResource(R.string.label_anim_tension)
            ArrowPreference(
                title = tensionTitle,
                endActions = { AnimValueText(formatAnimNumber(phase.tension)) },
                onClick = {
                    request = EditRequest.FloatValue(
                        title = tensionTitle,
                        summary = tensionSummary,
                        value = phase.tension,
                        min = limits.TENSION_MIN,
                        max = limits.TENSION_MAX,
                        apply = { onPhaseChange(phase.copy(tension = it).clamped()) }
                    )
                }
            )
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        rangeRow(
            stringResource(R.string.label_anim_alpha), stringResource(R.string.desc_anim_alpha), phase.alpha,
            limits.ALPHA_MIN, limits.ALPHA_MAX
        ) { phase.copy(alpha = it) }
        rangeRow(
            stringResource(R.string.label_anim_translation_x), stringResource(R.string.desc_anim_translation_x), phase.translationX,
            limits.TRANSLATION_MIN, limits.TRANSLATION_MAX
        ) { phase.copy(translationX = it) }
        rangeRow(
            stringResource(R.string.label_anim_translation_y), stringResource(R.string.desc_anim_translation_y), phase.translationY,
            limits.TRANSLATION_MIN, limits.TRANSLATION_MAX
        ) { phase.copy(translationY = it) }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        rangeRow(
            stringResource(R.string.label_anim_scale_x), stringResource(R.string.desc_anim_scale_x), phase.scaleX,
            limits.SCALE_MIN, limits.SCALE_MAX
        ) { phase.copy(scaleX = it) }
        rangeRow(
            stringResource(R.string.label_anim_scale_y), stringResource(R.string.desc_anim_scale_y), phase.scaleY,
            limits.SCALE_MIN, limits.SCALE_MAX
        ) { phase.copy(scaleY = it) }
        rangeRow(
            stringResource(R.string.label_anim_rotation), stringResource(R.string.desc_anim_rotation), phase.rotation,
            limits.ROTATION_MIN, limits.ROTATION_MAX
        ) { phase.copy(rotation = it) }
        rangeRow(
            stringResource(R.string.label_anim_rotation_x), stringResource(R.string.desc_anim_rotation_x), phase.rotationX,
            limits.ROTATION_MIN, limits.ROTATION_MAX
        ) { phase.copy(rotationX = it) }
        rangeRow(
            stringResource(R.string.label_anim_rotation_y), stringResource(R.string.desc_anim_rotation_y), phase.rotationY,
            limits.ROTATION_MIN, limits.ROTATION_MAX
        ) { phase.copy(rotationY = it) }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        val pivotTitle = stringResource(R.string.label_anim_pivot)
        val pivotXLabel = stringResource(R.string.label_anim_pivot_x)
        val pivotYLabel = stringResource(R.string.label_anim_pivot_y)
        ArrowPreference(
            title = pivotTitle,
            endActions = {
                AnimValueText(
                    stringResource(
                        R.string.format_anim_pivot,
                        formatAnimNumber(phase.pivotX),
                        formatAnimNumber(phase.pivotY)
                    )
                )
            },
            onClick = {
                request = EditRequest.PairValue(
                    title = pivotTitle,
                    summary = pivotSummary,
                    labelFrom = pivotXLabel,
                    labelTo = pivotYLabel,
                    from = phase.pivotX,
                    to = phase.pivotY,
                    min = limits.PIVOT_MIN,
                    max = limits.PIVOT_MAX,
                    apply = { x, y -> onPhaseChange(phase.copy(pivotX = x, pivotY = y).clamped()) }
                )
            }
        )
    }

    val current = request
    val intRequest = current as? EditRequest.IntValue
    val floatRequest = current as? EditRequest.FloatValue
    val pairRequest = current as? EditRequest.PairValue

    NumberInputDialog(
        show = intRequest != null,
        title = current?.title.orEmpty(),
        label = "${intRequest?.min} - ${intRequest?.max} ms",
        summary = current?.summary,
        initialValue = intRequest?.value ?: 0,
        min = intRequest?.min ?: 0,
        max = intRequest?.max ?: 0,
        onDismiss = { request = null },
        onConfirm = { intRequest?.apply?.invoke(it) }
    )
    FloatInputDialog(
        show = floatRequest != null,
        title = current?.title.orEmpty(),
        label = "${formatAnimNumber(floatRequest?.min ?: 0f)} - ${formatAnimNumber(floatRequest?.max ?: 0f)}",
        summary = current?.summary,
        initialValue = floatRequest?.value ?: 0f,
        min = floatRequest?.min ?: 0f,
        max = floatRequest?.max ?: 0f,
        onDismiss = { request = null },
        onConfirm = { floatRequest?.apply?.invoke(it) }
    )
    FloatPairInputDialog(
        show = pairRequest != null,
        title = current?.title.orEmpty(),
        description = current?.summary.orEmpty(),
        labelFirst = pairRequest?.labelFrom.orEmpty(),
        labelSecond = pairRequest?.labelTo.orEmpty(),
        initialFirst = pairRequest?.from ?: 0f,
        initialSecond = pairRequest?.to ?: 0f,
        min = pairRequest?.min ?: 0f,
        max = pairRequest?.max ?: 0f,
        onDismiss = { request = null },
        onConfirm = { a, b -> pairRequest?.apply?.invoke(a, b) }
    )
}

@Composable
private fun FloatPairInputDialog(
    show: Boolean,
    title: String,
    description: String,
    labelFirst: String,
    labelSecond: String,
    initialFirst: Float,
    initialSecond: Float,
    min: Float,
    max: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float, Float) -> Unit
) {
    val firstState = rememberTextFieldState(formatAnimNumber(initialFirst))
    val secondState = rememberTextFieldState(formatAnimNumber(initialSecond))
    LaunchedEffect(show) {
        if (show) {
            firstState.setTextAndPlaceCursorAtEnd(formatAnimNumber(initialFirst))
            secondState.setTextAndPlaceCursorAtEnd(formatAnimNumber(initialSecond))
        }
    }
    AdaptiveDialog(
        title = title,
        summary = description,
        show = show,
        onDismissRequest = onDismiss
    ) {
        val focusModifier = rememberDialogInputFocusModifier()
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = firstState,
                label = "$labelFirst (${formatAnimNumber(min)} - ${formatAnimNumber(max)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = focusModifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            AdaptiveTextField(
                state = secondState,
                label = "$labelSecond (${formatAnimNumber(min)} - ${formatAnimNumber(max)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing())
            )
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val a = firstState.text.toString().toFloatOrNull()
                    val b = secondState.text.toString().toFloatOrNull()
                    if (a != null && b != null) {
                        onConfirm(a.coerceIn(min, max), b.coerceIn(min, max))
                        onDismiss()
                    }
                }
            )
        }
    }
}
