// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPresets
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.island.IslandExpandedMediaLayoutHooker
import com.lidesheng.hyperlyric.root.mediacard.notification.NotificationMediaCoverStyleHooker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCardDefaultLayoutIsolationTest {

    @After
    fun tearDown() {
        MediaCardRuntimeConfig.load(MapSharedPreferences())
    }

    @Test
    fun allDefaults_neverInstallsOrManagesAbsoluteLayoutEngine() {
        MediaCardRuntimeConfig.load(MapSharedPreferences())

        assertFalse(MediaCardContainerLayoutEngine.shouldManageNotificationNormal())
        assertFalse(MediaCardContainerLayoutEngine.shouldManageNotification())
        assertFalse(MediaCardContainerLayoutEngine.shouldManageIsland(null))
        assertFalse(MediaCardContainerLayoutEngine.shouldInstallEngineForCurrentConfig())
        assertFalse(IslandExpandedMediaLayoutHooker.shouldInstallIslandHooks())
        assertFalse(
            NotificationMediaCoverStyleHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.notification
            )
        )
        assertFalse(
            IslandExpandedMediaLayoutHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.islandExpanded
            )
        )
    }

    @Test
    fun defaultLayoutWithOrdinarySwitches_staysIsolatedFromLayoutEngine() {
        val prefs = MapSharedPreferences(
            mapOf(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE to
                    RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE to true,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_DEVICE_SWITCH to true,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_CUSTOM_ACTIONS to true,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE to
                    RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT to true,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER to
                    RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE to
                    RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE to true,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_DEVICE_SWITCH to true,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_CUSTOM_ACTIONS to true,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE to
                    RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT to true,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER to
                    RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_CUSTOM_RIGHT,
            )
        )
        MediaCardRuntimeConfig.load(prefs)

        assertFalse(MediaCardContainerLayoutEngine.shouldManageNotificationNormal())
        assertFalse(MediaCardContainerLayoutEngine.shouldManageNotification())
        assertFalse(MediaCardContainerLayoutEngine.shouldManageIsland(null))
        assertFalse(MediaCardContainerLayoutEngine.shouldInstallEngineForCurrentConfig())

        assertTrue(
            NotificationMediaCoverStyleHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.notification
            )
        )
        assertTrue(
            IslandExpandedMediaLayoutHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.islandExpanded
            )
        )
        assertTrue(IslandExpandedMediaLayoutHooker.shouldInstallIslandHooks())
    }

    @Test
    fun nonDefaultPreset_enablesLayoutEngineAndDisablesNativeDefaultPatch() {
        val prefs = MapSharedPreferences(
            mapOf(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE to
                    RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS,
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE to true,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE to
                    RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_COLOROS,
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT to true,
            )
        )
        MediaCardRuntimeConfig.load(prefs)

        assertTrue(MediaCardContainerLayoutEngine.shouldManageNotificationNormal())
        assertTrue(MediaCardContainerLayoutEngine.shouldManageNotification())
        assertTrue(MediaCardContainerLayoutEngine.shouldManageIsland(null))
        assertTrue(MediaCardContainerLayoutEngine.shouldInstallEngineForCurrentConfig())
        assertFalse(
            NotificationMediaCoverStyleHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.notification
            )
        )
        assertFalse(
            IslandExpandedMediaLayoutHooker.needsNativeDefaultPatch(
                MediaCardRuntimeConfig.current.islandExpanded
            )
        )
    }

    @Test
    fun aodOnlyCustomSpec_keepsNormalNotificationLayoutUnmanaged() {
        val encoded = MediaCardLayoutSpecCodec.encode(MediaCardLayoutPresets.notificationSystem)
        val prefs = MapSharedPreferences(
            mapOf(
                UIConstants.KEY_GEEK_MODE to true,
                RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC to encoded,
            )
        )
        MediaCardRuntimeConfig.load(prefs)

        assertFalse(MediaCardContainerLayoutEngine.shouldManageNotificationNormal())
        assertTrue(MediaCardContainerLayoutEngine.shouldManageNotification())
        assertTrue(MediaCardContainerLayoutEngine.shouldInstallEngineForCurrentConfig())
    }

    @Test
    fun hiddenCoverMargins_usesDynamicAlbumExtentWhenAvailable() {
        val dynamic = NativeMediaConstraintPatcher.computeHiddenCoverMargins(
            density = 3f,
            albumExtentPx = 240,
            firstActionTopMarginPx = 33,
        )
        assertEquals(78, dynamic.textGoneStartPx)
        assertEquals(240, dynamic.actionsGoneTopPx)
        assertEquals(273, dynamic.action0GoneTopPx)

        val fallback = NativeMediaConstraintPatcher.computeHiddenCoverMargins(
            density = 3f,
            albumExtentPx = null,
            firstActionTopMarginPx = null,
        )
        assertEquals(78, fallback.textGoneStartPx)
        assertEquals(203, fallback.actionsGoneTopPx)
        assertEquals(236, fallback.action0GoneTopPx)
    }

    @Test
    fun actionOrderIndices_matchExpectedNativeOrder() {
        assertEquals(
            emptyList<Int>(),
            NativeMediaConstraintPatcher.resolveOrderedActionIndices(
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT
            )
        )
        assertEquals(
            listOf(1, 2, 3, 0, 4),
            NativeMediaConstraintPatcher.resolveOrderedActionIndices(
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_CUSTOM_RIGHT
            )
        )
        assertEquals(
            listOf(2, 1, 3, 0, 4),
            NativeMediaConstraintPatcher.resolveOrderedActionIndices(
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT
            )
        )
    }

    private class MapSharedPreferences(
        private val values: Map<String, Any?> = emptyMap()
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = values.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (values[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (values[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int =
            (values[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long =
            (values[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float =
            (values[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (values[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = values.containsKey(key)
        override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit
    }
}
