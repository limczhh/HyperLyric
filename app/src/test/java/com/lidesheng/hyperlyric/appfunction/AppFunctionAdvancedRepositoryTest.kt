// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import android.content.Context
import android.content.SharedPreferences
import androidx.appfunctions.AppFunctionInvalidArgumentException
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.UIConstants
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppFunctionAdvancedRepositoryTest {

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var repo: AppFunctionAdvancedRepository
    private var syncCount = 0

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        syncCount = 0
        repo = AppFunctionAdvancedRepository(
            context = context,
            prefsProvider = { prefs },
            xposedConnectedProvider = { true },
            syncToXposedAction = {
                syncCount++
                true
            }
        )
    }

    @Test
    fun setGeekModeEnabled_supportsAllDisableBehaviorsAndWarnsWhenInactive() = runBlocking {
        repo.setGeekModeEnabled(true)
        assertTrue(prefs.getBoolean(UIConstants.KEY_GEEK_MODE, false))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, false))

        // 默认 keep_inactive：保留数值但不生效
        repo.setLyriconProviderDelay("com.test.music", 500)
        repo.setGeekModeEnabled(false)
        assertFalse(prefs.getBoolean(UIConstants.KEY_GEEK_MODE, true))
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, true))
        assertEquals(500, prefs.getInt(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + "com.test.music", 0))

        // geekSettingsActive=false 时修改极客项应在 message 中明确提示
        val warnRes = repo.setLyriconProviderDelay("com.test.music", 600)
        assertTrue(warnRes.message.contains("geekSettingsActive=false"))

        // keep_active：关闭 UI 开关但保持生效
        repo.setGeekModeEnabled(false, disableBehavior = "keep_active")
        assertFalse(prefs.getBoolean(UIConstants.KEY_GEEK_MODE, true))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, false))
        assertEquals(600, prefs.getInt(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + "com.test.music", 0))

        // reset：重置极客项并恢复 active=true
        repo.setGeekModeEnabled(false, disableBehavior = "reset")
        assertFalse(prefs.getBoolean(UIConstants.KEY_GEEK_MODE, true))
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE, false))
        assertEquals(0, prefs.getInt(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + "com.test.music", -1))
    }

    @Test
    fun applyCustomLyricAnimation_clampsValuesAndSavesToList() = runBlocking {
        val raw = """
            {
              "name": "测试弹跳",
              "out": {"d": 10, "e": "ACCELERATE", "a": [1, -1], "y": [0, -5]},
              "in": {"d": 9999, "e": "OVERSHOOT", "t": 9, "a": [0, 1], "y": [0.3, 0]}
            }
        """.trimIndent()

        val res = repo.applyCustomLyricAnimation(
            animationJson = raw,
            enableAnimation = true,
            saveToList = true,
            activateSaved = true
        )

        assertTrue(res.savedToList)
        assertTrue(res.syncedToXposed)
        assertTrue(res.animationId.startsWith("user:"))
        assertEquals("测试弹跳", res.animationName)
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, false))
        assertEquals(res.animationId, prefs.getString(RootConstants.KEY_HOOK_ANIM_ID, null))
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, true))
        assertNotNull(prefs.getString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, null))

        val list = repo.listCustomLyricAnimations()
        assertEquals(1, list.savedAnimations.size)
        assertEquals(res.animationId, list.savedAnimations.first().id)
        assertTrue(list.normalizedContainsClampedValues(res.normalizedJson))
    }

    private fun CustomLyricAnimationsResult.normalizedContainsClampedValues(json: String): Boolean =
        presetIds.contains("fade") && json.contains("\"d\":50") && json.contains("\"d\":2000")

    @Test(expected = AppFunctionInvalidArgumentException::class)
    fun applyCustomLyricAnimation_rejectsInvalidJson() {
        runBlocking {
            repo.applyCustomLyricAnimation("{not valid json")
        }
    }

    @Test
    fun updateMarqueeAndLyriconDelay_persistsValues() = runBlocking {
        repo.updateMarqueeSettings(
            lyricEnabled = true,
            lyricSpeed = 45,
            metadataEnabled = false,
            metadataSpeed = 20
        )
        assertTrue(prefs.getBoolean(RootConstants.KEY_HOOK_MARQUEE_MODE, false))
        assertEquals(45, prefs.getInt(RootConstants.KEY_HOOK_MARQUEE_SPEED, 0))
        assertFalse(prefs.getBoolean(RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE, true))
        assertEquals(20, prefs.getInt(RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED, 0))

        repo.setLyriconProviderDelay("com.netease.cloudmusic", 99999)
        assertEquals(
            RootConstants.MAX_HOOK_LYRICON_PROVIDER_DELAY,
            prefs.getInt(RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + "com.netease.cloudmusic", 0)
        )
    }

    @Test
    fun updateStatusBarAndLineColorSettings_respectsScopedKeys() = runBlocking {
        repo.updateStatusBarLyricSettings(
            insertionOrder = "before_clock",
            islandHideBehavior = "always",
            doubleTapAction = "open_media_app_freeform",
            swipeLeftAction = "next",
            iconSpacingDp = 6
        )
        assertEquals(
            RootConstants.STATUS_BAR_LYRIC_INSERTION_BEFORE_CLOCK,
            prefs.getInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER, -1)
        )
        assertEquals(
            RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_ALWAYS,
            prefs.getInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR, -1)
        )
        assertEquals(
            RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP_FREEFORM,
            prefs.getInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION, -1)
        )

        repo.updateLyricLineColorSettings(
            target = "status_bar",
            primaryColorStyle = "custom",
            primaryDarkBgOpacity = 0.8f
        )
        assertEquals(
            RootConstants.LINE_TEXT_COLOR_STYLE_CUSTOM,
            prefs.getInt(StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR_STYLE), -1)
        )
        assertEquals(
            0.8f,
            prefs.getFloat(StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY_DARK_BG), -1f),
            0.0001f
        )
    }

    @Test
    fun updateNotificationLyricSettings_updatesAndReadsBack() = runBlocking {
        repo.updateNotificationLyricSettings(
            focusShow = false,
            serviceLyricSource = ServiceConstants.LYRIC_SOURCE_ONLINE,
            maxWidth = 600,
            whitelistPackagesCsv = "com.netease.cloudmusic, com.tencent.qqmusic"
        )
        val settings = repo.getNotificationLyricSettings()
        assertFalse(settings.focusShow)
        assertEquals(ServiceConstants.LYRIC_SOURCE_ONLINE, settings.serviceLyricSource)
        assertEquals(600, settings.maxWidth)
        assertEquals(listOf("com.netease.cloudmusic", "com.tencent.qqmusic"), settings.whitelistPackages)
    }
}
