// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.component.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import java.util.Locale
import top.yukonga.miuix.kmp.basic.HsvAlphaSlider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.color.api.toHsv
private fun formatOpacity(value: Float): String =
    String.format(Locale.US, "%.2f", value.coerceIn(0f, 1f))

@Composable
private fun OpacityControlGroup(
    groupTitle: String? = null,
    label: String,
    sliderValue: Float,
    onSliderValueChange: (Float) -> Unit,
    inputState: androidx.compose.foundation.text.input.TextFieldState,
    min: Float,
    max: Float,
    previewColor: Color,
    inputModifier: Modifier = Modifier,
    onSuppressInputSync: (Boolean) -> Unit,
) {
    val hsv = remember(previewColor) { previewColor.copy(alpha = 1f).toHsv() }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (groupTitle != null) {
            SmallTitle(
                text = groupTitle,
                insideMargin = PaddingValues(bottom = 8.dp),
            )
        }
        AdaptiveTextField(
            state = inputState,
            label = label,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            inputTransformation = DecimalInputTransformation,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = inputModifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        )
        HsvAlphaSlider(
            currentHue = hsv.h,
            currentSaturation = hsv.s / 100f,
            currentValue = hsv.v / 100f,
            currentAlpha = sliderValue,
            onAlphaChanged = { newValue ->
                val clamped = newValue.coerceIn(min, max)
                onSliderValueChange(clamped)
                onSuppressInputSync(true)
                inputState.setTextAndPlaceCursorAtEnd(formatOpacity(clamped))
                onSuppressInputSync(false)
            },
        )
    }
}

@Composable

fun DualOpacityInputDialog(
    show: Boolean,
    title: String,
    label: String,
    summary: String? = null,
    firstTabValue: Float,
    secondTabValue: Float,
    min: Float = 0f,
    max: Float = 1f,
    firstTabPreviewColor: Color = Color.Black,
    secondTabPreviewColor: Color = Color.White,
    tabTitles: List<String>? = null,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
    onConfirm: (firstValue: Float, secondValue: Float) -> Unit,
) {
    val clampedFirstInitial = firstTabValue.coerceIn(min, max)
    val clampedSecondInitial = secondTabValue.coerceIn(min, max)
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var firstSliderValue by remember { mutableStateOf(clampedFirstInitial) }
    var secondSliderValue by remember { mutableStateOf(clampedSecondInitial) }
    val inputState = rememberTextFieldState(formatOpacity(clampedFirstInitial))
    var suppressInputSync by remember { mutableStateOf(false) }

    LaunchedEffect(show, firstTabValue, secondTabValue) {
        if (show) {
            val resetFirst = firstTabValue.coerceIn(min, max)
            val resetSecond = secondTabValue.coerceIn(min, max)
            selectedTabIndex = 0
            firstSliderValue = resetFirst
            secondSliderValue = resetSecond
            suppressInputSync = true
            inputState.setTextAndPlaceCursorAtEnd(formatOpacity(resetFirst))
            suppressInputSync = false
        }
    }

    LaunchedEffect(show, inputState) {
        if (!show) return@LaunchedEffect
        snapshotFlow { inputState.text.toString() }.collect { text ->
            if (suppressInputSync) return@collect
            val parsed = text.toFloatOrNull() ?: return@collect
            val clamped = parsed.coerceIn(min, max)
            if (selectedTabIndex == 0) {
                firstSliderValue = clamped
            } else {
                secondSliderValue = clamped
            }
        }
    }

    val isFirstTab = selectedTabIndex == 0
    val currentSliderValue = if (isFirstTab) firstSliderValue else secondSliderValue
    val currentPreviewColor = if (isFirstTab) firstTabPreviewColor else secondTabPreviewColor
    val tabs = tabTitles ?: listOf(
        stringResource(id = R.string.title_custom_text_color_light_bg),
        stringResource(id = R.string.title_custom_text_color_dark_bg),
    )

    AdaptiveDialog(
        title = title,
        summary = summary,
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
                        val currentParsed = inputState.text.toString().toFloatOrNull()
                        if (currentParsed != null) {
                            val clampedCurrent = currentParsed.coerceIn(min, max)
                            if (selectedTabIndex == 0) {
                                firstSliderValue = clampedCurrent
                            } else {
                                secondSliderValue = clampedCurrent
                            }
                        }
                        selectedTabIndex = index
                        val targetValue = if (index == 0) firstSliderValue else secondSliderValue
                        suppressInputSync = true
                        inputState.setTextAndPlaceCursorAtEnd(formatOpacity(targetValue))
                        suppressInputSync = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = TabRowDefaults.tabRowColors(backgroundColor = Color.Transparent),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
            ) {
                OpacityControlGroup(
                    label = label,
                    sliderValue = currentSliderValue,
                    onSliderValueChange = { newValue ->
                        if (selectedTabIndex == 0) {
                            firstSliderValue = newValue
                        } else {
                            secondSliderValue = newValue
                        }
                    },
                    inputState = inputState,
                    min = min,
                    max = max,
                    previewColor = currentPreviewColor,
                    onSuppressInputSync = { suppressInputSync = it },
                )
            }
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val activeParsed = inputState.text.toString().toFloatOrNull()
                        val finalFirst = (if (isFirstTab && activeParsed != null) activeParsed else firstSliderValue)
                            .coerceIn(min, max)
                        val finalSecond = (if (!isFirstTab && activeParsed != null) activeParsed else secondSliderValue)
                            .coerceIn(min, max)
                        onConfirm(finalFirst, finalSecond)
                        onDismiss()
                },
            )
        }
    }
}
