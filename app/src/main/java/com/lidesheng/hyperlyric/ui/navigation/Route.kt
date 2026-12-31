// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Setup : Route

    @Serializable
    data object Main : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object ThemeSettings : Route

    @Serializable
    data object LyricEnhancement : Route

    @Serializable
    data class LyricEnhancementSettings(val featureId: String) : Route

    @Serializable
    data object AmllTtmlCache : Route

    @Serializable
    data class AmllTtmlCacheDetail(
        val entryId: String,
        val title: String,
        val artist: String? = null,
        val sizeBytes: Long? = null,
        val updatedAtEpochMs: Long? = null,
        val details: List<CacheDetailLine> = emptyList(),
    ) : Route

    @Serializable
    data class CacheDetailLine(val label: String, val value: String)

    @Serializable
    data object AiTranslationCache : Route

    @Serializable
    data class AiTranslationCacheDetail(
        val entryId: String,
        val title: String,
        val sizeBytes: Long? = null,
        val updatedAtEpochMs: Long? = null,
        val details: List<CacheDetailLine> = emptyList(),
    ) : Route

    @Serializable
    data object HookSettings : Route

    @Serializable
    data object LyricSource : Route

    @Serializable
    data object DynamicIslandNotification : Route

    @Serializable
    data object DynamicIslandNotificationSettings : Route

    @Serializable
    data object SpecialFeatures : Route

    @Serializable
    data object Log : Route

    @Serializable
    data object LyricAnimation : Route

    @Serializable
    data object LyricDisplay : Route

    @Serializable
    data object StatusBarLyricSettings : Route

    @Serializable
    data object StatusBarLyricDisplay : Route

    @Serializable
    data object MusicInfoSettings : Route

    @Serializable
    data object LyricContentSettings : Route

    @Serializable
    data object VerbatimLyric : Route

    @Serializable
    data object SuperIslandSettings : Route

    @Serializable
    data object MediaCardSettings : Route

    @Serializable
    data object ControlCenterMediaCardSettings : Route

    @Serializable
    data object NotificationMediaCardSettings : Route

    @Serializable
    data object SuperIslandMediaCardSettings : Route

    @Serializable
    data class MediaCardLayoutEditor(
        val isIsland: Boolean,
        val editPresetId: String? = null,
        val isAod: Boolean = false,
    ) : Route

    @Serializable
    data object AlwaysOnDisplaySettings : Route

    @Serializable
    data object Licenses : Route

    @Serializable
    data object Poetry : Route

    @Serializable
    data object Help : Route

    @Serializable
    data object Changelog : Route

    @Serializable
    data object Contributors : Route
}

