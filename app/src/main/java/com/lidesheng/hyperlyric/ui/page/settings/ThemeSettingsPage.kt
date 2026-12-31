// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.settings

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.utils.AppIconManager
import com.lidesheng.hyperlyric.utils.AppUtils
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.LocalUiStyle
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
internal fun ThemeSettingsPage() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val prefs = remember {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }

    var themeMode by remember {
        mutableIntStateOf(
            prefs.getInt(UIConstants.KEY_THEME_MODE, UIConstants.DEFAULT_THEME_MODE)
        )
    }

    fun updateThemeMode(followSystem: Boolean, dark: Boolean, monet: Boolean) {
        val nextMode = when {
            followSystem && monet -> 3
            followSystem -> 0
            dark && monet -> 5
            dark -> 2
            monet -> 4
            else -> 1
        }
        themeMode = nextMode
        prefs.edit { putInt(UIConstants.KEY_THEME_MODE, nextMode) }
    }

    val followSystem = themeMode == 0 || themeMode == 3
    val isDark = if (followSystem) isSystemInDarkTheme() else (themeMode == 2 || themeMode == 5)
    val monetEnabled = themeMode >= 3
    var monetColorIndex by remember {
        mutableIntStateOf(
            prefs.getInt(UIConstants.KEY_MONET_COLOR, UIConstants.DEFAULT_MONET_COLOR)
        )
    }
    val lightPreviewColors = previewMonetColors(monetEnabled, monetColorIndex, dark = false)
    val darkPreviewColors = previewMonetColors(monetEnabled, monetColorIndex, dark = true)

    var appLanguage by remember {
        mutableIntStateOf(
            prefs.getInt(UIConstants.KEY_APP_LANGUAGE, UIConstants.DEFAULT_APP_LANGUAGE)
        )
    }
    val languageOptions = listOf(
        stringResource(R.string.language_system),
        stringResource(R.string.language_simplified_chinese),
        stringResource(R.string.language_english),
        stringResource(R.string.language_arabic)
    )

    val uiStyle = LocalUiStyle.current
    val uiStyleOptions = listOf(
        stringResource(R.string.ui_style_follow_system),
        stringResource(R.string.ui_style_os3),
        stringResource(R.string.ui_style_os4),
    )

    var floatingNavBarEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(UIConstants.KEY_FLOATING_NAV_BAR, UIConstants.DEFAULT_FLOATING_NAV_BAR)
        )
    }
    var enableBlur by remember {
        mutableStateOf(
            prefs.getBoolean(UIConstants.KEY_ENABLE_BLUR, UIConstants.DEFAULT_ENABLE_BLUR)
        )
    }
    var predictiveBackGestureEnabled by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_PREDICTIVE_BACK_GESTURE,
                UIConstants.DEFAULT_PREDICTIVE_BACK_GESTURE
            )
        )
    }
    var appIcon by remember { mutableIntStateOf(AppIconManager.selectedIcon(context)) }
    var appIconMonet by remember { mutableStateOf(AppIconManager.isMonetEnabled(context)) }
    var showAppIconSheet by remember { mutableStateOf(false) }
    var hideHomePoetryCard by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_HIDE_HOME_POETRY_CARD,
                UIConstants.DEFAULT_HIDE_HOME_POETRY_CARD
            )
        )
    }

    val lazyListState = rememberLazyListState()
    val isGlassStyle = LocalGlassStyle.current
    val highlight = rememberSearchHighlightController(
        route = Route.ThemeSettings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "theme_follow_system", "theme_monet_enable", "theme_monet" -> 1
                "theme_app_icon", "theme_language", "theme_ui_style",
                "theme_floating_nav", "theme_blur" -> 2
                "theme_predictive_back", "theme_hide_poetry" -> 3
                else -> null
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "theme_monet" -> !monetEnabled
                "theme_floating_nav" -> isGlassStyle
                else -> false
            }
        },
    )

    XposedLyricSettingPage(
        title = stringResource(R.string.title_theme_settings),
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        item(key = "theme_preview_cards") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ThemeModePreview(
                    title = stringResource(R.string.theme_light),
                    dark = false,
                    wide = false,
                    colors = lightPreviewColors,
                    selected = !isDark,
                    modifier = Modifier.weight(1f),
                    onClick = { updateThemeMode(followSystem = false, dark = false, monet = monetEnabled) }
                )
                ThemeModePreview(
                    title = stringResource(R.string.theme_dark),
                    dark = true,
                    wide = false,
                    colors = darkPreviewColors,
                    selected = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = { updateThemeMode(followSystem = false, dark = true, monet = monetEnabled) }
                )
            }
        }

        item(key = "theme_color_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("theme_follow_system"),
                    title = stringResource(R.string.title_theme_follow_system),
                    checked = followSystem,
                    onCheckedChange = { checked ->
                        updateThemeMode(
                            followSystem = checked,
                            dark = isDark,
                            monet = monetEnabled
                        )
                    }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("theme_monet_enable"),
                    title = stringResource(R.string.title_theme_enable_monet),
                    checked = monetEnabled,
                    onCheckedChange = { checked ->
                        updateThemeMode(
                            followSystem = followSystem,
                            dark = isDark,
                            monet = checked
                        )
                    }
                )
                AnimatedVisibility(visible = monetEnabled) {
                    val monetOptions = listOf(
                        stringResource(R.string.monet_default),
                        stringResource(R.string.monet_blue),
                        stringResource(R.string.monet_green),
                        stringResource(R.string.monet_red),
                        stringResource(R.string.monet_yellow),
                        stringResource(R.string.monet_orange),
                        stringResource(R.string.monet_purple),
                        stringResource(R.string.monet_pink)
                    )
                    AdaptiveOverlayDropdownPreference(
                        modifier = Modifier.searchHighlightTarget("theme_monet"),
                        title = stringResource(R.string.title_monet),
                        items = monetOptions,
                        selectedIndex = monetColorIndex,
                        onSelectedIndexChange = {
                            monetColorIndex = it
                            prefs.edit { putInt(UIConstants.KEY_MONET_COLOR, it) }
                        }
                    )
                }
            }
        }

        item(key = "theme_display_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("theme_app_icon"),
                    title = stringResource(R.string.title_app_icon),
                    onClick = { showAppIconSheet = true }
                )
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("theme_language"),
                    title = stringResource(R.string.title_app_language),
                    items = languageOptions,
                    selectedIndex = appLanguage,
                    onSelectedIndexChange = {
                        if (appLanguage == it) return@AdaptiveOverlayDropdownPreference
                        appLanguage = it
                        prefs.edit { putInt(UIConstants.KEY_APP_LANGUAGE, it) }
                    }
                )
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("theme_ui_style"),
                    title = stringResource(R.string.title_ui_style),
                    items = uiStyleOptions,
                    selectedIndex = uiStyle,
                    onSelectedIndexChange = {
                        prefs.edit { putInt(UIConstants.KEY_UI_STYLE, it) }
                    }
                )
                if (!LocalGlassStyle.current) {
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("theme_floating_nav"),
                        title = stringResource(R.string.title_floating_nav),
                        checked = floatingNavBarEnabled,
                        onCheckedChange = {
                            floatingNavBarEnabled = it
                            prefs.edit { putBoolean(UIConstants.KEY_FLOATING_NAV_BAR, it) }
                        }
                    )
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("theme_blur"),
                    title = stringResource(R.string.title_enable_blur),
                    checked = enableBlur,
                    onCheckedChange = {
                        enableBlur = it
                        prefs.edit { putBoolean(UIConstants.KEY_ENABLE_BLUR, it) }
                    }
                )
            }
        }

        item(key = "theme_behavior_card") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("theme_predictive_back"),
                    title = stringResource(R.string.title_predictive_back),
                    checked = predictiveBackGestureEnabled,
                    onCheckedChange = {
                        predictiveBackGestureEnabled = it
                        prefs.edit {
                            putBoolean(UIConstants.KEY_PREDICTIVE_BACK_GESTURE, it)
                        }
                        AppUtils.applyPredictiveBackGesture(context, it)
                        activity?.recreate()
                    }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("theme_hide_poetry"),
                    title = stringResource(R.string.title_hide_home_poetry_card),
                    checked = hideHomePoetryCard,
                    onCheckedChange = {
                        hideHomePoetryCard = it
                        prefs.edit { putBoolean(UIConstants.KEY_HIDE_HOME_POETRY_CARD, it) }
                    }
                )
            }
        }
    }

    AdaptiveBottomSheet(
        show = showAppIconSheet,
        title = stringResource(R.string.title_app_icon),
        onDismissRequest = { showAppIconSheet = false },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = adaptiveBottomSheetCardColors(),
            ) {
                SwitchPreference(
                    title = stringResource(R.string.title_app_icon_monet),
                    checked = appIconMonet,
                    onCheckedChange = { enabled ->
                        appIconMonet = enabled
                        AppIconManager.setMonetEnabled(context, enabled)
                    }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppIconPreview(
                    modifier = Modifier.weight(1f),
                    label = "v1",
                    selected = appIcon == AppIconManager.ICON_CLASSIC,
                    background = colorResource(R.color.app_icon_red),
                    foreground = R.drawable.ic_launcher_foreground_plain,
                    tintWhite = true,
                    onClick = {
                        appIcon = AppIconManager.ICON_CLASSIC
                        AppIconManager.selectIcon(context, appIcon)
                    }
                )
                AppIconPreview(
                    modifier = Modifier.weight(1f),
                    label = "v2",
                    selected = appIcon == AppIconManager.ICON_V2,
                    background = Color.White,
                    foreground = R.drawable.ic_launcher_v2_foreground_plain,
                    tintWhite = false,
                    onClick = {
                        appIcon = AppIconManager.ICON_V2
                        AppIconManager.selectIcon(context, appIcon)
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun previewMonetColors(monetEnabled: Boolean, monetColorIndex: Int, dark: Boolean): Colors? {
    if (!monetEnabled) return null
    val keyColor = when (monetColorIndex) {
        1 -> Color(0xFF3482FF)
        2 -> Color(0xFF36D167)
        3 -> Color(0xFFFF3B30)
        4 -> Color(0xFFFFCC00)
        5 -> Color(0xFFFF9500)
        6 -> Color(0xFFAF52DE)
        7 -> Color(0xFFFF2D55)
        else -> null
    }
    val controller = remember(dark, keyColor) {
        ThemeController(
            colorSchemeMode = if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
            keyColor = keyColor,
            paletteStyle = ThemePaletteStyle.Cmf,
            colorSpec = ThemeColorSpec.Spec2025
        )
    }
    return controller.currentColors()
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    colors: Colors?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MiuixTheme.colorScheme.primary
    Card(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(bottom = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
    ) {
        ThemeModeIllustration(
            dark = dark,
            wide = wide,
            colors = colors,
            modifier = Modifier
                .fillMaxWidth()
                .border(3.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(26.dp))
                .padding(6.dp),
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    wide: Boolean,
    colors: Colors?,
    modifier: Modifier = Modifier,
) {
    val gradient = remember { Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))) }
    val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
    val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)
    Canvas(
        modifier = modifier
            .aspectRatio(if (wide) 2f else 1f)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        if (colors == null) drawRect(brush = gradient) else drawRect(color = colors.background)

        val illustrationWidth = size.width * if (wide) 0.7f else 1f
        val start = (size.width - illustrationWidth) / 2f
        val unitX = illustrationWidth / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        repeat(2) { panel ->
            val top = 148f + 208f * panel
            val containerColor = if (panel == 0) colors?.secondaryContainerVariant else colors?.surfaceContainer
            val contentColor = if (panel == 0) colors?.onSecondaryContainerVariant else colors?.onSurfaceContainer
            drawRoundRect(
                color = containerColor ?: panelColor,
                topLeft = Offset(start + 48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit),
            )
            repeat(2) { line ->
                drawRoundRect(
                    color = contentColor ?: lineColor,
                    topLeft = Offset(start + 112f * unitX, (top + 52f + 48f * line) * unitY),
                    size = Size((if (line == 0) 460f else 312f) * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit),
                )
            }
        }
    }
}

@Composable
private fun AppIconPreview(
    modifier: Modifier = Modifier,
    label: String,
    selected: Boolean,
    background: Color,
    foreground: Int,
    tintWhite: Boolean,
    onClick: () -> Unit,
) {
    val accent = MiuixTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.aspectRatio(1f).selectable(
            selected = selected,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) {
        Box(
            modifier = Modifier
                .weight(1f).aspectRatio(1f)
                .squircleBorder(2.dp, if (selected) accent else Color.Transparent, 21.dp)
                .padding(4.dp)
                .squircleClip(17.dp)
                .background(background),
        ) {
            Image(
                painter = painterResource(foreground),
                contentDescription = label,
                colorFilter = if (tintWhite) ColorFilter.tint(Color.White) else null,
                modifier = Modifier.fillMaxSize().scale(1.5f),
            )
        }
        Text(
            text = label,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = if (selected) accent else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
