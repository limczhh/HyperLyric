package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import com.lidesheng.hyperlyric.common.lyric.METADATA_KEY_TTML_AUTHOR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    private fun ttml(headMeta: String): String = """
        <tt xmlns="http://www.w3.org/ns/ttml"
            xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
            xmlns:amll="http://www.example.com/ns/amll">
          <head><metadata>$headMeta</metadata></head>
          <body><div>
            <p begin="00:00:01.000" end="00:00:02.000">
              <span begin="00:00:01.000" end="00:00:02.000">Hello</span>
            </p>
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
    fun duplicateLoginsAreDeduplicated() {
        val meta = """
            <amll:meta key="ttmlAuthorGithubLogin" value="alice"/>
            <amll:meta key="ttmlAuthorGithubLogin" value="alice"/>
        """.trimIndent()
        assertEquals("alice", authorOf(ttml(meta)))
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