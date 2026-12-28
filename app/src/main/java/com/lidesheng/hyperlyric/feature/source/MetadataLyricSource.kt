package com.lidesheng.hyperlyric.feature.source

import com.lidesheng.hyperlyric.feature.lyric.LrcLine
import com.lidesheng.hyperlyric.feature.media.SyncData
import com.lidesheng.hyperlyric.feature.utils.LrcParser
import com.lidesheng.hyperlyric.lyric.parser.LyricInfoParser

/**
 * 统一的 Metadata 歌词源。
 *
 * 优先级：lyricInfo > lyric > DISPLAY_DESCRIPTION > title。
 * 当以上字段均无法解析出滚动歌词时返回 null，由上层走 title 兜底。
 */
class MetadataLyricSource : ServiceLyricSource {
    override val id = "metadata"
    override val displayName = "Metadata"

    enum class Tier(val priority: Int) {
        LYRIC_INFO(1),
        LYRIC(2),
        DISPLAY_DESCRIPTION(3),
        NONE(Int.MAX_VALUE)
    }

    data class Candidate(
        val tier: Tier,
        val raw: String?
    ) {
        val hash: Int = raw?.hashCode() ?: 0
    }

    data class ResolveResult(
        val tier: Tier,
        val rawHash: Int,
        val lines: List<LrcLine>?
    )

    override suspend fun getLyrics(data: SyncData): List<LrcLine>? {
        return resolve(data).lines
    }

    fun resolve(data: SyncData): ResolveResult {
        val lyricInfo = data.lyricInfoRaw?.takeIf { it.isNotBlank() }
        if (lyricInfo != null) {
            val parsed = parseLyricInfo(lyricInfo)
            if (!parsed.isNullOrEmpty()) {
                return ResolveResult(Tier.LYRIC_INFO, lyricInfo.hashCode(), parsed)
            }
        }

        val lyricRaw = data.lyricRaw?.takeIf { it.isNotBlank() }
        if (lyricRaw != null) {
            val parsed = parseLrc(lyricRaw)
            if (!parsed.isNullOrEmpty()) {
                return ResolveResult(Tier.LYRIC, lyricRaw.hashCode(), parsed)
            }
        }

        val displayDescRaw = data.displayDescriptionRaw?.takeIf { it.isNotBlank() }
        if (displayDescRaw != null) {
            val parsed = parseLrc(displayDescRaw)
            if (!parsed.isNullOrEmpty()) {
                return ResolveResult(Tier.DISPLAY_DESCRIPTION, displayDescRaw.hashCode(), parsed)
            }
        }

        val fallbackCandidate = selectBestCandidate(data)
        return ResolveResult(fallbackCandidate.tier, fallbackCandidate.hash, null)
    }

    fun selectBestCandidate(data: SyncData): Candidate {
        val lyricInfo = data.lyricInfoRaw?.takeIf { it.isNotBlank() }
        if (lyricInfo != null) return Candidate(Tier.LYRIC_INFO, lyricInfo)

        val lyricRaw = data.lyricRaw?.takeIf { it.isNotBlank() }
        if (lyricRaw != null) return Candidate(Tier.LYRIC, lyricRaw)

        val displayDescRaw = data.displayDescriptionRaw?.takeIf { it.isNotBlank() }
        if (displayDescRaw != null) return Candidate(Tier.DISPLAY_DESCRIPTION, displayDescRaw)

        return Candidate(Tier.NONE, null)
    }

    private fun parseLyricInfo(raw: String): List<LrcLine>? {
        return try {
            val song = LyricInfoParser.parse(raw)
            song?.lyrics
                ?.map { LrcLine(it.begin, it.text ?: "") }
                ?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseLrc(raw: String): List<LrcLine>? {
        return try {
            LrcParser.parse(raw).takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}
