// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import android.animation.TimeInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.interpolator.view.animation.FastOutLinearInInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.interpolator.view.animation.LinearOutSlowInInterpolator

/** 起点到终点的取值区间。 */
data class FloatRange(val from: Float, val to: Float) {
    fun isConstant(): Boolean = from == to
}

enum class LyricEasing {
    LINEAR,

    /** 先慢后快，常用于退出。 */
    ACCELERATE,

    /** 先快后慢，常用于进入。 */
    DECELERATE,

    /** 先慢后快再慢。 */
    STANDARD,

    /** 先快后慢，末段更明显（Quint Out）。 */
    STRONG_DECELERATE,

    /** 过冲回弹，强度由 tension 决定。 */
    OVERSHOOT;

    fun create(tension: Float): TimeInterpolator = when (this) {
        LINEAR -> LinearInterpolator()
        ACCELERATE -> FastOutLinearInInterpolator()
        DECELERATE -> LinearOutSlowInInterpolator()
        STANDARD -> FastOutSlowInInterpolator()
        STRONG_DECELERATE -> TimeInterpolator { t ->
            val r = 1f - t
            1f - r * r * r * r * r
        }

        OVERSHOOT -> OvershootInterpolator(tension)
    }

    companion object {
        fun parse(name: String?): LyricEasing? = entries.firstOrNull { it.name == name }
    }
}

/**
 * 一个阶段（退出或进入）的动画参数。
 *
 * 位移使用目标 View 宽/高的比例；pivot 使用宽/高的比例；旋转单位为度。
 * 所有取值经过 [clamped] 夹紧到 [Limits] 范围内。
 */
data class LyricAnimPhase(
    val durationMs: Int = 300,
    val delayMs: Int = 0,
    val easing: LyricEasing = LyricEasing.STANDARD,
    val tension: Float = 1.6f,
    val alpha: FloatRange = FloatRange(1f, 1f),
    val translationX: FloatRange = FloatRange(0f, 0f),
    val translationY: FloatRange = FloatRange(0f, 0f),
    val scaleX: FloatRange = FloatRange(1f, 1f),
    val scaleY: FloatRange = FloatRange(1f, 1f),
    val rotation: FloatRange = FloatRange(0f, 0f),
    val rotationX: FloatRange = FloatRange(0f, 0f),
    val rotationY: FloatRange = FloatRange(0f, 0f),
    val pivotX: Float = 0.5f,
    val pivotY: Float = 0.5f
) {
    fun clamped(): LyricAnimPhase = copy(
        durationMs = durationMs.coerceIn(Limits.DURATION_MIN, Limits.DURATION_MAX),
        delayMs = delayMs.coerceIn(Limits.DELAY_MIN, Limits.DELAY_MAX),
        tension = tension.sane().coerceIn(Limits.TENSION_MIN, Limits.TENSION_MAX),
        alpha = alpha.clamp(Limits.ALPHA_MIN, Limits.ALPHA_MAX),
        translationX = translationX.clamp(Limits.TRANSLATION_MIN, Limits.TRANSLATION_MAX),
        translationY = translationY.clamp(Limits.TRANSLATION_MIN, Limits.TRANSLATION_MAX),
        scaleX = scaleX.clamp(Limits.SCALE_MIN, Limits.SCALE_MAX),
        scaleY = scaleY.clamp(Limits.SCALE_MIN, Limits.SCALE_MAX),
        rotation = rotation.clamp(Limits.ROTATION_MIN, Limits.ROTATION_MAX),
        rotationX = rotationX.clamp(Limits.ROTATION_MIN, Limits.ROTATION_MAX),
        rotationY = rotationY.clamp(Limits.ROTATION_MIN, Limits.ROTATION_MAX),
        pivotX = pivotX.sane(0.5f).coerceIn(Limits.PIVOT_MIN, Limits.PIVOT_MAX),
        pivotY = pivotY.sane(0.5f).coerceIn(Limits.PIVOT_MIN, Limits.PIVOT_MAX)
    )

    /** 按速度倍率缩放时长与延迟（rate 为百分数，100 表示原速）。 */
    fun scaledForSpeed(speedRatePercent: Int): LyricAnimPhase {
        if (speedRatePercent == 100 || speedRatePercent <= 0) return this
        return copy(
            durationMs = (durationMs * 100L / speedRatePercent).toInt().coerceAtLeast(1),
            delayMs = (delayMs * 100L / speedRatePercent).toInt()
        )
    }

    object Limits {
        const val DURATION_MIN = 50
        const val DURATION_MAX = 2000
        const val DELAY_MIN = 0
        const val DELAY_MAX = 1000
        const val TENSION_MIN = 0f
        const val TENSION_MAX = 5f
        const val ALPHA_MIN = 0f
        const val ALPHA_MAX = 1f
        const val TRANSLATION_MIN = -1f
        const val TRANSLATION_MAX = 1f
        const val SCALE_MIN = 0f
        const val SCALE_MAX = 3f
        const val ROTATION_MIN = -720f
        const val ROTATION_MAX = 720f
        const val PIVOT_MIN = 0f
        const val PIVOT_MAX = 1f
    }
}

/** 一套完整的歌词切换动画：先播放 [out]，提交内容，再播放 [into]。 */
data class LyricAnimSpec(
    val id: String,
    val name: String,
    val out: LyricAnimPhase,
    val into: LyricAnimPhase
) {
    fun clamped(): LyricAnimSpec = copy(out = out.clamped(), into = into.clamped())

    /** 用于变更检测的轻量签名。 */
    val signature: String get() = "$id|$out|$into"
}

private fun Float.sane(fallback: Float = 0f): Float = if (isNaN() || isInfinite()) fallback else this

private fun FloatRange.clamp(min: Float, max: Float): FloatRange =
    FloatRange(from.sane().coerceIn(min, max), to.sane().coerceIn(min, max))
