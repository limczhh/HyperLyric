// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.common.RootConstants
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

fun LazyListScope.lyricDisplaySections(
    textSize: Int,
    onTextSizeClick: () -> Unit,
    textSizeRatio: Float,
    onTextSizeRatioClick: () -> Unit,
    multiLineScale: Float,
    onMultiLineScaleClick: () -> Unit,
    fadingEdge: Int,
    onFadingEdgeClick: () -> Unit,
    textColorStyle: Int,
    onTextColorStyleChange: (Int) -> Unit,
    adaptiveBackgroundTone: Boolean = RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE,
    onAdaptiveBackgroundToneChange: (Boolean) -> Unit = {},
    customFontPath: String,
    onFontPathClick: () -> Unit,
    fontWeight: Int,
    onFontWeightClick: () -> Unit,
    fontItalic: Boolean,
    onFontItalicChange: (Boolean) -> Unit,
    narrowLatinFont: Boolean,
    onNarrowLatinFontChange: (Boolean) -> Unit,
    primaryTextOpacityDarkBg: Float,
    primaryTextOpacityLightBg: Float,
    onPrimaryTextOpacityClick: () -> Unit,
    secondaryTextOpacityDarkBg: Float,
    secondaryTextOpacityLightBg: Float,
    onSecondaryTextOpacityClick: () -> Unit,
    primaryTextColorDarkBg: Int,
    primaryTextColorLightBg: Int,
    onPrimaryTextColorClick: () -> Unit,
    secondaryTextColorDarkBg: Int,
    secondaryTextColorLightBg: Int,
    onSecondaryTextColorClick: () -> Unit,
    primaryTextColorStyle: Int,
    onPrimaryTextColorStyleChange: (Int) -> Unit,
    secondaryTextColorStyle: Int,
    onSecondaryTextColorStyleChange: (Int) -> Unit,
    statusBarLyrics: Boolean = false,
    geekMode: Boolean = false,
) {
    item(key = "basic_style_title") {
        SmallTitle(text = stringResource(id = R.string.title_basic_style))
    }
    item(key = "basic_style_content") {
        val textColorOptions = listOf(
            stringResource(id = R.string.option_text_color_default),
            stringResource(id = R.string.option_text_color_cover_color),
            stringResource(id = R.string.option_text_color_cover_gradient),
        )
        val selectedTextColorIndex = when (textColorStyle) {
            RootConstants.TEXT_COLOR_STYLE_COVER_COLOR -> 1
            RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT -> 2
            else -> 0
        }
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_multi_line_scale"),
                    title = stringResource(id = R.string.title_multi_line_scale),
                    endActions = {
                        Text(
                            String.format("%.2f", multiLineScale),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onMultiLineScaleClick
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_fading_edge"),
                    title = stringResource(id = R.string.title_fading_edge),
                    endActions = {
                        Text(
                            "$fadingEdge",
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onFadingEdgeClick
                )
                AnimatedVisibility(visible = !geekMode) {
                    AdaptiveOverlayDropdownPreference(
                        modifier = Modifier.searchHighlightTarget("ld_text_color"),
                        title = stringResource(id = R.string.title_text_color),
                        items = textColorOptions,
                        selectedIndex = selectedTextColorIndex,
                        onSelectedIndexChange = { index ->
                            val style = when (index) {
                                1 -> RootConstants.TEXT_COLOR_STYLE_COVER_COLOR
                                2 -> RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT
                                else -> RootConstants.TEXT_COLOR_STYLE_DEFAULT
                            }
                            onTextColorStyleChange(style)
                        }
                    )
                }
                AnimatedVisibility(visible = !statusBarLyrics && geekMode) {
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("ld_adaptive_bg"),
                        title = stringResource(id = R.string.title_adaptive_background_tone),
                        checked = adaptiveBackgroundTone,
                        onCheckedChange = onAdaptiveBackgroundToneChange
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_custom_font"),
                    title = stringResource(id = R.string.title_custom_font),
                    endActions = {
                        Text(
                            text = CustomFontStore.displayNameOf(customFontPath)
                                .ifEmpty { stringResource(id = R.string.summary_default_font) },
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    },
                    onClick = onFontPathClick
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("ld_narrow_latin"),
                    title = stringResource(id = R.string.title_narrow_latin_font),
                    checked = narrowLatinFont,
                    onCheckedChange = onNarrowLatinFontChange
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_font_weight"),
                    title = stringResource(id = R.string.title_font_weight),
                    endActions = {
                        Text(
                            fontWeight.toString(),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onFontWeightClick
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("ld_italic"),
                    title = stringResource(id = R.string.title_italic),
                    checked = fontItalic,
                    onCheckedChange = onFontItalicChange
                )
            }
        }
    }

    item(key = "primary_text_style_title") {
        SmallTitle(text = stringResource(id = R.string.title_primary_text_style))
    }
    item(key = "primary_text_style_content") {
        val lineTextColorOptions = listOf(
            stringResource(id = R.string.option_text_color_default),
            stringResource(id = R.string.option_text_color_cover_color),
            stringResource(id = R.string.option_text_color_cover_gradient),
            stringResource(id = R.string.option_text_color_custom),
        )
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_primary_size"),
                    title = stringResource(id = R.string.title_size),
                    endActions = {
                        Text(
                            "$textSize",
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onTextSizeClick
                )
                AnimatedVisibility(visible = geekMode) {
                    Column {
                        ArrowPreference(
                            modifier = Modifier.searchHighlightTarget("ld_primary_opacity"),
                            title = stringResource(id = R.string.title_text_opacity),
                            endActions = {
                                Text(
                                    String.format(
                                        Locale.US,
                                        "%.2f / %.2f",
                                        primaryTextOpacityLightBg,
                                        primaryTextOpacityDarkBg,
                                    ),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            },
                            onClick = onPrimaryTextOpacityClick
                        )
                        AdaptiveOverlayDropdownPreference(
                            modifier = Modifier.searchHighlightTarget("ld_primary_color"),
                            title = stringResource(id = R.string.title_text_color_short),
                            items = lineTextColorOptions,
                            selectedIndex = primaryTextColorStyle.coerceIn(
                                RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT,
                                RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM,
                            ),
                            onSelectedIndexChange = onPrimaryTextColorStyleChange,
                        )
                        AnimatedVisibility(
                            visible = primaryTextColorStyle == RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
                        ) {
                            ArrowPreference(
                                modifier = Modifier.searchHighlightTarget("ld_primary_custom_color"),
                                title = stringResource(id = R.string.title_custom_text_color),
                                endActions = {
                                    DualColorValueIndicator(
                                        darkBgColor = primaryTextColorDarkBg,
                                        darkBgOpacity = primaryTextOpacityDarkBg,
                                        lightBgColor = primaryTextColorLightBg,
                                        lightBgOpacity = primaryTextOpacityLightBg,
                                    )
                                },
                                onClick = onPrimaryTextColorClick
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "secondary_text_style_title") {
        SmallTitle(text = stringResource(id = R.string.title_secondary_text_style))
    }
    item(key = "secondary_text_style_content") {
        val lineTextColorOptions = listOf(
            stringResource(id = R.string.option_text_color_default),
            stringResource(id = R.string.option_text_color_cover_color),
            stringResource(id = R.string.option_text_color_cover_gradient),
            stringResource(id = R.string.option_text_color_custom),
        )
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("ld_secondary_size_ratio"),
                    title = stringResource(id = R.string.title_text_size_ratio),
                    endActions = {
                        Text(
                            String.format("%.2f", textSizeRatio),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = onTextSizeRatioClick
                )
                AnimatedVisibility(visible = geekMode) {
                    Column {
                        ArrowPreference(
                            modifier = Modifier.searchHighlightTarget("ld_secondary_opacity"),
                            title = stringResource(id = R.string.title_text_opacity),
                            endActions = {
                                Text(
                                    String.format(
                                        Locale.US,
                                        "%.2f / %.2f",
                                        secondaryTextOpacityLightBg,
                                        secondaryTextOpacityDarkBg,
                                    ),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            },
                            onClick = onSecondaryTextOpacityClick
                        )
                        AdaptiveOverlayDropdownPreference(
                            modifier = Modifier.searchHighlightTarget("ld_secondary_color"),
                            title = stringResource(id = R.string.title_text_color_short),
                            items = lineTextColorOptions,
                            selectedIndex = secondaryTextColorStyle.coerceIn(
                                RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT,
                                RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM,
                            ),
                            onSelectedIndexChange = onSecondaryTextColorStyleChange,
                        )
                        AnimatedVisibility(
                            visible = secondaryTextColorStyle == RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
                        ) {
                            ArrowPreference(
                                modifier = Modifier.searchHighlightTarget("ld_secondary_custom_color"),
                                title = stringResource(id = R.string.title_custom_text_color),
                                endActions = {
                                    DualColorValueIndicator(
                                        darkBgColor = secondaryTextColorDarkBg,
                                        darkBgOpacity = secondaryTextOpacityDarkBg,
                                        lightBgColor = secondaryTextColorLightBg,
                                        lightBgOpacity = secondaryTextOpacityLightBg,
                                    )
                                },
                                onClick = onSecondaryTextColorClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DualColorValueIndicator(
    darkBgColor: Int,
    darkBgOpacity: Float,
    lightBgColor: Int,
    lightBgOpacity: Float,
) {
    val darkDot = if (darkBgColor != 0) Color(darkBgColor) else Color.White
    val lightDot = if (lightBgColor != 0) Color(lightBgColor) else Color.Black
    val darkAlpha = darkBgOpacity.coerceIn(0f, 1f)
    val lightAlpha = lightBgOpacity.coerceIn(0f, 1f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorPreviewDot(
            color = lightDot.copy(alpha = lightAlpha),
        )
        ColorPreviewDot(
            color = darkDot.copy(alpha = darkAlpha),
        )
    }
}

@Composable
private fun ColorPreviewDot(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = 0.5.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = CircleShape,
            )
    )
}
