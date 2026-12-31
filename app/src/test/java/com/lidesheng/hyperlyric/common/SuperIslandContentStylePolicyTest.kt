// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class SuperIslandContentStylePolicyTest {
    private lateinit var prefs: SharedPreferences

    @Before
    fun setUp() {
        prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("music-wave-style-policy", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @Test
    fun musicWaveStyleReadsConfiguredOption() {
        prefs.edit()
            .putInt(
                RootConstants.KEY_HOOK_ISLAND_MUSIC_WAVE_STYLE,
                RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_GRADIENT
            )
            .commit()

        val style = SuperIslandContentStylePolicy.readMusicWaveStyle(prefs)
        assertEquals(RootConstants.ISLAND_MUSIC_WAVE_STYLE_COVER_GRADIENT, style)
        assertTrue(SuperIslandContentStylePolicy.isMusicWaveVisible(style))
        assertTrue(SuperIslandContentStylePolicy.usesMusicWaveCoverColor(style))
        assertTrue(SuperIslandContentStylePolicy.usesMusicWaveGradient(style))
    }

    @Test
    fun hiddenMusicWaveStyleIsNotVisible() {
        prefs.edit()
            .putInt(
                RootConstants.KEY_HOOK_ISLAND_MUSIC_WAVE_STYLE,
                RootConstants.ISLAND_MUSIC_WAVE_STYLE_HIDDEN
            )
            .commit()

        val style = SuperIslandContentStylePolicy.readMusicWaveStyle(prefs)
        assertEquals(RootConstants.ISLAND_MUSIC_WAVE_STYLE_HIDDEN, style)
        assertFalse(SuperIslandContentStylePolicy.isMusicWaveVisible(style))
        assertFalse(SuperIslandContentStylePolicy.usesMusicWaveCoverColor(style))
        assertFalse(SuperIslandContentStylePolicy.usesMusicWaveGradient(style))
    }
}
