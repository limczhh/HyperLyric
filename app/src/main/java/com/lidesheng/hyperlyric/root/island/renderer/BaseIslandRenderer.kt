// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.renderer

import android.os.Handler
import android.os.Looper
import android.view.View
import com.lidesheng.hyperlyric.common.LyricTypePreference
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.host.IslandHostFacade
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.presentation.IslandPresentationCoordinator
import com.lidesheng.hyperlyric.root.island.presentation.IslandReconcileReason
import com.lidesheng.hyperlyric.root.island.view.IslandLyricViewController
import java.util.concurrent.atomic.AtomicLong
import com.lidesheng.hyperlyric.root.presentation.LyricPresentationScheduler

/**
 * Projects one lyric/playback state into every attached Super Island presentation.
 *
 * Real and Fake hosts are deliberately handled by the same loops. Xiaomi owns which tree is
 * visible; a visibility handoff is therefore not a lyric lifecycle event and performs no copy,
 * freeze, seek, or recovery work.
 */
object BaseIslandRenderer : LyricRenderer {

    private const val REFRESH_DEBOUNCE_MS = 32L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = Runnable { performRefreshActiveIsland() }
    private val metadataRefreshRunnable = Runnable { performUpdateMetadata() }
    private val textColorRefreshRunnable = Runnable { performUpdateTextColors() }
    private val positionDispatchGeneration = AtomicLong(0L)
    private val contentDispatchGeneration = AtomicLong(0L)

    /**
     * Source lifecycle events are the authority for lyric rendering state.
     * Hook paths must not re-query MediaSession here: during a lyric refresh the source can
     * already be stopped while the player session still reports STATE_PLAYING.
     */
    fun shouldRenderInjectedIsland(): Boolean {
        return IslandPresentationCoordinator.shouldRenderInjectedIsland()
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post { block() }
        }
    }

    override fun refreshActiveIsland() {
        mainHandler.removeCallbacks(metadataRefreshRunnable)
        IslandPresentationCoordinator.invalidatePresentation()
        mainHandler.removeCallbacks(refreshRunnable)
        mainHandler.postDelayed(refreshRunnable, REFRESH_DEBOUNCE_MS)
    }

    private fun performRefreshActiveIsland() {
        val prefs = HookRuntimeContext.prefs ?: return
        if (!LyricTypePreference.isEnabled(prefs, RootConstants.LYRIC_TYPE_SUPER_ISLAND)) {
            clearAllViews()
            return
        }
        if (!shouldRenderInjectedIsland()) {
            IslandPlaybackStateCoordinator.clearActiveViewsForPause()
            return
        }

        val lyricPackage =
            LyriconDataBridge.currentLyricPackageName?.takeIf { it.isNotEmpty() } ?: return
        val lyricVersion = LyriconDataBridge.versionCounter.get()
        val presentationRevision = IslandPresentationCoordinator.currentPresentationRevision()

        IslandContentUpdateCoordinator.invalidate()
        IslandPresentationCoordinator.snapshotAttachedHosts(lyricPackage).forEach { token ->
            if (!isDispatchCurrent(token, lyricPackage, lyricVersion, presentationRevision)) {
                return@forEach
            }
            val result = IslandPresentationCoordinator.reconcileRegisteredHost(
                token = token,
                reason = IslandReconcileReason.STABLE_REFRESH,
                expectedPresentationRevision = presentationRevision
            )
            if (!result.isTarget) return@forEach

            val currentPrefs = HookRuntimeContext.prefs ?: return@forEach
            IslandContentUpdateCoordinator.updateContentForView(
                view = token.root,
                packageName = lyricPackage,
                prefs = currentPrefs,
                config = IslandSlotRuntimeConfig.from(currentPrefs),
                playbackActive = IslandPresentationCoordinator.isPlaybackActive(),
                hostKind = token.kind
            )
        }
    }

    override fun updateMetadata() {
        // A metadata-only source event can change presentation eligibility, not just the
        // contents of a music-information slot. Reconcile the host first so the default mode
        // restores native content and the opt-in mode can create its lyric-side placeholder.
        if (refreshForNoLyrics()) return
        // MediaController callbacks can publish several intermediate snapshots. Resolve the
        // current source state once after they return to SystemUI's main queue.
        mainHandler.removeCallbacks(metadataRefreshRunnable)
        mainHandler.post(metadataRefreshRunnable)
    }

    private fun performUpdateMetadata() {
        val prefs = HookRuntimeContext.prefs ?: return
        if (!LyricTypePreference.isEnabled(prefs, RootConstants.LYRIC_TYPE_SUPER_ISLAND) ||
            !shouldRenderInjectedIsland()
        ) {
            refreshActiveIsland()
            return
        }

        val lyricPackage = LyriconDataBridge.currentLyricPackageName
            ?.takeIf { it.isNotEmpty() }
            ?: run {
                refreshActiveIsland()
                return
            }
        val lyricVersion = LyriconDataBridge.versionCounter.get()
        val presentationRevision = IslandPresentationCoordinator.currentPresentationRevision()
        val snapshots = IslandPresentationCoordinator.snapshotAttachedInjectedHosts(lyricPackage)
        if (snapshots.isEmpty()) {
            refreshActiveIsland()
            return
        }

        snapshots.forEach { snapshot ->
            val token = snapshot.host
            if (!isDispatchCurrent(token, lyricPackage, lyricVersion, presentationRevision)) {
                return@forEach
            }
            val currentPrefs = HookRuntimeContext.prefs ?: return@forEach
            IslandContentUpdateCoordinator.updateMetadataForView(
                view = token.root,
                packageName = lyricPackage,
                prefs = currentPrefs,
                config = IslandSlotRuntimeConfig.from(currentPrefs),
                playbackActive = IslandPresentationCoordinator.isPlaybackActive(),
                hostKind = token.kind
            )
        }
    }

    override fun updateLyricLine() {
        val prefs = HookRuntimeContext.prefs ?: return
        if (!LyricTypePreference.isEnabled(prefs, RootConstants.LYRIC_TYPE_SUPER_ISLAND)) {
            clearAllViews()
            return
        }
        // Streaming sources and plugin results can change lyric availability without publishing
        // metadata. A missing lyric is a presentation-policy transition, so it must restore the
        // native host (or run the opt-in metadata-only path) instead of only blanking the slot.
        if (refreshForNoLyrics()) return
        if (!LyricTypePreference.isEnabled(prefs, RootConstants.LYRIC_TYPE_SUPER_ISLAND) ||
            !shouldRenderInjectedIsland()
        ) return
        val lyricPackage = LyriconDataBridge.currentLyricPackageName
            ?.takeIf { it.isNotEmpty() }
            ?: return
        val lyricVersion = LyriconDataBridge.versionCounter.get()
        val presentationRevision = IslandPresentationCoordinator.currentPresentationRevision()
        val generation = contentDispatchGeneration.incrementAndGet()

        runOnMain {
            if (contentDispatchGeneration.get() != generation ||
                !isSourceCurrent(lyricPackage, lyricVersion, presentationRevision)
            ) return@runOnMain

            IslandPresentationCoordinator.snapshotAttachedHosts(lyricPackage).forEach { token ->
                if (contentDispatchGeneration.get() != generation ||
                    !isDispatchCurrent(token, lyricPackage, lyricVersion, presentationRevision)
                ) return@forEach

                // A registered projection can have been rebuilt or restored since the previous
                // line. Reconcile it idempotently before applying the new line; there is no
                // separate transition repair path.
                val result = IslandPresentationCoordinator.reconcileRegisteredHost(
                    token = token,
                    reason = IslandReconcileReason.LYRIC_SELF_HEAL,
                    expectedPresentationRevision = presentationRevision
                )
                if (!result.isTarget) return@forEach

                val currentPrefs = HookRuntimeContext.prefs ?: return@forEach
                IslandContentUpdateCoordinator.updateLyricContentForView(
                    view = token.root,
                    prefs = currentPrefs,
                    config = IslandSlotRuntimeConfig.from(currentPrefs),
                    playbackActive = IslandPresentationCoordinator.isPlaybackActive()
                )
            }
        }
    }

    private fun refreshForNoLyrics(): Boolean {
        if (LyricPresentationScheduler.snapshot().hasLyrics) return false
        refreshActiveIsland()
        return true
    }

    override fun updateTextColors() {
        mainHandler.removeCallbacks(textColorRefreshRunnable)
        mainHandler.post(textColorRefreshRunnable)
    }

    private fun performUpdateTextColors() {
        IslandContentUpdateCoordinator.forEachActiveHost { view, packageName, prefs, config ->
            IslandContentUpdateCoordinator.updateTextColorsForView(
                view = view,
                packageName = packageName,
                prefs = prefs,
                config = config
            )
        }
    }

    override fun updatePosition(position: Long, playbackSpeed: Float) {
        val prefs = HookRuntimeContext.prefs ?: return
        if (!LyricTypePreference.isEnabled(prefs, RootConstants.LYRIC_TYPE_SUPER_ISLAND) ||
            !shouldRenderInjectedIsland()
        ) return
        val lyricPackage = LyriconDataBridge.currentLyricPackageName ?: return
        val lyricVersion = LyriconDataBridge.versionCounter.get()
        val presentationRevision = IslandPresentationCoordinator.currentPresentationRevision()
        val generation = positionDispatchGeneration.incrementAndGet()

        runOnMain {
            if (positionDispatchGeneration.get() != generation ||
                !isSourceCurrent(lyricPackage, lyricVersion, presentationRevision)
            ) return@runOnMain

            val activeTimeMs = LyriconDataBridge.currentPlaybackClock().activeTimeMs
            IslandPresentationCoordinator.snapshotAttachedInjectedHosts(lyricPackage)
                .forEach { snapshot ->
                    val token = snapshot.host
                    if (positionDispatchGeneration.get() != generation ||
                        !isDispatchCurrent(
                            token,
                            lyricPackage,
                            lyricVersion,
                            presentationRevision
                        )
                    ) return@forEach

                    val playbackViews = if (snapshot.injectedViews.isEmpty()) {
                        listOfNotNull(
                            token.root.findViewWithTag<View>(
                                IslandProbeUtils.LEFT_TEST_VIEW_TAG
                            ),
                            token.root.findViewWithTag<View>(
                                IslandProbeUtils.RIGHT_TEST_VIEW_TAG
                            )
                        ).also {
                            IslandPresentationCoordinator.refreshInjectedViewIndex(token)
                        }
                    } else {
                        snapshot.injectedViews
                    }
                    playbackViews.forEach { view ->
                        IslandLyricViewController.synchronizePosition(
                            view,
                            position,
                            playbackSpeed,
                            activeTimeMs
                        )
                    }
                    IslandContentUpdateCoordinator.updatePlaybackProgressForViews(
                        rootView = token.root,
                        slotViews = playbackViews,
                        position = position
                    )
                    if (token.kind == IslandViewRegistry.HostKind.REAL) {
                        val currentPrefs = HookRuntimeContext.prefs ?: return@forEach
                        IslandHostFacade.updateProgressGlow(
                            token.root,
                            lyricPackage,
                            currentPrefs
                        )
                    }
                }
        }
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean) {
        positionDispatchGeneration.incrementAndGet()
        IslandPlaybackStateCoordinator.onPlaybackStateChanged(
            isPlaying = isPlaying,
            onRefreshRequested = { refreshActiveIsland() },
            onClearRequested = { clearAllViews() }
        )
    }

    override fun clearAllViews() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { clearAllViews() }
            return
        }
        mainHandler.removeCallbacks(refreshRunnable)
        mainHandler.removeCallbacks(metadataRefreshRunnable)
        mainHandler.removeCallbacks(textColorRefreshRunnable)
        positionDispatchGeneration.incrementAndGet()
        contentDispatchGeneration.incrementAndGet()

        val wasPlaybackActive = IslandPresentationCoordinator.isPlaybackActive()
        if (wasPlaybackActive) {
            IslandPresentationCoordinator.updatePlaybackState(false)
        }
        IslandPlaybackStateCoordinator.deactivateAllHosts()
        // A pause callback may already have restored the native slots. Preserve that revision so
        // source onStop() cannot cancel the first clear and create a second visible relayout.
        val presentationRevision = if (wasPlaybackActive) {
            IslandPresentationCoordinator.invalidatePresentation()
        } else {
            IslandPresentationCoordinator.currentPresentationRevision()
        }
        IslandPlaybackStateCoordinator.markClearedByPause()
        IslandPresentationCoordinator.snapshotAttachedHosts().forEach { token ->
            IslandAlbumCoverStyleHooker.updateLyricTextColor(token.root, null)
            IslandPresentationCoordinator.clearRegisteredHost(token, presentationRevision)
        }
    }

    /** Cancel renderer-owned main queue work before a module generation is retired. */
    fun prepareForHotReload() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "BaseIslandRenderer.prepareForHotReload must run on the main thread"
        }
        mainHandler.removeCallbacks(refreshRunnable)
        mainHandler.removeCallbacks(metadataRefreshRunnable)
        mainHandler.removeCallbacks(textColorRefreshRunnable)
        positionDispatchGeneration.incrementAndGet()
        contentDispatchGeneration.incrementAndGet()
    }

    private fun isDispatchCurrent(
        token: IslandViewRegistry.HostToken,
        lyricPackage: String,
        lyricVersion: Int,
        presentationRevision: Long
    ): Boolean {
        return IslandPresentationCoordinator.isCurrentHost(token) &&
                isSourceCurrent(lyricPackage, lyricVersion, presentationRevision)
    }

    private fun isSourceCurrent(
        lyricPackage: String,
        lyricVersion: Int,
        presentationRevision: Long
    ): Boolean {
        return IslandPresentationCoordinator.isCurrentPresentation(presentationRevision) &&
                LyriconDataBridge.versionCounter.get() == lyricVersion &&
                LyriconDataBridge.currentLyricPackageName == lyricPackage &&
                shouldRenderInjectedIsland()
    }
}
