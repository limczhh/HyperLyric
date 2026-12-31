// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.parser

import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song

/**
 * 公共纯 LRC 解析器，输出统一的 [RichLyricLine] 与 [Song] 模型。
 */
object LrcParser {

    private val TIME_TAG_REGEX = Regex("\\[(\\d{2}):(\\d{2})[.:](\\d{2,3})]")
    private const val DEFAULT_LAST_LINE_DURATION_MS = 5_000L

    fun parseLines(lrcText: String): List<RichLyricLine> {
        if (lrcText.isBlank()) return emptyList()

        val rawLines = mutableListOf<Pair<Long, String>>()
        lrcText.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val content = trimmed.replace(TIME_TAG_REGEX, "").trim()
            if (content.isEmpty()) return@forEach

            matches.forEach { match ->
                val min = match.groupValues[1].toLong()
                val sec = match.groupValues[2].toLong()
                val msRaw = match.groupValues[3]
                val ms = if (msRaw.length == 2) msRaw.toLong() * 10 else msRaw.toLong()
                val timeMs = min * 60_000L + sec * 1_000L + ms
                rawLines.add(timeMs to content)
            }
        }

        if (rawLines.isEmpty()) return emptyList()

        val sorted = rawLines.sortedBy { it.first }
        return sorted.mapIndexed { index, (begin, text) ->
            val nextBegin = sorted.getOrNull(index + 1)?.first
            val end = if (nextBegin != null && nextBegin > begin) {
                nextBegin
            } else {
                begin + DEFAULT_LAST_LINE_DURATION_MS
            }
            RichLyricLine(
                begin = begin,
                end = end,
                duration = (end - begin).coerceAtLeast(1L),
                text = text
            )
        }
    }

    fun parseSong(
        lrcText: String,
        id: String? = null,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        duration: Long = 0L
    ): Song? {
        val lines = parseLines(lrcText)
        if (lines.isEmpty()) return null
        return Song(
            id = id,
            name = title,
            artist = artist,
            album = album,
            duration = duration.coerceAtLeast(0L),
            lyrics = lines
        )
    }

    /** 将独立的 LRC 翻译/罗马音时间轴按起始时间对齐挂载到原文行。 */
    internal fun attachLanes(
        originalLines: List<RichLyricLine>,
        translationLrc: String?,
        romaLrc: String?
    ): List<RichLyricLine> {
        if (originalLines.isEmpty()) return originalLines
        val translationLines = translationLrc?.takeIf { it.isNotBlank() }?.let(::parseLines)
        val romaLines = romaLrc?.takeIf { it.isNotBlank() }?.let(::parseLines)
        if (translationLines.isNullOrEmpty() && romaLines.isNullOrEmpty()) return originalLines

        val alignedTranslations = translationLines?.let { alignLane(originalLines, it) }
        val alignedRomas = romaLines?.let { alignLane(originalLines, it) }

        return originalLines.mapIndexed { index, line ->
            val trans = alignedTranslations?.getOrNull(index)?.takeIf { it.isNotBlank() }
            val roma = alignedRomas?.getOrNull(index)?.takeIf { it.isNotBlank() }
            if (trans == null && roma == null) line
            else line.copy(translation = trans ?: line.translation, roma = roma ?: line.roma)
        }
    }

    private fun alignLane(
        originalLines: List<RichLyricLine>,
        laneLines: List<RichLyricLine>
    ): List<String> {
        val result = ArrayList<String>(originalLines.size)
        var laneIndex = 0
        val laneCount = laneLines.size

        for (i in originalLines.indices) {
            val winStart = originalLines[i].begin
            val winEnd = originalLines.getOrNull(i + 1)?.begin ?: Long.MAX_VALUE
            var matched = ""

            while (laneIndex < laneCount) {
                val lane = laneLines[laneIndex]
                if (lane.begin < winStart - 500L) {
                    laneIndex++
                    continue
                }
                if (lane.begin >= winEnd) break
                matched = lane.text.orEmpty()
                laneIndex++
                break
            }
            result.add(matched)
        }
        return result
    }
}
