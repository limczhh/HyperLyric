// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common

import android.content.SharedPreferences

object LyricTextColorStylePolicy {
    fun read(prefs: SharedPreferences): Int {
        return prefs.getInt(
            RootConstants.KEY_HOOK_TEXT_COLOR_STYLE,
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_STYLE
        ).coerceIn(
            RootConstants.TEXT_COLOR_STYLE_DEFAULT,
            RootConstants.TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR
        )
    }

    fun usesCoverColor(style: Int): Boolean =
        style == RootConstants.TEXT_COLOR_STYLE_COVER_COLOR ||
                style == RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT

    fun usesCoverGradient(style: Int): Boolean =
        style == RootConstants.TEXT_COLOR_STYLE_COVER_GRADIENT

    fun followsStatusBar(style: Int): Boolean =
        style == RootConstants.TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR

    fun readLineStyle(
        prefs: SharedPreferences,
        styleKey: String,
        customColorKey: String,
        darkBgColorKey: String? = null,
        lightBgColorKey: String? = null,
    ): Int {
        if (prefs.contains(styleKey)) {
            return prefs.getInt(styleKey, RootConstants.DEFAULT_HOOK_LINE_TEXT_COLOR_STYLE)
                .coerceIn(
                    RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT,
                    RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
                )
        }
        val hasCustomColor =
            (darkBgColorKey != null && prefs.getInt(darkBgColorKey, 0) != 0) ||
                    (lightBgColorKey != null && prefs.getInt(lightBgColorKey, 0) != 0) ||
                    prefs.getInt(customColorKey, 0) != 0
        return if (hasCustomColor) {
            RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
        } else {
            RootConstants.LINE_TEXT_COLOR_STYLE_DEFAULT
        }
    }

    fun defaultLineCustomColor(isDarkBackground: Boolean): Int =
        if (isDarkBackground) {
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_DARK_BG
        } else {
            RootConstants.DEFAULT_HOOK_TEXT_COLOR_LIGHT_BG
        }

    /**
     * Reads the custom line color for a background polarity.
     * Legacy single custom color key only migrates to dark-background polarity
     * when the dark-background key has not been written yet, avoiding light-on-light text.
     * Unset or legacy zero values resolve to white on dark backgrounds and black on light backgrounds.
     */
    fun readLineCustomColor(
        prefs: SharedPreferences,
        darkBgColorKey: String,
        lightBgColorKey: String,
        legacyColorKey: String,
        isDarkBackground: Boolean,
    ): Int {
        val defaultColor = defaultLineCustomColor(isDarkBackground)
        val raw = if (isDarkBackground) {
            if (prefs.contains(darkBgColorKey)) {
                prefs.getInt(darkBgColorKey, defaultColor)
            } else {
                prefs.getInt(legacyColorKey, defaultColor)
            }
        } else {
            prefs.getInt(lightBgColorKey, defaultColor)
        }
        return if (raw != 0) raw else defaultColor
    }

    /**
     * Reads the line text opacity for a background polarity.
     * Falls back to the legacy single opacity key when the polarity-specific key
     * has not been written yet.
     */
    fun readLineOpacity(
        prefs: SharedPreferences,
        darkBgOpacityKey: String,
        lightBgOpacityKey: String,
        legacyOpacityKey: String,
        defaultOpacity: Float,
        isDarkBackground: Boolean,
    ): Float {
        val targetKey = if (isDarkBackground) darkBgOpacityKey else lightBgOpacityKey
        val raw = if (prefs.contains(targetKey)) {
            getFloatCompat(prefs, targetKey, defaultOpacity)
        } else {
            getFloatCompat(prefs, legacyOpacityKey, defaultOpacity)
        }
        return raw.coerceIn(
            RootConstants.MIN_HOOK_TEXT_OPACITY,
            RootConstants.MAX_HOOK_TEXT_OPACITY
        )
    }

    fun lineStyleUsesCoverColor(style: Int): Boolean =
        style == RootConstants.LINE_TEXT_COLOR_STYLE_COVER_COLOR ||
                style == RootConstants.LINE_TEXT_COLOR_STYLE_COVER_GRADIENT

    fun lineStyleUsesCoverGradient(style: Int): Boolean =
        style == RootConstants.LINE_TEXT_COLOR_STYLE_COVER_GRADIENT

    fun lineStyleUsesCustomColor(style: Int): Boolean =
        style == RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM
}
