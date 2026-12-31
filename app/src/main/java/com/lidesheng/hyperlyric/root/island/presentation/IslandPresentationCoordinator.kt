// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.presentation

import android.view.ViewGroup
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.island.hooks.IslandWidthLimitHooker
import com.lidesheng.hyperlyric.root.island.host.IslandHostFacade
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.policy.IslandModificationTargetPolicy
import com.lidesheng.hyperlyric.root.utils.HookLogger

/**
 * Owns Super Island target policy and view reconciliation.
 *
 * Xposed hookers keep responsibility for exact method signatures and
 * chain.proceed() timing, then synchronously report extracted lifecycle facts
 * here. High-frequency lyric position and color updates intentionally stay on
 * their indexed-view fast paths.
 */
internal object IslandPresentationCoordinator {
    private const val TAG = "IslandPresentation"
    private const val DECISION_LOG_STATE_ID = "IslandPresentation:currentDecision"

    data class ReconcileResult(
        val decision: IslandRenderPolicy.Decision,
        val mutation: IslandInjectionReconciler.Result
    ) {
        val isTarget: Boolean
            get() = decision == IslandRenderPolicy.Decision.TARGET

        companion object {
            fun noOp(decision: IslandRenderPolicy.Decision): ReconcileResult {
                return ReconcileResult(
                    decision = decision,
                    mutation = IslandInjectionReconciler.Result.NO_OP
                )
            }
        }
    }

    data class HotReloadHostTransfer(
        val root: ViewGroup,
        val packageName: String,
        val kind: IslandViewRegistry.HostKind,
        val moduleType: String?,
    )

    private val presentationState = IslandPresentationState()
    private val decisionEvaluator = IslandPresentationDecisionEvaluator(presentationState)
    private val hostAttachmentObserver = IslandHostAttachmentObserver(
        currentPresentationRevision = { currentPresentationRevision() },
        onHostAttached = { token, expectedRevision ->
            reconcileRegisteredHost(
                token = token,
                reason = IslandReconcileReason.HOST_ATTACHED,
                expectedPresentationRevision = expectedRevision
            )
        }
    )

    fun ownerEvidence(data: Any?): IslandRenderPolicy.OwnerEvidence {
        return decisionEvaluator.ownerEvidence(data)
    }

    fun isCurrentLyricTarget(data: Any?): Boolean {
        return evaluate(ownerEvidence(data)) == IslandRenderPolicy.Decision.TARGET
    }

    fun isCurrentLyricLongPressTarget(data: Any?): Boolean {
        return decisionEvaluator.isCurrentLyricLongPressTarget(data)
    }

    fun updatePlaybackState(isPlaying: Boolean): Boolean {
        return presentationState.updatePlaybackState(isPlaying)
    }

    fun isPlaybackActive(): Boolean = presentationState.isPlaybackActive()

    fun invalidatePresentation(): Long {
        return presentationState.invalidatePresentation()
    }

    fun currentPresentationRevision(): Long = presentationState.currentRevision()

    fun isCurrentPresentation(revision: Long): Boolean {
        return presentationState.isCurrentRevision(revision)
    }

    fun isCurrentLyricOwner(mediaInfo: IslandProbeUtils.MediaIslandInfo): Boolean {
        return decisionEvaluator.isCurrentLyricOwner(mediaInfo)
    }

    fun shouldRenderInjectedIsland(): Boolean {
        return decisionEvaluator.shouldRenderInjectedIsland()
    }

    fun onRealBeforeSystemUpdate(
        root: ViewGroup,
        owner: IslandRenderPolicy.OwnerEvidence
    ): ReconcileResult {
        return reconcileRealRoot(root, owner, IslandReconcileReason.PRE_SYSTEM_UPDATE)
    }

    fun onRealSystemUpdateComplete(
        root: ViewGroup,
        owner: IslandRenderPolicy.OwnerEvidence
    ): ReconcileResult {
        if (owner == IslandRenderPolicy.OwnerEvidence.NotMedia) {
            return reconcileRealRoot(
                root = root,
                owner = owner,
                reason = IslandReconcileReason.SYSTEM_UPDATE_COMPLETE
            )
        }

        if (owner is IslandRenderPolicy.OwnerEvidence.Media) {
            IslandViewRegistry.registerReal(root, owner.packageName)
            observeHostAttachment(root)
        }
        val wasWidthTarget = IslandWidthLimitHooker.isInjectedLyricWidthTarget(root)
        val result = reconcileRealRoot(
            root = root,
            owner = owner,
            reason = IslandReconcileReason.SYSTEM_UPDATE_COMPLETE
        )
        if (result.isTarget) {
            // The first asynchronous build can measure the native maximum before this host is
            // registered. Registration may not change the prepared slot structure, so give the
            // now-eligible host an explicit native width recalculation.
            IslandWidthLimitHooker.refreshIfNewlyEligible(root, wasWidthTarget)
        }
        refreshAlbumCoverAfterInjection(result)
        return result
    }

    fun onModuleBound(
        holderRoot: ViewGroup,
        moduleType: String?,
        owner: IslandRenderPolicy.OwnerEvidence,
        isFake: Boolean
    ): ReconcileResult {
        val result = reconcileModule(
            holderRoot = holderRoot,
            moduleType = moduleType,
            owner = owner,
            reason = IslandReconcileReason.MODULE_FIRST_BIND,
            isFake = isFake
        )
        refreshAlbumCoverAfterInjection(result)
        return result
    }

    fun onModuleUpdated(
        holderRoot: ViewGroup,
        moduleType: String?,
        owner: IslandRenderPolicy.OwnerEvidence,
        isFake: Boolean
    ): ReconcileResult {
        val result = reconcileModule(
            holderRoot = holderRoot,
            moduleType = moduleType,
            owner = owner,
            reason = IslandReconcileReason.MODULE_UPDATED,
            isFake = isFake
        )
        refreshAlbumCoverAfterInjection(result)
        return result
    }

    fun reconcileRegisteredHost(
        token: IslandViewRegistry.HostToken,
        reason: IslandReconcileReason,
        expectedPresentationRevision: Long? = null
    ): ReconcileResult {
        if (!IslandViewRegistry.isCurrent(token) ||
            (expectedPresentationRevision != null &&
                    !isCurrentPresentation(expectedPresentationRevision))
        ) {
            return ReconcileResult.noOp(IslandRenderPolicy.Decision.PENDING)
        }
        val owner = IslandRenderPolicy.OwnerEvidence.Media(token.packageName)
        val result = when (token.kind) {
            IslandViewRegistry.HostKind.REAL -> reconcileRealRoot(
                root = token.root,
                owner = owner,
                reason = reason
            )

            IslandViewRegistry.HostKind.FAKE -> reconcileModule(
                holderRoot = token.root,
                moduleType = token.moduleType,
                owner = owner,
                reason = reason,
                isFake = true
            )
        }
        refreshAlbumCoverAfterInjection(result)
        return result
    }

    fun clearRegisteredHostIfSuppressed(
        token: IslandViewRegistry.HostToken,
        expectedPresentationRevision: Long
    ): IslandInjectionReconciler.Result {
        if (!IslandViewRegistry.isCurrent(token) ||
            !isCurrentPresentation(expectedPresentationRevision)
        ) {
            return IslandInjectionReconciler.Result.NO_OP
        }
        val owner = IslandRenderPolicy.OwnerEvidence.Media(token.packageName)
        val evaluation = decisionEvaluator.evaluateDetailed(owner)
        if (evaluation.decision != IslandRenderPolicy.Decision.SUPPRESSED) {
            return IslandInjectionReconciler.Result.NO_OP
        }
        val target = targetFor(token)
        val mutation = IslandInjectionReconciler.restoreNative(
            token.root,
            target
        )
        logReconcile(
            root = token.root,
            target = target,
            owner = owner,
            evaluation = evaluation,
            result = ReconcileResult(evaluation.decision, mutation),
            event = "PLAYBACK_PAUSE"
        )
        return mutation
    }

    fun clearRegisteredHost(
        token: IslandViewRegistry.HostToken,
        expectedPresentationRevision: Long
    ): IslandInjectionReconciler.Result {
        if (!IslandViewRegistry.isCurrent(token) ||
            !isCurrentPresentation(expectedPresentationRevision)
        ) {
            return IslandInjectionReconciler.Result.NO_OP
        }
        return IslandInjectionReconciler.restoreNative(
            token.root,
            targetFor(token)
        )
    }

    fun snapshotAttachedHosts(
        packageName: String? = null
    ): List<IslandViewRegistry.HostToken> {
        return IslandViewRegistry.snapshotAttached(packageName)
    }

    fun snapshotAttachedRealHosts(
        packageName: String? = null
    ): List<IslandViewRegistry.HostToken> {
        return IslandViewRegistry.snapshotAttached(
            packageName = packageName,
            kind = IslandViewRegistry.HostKind.REAL
        )
    }

    fun snapshotAttachedInjectedHosts(
        packageName: String? = null
    ): List<IslandViewRegistry.InjectedHostToken> {
        return IslandViewRegistry.snapshotAttachedInjectedViews(packageName)
    }

    fun isCurrentHost(token: IslandViewRegistry.HostToken): Boolean {
        return IslandViewRegistry.isCurrent(token)
    }

    fun refreshInjectedViewIndex(token: IslandViewRegistry.HostToken) {
        if (IslandViewRegistry.isCurrent(token)) {
            IslandViewRegistry.refreshInjectedViews(token)
        }
    }

    /**
     * Stops and removes every module-owned view before the old module classloader is retired.
     * The returned records contain only host references and primitive metadata; callers may pass
     * them to the next generation after verifying that the host tree is module-free.
     */
    fun prepareForHotReload(): List<HotReloadHostTransfer> {
        val hosts = IslandViewRegistry.snapshotAll()
        val transfer = hosts.map { token ->
            HotReloadHostTransfer(
                root = token.root,
                packageName = token.packageName,
                kind = token.kind,
                moduleType = token.moduleType,
            )
        }
        val failures = mutableListOf<Throwable>()
        hosts.forEach { token ->
            stopObservingHostAttachment(token.root)
            runCatching {
                IslandInjectionReconciler.restoreNative(
                    token.root,
                    targetFor(token)
                )
                IslandHostFacade.removeInjectedViewsForHotReload(token.root)
            }.onFailure { error ->
                failures += error
                HookLogger.w(TAG, "热重载前恢复超级岛原生视图失败", error)
            }
            IslandViewRegistry.unregister(token)
        }
        if (failures.isNotEmpty()) {
            throw IllegalStateException(
                "${failures.size} Super Island host(s) could not be detached",
                failures.first()
            )
        }
        presentationState.invalidatePresentation()
        presentationState.updatePlaybackState(false)
        return transfer
    }

    /**
     * Re-registers host objects retained by the API 102 neutral handoff.  Current island data is
     * read again from the host; the package/kind values from the old generation are not trusted.
     */
    fun adoptHotReloadHosts(transfers: List<HotReloadHostTransfer>): Int {
        var adopted = 0
        transfers.forEach { transfer ->
            val data = IslandProbeUtils.getCurrentIslandDataForHost(transfer.root)
            val owner = ownerEvidence(data)
            val media = owner as? IslandRenderPolicy.OwnerEvidence.Media
            if (media == null) {
                return@forEach
            }
            val token = when (transfer.kind) {
                IslandViewRegistry.HostKind.REAL ->
                    IslandViewRegistry.registerReal(transfer.root, media.packageName)

                IslandViewRegistry.HostKind.FAKE ->
                    IslandViewRegistry.registerFake(
                        transfer.root,
                        media.packageName,
                        transfer.moduleType
                    )
            }
            observeHostAttachment(transfer.root)
            if (transfer.root.isAttachedToWindow) {
                reconcileRegisteredHost(
                    token = token,
                    reason = IslandReconcileReason.HOT_RELOAD_TAKEOVER
                )
                adopted++
            }
        }
        return adopted
    }

    private fun reconcileRealRoot(
        root: ViewGroup,
        owner: IslandRenderPolicy.OwnerEvidence,
        reason: IslandReconcileReason
    ): ReconcileResult {
        val evaluation = decisionEvaluator.evaluateDetailed(owner)
        val decision = evaluation.decision
        val target = IslandInjectionReconciler.Target.RealRoot
        val mutation = when (decision) {
            IslandRenderPolicy.Decision.TARGET -> {
                IslandInjectionReconciler.show(
                    root = root,
                    target = target,
                    options = IslandReconcileOptions.realRoot(reason),
                    playbackActive = presentationState.isPlaybackActive()
                )
            }

            IslandRenderPolicy.Decision.SUPPRESSED -> {
                IslandInjectionReconciler.restoreNative(
                    root,
                    target
                )
            }

            IslandRenderPolicy.Decision.OTHER_PACKAGE -> {
                if (reason == IslandReconcileReason.PRE_SYSTEM_UPDATE) {
                    IslandInjectionReconciler.Result.NO_OP
                } else {
                    IslandInjectionReconciler.restoreNative(
                        root,
                        target
                    )
                }
            }

            IslandRenderPolicy.Decision.NOT_MEDIA -> {
                val result = removeRealHost(root, reason)
                logReconcile(root, target, owner, evaluation, result, reason.name)
                return result
            }

            IslandRenderPolicy.Decision.PENDING -> IslandInjectionReconciler.Result.NO_OP
        }
        return ReconcileResult(decision, mutation).also { result ->
            logReconcile(root, target, owner, evaluation, result, reason.name)
        }
    }

    private fun reconcileModule(
        holderRoot: ViewGroup,
        moduleType: String?,
        owner: IslandRenderPolicy.OwnerEvidence,
        reason: IslandReconcileReason,
        isFake: Boolean
    ): ReconcileResult {
        val evaluation = decisionEvaluator.evaluateDetailed(owner)
        val decision = evaluation.decision
        val target = if (isFake) {
            IslandInjectionReconciler.Target.FakeModule(moduleType)
        } else {
            IslandInjectionReconciler.Target.RealModule(moduleType)
        }
        if (isFake) {
            when (owner) {
                is IslandRenderPolicy.OwnerEvidence.Media -> {
                    // Registration describes Xiaomi's persistent projection, not whether lyrics
                    // happen to be ready at this instant. PENDING/SUPPRESSED hosts must remain
                    // discoverable so the first source event can populate them without waiting
                    // for a transition or another adapter callback.
                    IslandViewRegistry.registerFake(holderRoot, owner.packageName, moduleType)
                    observeHostAttachment(holderRoot)
                }

                IslandRenderPolicy.OwnerEvidence.NotMedia -> {
                    stopObservingHostAttachment(holderRoot)
                    IslandViewRegistry.unregister(holderRoot)
                }

                IslandRenderPolicy.OwnerEvidence.Pending -> Unit
            }
        }
        val mutation = when (decision) {
            IslandRenderPolicy.Decision.TARGET -> {
                IslandInjectionReconciler.show(
                    root = holderRoot,
                    target = target,
                    options = IslandReconcileOptions.module(reason),
                    playbackActive = presentationState.isPlaybackActive()
                )
            }

            IslandRenderPolicy.Decision.SUPPRESSED,
            IslandRenderPolicy.Decision.OTHER_PACKAGE,
            IslandRenderPolicy.Decision.NOT_MEDIA -> {
                IslandInjectionReconciler.restoreNative(holderRoot, target)
            }

            IslandRenderPolicy.Decision.PENDING -> IslandInjectionReconciler.Result.NO_OP
        }
        return ReconcileResult(decision, mutation).also { result ->
            logReconcile(holderRoot, target, owner, evaluation, result, reason.name)
        }
    }

    private fun removeRealHost(
        root: ViewGroup,
        reason: IslandReconcileReason
    ): ReconcileResult {
        stopObservingHostAttachment(root)
        IslandViewRegistry.unregister(root)
        val mutation = IslandInjectionReconciler.restoreNative(
            root,
            IslandInjectionReconciler.Target.RealRoot
        )
        return ReconcileResult(IslandRenderPolicy.Decision.NOT_MEDIA, mutation)
    }

    private fun evaluate(
        owner: IslandRenderPolicy.OwnerEvidence
    ): IslandRenderPolicy.Decision {
        return decisionEvaluator.evaluate(owner)
    }

    private fun logReconcile(
        root: ViewGroup,
        target: IslandInjectionReconciler.Target,
        owner: IslandRenderPolicy.OwnerEvidence,
        evaluation: IslandRenderPolicy.Evaluation,
        result: ReconcileResult,
        event: String
    ) {
        if (!HookLogger.isDebugEnabled) return

        val input = evaluation.input
        val mutation = result.mutation
        val songName = LyriconDataBridge.currentSongName
        val ownerPackage = (owner as? IslandRenderPolicy.OwnerEvidence.Media)?.packageName
        val state = listOf(
            owner,
            songName,
            input.lyricPackageName,
            input.hasManagedText,
            input.enabled,
            input.playbackActive,
            input.pauseBehavior,
            evaluation.decision,
            evaluation.reason
        ).joinToString("|")

        HookLogger.dState(
            stateId = DECISION_LOG_STATE_ID,
            tag = TAG,
            state = state
        ) {
            "超级岛歌词注入判定: song=${songName ?: "<none>"}, " +
                    "target=$target, owner=${ownerPackage ?: owner}, " +
                    "lyricPackage=${input.lyricPackageName ?: "<none>"}, " +
                    "hasManagedText=${input.hasManagedText}, " +
                    "enabled=${input.enabled}, playbackActive=${input.playbackActive}, " +
                    "pauseBehavior=${input.pauseBehavior}, decision=${evaluation.decision}, " +
                    "reason=${evaluation.reason}, injectedSlots=${mutation.injectedSlotsPresent}, " +
                    "outcome=${mutation.outcome}, layoutChanged=${mutation.layoutMayHaveChanged}, " +
                    "contentChanged=${mutation.contentChanged}, " +
                    "relayout=${mutation.relayoutRequested}, event=$event, " +
                    "root=${System.identityHashCode(root)}"
        }
    }

    private fun refreshAlbumCoverAfterInjection(result: ReconcileResult) {
        if (!result.isTarget ||
            IslandModificationTargetPolicy.currentScope() !=
            IslandModificationTargetPolicy.Scope.INJECTED_LYRIC
        ) {
            return
        }
        IslandAlbumCoverStyleHooker.refresh()
        IslandMusicWaveColorHooker.refresh()
    }

    private fun targetFor(token: IslandViewRegistry.HostToken): IslandInjectionReconciler.Target {
        return when (token.kind) {
            IslandViewRegistry.HostKind.REAL -> IslandInjectionReconciler.Target.RealRoot
            IslandViewRegistry.HostKind.FAKE ->
                IslandInjectionReconciler.Target.FakeModule(token.moduleType)
        }
    }

    private fun observeHostAttachment(root: ViewGroup) {
        hostAttachmentObserver.observe(root)
    }

    private fun stopObservingHostAttachment(root: ViewGroup) {
        hostAttachmentObserver.stop(root)
    }
}
