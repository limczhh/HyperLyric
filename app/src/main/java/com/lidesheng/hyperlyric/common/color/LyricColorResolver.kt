// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.color

import android.graphics.Color
import com.lidesheng.hyperlyric.common.LyricTextColorStylePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import kotlin.math.roundToInt

/**
 * 单行已解析的颜色数组（均已应用该行不透明度）。
 */
data class ResolvedLineColors(
    val colors: IntArray,
    val bgColors: IntArray,
    val hlColors: IntArray,
)

/**
 * 统一颜色解析输出：主/副行最终颜色、高亮与逐字不透明度。
 */
data class ResolvedLyricColors(
    val primary: ResolvedLineColors,
    val secondaryColors: IntArray,
    val secondaryHighlight: ResolvedLineColors?,
    val primaryWordHighlight: WordHighlightOpacitySettings,
    val secondaryWordHighlight: WordHighlightOpacitySettings?,
)

/**
 * 统一歌词颜色与不透明度解析器。
 *
 * 将默认色、状态栏覆写色、封面取色/渐变、主副行自定义双极性颜色、
 * 双极性行不透明度与逐字不透明度汇总到单一入口，渲染层只消费最终结果。
 */
object LyricColorResolver {
    private const val COVER_BACKGROUND_ALPHA = 165
    private const val SOLID_BACKGROUND_ALPHA = 128

    fun resolve(
        settings: LyricColorSettings,
        isDarkBackground: Boolean,
        secondaryVisible: Boolean,
        textColorOverride: Int? = null,
        coverPaletteProvider: (gradient: Boolean) -> IntArray?,
    ): ResolvedLyricColors {
        val useLineColorStyles = settings.useLineColorStyles ||
            settings.primary.style != RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT ||
            settings.secondary.style != RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT
        val globalPalette = when {
            textColorOverride != null -> solidPalette(stripAlphaToOpaque(textColorOverride))
            useLineColorStyles -> solidPalette(defaultColorFor(isDarkBackground))
            LyricTextColorStylePolicy.usesCoverColor(settings.globalStyle) -> {
                val useGradient = LyricTextColorStylePolicy.usesCoverGradient(settings.globalStyle)
                resolveCoverPalette(
                    gradient = useGradient,
                    isDarkBackground = isDarkBackground,
                    coverPaletteProvider = coverPaletteProvider,
                )
            }
            else -> solidPalette(defaultColorFor(isDarkBackground))
        }

        val primaryOpacity = settings.primary.opacityFor(isDarkBackground)
        val primaryBase = resolveLinePalette(
            line = settings.primary,
            fallbackPalette = globalPalette,
            isDarkBackground = isDarkBackground,
            coverPaletteProvider = coverPaletteProvider,
        )
        val resolvedPrimary = applyOpacity(primaryBase, primaryOpacity)
        val resolvedPrimaryWordHighlight = scaleWordHighlight(settings.wordHighlight, primaryOpacity)

        val secondaryOpacity = settings.secondary.opacityFor(isDarkBackground)
        val secondaryBase = resolveLinePalette(
            line = settings.secondary,
            fallbackPalette = globalPalette,
            isDarkBackground = isDarkBackground,
            coverPaletteProvider = coverPaletteProvider,
        )
        val resolvedSecondaryColors = if (!secondaryVisible) {
            intArrayOf(Color.TRANSPARENT)
        } else {
            applyOpacity(secondaryBase.colors, secondaryOpacity)
        }
        val resolvedSecondaryHighlight = if (
            settings.primary.style == RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT &&
            settings.secondary.style == RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT &&
            secondaryOpacity == 1f
        ) {
            null
        } else if (!secondaryVisible) {
            val transparent = intArrayOf(Color.TRANSPARENT)
            ResolvedLineColors(transparent, transparent, transparent)
        } else {
            ResolvedLineColors(
                colors = resolvedSecondaryColors,
                bgColors = applyOpacity(secondaryBase.bgColors, secondaryOpacity),
                hlColors = applyOpacity(secondaryBase.hlColors, secondaryOpacity),
            )
        }
        val resolvedSecondaryWordHighlight = if (secondaryOpacity == 1f) {
            null
        } else {
            scaleWordHighlight(settings.wordHighlight, secondaryOpacity)
        }

        return ResolvedLyricColors(
            primary = resolvedPrimary,
            secondaryColors = resolvedSecondaryColors,
            secondaryHighlight = resolvedSecondaryHighlight,
            primaryWordHighlight = resolvedPrimaryWordHighlight,
            secondaryWordHighlight = resolvedSecondaryWordHighlight,
        )
    }

    private fun resolveLinePalette(
        line: LineColorSettings,
        fallbackPalette: ResolvedLineColors,
        isDarkBackground: Boolean,
        coverPaletteProvider: (gradient: Boolean) -> IntArray?,
    ): ResolvedLineColors {
        return when (line.style) {
            RootConstants.LINE_TEXT_COLOR_STYLE_COVER_COLOR ->
                resolveCoverPalette(
                    gradient = false,
                    isDarkBackground = isDarkBackground,
                    coverPaletteProvider = coverPaletteProvider,
                )

            RootConstants.LINE_TEXT_COLOR_STYLE_COVER_GRADIENT ->
                resolveCoverPalette(
                    gradient = true,
                    isDarkBackground = isDarkBackground,
                    coverPaletteProvider = coverPaletteProvider,
                )

            RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM -> {
                val defaultCustom = LyricTextColorStylePolicy.defaultLineCustomColor(isDarkBackground)
                val rawColor = line.colorFor(isDarkBackground)
                val customRgb = stripAlphaToOpaque(if (rawColor != 0) rawColor else defaultCustom)
                ResolvedLineColors(
                    colors = intArrayOf(customRgb),
                    bgColors = intArrayOf(scaleAlpha(customRgb, SOLID_BACKGROUND_ALPHA / 255f)),
                    hlColors = intArrayOf(customRgb),
                )
            }

            else -> fallbackPalette
        }
    }

    private fun resolveCoverPalette(
        gradient: Boolean,
        isDarkBackground: Boolean,
        coverPaletteProvider: (gradient: Boolean) -> IntArray?,
    ): ResolvedLineColors {
        val coverColors = coverPaletteProvider(gradient)
        return if (coverColors != null && coverColors.isNotEmpty()) {
            val bgColors = coverColors.map { color ->
                Color.argb(
                    COVER_BACKGROUND_ALPHA,
                    Color.red(color),
                    Color.green(color),
                    Color.blue(color),
                )
            }.toIntArray()
            ResolvedLineColors(
                colors = coverColors,
                bgColors = bgColors,
                hlColors = coverColors,
            )
        } else {
            solidPalette(defaultColorFor(isDarkBackground))
        }
    }

    private fun defaultColorFor(isDarkBackground: Boolean): Int =
        if (isDarkBackground) Color.WHITE else Color.BLACK

    private fun solidPalette(color: Int): ResolvedLineColors = ResolvedLineColors(
        colors = intArrayOf(color),
        bgColors = intArrayOf(
            Color.argb(
                SOLID_BACKGROUND_ALPHA,
                Color.red(color),
                Color.green(color),
                Color.blue(color),
            )
        ),
        hlColors = intArrayOf(color),
    )

    private fun scaleWordHighlight(
        base: WordHighlightOpacitySettings,
        lineOpacity: Float,
    ): WordHighlightOpacitySettings = if (lineOpacity == 1f) {
        base
    } else {
        WordHighlightOpacitySettings(
            unsungOpacity = base.unsungOpacity * lineOpacity,
            sungOpacity = base.sungOpacity * lineOpacity,
        )
    }

    private fun applyOpacity(palette: ResolvedLineColors, opacity: Float): ResolvedLineColors =
        ResolvedLineColors(
            colors = applyOpacity(palette.colors, opacity),
            bgColors = applyOpacity(palette.bgColors, opacity),
            hlColors = applyOpacity(palette.hlColors, opacity),
        )

    private fun applyOpacity(colors: IntArray, opacity: Float): IntArray {
        if (opacity >= 1f) return colors
        return colors.map { scaleAlpha(it, opacity) }.toIntArray()
    }

    private fun stripAlphaToOpaque(color: Int): Int =
        Color.rgb(Color.red(color), Color.green(color), Color.blue(color))

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor.coerceIn(0f, 1f))
            .roundToInt()
            .coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}
