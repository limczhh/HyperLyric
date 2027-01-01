// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.utils

import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.Color
import android.util.TypedValue
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.color.LyricColorResolver
import com.lidesheng.hyperlyric.common.color.LyricColorSettings
import com.lidesheng.hyperlyric.common.getFloatCompat
import com.lidesheng.hyperlyric.lyric.view.Highlight
import com.lidesheng.hyperlyric.lyric.view.LyricViewStyle
import com.lidesheng.hyperlyric.lyric.view.Marquee
import com.lidesheng.hyperlyric.lyric.view.TextLook
import com.lidesheng.hyperlyric.lyric.view.TitleSlot
import com.lidesheng.hyperlyric.lyric.view.WordHighlight
import com.lidesheng.hyperlyric.lyric.view.WordMotion
import com.lidesheng.hyperlyric.lyric.view.line.WordRevealAnimation

/**
 * 歌词样式构建助手
 * 负责根据用户配置和歌曲信息（如封面）生成 RichLyricLineView 所需的样式对象
 */
object LyricStyleHelper {

    /**
     * 构建歌词样式对象
     */
    fun buildStyle(
        prefs: SharedPreferences,
        res: Resources,
        mode: Int,
        colorSession: CoverColorHelper.ColorSession? = null,
        artworkRequest: CoverColorHelper.ArtworkRequest? = null,
        textColorOverride: Int? = null,
        lyricAlignmentOverride: Int? = null,
        swapMusicInfoLyricStyleOverride: Boolean? = null,
        coverPaletteBackgroundIsDark: Boolean
    ): LyricViewStyle {
        val syllableSettings = SyllablePreferencePolicy.read(prefs)
        val fontSize =
            prefs.getInt(RootConstants.KEY_HOOK_TEXT_SIZE, RootConstants.DEFAULT_HOOK_TEXT_SIZE)
        val font = FontHelper.loadFont(prefs)

        val textSizeRatio = getFloatCompat(
            prefs,
            RootConstants.KEY_HOOK_TEXT_SIZE_RATIO,
            RootConstants.DEFAULT_HOOK_TEXT_SIZE_RATIO
        )
        val multiLineScale = getFloatCompat(
            prefs,
            RootConstants.KEY_HOOK_MULTI_LINE_SCALE,
            RootConstants.DEFAULT_HOOK_MULTI_LINE_SCALE
        )
        val primarySizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            fontSize.toFloat(),
            res.displayMetrics
        )

        // 内容类型、可见性和优先级由 LyricContentDisplayPolicy 解析后交给 View；无内容时
        // assembler 返回 alwaysShow=false → secondary GONE。
        val isCombinedMode = mode == RootConstants.ISLAND_CONTENT_MODE_MUSIC_INFO_LYRIC
        val secondarySlotVisible = mode == RootConstants.ISLAND_CONTENT_MODE_LYRIC ||
                mode == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO ||
                isCombinedMode

        val isPureLyricMode = mode == RootConstants.ISLAND_CONTENT_MODE_LYRIC
        val isLyricMode = isPureLyricMode || isCombinedMode
        val contentAlignment = RootConstants.normalizeHookContentAlignment(
            if (isLyricMode) {
                lyricAlignmentOverride ?: prefs.getInt(
                    RootConstants.KEY_HOOK_LYRIC_ALIGNMENT,
                    RootConstants.DEFAULT_HOOK_LYRIC_ALIGNMENT
                )
            } else {
                prefs.getInt(
                    RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT,
                    RootConstants.DEFAULT_HOOK_MUSIC_INFO_ALIGNMENT
                )
            }
        )
        val centerIfPossible = contentAlignment == RootConstants.CONTENT_ALIGNMENT_CENTER
        val rightIfPossible = contentAlignment == RootConstants.CONTENT_ALIGNMENT_RIGHT
        val isMarqueeEnabled = if (isLyricMode) {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_MODE
            )
        } else {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_MODE
            )
        }
        val marqueeSpeed = if (isLyricMode) {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_SPEED
            )
        } else {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_SPEED
            )
        }
        val marqueeDelay = if (isLyricMode) {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_DELAY
            )
        } else {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_DELAY
            )
        }
        val marqueeLoopDelay = if (isLyricMode) {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_LOOP_DELAY
            )
        } else {
            prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_LOOP_DELAY
            )
        }
        val infinite = if (isLyricMode) {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_INFINITE
            )
        } else {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_INFINITE
            )
        }
        val stopAtEnd = if (isLyricMode) {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_STOP_END,
                RootConstants.DEFAULT_HOOK_MARQUEE_STOP_END
            )
        } else {
            true
        }

        val colorSettings = LyricColorSettings.readEffective(prefs)
        val geekActive = GeekModePolicy.isActive(prefs)
        val resolvedColors = LyricColorResolver.resolve(
            settings = colorSettings,
            isDarkBackground = coverPaletteBackgroundIsDark,
            secondaryVisible = secondarySlotVisible,
            textColorOverride = textColorOverride,
            coverPaletteProvider = { gradient ->
                val palette = if (artworkRequest != null) {
                    CoverColorHelper.getCachedColors(gradient, artworkRequest)
                } else {
                    colorSession?.let {
                        CoverColorHelper.getCachedColors(gradient, it)
                    }
                }
                if (coverPaletteBackgroundIsDark) palette?.second else palette?.first
            },
        )
        val resolvedPrimaryColors = resolvedColors.primary.colors
        val resolvedPrimaryBgColors = resolvedColors.primary.bgColors
        val resolvedPrimaryHlColors = resolvedColors.primary.hlColors
        val resolvedPrimaryWordHighlight = WordHighlight(
            unsungOpacity = resolvedColors.primaryWordHighlight.unsungOpacity,
            sungOpacity = resolvedColors.primaryWordHighlight.sungOpacity,
        )
        val resolvedSecondaryColors = resolvedColors.secondaryColors
        val resolvedSecondaryHighlight = resolvedColors.secondaryHighlight?.let {
            Highlight(background = it.bgColors, foreground = it.hlColors)
        }
        val resolvedSecondaryWordHighlight = resolvedColors.secondaryWordHighlight?.let {
            WordHighlight(unsungOpacity = it.unsungOpacity, sungOpacity = it.sungOpacity)
        }

        val swapCombinedStyle = isCombinedMode && (
            swapMusicInfoLyricStyleOverride ?: prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE
            )
        )
        val secondarySizePx = if (secondarySlotVisible) primarySizePx * textSizeRatio else 0f
        val normalPrimaryHighlight = Highlight(
            background = resolvedPrimaryBgColors,
            foreground = resolvedPrimaryHlColors,
        )
        val effectiveSecondaryHighlight = resolvedSecondaryHighlight ?: normalPrimaryHighlight
        val effectiveSecondaryWordHighlight =
            resolvedSecondaryWordHighlight ?: resolvedPrimaryWordHighlight

        val primaryLook = TextLook(
            color = if (swapCombinedStyle) resolvedSecondaryColors else resolvedPrimaryColors,
            size = if (swapCombinedStyle) secondarySizePx else primarySizePx,
            typeface = font.typeface,
            fontVariationSettings = font.variationSettings,
            relativeProgress = syllableSettings.relativeProgress,
            relativeHighlight = syllableSettings.relativeHighlight,
        )
        val secondaryLook = TextLook(
            color = if (swapCombinedStyle) resolvedPrimaryColors else resolvedSecondaryColors,
            size = if (swapCombinedStyle) primarySizePx else secondarySizePx,
            typeface = font.typeface,
            fontVariationSettings = font.variationSettings,
            relativeProgress = if (isCombinedMode) syllableSettings.relativeProgress else false,
            relativeHighlight = if (isCombinedMode) syllableSettings.relativeHighlight else false,
        )
        val finalHighlight = if (swapCombinedStyle) effectiveSecondaryHighlight else normalPrimaryHighlight
        val finalSecondaryHighlight = if (swapCombinedStyle) normalPrimaryHighlight else resolvedSecondaryHighlight
        val finalWordHighlight = if (swapCombinedStyle) effectiveSecondaryWordHighlight else resolvedPrimaryWordHighlight
        val finalSecondaryWordHighlight = if (swapCombinedStyle) resolvedPrimaryWordHighlight else resolvedSecondaryWordHighlight

        return LyricViewStyle(
            primary = primaryLook,
            secondary = secondaryLook,
            highlight = finalHighlight,
            secondaryHighlight = finalSecondaryHighlight,
            marquee = Marquee(
                speed = if (isMarqueeEnabled) marqueeSpeed.toFloat() else 0f,
                initialDelay = marqueeDelay,
                loopDelay = marqueeLoopDelay,
                repeatCount = if (!isMarqueeEnabled) 0 else if (infinite) -1 else 1,
                stopAtEnd = stopAtEnd,
            ),
            gradient = prefs.getBoolean(
                RootConstants.KEY_HOOK_GRADIENT_PROGRESS,
                RootConstants.DEFAULT_HOOK_GRADIENT_PROGRESS
            ),
            wordReveal = isLyricMode && prefs.getInt(
                RootConstants.KEY_HOOK_WORD_EFFECT,
                RootConstants.DEFAULT_HOOK_WORD_EFFECT
            ) == RootConstants.WORD_EFFECT_REVEAL,
            wordRevealAnimation = WordRevealAnimation.entries[prefs.getInt(
                RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION,
                RootConstants.DEFAULT_HOOK_WORD_REVEAL_ANIMATION
            )],
            wordRevealSpeedRate = RootConstants.normalizeHookWordRevealSpeedRate(
                prefs.getInt(
                    RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE,
                    RootConstants.DEFAULT_HOOK_WORD_REVEAL_SPEED_RATE
                )
            ),
            scaleMultiLine = multiLineScale,
            lineDisplay = syllableSettings.lineDisplay,
            autoWrap = isPureLyricMode && prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_SHOW_AUTO_WRAP,
                RootConstants.DEFAULT_HOOK_LYRIC_SHOW_AUTO_WRAP
            ),
            fadingEdge = prefs.getInt(
                RootConstants.KEY_HOOK_FADING_EDGE_LENGTH,
                RootConstants.DEFAULT_HOOK_FADING_EDGE_LENGTH
            ),
            wordMotion = WordMotion(
                enabled = prefs.getBoolean(
                    RootConstants.KEY_HOOK_WORD_MOTION_ENABLED,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_ENABLED
                ),
                cjkLiftFactor = if (geekActive) {
                    getFloatCompat(
                        prefs,
                        RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT,
                        RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT
                    )
                } else {
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT
                },
                cjkWaveFactor = if (geekActive) {
                    getFloatCompat(
                        prefs,
                        RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE,
                        RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE
                    )
                } else {
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE
                },
                latinByCharacter = prefs.getBoolean(
                    RootConstants.KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_BY_CHARACTER
                ),
                latinLiftFactor = if (geekActive) {
                    getFloatCompat(
                        prefs,
                        RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT,
                        RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT
                    )
                } else {
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT
                },
                latinWaveFactor = if (geekActive) {
                    getFloatCompat(
                        prefs,
                        RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE,
                        RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE
                    )
                } else {
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE
                },
            ),
            // 歌词不透明度（未演唱/已演唱）：先按偏好归一化，再叠加主/副行不透明度。
            wordHighlight = finalWordHighlight,
            secondaryWordHighlight = finalSecondaryWordHighlight,
            placeholder = TitleSlot.NONE,
            centerIfPossible = centerIfPossible,
            rightIfPossible = rightIfPossible,
        )
    }
}

