// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.content.Context
import android.net.Uri
import android.os.Bundle
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheResultChannel
import java.util.concurrent.ConcurrentHashMap

/**
 * SystemUI -> App 反向投递歌词源检测结果与最新活跃包名的轻量通道。
 *
 * 复用 App 侧已导出的 LyricEnhancementCacheResultProvider，避免额外增加 Manifest 组件。
 */
object MetadataReportChannel {
    const val METHOD_REPORT_METADATA_PACKAGE = "report_metadata_package"
    const val METHOD_REPORT_SUPERLYRIC_PACKAGE = "report_superlyric_package"
    const val METHOD_REPORT_ACTIVE_PACKAGE = "report_active_package"
    const val EXTRA_PACKAGE_NAME = "packageName"
    const val EXTRA_TIER_PRIORITY = "tierPriority"

    private val providerUri: Uri =
        Uri.parse("content://${LyricEnhancementCacheResultChannel.RESULT_PROVIDER_AUTHORITY}")

    private val lastReportedTiers = ConcurrentHashMap<String, Int>()
    private val reportedSuperLyricPackages = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var lastReportedActivePackage: String = ""

    fun reportMetadataPackage(context: Context, packageName: String, tier: MetadataSource.Tier) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        val prev = lastReportedTiers.put(pkg, tier.priority)
        if (prev == tier.priority) return
        runCatching {
            val extras = Bundle().apply {
                putString(EXTRA_PACKAGE_NAME, pkg)
                putInt(EXTRA_TIER_PRIORITY, tier.priority)
            }
            context.contentResolver.call(providerUri, METHOD_REPORT_METADATA_PACKAGE, null, extras)
        }.onFailure {
            if (prev == null) lastReportedTiers.remove(pkg) else lastReportedTiers[pkg] = prev
        }
    }

    fun reportSuperLyricPackage(context: Context, packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg.equals("unknown", ignoreCase = true)) return
        if (!reportedSuperLyricPackages.add(pkg)) return
        runCatching {
            val extras = Bundle().apply {
                putString(EXTRA_PACKAGE_NAME, pkg)
            }
            context.contentResolver.call(providerUri, METHOD_REPORT_SUPERLYRIC_PACKAGE, null, extras)
        }.onFailure {
            reportedSuperLyricPackages.remove(pkg)
        }
    }

    fun reportActivePackage(context: Context, packageName: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg == lastReportedActivePackage) return
        val prev = lastReportedActivePackage
        lastReportedActivePackage = pkg
        runCatching {
            val extras = Bundle().apply {
                putString(EXTRA_PACKAGE_NAME, pkg)
            }
            context.contentResolver.call(providerUri, METHOD_REPORT_ACTIVE_PACKAGE, null, extras)
        }.onFailure {
            lastReportedActivePackage = prev
        }
    }
}
