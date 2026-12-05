package com.lidesheng.hyperlyric.lyric.view

import com.lidesheng.hyperlyric.common.lyric.LyricContentDisplaySettings
import com.lidesheng.hyperlyric.common.lyric.LyricPresentationResolver
import com.lidesheng.hyperlyric.common.lyric.LyricSecondaryContent
import com.lidesheng.hyperlyric.common.lyric.METADATA_KEY_AUTHOR_CREDIT
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 作者署名行的渲染 bypass 测试：副行固定驱动文案不受副行内容开关影响，
 * 主行不生成模拟逐字，呈现解析器对署名行强制选中副行内容。
 */
class AuthorCreditRenderTest {

    private fun creditLine(): RichLyricLine =
        RichLyricLine(
            begin = 6_000L,
            end = 11_000L,
            duration = 5_000L,
            text = "歌词作者：@alice",
            secondary = "由 AMLL TTML DB 强力驱动"
        ).apply {
            metadata = lyricMetadataOf(METADATA_KEY_AUTHOR_CREDIT to "true")
        }

    @Test
    fun secondaryAlwaysShowsEvenWhenAllContentDisabled() {
        val assembler = LyricLineAssembler(
            displayTranslation = false,
            displayRoma = false,
            displayBackgroundVocal = false
        )
        val result = assembler.buildSecondary(creditLine())
        assertTrue(result.alwaysShow)
        assertEquals("由 AMLL TTML DB 强力驱动", result.line.text)
        assertTrue(result.line.words.isNullOrEmpty())
    }

    @Test
    fun mainHasNoSimulatedWordsWithRelativeProgress() {
        val assembler = LyricLineAssembler(enableRelativeProgress = true)
        val result = assembler.buildMain(creditLine())
        assertTrue(result.line.words.isNullOrEmpty())
        assertFalse(result.hasSimulatedWordTiming)
        assertEquals("歌词作者：@alice", result.line.text)
    }

    @Test
    fun resolverForcesSecondaryContentForCreditLine() {
        val settings = LyricContentDisplaySettings(
            showTranslation = false,
            showRoma = false,
            showNextLyric = false,
            order = LyricSecondaryContent.DEFAULT_ORDER,
            showBackgroundVocal = false,
            showOverlappingLine = false
        )
        val presentation = LyricPresentationResolver.resolve(
            activeLines = listOf(creditLine()),
            nextLine = null,
            songLines = null,
            settings = settings,
            autoDuet = false
        )
        assertEquals(LyricSecondaryContent.BACKGROUND_VOCAL, presentation.secondaryContent)
        assertEquals("歌词作者：@alice", presentation.primary?.text)
    }
}