// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.utils

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import kotlin.math.abs

internal class CoverRotationController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val viewBindings = WeakHashMap<ImageView, ViewBinding>()
    private val groups = WeakHashMap<Any, GroupState>()

    private val attachStateListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            val imageView = view as? ImageView ?: return
            val binding = viewBindings[imageView] ?: return
            ensureGlobalLayoutListener(imageView, binding)
            imageView.rotation = binding.group.currentAngle
            syncGroupVisibilityAndPlayback(binding.group)
        }

        override fun onViewDetachedFromWindow(view: View) {
            val imageView = view as? ImageView ?: return
            val binding = viewBindings[imageView] ?: return
            detachGlobalLayoutListener(imageView, binding)
            detachPreDrawListener(imageView, binding)
            val group = binding.group
            if (!hasAnyShownView(group, excluding = imageView)) {
                if (!group.playbackActive) {
                    stopGroupAnimators(group, resetRotation = true)
                } else {
                    pauseGroup(group)
                }
            }
        }
    }

    fun isEmpty(): Boolean = viewBindings.isEmpty()

    fun attach(
        view: ImageView,
        playbackActive: Boolean,
        deferStartMs: Long = 0L,
        groupKey: Any? = null
    ) {
        runOnMain {
            val resolvedKey = groupKey ?: view
            val existingBinding = viewBindings[view]
            if (existingBinding != null && existingBinding.groupKeyRef.get() !== resolvedKey) {
                detachOnMain(view)
            }

            val group = groups.getOrPut(resolvedKey) { GroupState() }
            val isNewView = !viewBindings.containsKey(view)
            if (isNewView) {
                view.addOnAttachStateChangeListener(attachStateListener)
                val weakView = WeakReference(view)
                val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
                    val target = weakView.get() ?: return@OnGlobalLayoutListener
                    val currentBinding = viewBindings[target] ?: return@OnGlobalLayoutListener
                    syncGroupVisibilityAndPlayback(currentBinding.group)
                }
                val binding = ViewBinding(
                    groupKeyRef = WeakReference(resolvedKey),
                    group = group,
                    globalLayoutListener = layoutListener
                )
                if (view.isAttachedToWindow) {
                    ensureGlobalLayoutListener(view, binding)
                }
                viewBindings[view] = binding
                group.views[view] = Unit
                view.rotation = group.currentAngle
            } else if (group.playbackActive == playbackActive) {
                val alreadyInSteadyState = if (playbackActive) {
                    group.deferred || group.animator?.let { it.isStarted && it.isRunning && !it.isPaused } == true
                } else {
                    group.animator == null && group.resetAnimator == null
                }
                if (alreadyInSteadyState) return@runOnMain
            }

            updateGroupPlaybackState(group, playbackActive, deferStartMs)
        }
    }

    fun setAllPlaybackActive(playbackActive: Boolean) {
        runOnMain {
            groups.values.toList().forEach { group ->
                updateGroupPlaybackState(group, playbackActive, deferStartMs = 0L)
            }
        }
    }

    fun detach(view: ImageView) {
        runOnMain {
            detachOnMain(view)
        }
    }

    fun cleanup() {
        runOnMain {
            viewBindings.toList().forEach { (view, binding) ->
                detachViewListeners(view, binding)
                view.rotation = 0f
            }
            viewBindings.clear()
            groups.values.toList().forEach { group ->
                clearDeferredStart(group)
                stopGroupAnimators(group, resetRotation = true)
                group.views.clear()
            }
            groups.clear()
        }
    }

    private fun detachOnMain(view: ImageView) {
        val binding = viewBindings.remove(view) ?: return
        detachViewListeners(view, binding)
        view.rotation = 0f
        val group = binding.group
        group.views.remove(view)
        if (group.views.isEmpty()) {
            clearDeferredStart(group)
            stopGroupAnimators(group, resetRotation = true)
            binding.groupKeyRef.get()?.let { groups.remove(it) }
        } else {
            syncGroupVisibilityAndPlayback(group)
        }
    }

    private fun detachViewListeners(view: ImageView, binding: ViewBinding) {
        view.removeOnAttachStateChangeListener(attachStateListener)
        detachGlobalLayoutListener(view, binding)
        detachPreDrawListener(view, binding)
    }

    private fun ensureGlobalLayoutListener(view: ImageView, binding: ViewBinding) {
        val listener = binding.globalLayoutListener ?: return
        val observer = view.viewTreeObserver.takeIf { it.isAlive } ?: return
        observer.removeOnGlobalLayoutListener(listener)
        observer.addOnGlobalLayoutListener(listener)
    }

    private fun detachGlobalLayoutListener(view: ImageView, binding: ViewBinding) {
        val listener = binding.globalLayoutListener ?: return
        view.viewTreeObserver.takeIf { it.isAlive }?.removeOnGlobalLayoutListener(listener)
    }

    private fun attachPreDrawListenersForResume(group: GroupState) {
        group.views.keys.forEach { view ->
            if (!view.isAttachedToWindow) return@forEach
            val binding = viewBindings[view] ?: return@forEach
            if (binding.preDrawListener != null) return@forEach
            val observer = view.viewTreeObserver.takeIf { it.isAlive } ?: return@forEach
            val weakView = WeakReference(view)
            val preDrawListener = ViewTreeObserver.OnPreDrawListener {
                val target = weakView.get() ?: return@OnPreDrawListener true
                val currentBinding = viewBindings[target] ?: return@OnPreDrawListener true
                if (hasAnyShownView(currentBinding.group)) {
                    syncGroupVisibilityAndPlayback(currentBinding.group)
                }
                true
            }
            binding.preDrawListener = preDrawListener
            observer.addOnPreDrawListener(preDrawListener)
        }
    }

    private fun detachPreDrawListeners(group: GroupState) {
        group.views.keys.forEach { view ->
            val binding = viewBindings[view] ?: return@forEach
            detachPreDrawListener(view, binding)
        }
    }

    private fun detachPreDrawListener(view: ImageView, binding: ViewBinding) {
        val listener = binding.preDrawListener ?: return
        binding.preDrawListener = null
        view.viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(listener)
    }

    private fun updateGroupPlaybackState(
        group: GroupState,
        playbackActive: Boolean,
        deferStartMs: Long
    ) {
        val wasPlaying = group.playbackActive
        group.playbackActive = playbackActive
        if (playbackActive) {
            cancelResetAnimator(group)
            if (deferStartMs > 0L && group.animator == null) {
                scheduleDeferredStart(group, deferStartMs)
            } else {
                clearDeferredStart(group)
                syncGroupVisibilityAndPlayback(group)
            }
        } else {
            clearDeferredStart(group)
            stopAndResetGroupToZero(group, animate = wasPlaying && hasAnyShownView(group))
        }
    }

    private fun scheduleDeferredStart(group: GroupState, delayMs: Long) {
        clearDeferredStart(group)
        group.deferred = true
        val runnable = Runnable {
            group.deferred = false
            group.deferredRunnable = null
            syncGroupVisibilityAndPlayback(group)
        }
        group.deferredRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun clearDeferredStart(group: GroupState) {
        group.deferredRunnable?.let { mainHandler.removeCallbacks(it) }
        group.deferredRunnable = null
        group.deferred = false
    }

    private fun syncGroupVisibilityAndPlayback(group: GroupState) {
        if (!group.playbackActive) {
            detachPreDrawListeners(group)
            pauseGroup(group)
            return
        }
        if (group.deferred) return
        if (!hasAnyShownView(group)) {
            pauseGroup(group)
            attachPreDrawListenersForResume(group)
            return
        }
        detachPreDrawListeners(group)
        startGroupIfNeeded(group)
    }

    private fun startGroupIfNeeded(group: GroupState) {
        if (!group.playbackActive || group.deferred || !hasAnyShownView(group)) return
        cancelResetAnimator(group)

        group.animator?.let { animator ->
            if (animator.isStarted && animator.isRunning) {
                if (animator.isPaused) animator.resume()
                return
            }
            animator.cancel()
            group.animator = null
        }
        val startAngle = normalizeAngle(group.currentAngle)
        val animator = ValueAnimator.ofFloat(startAngle, startAngle + 360f).apply {
            duration = ROTATION_DURATION_MS
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener { anim ->
                if (group.animator !== anim || !group.playbackActive) {
                    anim.cancel()
                    return@addUpdateListener
                }
                if (!hasAnyShownView(group)) {
                    pauseGroup(group)
                    attachPreDrawListenersForResume(group)
                    return@addUpdateListener
                }
                applyAngleToGroup(group, normalizeAngle(anim.animatedValue as Float))
            }
        }
        group.animator = animator
        animator.start()
    }

    private fun pauseGroup(group: GroupState) {
        group.animator?.takeIf { it.isStarted && !it.isPaused }?.pause()
    }

    private fun stopAndResetGroupToZero(group: GroupState, animate: Boolean) {
        val runningAnimator = group.animator
        group.animator = null
        runningAnimator?.cancel()
        cancelResetAnimator(group)

        val current = normalizeAngle(group.currentAngle)
        if (!animate || current < 1f || current > 359f) {
            applyAngleToGroup(group, 0f)
            return
        }
        val target = if (current > 180f) 360f else 0f
        val delta = abs(target - current)
        val durationMs = (RESET_MIN_DURATION_MS + (delta / 180f) * (RESET_MAX_DURATION_MS - RESET_MIN_DURATION_MS))
            .toLong()
            .coerceIn(RESET_MIN_DURATION_MS, RESET_MAX_DURATION_MS)
        applyAngleToGroup(group, current)
        val resetAnimator = ValueAnimator.ofFloat(current, target).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                if (group.resetAnimator !== anim || group.playbackActive) {
                    anim.cancel()
                    return@addUpdateListener
                }
                applyAngleToGroup(group, normalizeAngle(anim.animatedValue as Float))
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (group.resetAnimator === animation) {
                        group.resetAnimator = null
                        if (!group.playbackActive) {
                            applyAngleToGroup(group, 0f)
                        }
                    }
                }
            })
        }
        group.resetAnimator = resetAnimator
        resetAnimator.start()
    }

    private fun cancelResetAnimator(group: GroupState) {
        val running = group.resetAnimator
        group.resetAnimator = null
        running?.cancel()
    }

    private fun stopGroupAnimators(group: GroupState, resetRotation: Boolean) {
        val running = group.animator
        group.animator = null
        running?.cancel()
        cancelResetAnimator(group)
        if (resetRotation) {
            applyAngleToGroup(group, 0f)
        }
    }

    private fun applyAngleToGroup(group: GroupState, angle: Float) {
        group.currentAngle = angle
        group.views.keys.forEach { view ->
            view.rotation = angle
        }
    }

    private fun hasAnyShownView(group: GroupState, excluding: ImageView? = null): Boolean {
        return group.views.keys.any { it !== excluding && it.isAttachedToWindow && it.isShown }
    }

    private fun normalizeAngle(angle: Float): Float {
        val mod = angle % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    private class GroupState {
        val views = WeakHashMap<ImageView, Unit>()
        var currentAngle: Float = 0f
        var playbackActive: Boolean = false
        var deferred: Boolean = false
        var deferredRunnable: Runnable? = null
        var animator: ValueAnimator? = null
        var resetAnimator: ValueAnimator? = null
    }

    private class ViewBinding(
        val groupKeyRef: WeakReference<Any>,
        val group: GroupState,
        val globalLayoutListener: ViewTreeObserver.OnGlobalLayoutListener?,
        var preDrawListener: ViewTreeObserver.OnPreDrawListener? = null
    )

    companion object {
        private const val ROTATION_DURATION_MS = 20_000L
        private const val RESET_MIN_DURATION_MS = 180L
        private const val RESET_MAX_DURATION_MS = 320L
    }
}
