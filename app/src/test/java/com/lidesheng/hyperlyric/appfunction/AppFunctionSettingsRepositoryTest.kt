// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import android.content.Context
import android.content.SharedPreferences
import androidx.appfunctions.AppFunctionInvalidArgumentException
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.UIConstants
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [33])
class AppFunctionSettingsRepositoryTest {

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private var syncCount = 0
    private var listenerBindCount = 0
    private var hotReloadReasons = mutableListOf<String>()
    private var xposedConnected = true

    private lateinit var repository: AppFunctionSettingsRepository

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        syncCount = 0
        listenerBindCount = 0
        hotReloadReasons.clear()
        xposedConnected = true

        repository = AppFunctionSettingsRepository(
            context = context,
            prefsProvider = { prefs },
            xposedConnectedProvider = { xposedConnected },
            syncToXposedAction = {
                syncCount++
                xposedConnected
            },
            hotReloadAction = { reason ->
                hotReloadReasons += reason
                HotReloadRequestResult(
                    dispatched = xposedConnected,
                    xposedConnected = xposedConnected,
                    message = "ok"
                )
            },
            ensureNotificationListenerAction = {
                listenerBindCount++
            },
        )
    }

    @Test
    fun getStatus_returnsDefaultsAndWhitelistFlags() {
        val status = repository.getStatus()
        assertFalse(status.hookLyricEnabled)
        assertEquals("super_island", status.lyricType)
        assertEquals(RootConstants.DEFAULT_HOOK_LYRIC_SOURCE, status.hookLyricSource)
        assertFalse(status.removeFocusWhitelist)
        assertFalse(status.removeIslandWhitelist)
        assertTrue(status.xposedConnected)
    }

    @Test
    fun updateWhitelistBypassSettings_updatesOnlyProvidedFlags() = runBlocking {
        val result = repository.updateWhitelistBypassSettings(removeFocusWhitelist = true)
        assertEquals(listOf("removeFocusWhitelist"), result.appliedFields)
        assertTrue(result.syncedToXposed)
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, false))
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_REMOVE_ISLAND_WHITELIST, false))

        val status = repository.getStatus()
        assertTrue(status.removeFocusWhitelist)
        assertFalse(status.removeIslandWhitelist)

        val second = repository.updateWhitelistBypassSettings(removeIslandWhitelist = true)
        assertEquals(listOf("removeIslandWhitelist"), second.appliedFields)
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST, false))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_REMOVE_ISLAND_WHITELIST, false))
        assertEquals(2, syncCount)
    }

    @Test
    fun requestSystemUiHotReload_delegatesWithTrimmedReason() = runBlocking {
        val result = repository.requestSystemUiHotReload("  whitelist_changed  ")
        assertTrue(result.dispatched)
        assertTrue(result.xposedConnected)
        assertEquals(listOf("whitelist_changed"), hotReloadReasons)
    }

    @Test
    fun setNotificationLyricEnabled_bindsListenerOnlyWhenEnabled() = runBlocking {
        repository.setNotificationLyricEnabled(true)
        assertEquals(1, listenerBindCount)
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, false))

        repository.setNotificationLyricEnabled(false)
        assertEquals(1, listenerBindCount)
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, true))
    }

    @Test
    fun updateLyricAppearanceSettings_writesStatusBarScopedKeys() = runBlocking {
        repository.updateLyricAppearanceSettings(
            target = "status_bar",
            textSize = 15,
            multiLineScale = 0.85f,
            textColorStyle = "follow_status_bar",
            animEnabled = true,
        )

        val statusBarSizeKey = StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_TEXT_SIZE)
        val statusBarScaleKey = StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_MULTI_LINE_SCALE)
        val statusBarColorKey = StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_TEXT_COLOR_STYLE)

        assertEquals(15, prefs.getInt(statusBarSizeKey, -1))
        assertEquals(0.85f, prefs.getFloat(statusBarScaleKey, -1f), 0.0001f)
        assertEquals(RootConstants.TEXT_COLOR_STYLE_FOLLOW_STATUS_BAR, prefs.getInt(statusBarColorKey, -1))
        assertEquals(RootConstants.DEFAULT_HOOK_TEXT_SIZE, prefs.getInt(RootConstants.KEY_HOOK_TEXT_SIZE, RootConstants.DEFAULT_HOOK_TEXT_SIZE))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, false))
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun setLyricDisplayType_rejectsInvalidValue() {
        runBlocking {
            repository.setLyricDisplayType("floating_window")
        }
    }

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun updateLyricAppearanceSettings_rejectsOutOfRangeTextSize() {
        runBlocking {
            repository.updateLyricAppearanceSettings(textSize = 99)
        }
    }

    @Test
    fun updateLyricContentSettings_partialUpdatePreservesUnsetValues() = runBlocking {
        prefs.edit()
            .putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA, true)
            .commit()

        val result = repository.updateLyricContentSettings(showTranslation = false)
        assertEquals(listOf("showTranslation"), result.appliedFields)
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION, true))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA, false))
    }

    @Test
    fun updateLyricEnhancementToggles_reportsLocalSaveWhenXposedDisconnected() = runBlocking {
        xposedConnected = false
        val result = repository.updateLyricEnhancementToggles(
            amllTtmlEnabled = true,
            aiTranslationTargetLang = "English",
        )
        assertFalse(result.syncedToXposed)
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_AMLL_TTML_ENABLE, false))
        assertEquals("English", prefs.getString(RootConstants.KEY_HOOK_AI_TRANS_TARGET_LANG, null))
    }
}
