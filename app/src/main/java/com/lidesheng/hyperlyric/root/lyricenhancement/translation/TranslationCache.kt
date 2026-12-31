// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.translation

import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheDetail
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheDetailLabels
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCachePageResult
import com.lidesheng.hyperlyric.root.lyricenhancement.CacheEntryRecord
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementCacheStore
import com.lidesheng.hyperlyric.root.utils.HookLogger
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections

/**
 * AI 翻译缓存（基于 SQLite [LyricEnhancementCacheStore]）。
 */
internal class TranslationCache(
    private val storage: LyricEnhancementCacheStore,
) {
    private companion object {
        const val LOG_TAG = "LyricEnhancement/AiTranslation/Cache"
        const val MAX_MEMORY_ENTRIES = 1_000
        val KEY_PATTERN = Regex("[0-9a-f]{64}")
        const val UNKNOWN_TITLE = "未知歌曲"
    }

    private val lock = Any()
    private val memory: MutableMap<String, List<TranslationItem>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, List<TranslationItem>>(64, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<String, List<TranslationItem>>?
                ): Boolean = size > MAX_MEMORY_ENTRIES
            }
        )
    private var generation: Long = 0L

    fun currentGeneration(): Long = synchronized(lock) { generation }

    fun get(
        key: String,
        title: String? = null,
        artist: String? = null,
    ): CacheLookup? = synchronized(lock) {
        memory[key]?.let {
            if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
                storage.touchEntryMetadata(key, title = title, artist = artist)
            }
            return@synchronized CacheLookup(it, fromMemory = true)
        }
        val raw = storage.getBody(key) ?: return@synchronized null
        val items = decode(raw)
        if (items.isNullOrEmpty()) {
            HookLogger.w(LOG_TAG, "翻译缓存内容损坏，已删除")
            storage.removeEntry(key)
            return@synchronized null
        }
        memory[key] = items
        if (!title.isNullOrBlank() || !artist.isNullOrBlank()) {
            storage.touchEntryMetadata(key, title = title, artist = artist)
        }
        CacheLookup(items, fromMemory = false)
    }

    fun put(
        key: String,
        items: List<TranslationItem>,
        expectedGeneration: Long = currentGeneration(),
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        targetLanguage: String? = null,
        modelName: String? = null,
    ) {
        if (items.isEmpty()) return
        synchronized(lock) {
            if (generation != expectedGeneration) {
                HookLogger.d(LOG_TAG, "缓存已清理，丢弃过期翻译结果")
                return
            }
            val encoded = encode(items)
            val details = buildList {
                targetLanguage?.trim()?.takeIf { it.isNotBlank() }?.let {
                    add(
                        LyricEnhancementCacheDetail(
                            LyricEnhancementCacheDetailLabels.AI_TRANSLATION_LANGUAGE,
                            it,
                        ),
                    )
                }
                modelName?.trim()?.takeIf { it.isNotBlank() }?.let {
                    add(
                        LyricEnhancementCacheDetail(
                            LyricEnhancementCacheDetailLabels.AI_TRANSLATION_MODEL,
                            it,
                        ),
                    )
                }
            }
            val record = CacheEntryRecord(
                key = key,
                title = title.orEmpty().ifBlank { UNKNOWN_TITLE },
                artist = artist.orEmpty().ifBlank { null },
                album = album.orEmpty().ifBlank { null },
                updatedAtEpochMs = System.currentTimeMillis(),
                details = details,
            )
            if (storage.putEntry(record, encoded)) {
                memory[key] = items
            }
        }
    }

    /** Internal invalid-cache cleanup; unlike page deletion it accepts a semantic cache key. */
    fun remove(key: String) = synchronized(lock) {
        generation++
        memory.remove(key)
        storage.removeEntry(key)
    }

    fun listEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult = synchronized(lock) {
        storage.listEntries(offset, limit)
    }

    fun clearEntry(entryId: String): Boolean = synchronized(lock) {
        if (!KEY_PATTERN.matches(entryId)) return@synchronized false
        generation++
        memory.remove(entryId)
        storage.removeEntry(entryId)
    }

    fun clear(): Boolean = synchronized(lock) {
        generation++
        memory.clear()
        storage.clear()
    }

    private fun encode(items: List<TranslationItem>): String = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject().put("index", item.index).put("trans", item.trans))
        }
    }.toString()

    private fun decode(raw: String): List<TranslationItem>? = runCatching {
        val array = JSONArray(raw)
        buildList(array.length()) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                if (!item.has("index") || !item.has("trans")) continue
                val text = item.optString("trans", "").trim()
                if (text.isNotBlank()) add(TranslationItem(item.optInt("index"), text))
            }
        }.takeIf { it.isNotEmpty() }
    }.getOrNull()

    data class CacheLookup(
        val items: List<TranslationItem>,
        val fromMemory: Boolean,
    )
}
