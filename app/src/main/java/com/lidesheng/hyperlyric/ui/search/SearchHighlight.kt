// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.search

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.lidesheng.hyperlyric.ui.navigation.Route
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
data class PendingSearchHighlight(
    val route: Route,
    val settingId: String,
    val token: Long,
)

/**
 * Coordinates a one-shot smart scroll + 3x FolmeBlink-matched highlight when navigating from search results.
 */
object SearchHighlightState {
    // Matched to Xiaomi Settings (设置_17.apk) miuix.animation.controller.FolmeBlink
    // & miuix.preference.PreferenceGroupAdapter#startHighlight:
    // - Fade in: 600ms cubicOut
    // - Hold: 0ms (immediately transitions to normal on completion)
    // - Fade out: 400ms sinInOut
    // - Interval between blinks: 0ms
    // - Repeat count: 3
    // - Stop fade out: 100ms cubicOut
    // - Fallback tint alpha: Color.argb(30, 0, 0, 0) ≈ 0.118f
    private const val WAVE_FADE_IN_MS = 600
    private const val WAVE_HOLD_MS = 0L
    private const val WAVE_FADE_OUT_MS = 400
    private const val WAVE_GAP_MS = 0L
    private const val WAVE_STOP_MS = 100
    private const val WAVE_REPEAT_COUNT = 3
    private const val LIGHT_PEAK_ALPHA = 30f / 255f
    private const val DARK_PEAK_ALPHA = 0.14f

    internal val easeOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
    internal val easeInOutSine = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

    private var pending: PendingSearchHighlight? by mutableStateOf(null)
    private var nextToken = 0L

    var cancelSignal by mutableLongStateOf(0L)
        private set

    fun request(route: Route, settingId: String) {
        pending = PendingSearchHighlight(
            route = route,
            settingId = settingId,
            token = ++nextToken,
        )
    }

    fun peekFor(route: Route): PendingSearchHighlight? =
        pending?.takeIf { it.route == route }

    fun consumeFor(route: Route): PendingSearchHighlight? {
        val current = pending?.takeIf { it.route == route } ?: return null
        pending = null
        return current
    }

    fun cancelActive() {
        cancelSignal++
    }

    internal const val waveFadeInMs: Int = WAVE_FADE_IN_MS
    internal const val waveHoldMs: Long = WAVE_HOLD_MS
    internal const val waveFadeOutMs: Int = WAVE_FADE_OUT_MS
    internal const val waveGapMs: Long = WAVE_GAP_MS
    internal const val waveStopMs: Int = WAVE_STOP_MS
    internal const val waveRepeatCount: Int = WAVE_REPEAT_COUNT
    internal const val lightPeakAlpha: Float = LIGHT_PEAK_ALPHA
    internal const val darkPeakAlpha: Float = DARK_PEAK_ALPHA
}

val LocalSearchHighlightController = staticCompositionLocalOf<SearchHighlightController?> { null }

@Composable
fun ProvideSearchHighlight(
    controller: SearchHighlightController?,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSearchHighlightController provides controller,
        content = content,
    )
}

@Stable
class SearchHighlightController(
    private val requesters: MutableMap<String, BringIntoViewRequester> = mutableMapOf(),
    private val attachedSettingIds: MutableSet<String> = mutableSetOf(),
    private val boundsById: MutableMap<String, Rect> = mutableMapOf(),
) {
    var activeSettingId by mutableStateOf<String?>(null)
        internal set

    internal val waveAlpha = Animatable(0f)

    internal var viewportBounds: Rect? = null

    fun requesterFor(settingId: String): BringIntoViewRequester =
        requesters.getOrPut(settingId) { BringIntoViewRequester() }

    internal fun markAttached(settingId: String) {
        attachedSettingIds.add(settingId)
    }

    internal fun markDetached(settingId: String) {
        attachedSettingIds.remove(settingId)
        boundsById.remove(settingId)
    }

    internal fun isAttached(settingId: String): Boolean =
        settingId in attachedSettingIds

    internal fun updateBounds(settingId: String, bounds: Rect) {
        boundsById[settingId] = bounds
    }

    internal fun isFullyVisible(
        settingId: String,
        listState: LazyListState,
        targetIndex: Int?,
    ): Boolean {
        val layoutInfo = listState.layoutInfo
        val viewport = viewportBounds
        val rowBounds = boundsById[settingId]
        if (viewport != null && rowBounds != null && !rowBounds.isEmpty) {
            val visibleTop = viewport.top + layoutInfo.beforeContentPadding
            val visibleBottom = viewport.bottom - layoutInfo.afterContentPadding
            if (visibleBottom > visibleTop) {
                return rowBounds.top >= visibleTop && rowBounds.bottom <= visibleBottom
            }
        }
        if (targetIndex != null) {
            val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                ?: return false
            val visibleTop = layoutInfo.beforeContentPadding
            val visibleBottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
            if (visibleBottom > visibleTop) {
                return itemInfo.offset >= visibleTop &&
                    (itemInfo.offset + itemInfo.size) <= visibleBottom
            }
        }
        return false
    }
}

@Composable
fun Modifier.searchHighlightViewport(
    controller: SearchHighlightController?,
): Modifier {
    if (controller == null) return this
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            controller.viewportBounds = coords.boundsInRoot()
        }
    }
}

@Composable
fun Modifier.searchHighlightTarget(
    settingId: String,
    controller: SearchHighlightController? = LocalSearchHighlightController.current,
): Modifier {
    if (controller == null) return this
    val requester = remember(controller, settingId) { controller.requesterFor(settingId) }
    val overlayColor = MiuixTheme.colorScheme.onSurface
    val peakAlpha = if (MiuixTheme.colorScheme.surface.luminance() < 0.5f) {
        SearchHighlightState.darkPeakAlpha
    } else {
        SearchHighlightState.lightPeakAlpha
    }
    DisposableEffect(controller, settingId) {
        controller.markAttached(settingId)
        onDispose {
            controller.markDetached(settingId)
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                controller.updateBounds(settingId, coords.boundsInRoot())
            }
        }
        .drawWithContent {
            val alpha = if (controller.activeSettingId == settingId) {
                controller.waveAlpha.value * peakAlpha
            } else {
                0f
            }
            if (alpha > 0.001f) {
                drawRect(color = overlayColor, alpha = alpha, size = size)
            }
            drawContent()
        }
}

@Composable
fun rememberSearchHighlightController(
    route: Route,
    listState: LazyListState,
    itemIndexForSetting: (settingId: String) -> Int? = { null },
    isSettingCollapsed: (settingId: String) -> Boolean = { false },
    onPrepareSetting: (suspend (settingId: String) -> Unit)? = null,
): SearchHighlightController {
    val controller = remember(route) { SearchHighlightController() }
    val currentListState by rememberUpdatedState(listState)
    val currentItemIndexForSetting by rememberUpdatedState(itemIndexForSetting)
    val currentIsSettingCollapsed by rememberUpdatedState(isSettingCollapsed)
    val currentOnPrepareSetting by rememberUpdatedState(onPrepareSetting)

    // Key only on route so consuming the pending token inside the coroutine never cancels it.
    LaunchedEffect(route) {
        val target = SearchHighlightState.consumeFor(route) ?: return@LaunchedEffect

        // Collapsed items are filtered out of search results; exit silently if already collapsed.
        if (currentIsSettingCollapsed(target.settingId)) {
            return@LaunchedEffect
        }

        controller.activeSettingId = target.settingId
        controller.waveAlpha.snapTo(0f)

        val animationJob = launch {
            currentOnPrepareSetting?.invoke(target.settingId)

                // Wait for navigation transition and initial LazyColumn layout before checking visibility.
                delay(220L)
                withFrameNanos { }

                if (currentIsSettingCollapsed(target.settingId)) {
                    return@launch
                }

                val targetIndex = currentItemIndexForSetting(target.settingId)
                val targetItemVisible = targetIndex != null &&
                    currentListState.layoutInfo.visibleItemsInfo.any { it.index == targetIndex }

                if (!controller.isAttached(target.settingId)) {
                    if (targetItemVisible) {
                        return@launch
                    }
                    if (targetIndex != null && targetIndex >= 0) {
                        try {
                            currentListState.animateScrollToItem(targetIndex)
                        } catch (_: Exception) {
                            try {
                                currentListState.scrollToItem(targetIndex)
                            } catch (_: Exception) {
                            }
                        }
                        withFrameNanos { }
                        withFrameNanos { }
                    }
                    if (!controller.isAttached(target.settingId)) {
                        return@launch
                    }
                }

                // Only scroll when the target row is not already completely visible.
                if (!controller.isFullyVisible(target.settingId, currentListState, targetIndex)) {
                    try {
                        controller.requesterFor(target.settingId).bringIntoView()
                    } catch (_: Exception) {
                    }
                    withFrameNanos { }
                    withFrameNanos { }
                }

                // 3x highlight blink matched to Xiaomi Settings FolmeBlink (600ms cubicOut in, 400ms sinInOut out, 0ms gap).
                repeat(SearchHighlightState.waveRepeatCount) { index ->
                    if (!controller.isAttached(target.settingId)) {
                        return@launch
                    }
                    controller.waveAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SearchHighlightState.waveFadeInMs,
                            easing = SearchHighlightState.easeOutCubic,
                        ),
                    )
                    if (SearchHighlightState.waveHoldMs > 0L) {
                        delay(SearchHighlightState.waveHoldMs)
                    }
                    controller.waveAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = SearchHighlightState.waveFadeOutMs,
                            easing = SearchHighlightState.easeInOutSine,
                        ),
                    )
                    if (index < SearchHighlightState.waveRepeatCount - 1 && SearchHighlightState.waveGapMs > 0L) {
                        delay(SearchHighlightState.waveGapMs)
                    }
                }
        }

        // Cancel pending scroll/wave immediately when the user touches the screen.
        val cancelWatcher = launch {
            snapshotFlow { SearchHighlightState.cancelSignal }
                .drop(1)
                .collect {
                    animationJob.cancel()
                }
        }

        try {
            animationJob.join()
        } finally {
            cancelWatcher.cancel()
            if (controller.waveAlpha.value > 0.001f) {
                try {
                    controller.waveAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = SearchHighlightState.waveStopMs,
                            easing = SearchHighlightState.easeOutCubic,
                        ),
                    )
                } catch (_: Exception) {
                    controller.waveAlpha.snapTo(0f)
                }
            } else {
                controller.waveAlpha.snapTo(0f)
            }
            controller.activeSettingId = null
        }
    }

    return controller
}
