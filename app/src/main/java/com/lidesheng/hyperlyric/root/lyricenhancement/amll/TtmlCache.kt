// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheDetail
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCachePageResult
import com.lidesheng.hyperlyric.root.lyricenhancement.CacheEntryRecord
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementCacheStore
import com.lidesheng.hyperlyric.root.utils.HookLogger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Collections

/**
 * AMLL TTML 缓存（基于 SQLite [LyricEnhancementCacheStore]）。
 *
 * - 正文与元数据统一存放在 `entries` 表，单事务写入/删除/淘汰，避免索引与文件漂移。
 * - `resolve` 与 `qqid` 内部映射放在独立的 `meta` 表，不污染列表与总览统计。
 */
internal class TtmlCache(
    private val storage: LyricEnhancementCacheStore,
) {
    companion object {
        private const val LOG_TAG = "LyricEnhancement/AmllTtml/Cache"
        private const val SCHEMA_PREFIX = "amll.ttml.v2"
        private const val META_NS_RESOLVE = "resolve"
        private const val META_NS_QQID = "qqid"
        private const val MAX_MEMORY_ENTRIES = 256
        private val PHYSICAL_KEY_PATTERN = Regex("[0-9a-f]{64}")
        private const val UNKNOWN_TITLE = "未知歌曲"

        fun exactKey(platform: AmllPlatformIdField, songId: String): String =
            SCHEMA_PREFIX + "|exact|" + platform.name + "|" + songId

        fun searchKey(title: String, artist: String): String {
            val normalizedTitle = escapeKeyPart(title.trim().replace(Regex("\\s+"), " "))
            val normalizedArtist = escapeKeyPart(artist.trim().replace(Regex("\\s+"), " "))
            return SCHEMA_PREFIX + "|search|" + normalizedTitle + "|" + normalizedArtist
        }

        private fun escapeKeyPart(value: String): String =
            value.replace("%", "%25").replace("|", "%7C")

        fun shortKey(semanticKey: String): String =
            semanticKey.removePrefix(SCHEMA_PREFIX + "|")
    }

    private val lock = Any()
    private val memory = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(16, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, String>?
            ): Boolean = size > MAX_MEMORY_ENTRIES
        }
    )
    private var generation = 0L

    data class CacheLookup(
        val ttml: String,
        val fromMemory: Boolean,
    )

    fun currentGeneration(): Long = synchronized(lock) { generation }

    fun get(
        semanticKey: String,
        title: String? = null,
        artist: String? = null,
    ): CacheLookup? = synchronized(lock) {
        val physicalKey = physicalKeyOf(semanticKey)
        memory[physicalKey]?.let {
            if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
                storage.touchEntryMetadata(physicalKey, title = title, artist = artist)
            }
            return@synchronized CacheLookup(it, true)
        }
        val raw = storage.getBody(physicalKey) ?: return@synchronized null
        memory[physicalKey] = raw
        if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
            storage.touchEntryMetadata(physicalKey, title = title, artist = artist)
        }
        CacheLookup(raw, false)
    }

    fun put(
        semanticKey: String,
        ttml: String,
        expectedGeneration: Long = currentGeneration(),
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        durationMs: Long? = null,
        details: List<LyricEnhancementCacheDetail> = emptyList(),
    ) {
        if (ttml.isEmpty()) return
        synchronized(lock) {
            if (generation != expectedGeneration) {
                HookLogger.d(LOG_TAG, "缓存已清理，丢弃过期写入: key=" + shortKey(semanticKey))
                return
            }
            val physicalKey = physicalKeyOf(semanticKey)
            val record = CacheEntryRecord(
                key = physicalKey,
                title = title.orEmpty().ifBlank { UNKNOWN_TITLE },
                artist = artist.orEmpty().ifBlank { null },
                album = album.orEmpty().ifBlank { null },
                durationMs = durationMs?.takeIf { it > 0L },
                updatedAtEpochMs = System.currentTimeMillis(),
                details = details,
            )
            if (storage.putEntry(record, ttml)) {
                memory[physicalKey] = ttml
            }
        }
    }

    fun getResolve(songId: String): String? = synchronized(lock) {
        storage.getMeta(META_NS_RESOLVE, songId)
    }

    fun putResolve(
        songId: String,
        platformName: String,
        expectedGeneration: Long = currentGeneration(),
    ) = synchronized(lock) {
        if (generation != expectedGeneration) {
            HookLogger.d(LOG_TAG, "缓存已清理，丢弃过期平台探测写入: songId=$songId")
            return@synchronized
        }
        storage.putMeta(META_NS_RESOLVE, songId, platformName)
    }

    fun getQqCounterpart(known: String): String? = synchronized(lock) {
        storage.getMeta(META_NS_QQID, known)
    }

    fun putQqCounterpart(
        known: String,
        value: String,
        expectedGeneration: Long = currentGeneration(),
    ) = synchronized(lock) {
        if (generation != expectedGeneration) {
            HookLogger.d(LOG_TAG, "缓存已清理，丢弃过期 QQ ID 转换写入: known=$known")
            return@synchronized
        }
        storage.putMeta(META_NS_QQID, known, value)
    }

    /** Internal semantic-key removal used only when a cache body is found to be invalid. */
    fun remove(semanticKey: String) = synchronized(lock) {
        generation++
        val physicalKey = physicalKeyOf(semanticKey)
        memory.remove(physicalKey)
        storage.removeEntry(physicalKey)
    }

    fun listEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult = synchronized(lock) {
        storage.listEntries(offset, limit)
    }

    fun clearEntry(entryId: String): Boolean = synchronized(lock) {
        if (!PHYSICAL_KEY_PATTERN.matches(entryId)) return@synchronized false
        generation++
        memory.remove(entryId)
        storage.removeEntry(entryId)
    }

    fun clear(): Boolean = synchronized(lock) {
        generation++
        memory.clear()
        storage.clear()
    }

    fun physicalKeyOf(semanticKey: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(semanticKey.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}
