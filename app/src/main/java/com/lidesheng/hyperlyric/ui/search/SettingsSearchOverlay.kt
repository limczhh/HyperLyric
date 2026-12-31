// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.search

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.ui.component.AppSearchOverlay
import com.lidesheng.hyperlyric.ui.component.AppSearchOverlayDefaults
import com.lidesheng.hyperlyric.ui.component.SearchEmptyState
import com.lidesheng.hyperlyric.ui.component.buildSearchHighlightedText
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconLyricColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconLyricSourceColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconMediaCardColor
import com.lidesheng.hyperlyric.ui.component.HomeEntryIconSettingsColor
import com.lidesheng.hyperlyric.ui.component.RoundedIconBadge
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Font
import top.yukonga.miuix.kmp.icon.symbol.InfoFill
import top.yukonga.miuix.kmp.icon.symbol.MoreCircleFill
import top.yukonga.miuix.kmp.icon.symbol.MusicNote
import top.yukonga.miuix.kmp.icon.symbol.NotificationsStatusBar
import top.yukonga.miuix.kmp.icon.symbol.Rocket
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSearchOverlay(
    expanded: Boolean,
    query: String,
    openFresh: Boolean,
    onFreshOpenConsumed: () -> Unit,
    onQueryChange: (String) -> Unit,
    geekModeEnabled: Boolean,
    history: List<String>,
    onRecordHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onResultClick: (ResolvedSearchSetting, String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val searchLabel = stringResource(R.string.search_settings_hint)
    val clearLabel = stringResource(R.string.clear_search_history)
    val historyLabel = stringResource(R.string.search_history)
    val noResultsLabel = stringResource(R.string.search_no_results)

    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }
    val isGlassStyle = LocalGlassStyle.current
    val listState = rememberLazyListState()
    val resolvedItems = rememberResolvedSearchItems()
    val trimmedQuery = query.trim()
    val resultGroups = remember(resolvedItems, trimmedQuery, geekModeEnabled, expanded, isGlassStyle) {
        SettingsSearchIndex.search(
            allItems = resolvedItems,
            query = trimmedQuery,
            geekModeEnabled = geekModeEnabled,
            prefs = prefs,
            isGlassStyle = isGlassStyle,
        )
    }

    AppSearchOverlay(
        expanded = expanded,
        query = query,
        onQueryChange = onQueryChange,
        onDismissRequest = onDismissRequest,
        label = searchLabel,
        scrollOffset = {
            when {
                trimmedQuery.isEmpty() || resultGroups.isEmpty() -> 0f
                listState.layoutInfo.totalItemsCount == 0 -> 0f
                listState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                else -> listState.firstVisibleItemScrollOffset.toFloat()
            }
        },
        openFresh = openFresh,
        onFreshOpenConsumed = onFreshOpenConsumed,
        onSearch = onRecordHistory,
        modifier = modifier,
    ) { activeQuery ->
        val colors = MiuixTheme.colorScheme
        LaunchedEffect(activeQuery) {
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.scrollToItem(0)
            }
            onOverscrollOffsetChanged(0f)
        }
        if (activeQuery.isEmpty()) {
            onOverscrollOffsetChanged(0f)
            if (history.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(horizontalInsets)
                        .padding(contentPadding),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SmallTitle(text = historyLabel)
                        Text(
                            text = clearLabel,
                            style = MiuixTheme.textStyles.subtitle,
                            color = colors.primary,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 20.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onClearHistory)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        history.forEach { term ->
                            Badge(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        setQuery(term)
                                        onRecordHistory(term)
                                    },
                                containerColor = colors.surfaceContainer,
                                contentColor = colors.onSurface,
                            ) {
                                Text(
                                    text = term,
                                    // Matched to Xiaomi Settings search_history_tv.xml: 14sp, sans-serif-medium, 8dp v-pad.
                                    style = MiuixTheme.textStyles.body2.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 18.sp,
                                    ),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        } else if (resultGroups.isEmpty()) {
            onOverscrollOffsetChanged(0f)
            SearchEmptyState(
                text = noResultsLabel,
                modifier = Modifier
                    .windowInsetsPadding(horizontalInsets)
                    .padding(contentPadding),
            )
        } else {
            val lowerQuery = activeQuery.lowercase()
            val categoryCards = remember(resultGroups, lowerQuery) {
                resultGroups
                    .flatMap { it.items }
                    .groupBy { searchDisplayCategory(it.pageGroup) }
                    .map { (category, items) ->
                        val ordered = items.sortedWith(
                            compareByDescending<ResolvedSearchSetting> { it.isPageEntry }
                                .thenByDescending { it.titleLower.startsWith(lowerQuery) }
                                .thenByDescending { it.titleLower.contains(lowerQuery) }
                        )
                        category to ordered
                    }
                    .sortedWith(
                        compareByDescending<Pair<SearchDisplayCategory, List<ResolvedSearchSetting>>> { (_, items) ->
                            items.any { it.isPageEntry && it.titleLower == lowerQuery }
                        }.thenByDescending { (_, items) ->
                            items.any { it.isPageEntry }
                        }.thenByDescending { (_, items) ->
                            items.any { it.titleLower.contains(lowerQuery) }
                        }
                    )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(horizontalInsets)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = onOverscrollOffsetChanged),
                contentPadding = contentPadding,
            ) {
                items(categoryCards, key = { it.first.name }) { (category, items) ->
                    SearchResultCard(
                        category = category,
                        items = items,
                        query = activeQuery,
                        onItemClick = { item ->
                            hideKeyboard()
                            onResultClick(item, activeQuery)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    category: SearchDisplayCategory,
    items: List<ResolvedSearchSetting>,
    query: String,
    onItemClick: (ResolvedSearchSetting) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val badge = category.badgeSpec()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 0.dp,
                bottom = AppSearchOverlayDefaults.CardBottomPadding,
            ),
    ) {
        Column {
            items.forEachIndexed { index, item ->
                val highlightedTitle = remember(item.title, query, colors.primary, colors.onBackground) {
                    buildSearchHighlightedText(
                        text = item.title,
                        query = query,
                        highlightColor = colors.primary,
                        normalColor = colors.onBackground,
                    )
                }
                BasicComponent(
                    onClick = { onItemClick(item) },
                    startAction = {
                        if (index == 0) {
                            when {
                                badge.drawableRes != null -> RoundedIconBadge(
                                    painter = painterResource(badge.drawableRes),
                                    containerColor = badge.containerColor,
                                    rotationDegrees = badge.rotationDegrees,
                                )
                                badge.symbol != null -> RoundedIconBadge(
                                    symbol = badge.symbol,
                                    containerColor = badge.containerColor,
                                    rotationDegrees = badge.rotationDegrees,
                                )
                            }
                        } else {
                            Spacer(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(28.dp),
                            )
                        }
                    },
                ) {
                    Text(
                        text = highlightedTitle,
                        style = MiuixTheme.textStyles.headline1.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Text(
                        text = item.path,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

private enum class SearchDisplayCategory {
    SYSTEM_LYRICS,
    LYRIC_SOURCE,
    SUPER_ISLAND,
    STATUS_BAR,
    LYRIC_DISPLAY,
    LYRIC_CONTENT,
    MUSIC_INFO,
    LYRIC_ENHANCEMENT,
    MEDIA_CARD,
    SPECIAL_FEATURES,
    APP_SETTINGS,
    ABOUT,
}

private fun searchDisplayCategory(group: SearchPageGroup): SearchDisplayCategory = when (group) {
    SearchPageGroup.HOOK_SETTINGS -> SearchDisplayCategory.SYSTEM_LYRICS
    SearchPageGroup.LYRIC_SOURCE -> SearchDisplayCategory.LYRIC_SOURCE
    SearchPageGroup.SUPER_ISLAND -> SearchDisplayCategory.SUPER_ISLAND
    SearchPageGroup.STATUS_BAR -> SearchDisplayCategory.STATUS_BAR
    SearchPageGroup.LYRIC_DISPLAY -> SearchDisplayCategory.LYRIC_DISPLAY
    SearchPageGroup.LYRIC_CONTENT,
    SearchPageGroup.VERBATIM_LYRIC,
    SearchPageGroup.LYRIC_ANIMATION,
    -> SearchDisplayCategory.LYRIC_CONTENT

    SearchPageGroup.MUSIC_INFO -> SearchDisplayCategory.MUSIC_INFO

    SearchPageGroup.LYRIC_ENHANCEMENT,
    SearchPageGroup.AI_TRANSLATION,
    SearchPageGroup.AMLL_TTML,
    -> SearchDisplayCategory.LYRIC_ENHANCEMENT

    SearchPageGroup.MEDIA_CARD,
    SearchPageGroup.MEDIA_CARD_NOTIFICATION,
    SearchPageGroup.MEDIA_CARD_SUPER_ISLAND,
    SearchPageGroup.MEDIA_CARD_CONTROL_CENTER,
    SearchPageGroup.ALWAYS_ON_DISPLAY,
    -> SearchDisplayCategory.MEDIA_CARD

    SearchPageGroup.SPECIAL_FEATURES,
    SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION,
    SearchPageGroup.DYNAMIC_ISLAND_NOTIFICATION_SETTINGS,
    -> SearchDisplayCategory.SPECIAL_FEATURES

    SearchPageGroup.APP_SETTINGS,
    SearchPageGroup.THEME_SETTINGS,
    -> SearchDisplayCategory.APP_SETTINGS

    SearchPageGroup.ABOUT_HELP,
    SearchPageGroup.ABOUT_CHANGELOG,
    SearchPageGroup.ABOUT_CONTRIBUTORS,
    SearchPageGroup.ABOUT_LICENSES,
    -> SearchDisplayCategory.ABOUT
}

private data class SearchGroupBadgeSpec(
    val symbol: VariableSymbol? = null,
    val drawableRes: Int? = null,
    val containerColor: Color,
    val rotationDegrees: Float = 0f,
)

private fun SearchDisplayCategory.badgeSpec(): SearchGroupBadgeSpec = when (this) {
    SearchDisplayCategory.SYSTEM_LYRICS ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.Edit, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.LYRIC_SOURCE ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.CloudFill, containerColor = HomeEntryIconLyricSourceColor)

    SearchDisplayCategory.SUPER_ISLAND ->
        SearchGroupBadgeSpec(drawableRes = R.drawable.ic_super_island_24, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.STATUS_BAR ->
        SearchGroupBadgeSpec(drawableRes = R.drawable.ic_status_bar_24, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.LYRIC_DISPLAY ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.Font, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.LYRIC_CONTENT ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.EditSubtitle, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.MUSIC_INFO ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.MusicNote, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.LYRIC_ENHANCEMENT ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.Rocket, containerColor = HomeEntryIconLyricColor)

    SearchDisplayCategory.MEDIA_CARD ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.NotificationsStatusBar, containerColor = HomeEntryIconMediaCardColor)

    SearchDisplayCategory.SPECIAL_FEATURES ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.MoreCircleFill, containerColor = HomeEntryIconSettingsColor)

    SearchDisplayCategory.APP_SETTINGS ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.SettingsFill, containerColor = HomeEntryIconSettingsColor)

    SearchDisplayCategory.ABOUT ->
        SearchGroupBadgeSpec(symbol = MiuixIcons.Symbol.InfoFill, containerColor = HomeEntryIconSettingsColor)
}
