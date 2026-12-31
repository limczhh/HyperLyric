// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.presentation

import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.policy.IslandModificationTargetPolicy
import com.lidesheng.hyperlyric.root.presentation.LyricPresentationScheduler

/**
 * Builds the policy input from the current root-side presentation state.
 *
 * The policy itself remains pure in [IslandRenderPolicy]. This evaluator owns only the bridge
 * between live preferences/lyric state and that policy, keeping lifecycle reconciliation out of
 * the decision path.
 */
internal class IslandPresentationDecisionEvaluator(
    private val presentationState: IslandPresentationState
) {
    fun ownerEvidence(data: Any?): IslandRenderPolicy.OwnerEvidence {
        val target = IslandModificationTargetPolicy.resolve(data)
        return when (target.mediaState) {
            IslandModificationTargetPolicy.MediaState.MEDIA -> {
                IslandRenderPolicy.OwnerEvidence.Media(
                    target.mediaInfo?.packageName.orEmpty()
                )
            }

            IslandModificationTargetPolicy.MediaState.PENDING -> {
                IslandRenderPolicy.OwnerEvidence.Pending
            }

            IslandModificationTargetPolicy.MediaState.NOT_MEDIA -> {
                IslandRenderPolicy.OwnerEvidence.NotMedia
            }
        }
    }

    fun isCurrentLyricOwner(mediaInfo: IslandProbeUtils.MediaIslandInfo): Boolean {
        return IslandModificationTargetPolicy.isCurrentLyricOwner(mediaInfo)
    }

    /**
     * Long press remains bound to the current lyric island while playback is paused. The
     * presentation policy may suppress injected views after a pause, but it must not make the
     * still-visible native island lose its drag-share or playback-toggle action.
     */
    fun isCurrentLyricLongPressTarget(data: Any?): Boolean {
        if (!IslandProbeUtils.isSuperIslandEnabled()) return false
        return IslandModificationTargetPolicy.isCurrentLyricPresentationTarget(data)
    }

    fun shouldRenderInjectedIsland(): Boolean {
        return IslandRenderPolicy.isPresentationAllowed(
            enabled = IslandProbeUtils.isSuperIslandEnabled(),
            playbackActive = presentationState.isPlaybackActive(),
            pauseBehavior = currentPauseBehavior()
        )
    }

    fun evaluate(owner: IslandRenderPolicy.OwnerEvidence): IslandRenderPolicy.Decision {
        return evaluateDetailed(owner).decision
    }

    fun evaluateDetailed(owner: IslandRenderPolicy.OwnerEvidence): IslandRenderPolicy.Evaluation {
        val presentation = LyricPresentationScheduler.snapshot()
        val input = IslandRenderPolicy.Input(
            owner = owner,
            lyricPackageName = LyriconDataBridge.currentLyricPackageName,
            hasManagedText = presentation.hasLyrics || presentation.hasMusicInfo,
            enabled = IslandProbeUtils.isSuperIslandEnabled(),
            playbackActive = presentationState.isPlaybackActive(),
            pauseBehavior = currentPauseBehavior()
        )
        return IslandRenderPolicy.evaluateDetailed(input)
    }

    private fun currentPauseBehavior(): Int {
        return HookRuntimeContext.prefs?.getInt(
            RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE,
            RootConstants.DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE
        ) ?: RootConstants.DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE
    }
}
