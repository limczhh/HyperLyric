// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheResultChannel
import com.lidesheng.hyperlyric.common.history.ListeningHistoryCodec
import com.lidesheng.hyperlyric.common.history.ListeningHistoryReportChannel
import com.lidesheng.hyperlyric.data.history.ListeningHistoryStore
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.common.source.MetadataReportChannel
import com.lidesheng.hyperlyric.common.source.MetadataSource

/** App-process endpoint for bounded cache-operation results submitted by SystemUI. */
class LyricEnhancementCacheResultProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return result(false)
        when (method) {
            LyricEnhancementCacheResultChannel.METHOD_SUBMIT -> {
                if (!isSystemUiCaller(context)) return result(false)
                return result(
                    LyricEnhancementCacheResultChannel.acceptFromSystemUi(
                        context = context,
                        requestId = extras?.getString(
                            LyricEnhancementCacheResultChannel.EXTRA_REQUEST_ID
                        ),
                        responseToken = extras?.getString(
                            LyricEnhancementCacheResultChannel.EXTRA_RESPONSE_TOKEN
                        ),
                        encodedResponse = extras?.getString(
                            LyricEnhancementCacheResultChannel.EXTRA_RESPONSE
                        )
                    )
                )
            }

            MetadataReportChannel.METHOD_REPORT_METADATA_PACKAGE -> {
                if (!isSystemUiCaller(context)) return result(false)
                val pkg = extras?.getString(MetadataReportChannel.EXTRA_PACKAGE_NAME).orEmpty()
                val priority = extras?.getInt(MetadataReportChannel.EXTRA_TIER_PRIORITY, Int.MAX_VALUE) ?: Int.MAX_VALUE
                val tier = when (priority) {
                    MetadataSource.Tier.LYRIC_INFO.priority -> MetadataSource.Tier.LYRIC_INFO
                    MetadataSource.Tier.LYRIC.priority -> MetadataSource.Tier.LYRIC
                    MetadataSource.Tier.DISPLAY_DESCRIPTION.priority -> MetadataSource.Tier.DISPLAY_DESCRIPTION
                    else -> MetadataSource.Tier.NONE
                }
                if (pkg.isBlank()) return result(false)
                ConfigRepository.init(context.applicationContext)
                if (tier == MetadataSource.Tier.NONE) {
                    ConfigRepository.removeDetectedMetadataPackage(context.applicationContext, pkg)
                } else {
                    ConfigRepository.recordDetectedMetadataPackage(context.applicationContext, pkg, tier)
                }
                return result(true)
            }

            MetadataReportChannel.METHOD_REPORT_SUPERLYRIC_PACKAGE -> {
                if (!isSystemUiCaller(context)) return result(false)
                val pkg = extras?.getString(MetadataReportChannel.EXTRA_PACKAGE_NAME).orEmpty()
                if (pkg.isBlank()) return result(false)
                ConfigRepository.init(context.applicationContext)
                ConfigRepository.recordDetectedSuperLyricPackage(context.applicationContext, pkg)
                return result(true)
            }

            MetadataReportChannel.METHOD_REPORT_ACTIVE_PACKAGE -> {
                if (!isSystemUiCaller(context)) return result(false)
                val pkg = extras?.getString(MetadataReportChannel.EXTRA_PACKAGE_NAME).orEmpty()
                if (pkg.isBlank()) return result(false)
                ConfigRepository.recordActivePackage(context.applicationContext, pkg)
                return result(true)
            }

            ListeningHistoryReportChannel.METHOD_RECORD_PLAY_EVENT -> {
                if (!isSystemUiCaller(context)) return result(false)
                val encoded = extras?.getString(ListeningHistoryReportChannel.EXTRA_PAYLOAD)
                val payload = ListeningHistoryCodec.decode(encoded) ?: return result(false)
                val saved = ListeningHistoryStore.getInstance(context.applicationContext)
                    .recordEvent(payload)
                return result(saved)
            }

            else -> return super.call(method, arg, extras)
        }
    }

    override fun getType(uri: Uri): String? = null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private fun isSystemUiCaller(context: Context): Boolean = runCatching {
        context.packageManager.getPackagesForUid(Binder.getCallingUid())
            ?.contains(SYSTEM_UI_PACKAGE) == true
    }.getOrDefault(false)

    private fun result(accepted: Boolean): Bundle = Bundle().apply {
        putBoolean(LyricEnhancementCacheResultChannel.EXTRA_ACCEPTED, accepted)
    }

    private companion object {
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    }
}
