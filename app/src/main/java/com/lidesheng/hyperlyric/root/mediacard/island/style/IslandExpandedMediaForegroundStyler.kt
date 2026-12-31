// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.island.style

import android.content.res.ColorStateList
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.ColorFilter
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.lidesheng.hyperlyric.common.media.progress.SquigglySeekBar
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardLayoutTags
import com.lidesheng.hyperlyric.root.mediacard.shared.MediaCardForegroundPalette
import java.util.Collections
import java.util.WeakHashMap

internal interface IslandExpandedMediaForegroundAccess {
    fun getTitleText(holder: Any): TextView

    fun getArtistText(holder: Any): TextView

    fun getElapsedTime(holder: Any): TextView

    fun getTotalTime(holder: Any): TextView

    fun getSeamlessIcon(holder: Any): ImageView

    fun getActionViews(holder: Any): List<ImageView>

    fun getSeekBar(holder: Any): View

    fun setSeekBarForeground(seekBar: View, color: Int)

    fun setSeekBarBackground(seekBar: View, color: Int)

    fun getSeekBarShaderColorFilter(seekBar: View): ColorFilter?

    fun setSeekBarShaderColorFilter(seekBar: View, colorFilter: ColorFilter?)

    fun getSeekBarHeadGlowAlpha(seekBar: View): Float

    fun setSeekBarHeadGlowAlpha(seekBar: View, alpha: Float)
}

internal object IslandExpandedMediaForegroundStyler {
    private val seekBarThemeStates = Collections.synchronizedMap(
        WeakHashMap<View, SeekBarThemeState>()
    )
    private val appliedPalettes = Collections.synchronizedMap(
        WeakHashMap<Any, MediaCardForegroundPalette>()
    )
    private val islandSeekBars = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<View, Boolean>())
    )

    fun applyLightForeground(
        access: IslandExpandedMediaForegroundAccess,
        holder: Any,
        colors: MediaCardForegroundPalette
    ) {
        val seekBar = access.getSeekBar(holder)
        val state = seekBarThemeStates.getOrPut(seekBar) {
            SeekBarThemeState(
                originalColorFilter = access.getSeekBarShaderColorFilter(seekBar),
                originalHeadGlowAlpha = access.getSeekBarHeadGlowAlpha(seekBar)
            )
        }
        access.getTitleText(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.primary)
        access.getArtistText(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)
        access.getElapsedTime(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)
        access.getTotalTime(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)

        access.getSeamlessIcon(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.let { it.imageTintList = ColorStateList.valueOf(colors.primary) }
        val actionTint = ColorStateList.valueOf(colors.primary)
        access.getActionViews(holder).forEach { action ->
            if (action.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true) {
                action.imageTintBlendMode = BlendMode.SRC_IN
                action.imageTintList = actionTint
            }
        }

        if (seekBar.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true) {
            access.setSeekBarForeground(seekBar, colors.primary)
            access.setSeekBarBackground(seekBar, colors.secondary)
            access.setSeekBarShaderColorFilter(
                seekBar,
                BlendModeColorFilter(colors.primary, BlendMode.SRC_IN)
            )
            access.setSeekBarHeadGlowAlpha(seekBar, state.originalHeadGlowAlpha)
        }
        appliedPalettes[holder] = colors
    }

    fun applyCustomForeground(
        access: IslandExpandedMediaForegroundAccess,
        holder: Any,
        colors: MediaCardForegroundPalette
    ) {
        val seekBar = access.getSeekBar(holder)
        val state = seekBarThemeStates.getOrPut(seekBar) {
            SeekBarThemeState(
                originalColorFilter = access.getSeekBarShaderColorFilter(seekBar),
                originalHeadGlowAlpha = access.getSeekBarHeadGlowAlpha(seekBar)
            )
        }
        access.getTitleText(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.primary)
        access.getArtistText(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)
        access.getElapsedTime(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)
        access.getTotalTime(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.setTextColor(colors.secondary)

        val tint = ColorStateList.valueOf(colors.primary)
        access.getSeamlessIcon(holder).takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }
            ?.let { it.imageTintList = tint }
        access.getActionViews(holder).forEach { action ->
            if (action.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true) {
                action.imageTintBlendMode = BlendMode.SRC_IN
                action.imageTintList = tint
            }
        }

        if (seekBar.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true) {
            access.setSeekBarForeground(seekBar, colors.primary)
            access.setSeekBarBackground(seekBar, colors.secondary)
            access.setSeekBarShaderColorFilter(
                seekBar,
                BlendModeColorFilter(colors.primary, BlendMode.SRC_IN)
            )
            access.setSeekBarHeadGlowAlpha(seekBar, state.originalHeadGlowAlpha)
        }
        appliedPalettes[holder] = colors
    }

    fun appliedPalette(holder: Any): MediaCardForegroundPalette? = appliedPalettes[holder]

    fun restore(access: IslandExpandedMediaForegroundAccess, holder: Any) {
        appliedPalettes.remove(holder)
        val seekBar = access.getSeekBar(holder)
        if (seekBar is SquigglySeekBar) {
            seekBar.clearWaveColors()
        }
        seekBarThemeStates.remove(seekBar)?.let { state ->
            access.setSeekBarShaderColorFilter(seekBar, state.originalColorFilter)
            access.setSeekBarHeadGlowAlpha(seekBar, state.originalHeadGlowAlpha)
        }
    }

    fun trackSeekBar(seekBar: View) {
        islandSeekBars.add(seekBar)
    }

    fun untrackSeekBar(seekBar: View) {
        islandSeekBars.remove(seekBar)
    }

    fun isTracked(seekBar: View): Boolean = islandSeekBars.contains(seekBar)

    private data class SeekBarThemeState(
        val originalColorFilter: ColorFilter?,
        val originalHeadGlowAlpha: Float
    )
}
