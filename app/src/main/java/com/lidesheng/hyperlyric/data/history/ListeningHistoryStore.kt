// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.data.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.lidesheng.hyperlyric.common.history.ListeningPlayEventPayload
import com.lidesheng.hyperlyric.utils.LogManager
import java.io.Closeable
import java.io.File

/**
 * App 进程本地听歌记录 SQLite 存储（WAL 模式）。
 *
 * 表结构：
 * - `tracks`: 曲目维度表（去重，累计总时长、有效播放次数、封面主/副色）
 * - `track_lyric_lines`: 同曲原词去重表（仅原词，不存翻译，记录行级播放次数）
 * - `play_events`: 播放流水事实表（含所有 >= 1s 的播放，带 event_uuid 保证重试幂等与未来同步兼容）
 */
class ListeningHistoryStore internal constructor(
    private val directory: File,
) : Closeable {

    companion object {
        private const val TAG = "ListeningHistoryStore"
        private const val DIR_NAME = "hyperlyric_listening_history"
        private const val DB_FILE_NAME = "listening_history.db"
        private const val SCHEMA_VERSION = 1

        @Volatile
        private var instance: ListeningHistoryStore? = null

        fun getInstance(context: Context): ListeningHistoryStore {
            return instance ?: synchronized(this) {
                instance ?: ListeningHistoryStore(
                    directory = File(context.applicationContext.filesDir, DIR_NAME),
                ).also { instance = it }
            }
        }
    }

    private val lock = Any()
    private val dbFile = File(directory, DB_FILE_NAME)
    private var database: SQLiteDatabase? = null

    fun recordEvent(payload: ListeningPlayEventPayload): Boolean {
        if (payload.eventUuid.isBlank() ||
            payload.trackKey.isBlank() ||
            payload.title.isBlank() ||
            payload.playedMs <= 0L
        ) {
            return false
        }

        return synchronized(lock) {
            val db = openDatabaseLocked() ?: return@synchronized false
            runCatching {
                db.beginTransaction()
                try {
                    val eventValues = ContentValues().apply {
                        put("event_uuid", payload.eventUuid)
                        put("track_key", payload.trackKey)
                        if (payload.packageName.isNullOrBlank()) {
                            putNull("package_name")
                        } else {
                            put("package_name", payload.packageName)
                        }
                        put("started_at", payload.startedAt)
                        put("ended_at", payload.endedAt)
                        put("tz_offset_min", payload.tzOffsetMin)
                        put("played_ms", payload.playedMs)
                        put("duration_ms", payload.durationMs.coerceAtLeast(0L))
                        put("max_position_ms", payload.maxPositionMs.coerceAtLeast(0L))
                        put("playback_speed", payload.playbackSpeed.toDouble())
                        put("is_effective", if (payload.isEffective) 1 else 0)
                        put("is_completed", if (payload.isCompleted) 1 else 0)
                        put("output_device_type", payload.outputDeviceType)
                        if (payload.outputDeviceName.isNullOrBlank()) {
                            putNull("output_device_name")
                        } else {
                            put("output_device_name", payload.outputDeviceName)
                        }
                    }

                    val insertedRowId = db.insertWithOnConflict(
                        "play_events",
                        null,
                        eventValues,
                        SQLiteDatabase.CONFLICT_IGNORE,
                    )
                    if (insertedRowId == -1L) {
                        // Duplicate event_uuid from IPC retry; treat as already recorded.
                        db.setTransactionSuccessful()
                        return@runCatching true
                    }

                    upsertTrackLocked(db, payload)
                    upsertLyricLinesLocked(db, payload)

                    db.setTransactionSuccessful()
                    true
                } finally {
                    db.endTransaction()
                }
            }.onFailure { error ->
                LogManager.w(TAG, "写入听歌记录失败: key=${payload.trackKey}", error)
            }.getOrDefault(false)
        }
    }

    private fun upsertTrackLocked(db: SQLiteDatabase, payload: ListeningPlayEventPayload) {
        val effectiveDelta = if (payload.isEffective) 1L else 0L
        val duration = payload.durationMs.takeIf { it > 0L }
        db.execSQL(
            """
            INSERT INTO tracks (
                track_key, title, artist, album, duration_ms, is_pure_music,
                primary_color, secondary_color,
                first_heard_at, last_heard_at, effective_play_count, total_played_ms
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(track_key) DO UPDATE SET
                title = CASE WHEN length(excluded.title) > 0 THEN excluded.title ELSE tracks.title END,
                artist = COALESCE(NULLIF(excluded.artist, ''), tracks.artist),
                album = COALESCE(NULLIF(excluded.album, ''), tracks.album),
                duration_ms = CASE WHEN excluded.duration_ms > 0 THEN excluded.duration_ms ELSE tracks.duration_ms END,
                is_pure_music = CASE WHEN excluded.is_pure_music = 0 THEN 0 ELSE tracks.is_pure_music END,
                primary_color = COALESCE(excluded.primary_color, tracks.primary_color),
                secondary_color = COALESCE(excluded.secondary_color, tracks.secondary_color),
                first_heard_at = MIN(tracks.first_heard_at, excluded.first_heard_at),
                last_heard_at = MAX(tracks.last_heard_at, excluded.last_heard_at),
                effective_play_count = tracks.effective_play_count + excluded.effective_play_count,
                total_played_ms = tracks.total_played_ms + excluded.total_played_ms
            """.trimIndent(),
            arrayOf<Any?>(
                payload.trackKey,
                payload.title,
                payload.artist,
                payload.album,
                duration ?: 0L,
                if (payload.isPureMusic) 1 else 0,
                payload.primaryColor,
                payload.secondaryColor,
                payload.startedAt,
                payload.endedAt,
                effectiveDelta,
                payload.playedMs,
            ),
        )
    }

    private fun upsertLyricLinesLocked(db: SQLiteDatabase, payload: ListeningPlayEventPayload) {
        if (payload.lyricLines.isEmpty()) return
        val stmt = db.compileStatement(
            """
            INSERT INTO track_lyric_lines (
                track_key, line_hash, line_order, line_text, play_count, last_heard_at
            ) VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(track_key, line_hash) DO UPDATE SET
                line_order = MIN(track_lyric_lines.line_order, excluded.line_order),
                play_count = track_lyric_lines.play_count + excluded.play_count,
                last_heard_at = MAX(track_lyric_lines.last_heard_at, excluded.last_heard_at)
            """.trimIndent()
        )
        try {
            for (line in payload.lyricLines) {
                if (line.lineHash.isBlank() || line.lineText.isBlank() || line.playCount <= 0) continue
                stmt.clearBindings()
                stmt.bindString(1, payload.trackKey)
                stmt.bindString(2, line.lineHash)
                stmt.bindLong(3, line.lineOrder.toLong())
                stmt.bindString(4, line.lineText)
                stmt.bindLong(5, line.playCount.toLong())
                stmt.bindLong(6, payload.endedAt)
                stmt.execute()
            }
        } finally {
            stmt.close()
        }
    }

    private fun openDatabaseLocked(): SQLiteDatabase? {
        database?.takeIf { it.isOpen }?.let { return it }
        return runCatching {
            if (!directory.exists()) {
                directory.mkdirs()
            }
            val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            db.enableWriteAheadLogging()
            db.execSQL("PRAGMA synchronous = NORMAL")
            db.execSQL("PRAGMA foreign_keys = ON")
            ensureSchemaLocked(db)
            database = db
            db
        }.onFailure { error ->
            LogManager.w(TAG, "打开听歌记录 SQLite 数据库失败: ${dbFile.absolutePath}", error)
        }.getOrNull()
    }

    private fun ensureSchemaLocked(db: SQLiteDatabase) {
        val currentVersion = db.version
        if (currentVersion >= SCHEMA_VERSION) return
        db.beginTransaction()
        try {
            if (currentVersion < 1) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tracks (
                        track_key TEXT PRIMARY KEY NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT,
                        album TEXT,
                        duration_ms INTEGER NOT NULL DEFAULT 0,
                        is_pure_music INTEGER NOT NULL DEFAULT 0,
                        primary_color INTEGER,
                        secondary_color INTEGER,
                        first_heard_at INTEGER NOT NULL,
                        last_heard_at INTEGER NOT NULL,
                        effective_play_count INTEGER NOT NULL DEFAULT 0,
                        total_played_ms INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS track_lyric_lines (
                        track_key TEXT NOT NULL,
                        line_hash TEXT NOT NULL,
                        line_order INTEGER NOT NULL,
                        line_text TEXT NOT NULL,
                        play_count INTEGER NOT NULL DEFAULT 0,
                        last_heard_at INTEGER NOT NULL,
                        PRIMARY KEY (track_key, line_hash)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS play_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        event_uuid TEXT NOT NULL UNIQUE,
                        track_key TEXT NOT NULL,
                        package_name TEXT,
                        started_at INTEGER NOT NULL,
                        ended_at INTEGER NOT NULL,
                        tz_offset_min INTEGER NOT NULL DEFAULT 0,
                        played_ms INTEGER NOT NULL,
                        duration_ms INTEGER NOT NULL DEFAULT 0,
                        max_position_ms INTEGER NOT NULL DEFAULT 0,
                        playback_speed REAL NOT NULL DEFAULT 1.0,
                        is_effective INTEGER NOT NULL DEFAULT 0,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        output_device_type TEXT NOT NULL DEFAULT 'UNKNOWN',
                        output_device_name TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_play_events_started_at ON play_events(started_at)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_play_events_track_key ON play_events(track_key)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_play_events_package_name ON play_events(package_name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_track_lyric_lines_track_key ON track_lyric_lines(track_key)")
            }
            db.version = SCHEMA_VERSION
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * 将当前听歌记录数据库执行 WAL checkpoint 后拷贝到目标文件，供备份打包使用。
     * 若当前尚无听歌记录数据库则返回 false。
     */
    fun exportSnapshotTo(destFile: File): Boolean = synchronized(lock) {
        if (!dbFile.exists() || dbFile.length() <= 0L) return@synchronized false
        val db = openDatabaseLocked() ?: return@synchronized false
        runCatching {
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                cursor.moveToFirst()
            }
            destFile.parentFile?.mkdirs()
            dbFile.copyTo(destFile, overwrite = true)
            destFile.exists() && destFile.length() > 0L
        }.onFailure { error ->
            LogManager.w(TAG, "导出听歌记录数据库快照失败", error)
            destFile.delete()
        }.getOrDefault(false)
    }

    /**
     * 校验并用备份文件原子替换当前听歌记录数据库。
     */
    fun importFromBackupFile(sourceFile: File): Boolean {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return false
        if (!isValidHistoryDatabase(sourceFile)) {
            LogManager.w(TAG, "备份中的听歌记录数据库校验未通过，已跳过恢复")
            return false
        }
        return synchronized(lock) {
            runCatching {
                try { database?.close() } catch (_: Throwable) {}
                database = null

                if (!directory.exists()) {
                    directory.mkdirs()
                }
                File(directory, "$DB_FILE_NAME-wal").delete()
                File(directory, "$DB_FILE_NAME-shm").delete()

                val tmpFile = File(directory, "$DB_FILE_NAME.restore.tmp")
                sourceFile.copyTo(tmpFile, overwrite = true)
                if (!tmpFile.renameTo(dbFile)) {
                    tmpFile.copyTo(dbFile, overwrite = true)
                    tmpFile.delete()
                }
                openDatabaseLocked() != null
            }.onFailure { error ->
                LogManager.w(TAG, "恢复听歌记录数据库失败", error)
            }.getOrDefault(false)
        }
    }

    private fun isValidHistoryDatabase(file: File): Boolean {
        return runCatching {
            SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            ).use { db ->
                val tables = HashSet<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table'",
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        tables.add(cursor.getString(0))
                    }
                }
                tables.contains("tracks") &&
                    tables.contains("track_lyric_lines") &&
                    tables.contains("play_events")
            }
        }.getOrDefault(false)
    }

    override fun close() {
        synchronized(lock) {
            try { database?.close() } catch (_: Throwable) {}
            database = null
        }
    }
}
