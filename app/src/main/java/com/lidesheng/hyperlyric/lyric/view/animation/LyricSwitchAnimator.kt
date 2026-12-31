// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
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

    private const val NEXT_LINE_PROMOTION_DURATION_MS = 320L

    internal data class NextLinePromotionGeometry(
        val mainPivotX: Float,
        val mainPivotY: Float,
        val mainTargetTranslationY: Float,
        val mainExitScale: Float,
        val pivotX: Float,
        val pivotY: Float,
        val targetTranslationX: Float,
        val targetTranslationY: Float,
        val targetScale: Float,
        val incomingStartOffsetY: Float
    )

    /**
     * 计算双行歌词“副行推动主行”的对齐锚点与协同位移：
     * - 靠左对齐或超宽溢出：锚点钉在文本左边缘；
     * - 居中对齐（未溢出）：锚点钉在文本水平中心；
     * - 靠右对齐（未溢出）：锚点钉在文本右边缘；
     * - 主副行使用完全一致的垂直推升距离（按基线对齐）与缓动曲线，像音乐播放器歌词列表一样整体上推。
     */
    internal fun resolveNextLinePromotionGeometry(
        mainLeft: Int,
        mainTop: Int,
        mainAvailableWidth: Float,
        mainTextSize: Float,
        mainBaselineInView: Float,
        currentMainTextWidth: Float,
        currentMainTextStartX: Float,
        currentMainAlignRight: Boolean,
        currentMainAlignCenter: Boolean,
        targetMainTextWidth: Float,
        targetMainTextStartX: Float,
        targetMainAlignRight: Boolean,
        targetMainAlignCenter: Boolean,
        secondaryLeft: Int,
        secondaryTop: Int,
        secondaryTextSize: Float,
        secondaryBaselineInView: Float,
        secondaryTextWidth: Float,
        secondaryTextStartX: Float
    ): NextLinePromotionGeometry {
        val targetScale = if (secondaryTextSize > 0f) {
            (mainTextSize / secondaryTextSize).coerceIn(0.5f, 2f)
        } else {
            1f
        }
        val currentMainOverflows = currentMainTextWidth >= mainAvailableWidth
        val mainAnchorFraction = when {
            !currentMainOverflows && currentMainAlignRight -> 1f
            !currentMainOverflows && currentMainAlignCenter -> 0.5f
            else -> 0f
        }
        val mainPivotX = currentMainTextStartX + currentMainTextWidth * mainAnchorFraction
        val mainExitScale = (1f / targetScale).coerceIn(0.85f, 1f)

        val targetOverflows = targetMainTextWidth >= mainAvailableWidth
        val anchorFraction = when {
            !targetOverflows && targetMainAlignRight -> 1f
            !targetOverflows && targetMainAlignCenter -> 0.5f
            else -> 0f
        }
        val secondaryAnchorX = secondaryTextStartX + secondaryTextWidth * anchorFraction
        val targetMainAnchorX = targetMainTextStartX + targetMainTextWidth * anchorFraction
        val targetTranslationX = (mainLeft - secondaryLeft).toFloat() +
                targetMainAnchorX - secondaryAnchorX
        val targetTranslationY = (mainTop + mainBaselineInView) -
                (secondaryTop + secondaryBaselineInView * targetScale)
        return NextLinePromotionGeometry(
            mainPivotX = mainPivotX,
            mainPivotY = 0f,
            mainTargetTranslationY = targetTranslationY,
            mainExitScale = mainExitScale,
            pivotX = secondaryAnchorX,
            pivotY = 0f,
            targetTranslationX = targetTranslationX,
            targetTranslationY = targetTranslationY,
            targetScale = targetScale,
            incomingStartOffsetY = (-targetTranslationY).coerceAtLeast(0f)
        )
    }

    private class Transition(
        val onFinished: (() -> Unit)?,
        val primaryView: View? = null,
        val secondaryView: View? = null
    ) {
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

    /**
     * 双行歌词“聚焦两行的完整歌词列表滚动”动画（固定节奏，不随单行切换动画速度倍率缩放）：
     * - 旧主行 [main]、当前副行 [secondary]、以及即将进入视口底部的下一句预览三行共用同一行距与同一
     *   STANDARD 曲线同步上推，不等待分阶段、不撞车、无空窗；
     * - [main] 推出顶部时同步淡出并沿对齐锚点轻微收小；
     * - [secondary] 推入主行槽位时沿对齐锚点平滑放大到主行字号；
     * - 下一句预览通过 [onIncomingProgress] 在同一帧时钟下从底部 `+rowPitch` 同步滑入并淡入。
     */
    internal fun promoteNextLine(
        main: View,
        secondary: View,
        geometry: NextLinePromotionGeometry,
        durationMs: Long = NEXT_LINE_PROMOTION_DURATION_MS,
        onIncomingProgress: ((translationY: Float, alpha: Float) -> Unit)? = null,
        onCommit: () -> Unit
    ) {
        cancelAnimation(main)
        cancelAnimation(secondary)
        if (!main.isAttachedToWindow || !secondary.isAttachedToWindow) {
            onCommit()
            return
        }

        val token = Transition(onFinished = null, primaryView = main, secondaryView = secondary)
        main.setTag(KEY_ANIM_LOCK, token)
        secondary.setTag(KEY_ANIM_LOCK, token)
        resetView(main)
        resetView(secondary)

        main.pivotX = geometry.mainPivotX
        main.pivotY = geometry.mainPivotY
        secondary.pivotX = geometry.pivotX
        secondary.pivotY = geometry.pivotY

        val pushInterpolator = LyricEasing.STANDARD.create(1.6f)
        val fadeInterpolator = LyricEasing.DECELERATE.create(1.6f)

        val animators = ArrayList<Animator>(8)
        animators += ObjectAnimator.ofFloat(main, View.ALPHA, 1f, 0f).apply {
            interpolator = fadeInterpolator
        }
        animators += ObjectAnimator.ofFloat(
            main,
            View.TRANSLATION_Y,
            0f,
            geometry.mainTargetTranslationY
        ).apply {
            interpolator = pushInterpolator
        }
        if (geometry.mainExitScale != 1f) {
            animators += ObjectAnimator.ofFloat(
                main,
                View.SCALE_X,
                1f,
                geometry.mainExitScale
            ).apply {
                interpolator = pushInterpolator
            }
            animators += ObjectAnimator.ofFloat(
                main,
                View.SCALE_Y,
                1f,
                geometry.mainExitScale
            ).apply {
                interpolator = pushInterpolator
            }
        }
        animators += ObjectAnimator.ofFloat(
            secondary,
            View.TRANSLATION_Y,
            0f,
            geometry.targetTranslationY
        ).apply {
            interpolator = pushInterpolator
        }
        if (geometry.targetTranslationX != 0f) {
            animators += ObjectAnimator.ofFloat(
                secondary,
                View.TRANSLATION_X,
                0f,
                geometry.targetTranslationX
            ).apply {
                interpolator = pushInterpolator
            }
        }
        if (geometry.targetScale != 1f) {
            animators += ObjectAnimator.ofFloat(
                secondary,
                View.SCALE_X,
                1f,
                geometry.targetScale
            ).apply {
                interpolator = pushInterpolator
            }
            animators += ObjectAnimator.ofFloat(
                secondary,
                View.SCALE_Y,
                1f,
                geometry.targetScale
            ).apply {
                interpolator = pushInterpolator
            }
        }

        if (onIncomingProgress != null) {
            animators += ValueAnimator.ofFloat(0f, 1f).apply {
                interpolator = pushInterpolator
                addUpdateListener { anim ->
                    if (main.getTag(KEY_ANIM_LOCK) !== token) return@addUpdateListener
                    val progress = (anim.animatedValue as Float).coerceIn(0f, 1f)
                    onIncomingProgress(
                        geometry.incomingStartOffsetY * (1f - progress),
                        progress
                    )
                }
            }
        }

        val handle = AnimatorSet().apply {
            playTogether(animators)
            duration = durationMs
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    if (main.getTag(KEY_ANIM_LOCK) === token) {
                        main.setTag(KEY_ANIM_LOCK, null)
                        main.setTag(KEY_ANIM_HANDLE, null)
                        resetView(main)
                    }
                    if (secondary.getTag(KEY_ANIM_LOCK) === token) {
                        secondary.setTag(KEY_ANIM_LOCK, null)
                        secondary.setTag(KEY_ANIM_HANDLE, null)
                        resetView(secondary)
                    }
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (main.getTag(KEY_ANIM_LOCK) !== token ||
                        secondary.getTag(KEY_ANIM_LOCK) !== token
                    ) return
                    main.setTag(KEY_ANIM_LOCK, null)
                    main.setTag(KEY_ANIM_HANDLE, null)
                    secondary.setTag(KEY_ANIM_LOCK, null)
                    secondary.setTag(KEY_ANIM_HANDLE, null)
                    resetView(main)
                    resetView(secondary)
                    if (!main.isAttachedToWindow || !secondary.isAttachedToWindow) return
                    onCommit()
                }
            })
            start()
        }

        if (main.getTag(KEY_ANIM_LOCK) === token) {
            main.setTag(KEY_ANIM_HANDLE, handle)
        }
        if (secondary.getTag(KEY_ANIM_LOCK) === token) {
            secondary.setTag(KEY_ANIM_HANDLE, handle)
        }
    }

    fun cancelAnimation(target: View) {
        val token = target.getTag(KEY_ANIM_LOCK) as? Transition
        val handle = target.getTag(KEY_ANIM_HANDLE) as? Animator
        // Retire callbacks before cancel(), which may synchronously dispatch cancel/end.
        target.setTag(KEY_ANIM_LOCK, null)
        target.setTag(KEY_ANIM_HANDLE, null)
        val peer = when {
            token == null -> null
            token.primaryView === target -> token.secondaryView
            token.secondaryView === target -> token.primaryView
            else -> null
        }
        if (peer != null && peer.getTag(KEY_ANIM_LOCK) === token) {
            peer.setTag(KEY_ANIM_LOCK, null)
            peer.setTag(KEY_ANIM_HANDLE, null)
        }
        token?.preDraw?.removeListener()
        handle?.cancel()
        if (token != null || handle != null) resetView(target)
        if (peer != null) resetView(peer)
        token?.onFinished?.invoke()
    }
}
