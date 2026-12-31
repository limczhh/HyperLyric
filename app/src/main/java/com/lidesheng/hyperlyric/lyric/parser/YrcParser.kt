// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.parser

import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import java.util.regex.Pattern

/**
 * 网易云 YRC 逐字/普通 LRC 解析器，输出统一的 [RichLyricLine] 列表。
 */
object YrcParser {
    private val YRC_LINE_PATTERN: Pattern = Pattern.compile("^\\[(\\d+),(\\d+)](.*)$")
    private val YRC_WORD_PATTERN: Pattern = Pattern.compile("\\((\\d+),(\\d+),\\d+\\)([^()]*)")

    fun parse(
        yrc: String?,
        lrc: String?,
        tlyric: String? = null,
        romalrc: String? = null
    ): List<RichLyricLine>? {
        if (yrc.isNullOrBlank() && lrc.isNullOrBlank()) return null

        val originalLines = (if (!yrc.isNullOrBlank()) {
            parseYrc(yrc)
        } else {
            LrcParser.parseLines(lrc!!)
        }).sortedBy { it.begin }

        if (originalLines.isEmpty()) return null
        return LrcParser.attachLanes(originalLines, tlyric, romalrc)
    }

    private fun parseYrc(yrc: String): List<RichLyricLine> {
        val lines = ArrayList<RichLyricLine>()
        for (rawLine in yrc.lines()) {
            val trimmedLine = rawLine.trim()
            if (trimmedLine.isEmpty()) continue

            val lineMatcher = YRC_LINE_PATTERN.matcher(trimmedLine)
            if (!lineMatcher.find()) continue

            val lineStart = lineMatcher.group(1)?.toLongOrNull() ?: 0L
            val lineDuration = lineMatcher.group(2)?.toLongOrNull() ?: 0L
            val content = lineMatcher.group(3) ?: ""
            val lineEnd = lineStart + lineDuration

            val words = ArrayList<LyricWord>()
            val wordMatcher = YRC_WORD_PATTERN.matcher(content)
            while (wordMatcher.find()) {
                val wordStart = wordMatcher.group(1)?.toLongOrNull() ?: 0L
                val wordDuration = wordMatcher.group(2)?.toLongOrNull() ?: 0L
                val wordText = wordMatcher.group(3) ?: ""
                words.add(
                    LyricWord(
                        begin = wordStart,
                        end = wordStart + wordDuration,
                        duration = wordDuration.coerceAtLeast(0L),
                        text = wordText
                    )
                )
            }

            val text = if (words.isNotEmpty()) {
                words.sortBy { it.begin }
                words.joinToString("") { it.text.orEmpty() }
            } else {
                content.trim()
            }
            if (text.isBlank()) continue

            lines.add(
                RichLyricLine(
                    begin = lineStart,
                    end = lineEnd,
                    duration = lineDuration.coerceAtLeast(1L),
                    text = text,
                    words = words.takeIf { it.isNotEmpty() }
                )
            )
        }
        return lines
    }
}
