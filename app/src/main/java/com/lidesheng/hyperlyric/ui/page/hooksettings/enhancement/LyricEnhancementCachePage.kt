// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheDetailLabels
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheEntry
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementConstants
import com.lidesheng.hyperlyric.root.app.LyricEnhancementCacheCommandSender
import com.lidesheng.hyperlyric.root.app.LyricEnhancementCacheOperationOutcome
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Error
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object AiTranslationCacheEntriesVersion {
    var version by mutableIntStateOf(0)
}

internal object AmllTtmlCacheEntriesVersion {
    var version by mutableIntStateOf(0)
}

private sealed interface CachePageState {
    data object Loading : CachePageState
    data object Empty : CachePageState
    data class Failure(val message: String) : CachePageState
    data class Entries(
        val entries: List<LyricEnhancementCacheEntry>,
        val hasMore: Boolean = false,
        val loadingMore: Boolean = false,
    ) : CachePageState
}

@Composable
internal fun AiTranslationCachePage() {
    val navigator = LocalNavigator.current
    val unknownValue = stringResource(R.string.lyric_enhancement_cache_unknown_value)
    val languageLabel = stringResource(R.string.label_ai_translation_cache_language)
    val modelLabel = stringResource(R.string.label_ai_translation_cache_model)

    LyricEnhancementCachePageContent(
        title = stringResource(R.string.title_ai_translation_cache),
        featureId = LyricEnhancementConstants.AI_TRANSLATION_FEATURE_ID,
        entriesVersion = AiTranslationCacheEntriesVersion.version,
        onCleared = { AiTranslationCacheEntriesVersion.version++ },
        onNavigateDetail = { entry ->
            val details = entry.details.associate { it.label to it.value }
            navigator.navigate(
                Route.AiTranslationCacheDetail(
                    entryId = entry.id,
                    title = entry.title,
                    sizeBytes = entry.sizeBytes,
                    updatedAtEpochMs = entry.updatedAtEpochMs,
                    details = listOf(
                        Route.CacheDetailLine(
                            languageLabel,
                            details[LyricEnhancementCacheDetailLabels.AI_TRANSLATION_LANGUAGE]
                                ?.takeIf(String::isNotBlank)
                                ?: unknownValue
                        ),
                        Route.CacheDetailLine(
                            modelLabel,
                            details[LyricEnhancementCacheDetailLabels.AI_TRANSLATION_MODEL]
                                ?.takeIf(String::isNotBlank)
                                ?: unknownValue
                        )
                    )
                )
            )
        }
    )
}

@Composable
internal fun AmllTtmlCachePage() {
    val navigator = LocalNavigator.current

    LyricEnhancementCachePageContent(
        title = stringResource(R.string.title_amll_ttml_cache),
        featureId = LyricEnhancementConstants.AMLL_TTML_FEATURE_ID,
        entriesVersion = AmllTtmlCacheEntriesVersion.version,
        onCleared = { AmllTtmlCacheEntriesVersion.version++ },
        onNavigateDetail = { entry ->
            navigator.navigate(
                Route.AmllTtmlCacheDetail(
                    entryId = entry.id,
                    title = entry.title,
                    artist = entry.artist,
                    sizeBytes = entry.sizeBytes,
                    updatedAtEpochMs = entry.updatedAtEpochMs,
                    details = entry.details.map {
                        Route.CacheDetailLine(it.label, it.value)
                    }
                )
            )
        }
    )
}

@Composable
private fun LyricEnhancementCachePageContent(
    title: String,
    featureId: String,
    entriesVersion: Int,
    onCleared: () -> Unit,
    onNavigateDetail: (LyricEnhancementCacheEntry) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val sender = remember(context) { LyricEnhancementCacheCommandSender(context) }

    val loadingText = stringResource(R.string.lyric_enhancement_cache_loading)
    val emptyText = stringResource(R.string.lyric_enhancement_cache_empty)
    val unavailableStatusText = stringResource(R.string.lyric_enhancement_cache_unavailable)
    val unavailableText = stringResource(R.string.toast_lyric_enhancement_cache_unavailable)
    val failedText = stringResource(R.string.toast_lyric_enhancement_cache_failed)
    val deleteAllText = stringResource(R.string.title_lyric_enhancement_cache_clear_all)
    val deleteSuccessText = stringResource(R.string.toast_lyric_enhancement_cache_entry_cleared)
    val deleteAllSuccessText = stringResource(
        R.string.toast_lyric_enhancement_cache_all_cleared
    )

    var state by remember { mutableStateOf<CachePageState>(CachePageState.Loading) }
    var busy by remember { mutableStateOf(false) }
    var initialLoadCompleted by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var seenEntriesVersion by remember { mutableStateOf(entriesVersion) }

    fun loadEntries(refresh: Boolean = false) {
        if (busy) return
        busy = true
        if (refresh) {
            isRefreshing = true
        } else {
            state = CachePageState.Loading
        }
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    sender.listEntries(featureId, offset = 0)
                }
                state = when (outcome) {
                    is LyricEnhancementCacheOperationOutcome.Completed -> {
                        if (outcome.response.success) {
                            outcome.response.entries.takeIf { it.isNotEmpty() }
                                ?.let {
                                    CachePageState.Entries(
                                        entries = it,
                                        hasMore = outcome.response.hasMore == true,
                                    )
                                }
                                ?: CachePageState.Empty
                        } else {
                            CachePageState.Failure(unavailableStatusText)
                        }
                    }

                    is LyricEnhancementCacheOperationOutcome.Unavailable ->
                        CachePageState.Failure(unavailableStatusText)

                    is LyricEnhancementCacheOperationOutcome.Failed ->
                        CachePageState.Failure(failedText)
                }
                initialLoadCompleted = true
            } finally {
                busy = false
                isRefreshing = false
            }
        }
    }

    fun loadMoreEntries() {
        val current = state as? CachePageState.Entries ?: return
        if (busy || !current.hasMore || current.loadingMore) return
        busy = true
        state = current.copy(loadingMore = true)
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    sender.listEntries(featureId, offset = current.entries.size)
                }
                state = when (outcome) {
                    is LyricEnhancementCacheOperationOutcome.Completed -> {
                        if (outcome.response.success) {
                            val existingIds = current.entries.asSequence().map { it.id }.toHashSet()
                            val appended = outcome.response.entries.filter { it.id !in existingIds }
                            current.copy(
                                entries = current.entries + appended,
                                hasMore = outcome.response.hasMore == true && appended.isNotEmpty(),
                                loadingMore = false,
                            )
                        } else {
                            current.copy(loadingMore = false)
                        }
                    }

                    else -> current.copy(loadingMore = false)
                }
            } finally {
                busy = false
            }
        }
    }

    fun clearAll() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    sender.clearAll(featureId)
                }
                when (outcome) {
                    is LyricEnhancementCacheOperationOutcome.Completed -> {
                        if (outcome.response.success) {
                            state = CachePageState.Empty
                            onCleared()
                            snackbarHostState.showSnackbar(
                                deleteAllSuccessText,
                                duration = SnackbarDuration.Custom(2500L)
                            )
                        } else {
                            snackbarHostState.showSnackbar(
                                unavailableText,
                                duration = SnackbarDuration.Custom(2500L)
                            )
                        }
                    }

                    is LyricEnhancementCacheOperationOutcome.Unavailable ->
                        snackbarHostState.showSnackbar(
                            unavailableText,
                            duration = SnackbarDuration.Custom(2500L)
                        )

                    is LyricEnhancementCacheOperationOutcome.Failed ->
                        snackbarHostState.showSnackbar(
                            failedText,
                            duration = SnackbarDuration.Custom(2500L)
                        )
                }
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(entriesVersion) {
        val deletedSinceLastLoad = entriesVersion != seenEntriesVersion
        seenEntriesVersion = entriesVersion
        loadEntries(refresh = deletedSinceLastLoad)
        if (deletedSinceLastLoad) {
            snackbarHostState.showSnackbar(
                deleteSuccessText,
                duration = SnackbarDuration.Custom(2500L)
            )
        }
    }

    val blurActive = rememberBlurBackdrop() != null
    val searchSafeInsets = WindowInsets.systemBars
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
    val searchTopInsets = searchSafeInsets.only(WindowInsetsSides.Top)
    val searchHorizontalInsets = searchSafeInsets.only(WindowInsetsSides.Horizontal)
    val searchListState = rememberLazyListState()
    val searchBarSpace = GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2

    Box(modifier = Modifier.fillMaxSize()) {
        XposedLyricSettingPage(
            title = title,
            snackbarHostState = snackbarHostState,
            isInitialLoading = !initialLoadCompleted && state is CachePageState.Loading,
            isRefreshing = isRefreshing,
            onRefresh = { loadEntries(refresh = true) },
            topBarActions = {
                AdaptiveIconButton(
                    onClick = { searchExpanded = true }
                ) {
                    AdaptiveTopBarIcon(
                        symbol = MiuixIcons.Symbol.Search,
                        contentDescription = stringResource(R.string.search)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AdaptiveIconButton(
                    onClick = { showClearAllDialog = true }
                ) {
                    AdaptiveTopBarIcon(
                        symbol = MiuixIcons.Symbol.Delete,
                        contentDescription = stringResource(R.string.delete)
                    )
                }
            }
        ) {
            when (val current = state) {
                CachePageState.Loading -> cacheStatusItem("loading", loadingText, true)
                CachePageState.Empty -> cacheCenteredStateItem("empty", MiuixIcons.Symbol.NoContent, emptyText)
                is CachePageState.Failure -> cacheCenteredStateItem("failure", MiuixIcons.Symbol.Error, current.message)

                is CachePageState.Entries -> {
                    items(current.entries, key = { it.id }) { entry ->
                        CacheEntryCard(entry, busy) {
                            onNavigateDetail(entry)
                        }
                    }
                    if (current.hasMore) {
                        item(key = "load_more") {
                            Card(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp)
                                    .fillMaxWidth()
                            ) {
                                BasicComponent(
                                    title = if (current.loadingMore) loadingText else "加载更多",
                                    startAction = if (current.loadingMore) {
                                        { InfiniteProgressIndicator() }
                                    } else {
                                        null
                                    },
                                    enabled = !busy && !current.loadingMore,
                                    onClick = ::loadMoreEntries,
                                )
                            }
                        }
                    }
                }
            }
        }

        GlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 4.dp,
            label = stringResource(R.string.search),
            scrollOffset = {
                when {
                    searchListState.layoutInfo.totalItemsCount == 0 -> 0f
                    searchListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> searchListState.firstVisibleItemScrollOffset.toFloat()
                }
            },
            topInsets = searchTopInsets,
            blurEnabled = blurActive,
            horizontalInsetsModifier = Modifier.windowInsetsPadding(searchHorizontalInsets),
        ) { query ->
            val allEntries = (state as? CachePageState.Entries)?.entries.orEmpty()
            val filtered = remember(query, allEntries) {
                if (query.isBlank()) {
                    emptyList()
                } else {
                    allEntries.filter { entry ->
                        entry.title.contains(query, ignoreCase = true) ||
                            (entry.artist?.contains(query, ignoreCase = true) == true)
                    }
                }
            }
            LazyColumn(
                state = searchListState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(searchHorizontalInsets),
                contentPadding = PaddingValues(
                    top = searchTopInsets.asPaddingValues().calculateTopPadding() + searchBarSpace,
                    bottom = 16.dp,
                ),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    CacheEntryCard(entry, busy) {
                        onNavigateDetail(entry)
                    }
                }
            }
        }
    }

    SimpleDialog(
        show = showClearAllDialog,
        title = deleteAllText,
        summary = stringResource(R.string.dialog_lyric_enhancement_cache_clear_all_summary),
        confirmRole = AdaptiveDialogButtonRole.Destructive,
        onDismiss = { showClearAllDialog = false },
        onConfirm = ::clearAll
    )
}

@Composable
private fun LazyItemScope.CacheEntryCard(
    entry: LyricEnhancementCacheEntry,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        ArrowPreference(
            title = entry.title,
            summary = entry.artist ?: stringResource(R.string.lyric_enhancement_cache_unknown_artist),
            enabled = !busy,
            holdDownState = false,
            onClick = onClick
        )
    }
}

@Composable
internal fun LyricEnhancementCacheSummaryContent(
    featureId: String,
    refreshTrigger: Int
) {
    val context = LocalContext.current
    val sender = remember(context) { LyricEnhancementCacheCommandSender(context) }
    var totalCount by remember(featureId) { mutableStateOf<Int?>(null) }
    var totalSizeBytes by remember(featureId) { mutableStateOf<Long?>(null) }
    var isLoading by remember(featureId) { mutableStateOf(true) }

    LaunchedEffect(featureId, refreshTrigger) {
        isLoading = true
        val outcome = withContext(Dispatchers.IO) {
            sender.listEntries(featureId, offset = 0, limit = 1)
        }
        when (outcome) {
            is LyricEnhancementCacheOperationOutcome.Completed -> {
                if (outcome.response.success) {
                    totalCount = outcome.response.totalCount ?: outcome.response.entries.size
                    totalSizeBytes = outcome.response.totalSizeBytes
                        ?: outcome.response.entries.sumOf { (it.sizeBytes ?: 0L).coerceAtLeast(0L) }
                } else {
                    totalCount = null
                    totalSizeBytes = null
                }
            }

            else -> {
                totalCount = null
                totalSizeBytes = null
            }
        }
        isLoading = false
    }

    val countText = when {
        isLoading && totalCount == null -> "..."
        totalCount == null -> "--"
        else -> stringResource(R.string.unit_lyric_enhancement_cache_songs, totalCount!!)
    }
    val sizeText = when {
        isLoading && totalSizeBytes == null -> "..."
        totalSizeBytes == null -> "--"
        else -> Formatter.formatShortFileSize(context, totalSizeBytes!!)
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        BasicComponent(
            modifier = Modifier.weight(1f),
            title = countText,
            summary = stringResource(R.string.label_lyric_enhancement_cache_count),
            insideMargin = PaddingValues(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 16.dp),
        )
        BasicComponent(
            modifier = Modifier.weight(1f),
            title = sizeText,
            summary = stringResource(R.string.label_lyric_enhancement_cache_size),
            insideMargin = PaddingValues(start = 8.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

private fun LazyListScope.cacheCenteredStateItem(
    key: String,
    symbol: VariableSymbol,
    text: String,
) {
    item(key = key) {
        Box(
            modifier = Modifier.fillParentMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val contentColor = MiuixTheme.colorScheme.onSurfaceSecondary
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .alpha(0.55f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        symbol = symbol,
                        defaultSize = 64.dp,
                    ),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = text,
                    style = MiuixTheme.textStyles.headline1,
                    color = contentColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun LazyListScope.cacheStatusItem(
    key: String,
    text: String,
    loading: Boolean = false,
) {
    item(key = key) {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            BasicComponent(
                title = text,
                startAction = if (loading) {
                    { InfiniteProgressIndicator() }
                } else {
                    null
                }
            )
        }
    }
}
