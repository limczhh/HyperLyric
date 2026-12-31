// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCachePageResult
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementInput
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementCacheStore
import com.lidesheng.hyperlyric.root.utils.HookLogger
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** 命中结果：TTML 原文 + 来源标记（缓存命中/网络获取），用于日志准确上报 */
internal data class TtmlFetch(
    val ttml: String,
    val fromCache: Boolean,
)

/**
 * Identity of one AMLL lookup.
 *
 * The source lyric body is deliberately absent. LyricInfo and SuperLyric can publish a metadata
 * snapshot before the complete lyric body. The media identity prevents two known media items
 * from sharing a result, while the platform IDs are kept out of this key because a later snapshot
 * may only be adding those optional lookup hints. As long as the media and metadata are the same,
 * snapshots share one lookup instead of starting another network search.
 */
internal data class AmllTtmlRequestKey(
    val mediaIdentity: MediaIdentity?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val sourcePackageName: String?,
    val platformProbe: Boolean,
    val apiBaseUrl: String,
) {
    /**
     * Media identity can be completed between two source snapshots. Treat missing identity
     * fields as unknown, but reject an actual conflict so a previous song cannot provide the
     * current song's result.
     */
    fun isCompatibleWith(other: AmllTtmlRequestKey): Boolean {
        if (title != other.title || artist != other.artist || album != other.album ||
            sourcePackageName != other.sourcePackageName ||
            platformProbe != other.platformProbe || apiBaseUrl != other.apiBaseUrl
        ) {
            return false
        }
        return when {
            mediaIdentity == null || other.mediaIdentity == null ->
                mediaIdentity == other.mediaIdentity
            else -> mediaIdentity.isCompatibleWith(other.mediaIdentity)
        }
    }
}

internal data class AmllTtmlLookupRequest(
    val key: AmllTtmlRequestKey,
    /** Optional platform-specific hints. They are not part of [key] because snapshots can add them. */
    val songId: String?,
    val songMid: String?,
    val config: AmllTtmlConfig,
    /**
     * songId 是否来自 MediaSession 的 mediaId（歌词源未提供 ID 时的回退）。
     *
     * 此时平台由包名推定、ID 未经词库登记印证，探测命中必须强制 title/artist 交叉校验。
     */
    val songIdFromMedia: Boolean = false,
) {
    companion object {
        fun from(
            song: Song,
            input: LyricEnhancementInput,
            config: AmllTtmlConfig,
        ): AmllTtmlLookupRequest {
            val mediaInfo = input.mediaInfo
            val title = mediaInfo?.title?.takeIf { it.isNotBlank() }
                ?: song.name?.takeIf { it.isNotBlank() }
            val artist = mediaInfo?.artist?.takeIf { it.isNotBlank() }
                ?: song.artist?.takeIf { it.isNotBlank() }
            val album = mediaInfo?.album?.takeIf { it.isNotBlank() }
            val songMid = song.songMid?.takeIf { it.isNotBlank() }
            val sourcePackageName = mediaInfo?.sourcePackageName?.takeIf { it.isNotBlank() }
            val lyricSongId = song.id?.takeIf { it.isNotBlank() }
            // 歌词源未给出歌曲 ID 时，用播放器的 mediaId 兜底；仅当包名已明确平台、
            // 且 ID 形态属于该平台时才采用（ND 探测仍会做 title/artist 交叉校验）。
            val mappedPlatform = AmllPlatformId.mapPackageName(sourcePackageName)
            val mediaSongId = if (lyricSongId == null && mappedPlatform != null) {
                input.mediaIdentity?.mediaId
                    ?.takeIf { AmllPlatformId.looksLikePlatformId(mappedPlatform, it) }
            } else {
                null
            }
            val songId = lyricSongId ?: mediaSongId
            return AmllTtmlLookupRequest(
                key = AmllTtmlRequestKey(
                    mediaIdentity = input.mediaIdentity?.normalized(),
                    title = title,
                    artist = artist,
                    album = album,
                    sourcePackageName = sourcePackageName,
                    platformProbe = config.platformProbe,
                    apiBaseUrl = config.apiBaseUrl.trim().trimEnd('/'),
                ),
                songId = songId,
                songMid = songMid,
                config = config,
                songIdFromMedia = mediaSongId != null,
            )
        }
    }
}

/**
 * AMLL TTML 歌词增强功能
 *
 * 主流程（spec §3.2）：配置检查 → 平台探测（songId 非空时：包名直查 >
 * 已解析平台快路径 > 逐平台探测）→ 搜索回退（title/artist 模糊匹配）
 * → 全部未命中返回 null（宿主保留原始歌词）。
 *
 * 查询参数优先级（对齐 main 分支 fetchTtmlInternal）：
 * title = mediaInfo.title ?: song.name；artist = mediaInfo.artist ?: song.artist；
 * album = mediaInfo.album；songId = song.id（歌词源的歌曲 ID）；
 * sourcePackageName = mediaInfo.sourcePackageName（宿主仅透传歌词源提供的包名，
 * 不做任何推断，spec §7.1 落地为平台单次直查）。
 *
 * 命中时完整替换歌词（name/artist 等保留主歌词源值）；
 * 功能在 34s 总预算内同步完成（宿主硬超时 40s），每步网络前检查预算与线程中断。
 */
internal class AmllTtmlFeature(
    private val preferences: SharedPreferences,
    cacheStore: LyricEnhancementCacheStore,
    private val onConfigChanged: () -> Unit,
) : AutoCloseable {

    private val parser = TtmlParser()
    private val cache = TtmlCache(cacheStore)
    private val requestExecutor: ExecutorService = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "HyperLyric-AmllTtml").apply { isDaemon = true }
    }
    private val inFlightLock = Any()
    private val inFlight = HashMap<AmllTtmlRequestKey, InFlightRequest>()

    @Volatile
    private var closed = false

    private companion object {
        const val LOG_TAG = "LyricEnhancement/AmllTtml"
        /** 处理总预算：低于宿主 40s 硬超时，保证结果在硬超时前产出 */
        const val BUDGET_MS = 34_000L
    }

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in AmllTtmlConfig.PREFERENCE_KEYS) {
                onConfigChanged()
            }
        }

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    fun isEnabled(): Boolean = preferences.getBoolean(
        RootConstants.KEY_HOOK_AMLL_TTML_ENABLE,
        RootConstants.DEFAULT_HOOK_AMLL_TTML_ENABLE
    )

    fun clearCache(): Boolean {
        val cleared = cache.clear()
        HookLogger.i(LOG_TAG, if (cleared) "AMLL TTML 缓存已清除" else "AMLL TTML 缓存清除不完整")
        return cleared
    }

    fun listCacheEntries(offset: Int, limit: Int): LyricEnhancementCachePageResult =
        cache.listEntries(offset, limit)

    fun clearCacheEntry(entryId: String): Boolean = cache.clearEntry(entryId)

    fun enhance(
        song: Song,
        input: LyricEnhancementInput,
    ): Song? {
        return try {
            if (closed) return null
            val config = AmllTtmlConfig.from(preferences)
            if (!config.enabled) {
                HookLogger.d(LOG_TAG, "跳过处理: 功能已禁用, song=${song.name}")
                return null
            }
            val request = AmllTtmlLookupRequest.from(song, input, config)
            val fetch = getOrStartFetch(request) ?: return null
            buildResult(
                song = song,
                ttml = fetch.ttml,
                fromCache = fetch.fromCache,
                duetPerformance = config.duetPerformance,
            )
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            HookLogger.d(LOG_TAG, "处理被中断")
            null
        } catch (error: Exception) {
            HookLogger.w(
                LOG_TAG,
                "处理异常: type=${error.javaClass.simpleName}, " +
                        "msg=${error.message?.take(200)}",
                null
            )
            null
        }
    }

    private fun resolveTtml(request: AmllTtmlLookupRequest): TtmlFetch? {
        val config = request.config
        val key = request.key
        val client = AmllTtmlClient()
        client.updateBaseUrl(config.apiBaseUrl)
        val budget = ProcessingBudget(BUDGET_MS)

        HookLogger.d(
            LOG_TAG,
            "开始处理: song=\"${key.title.orEmpty()}\", songId=${request.songId ?: "null"}, " +
                    "songMid=${request.songMid ?: "null"}, " +
                    "package=${key.sourcePackageName ?: "null"}, " +
                    "title=${key.title ?: "null"}, artist=${key.artist ?: "null"}, " +
                    "album=${key.album ?: "null"}"
        )

        val platform = AmllPlatformId.mapPackageName(key.sourcePackageName)

        // 1. 平台探测缓存预检：已按 ID 命中过的歌曲零网络返回（写入前已通过校验）。
        //    搜索优先的顺序下，这一步避免上一轮已命中的歌曲重新走搜索。
        if (request.songId != null && config.platformProbe) {
            cachedProbeLookup(request.songId, key.title, key.artist, platform)?.let {
                return it
            }
        }

        // 2. 搜索：原始标题 → 去括号变体（均按 ID 门禁校验）；title/artist 皆空不触发
        if (key.title != null || key.artist != null) {
            val searched = searchFallback(
                client = client,
                title = key.title,
                artist = key.artist,
                album = key.album,
                budget = budget,
                songId = request.songId,
                platform = platform,
            )
            if (searched != null) return searched
        } else {
            HookLogger.d(LOG_TAG, "搜索未触发: 无标题与歌手")
        }

        // 3. 平台探测兜底：搜索（含去括号变体）全部未命中后才按歌曲 ID 精确查询
        if (request.songId != null && config.platformProbe &&
            (key.sourcePackageName != null || key.title != null || key.artist != null)
        ) {
            HookLogger.d(
                LOG_TAG,
                "搜索未命中，转入平台 ID 探测: songId=${request.songId}, " +
                        "fromMedia=${request.songIdFromMedia}, " +
                        "platform=${platform?.name ?: "auto"}"
            )
            val probeTtml = probePlatforms(
                client,
                request.songId,
                request.songMid,
                key.title,
                key.artist,
                key.sourcePackageName,
                budget,
                forceVerification = request.songIdFromMedia,
            )
            if (probeTtml != null) {
                return probeTtml
            }
        }
        return null
    }

    /**
     * Shares a lookup while it is in progress. The worker deliberately lives outside the caller's
     * enhancement Future: a newer source snapshot cancels that caller, but must not cancel the
     * shared AMLL lookup that the newer snapshot can consume.
     */
    private fun getOrStartFetch(request: AmllTtmlLookupRequest): TtmlFetch? {
        val entry = synchronized(inFlightLock) {
            if (closed) return@synchronized null
            val existing = inFlight.entries
                .firstOrNull { (key, _) -> key.isCompatibleWith(request.key) }
                ?.value
            existing?.also {
                HookLogger.d(
                    LOG_TAG,
                    "复用进行中的请求: fingerprint=${request.key.hashCode()}"
                )
            } ?: run {
                val created = InFlightRequest()
                val staleKeys = inFlight.keys.filter { !it.isCompatibleWith(request.key) }
                val staleRequests = staleKeys.mapNotNull { staleKey ->
                    inFlight.remove(staleKey)
                }
                staleRequests.forEach { stale ->
                    stale.future.complete(null)
                    stale.task?.cancel(true)
                }
                inFlight[request.key] = created
                try {
                    created.task = requestExecutor.submit {
                        val result = try {
                            resolveTtml(request)
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            null
                        } catch (error: Exception) {
                            HookLogger.w(LOG_TAG, "AMLL 请求处理失败", error)
                            null
                        }
                        created.future.complete(result)
                        synchronized(inFlightLock) {
                            inFlight.remove(request.key, created)
                        }
                    }
                    created
                } catch (error: Exception) {
                    inFlight.remove(request.key, created)
                    HookLogger.w(LOG_TAG, "AMLL 请求任务启动失败", error)
                    created.future.complete(null)
                    null
                }
            }
        } ?: return null

        return try {
            entry.future.get()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (_: ExecutionException) {
            null
        }
    }

    /**
     * 平台探测的缓存预检：搜索优先的顺序下，已按 ID 命中过的歌曲应零网络返回。
     *
     * 候选顺序与 [probePlatforms] 的平台解析一致（包名直查 → resolve 缓存 → ID 形态预判），
     * 只读缓存、不发请求；命中即返回，未命中交给后续搜索与探测兜底。
     */
    private fun cachedProbeLookup(
        songId: String,
        title: String?,
        artist: String?,
        mappedPlatform: AmllPlatformIdField?,
    ): TtmlFetch? {
        val candidates = if (mappedPlatform != null) {
            listOf(mappedPlatform)
        } else {
            val resolved = cache.getResolve(songId)
                ?.let { cached -> AmllPlatformIdField.entries.firstOrNull { it.name == cached } }
            if (resolved != null) listOf(resolved) else AmllPlatformId.probeOrderFor(songId)
        }
        for (platform in candidates) {
            val exactKey = TtmlCache.exactKey(platform, songId)
            val cached = cache.get(exactKey, title = title, artist = artist) ?: continue
            HookLogger.d(
                LOG_TAG,
                "缓存命中(平台探测): key=${TtmlCache.shortKey(exactKey)}, " +
                        "size=${cached.ttml.toByteArray().size}B"
            )
            return TtmlFetch(cached.ttml, fromCache = true)
        }
        return null
    }

    /**
     * 平台探测，平台解析优先级（spec §3.3 + §7.1 落地）：
     * 1. 包名直查：sourcePackageName 由歌词源明确提供（宿主不做任何推断），
     *    映射到平台后单次精确查询，命中无需交叉校验（对齐 main 分支直查行为）；
     * 2. resolve 缓存快路径：上次探测已解析出平台（写入前已通过校验），仅查该平台；
     * 3. ID 格式预判逐平台探测：每平台命中须通过 title/artist 交叉校验
     *    （防跨平台 ID 撞号误匹配）；title/artist 皆空则不探测（无法验证即不冒险）。
     *    QQ 平台先按 songId 原样查询，未命中才换取另一形态的标识符再查一次。
     * 探测命中后缓存 exact 与 resolve 两个条目。单标识符平台二次播放零网络命中；
     * QQ 若靠第二候选命中，二次播放仍会为首个候选发一次未命中请求——exact 只缓存
     * 命中结果，不写负缓存。
     */
    private fun probePlatforms(
        client: AmllTtmlClient,
        songId: String,
        songMid: String?,
        title: String?,
        artist: String?,
        sourcePackageName: String?,
        budget: ProcessingBudget,
        forceVerification: Boolean = false,
    ): TtmlFetch? {
        // 包名直查：歌词源已明确平台（无撞号风险，跳过交叉校验与 resolve 快路径）
        val mappedPlatform = AmllPlatformId.mapPackageName(sourcePackageName)
        // 快路径：上次探测已解析出平台（写入前已通过校验，同样无需再校验）
        val resolvedPlatform = if (mappedPlatform == null) {
            cache.getResolve(songId)
                ?.let { cached -> AmllPlatformIdField.entries.firstOrNull { it.name == cached } }
        } else {
            null
        }
        val probeOrder = when {
            mappedPlatform != null -> listOf(mappedPlatform)
            resolvedPlatform != null -> listOf(resolvedPlatform)
            else -> if (title == null && artist == null) {
                HookLogger.d(LOG_TAG, "平台探测未触发: 无标题与歌手")
                return null
            } else {
                AmllPlatformId.probeOrderFor(songId)
            }
        }
        // 仅逐平台探测路径需要交叉校验（包名/resolve 已确定平台）
        // 媒体 ID 回退（songIdFromMedia）时平台由包名推定、ID 未经词库印证，必须强制校验
        val requireVerification =
            forceVerification || (mappedPlatform == null && resolvedPlatform == null)
        // 换取第二候选只在确信 songId 属于 QQ 时进行：包名映射为 QQ、resolve 缓存已判定
        // 为 QQ（与包名同等强度的证据）、或 songId 本身即 mid 格式。盲探纯数字 ID 属
        // 跨平台猜测，QQ 的 songId 空间稠密自增，换来的很可能是另一首歌。
        val canResolveQq = mappedPlatform == AmllPlatformIdField.QQ ||
                resolvedPlatform == AmllPlatformIdField.QQ ||
                AmllPlatformId.isQqMid(songId)

        val generation = cache.currentGeneration()
        for (platform in probeOrder) {
            if (Thread.currentThread().isInterrupted) {
                HookLogger.d(LOG_TAG, "处理被中断")
                return null
            }
            if (budget.isExhausted()) {
                HookLogger.d(LOG_TAG, "预算耗尽: phase=平台探测")
                return null
            }

            var candidate: String? = songId
            var secondResolved = false
            while (candidate != null) {
                val currentCandidate = candidate

                // 平台内精确缓存命中：零网络返回
                val exactKey = TtmlCache.exactKey(platform, currentCandidate)
                val cached = cache.get(exactKey, title = title, artist = artist)
                if (cached != null) {
                    HookLogger.d(
                        LOG_TAG,
                        "缓存命中: key=${TtmlCache.shortKey(exactKey)}, " +
                                "size=${cached.ttml.toByteArray().size}B"
                    )
                    return TtmlFetch(cached.ttml, fromCache = true)
                }
                HookLogger.d(LOG_TAG, "缓存未命中: key=${TtmlCache.shortKey(exactKey)}")

                val item = client.fetchByPlatformId(platform, currentCandidate, budget)
                if (item == null) {
                    HookLogger.d(
                        LOG_TAG,
                        "平台探测未命中: platform=${platform.name}, id=$currentCandidate"
                    )
                } else {
                    val ttml = item.lyrics
                    when {
                        ttml.isNullOrBlank() -> HookLogger.d(
                            LOG_TAG,
                            "平台探测歌词为空: platform=${platform.name}, id=$currentCandidate"
                        )

                        requireVerification && !AmllMatch.isProbeMatch(item, title, artist) -> {
                            // 跨平台 ID 撞号：条目与请求 title/artist 不匹配，拒绝并继续下一候选
                            HookLogger.d(
                                LOG_TAG,
                                "平台探测校验拒绝: platform=${platform.name}, id=$currentCandidate"
                            )
                        }

                        else -> {
                            HookLogger.d(
                                LOG_TAG,
                                "平台探测命中: platform=${platform.name}, " +
                                        "id=${item.id}, size=${ttml.toByteArray().size}B"
                            )
                            cache.put(
                                semanticKey = exactKey,
                                ttml = ttml,
                                expectedGeneration = generation,
                                title = title,
                                artist = artist,
                                details = TtmlMetadataExtractor.extract(ttml)
                            )
                            cache.putResolve(songId, platform.name, generation)
                            return TtmlFetch(ttml, fromCache = false)
                        }
                    }
                }

                // 第二个候选只在当前候选未命中后才求解，命中的歌曲不产生额外请求
                candidate = if (secondResolved) {
                    null
                } else {
                    secondResolved = true
                    secondCandidate(platform, songId, songMid, canResolveQq, cache, budget)
                }
            }
        }
        return null
    }

    /**
     * 平台内第二候选标识符：QQ 音乐的查询键可能是数字 songId，也可能是 songmid。
     *
     * 歌词源已透传 songMid 时直接采用，省去一次转换请求；否则仅在 [canResolveQq]
     * 确信 songId 属于 QQ 时才换取。其余平台只有 songId 一种查询键。
     */
    private fun secondCandidate(
        platform: AmllPlatformIdField,
        songId: String,
        songMid: String?,
        canResolveQq: Boolean,
        cache: TtmlCache,
        budget: ProcessingBudget,
    ): String? {
        if (platform != AmllPlatformIdField.QQ) return null
        songMid?.takeIf { it != songId }?.let { return it }
        if (!canResolveQq) return null
        return QqSongIdResolver.counterpart(songId, cache, budget)?.takeIf { it != songId }
    }

    /** 搜索回退：search 缓存 → 模糊搜索 + 交叉校验（含平台 ID 门禁）→ 按 id 取完整 TTML → 缓存 */
    private fun searchFallback(
        client: AmllTtmlClient,
        title: String?,
        artist: String?,
        album: String?,
        budget: ProcessingBudget,
        songId: String? = null,
        platform: AmllPlatformIdField? = null,
    ): TtmlFetch? {
        val searchKey = TtmlCache.searchKey(title.orEmpty(), artist.orEmpty())
        cache.get(searchKey, title = title, artist = artist)?.let { lookup ->
            HookLogger.d(
                LOG_TAG,
                "缓存命中: key=${TtmlCache.shortKey(searchKey)}, " +
                        "size=${lookup.ttml.toByteArray().size}B"
            )
            return TtmlFetch(lookup.ttml, fromCache = true)
        }
        HookLogger.d(LOG_TAG, "缓存未命中: key=${TtmlCache.shortKey(searchKey)}")

        if (Thread.currentThread().isInterrupted) {
            HookLogger.d(LOG_TAG, "处理被中断")
            return null
        }
        if (budget.isExhausted()) {
            HookLogger.d(LOG_TAG, "预算耗尽: phase=搜索")
            return null
        }

        val generation = cache.currentGeneration()
        val searchItem = client.searchByMetadata(
            title = title,
            artist = artist,
            album = album,
            budget = budget,
            songId = songId,
            platform = platform,
        ) ?: return null
        HookLogger.d(
            LOG_TAG,
            "搜索命中: id=${searchItem.id}, " +
                    "music=${searchItem.musicNames?.joinToString("/")}, " +
                    "artist=${searchItem.artistNames?.joinToString("/")}"
        )
        val fullItem = searchItem.id?.let { client.fetchById(it, budget) } ?: return null
        val ttml = fullItem.lyrics
        if (ttml.isNullOrBlank()) return null
        HookLogger.d(LOG_TAG, "搜索回退取回歌词: size=${ttml.toByteArray().size}B")
        // 展示元数据优先用 AMLL 条目自身的歌名/歌手（与缓存正文内容一致）
        cache.put(
            semanticKey = searchKey,
            ttml = ttml,
            expectedGeneration = generation,
            title = title,
            artist = artist,
            album = album,
            details = TtmlMetadataExtractor.extract(ttml)
        )
        return TtmlFetch(ttml, fromCache = false)
    }

    /**
     * 解析 TTML 并构造歌词：仅替换 lyrics，name/artist 等保留主歌词源值
     * （对齐 main 分支 buildSong 语义）。解析失败/无有效行/终检不通过均返回 null
     * （视为未命中回落原歌词，防止空歌词或非法歌词替换掉原本可用的平台歌词）。
     */
    private fun buildResult(
        song: Song,
        ttml: String,
        fromCache: Boolean,
        duetPerformance: Boolean,
    ): Song? {
        val lines = parser.parse(ttml, duetEnabled = duetPerformance)
        if (lines == null) {
            HookLogger.d(LOG_TAG, "解析失败: fromCache=$fromCache")
            return null
        }
        // 终检：解析器已规整，此处防御性复核并留下明确日志
        if (!LyricsValidator.isValidLyrics(lines)) {
            HookLogger.w(LOG_TAG, "终检失败，放弃替换: lines=${lines.size}", null)
            return null
        }
        HookLogger.d(LOG_TAG, "替换歌词: lines=${lines.size}, fromCache=$fromCache")
        return song.copy(lyrics = lines)
    }

    override fun close() {
        closed = true
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        val requests = synchronized(inFlightLock) {
            val current = inFlight.values.toList()
            inFlight.clear()
            current
        }
        requests.forEach { request ->
            request.future.complete(null)
            request.task?.cancel(true)
        }
        requestExecutor.shutdownNow()
    }

    private class InFlightRequest {
        val future = CompletableFuture<TtmlFetch?>()
        var task: Future<*>? = null
    }

}

/**
 * 宿主歌词替换校验的等价实现，用于歌词增强功能返回前的终检。
 * 规则与宿主逐条对齐：
 * - 行：begin >= 0、end > begin、duration == end - begin、按 begin 非递减、text 或 words 非空；
 * - 词：begin >= 行 begin、end <= 行 end、end > begin、duration == end - begin、
 *   按上一词 end 非回退；
 * - 规模：行 ≤ 20000、单行词 ≤ 2000（三个词列表分别计）、总词 ≤ 100000。
 */
internal object LyricsValidator {
    private const val MAX_LYRICS = 20_000
    private const val MAX_WORDS_PER_LINE = 2_000
    private const val MAX_TOTAL_WORDS = 100_000

    fun isValidLyrics(lines: List<RichLyricLine>): Boolean {
        if (lines.isEmpty() || lines.size > MAX_LYRICS) return false
        var previousBegin = Long.MIN_VALUE
        var totalWords = 0
        return lines.all { line ->
            val lineValid = line.begin >= 0L &&
                    line.end > line.begin &&
                    line.duration == line.end - line.begin &&
                    line.begin >= previousBegin &&
                    (!line.text.isNullOrBlank() || !line.words.isNullOrEmpty())
            if (!lineValid) return@all false
            previousBegin = line.begin

            val wordLists = listOf(line.words, line.secondaryWords, line.translationWords)
            if (wordLists.any { it != null && it.size > MAX_WORDS_PER_LINE }) return@all false
            totalWords += wordLists.sumOf { it?.size ?: 0 }
            if (totalWords > MAX_TOTAL_WORDS) return@all false
            wordLists.all { words -> hasValidWords(line, words) }
        }
    }

    private fun hasValidWords(line: RichLyricLine, words: List<LyricWord>?): Boolean {
        if (words == null) return true
        var previousEnd = line.begin
        return words.all { word ->
            val valid = word.begin >= line.begin &&
                    word.end > word.begin &&
                    word.end <= line.end &&
                    word.duration == word.end - word.begin &&
                    word.begin >= previousEnd
            if (valid) previousEnd = word.end
            valid
        }
    }
}
