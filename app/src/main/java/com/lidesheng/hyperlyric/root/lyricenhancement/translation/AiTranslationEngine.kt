// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.translation

import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCachePageResult
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementCacheStore
import com.lidesheng.hyperlyric.root.utils.HookLogger

internal class AiTranslationEngine(
    cacheStore: LyricEnhancementCacheStore,
    networkRequester: ((AiTranslationConfig, Song, List<String>) -> List<TranslationItem>?)? = null,
    translationCache: TranslationCache? = null,
) {
    private companion object {
        const val LOG_TAG = "LyricEnhancement/AiTranslation/Translator"
    }

    private val cache = translationCache ?: TranslationCache(cacheStore)
    private val openAiClient = OpenAiTranslationClient()
    private val anthropicClient = AnthropicTranslationClient()
    private val defaultRequester: (AiTranslationConfig, Song, List<String>) -> List<TranslationItem>? = { config, song, texts ->
        if (config.provider.equals(RootConstants.AI_TRANS_PROVIDER_ANTHROPIC, ignoreCase = true)) {
            anthropicClient.request(config, song, texts)
        } else {
            openAiClient.request(config, song, texts)
        }
    }
    private val networkRequest:
        (AiTranslationConfig, Song, List<String>) -> List<TranslationItem>? =
        networkRequester ?: defaultRequester
    private val scheduler = TranslationScheduler()

    fun translate(
        song: Song,
        config: AiTranslationConfig,
    ): Song? {
        TranslationEligibility.skipReason(song)?.let { reason ->
            HookLogger.d(LOG_TAG, "跳过 AI 翻译: reason=${reason}, song=${song.name}")
            return null
        }
        val lyrics = song.lyrics ?: return null
        val originalLines = lyrics.map { it.text?.trim().orEmpty() }
        val key = TranslationKey.calculate(originalLines, config.targetLanguage)
        val cacheGeneration = cache.currentGeneration()

        cache.get(key, title = song.name, artist = song.artist)?.let { cached ->
            if (cached.fromMemory) {
                HookLogger.d(LOG_TAG, "缓存命中：从内存加载了 ${song.name} 的翻译")
            } else {
                HookLogger.d(LOG_TAG, "记录命中：从本地存储加载了 ${song.name} 的翻译")
            }
            val validItems = validItems(cached.items, lyrics.size)
            if (validItems.isEmpty()) {
                cache.remove(key)
                HookLogger.w(LOG_TAG, "缓存内容无效，删除后回退网络: song=${song.name}")
                return@let null
            }
            return TranslationApplicator.apply(
                song,
                validItems,
                config.forceOverride,
            )
        }

        HookLogger.d(LOG_TAG, "正在请求 AI：本地无记录，准备发起在线翻译")
        val scheduled = scheduler.getOrEnqueue(
            key = key,
            songName = song.name.orEmpty()
        ) {
            networkRequest(config, song, originalLines)
        }
        return try {
            val results = scheduled.items
            if (results.isNullOrEmpty()) {
                HookLogger.w(LOG_TAG, "翻译失败：未能获取到 ${song.name} 的 AI 翻译")
                null
            } else {
                val validItems = validItems(results, lyrics.size)
                if (validItems.isEmpty()) {
                    HookLogger.w(LOG_TAG, "翻译结果无有效行，跳过缓存: song=${song.name}")
                    null
                } else {
                    cache.put(
                        key = key,
                        items = validItems,
                        expectedGeneration = cacheGeneration,
                        title = song.name,
                        artist = song.artist,
                        album = song.album,
                        targetLanguage = config.targetLanguage,
                        modelName = config.model
                    )
                    TranslationApplicator.apply(
                        song,
                        validItems,
                        config.forceOverride,
                    )
                }
            }
        } finally {
            scheduled.release()
        }
    }

    private fun validItems(items: List<TranslationItem>, lineCount: Int): List<TranslationItem> =
        items.asSequence()
            .filter { it.index in 0 until lineCount && it.trans.isNotBlank() }
            .map { it.copy(trans = it.trans.trim()) }
            .distinctBy { it.index }
            .toList()

    fun clearCache(): Boolean {
        return cache.clear()
    }

    fun listCacheEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult =
        cache.listEntries(offset, limit)

    fun clearCacheEntry(entryId: String): Boolean = cache.clearEntry(entryId)

    fun close() {
        scheduler.close()
    }
}
