// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheDetail
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheEntry
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCachePageResult
import com.lidesheng.hyperlyric.root.utils.HookLogger
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File

internal data class CacheEntryRecord(
    val key: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val sizeBytes: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val details: List<LyricEnhancementCacheDetail> = emptyList(),
)

internal data class CacheStats(
    val totalCount: Int,
    val totalSizeBytes: Long,
)

internal interface LyricEnhancementCacheStore : Closeable {
    fun getBody(key: String): String?

    fun putEntry(record: CacheEntryRecord, body: String): Boolean

    fun touchEntryMetadata(
        key: String,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        durationMs: Long? = null,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    )

    fun removeEntry(key: String): Boolean

    fun listEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult

    fun stats(): CacheStats

    fun getMeta(namespace: String, metaKey: String): String?

    fun putMeta(namespace: String, metaKey: String, metaValue: String): Boolean

    fun enforceLimit()

    fun clear(): Boolean

    override fun close() {}
}

/**
 * SQLite-backed lyric enhancement cache (one WAL database per feature).
 *
 * Design:
 * - `entries` stores index metadata AND UTF-8 `body` in a single table so every
 *   put / delete / clear / eviction is atomic inside one SQLite transaction with
 *   zero index-to-file orphan drift.
 * - `meta` stores internal auxiliary mappings (AMLL `resolve` / `qqid`) separately
 *   so they never pollute list views or count toward entry totals/size.
 * - `MAX_VALUE_BYTES` is capped at 1.5 MB to stay safely under Android's ~2 MB
 *   `CursorWindow` limit when reading `body`.
 */
internal class SqliteLyricEnhancementCache(
    private val directory: File,
    private val featureId: String,
    private val logTag: String,
    private val maxEntriesProvider: () -> Int = { DEFAULT_MAX_ENTRIES },
    private val maxMetaEntries: Int = DEFAULT_MAX_META_ENTRIES,
) : LyricEnhancementCacheStore {

    companion object {
        private const val CACHE_ROOT_DIRECTORY = "hyperlyric_lyric_enhancement_cache"
        private const val DB_FILE_NAME = "cache.db"
        private const val SCHEMA_VERSION = 1
        private val enhancementIdPattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
        private const val MAX_VALUE_BYTES = 1_500_000
        private const val DEFAULT_MAX_ENTRIES = 9_394
        private const val DEFAULT_MAX_META_ENTRIES = 1_000
        private const val MAX_DETAILS_PER_ENTRY = 10
        private const val MAX_DETAIL_LABEL_LENGTH = 32
        private const val MAX_DETAIL_VALUE_LENGTH = 120
        private const val UNKNOWN_TITLE = "未知歌曲"

        fun directory(context: Context, enhancementId: String): File {
            require(enhancementIdPattern.matches(enhancementId)) {
                "Invalid lyric enhancement id"
            }
            return File(File(context.filesDir, CACHE_ROOT_DIRECTORY), enhancementId)
        }
    }

    private val lock = Any()
    private val dbFile = File(directory, DB_FILE_NAME)
    private var database: SQLiteDatabase? = null

    init {
        HookLogger.d(logTag, "歌词增强 SQLite 缓存路径: ${dbFile.absolutePath}")
        synchronized(lock) {
            val db = openDatabaseLocked()
            if (db != null) {
                LegacyCacheMigration.migrateIfNeeded(
                    directory = directory,
                    featureId = featureId,
                    db = db,
                    logTag = logTag,
                )
            }
        }
    }

    override fun getBody(key: String): String? = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized null
        runCatching {
            db.rawQuery(
                "SELECT body FROM entries WHERE key = ? LIMIT 1",
                arrayOf(key),
            ).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                cursor.getString(0)?.takeIf { it.isNotEmpty() }
            }
        }.onFailure { error ->
            HookLogger.w(logTag, "读取 SQLite 缓存正文失败: key=$key", error)
        }.getOrNull()
    }

    override fun putEntry(record: CacheEntryRecord, body: String): Boolean {
        if (body.isEmpty() || record.key.isBlank()) return false
        val bodyBytes = body.toByteArray(Charsets.UTF_8).size
        if (bodyBytes > MAX_VALUE_BYTES) {
            HookLogger.w(logTag, "缓存正文超限，跳过写入: key=${record.key}, bytes=$bodyBytes")
            return false
        }
        return synchronized(lock) {
            val db = openDatabaseLocked() ?: return@synchronized false
            runCatching {
                val values = ContentValues().apply {
                    put("key", record.key)
                    put("title", record.title.ifBlank { UNKNOWN_TITLE })
                    if (record.artist.isNullOrBlank()) putNull("artist") else put("artist", record.artist)
                    if (record.album.isNullOrBlank()) putNull("album") else put("album", record.album)
                    val duration = record.durationMs?.takeIf { it > 0L }
                    if (duration == null) putNull("duration_ms") else put("duration_ms", duration)
                    put("size_bytes", bodyBytes.toLong())
                    put("updated_at", record.updatedAtEpochMs)
                    val detailsJson = encodeDetails(record.details)
                    if (detailsJson == null) putNull("details_json") else put("details_json", detailsJson)
                    put("body", body)
                }
                db.beginTransaction()
                try {
                    db.insertWithOnConflict(
                        "entries",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                    evictEntriesLocked(db)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                true
            }.onFailure { error ->
                HookLogger.w(logTag, "写入 SQLite 缓存失败: key=${record.key}", error)
            }.getOrDefault(false)
        }
    }

    override fun touchEntryMetadata(
        key: String,
        title: String?,
        artist: String?,
        album: String?,
        durationMs: Long?,
        updatedAtEpochMs: Long,
    ) = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized
        runCatching {
            val values = ContentValues().apply {
                put("updated_at", updatedAtEpochMs)
                if (!title.isNullOrBlank()) put("title", title)
                if (!artist.isNullOrBlank()) put("artist", artist)
                if (!album.isNullOrBlank()) put("album", album)
                if (durationMs != null && durationMs > 0L) put("duration_ms", durationMs)
            }
            db.update("entries", values, "key = ?", arrayOf(key))
        }.onFailure { error ->
            HookLogger.w(logTag, "更新 SQLite 缓存元数据失败: key=$key", error)
        }
        Unit
    }

    override fun removeEntry(key: String): Boolean = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized false
        runCatching {
            db.beginTransaction()
            try {
                val deleted = db.delete("entries", "key = ?", arrayOf(key))
                db.setTransactionSuccessful()
                deleted > 0
            } finally {
                db.endTransaction()
            }
        }.onFailure { error ->
            HookLogger.w(logTag, "删除 SQLite 缓存失败: key=$key", error)
        }.getOrDefault(false)
    }

    override fun listEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult =
        synchronized(lock) {
            val safeOffset = offset.coerceAtLeast(0)
            val safeLimit = limit.coerceIn(1, 100)
            val db = openDatabaseLocked()
                ?: return@synchronized LyricEnhancementCachePageResult(
                    entries = emptyList(),
                    totalCount = 0,
                    totalSizeBytes = 0L,
                    offset = safeOffset,
                    hasMore = false,
                )
            runCatching {
                val currentStats = queryStatsLocked(db)
                val entries = buildList {
                    db.rawQuery(
                        """
                        SELECT key, title, artist, size_bytes, updated_at, details_json
                        FROM entries
                        ORDER BY updated_at DESC, key ASC
                        LIMIT ? OFFSET ?
                        """.trimIndent(),
                        arrayOf(safeLimit.toString(), safeOffset.toString()),
                    ).use { cursor ->
                        while (cursor.moveToNext()) {
                            add(
                                LyricEnhancementCacheEntry(
                                    id = cursor.getString(0),
                                    title = cursor.getString(1)?.ifBlank { UNKNOWN_TITLE }
                                        ?: UNKNOWN_TITLE,
                                    artist = if (cursor.isNull(2)) null else cursor.getString(2),
                                    sizeBytes = cursor.getLong(3).coerceAtLeast(0L),
                                    updatedAtEpochMs = cursor.getLong(4).takeIf { it > 0L },
                                    details = if (cursor.isNull(5)) {
                                        emptyList()
                                    } else {
                                        decodeDetails(cursor.getString(5))
                                    },
                                ),
                            )
                        }
                    }
                }
                LyricEnhancementCachePageResult(
                    entries = entries,
                    totalCount = currentStats.totalCount,
                    totalSizeBytes = currentStats.totalSizeBytes,
                    offset = safeOffset,
                    hasMore = safeOffset + entries.size < currentStats.totalCount,
                )
            }.getOrElse { error ->
                HookLogger.w(logTag, "查询 SQLite 缓存列表失败", error)
                LyricEnhancementCachePageResult(
                    entries = emptyList(),
                    totalCount = 0,
                    totalSizeBytes = 0L,
                    offset = safeOffset,
                    hasMore = false,
                )
            }
        }

    override fun stats(): CacheStats = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized CacheStats(0, 0L)
        runCatching { queryStatsLocked(db) }.getOrDefault(CacheStats(0, 0L))
    }

    override fun getMeta(namespace: String, metaKey: String): String? = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized null
        runCatching {
            db.rawQuery(
                "SELECT meta_value FROM meta WHERE namespace = ? AND meta_key = ? LIMIT 1",
                arrayOf(namespace, metaKey),
            ).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                cursor.getString(0)?.takeIf { it.isNotBlank() }
            }
        }.onFailure { error ->
            HookLogger.w(logTag, "读取 SQLite 元数据失败: ns=$namespace, key=$metaKey", error)
        }.getOrNull()
    }

    override fun putMeta(namespace: String, metaKey: String, metaValue: String): Boolean {
        if (namespace.isBlank() || metaKey.isBlank() || metaValue.isBlank()) return false
        return synchronized(lock) {
            val db = openDatabaseLocked() ?: return@synchronized false
            runCatching {
                val values = ContentValues().apply {
                    put("namespace", namespace)
                    put("meta_key", metaKey)
                    put("meta_value", metaValue)
                    put("updated_at", System.currentTimeMillis())
                }
                db.beginTransaction()
                try {
                    db.insertWithOnConflict(
                        "meta",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                    evictMetaLocked(db)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                true
            }.onFailure { error ->
                HookLogger.w(logTag, "写入 SQLite 元数据失败: ns=$namespace, key=$metaKey", error)
            }.getOrDefault(false)
        }
    }

    override fun enforceLimit() = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized
        runCatching {
            db.beginTransaction()
            try {
                evictEntriesLocked(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }.onFailure { error ->
            HookLogger.w(logTag, "执行 SQLite 缓存上限淘汰失败", error)
        }
        Unit
    }

    override fun clear(): Boolean = synchronized(lock) {
        val db = openDatabaseLocked() ?: return@synchronized false
        runCatching {
            db.beginTransaction()
            try {
                db.delete("entries", null, null)
                db.delete("meta", null, null)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            true
        }.onFailure { error ->
            HookLogger.w(logTag, "清空 SQLite 缓存失败", error)
        }.getOrDefault(false)
    }

    override fun close() = synchronized(lock) {
        try { database?.close() } catch (_: Throwable) {}
        database = null
    }

    private fun openDatabaseLocked(): SQLiteDatabase? {
        database?.takeIf { it.isOpen }?.let { return it }
        return runCatching {
            if (!directory.exists() && !directory.mkdirs()) {
                error("无法创建歌词增强缓存目录: ${directory.absolutePath}")
            }
            val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            try { db.enableWriteAheadLogging() } catch (_: Throwable) {}
            ensureSchema(db)
            database = db
            db
        }.onFailure { error ->
            HookLogger.w(logTag, "打开 SQLite 缓存数据库失败", error)
        }.getOrNull()
    }

    private fun ensureSchema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS entries (
                key TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT,
                album TEXT,
                duration_ms INTEGER,
                size_bytes INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                details_json TEXT,
                body TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_entries_updated_at ON entries(updated_at DESC, key ASC)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS meta (
                namespace TEXT NOT NULL,
                meta_key TEXT NOT NULL,
                meta_value TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (namespace, meta_key)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_meta_updated_at ON meta(updated_at ASC)",
        )
        if (db.version < SCHEMA_VERSION) {
            db.version = SCHEMA_VERSION
        }
    }

    private fun queryStatsLocked(db: SQLiteDatabase): CacheStats =
        db.rawQuery("SELECT COUNT(*), COALESCE(SUM(size_bytes), 0) FROM entries", null)
            .use { cursor ->
                if (!cursor.moveToFirst()) return@use CacheStats(0, 0L)
                CacheStats(
                    totalCount = cursor.getInt(0).coerceAtLeast(0),
                    totalSizeBytes = cursor.getLong(1).coerceAtLeast(0L),
                )
            }

    private fun evictEntriesLocked(db: SQLiteDatabase) {
        val limit = maxEntriesProvider().coerceAtLeast(1)
        val currentCount = db.rawQuery("SELECT COUNT(*) FROM entries", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (currentCount <= limit) return
        val overflow = currentCount - limit
        db.execSQL(
            """
            DELETE FROM entries
            WHERE key IN (
                SELECT key FROM entries
                ORDER BY updated_at ASC, key ASC
                LIMIT ?
            )
            """.trimIndent(),
            arrayOf(overflow),
        )
    }

    private fun evictMetaLocked(db: SQLiteDatabase) {
        val count = db.rawQuery("SELECT COUNT(*) FROM meta", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count <= maxMetaEntries) return
        val overflow = count - maxMetaEntries
        db.execSQL(
            """
            DELETE FROM meta
            WHERE rowid IN (
                SELECT rowid FROM meta
                ORDER BY updated_at ASC
                LIMIT ?
            )
            """.trimIndent(),
            arrayOf(overflow),
        )
    }

    private fun encodeDetails(details: List<LyricEnhancementCacheDetail>): String? {
        val safe = details.asSequence()
            .mapNotNull { detail ->
                val label = detail.label.trim().takeIf { it.isNotBlank() }?.take(MAX_DETAIL_LABEL_LENGTH)
                    ?: return@mapNotNull null
                val value = detail.value.trim().takeIf { it.isNotBlank() }?.take(MAX_DETAIL_VALUE_LENGTH)
                    ?: return@mapNotNull null
                LyricEnhancementCacheDetail(label, value)
            }
            .take(MAX_DETAILS_PER_ENTRY)
            .toList()
        if (safe.isEmpty()) return null
        return JSONArray().apply {
            safe.forEach { detail ->
                put(JSONObject().put("label", detail.label).put("value", detail.value))
            }
        }.toString()
    }

    private fun decodeDetails(raw: String): List<LyricEnhancementCacheDetail> = runCatching {
        val array = JSONArray(raw)
        buildList(array.length()) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val label = item.optString("label", "").trim()
                val value = item.optString("value", "").trim()
                if (label.isNotBlank() && value.isNotBlank()) {
                    add(
                        LyricEnhancementCacheDetail(
                            label = label.take(MAX_DETAIL_LABEL_LENGTH),
                            value = value.take(MAX_DETAIL_VALUE_LENGTH),
                        ),
                    )
                }
            }
        }.take(MAX_DETAILS_PER_ENTRY)
    }.getOrDefault(emptyList())
}
