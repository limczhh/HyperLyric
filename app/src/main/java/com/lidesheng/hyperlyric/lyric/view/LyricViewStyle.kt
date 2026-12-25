/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package com.lidesheng.hyperlyric.lyric.view

import android.graphics.Color
import android.graphics.Typeface
import com.lidesheng.hyperlyric.lyric.view.line.WordRevealAnimation

data class LyricViewStyle(
    val primary: TextLook = TextLook(),
    val secondary: TextLook = TextLook(size = 14f),
    val highlight: Highlight = Highlight(),
    val secondaryHighlight: Highlight? = null,
    val marquee: Marquee = Marquee(),
    val wordMotion: WordMotion = WordMotion(),
    val wordHighlight: WordHighlight = WordHighlight(),
    val secondaryWordHighlight: WordHighlight? = null,
    val gradient: Boolean = true,
    val wordReveal: Boolean = false,
    val wordRevealAnimation: WordRevealAnimation = WordRevealAnimation.NONE,
    val wordRevealSpeedRate: Int = 100,
    val lineDisplay: Boolean = false,
    val autoWrap: Boolean = false,
    val fadingEdge: Int = 10,
    val scaleMultiLine: Float = 1f,
    val animation: AnimParams = AnimParams(),
    val placeholder: TitleSlot = TitleSlot.NAME_ARTIST,
    val transitionConfig: String = "smooth",
    val centerIfPossible: Boolean = false,
    val rightIfPossible: Boolean = false,
)

data class TextLook(
    val color: IntArray = intArrayOf(Color.WHITE),
    val size: Float = 16f,
    val typeface: Typeface = Typeface.DEFAULT,
    val fontVariationSettings: String? = null,
    val relativeProgress: Boolean = false,
    val relativeHighlight: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TextLook) return false
        return size == other.size && typeface == other.typeface &&
                fontVariationSettings == other.fontVariationSettings &&
                relativeProgress == other.relativeProgress &&
                relativeHighlight == other.relativeHighlight &&
                color.contentEquals(other.color)
    }

    override fun hashCode(): Int {
        var r = size.hashCode()
        r = 31 * r + typeface.hashCode()
        r = 31 * r + (fontVariationSettings?.hashCode() ?: 0)
        r = 31 * r + relativeProgress.hashCode()
        r = 31 * r + relativeHighlight.hashCode()
        r = 31 * r + color.contentHashCode()
        return r
    }
}

data class Highlight(
    val background: IntArray = intArrayOf(Color.GRAY),
    val foreground: IntArray = intArrayOf(Color.WHITE),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Highlight) return false
        return background.contentEquals(other.background) && foreground.contentEquals(other.foreground)
    }

    override fun hashCode(): Int = 31 * background.contentHashCode() + foreground.contentHashCode()
}

data class Marquee(
    val speed: Float = 40f,
    val spacing: Float = 70f,
    val initialDelay: Int = 300,
    val loopDelay: Int = 700,
    val repeatCount: Int = -1,
    val stopAtEnd: Boolean = false,
)

data class WordMotion(
    val enabled: Boolean = true,
    val cjkLiftFactor: Float = 0.12f,
    val cjkWaveFactor: Float = 1.35f,
    val latinByCharacter: Boolean = false,
    val latinLiftFactor: Float = 0.12f,
    val latinWaveFactor: Float = 1.25f,
)

data class WordHighlight(
    /** 未演唱部分的绝对不透明度：0.00 完全透明，1.00 与已演唱颜色一致。 */
    val unsungOpacity: Float = DEFAULT_UNSUNG_OPACITY,
    /** 已演唱（高亮）部分的绝对不透明度：0.00 完全透明，1.00 为完全不透明（保持高亮色原样）。 */
    val sungOpacity: Float = DEFAULT_SUNG_OPACITY,
) {
    companion object {
        /** 与 RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_UNSUNG_OPACITY 保持一致。 */
        const val DEFAULT_UNSUNG_OPACITY = 0.5f

        /** 与 RootConstants.DEFAULT_HOOK_WORD_HIGHLIGHT_SUNG_OPACITY 保持一致。 */
        const val DEFAULT_SUNG_OPACITY = 1f
    }
}

data class AnimParams(
    val enabled: Boolean = false,
    val presetId: String = "stack_flow",
)

enum class TitleSlot { NAME_ARTIST, NAME, COUNTDOWN, COUNTDOWN_AMLL, NONE }

