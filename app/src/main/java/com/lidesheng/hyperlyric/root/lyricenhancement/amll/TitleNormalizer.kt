// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

/**
 * 标题清洗：剥离末尾成对括号及其内容（如「刹那芳华 (2026哔哩哔哩拜年纪单品)」→「刹那芳华」）。
 *
 * 平台元数据常把版本/来源/年份注记塞进标题尾部的括号，AMLL 词库按原曲名登记，
 * 这类标题会让服务端检索 0 命中。清洗结果只作为**追加**搜索策略使用：
 * 命中条目仍须通过歌名近似校验与（请求方给出 songId 时的）平台 ID 校验，
 * 因此清洗过宽不会直接造成误命中。
 */
internal object TitleNormalizer {

    /** 成对括号的闭合 → 开启映射 */
    private val BRACKET_PAIRS = mapOf(
        '）' to '（', ')' to '(', ']' to '[', '】' to '【', '》' to '《', '」' to '「'
    )

    /** 剥离括号后可能残留的尾部连接符 */
    private val TRAILING_SEPARATORS = charArrayOf(
        '-', '–', '—', '·', '_', '/', '|', '~', ':', '：'
    )

    /** 去括号后的候选标题（无可清洗内容时返回空列表） */
    fun cleanedVariants(title: String?): List<String> =
        title?.let { stripTrailingBrackets(it) }?.let { listOf(it) }.orEmpty()

    /**
     * 反复剥离末尾成对括号，返回清洗后的标题；没有可剥离内容或清洗后为空时返回 null。
     *
     * 支持嵌套括号（按深度匹配开启符）与连续多个尾部括号。
     */
    fun stripTrailingBrackets(title: String): String? {
        val original = title.trim()
        var result = original
        var changed = false
        while (true) {
            val next = stripTrailingBracketOnce(result) ?: break
            if (next.isEmpty()) return null
            result = next
            changed = true
        }
        return if (changed && result != original) result else null
    }

    private fun stripTrailingBracketOnce(value: String): String? {
        val opener = BRACKET_PAIRS[value.lastOrNull() ?: return null] ?: return null
        val index = matchingOpenerIndex(value, opener) ?: return null
        if (index <= 0) return null
        return value.substring(0, index)
            .trimEnd { it.isWhitespace() || it in TRAILING_SEPARATORS }
            .trimStart()
    }

    /** 从末尾闭合符向前按深度寻找匹配的开启符；未配对返回 null */
    private fun matchingOpenerIndex(value: String, opener: Char): Int? {
        val closer = value.last()
        var depth = 0
        for (i in value.indices.reversed()) {
            val c = value[i]
            if (c == closer) depth++
            if (c == opener) {
                depth--
                if (depth == 0) return i
            }
        }
        return null
    }
}
