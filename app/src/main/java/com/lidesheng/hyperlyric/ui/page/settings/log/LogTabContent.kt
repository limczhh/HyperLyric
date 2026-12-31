// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalScrollBarApi::class)

package com.lidesheng.hyperlyric.ui.page.settings.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.LogEntry
import com.lidesheng.hyperlyric.ui.component.rememberEntryTransitionContentReady
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LogTabContent(
    logs: List<LogEntry>,
    isInitialLoading: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    topAppBarScrollBehavior: ScrollBehavior,
    lazyListState: LazyListState,
    contentPadding: PaddingValues,
    copiedMsg: String,
    snackbarHostState: SnackbarHostState
) {
    val pullToRefreshState = rememberPullToRefreshState()
    val contentReady = rememberEntryTransitionContentReady()

    if (!contentReady || isInitialLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            InfiniteProgressIndicator()
        }
    } else {
        PullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pullToRefreshState = pullToRefreshState,
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
            refreshTexts = listOf(
                stringResource(R.string.refresh_pull_down),
                stringResource(R.string.refresh_release),
                stringResource(R.string.refreshing),
                stringResource(R.string.refresh_success)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Box {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.pageScrollModifiers(
                        enableScrollEndHaptic = true,
                        showTopAppBar = true,
                        topAppBarScrollBehavior = topAppBarScrollBehavior
                    ),
                    contentPadding = contentPadding
                ) {
                    if (logs.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                val emptyColor = MiuixTheme.colorScheme.onSurfaceSecondary
                                Column(
                                    modifier = Modifier.alpha(0.55f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(
                                            symbol = MiuixIcons.Symbol.NoContent,
                                            defaultSize = 64.dp,
                                        ),
                                        contentDescription = null,
                                        tint = emptyColor,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.no_logs_found),
                                        style = MiuixTheme.textStyles.headline1,
                                        color = emptyColor
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            logs,
                            key = { index, entry ->
                                entry.id.ifEmpty { "log_fallback_${index}_${entry.timestamp}_${entry.level}_${entry.tag}" }
                            }
                        ) { _, entry ->
                            LogItem(
                                entry = entry,
                                copiedMsg = copiedMsg,
                                snackbarHostState = snackbarHostState
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(scrollState = lazyListState),
                    topAppBarScrollBehavior = topAppBarScrollBehavior,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(),
                    trackPadding = contentPadding,
                )
            }
        }
    }
}
