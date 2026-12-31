// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.parser

import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import java.util.regex.Pattern

/**
 * QQ 音乐 QRC 逐字/普通 LRC 解析器，输出统一的 [RichLyricLine] 列表。
 */
object QrcParser {
    private val QRC_LINE_PATTERN: Pattern = Pattern.compile("^\\[(\\d+),(\\d+)](.*)$")
    private val QRC_WORD_PATTERN: Pattern = Pattern.compile("\\((\\d+),(\\d+)\\)([^()]*)")
    private val QRC_XML_PATTERN =
        Pattern.compile("<Lyric_1 LyricType=\"1\" LyricContent=\"(.*?)\"/>", Pattern.DOTALL)
    private val TAG_PATTERN = Pattern.compile("^\\[(\\w+):([^]]*)]$")

    fun parse(
        original: String?,
        type: String = "lrc",
        translated: String? = null,
        romanization: String? = null
    ): List<RichLyricLine> {
        if (original.isNullOrBlank()) return emptyList()

        val originalLines = when (type) {
            "qrc" -> parseQrc(original)
            "lrc" -> LrcParser.parseLines(original)
            else -> emptyList()
        }.sortedBy { it.begin }

        if (originalLines.isEmpty()) return emptyList()
        return LrcParser.attachLanes(originalLines, translated, romanization)
    }

    private fun parseQrc(qrc: String): List<RichLyricLine> {
        val result = ArrayList<RichLyricLine>()
        var content = qrc
        val xmlMatcher = QRC_XML_PATTERN.matcher(qrc)
        if (xmlMatcher.find()) {
            content = xmlMatcher.group(1) ?: ""
        }

        for (rawLine in content.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || TAG_PATTERN.matcher(line).matches()) continue

            val lineMatcher = QRC_LINE_PATTERN.matcher(line)
            if (!lineMatcher.matches()) continue

            val lineStart = lineMatcher.group(1)!!.toLong()
            val lineDuration = lineMatcher.group(2)!!.toLong()
            val lineEnd = lineStart + lineDuration
            val lineContent = lineMatcher.group(3) ?: ""

            val words = ArrayList<LyricWord>()
            val wordMatcher = QRC_WORD_PATTERN.matcher(lineContent)
            var lastWordEnd = lineStart
            var currentPos = 0

            while (wordMatcher.find(currentPos)) {
                val wordText = wordMatcher.group(3) ?: ""
                val wordStart = wordMatcher.group(1)!!.toLong()
                val wordDuration = wordMatcher.group(2)!!.toLong()
                val wordEnd = wordStart + wordDuration

                val preWordText = lineContent.substring(currentPos, wordMatcher.start())
                if (preWordText.isNotBlank()) {
                    words.add(
                        LyricWord(
                            begin = lastWordEnd,
                            end = wordStart,
                            duration = (wordStart - lastWordEnd).coerceAtLeast(0L),
                            text = preWordText.trimStart()
                        )
                    )
                }

                words.add(
                    LyricWord(
                        begin = wordStart,
                        end = wordEnd,
                        duration = wordDuration.coerceAtLeast(0L),
                        text = wordText
                    )
                )
                lastWordEnd = wordEnd
                currentPos = wordMatcher.end()
            }

            val remainingText = lineContent.substring(currentPos)
            if (remainingText.isNotBlank()) {
                words.add(
                    LyricWord(
                        begin = lastWordEnd,
                        end = lineEnd,
                        duration = (lineEnd - lastWordEnd).coerceAtLeast(0L),
                        text = remainingText.trim()
                    )
                )
            }

            val text = if (words.isNotEmpty()) {
                words.joinToString("") { it.text.orEmpty() }
            } else {
                lineContent.trim()
            }
            if (text.isBlank()) continue

            result.add(
                RichLyricLine(
                    begin = lineStart,
                    end = lineEnd,
                    duration = lineDuration.coerceAtLeast(1L),
                    text = text,
                    words = words.takeIf { it.isNotEmpty() }
                )
            )
        }
        return result
    }
}
