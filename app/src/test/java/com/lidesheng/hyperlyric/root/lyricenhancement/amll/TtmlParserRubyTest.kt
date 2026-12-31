// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class TtmlParserRubyTest {

    private fun ttml(bodyContent: String, headContent: String = ""): String = """
        <tt xmlns="http://www.w3.org/ns/ttml"
            xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
            xmlns:tts="http://www.w3.org/ns/ttml#styling"
            xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
            itunes:timing="Word" xml:lang="zh-Hans">
          <head><metadata>$headContent</metadata></head>
          <body><div>$bodyContent</div></body>
        </tt>
    """.trimIndent()

    private fun parseLines(bodyContent: String): List<RichLyricLine> {
        val lines = TtmlParser().parse(ttml(bodyContent), preferredLang = "zh-CN")
        assertNotNull(lines)
        return lines.orEmpty()
    }

    @Test
    fun rubyWordUsesBaseTextAndCombinedRubyTiming() {
        val lines = parseLines(
            """
            <p begin="00:01.000" end="00:03.000">
              <span tts:ruby="container">
                <span tts:ruby="base">夕</span>
                <span tts:ruby="textContainer">
                  <span tts:ruby="text" begin="00:01.000" end="00:01.210">ゆ</span>
                  <span tts:ruby="text" begin="00:01.210" end="00:01.549">う</span>
                </span>
              </span>
              <span begin="00:01.549" end="00:02.000">闇</span>
            </p>
            """.trimIndent()
        )

        val line = lines.single()
        assertEquals("夕闇", line.text)
        assertEquals("夕闇", line.normalize().text)
        assertEquals(listOf("夕", "闇"), line.words?.map { it.text })
        assertEquals(1000L, line.words?.get(0)?.begin)
        assertEquals(1549L, line.words?.get(0)?.end)
        assertEquals(549L, line.words?.get(0)?.duration)
        assertEquals(1549L, line.words?.get(1)?.begin)
        assertEquals(2000L, line.words?.get(1)?.end)
    }

    @Test
    fun multiCharBaseWithSingleLatinRubyKeepsBaseOnly() {
        val lines = parseLines(
            """
            <p begin="13.000" end="18.000">
              <span tts:ruby="container">
                <span tts:ruby="base">昨日</span>
                <span tts:ruby="textContainer"><span tts:ruby="text" begin="13.092" end="13.819">きのう</span></span>
              </span>
              <span tts:ruby="container">
                <span tts:ruby="base">ゲージ</span>
                <span tts:ruby="textContainer"><span tts:ruby="text" begin="14.000" end="15.000">Gauge</span></span>
              </span>
            </p>
            """.trimIndent()
        )

        val line = lines.single()
        assertEquals("昨日ゲージ", line.text)
        assertEquals("昨日ゲージ", line.normalize().text)
        assertEquals(listOf("昨日", "ゲージ"), line.words?.map { it.text })
        assertEquals(13092L, line.words?.get(0)?.begin)
        assertEquals(13819L, line.words?.get(0)?.end)
        assertEquals(14000L, line.words?.get(1)?.begin)
        assertEquals(15000L, line.words?.get(1)?.end)
    }

    @Test
    fun euphoricFieldFirstLineMatchesAllRedBoxedKanji() {
        val p = """
            <p begin="14.001" end="25.992" itunes:key="L1" ttm:agent="v1"><span tts:ruby="container"><span tts:ruby="base">夕</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="14.001" end="14.210">ゆ</span><span tts:ruby="text" begin="14.210" end="14.549">う</span></span></span><span tts:ruby="container"><span tts:ruby="base">闇</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="14.549" end="15.150">や</span><span tts:ruby="text" begin="15.150" end="15.473">み</span></span></span><span tts:ruby="container"><span tts:ruby="base">迫</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="15.473" end="16.107">せ</span><span tts:ruby="text" begin="16.107" end="16.732">ま</span></span></span><span begin="16.732" end="17.194">る</span><span tts:ruby="container"><span tts:ruby="base">街</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="17.194" end="17.929">ま</span><span tts:ruby="text" begin="17.929" end="18.108">ち</span></span></span><span begin="18.108" end="18.364">の</span><span tts:ruby="container"><span tts:ruby="base">景</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="18.364" end="18.521">け</span></span></span><span tts:ruby="container"><span tts:ruby="base">色</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="18.521" end="18.984">し</span><span tts:ruby="text" begin="18.984" end="19.188">き</span></span></span><span begin="19.188" end="19.912">に</span> <span tts:ruby="container"><span tts:ruby="base">佇</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="20.392" end="20.990">た</span><span tts:ruby="text" begin="20.990" end="21.480">た</span><span tts:ruby="text" begin="21.480" end="21.968">ず</span></span></span><span begin="21.968" end="22.527">む</span><span tts:ruby="container"><span tts:ruby="base">独</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="22.527" end="23.178">ひ</span><span tts:ruby="text" begin="23.178" end="23.587">と</span></span></span><span begin="23.587" end="24.241">り</span><span begin="24.241" end="25.992">で</span><span ttm:role="x-translation" xml:lang="zh-CN">独自一人寄身于夜暗来袭的大街晚景里</span></p>
        """.trimIndent()

        val line = parseLines(p).single()
        val expected = "夕闇迫る街の景色に 佇む独りで"
        assertEquals(expected, line.text)
        assertEquals(expected, line.normalize().text)
        assertEquals(
            listOf("夕", "闇", "迫", "る", "街", "の", "景", "色", "に", " 佇", "む", "独", "り", "で"),
            line.words?.map { it.text }
        )
        assertEquals("独自一人寄身于夜暗来袭的大街晚景里", line.translation)
        assertNull(line.roma)
        assertTrue(LyricsValidator.isValidLyrics(listOf(line)))
    }

    @Test
    fun ignitionLineMatchesAllRedBoxedKanji() {
        val p = """
            <p begin="1:24.379" end="1:29.808" itunes:key="L18" ttm:agent="v1"><span tts:ruby="container"><span tts:ruby="base">連</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1:24.379" end="1:24.683">つ</span></span></span><span begin="1:24.683" end="1:25.115">れ</span><span begin="1:25.115" end="1:25.410">て</span><span tts:ruby="container"><span tts:ruby="base">行</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1:25.410" end="1:25.587">い</span></span></span><span begin="1:25.587" end="1:26.050">け</span><span begin="1:26.050" end="1:26.747">よ</span> <span tts:ruby="container"><span tts:ruby="base">果</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1:26.962" end="1:27.213">は</span></span></span><span begin="1:27.213" end="1:27.400">て</span><span begin="1:27.400" end="1:27.615">ま</span><span begin="1:27.615" end="1:27.816">で</span><span tts:ruby="container"><span tts:ruby="base">見</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1:27.816" end="1:28.031">み</span></span></span><span tts:ruby="container"><span tts:ruby="base">届</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1:28.031" end="1:28.867">とど</span></span></span><span begin="1:28.867" end="1:29.167">け</span><span begin="1:29.167" end="1:29.257">る</span><span begin="1:29.257" end="1:29.808">よ</span><span ttm:role="x-translation" xml:lang="zh-Hans">带我走吧 我会见证至旅途的尽头</span><span ttm:role="x-roman">tsu re te i ke yo ha te ma de mi to do ke ru yo</span></p>
        """.trimIndent()

        val line = parseLines(p).single()
        assertEquals("連れて行けよ 果てまで見届けるよ", line.text)
        assertEquals("連れて行けよ 果てまで見届けるよ", line.normalize().text)
        assertEquals(
            listOf("連", "れ", "て", "行", "け", "よ", " 果", "て", "ま", "で", "見", "届", "け", "る", "よ"),
            line.words?.map { it.text }
        )
        assertEquals("tsu re te i ke yo ha te ma de mi to do ke ru yo", line.roma)
        assertTrue(LyricsValidator.isValidLyrics(listOf(line)))
    }

    @Test
    fun rubyInsideBackgroundVocalProducesWordTimingWithoutRubyText() {
        val lines = parseLines(
            """
            <p begin="10.000" end="14.000">
              <span begin="10.000" end="11.000">主</span>
              <span ttm:role="x-bg"><span tts:ruby="container"><span tts:ruby="base">声</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="10.000" end="10.500">こ</span><span tts:ruby="text" begin="10.500" end="11.000">え</span></span></span><span begin="11.000" end="12.000">だ</span></span>
            </p>
            """.trimIndent()
        )

        val line = lines.single()
        assertEquals("主", line.text)
        assertEquals("声だ", line.secondary)
        assertEquals(listOf("声", "だ"), line.secondaryWords?.filter { !it.text.isNullOrBlank() }?.map { it.text })
        assertEquals(10000L, line.secondaryWords?.firstOrNull()?.begin)
        assertEquals(11000L, line.secondaryWords?.get(1)?.begin)
        assertEquals(12000L, line.secondaryWords?.get(1)?.end)
        assertTrue(LyricsValidator.isValidLyrics(listOf(line)))
    }

    @Test
    fun rubyOuterTimingTakesPrecedenceOverInnerTimings() {
        val lines = parseLines(
            """
            <p begin="19.000" end="22.000">
              <span tts:ruby="container" begin="19.500" end="21.500">
                <span tts:ruby="base">外</span>
                <span tts:ruby="textContainer"><span tts:ruby="text" begin="20.000" end="20.100">そと</span></span>
              </span>
            </p>
            """.trimIndent()
        )

        val word = lines.single().words?.single()
        assertEquals("外", word?.text)
        assertEquals(19500L, word?.begin)
        assertEquals(21500L, word?.end)
    }

    @Test
    fun untimedRubyFallsBackToBaseWithoutKana() {
        val lines = parseLines(
            """
            <p begin="1.000" end="3.000">
              <span tts:ruby="container"><span tts:ruby="base">漢</span><span tts:ruby="textContainer"><span tts:ruby="text">かん</span></span></span>
            </p>
            """.trimIndent()
        )

        val line = lines.single()
        assertEquals("漢", line.text)
        assertEquals("漢", line.normalize().text)
        assertNull(line.words)
        assertFalse(line.text.orEmpty().contains("かん"))
    }

    @Test
    fun rubyWithoutBaseIsSkippedWithoutDroppingLine() {
        val lines = parseLines(
            """
            <p begin="1.000" end="3.000">
              <span tts:ruby="container"><span tts:ruby="textContainer"><span tts:ruby="text" begin="1.000" end="2.000">だけ</span></span></span><span begin="2.000" end="3.000">残</span>
            </p>
            """.trimIndent()
        )

        val line = lines.single()
        assertEquals("残", line.text)
        assertEquals("残", line.normalize().text)
        assertEquals(1, line.words?.size)
        assertTrue(LyricsValidator.isValidLyrics(listOf(line)))
    }

    @Test
    fun overlappingRubyTimingsAreClampedAndPassValidator() {
        val lines = parseLines(
            """
            <p begin="1.000" end="4.000">
              <span tts:ruby="container"><span tts:ruby="base">甲</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1.000" end="2.500">こ</span></span></span><span tts:ruby="container"><span tts:ruby="base">乙</span><span tts:ruby="textContainer"><span tts:ruby="text" begin="1.500" end="1.600">お</span><span tts:ruby="text" begin="1.600" end="3.000">つ</span></span></span>
            </p>
            """.trimIndent()
        )

        assertEquals(1, lines.size)
        assertEquals("甲乙", lines.single().normalize().text)
        assertTrue(LyricsValidator.isValidLyrics(lines))
    }
}
