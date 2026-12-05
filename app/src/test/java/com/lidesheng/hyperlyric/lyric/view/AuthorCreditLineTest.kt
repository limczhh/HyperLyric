package com.lidesheng.hyperlyric.lyric.view

import com.lidesheng.hyperlyric.common.lyric.METADATA_KEY_AUTHOR_CREDIT
import com.lidesheng.hyperlyric.common.lyric.METADATA_KEY_TTML_AUTHOR
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 作者署名行合成与 [SongPreprocessor] 集成的行为测试。
 *
 * 锚点取所有行中最晚的结束时间，署名行延迟 1 秒出现、显示 5 秒；
 * 主行为前缀加 @用户名，副行为固定驱动文案；署名行不进入真实歌词时间轴。
 */
class AuthorCreditLineTest {

    private val texts = AuthorCreditTexts(
        prefix = "歌词作者：",
        separator = "，",
        secondary = "由 AMLL TTML DB 强力驱动"
    )

    private fun line(begin: Long, end: Long, authors: String? = null): RichLyricLine =
        RichLyricLine(begin = begin, end = end, duration = end - begin, text = "词").apply {
            if (authors != null) {
                metadata = lyricMetadataOf(METADATA_KEY_TTML_AUTHOR to authors)
            }
        }

    @Test
    fun anchorUsesLatestEndAcrossLines() {
        val lines = listOf(line(1_000L, 5_000L, "alice"), line(4_000L, 3_000L))
        val credit = authorCreditLine(lines, texts)!!
        assertEquals(6_000L, credit.begin)
        assertEquals(11_000L, credit.end)
        assertEquals(5_000L, credit.duration)
    }

    @Test
    fun mainAndSecondaryTextFollowFormat() {
        val credit = authorCreditLine(listOf(line(0L, 2_000L, "alice\nbob")), texts)!!
        assertEquals("歌词作者：@alice，@bob", credit.text)
        assertEquals("由 AMLL TTML DB 强力驱动", credit.secondary)
        assertTrue(credit.metadata?.getBoolean(METADATA_KEY_AUTHOR_CREDIT) == true)
        assertNull(credit.words)
    }

    @Test
    fun loginsAreTrimmedAndBlankEntriesDropped() {
        val credit = authorCreditLine(listOf(line(0L, 2_000L, " alice \n\nbob ")), texts)!!
        assertEquals("歌词作者：@alice，@bob", credit.text)
    }

    @Test
    fun nullWhenTextsMissing() {
        assertNull(authorCreditLine(listOf(line(0L, 2_000L, "alice")), null))
    }

    @Test
    fun nullWhenNoAuthorMetadata() {
        assertNull(authorCreditLine(listOf(line(0L, 2_000L)), texts))
    }

    @Test
    fun nullWhenNoLines() {
        assertNull(authorCreditLine(emptyList(), texts))
    }

    @Test
    fun preprocessorSynthesizesOnlyWhenEnabled() {
        val song = Song(lyrics = listOf(line(1_000L, 5_000L, "alice")))
        val disabled = SongPreprocessor(TitleSlot.NONE, false, showLyricAuthor = false)
            .prepare(song)
        assertNull(disabled.authorCreditLine)

        val enabled = SongPreprocessor(
            TitleSlot.NONE, false, showLyricAuthor = true, authorCreditTexts = texts
        ).prepare(song)
        val credit = enabled.authorCreditLine!!
        assertEquals(6_000L, credit.begin)
        assertEquals(11_000L, credit.end)
        assertEquals(1, enabled.lines.size)
    }

    @Test
    fun preprocessorWithoutAuthorMetadataYieldsNull() {
        val song = Song(lyrics = listOf(line(1_000L, 5_000L)))
        val prepared = SongPreprocessor(
            TitleSlot.NONE, false, showLyricAuthor = true, authorCreditTexts = texts
        ).prepare(song)
        assertNull(prepared.authorCreditLine)
    }
}