// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.util.AtomicFile
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementConstants
import com.lidesheng.hyperlyric.root.utils.HookLogger
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * One-time migration from legacy flat `.cache` files + JSON index to SQLite.
 *
 * - AMLL: imports valid entries from `ttml.index.v1`.
 * - AI translation: legacy entries cannot be recomputed to the v3 key (original
 *   lyric lines were not persisted), so old files are deleted directly.
 *
 * Kept intentionally standalone so it can be deleted cleanly once legacy installs
 * are no longer supported: remove this file and its single call in
 * [SqliteLyricEnhancementCache].
 */
internal object LegacyCacheMigration {
    private const val MARKER_FILE = ".migrated_v1"
    private const val LEGACY_EXTENSION = ".cache"
    private const val MAX_LEGACY_VALUE_BYTES = 1_500_000
    private const val UNKNOWN_TITLE = "未知歌曲"
    private val HEX_KEY_PATTERN = Regex("[0-9a-f]{64}")

    private const val AMLL_INDEX_KEY = "ttml.index.v1"
    private const val AMLL_ENTRY_PREFIX = "ttml.entry.v1."

    fun migrateIfNeeded(
        directory: File,
        featureId: String,
        db: SQLiteDatabase,
        logTag: String,
    ) {
        val marker = File(directory, MARKER_FILE)
        if (marker.exists()) return
        val legacyFiles = listLegacyFiles(directory)
        if (legacyFiles.isEmpty()) {
            writeMarker(marker)
            return
        }

        val migratedCount = if (featureId == LyricEnhancementConstants.AMLL_TTML_FEATURE_ID) {
            runCatching { migrateAmll(directory, db) }
                .onFailure { error ->
                    HookLogger.w(logTag, "旧歌词增强缓存迁移失败，已作废跳过: feature=$featureId", error)
                }
                .getOrNull()
        } else {
            // AI translation legacy keys cannot be recomputed without original lyric lines.
            0
        }

        deleteLegacyFiles(legacyFiles)
        writeMarker(marker)
        if (migratedCount != null) {
            HookLogger.i(logTag, "旧歌词增强缓存迁移完成: feature=$featureId, count=$migratedCount")
        }
    }

    private fun migrateAmll(directory: File, db: SQLiteDatabase): Int {
        val indexRaw = readLegacyValue(directory, AMLL_INDEX_KEY) ?: return 0
        val json = JSONObject(indexRaw)
        val entries = json.optJSONArray("entries") ?: return 0
        var imported = 0
        db.beginTransaction()
        try {
            for (i in 0 until entries.length()) {
                val item = entries.optJSONObject(i) ?: continue
                val key = item.optString("key", "").takeIf(HEX_KEY_PATTERN::matches) ?: continue
                val body = readLegacyValue(directory, AMLL_ENTRY_PREFIX + key) ?: continue
                val bytes = body.toByteArray(Charsets.UTF_8).size
                if (bytes > MAX_LEGACY_VALUE_BYTES) continue
                val values = ContentValues().apply {
                    put("key", key)
                    put("title", item.optString("title", "").trim().ifBlank { UNKNOWN_TITLE })
                    val artist = item.optString("artist", "").trim().takeIf { it.isNotBlank() }
                    if (artist == null) putNull("artist") else put("artist", artist)
                    putNull("album")
                    putNull("duration_ms")
                    put("size_bytes", bytes.toLong())
                    val updatedAt = item.optLong("updatedAtEpochMs", 0L)
                        .takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                    put("updated_at", updatedAt)
                    val details = item.optJSONArray("details")?.takeIf { it.length() > 0 }?.toString()
                    if (details == null) putNull("details_json") else put("details_json", details)
                    put("body", body)
                }
                if (db.insertWithOnConflict(
                        "entries",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_IGNORE,
                    ) != -1L
                ) {
                    imported++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return imported
    }

    private fun listLegacyFiles(directory: File): List<File> =
        directory.listFiles()
            ?.filter {
                it.isFile && (it.name.endsWith(LEGACY_EXTENSION) || it.name.endsWith(".bak"))
            }
            .orEmpty()

    private fun deleteLegacyFiles(files: List<File>) {
        files.forEach { file ->
            try {
                file.delete()
            } catch (_: Throwable) {
            }
        }
    }

    private fun readLegacyValue(directory: File, legacyKey: String): String? {
        val file = File(directory, sha256(legacyKey) + LEGACY_EXTENSION)
        val backup = File(file.path + ".bak")
        if (!file.isFile && !backup.isFile) return null
        return runCatching {
            AtomicFile(file).openRead().use { input ->
                input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun writeMarker(marker: File) {
        try {
            marker.parentFile?.mkdirs()
            marker.writeText("migrated")
        } catch (_: Throwable) {
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}