package com.lidesheng.hyperlyric.ui.page.special

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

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

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.SpecialFeatures,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "dyn_notif_page" -> 0
                "special_remove_focus_whitelist" -> 1
                "app_disable_lyricon_central" -> 2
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
    }
}
