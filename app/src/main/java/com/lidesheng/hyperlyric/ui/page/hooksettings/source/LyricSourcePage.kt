package com.lidesheng.hyperlyric.ui.page.hooksettings.source

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookConfigSaver
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookPrefs
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LyricSourcePage() {
    val navigator = LocalNavigator.current
    val prefs = rememberHookPrefs()
    val saveConfig = rememberHookConfigSaver(prefs)
    var lyricSource by remember {
        mutableStateOf(
            prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            ) ?: RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
        )
    }
    val sourceOptions = listOf(
        stringResource(R.string.lyric_source_lyricon),
        stringResource(R.string.lyric_source_superlyric),
        stringResource(R.string.lyric_source_lyricinfo)
    )
    val sourceIds = listOf("lyricon", "superlyric", "lyricinfo")

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lyriconListState = rememberLazyListState()
    val superLyricListState = rememberLazyListState()
    val promptListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.LyricSource,
        listState = lyriconListState,
        isSettingCollapsed = { id ->
            id == "lyric_source_delay" && lyricSource != "lyricon"
        },
    )
    val selectedSourceIndex = sourceIds.indexOf(lyricSource).coerceAtLeast(0)
    val isContentScrolled by remember(
        lyricSource,
        lyriconListState,
        superLyricListState,
        promptListState,
    ) {
        derivedStateOf {
            when (lyricSource) {
                "lyricon" -> lyriconListState.canScrollBackward
                "superlyric" -> superLyricListState.canScrollBackward
                else -> promptListState.canScrollBackward
            }
        }
    }

    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_lyric_source),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    bottomContent = {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp)
                                .fillMaxWidth()
                        ) {
                            AdaptiveOverlayDropdownPreference(
                                title = stringResource(R.string.title_lyric_source),
                                items = sourceOptions,
                                selectedIndex = selectedSourceIndex,
                                onSelectedIndexChange = { index ->
                                    sourceIds.getOrNull(index)?.let { newSource ->
                                        lyricSource = newSource
                                        saveConfig(
                                            RootConstants.KEY_HOOK_LYRIC_SOURCE,
                                            newSource
                                        )
                                    }
                                }
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        ProvideSearchHighlight(highlight) {
        when (lyricSource) {
            "lyricon" -> LyricProviderSection(
                innerPadding = innerPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                backdrop = backdrop,
                listState = lyriconListState,
                promptContent = { LyricSourcePromptCard(lyricSource) }
            )

            "superlyric" -> SuperLyricAppSection(
                innerPadding = innerPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                backdrop = backdrop,
                listState = superLyricListState,
                promptContent = { LyricSourcePromptCard(lyricSource) }
            )

            else -> LyricSourcePromptContent(
                lyricSource = lyricSource,
                innerPadding = innerPadding,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                backdrop = backdrop,
                listState = promptListState,
            )
        }
        }
    }
}
