// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object ConfigRepository {

    private val _whitelistState = MutableStateFlow<Set<String>>(emptySet())
    val whitelistState = _whitelistState.asStateFlow()

    private val _detectedMetadataTiersState = MutableStateFlow<Map<String, MetadataSource.Tier>>(emptyMap())
    val detectedMetadataTiersState = _detectedMetadataTiersState.asStateFlow()

    private val _detectedSuperLyricPackagesState = MutableStateFlow<Set<String>>(emptySet())
    val detectedSuperLyricPackagesState = _detectedSuperLyricPackagesState.asStateFlow()

    private val _lastActivePackageState = MutableStateFlow("")
    val lastActivePackageState = _lastActivePackageState.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        _whitelistState.value = prefs.getStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, emptySet())?.toSet() ?: emptySet()
        val rawDetected = prefs.getStringSet(ServiceConstants.KEY_METADATA_DETECTED_PACKAGES, emptySet()).orEmpty()
        _detectedMetadataTiersState.value = decodeDetectedMap(rawDetected)
        _detectedSuperLyricPackagesState.value = prefs
            .getStringSet(ServiceConstants.KEY_SUPERLYRIC_DETECTED_PACKAGES, emptySet())
            .orEmpty()
            .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            .toSet()
        _lastActivePackageState.value = prefs.getString(KEY_LAST_ACTIVE_PACKAGE, "").orEmpty()
    }

    fun recordActivePackage(context: Context, packageName: String) {
        val normalized = packageName.trim()
        if (normalized.isEmpty() || _lastActivePackageState.value == normalized) return
        _lastActivePackageState.value = normalized
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_LAST_ACTIVE_PACKAGE, normalized)
        }
    }

    fun initWhitelist(context: Context) {
        init(context)
    }

    fun addPackageToWhitelist(context: Context, packageName: String): Boolean {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return false
        val currentSet = _whitelistState.value.toMutableSet()
        if (!currentSet.add(normalized)) return false
        saveWhitelist(context, currentSet)
        return true
    }

    fun removePackageFromWhitelist(context: Context, packageName: String) {
        val currentSet = _whitelistState.value.toMutableSet()
        if (currentSet.remove(packageName)) {
            saveWhitelist(context, currentSet)
        }
    }

    /**
     * 记录应用最新检测到的 Metadata 歌词层级；同一应用再次以不同层级出现时直接更新并迁移分组。
     * 传入 [MetadataSource.Tier.NONE] 时自动从已检测列表移除。
     */
    fun recordDetectedMetadataPackage(context: Context, packageName: String, tier: MetadataSource.Tier) {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return
        if (tier == MetadataSource.Tier.NONE) {
            removeDetectedMetadataPackage(context, normalized)
            return
        }
        val currentMap = _detectedMetadataTiersState.value
        if (currentMap[normalized] == tier) return
        val updated = currentMap + (normalized to tier)
        saveDetectedMap(context, updated)
    }

    fun removeDetectedMetadataPackage(context: Context, packageName: String) {
        val normalized = packageName.trim()
        if (normalized.isEmpty()) return
        val currentMap = _detectedMetadataTiersState.value
        if (normalized !in currentMap) return
        saveDetectedMap(context, currentMap - normalized)
    }

    /**
     * 记录运行时通过 SuperLyric 通道实际推送过歌词的音乐应用包名。
     */
    fun recordDetectedSuperLyricPackage(context: Context, packageName: String) {
        val normalized = packageName.trim()
        if (normalized.isEmpty() || normalized.equals("unknown", ignoreCase = true)) return
        val currentSet = _detectedSuperLyricPackagesState.value
        if (normalized in currentSet) return
        saveDetectedSuperLyricPackages(context, currentSet + normalized)
    }

    /**
     * 自动清理已卸载的包名；无应用列表权限（只能看到极少数包）时跳过，避免误删。
     */
    fun pruneUninstalledDetectedPackages(context: Context) {
        val currentMap = _detectedMetadataTiersState.value
        if (currentMap.isEmpty()) return
        val installedPackages = queryInstalledPackageNames(context) ?: return
        val filtered = currentMap.filterKeys { it in installedPackages }
        if (filtered.size != currentMap.size) {
            saveDetectedMap(context, filtered)
        }
    }

    /**
     * 自动清理已卸载的 SuperLyric 动态锁定包名；无应用列表权限时跳过，避免误删。
     */
    fun pruneUninstalledSuperLyricPackages(context: Context) {
        val currentSet = _detectedSuperLyricPackagesState.value
        if (currentSet.isEmpty()) return
        val installedPackages = queryInstalledPackageNames(context) ?: return
        val filtered = currentSet.filterTo(LinkedHashSet()) { it in installedPackages }
        if (filtered.size != currentSet.size) {
            saveDetectedSuperLyricPackages(context, filtered)
        }
    }

    private fun queryInstalledPackageNames(context: Context): Set<String>? {
        val installedPackages = runCatching {
            context.packageManager.getInstalledPackages(PackageManager.MATCH_DISABLED_COMPONENTS)
                .map { it.packageName }
                .toSet()
        }.getOrNull() ?: return null
        // Android 11+ 无 QUERY_ALL_PACKAGES 时只能看到自身与少数 declared 包，此时不做差集清理
        return installedPackages.takeIf { it.size > 5 }
    }

    private fun saveWhitelist(context: Context, set: Set<String>) {
        _whitelistState.value = set
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE).edit {
            putStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, set)
        }
        PrefsBridge.putStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, set)
    }

    private fun saveDetectedMap(context: Context, map: Map<String, MetadataSource.Tier>) {
        _detectedMetadataTiersState.value = map
        val encoded = encodeDetectedMap(map)
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE).edit {
            putStringSet(ServiceConstants.KEY_METADATA_DETECTED_PACKAGES, encoded)
        }
        PrefsBridge.putStringSet(ServiceConstants.KEY_METADATA_DETECTED_PACKAGES, encoded)
    }

    private fun saveDetectedSuperLyricPackages(context: Context, set: Set<String>) {
        _detectedSuperLyricPackagesState.value = set
        context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE).edit {
            putStringSet(ServiceConstants.KEY_SUPERLYRIC_DETECTED_PACKAGES, set)
        }
        PrefsBridge.putStringSet(ServiceConstants.KEY_SUPERLYRIC_DETECTED_PACKAGES, set)
    }

    private fun encodeDetectedMap(map: Map<String, MetadataSource.Tier>): Set<String> {
        return map.entries.map { (pkg, tier) -> "$pkg|${tier.priority}" }.toSet()
    }

    private fun decodeDetectedMap(raw: Set<String>): Map<String, MetadataSource.Tier> {
        val result = LinkedHashMap<String, MetadataSource.Tier>()
        for (entry in raw) {
            val sep = entry.lastIndexOf('|')
            if (sep <= 0) {
                if (entry.isNotBlank()) {
                    result[entry.trim()] = MetadataSource.Tier.LYRIC_INFO
                }
                continue
            }
            val pkg = entry.substring(0, sep).trim()
            val priority = entry.substring(sep + 1).toIntOrNull()
            val tier = when (priority) {
                MetadataSource.Tier.LYRIC_INFO.priority -> MetadataSource.Tier.LYRIC_INFO
                MetadataSource.Tier.LYRIC.priority -> MetadataSource.Tier.LYRIC
                MetadataSource.Tier.DISPLAY_DESCRIPTION.priority -> MetadataSource.Tier.DISPLAY_DESCRIPTION
                else -> continue
            }
            if (pkg.isNotEmpty()) {
                result[pkg] = tier
            }
        }
        return result
    }

    private const val KEY_LAST_ACTIVE_PACKAGE = "key_last_active_media_package"
}
