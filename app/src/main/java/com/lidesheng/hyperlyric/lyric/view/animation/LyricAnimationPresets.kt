// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

/**
 * 内置歌词切换动画预设。每个预设只是一组特定参数的 [LyricAnimSpec]。
 *
 * 预设 id 会写入偏好，请勿随意改名；未知 id 一律回退到 [DEFAULT_ID]。
 */
object LyricAnimationPresets {
    const val DEFAULT_ID = "fade"

    private const val OUT_DURATION = 250
    private const val IN_DURATION = 400
    private const val SHIFT = 0.25f

    private fun out(
        alpha: FloatRange = FloatRange(1f, 0f),
        x: FloatRange = FloatRange(0f, 0f),
        y: FloatRange = FloatRange(0f, 0f),
        scale: FloatRange = FloatRange(1f, 1f)
    ) = LyricAnimPhase(
        durationMs = OUT_DURATION,
        easing = LyricEasing.ACCELERATE,
        alpha = alpha,
        translationX = x,
        translationY = y,
        scaleX = scale,
        scaleY = scale
    )

    private fun into(
        x: FloatRange = FloatRange(0f, 0f),
        y: FloatRange = FloatRange(0f, 0f),
        scale: FloatRange = FloatRange(1f, 1f),
        durationMs: Int = IN_DURATION,
        easing: LyricEasing = LyricEasing.STANDARD,
        tension: Float = 1.6f
    ) = LyricAnimPhase(
        durationMs = durationMs,
        easing = easing,
        tension = tension,
        alpha = FloatRange(0f, 1f),
        translationX = x,
        translationY = y,
        scaleX = scale,
        scaleY = scale
    )

    private fun shift(from: Float) = FloatRange(from, 0f)
    private fun leave(to: Float) = FloatRange(0f, to)

    /** 展示顺序即下拉顺序。 */
    val all: List<LyricAnimSpec> = listOf(
        LyricAnimSpec("fade", "fade", out(), into()),
        LyricAnimSpec(
            "slide_up", "slide_up",
            out(y = leave(-SHIFT)), into(y = shift(SHIFT))
        ),
        LyricAnimSpec(
            "slide_down", "slide_down",
            out(y = leave(SHIFT)), into(y = shift(-SHIFT))
        ),
        LyricAnimSpec(
            "slide_left", "slide_left",
            out(x = leave(-SHIFT)), into(x = shift(SHIFT))
        ),
        LyricAnimSpec(
            "slide_right", "slide_right",
            out(x = leave(SHIFT)), into(x = shift(-SHIFT))
        ),
        LyricAnimSpec(
            "zoom", "zoom",
            out(scale = FloatRange(1f, 0.9f)), into(scale = FloatRange(0.9f, 1f))
        ),
        LyricAnimSpec(
            "landing", "landing",
            out(x = leave(-SHIFT)),
            into(
                scale = FloatRange(1.2f, 1f),
                durationMs = 600,
                easing = LyricEasing.STRONG_DECELERATE
            )
        ),
        LyricAnimSpec(
            "bounce_up", "bounce_up",
            out(y = leave(-SHIFT)),
            into(
                y = shift(SHIFT),
                durationMs = 500,
                easing = LyricEasing.OVERSHOOT,
                tension = 1.6f
            )
        )
    )

    val ids: List<String> get() = all.map { it.id }

    val Default: LyricAnimSpec get() = all.first { it.id == DEFAULT_ID }

    fun getById(id: String?): LyricAnimSpec? = all.firstOrNull { it.id == id }
}
