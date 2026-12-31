// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.color.LyricColorSettings
import com.lidesheng.hyperlyric.common.getFloatCompat
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.DualColorPaletteDialog
import com.lidesheng.hyperlyric.ui.component.dialog.DualOpacityInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LyricDisplayPage(statusBarLyrics: Boolean = false) {
    val context = LocalContext.current
    val prefs = rememberHookPrefs(statusBarLyrics)
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    val colorSettings = remember(prefs) { LyricColorSettings.read(prefs) }
    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = if (statusBarLyrics) Route.StatusBarLyricDisplay else Route.LyricDisplay,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "ld_multi_line_scale", "ld_fading_edge", "ld_text_color",
                "ld_adaptive_bg", "ld_custom_font", "ld_narrow_latin",
                "ld_font_weight", "ld_italic" -> 1
                "ld_primary_size", "ld_primary_opacity", "ld_primary_color",
                "ld_primary_custom_color" -> 3
                "ld_secondary_size_ratio", "ld_secondary_opacity", "ld_secondary_color",
                "ld_secondary_custom_color" -> 5
                else -> null
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "ld_adaptive_bg" -> statusBarLyrics
                "ld_primary_custom_color" -> !geekMode || !colorSettings.primary.usesCustomColor
                "ld_secondary_custom_color" -> !geekMode || !colorSettings.secondary.usesCustomColor
                else -> false
            }
        },
    )
    LyricDisplaySettings(statusBarLyrics) { sections ->
        XposedLyricSettingPage(
            title = stringResource(id = R.string.title_text),
            lazyListState = lazyListState,
            highlightController = highlight,
            content = sections,
        )
    }
}

@Composable
internal fun LyricDisplaySettings(
    statusBarLyrics: Boolean,
    content: @Composable (LazyListScope.() -> Unit) -> Unit,
) {
    val prefs = rememberHookPrefs(statusBarLyrics)
    val saveConfig = rememberHookConfigSaver(prefs)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    val colorSettings = remember(prefs) { LyricColorSettings.read(prefs) }

    var textSize by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_TEXT_SIZE,
                RootConstants.DEFAULT_HOOK_TEXT_SIZE
            )
        )
    }
    var textSizeRatio by remember {
        mutableFloatStateOf(
            getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_TEXT_SIZE_RATIO,
                RootConstants.DEFAULT_HOOK_TEXT_SIZE_RATIO
            )
        )
    }
    var multiLineScale by remember {
        mutableFloatStateOf(
            getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_MULTI_LINE_SCALE,
                RootConstants.DEFAULT_HOOK_MULTI_LINE_SCALE
            )
        )
    }
    var fadingEdge by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_FADING_EDGE_LENGTH,
                RootConstants.DEFAULT_HOOK_FADING_EDGE_LENGTH
            )
        )
    }
    var textColorStyle by remember {
        mutableIntStateOf(colorSettings.globalStyle)
    }
    var adaptiveBackgroundTone by remember {
        mutableStateOf(colorSettings.adaptiveBackgroundTone)
    }
    var customFontPath by remember {
        mutableStateOf(
            prefs.getString(
                RootConstants.KEY_HOOK_CUSTOM_FONT_PATH,
                null
            ) ?: ""
        )
    }
    var fontWeight by remember {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_FONT_WEIGHT,
                RootConstants.DEFAULT_HOOK_FONT_WEIGHT
            )
        )
    }
    var fontItalic by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_FONT_ITALIC,
                RootConstants.DEFAULT_HOOK_FONT_ITALIC
            )
        )
    }
    var narrowLatinFont by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_NARROW_LATIN_FONT,
                RootConstants.DEFAULT_HOOK_NARROW_LATIN_FONT
            )
        )
    }
    var primaryTextOpacityDarkBg by remember {
        mutableFloatStateOf(colorSettings.primary.darkBgOpacity)
    }
    var primaryTextOpacityLightBg by remember {
        mutableFloatStateOf(colorSettings.primary.lightBgOpacity)
    }
    var secondaryTextOpacityDarkBg by remember {
        mutableFloatStateOf(colorSettings.secondary.darkBgOpacity)
    }
    var secondaryTextOpacityLightBg by remember {
        mutableFloatStateOf(colorSettings.secondary.lightBgOpacity)
    }
    var primaryTextColorDarkBg by remember {
        mutableIntStateOf(colorSettings.primary.darkBgColor)
    }
    var primaryTextColorLightBg by remember {
        mutableIntStateOf(colorSettings.primary.lightBgColor)
    }
    var secondaryTextColorDarkBg by remember {
        mutableIntStateOf(colorSettings.secondary.darkBgColor)
    }
    var secondaryTextColorLightBg by remember {
        mutableIntStateOf(colorSettings.secondary.lightBgColor)
    }
    var primaryTextColorStyle by remember {
        mutableIntStateOf(colorSettings.primary.style)
    }
    var secondaryTextColorStyle by remember {
        mutableIntStateOf(colorSettings.secondary.style)
    }
    var showTextSizeDialog by remember { mutableStateOf(false) }
    var showTextSizeRatioDialog by remember { mutableStateOf(false) }
    var showMultiLineScaleDialog by remember { mutableStateOf(false) }
    var showFadingEdgeDialog by remember { mutableStateOf(false) }
    var showFontActionDialog by remember { mutableStateOf(false) }
    var showFontWeightDialog by remember { mutableStateOf(false) }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val token = withContext(Dispatchers.IO) {
                CustomFontStore.importFontFromUri(context, uri)
            }
            if (token != null) {
                customFontPath = token
                saveConfig(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH, token)
                withContext(Dispatchers.IO) {
                    CustomFontStore.cleanupUnreferencedFonts(context.applicationContext)
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_custom_font_imported, CustomFontStore.displayNameOf(token)),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_custom_font_import_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    var showPrimaryTextOpacityDialog by remember { mutableStateOf(false) }
    var showSecondaryTextOpacityDialog by remember { mutableStateOf(false) }
    var showPrimaryTextColorDialog by remember { mutableStateOf(false) }
    var showSecondaryTextColorDialog by remember { mutableStateOf(false) }

    NumberInputDialog(
        show = showTextSizeDialog,
        title = stringResource(id = R.string.title_size),
        label = stringResource(id = R.string.label_size_range),
        initialValue = textSize,
        min = 8,
        max = 16,
        onDismiss = { showTextSizeDialog = false },
        onConfirm = { value ->
            textSize = value
            saveConfig(RootConstants.KEY_HOOK_TEXT_SIZE, value)
        }
    )
    FloatInputDialog(
        show = showTextSizeRatioDialog,
        title = stringResource(id = R.string.title_text_size_ratio),
        label = stringResource(id = R.string.label_text_size_ratio_range),
        initialValue = textSizeRatio,
        min = 0.10f,
        max = 1.00f,
        onDismiss = { showTextSizeRatioDialog = false },
        onConfirm = { value ->
            textSizeRatio = value
            saveConfig(RootConstants.KEY_HOOK_TEXT_SIZE_RATIO, textSizeRatio)
        }
    )
    FloatInputDialog(
        show = showMultiLineScaleDialog,
        title = stringResource(id = R.string.title_multi_line_scale),
        label = stringResource(id = R.string.label_multi_line_scale_range),
        initialValue = multiLineScale,
        min = RootConstants.MIN_HOOK_MULTI_LINE_SCALE,
        max = RootConstants.MAX_HOOK_MULTI_LINE_SCALE,
        onDismiss = { showMultiLineScaleDialog = false },
        onConfirm = { value ->
            multiLineScale = value
            saveConfig(RootConstants.KEY_HOOK_MULTI_LINE_SCALE, multiLineScale)
        }
    )
    NumberInputDialog(
        show = showFadingEdgeDialog,
        title = stringResource(id = R.string.title_fading_edge),
        label = stringResource(id = R.string.label_fading_edge_range),
        initialValue = fadingEdge,
        min = 0,
        max = 100,
        onDismiss = { showFadingEdgeDialog = false },
        onConfirm = { value ->
            fadingEdge = value
            saveConfig(RootConstants.KEY_HOOK_FADING_EDGE_LENGTH, value)
        }
    )
    AdaptiveDialog(
        show = showFontActionDialog,
        title = stringResource(id = R.string.title_custom_font),
        summary = stringResource(id = R.string.dialog_custom_font_action_summary),
        onDismissRequest = { showFontActionDialog = false },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(id = R.string.action_replace_custom_font),
                onClick = {
                    showFontActionDialog = false
                    fontPickerLauncher.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_clear_custom_font),
                onClick = {
                    showFontActionDialog = false
                    customFontPath = ""
                    saveConfig(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH, "")
                    scope.launch(Dispatchers.IO) {
                        CustomFontStore.cleanupUnreferencedFonts(context.applicationContext)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    NumberInputDialog(
        show = showFontWeightDialog,
        title = stringResource(id = R.string.title_font_weight),
        label = stringResource(id = R.string.label_font_weight_range),
        initialValue = fontWeight,
        min = 100,
        max = 900,
        onDismiss = { showFontWeightDialog = false },
        onConfirm = { value ->
            fontWeight = value
            saveConfig(RootConstants.KEY_HOOK_FONT_WEIGHT, value)
        }
    )
    DualOpacityInputDialog(
        show = showPrimaryTextOpacityDialog,
        title = stringResource(id = R.string.title_primary_text_opacity),
        label = stringResource(id = R.string.label_text_opacity_range),
        firstTabValue = primaryTextOpacityLightBg,
        secondTabValue = primaryTextOpacityDarkBg,
        min = RootConstants.MIN_HOOK_TEXT_OPACITY,
        max = RootConstants.MAX_HOOK_TEXT_OPACITY,
        firstTabPreviewColor = if (primaryTextColorLightBg != 0) Color(primaryTextColorLightBg) else Color.Black,
        secondTabPreviewColor = if (primaryTextColorDarkBg != 0) Color(primaryTextColorDarkBg) else Color.White,
        onDismiss = { showPrimaryTextOpacityDialog = false },
        onConfirm = { lightBg, darkBg ->
            primaryTextOpacityDarkBg = darkBg
            primaryTextOpacityLightBg = lightBg
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG, darkBg)
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG, lightBg)
        }
    )
    DualOpacityInputDialog(
        show = showSecondaryTextOpacityDialog,
        title = stringResource(id = R.string.title_secondary_text_opacity),
        label = stringResource(id = R.string.label_text_opacity_range),
        firstTabValue = secondaryTextOpacityLightBg,
        secondTabValue = secondaryTextOpacityDarkBg,
        min = RootConstants.MIN_HOOK_TEXT_OPACITY,
        max = RootConstants.MAX_HOOK_TEXT_OPACITY,
        firstTabPreviewColor = if (secondaryTextColorLightBg != 0) Color(secondaryTextColorLightBg) else Color.Black,
        secondTabPreviewColor = if (secondaryTextColorDarkBg != 0) Color(secondaryTextColorDarkBg) else Color.White,
        onDismiss = { showSecondaryTextOpacityDialog = false },
        onConfirm = { lightBg, darkBg ->
            secondaryTextOpacityDarkBg = darkBg
            secondaryTextOpacityLightBg = lightBg
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG, darkBg)
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG, lightBg)
        }
    )
    DualColorPaletteDialog(
        show = showPrimaryTextColorDialog,
        title = stringResource(id = R.string.title_primary_text_color),
        initialDarkBgColor = primaryTextColorDarkBg,
        initialDarkBgOpacity = primaryTextOpacityDarkBg,
        initialLightBgColor = primaryTextColorLightBg,
        initialLightBgOpacity = primaryTextOpacityLightBg,
        defaultDarkBgPreviewColor = Color.White,
        defaultLightBgPreviewColor = Color.Black,
        onDismiss = { showPrimaryTextColorDialog = false },
        onConfirm = { darkColor, darkOpacity, lightColor, lightOpacity ->
            primaryTextColorDarkBg = darkColor
            primaryTextOpacityDarkBg = darkOpacity
            primaryTextColorLightBg = lightColor
            primaryTextOpacityLightBg = lightOpacity
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_DARK_BG, darkColor)
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG, darkOpacity)
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_LIGHT_BG, lightColor)
            saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_LIGHT_BG, lightOpacity)
        }
    )
    DualColorPaletteDialog(
        show = showSecondaryTextColorDialog,
        title = stringResource(id = R.string.title_secondary_text_color),
        initialDarkBgColor = secondaryTextColorDarkBg,
        initialDarkBgOpacity = secondaryTextOpacityDarkBg,
        initialLightBgColor = secondaryTextColorLightBg,
        initialLightBgOpacity = secondaryTextOpacityLightBg,
        defaultDarkBgPreviewColor = Color.White,
        defaultLightBgPreviewColor = Color.Black,
        onDismiss = { showSecondaryTextColorDialog = false },
        onConfirm = { darkColor, darkOpacity, lightColor, lightOpacity ->
            secondaryTextColorDarkBg = darkColor
            secondaryTextOpacityDarkBg = darkOpacity
            secondaryTextColorLightBg = lightColor
            secondaryTextOpacityLightBg = lightOpacity
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_DARK_BG, darkColor)
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_DARK_BG, darkOpacity)
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_LIGHT_BG, lightColor)
            saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY_LIGHT_BG, lightOpacity)
        }
    )

    content {
        lyricDisplaySections(
            textSize = textSize,
            onTextSizeClick = { showTextSizeDialog = true },
            textSizeRatio = textSizeRatio,
            onTextSizeRatioClick = { showTextSizeRatioDialog = true },
            multiLineScale = multiLineScale,
            onMultiLineScaleClick = { showMultiLineScaleDialog = true },
            fadingEdge = fadingEdge,
            onFadingEdgeClick = { showFadingEdgeDialog = true },
            textColorStyle = textColorStyle,
            onTextColorStyleChange = {
                textColorStyle = it
                saveConfig(RootConstants.KEY_HOOK_TEXT_COLOR_STYLE, it)
            },
            adaptiveBackgroundTone = adaptiveBackgroundTone,
            onAdaptiveBackgroundToneChange = {
                adaptiveBackgroundTone = it
                saveConfig(RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE, it)
            },
            customFontPath = customFontPath,
            onFontPathClick = {
                if (customFontPath.isNotBlank()) {
                    showFontActionDialog = true
                } else {
                    fontPickerLauncher.launch(arrayOf("*/*"))
                }
            },
            fontWeight = fontWeight,
            onFontWeightClick = { showFontWeightDialog = true },
            fontItalic = fontItalic,
            onFontItalicChange = {
                fontItalic = it
                saveConfig(RootConstants.KEY_HOOK_FONT_ITALIC, it)
            },
            narrowLatinFont = narrowLatinFont,
            onNarrowLatinFontChange = {
                narrowLatinFont = it
                saveConfig(RootConstants.KEY_HOOK_NARROW_LATIN_FONT, it)
            },
            primaryTextOpacityDarkBg = primaryTextOpacityDarkBg,
            primaryTextOpacityLightBg = primaryTextOpacityLightBg,
            onPrimaryTextOpacityClick = { showPrimaryTextOpacityDialog = true },
            secondaryTextOpacityDarkBg = secondaryTextOpacityDarkBg,
            secondaryTextOpacityLightBg = secondaryTextOpacityLightBg,
            onSecondaryTextOpacityClick = { showSecondaryTextOpacityDialog = true },
            primaryTextColorDarkBg = primaryTextColorDarkBg,
            primaryTextColorLightBg = primaryTextColorLightBg,
            onPrimaryTextColorClick = { showPrimaryTextColorDialog = true },
            secondaryTextColorDarkBg = secondaryTextColorDarkBg,
            secondaryTextColorLightBg = secondaryTextColorLightBg,
            onSecondaryTextColorClick = { showSecondaryTextColorDialog = true },
            primaryTextColorStyle = primaryTextColorStyle,
            onPrimaryTextColorStyleChange = {
                primaryTextColorStyle = it
                saveConfig(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE, it)
            },
            secondaryTextColorStyle = secondaryTextColorStyle,
            onSecondaryTextColorStyleChange = {
                secondaryTextColorStyle = it
                saveConfig(RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR_STYLE, it)
            },
            statusBarLyrics = statusBarLyrics,
            geekMode = geekMode,
        )
    }
}
