// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.source

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.source.MetadataSource
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import top.yukonga.miuix.kmp.icon.symbol.InstallationPackageCleanup
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.concurrent.ConcurrentHashMap

private val METADATA_ICON_SIZE = 40.dp
private val METADATA_ICON_SHAPE = RoundedCornerShape(8.dp)
private val METADATA_ITEM_MARGIN = 16.dp
private val TITLE_BADGE_SHAPE = RoundedCornerShape(8.dp)
private val metadataAppInfoCache = ConcurrentHashMap<String, MetadataAppInfo>()

@Immutable
private data class MetadataAppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

@Composable
internal fun MetadataAppSection(
    innerPadding: PaddingValues,
    topAppBarScrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop?,
    detectedTiers: Map<String, MetadataSource.Tier>,
    titleWhitelist: Set<String>,
    geekModeEnabled: Boolean,
    onToggleTitleWhitelist: (packageName: String, enable: Boolean) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    promptContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshVersion by remember { mutableIntStateOf(0) }

    val refreshPullDown = stringResource(R.string.refresh_pull_down)
    val refreshRelease = stringResource(R.string.refresh_release)
    val refreshing = stringResource(R.string.refreshing)
    val refreshSuccess = stringResource(R.string.refresh_success)
    val refreshTexts = remember(refreshPullDown, refreshRelease, refreshing, refreshSuccess) {
        listOf(refreshPullDown, refreshRelease, refreshing, refreshSuccess)
    }

    val lyricInfoApps = remember(detectedTiers) {
        detectedTiers.filterValues { it == MetadataSource.Tier.LYRIC_INFO }.keys.sorted()
    }
    val lyricApps = remember(detectedTiers) {
        detectedTiers.filterValues { it == MetadataSource.Tier.LYRIC }.keys.sorted()
    }
    val displayDescApps = remember(detectedTiers) {
        detectedTiers.filterValues { it == MetadataSource.Tier.DISPLAY_DESCRIPTION }.keys.sorted()
    }
    val titleOnlyApps = remember(detectedTiers, titleWhitelist, geekModeEnabled) {
        if (geekModeEnabled) {
            titleWhitelist.filter { it !in detectedTiers }.sorted()
        } else {
            emptyList()
        }
    }
    val isEmpty = lyricInfoApps.isEmpty() && lyricApps.isEmpty() && displayDescApps.isEmpty() && titleOnlyApps.isEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
    ) {
        PullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = {
                if (isRefreshing) return@PullToRefresh
                isRefreshing = true
                coroutineScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            ConfigRepository.pruneUninstalledDetectedPackages(context.applicationContext)
                        }
                        ConfigRepository.init(context.applicationContext)
                        metadataAppInfoCache.clear()
                        refreshVersion++
                        delay(300L)
                    } finally {
                        isRefreshing = false
                    }
                }
            },
            pullToRefreshState = pullToRefreshState,
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
            refreshTexts = refreshTexts,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.pageScrollModifiers(
                    enableScrollEndHaptic = true,
                    showTopAppBar = true,
                    topAppBarScrollBehavior = topAppBarScrollBehavior
                ),
                contentPadding = pageContentPadding(innerPadding, extraBottom = 88.dp)
            ) {
                item(key = "metadata_prompt") {
                    promptContent()
                }

                if (isEmpty) {
                    item(key = "metadata_apps_empty", contentType = "empty_state") {
                        Column(
                            modifier = Modifier.fillParentMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                val emptyColor = MiuixTheme.colorScheme.onSurfaceSecondary
                                Column(
                                    modifier = Modifier
                                        .alpha(0.55f)
                                        .padding(horizontal = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(
                                            symbol = MiuixIcons.Symbol.InstallationPackageCleanup,
                                            defaultSize = 64.dp,
                                        ),
                                        contentDescription = null,
                                        tint = emptyColor,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.title_no_metadata_apps),
                                        style = MiuixTheme.textStyles.headline1,
                                        color = emptyColor,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = stringResource(R.string.summary_metadata_apps_empty),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = emptyColor.copy(alpha = 0.7f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                } else {
                    metadataAppGroup(
                        titleRes = R.string.title_metadata_lyricinfo_apps,
                        keyPrefix = "lyricinfo",
                        packages = lyricInfoApps,
                        titleWhitelist = titleWhitelist,
                        geekModeEnabled = geekModeEnabled,
                        refreshVersion = refreshVersion,
                        onToggleTitleWhitelist = onToggleTitleWhitelist
                    )
                    metadataAppGroup(
                        titleRes = R.string.title_metadata_lyric_apps,
                        keyPrefix = "lyric",
                        packages = lyricApps,
                        titleWhitelist = titleWhitelist,
                        geekModeEnabled = geekModeEnabled,
                        refreshVersion = refreshVersion,
                        onToggleTitleWhitelist = onToggleTitleWhitelist
                    )
                    metadataAppGroup(
                        titleRes = R.string.title_metadata_display_desc_apps,
                        keyPrefix = "display_desc",
                        packages = displayDescApps,
                        titleWhitelist = titleWhitelist,
                        geekModeEnabled = geekModeEnabled,
                        refreshVersion = refreshVersion,
                        onToggleTitleWhitelist = onToggleTitleWhitelist
                    )
                    if (geekModeEnabled) {
                        metadataAppGroup(
                            titleRes = R.string.title_metadata_title_apps,
                            keyPrefix = "title_only",
                            packages = titleOnlyApps,
                            titleWhitelist = titleWhitelist,
                            geekModeEnabled = true,
                            refreshVersion = refreshVersion,
                            onToggleTitleWhitelist = onToggleTitleWhitelist
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.metadataAppGroup(
    titleRes: Int,
    keyPrefix: String,
    packages: List<String>,
    titleWhitelist: Set<String>,
    geekModeEnabled: Boolean,
    refreshVersion: Int,
    onToggleTitleWhitelist: (packageName: String, enable: Boolean) -> Unit
) {
    if (packages.isEmpty()) return
    item(key = "${keyPrefix}_title") {
        SmallTitle(text = stringResource(titleRes))
    }
    items(items = packages, key = { "${keyPrefix}_$it" }) { packageName ->
        val hasTitleWhitelist = packageName in titleWhitelist
        MetadataAppItem(
            packageName = packageName,
            refreshVersion = refreshVersion,
            hasTitleWhitelist = hasTitleWhitelist,
            showTitleAction = geekModeEnabled,
            onToggleTitleWhitelist = { onToggleTitleWhitelist(packageName, !hasTitleWhitelist) }
        )
    }
}

@Composable
private fun MetadataAppItem(
    packageName: String,
    refreshVersion: Int,
    hasTitleWhitelist: Boolean,
    showTitleAction: Boolean,
    onToggleTitleWhitelist: () -> Unit
) {
    val context = LocalContext.current
    val cachedInfo = remember(packageName, refreshVersion) {
        metadataAppInfoCache[packageName]
    }
    val appInfo by produceState(
        initialValue = cachedInfo ?: MetadataAppInfo(
            packageName = packageName,
            label = packageName,
            icon = null
        ),
        key1 = packageName,
        key2 = refreshVersion
    ) {
        if (refreshVersion > 0 || cachedInfo == null) {
            value = withContext(Dispatchers.IO) {
                resolveMetadataAppInfo(context, packageName).also {
                    metadataAppInfoCache[packageName] = it
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        BasicComponent(
            startAction = {
                val iconBitmap = appInfo.icon
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = appInfo.label,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(METADATA_ICON_SIZE)
                            .clip(METADATA_ICON_SHAPE)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(METADATA_ICON_SIZE)
                            .clip(METADATA_ICON_SHAPE)
                            .background(MiuixTheme.colorScheme.secondaryContainer)
                    )
                }
            },
            title = appInfo.label,
            summary = if (appInfo.label != packageName) packageName else null,
            endActions = if (showTitleAction) {
                {
                    val badgeBg = if (hasTitleWhitelist) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.secondaryContainer
                    }
                    val badgeFg = if (hasTitleWhitelist) {
                        MiuixTheme.colorScheme.onPrimary
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    }
                    Box(
                        modifier = Modifier
                            .clip(TITLE_BADGE_SHAPE)
                            .background(badgeBg)
                            .clickable(onClick = onToggleTitleWhitelist)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TITLE",
                            style = MiuixTheme.textStyles.footnote1.copy(
                                fontWeight = if (hasTitleWhitelist) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = badgeFg
                        )
                    }
                }
            } else {
                null
            }
        )
    }
}

private fun resolveMetadataAppInfo(context: Context, packageName: String): MetadataAppInfo {
    return try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        val label = pm.getApplicationLabel(info).toString().takeIf { it.isNotBlank() } ?: packageName
        val icon = drawableToImageBitmap(pm.getApplicationIcon(info))
        MetadataAppInfo(packageName = packageName, label = label, icon = icon)
    } catch (_: Exception) {
        MetadataAppInfo(packageName = packageName, label = packageName, icon = null)
    }
}

private fun drawableToImageBitmap(drawable: Drawable): ImageBitmap? {
    return try {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
