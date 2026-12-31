// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.OpenAiTranslationSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.AmllTtmlSettingsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheEntry
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.enhancement.AiTranslationLanguageSettings
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementConstants
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.getFloatCompat
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.MultiSelectDialog
import com.lidesheng.hyperlyric.ui.component.dialog.MultiSelectDialogOption
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.utils.rememberExternalLinkOpener
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
fun LyricEnhancementPage() {
    val navigator = LocalNavigator.current

    XposedLyricSettingPage(title = stringResource(R.string.title_lyric_enhancement)) {
        item(key = "openai_translation") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                ArrowPreference(
                    title = stringResource(R.string.title_openai_translation),
                    onClick = {
                        navigator.navigate(
                            Route.LyricEnhancementSettings(
                                LyricEnhancementConstants.AI_TRANSLATION_FEATURE_ID
                            )
                        )
                    }
                )
            }
        }
        item(key = "amll_ttml") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                ArrowPreference(
                    title = stringResource(R.string.title_amll_ttml),
                    summary = stringResource(R.string.summary_amll_ttml),
                    onClick = {
                        navigator.navigate(
                            Route.LyricEnhancementSettings(
                                LyricEnhancementConstants.AMLL_TTML_FEATURE_ID
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun LyricEnhancementSettingsPage(featureId: String) {
    when (featureId) {
        LyricEnhancementConstants.AI_TRANSLATION_FEATURE_ID -> OpenAiTranslationSettingsPage()
        LyricEnhancementConstants.AMLL_TTML_FEATURE_ID -> AmllTtmlSettingsPage()
        else -> LyricEnhancementUnavailablePage()
    }
}


@Composable
private fun LyricEnhancementUnavailablePage() {
    XposedLyricSettingPage(title = stringResource(R.string.title_lyric_enhancement)) {
        item(key = "lyric_enhancement_unavailable") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.summary_lyric_enhancement_unavailable),
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
