// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.View
import androidx.core.view.OneShotPreDrawListener
import androidx.core.view.doOnPreDraw

/**
 * 歌词内容切换动画：先播放退出阶段，提交内容后再播放进入阶段。
 * [switchContent] 的退出阶段为空时跳过退出，提交后直接播放进入阶段。
 *
 * 并发语义：每次切换持有独立 token；取消、重入或 View 被 detach 后，
 * 迟到的回调不会提交旧内容，也不会污染新动画的状态。
 */
object LyricSwitchAnimator {

    private const val KEY_ANIM_LOCK = 0x7F_114514
    private const val KEY_ANIM_HANDLE = 0x7F_191981
    private const val KEY_CAMERA_DISTANCE = 0x7F_191982

    private fun resetView(target: View) {
        target.alpha = 1f
        target.translationX = 0f
        target.translationY = 0f
        target.scaleX = 1f
        target.scaleY = 1f
        target.rotation = 0f
        target.rotationX = 0f
        target.rotationY = 0f
        (target.getTag(KEY_CAMERA_DISTANCE) as? Float)?.let {
            target.cameraDistance = it
            target.setTag(KEY_CAMERA_DISTANCE, null)
        }
    }

    private fun play(
        target: View,
        phase: LyricAnimPhase,
        listener: Animator.AnimatorListener
    ): AnimatorSet {
        resetView(target)
        val width = target.width.toFloat()
        val height = target.height.toFloat()
        target.pivotX = width * phase.pivotX
        target.pivotY = height * phase.pivotY
        if (!phase.rotationX.isConstant() || !phase.rotationY.isConstant() ||
            phase.rotationX.from != 0f || phase.rotationY.from != 0f
        ) {
            // 翻转时拉远相机，避免透视变形过大
            if (target.getTag(KEY_CAMERA_DISTANCE) == null) {
                target.setTag(KEY_CAMERA_DISTANCE, target.cameraDistance)
            }
            target.cameraDistance = maxOf(width, height, 1f) * 12f
        }

        val animators = ArrayList<Animator>(8)
        fun add(property: android.util.Property<View, Float>, range: FloatRange, scale: Float = 1f) {
            val from = range.from * scale
            val to = range.to * scale
            // 先应用起点，保证延迟期间显示的就是起始状态
            property.set(target, from)
            if (from != to) animators += ObjectAnimator.ofFloat(target, property, from, to)
        }
        add(View.ALPHA, phase.alpha)
        add(View.TRANSLATION_X, phase.translationX, width)
        add(View.TRANSLATION_Y, phase.translationY, height)
        add(View.SCALE_X, phase.scaleX)
        add(View.SCALE_Y, phase.scaleY)
        add(View.ROTATION, phase.rotation)
        add(View.ROTATION_X, phase.rotationX)
        add(View.ROTATION_Y, phase.rotationY)

        return AnimatorSet().apply {
            if (animators.isEmpty()) {
                // 没有任何属性变化时，用占位动画保证时长与回调语义不变
                playTogether(ObjectAnimator.ofFloat(target, View.ALPHA, target.alpha, target.alpha))
            } else {
                playTogether(animators)
            }
            duration = phase.durationMs.toLong()
            startDelay = phase.delayMs.toLong()
            interpolator = phase.easing.create(phase.tension)
            addListener(listener)
            start()
        }
    }

    private class Transition(val onFinished: (() -> Unit)?) {
        var preDraw: OneShotPreDrawListener? = null
    }

    fun <T : View> switchContent(
        target: T,
        outPhase: LyricAnimPhase?,
        inPhase: LyricAnimPhase,
        onFinished: (() -> Unit)? = null,
        waitForLayout: Boolean = false,
        action: (T) -> Unit
    ) {
        cancelAnimation(target)
        if (target.parent == null || !target.isAttachedToWindow) {
            action(target)
            onFinished?.invoke()
            return
        }
        val token = Transition(onFinished)
        target.setTag(KEY_ANIM_LOCK, token)

        fun enter() {
            if (target.getTag(KEY_ANIM_LOCK) !== token) return
            if (!target.isAttachedToWindow) {
                cancelAnimation(target)
                return
            }

            val inHandle = play(target, inPhase, object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (target.getTag(KEY_ANIM_LOCK) === token) {
                        target.setTag(KEY_ANIM_LOCK, null)
                        target.setTag(KEY_ANIM_HANDLE, null)
                        token.onFinished?.invoke()
                    }
                }
            })

            if (target.getTag(KEY_ANIM_LOCK) === token) {
                target.setTag(KEY_ANIM_HANDLE, inHandle)
            }
        }

        fun commitAndEnter() {
            if (!target.isAttachedToWindow) {
                cancelAnimation(target)
                return
            }
            target.setTag(KEY_ANIM_HANDLE, null)
            action(target)
            if (target.getTag(KEY_ANIM_LOCK) !== token) return
            if (!target.isAttachedToWindow) {
                cancelAnimation(target)
                return
            }
            if (waitForLayout) {
                // Enter transforms depend on the newly measured viewport.
                target.alpha = 0f
                token.preDraw = target.doOnPreDraw {
                    token.preDraw = null
                    enter()
                }
                target.invalidate()
            } else {
                enter()
            }
        }

        if (outPhase == null) {
            commitAndEnter()
            return
        }

        val outHandle = play(target, outPhase, object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
                if (target.getTag(KEY_ANIM_LOCK) === token) {
                    target.setTag(KEY_ANIM_LOCK, null)
                    target.setTag(KEY_ANIM_HANDLE, null)
                    resetView(target)
                    token.onFinished?.invoke()
                }
            }

            override fun onAnimationEnd(animation: Animator) {
                if (target.getTag(KEY_ANIM_LOCK) !== token) return
                commitAndEnter()
            }
        })

        if (target.getTag(KEY_ANIM_LOCK) === token) {
            target.setTag(KEY_ANIM_HANDLE, outHandle)
        }
    }

    fun cancelAnimation(target: View) {
        val token = target.getTag(KEY_ANIM_LOCK) as? Transition
        val handle = target.getTag(KEY_ANIM_HANDLE) as? Animator
        // Retire callbacks before cancel(), which may synchronously dispatch cancel/end.
        target.setTag(KEY_ANIM_LOCK, null)
        target.setTag(KEY_ANIM_HANDLE, null)
        token?.preDraw?.removeListener()
        handle?.cancel()
        if (token != null || handle != null) resetView(target)
        token?.onFinished?.invoke()
    }
}
