// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.policy

import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichLyricLineSplitterTest {

    // Deterministic measurer: CJK/full-width = 20px, ASCII/space = 10px.
    private val measurer = RichLyricLineSplitter.TextMeasurer { text, start, end ->
        var width = 0f
        for (i in start until end) {
            width += if (text[i].code < 128) 10f else 20f
        }
        width
    }

    private fun line(
        text: String,
        translation: String? = null
    ) = RichLyricLine(
        begin = 0L,
        end = 4000L,
        text = text,
        translation = translation
    )

    @Test
    fun fittingCenterEqualContainersSplitsEvenly() {
        val result = RichLyricLineSplitter.split(
            line = line("一二三四"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(100f, 100f)
        )

        assertFalse(result.primaryOverflow)
        assertEquals("一二", result.left.text)
        assertEquals("三四", result.right.text)
    }

    @Test
    fun fittingAsymmetricShortLineStillSplitsEvenly() {
        // When both slots can hold half, "一二三四" (80px) splits evenly "一二" | "三四".
        val result = RichLyricLineSplitter.split(
            line = line("一二三四"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(100f, 60f)
        )
        assertFalse(result.primaryOverflow)
        assertEquals("一二", result.left.text)
        assertEquals("三四", result.right.text)
    }

    @Test
    fun fittingAsymmetricContainerClampsMidpointWhenNarrowSideIsFull() {
        // "一二三四五六" = 120px. Half = 60px, but left slot only fits 40px (2 chars).
        // Clamp target to leftWidth (40px) -> "一二" | "三四五六", no overflow on either slot.
        val result = RichLyricLineSplitter.split(
            line = line("一二三四五六"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(45f, 100f)
        )

        assertFalse(result.primaryOverflow)
        assertEquals("一二", result.left.text)
        assertEquals("三四五六", result.right.text)
    }

    @Test
    fun overflowStrictlyAvoidsSlicingLeftAtom() {
        // 5 CJK chars = 100px, plus 1 char = 120px.
        // Left container = 95px -> only 4 chars (80px) fit on left; 5th char pushed to right.
        val result = RichLyricLineSplitter.split(
            line = line("一二三四五六七八九十"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(95f, 80f)
        )

        assertTrue(result.primaryOverflow)
        assertEquals("一二三四", result.left.text)
        assertEquals("五六七八九十", result.right.text)
        assertEquals(80f, result.primarySafeSplitPx, 0.01f)
    }

    @Test
    fun overflowPushesAllToRightWhenFirstAtomExceedsLeft() {
        val result = RichLyricLineSplitter.split(
            line = line("Supercalifragilistic"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(50f, 60f)
        )

        assertTrue(result.primaryOverflow)
        assertEquals("", result.left.text)
        assertEquals("Supercalifragilistic", result.right.text)
        assertEquals(0f, result.primarySafeSplitPx, 0.01f)
    }

    @Test
    fun asciiWordPushesRightSoLeftSlotNeverOverflows() {
        // "hi wonderful day" = 20 + 10 + 90 + 10 + 30 = 160px.
        // Equal [100, 100], center startX = 20, target = 80px -> inside "wonderful" [30, 120].
        // Putting "wonderful" on the left would be 120px > 100px, so it must be pushed right.
        val result = RichLyricLineSplitter.split(
            line = line("hi wonderful day"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(100f, 100f)
        )

        assertFalse(result.primaryOverflow)
        assertEquals("hi ", result.left.text)
        assertEquals("wonderful day", result.right.text)
    }

    @Test
    fun shortTwoCharTranslationRebalancesAcrossBothSidesWhenPrimaryIsSplit() {
        // Asymmetric containers: left=60, right=100 (T=160, divider=60).
        // Primary "一二三四五六" (120px) splits evenly "一二三" (60px <= 60px) | "四五六" (60px <= 100px).
        // Translation "你好" (40px) splits evenly "你" | "好" without being pushed to the right.
        val result = RichLyricLineSplitter.split(
            line = line(text = "一二三四五六", translation = "你好"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(60f, 100f)
        )

        assertEquals("一二三", result.left.text)
        assertEquals("四五六", result.right.text)
        assertEquals("你", result.left.translation)
        assertEquals("好", result.right.translation)
        assertFalse(result.left.metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true)
        assertFalse(result.right.metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true)
    }

    @Test
    fun singleCharTranslationMarksOtherSidePlaceholder() {
        // Translation "好" (1 atom) cannot be split; left gets placeholder metadata.
        val result = RichLyricLineSplitter.split(
            line = line(text = "一二三四五六", translation = "好"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(60f, 100f)
        )

        assertNull(result.left.translation)
        assertEquals("好", result.right.translation)
        assertTrue(result.left.metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true)
        assertFalse(result.right.metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true)
    }

    @Test
    fun dynamicAsymmetricContainerUsesSharedSlotWidthsForShortTranslation() {
        // Dynamic bounds simulate hidden rhythm + visible album (leftMin=0, rightMin=22 -> expanded by primary).
        // Primary "I am willing to stay" (200px) expands the island to near max (left=98, right=120).
        // Translation "我愿意" (60px) must use the same expanded slot widths instead of leftMin=0!
        val result = RichLyricLineSplitter.split(
            line = line(text = "I am willing to stay", translation = "我愿意"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Dynamic(
                leftMinWidthPx = 0f,
                leftMaxWidthPx = 98f,
                rightMinWidthPx = 22f,
                rightMaxWidthPx = 120f
            )
        )

        assertFalse(result.left.text.isNullOrEmpty())
        assertFalse(result.right.text.isNullOrEmpty())
        assertFalse(result.left.translation.isNullOrEmpty())
        assertFalse(result.right.translation.isNullOrEmpty())
        assertEquals("我", result.left.translation)
        assertEquals("愿意", result.right.translation)
    }

    @Test
    fun wrapToTwoRowsReturnsNullWhenLineFitsSingleRow() {
        val wrapped = RichLyricLineSplitter.wrapToTwoRows(
            line = line("一二三四"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            singleLineMaxWidthPx = 100f,
            wrappedLeftMaxWidthPx = 60f,
            wrappedRightMaxWidthPx = 65f
        )

        assertNull(wrapped)
    }

    @Test
    fun wrapToTwoRowsReturnsNullWhenMultiLineScaleMakesLineFit() {
        // Text = 120px > singleLineMax(100px), fits into [60, 65] after multiLineScale.
        val wrapped = RichLyricLineSplitter.wrapToTwoRows(
            line = line("一二三四五六"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            singleLineMaxWidthPx = 100f,
            wrappedLeftMaxWidthPx = 60f,
            wrappedRightMaxWidthPx = 65f
        )

        assertNull(wrapped)
    }

    @Test
    fun wrapToTwoRowsFillsLeftThenRightSoMainRowNeverOverflows() {
        // Each CJK char = 20px. Left slot = 55px (fits 2 chars = 40px),
        // right slot = 55px (fits 2 chars = 40px). Total sum 110px would fit 5 chars (100px),
        // but slot-by-slot filling puts 2+2=4 chars on row 1 and flows the rest to row 2!
        val wrapped = RichLyricLineSplitter.wrapToTwoRows(
            line = line("一二三四五六七八"),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            singleLineMaxWidthPx = 80f,
            wrappedLeftMaxWidthPx = 55f,
            wrappedRightMaxWidthPx = 55f
        )

        assertTrue(wrapped != null)
        assertEquals("一二三四", wrapped!!.firstRow.text)
        assertEquals("五六七八", wrapped.secondRow.text)

        val firstSplit = RichLyricLineSplitter.split(
            line = wrapped.firstRow,
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            containerWidthSpec = RichLyricLineSplitter.ContainerWidthSpec.Fixed(55f, 55f)
        )
        assertFalse(firstSplit.primaryOverflow)
        assertEquals("一二", firstSplit.left.text)
        assertEquals("三四", firstSplit.right.text)
    }

    @Test
    fun wrapToTwoRowsPreservesWordTimingAcrossRows() {
        val words = listOf(
            LyricWord(begin = 0L, end = 500L, duration = 500L, text = "hello"),
            LyricWord(begin = 500L, end = 600L, duration = 100L, text = " "),
            LyricWord(begin = 600L, end = 1200L, duration = 600L, text = "world"),
            LyricWord(begin = 1200L, end = 1300L, duration = 100L, text = " "),
            LyricWord(begin = 1300L, end = 2000L, duration = 700L, text = "again")
        )
        // "hello world again" = 170px, [60, 60] -> left "hello " (60px), right "world " (60px), row 2 "again".
        val wrapped = RichLyricLineSplitter.wrapToTwoRows(
            line = RichLyricLine(
                begin = 0L,
                end = 2000L,
                text = "hello world again",
                words = words
            ),
            primaryMeasurer = measurer,
            secondaryMeasurer = measurer,
            singleLineMaxWidthPx = 100f,
            wrappedLeftMaxWidthPx = 60f,
            wrappedRightMaxWidthPx = 60f
        )

        assertTrue(wrapped != null)
        assertEquals("hello world ", wrapped!!.firstRow.text)
        assertEquals("again", wrapped.secondRow.text)
        assertEquals(1300L, wrapped.secondRow.begin)
        assertEquals(1300L, wrapped.secondRow.words?.firstOrNull()?.begin)
    }
}
