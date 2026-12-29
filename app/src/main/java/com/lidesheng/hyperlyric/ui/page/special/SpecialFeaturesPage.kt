package com.lidesheng.hyperlyric.ui.page.special

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.dialogButtonSpacing
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SpecialFeaturesPage() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val msgXposedNotActive = stringResource(R.string.toast_xposed_module_not_active)
    val prefs = remember {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }
    var removeFocusWhitelist by remember {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST,
                RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST,
            ),
        )
    }
    var disableBuiltinCentral by remember {
        mutableStateOf(
            PrefsBridge.getBoolean(
                RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
                RootConstants.DEFAULT_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
            ),
        )
    }
    var geekMode by remember {
        mutableStateOf(
            prefs.getBoolean(
                UIConstants.KEY_GEEK_MODE,
                UIConstants.DEFAULT_GEEK_MODE,
            ),
        )
    }
    var showDisableGeekModeDialog by remember { mutableStateOf(false) }
    var showGeekModeInfoSheet by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.SpecialFeatures,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "dyn_notif_page" -> 0
                "special_remove_focus_whitelist" -> 1
                "app_disable_lyricon_central" -> 2
                "app_geek_mode" -> 3
                else -> null
            }
        },
    )

    val toggleRemoveFocusWhitelist: (Boolean) -> Unit = remember {
        { checked ->
            if (checked) {
                if (RootApplication.xposedService != null) {
                    removeFocusWhitelist = true
                    prefs.edit { putBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, true) }
                    PrefsBridge.putBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, true)
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = msgXposedNotActive,
                            duration = SnackbarDuration.Custom(2000L),
                        )
                    }
                }
            } else {
                removeFocusWhitelist = false
                prefs.edit { putBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, false) }
                PrefsBridge.putBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, false)
            }
        }
    }

    XposedLyricSettingPage(
        title = stringResource(R.string.title_special_features),
        snackbarHostState = snackbarHostState,
        lazyListState = lazyListState,
        highlightController = highlight,
    ) {
        item(key = "dynamic_island_lyrics") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
            ) {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("dyn_notif_page"),
                    title = stringResource(R.string.title_dynamic_island_lyrics),
                    summary = stringResource(R.string.summary_dynamic_island_lyrics),
                    onClick = { navigator.navigate(Route.DynamicIslandNotification) },
                )
            }
        }
        item(key = "remove_focus_whitelist") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("special_remove_focus_whitelist"),
                    title = stringResource(R.string.title_remove_focus_whitelist),
                    summary = stringResource(R.string.summary_remove_focus_whitelist),
                    checked = removeFocusWhitelist,
                    onCheckedChange = toggleRemoveFocusWhitelist,
                )
            }
        }
        item(key = "disable_builtin_lyricon_central") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_disable_lyricon_central"),
                    title = stringResource(R.string.disable_builtin_lyricon_central_title),
                    checked = disableBuiltinCentral,
                    onCheckedChange = {
                        disableBuiltinCentral = it
                        PrefsBridge.putBoolean(
                            RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
                            it,
                        )
                    },
                )
            }
        }
        item(key = "geek_mode") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
            ) {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("app_geek_mode"),
                    title = stringResource(R.string.title_geek_mode),
                    endActions = {
                        // Match Miuix Switch track height (28.dp) without press shadow or stretching the row.
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { showGeekModeInfoSheet = true },
                                ),
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(
                                    symbol = MiuixIcons.Symbol.Help,
                                    defaultSize = 28.dp,
                                ),
                                contentDescription = stringResource(R.string.title_geek_mode),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    },
                    checked = geekMode,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            geekMode = true
                            prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, true) }
                            PrefsBridge.putBoolean(
                                RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                true,
                            )
                        } else if (GeekModePolicy.hasNonDefaultSettings(PrefsBridge.getPrefs())) {
                            showDisableGeekModeDialog = true
                        } else {
                            geekMode = false
                            prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                            PrefsBridge.putBoolean(
                                RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                                true,
                            )
                        }
                    },
                )
            }
        }
    }

    AdaptiveDialog(
        title = stringResource(R.string.dialog_disable_geek_mode_title),
        summary = stringResource(R.string.dialog_disable_geek_mode_summary),
        show = showDisableGeekModeDialog,
        onDismissRequest = { showDisableGeekModeDialog = false },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AdaptiveDialogButton(
                text = stringResource(R.string.action_keep_active),
                onClick = {
                    showDisableGeekModeDialog = false
                    PrefsBridge.putBoolean(
                        RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                        true,
                    )
                    geekMode = false
                    prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                },
                modifier = Modifier.fillMaxWidth(),
                role = AdaptiveDialogButtonRole.Primary,
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_keep_inactive),
                onClick = {
                    showDisableGeekModeDialog = false
                    PrefsBridge.putBoolean(
                        RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                        false,
                    )
                    geekMode = false
                    prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_reset),
                onClick = {
                    showDisableGeekModeDialog = false
                    GeekModePolicy.resetSettings(PrefsBridge.getPrefs())
                    PrefsBridge.putBoolean(
                        RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE,
                        true,
                    )
                    geekMode = false
                    prefs.edit { putBoolean(UIConstants.KEY_GEEK_MODE, false) }
                },
                modifier = Modifier.fillMaxWidth(),
                contentColor = MiuixTheme.colorScheme.error,
            )
        }
    }

    AdaptiveBottomSheet(
        show = showGeekModeInfoSheet,
        title = stringResource(R.string.title_geek_mode),
        onDismissRequest = { showGeekModeInfoSheet = false },
    ) { innerPadding ->
        val rawLines = stringResource(R.string.summary_geek_mode_contents)
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val introLines = rawLines.filter { !it.contains("：") && !it.contains(":") }
        val itemPairs = rawLines.mapNotNull { line ->
            val parts = line.split("：", ":", limit = 2)
            if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            introLines.forEach { intro ->
                Text(
                    text = intro,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                )
            }
            if (itemPairs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = adaptiveBottomSheetCardColors(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemPairs.forEach { (title, summary) ->
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Medium,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        ),
                                    ) {
                                        append(title)
                                    }
                                    append("  ")
                                    withStyle(
                                        SpanStyle(
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        ),
                                    ) {
                                        append(summary)
                                    }
                                },
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                lineHeight = 20.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
