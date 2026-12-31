// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import com.lidesheng.hyperlyric.lyric.policy.METADATA_KEY_TTML_AUTHOR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [TtmlParser] 提取歌词作者 GitHub 用户名的行为测试。
 *
 * 作者来自 head 的 amll:meta key="ttmlAuthorGithubLogin"，按出现顺序去重后
 * 以换行连接写入每行元数据；仅取用户名，数字 ID 键不参与。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class TtmlParserAuthorTest {

    private fun ttml(headMeta: String, bodyMeta: String = ""): String = """
        <tt xmlns="http://www.w3.org/ns/ttml"
            xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
            xmlns:amll="http://www.example.com/ns/amll">
          <head><metadata>$headMeta</metadata></head>
          <body><div>
            $bodyMeta
            <p begin="00:00:01.000" end="00:00:02.000">
              <span begin="00:00:01.000" end="00:00:02.000">Hello</span>
            </p>
            <p begin="00:00:02.000" end="00:00:03.000">World</p>
          </div></body>
        </tt>
    """.trimIndent()

    private fun authorOf(ttml: String): String? =
        TtmlParser().parse(ttml)?.firstOrNull()?.metadata?.getString(METADATA_KEY_TTML_AUTHOR)

    @Test
    fun singleAuthorLoginIsExtracted() {
        val meta = """<amll:meta key="ttmlAuthorGithubLogin" value="alice"/>"""
        assertEquals("alice", authorOf(ttml(meta)))
    }

    @Test
    fun multipleAuthorsKeepOrderJoinedByNewline() {
        val meta = """
            <amll:meta key="ttmlAuthorGithubLogin" value="alice"/>
            <amll:meta key="ttmlAuthorGithubLogin" value="bob"/>
        """.trimIndent()
        assertEquals("alice\nbob", authorOf(ttml(meta)))
    }

    @Test
    fun duplicateLoginsAreDeduplicatedAfterNormalization() {
        val meta = """
            <amll:meta key="ttmlAuthorGithubLogin" value=" Alice "/>
            <amll:meta key="ttmlAuthorGithubLogin" value="alice"/>
        """.trimIndent()
        assertEquals("Alice", authorOf(ttml(meta)))
    }

    @Test
    fun bodyMetadataDoesNotSupplyAuthors() {
        val meta = """<amll:meta key="ttmlAuthorGithubLogin" value="alice"/>"""
        assertNull(authorOf(ttml(headMeta = "", bodyMeta = meta)))
    }

    @Test
    fun excessiveAuthorMetadataIsBoundedWithoutDroppingLyrics() {
        val oversized = "x".repeat(40)
        val maxLength = "n".repeat(39)
        val validLogins = listOf(maxLength) + (1..33).map { "author-$it" }
        val logins = listOf(oversized, "bad name", "fake&#10;author") + validLogins
        val meta = logins.joinToString("\n") {
            """<amll:meta key="ttmlAuthorGithubLogin" value="$it"/>"""
        }
        val lines = TtmlParser().parse(ttml(meta)).orEmpty()
        assertEquals(2, lines.size)
        val stored = lines[0].metadata?.getString(METADATA_KEY_TTML_AUTHOR)
        assertEquals(validLogins.take(32).joinToString("\n"), stored)
        assertSame(stored, lines[1].metadata?.getString(METADATA_KEY_TTML_AUTHOR))
    }

    @Test
    fun numericGithubIdKeyIsNotCollected() {
        val meta = """<amll:meta key="ttmlAuthorGithub" value="12345"/>"""
        assertNull(authorOf(ttml(meta)))
    }

    @Test
    fun absentAuthorMetaYieldsNoKey() {
        assertNull(authorOf(ttml("")))
    }
}