// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.history

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

@Serializable
data class ListeningAudioOutput(
    val type: String = TYPE_UNKNOWN,
    val name: String? = null,
) {
    companion object {
        const val TYPE_BLUETOOTH = "BLUETOOTH"
        const val TYPE_WIRED = "WIRED"
        const val TYPE_USB = "USB"
        const val TYPE_SPEAKER = "SPEAKER"
        const val TYPE_OTHER = "OTHER"
        const val TYPE_UNKNOWN = "UNKNOWN"
    }
}

@Serializable
data class ListeningLyricLineRecord(
    val lineHash: String,
    val lineOrder: Int,
    val lineText: String,
    val playCount: Int,
)

@Serializable
data class ListeningPlayEventPayload(
    val eventUuid: String,
    val trackKey: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val packageName: String? = null,
    val durationMs: Long = 0L,
    val playedMs: Long,
    val maxPositionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val startedAt: Long,
    val endedAt: Long,
    val tzOffsetMin: Int,
    val isEffective: Boolean,
    val isCompleted: Boolean,
    val isPureMusic: Boolean = false,
    val primaryColor: Int? = null,
    val secondaryColor: Int? = null,
    val outputDeviceType: String = ListeningAudioOutput.TYPE_UNKNOWN,
    val outputDeviceName: String? = null,
    val lyricLines: List<ListeningLyricLineRecord> = emptyList(),
)

object TrackKeyNormalizer {
    private val WHITESPACE = Regex("\\s+")
    private val ARTIST_SPLIT = Regex("\\s*[/、,&;]\\s*")

    /**
     * Generates a cross-player stable key while preserving version markers such as
     * "(Live)", "(Remix)", or "(伴奏)".
     */
    fun buildTrackKey(title: String, artist: String?): String {
        val normTitle = normalizeText(title)
        val normArtist = normalizeArtist(artist)
        return if (normArtist.isEmpty()) normTitle else "$normTitle|$normArtist"
    }

    fun normalizeText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val mapped = when {
                ch == '\u3000' -> ' '
                ch in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
                else -> ch
            }
            sb.append(mapped.lowercaseChar())
        }
        return sb.toString().replace(WHITESPACE, " ").trim()
    }

    private fun normalizeArtist(raw: String?): String {
        val normalized = normalizeText(raw)
        if (normalized.isEmpty()) return ""
        val parts = normalized
            .split(ARTIST_SPLIT)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        return if (parts.isEmpty()) normalized else parts.joinToString("/")
    }

    fun normalizeLyricLine(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace(WHITESPACE, " ").trim()
    }

    fun hashLyricLine(normalizedLine: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizedLine.lowercase().toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(16)
        for (i in 0 until 8) {
            val b = digest[i].toInt() and 0xFF
            hex.append(HEX_CHARS[b ushr 4])
            hex.append(HEX_CHARS[b and 0x0F])
        }
        return hex.toString()
    }

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
}

object ListeningHistoryCodec {
    const val MAX_LYRIC_LINES_UTF8_BYTES = 16 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

    fun encode(payload: ListeningPlayEventPayload): String {
        val bounded = enforceLyricBudget(payload)
        return json.encodeToString(bounded)
    }

    fun decode(encoded: String?): ListeningPlayEventPayload? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            json.decodeFromString<ListeningPlayEventPayload>(encoded)
        }.getOrNull()
    }

    internal fun enforceLyricBudget(
        payload: ListeningPlayEventPayload,
        maxBytes: Int = MAX_LYRIC_LINES_UTF8_BYTES,
    ): ListeningPlayEventPayload {
        if (payload.lyricLines.isEmpty()) return payload
        var totalBytes = 0
        val kept = ArrayList<ListeningLyricLineRecord>(payload.lyricLines.size)
        val sorted = payload.lyricLines.sortedWith(
            compareByDescending<ListeningLyricLineRecord> { it.playCount }
                .thenBy { it.lineOrder }
        )
        for (line in sorted) {
            val lineBytes = line.lineText.toByteArray(Charsets.UTF_8).size + 32
            if (totalBytes + lineBytes > maxBytes) continue
            totalBytes += lineBytes
            kept.add(line)
        }
        if (kept.size == payload.lyricLines.size) return payload
        return payload.copy(lyricLines = kept.sortedBy { it.lineOrder })
    }
}

/**
 * 听歌记录开关策略。
 * 当前阶段默认始终开启（暂不暴露关闭开关）
 */
object ListeningHistoryPolicy {
    fun isEnabled(): Boolean = true
}
