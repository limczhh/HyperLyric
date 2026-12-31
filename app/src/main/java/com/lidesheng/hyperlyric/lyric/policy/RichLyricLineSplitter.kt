// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.policy

import android.graphics.Paint
import com.lidesheng.hyperlyric.common.text.TextAtomSplitter
import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import kotlin.math.roundToLong

internal const val METADATA_SPLIT_LYRIC_FRAGMENT = "hyperlyric:split-lyric-fragment"
internal const val METADATA_SPLIT_SECONDARY_PLACEHOLDER = "hyperlyric:split-secondary-placeholder"
internal const val METADATA_SPLIT_AUTO_WRAP = "hyperlyric:split-auto-wrap"
internal const val METADATA_SPLIT_OVERFLOW = "hyperlyric:split-overflow"
internal const val METADATA_SPLIT_SAFE_LEFT_WIDTH_PX = "hyperlyric:split-safe-left-width-px"
internal const val METADATA_SPLIT_DIVIDER_X = "hyperlyric:split-divider-x"

/**
 * Splits one rich lyric line for the separated Super Island mode.
 *
 * - When the lyric **fits** (`textWidth <= leftWidth + rightWidth`), splits at the most balanced
 *   pixel midpoint `W / 2` clamped to `[max(0, W - R), min(W, L)]` without slicing a grapheme
 *   cluster or ASCII word. Slot alignment only controls drawing inside each View.
 * - When the lyric **overflows** (`textWidth > leftWidth + rightWidth`), the left slot strictly
 *   avoids slicing an atom at initial display (`leftTextWidth <= leftWidth`); the crossing atom
 *   and everything after it are pushed to the right slot.
 */
object RichLyricLineSplitter {

    data class SplitLineResult(
        val left: IRichLyricLine,
        val right: IRichLyricLine,
        val primaryOverflow: Boolean = false,
        val primarySafeSplitPx: Float = 0f,
        val primaryDividerX: Float = 0f
    )

    /**
     * Pure text-width measurement seam so the split algorithm can be unit-tested on the JVM
     * without requiring Android's native [Paint].
     */
    fun interface TextMeasurer : TextAtomSplitter.TextMeasurer

    private fun Paint.asTextMeasurer(): TextMeasurer = TextMeasurer { text, start, end ->
        if (start >= end) 0f else measureText(text, start, end)
    }

    /**
     * The two container behaviors used by separated lyrics.
     *
     * [Fixed] keeps both content containers at one size. [Dynamic] interpolates the pair from its
     * minimum bounds to its maximum bounds according to the measured lyric width.
     */
    sealed interface ContainerWidthSpec {
        fun resolveContainerWidths(totalTextWidthPx: Float): Pair<Float, Float>

        data class Fixed(
            val leftWidthPx: Float,
            val rightWidthPx: Float
        ) : ContainerWidthSpec {
            override fun resolveContainerWidths(totalTextWidthPx: Float): Pair<Float, Float> =
                leftWidthPx.coerceAtLeast(0f) to rightWidthPx.coerceAtLeast(0f)
        }

        data class Dynamic(
            val leftMinWidthPx: Float,
            val leftMaxWidthPx: Float,
            val rightMinWidthPx: Float,
            val rightMaxWidthPx: Float
        ) : ContainerWidthSpec {
            private val safeLeftMin: Float get() = leftMinWidthPx.coerceAtLeast(0f)
            private val safeRightMin: Float get() = rightMinWidthPx.coerceAtLeast(0f)
            private val safeLeftMax: Float get() = leftMaxWidthPx.coerceAtLeast(safeLeftMin)
            private val safeRightMax: Float get() = rightMaxWidthPx.coerceAtLeast(safeRightMin)
            private val minTotalWidthPx: Float get() = safeLeftMin + safeRightMin
            private val maxTotalWidthPx: Float get() = safeLeftMax + safeRightMax

            override fun resolveContainerWidths(totalTextWidthPx: Float): Pair<Float, Float> {
                val textWidth = totalTextWidthPx.coerceAtLeast(0f)
                if (textWidth <= minTotalWidthPx) return safeLeftMin to safeRightMin
                if (textWidth >= maxTotalWidthPx) return safeLeftMax to safeRightMax

                val range = (maxTotalWidthPx - minTotalWidthPx).coerceAtLeast(1f)
                val progress = ((textWidth - minTotalWidthPx) / range).coerceIn(0f, 1f)
                val left = safeLeftMin + (safeLeftMax - safeLeftMin) * progress
                val right = safeRightMin + (safeRightMax - safeRightMin) * progress
                return left to right
            }
        }
    }

    data class WrappedLinePair(
        val firstRow: RichLyricLine,
        val secondRow: RichLyricLine
    )

    /**
     * Wraps a single long lyric line into two rows (`firstRow` rendered with [primaryPaint] and
     * `secondRow` rendered with [secondaryPaint]) for separated Super Island mode.
     *
     * Triggering uses the **unscaled** single-line total width `singleLineLeftMaxPx + singleLineRightMaxPx`.
     * Once wrapping activates, the view enters multi-line scale, so the first row is filled in
     * exact slot order: first up to `wrappedLeftMaxPx` (no cut), then up to `wrappedRightMaxPx`
     * (no cut). Everything past that boundary flows into `secondRow`, guaranteeing the main row
     * never overflows or scrolls on either slot.
     */
    fun wrapToTwoRows(
        line: IRichLyricLine,
        primaryPaint: Paint,
        secondaryPaint: Paint,
        singleLineMaxWidthPx: Float,
        wrappedLeftMaxWidthPx: Float,
        wrappedRightMaxWidthPx: Float,
        partitionUntimedTimeline: Boolean = false
    ): WrappedLinePair? = wrapToTwoRows(
        line = line,
        primaryMeasurer = primaryPaint.asTextMeasurer(),
        secondaryMeasurer = secondaryPaint.asTextMeasurer(),
        singleLineMaxWidthPx = singleLineMaxWidthPx,
        wrappedLeftMaxWidthPx = wrappedLeftMaxWidthPx,
        wrappedRightMaxWidthPx = wrappedRightMaxWidthPx,
        partitionUntimedTimeline = partitionUntimedTimeline
    )

    internal fun wrapToTwoRows(
        line: IRichLyricLine,
        primaryMeasurer: TextMeasurer,
        secondaryMeasurer: TextMeasurer,
        singleLineMaxWidthPx: Float,
        wrappedLeftMaxWidthPx: Float,
        wrappedRightMaxWidthPx: Float,
        partitionUntimedTimeline: Boolean = false
    ): WrappedLinePair? {
        val text = line.text?.takeIf { it.isNotEmpty() } ?: return null
        val wrappedTotalWidthPx = wrappedLeftMaxWidthPx + wrappedRightMaxWidthPx
        if (singleLineMaxWidthPx <= 0f || wrappedTotalWidthPx <= 0f) return null

        val atoms = TextAtomSplitter.buildAtoms(text, primaryMeasurer)
        if (atoms.size < 2) return null

        val totalPrimaryWidth = atoms.last().endPx
        if (totalPrimaryWidth <= singleLineMaxWidthPx) return null
        // After entering multi-line scale, check whether both slots can already fit the full line.
        val leftEndAtomIdx = TextAtomSplitter.lastFittingAtomIndex(atoms, 0, 0f, wrappedLeftMaxWidthPx)
        val rightStartIdx = leftEndAtomIdx + 1
        if (rightStartIdx > atoms.lastIndex) return null
        val rightOriginPx = if (leftEndAtomIdx >= 0) atoms[leftEndAtomIdx].endPx else 0f
        val rightEndAtomIdx = TextAtomSplitter.lastFittingAtomIndex(atoms, rightStartIdx, rightOriginPx, wrappedRightMaxWidthPx)
        if (rightEndAtomIdx >= atoms.lastIndex) return null

        val wrapAtomIdx = maxOf(leftEndAtomIdx, rightEndAtomIdx)
        val wrapIndex = if (wrapAtomIdx >= 0) atoms[wrapAtomIdx].endIndex else return null
        if (wrapIndex <= 0 || wrapIndex >= text.length) return null

        val (firstText, secondText, firstWords, secondWords) = if (line.words.isNullOrEmpty()) {
            Quad(
                text.substring(0, wrapIndex),
                text.substring(wrapIndex).trimStart().takeIf { it.isNotEmpty() } ?: return null,
                null,
                null
            )
        } else {
            val (w1, w2) = splitWordsAtCharIndex(line.words.orEmpty(), wrapIndex)
            val trimmedW2 = w2.dropWhile { it.text.orEmpty().isBlank() }
            if (w1.isEmpty() || trimmedW2.isEmpty()) return null
            Quad(
                w1.joinToString("") { it.text.orEmpty() },
                trimmedW2.joinToString("") { it.text.orEmpty() },
                w1,
                trimmedW2
            )
        }

        val timelineSplit = if (partitionUntimedTimeline && line.words.isNullOrEmpty()) {
            val w1 = primaryMeasurer.measure(firstText, 0, firstText.length).coerceAtLeast(0f)
            val w2 = secondaryMeasurer.measure(secondText, 0, secondText.length).coerceAtLeast(0f)
            val total = w1 + w2
            val durationMs = (line.end - line.begin).takeIf { it > 0L }
                ?: line.duration.takeIf { it > 0L }
            if (line.begin >= 0L && durationMs != null && durationMs >= 2L && total > 0f) {
                val leftDur = (durationMs.toDouble() * w1 / total)
                    .roundToLong()
                    .coerceIn(1L, durationMs - 1L)
                TimelineSplit(line.begin + leftDur, line.begin + durationMs)
            } else {
                null
            }
        } else {
            null
        }

        val firstRow = RichLyricLine(
            begin = line.begin,
            end = timelineSplit?.splitTimeMs ?: line.end,
            duration = 0,
            isAlignedRight = line.isAlignedRight,
            metadata = line.metadata,
            text = firstText,
            words = firstWords
        )
        val secondRow = RichLyricLine(
            begin = timelineSplit?.splitTimeMs ?: secondWords?.firstOrNull()?.begin ?: line.begin,
            end = timelineSplit?.endTimeMs ?: line.end,
            duration = 0,
            isAlignedRight = line.isAlignedRight,
            metadata = line.metadata,
            text = secondText,
            words = secondWords
        )
        return WrappedLinePair(firstRow, secondRow)
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    /**
     * Splits [line] according to the resolved fixed or dynamic container policy.
     */
    fun split(
        line: IRichLyricLine,
        primaryPaint: Paint,
        secondaryPaint: Paint,
        containerWidthSpec: ContainerWidthSpec,
        partitionUntimedTimeline: Boolean = false
    ): SplitLineResult = split(
        line = line,
        primaryMeasurer = primaryPaint.asTextMeasurer(),
        secondaryMeasurer = secondaryPaint.asTextMeasurer(),
        containerWidthSpec = containerWidthSpec,
        partitionUntimedTimeline = partitionUntimedTimeline
    )

    internal fun split(
        line: IRichLyricLine,
        primaryMeasurer: TextMeasurer,
        secondaryMeasurer: TextMeasurer,
        containerWidthSpec: ContainerWidthSpec,
        partitionUntimedTimeline: Boolean = false
    ): SplitLineResult {
        val text = line.text
            ?: return SplitLineResult(toRichLyricLine(line), RichLyricLine())

        val maxSecondaryWidth = listOfNotNull(
            line.secondary?.takeIf { it.isNotEmpty() }?.let { secondaryMeasurer.measure(it, 0, it.length) },
            line.translation?.takeIf { it.isNotEmpty() }?.let { secondaryMeasurer.measure(it, 0, it.length) },
            line.roma?.takeIf { it.isNotEmpty() }?.let { secondaryMeasurer.measure(it, 0, it.length) }
        ).maxOrNull() ?: 0f
        val primaryWidthEstimate = primaryMeasurer.measure(text, 0, text.length)
        val (effectiveLeftWidth, effectiveRightWidth) = containerWidthSpec.resolveContainerWidths(
            maxOf(primaryWidthEstimate, maxSecondaryWidth)
        )
        // Both primary and secondary share the exact same physical slot widths on screen.
        val effectiveWidthSpec = ContainerWidthSpec.Fixed(
            leftWidthPx = effectiveLeftWidth,
            rightWidthPx = effectiveRightWidth
        )

        val primary = splitText(
            text = text,
            words = line.words,
            measurer = primaryMeasurer,
            containerWidthSpec = effectiveWidthSpec
        )
        val primaryOnBothSides =
            !primary.leftText.isNullOrEmpty() && !primary.rightText.isNullOrEmpty()

        val secondary = splitSecondaryText(
            text = line.secondary,
            words = line.secondaryWords,
            measurer = secondaryMeasurer,
            containerWidthSpec = effectiveWidthSpec,
            balanceIfSingleSided = primaryOnBothSides
        )
        val translation = splitSecondaryText(
            text = line.translation,
            words = line.translationWords,
            measurer = secondaryMeasurer,
            containerWidthSpec = effectiveWidthSpec,
            balanceIfSingleSided = primaryOnBothSides
        )
        val roma = splitSecondaryText(
            text = line.roma,
            words = null,
            measurer = secondaryMeasurer,
            containerWidthSpec = effectiveWidthSpec,
            balanceIfSingleSided = primaryOnBothSides
        )

        val timelineSplit = if (partitionUntimedTimeline && line.words.isNullOrEmpty()) {
            splitUntimedTimeline(line, primary, primaryMeasurer)
        } else {
            null
        }

        val leftHasSecondary = hasAnyText(secondary.leftText, translation.leftText, roma.leftText)
        val rightHasSecondary = hasAnyText(secondary.rightText, translation.rightText, roma.rightText)

        val overflowMetadata = if (primary.isOverflow) {
            listOf(
                METADATA_SPLIT_OVERFLOW to "true",
                METADATA_SPLIT_SAFE_LEFT_WIDTH_PX to primary.safeSplitWidthPx.toString(),
                METADATA_SPLIT_DIVIDER_X to primary.dividerX.toString()
            )
        } else {
            emptyList()
        }

        val leftMetadata = buildSplitMetadata(
            base = line.metadata,
            needsSecondaryPlaceholder = !leftHasSecondary && rightHasSecondary,
            extra = overflowMetadata
        )
        val rightMetadata = buildSplitMetadata(
            base = line.metadata,
            needsSecondaryPlaceholder = !rightHasSecondary && leftHasSecondary,
            extra = overflowMetadata
        )

        val leftLine = RichLyricLine(
            begin = line.begin,
            end = timelineSplit?.splitTimeMs ?: line.end,
            duration = 0,
            isAlignedRight = false,
            metadata = leftMetadata,
            text = primary.leftText.orEmpty(),
            words = primary.leftWords,
            secondary = secondary.leftText,
            secondaryWords = secondary.leftWords,
            translation = translation.leftText,
            translationWords = translation.leftWords,
            roma = roma.leftText
        )

        val rightLine = RichLyricLine(
            begin = timelineSplit?.splitTimeMs
                ?: primary.rightWords?.firstOrNull()?.begin
                ?: line.begin,
            end = timelineSplit?.endTimeMs ?: line.end,
            duration = 0,
            isAlignedRight = false,
            metadata = rightMetadata,
            text = primary.rightText.orEmpty(),
            words = primary.rightWords,
            secondary = secondary.rightText,
            secondaryWords = secondary.rightWords,
            translation = translation.rightText,
            translationWords = translation.rightWords,
            roma = roma.rightText
        )

        return SplitLineResult(
            left = leftLine,
            right = rightLine,
            primaryOverflow = primary.isOverflow,
            primarySafeSplitPx = primary.safeSplitWidthPx,
            primaryDividerX = primary.dividerX
        )
    }

    private fun hasAnyText(vararg values: String?): Boolean = values.any { !it.isNullOrEmpty() }

    private fun buildSplitMetadata(
        base: com.lidesheng.hyperlyric.lyric.model.LyricMetadata?,
        needsSecondaryPlaceholder: Boolean,
        extra: List<Pair<String, String>> = emptyList()
    ): com.lidesheng.hyperlyric.lyric.model.LyricMetadata {
        val reservedKeys = setOf(
            METADATA_SPLIT_SECONDARY_PLACEHOLDER,
            METADATA_SPLIT_OVERFLOW,
            METADATA_SPLIT_SAFE_LEFT_WIDTH_PX,
            METADATA_SPLIT_DIVIDER_X
        )
        val entries = base?.entries
            ?.filter { it.key !in reservedKeys }
            ?.map { it.key to it.value }
            .orEmpty()
        val combined = buildList {
            addAll(entries)
            add(METADATA_SPLIT_LYRIC_FRAGMENT to "true")
            if (needsSecondaryPlaceholder) {
                add(METADATA_SPLIT_SECONDARY_PLACEHOLDER to "true")
            }
            addAll(extra)
        }
        return lyricMetadataOf(*combined.toTypedArray())
    }

    /**
     * Partitions a line-only timeline at the visual split point. The lyric views can then create
     * their usual local relative-progress word while retaining one continuous left-to-right
     * highlight across both separated slots.
     */
    private fun splitUntimedTimeline(
        line: IRichLyricLine,
        primary: TextParts,
        measurer: TextMeasurer
    ): TimelineSplit? {
        val leftText = primary.leftText?.takeIf { it.isNotEmpty() } ?: return null
        val rightText = primary.rightText?.takeIf { it.isNotEmpty() } ?: return null
        if (line.begin < 0L) return null

        val durationMs = (line.end - line.begin).takeIf { it > 0L }
            ?: line.duration.takeIf { it > 0L }
            ?: return null
        if (durationMs < 2L) return null

        val leftWidth = measurer.measure(leftText, 0, leftText.length).coerceAtLeast(0f)
        val rightWidth = measurer.measure(rightText, 0, rightText.length).coerceAtLeast(0f)
        val totalWidth = leftWidth + rightWidth
        if (!totalWidth.isFinite() || totalWidth <= 0f) return null

        val leftDurationMs = (durationMs.toDouble() * leftWidth / totalWidth)
            .roundToLong()
            .coerceIn(1L, durationMs - 1L)
        return TimelineSplit(
            splitTimeMs = line.begin + leftDurationMs,
            endTimeMs = line.begin + durationMs
        )
    }

    private data class TextParts(
        val leftText: String? = null,
        val rightText: String? = null,
        val leftWords: List<LyricWord>? = null,
        val rightWords: List<LyricWord>? = null,
        val isOverflow: Boolean = false,
        val safeSplitWidthPx: Float = 0f,
        val dividerX: Float = 0f,
        val totalWidthPx: Float = 0f
    )

    private data class TimelineSplit(
        val splitTimeMs: Long,
        val endTimeMs: Long
    )

    private fun splitSecondaryText(
        text: String?,
        words: List<LyricWord>?,
        measurer: TextMeasurer,
        containerWidthSpec: ContainerWidthSpec,
        balanceIfSingleSided: Boolean
    ): TextParts {
        val result = splitText(text, words, measurer, containerWidthSpec)
        if (!balanceIfSingleSided || text.isNullOrEmpty() || result.isOverflow) return result
        val singleSided = result.leftText.isNullOrEmpty() != result.rightText.isNullOrEmpty()
        if (!singleSided) return result

        val atoms = TextAtomSplitter.buildAtoms(text, measurer)
        if (atoms.size < 2) return result

        val totalWidth = atoms.last().endPx
        val (leftWidth, rightWidth) = containerWidthSpec.resolveContainerWidths(totalWidth)
        val balancedIndex = TextAtomSplitter.pickBalancedSplitIndex(atoms, totalWidth, leftWidth, rightWidth)
            ?: return result
        val balancedPx = atoms.firstOrNull { it.endIndex == balancedIndex }?.endPx ?: 0f
        return buildTextParts(
            text = text,
            words = words,
            splitIndex = balancedIndex,
            isOverflow = false,
            safeSplitWidthPx = balancedPx,
            dividerX = leftWidth,
            totalWidthPx = totalWidth
        )
    }

    private fun splitText(
        text: String?,
        words: List<LyricWord>?,
        measurer: TextMeasurer,
        containerWidthSpec: ContainerWidthSpec
    ): TextParts {
        if (text.isNullOrEmpty()) return TextParts()

        val atoms = TextAtomSplitter.buildAtoms(text, measurer)
        if (atoms.isEmpty()) return TextParts()

        val totalWidth = atoms.last().endPx
        val (leftWidth, rightWidth) = containerWidthSpec.resolveContainerWidths(totalWidth)
        val totalContainerWidth = leftWidth + rightWidth

        val isOverflow = totalWidth > totalContainerWidth
        val splitIndex = if (isOverflow) {
            // Overflow: strictly keep left slot uncut at initial display.
            TextAtomSplitter.computeOverflowSplitIndex(atoms, leftWidth)
        } else {
            TextAtomSplitter.computeFittingSplitIndex(
                atoms = atoms,
                totalWidthPx = totalWidth,
                leftWidthPx = leftWidth,
                rightWidthPx = rightWidth
            )
        }

        val safeSplitPx = when {
            splitIndex <= 0 -> 0f
            splitIndex >= text.length -> totalWidth
            else -> atoms.firstOrNull { it.endIndex == splitIndex }?.endPx
                ?: measurer.measure(text, 0, splitIndex)
        }
        return buildTextParts(
            text = text,
            words = words,
            splitIndex = splitIndex,
            isOverflow = isOverflow,
            safeSplitWidthPx = safeSplitPx,
            dividerX = leftWidth,
            totalWidthPx = totalWidth
        )
    }

    private fun buildTextParts(
        text: String,
        words: List<LyricWord>?,
        splitIndex: Int,
        isOverflow: Boolean,
        safeSplitWidthPx: Float,
        dividerX: Float,
        totalWidthPx: Float
    ): TextParts {
        if (splitIndex <= 0) {
            return TextParts(
                rightText = text,
                rightWords = words,
                isOverflow = isOverflow,
                safeSplitWidthPx = 0f,
                dividerX = dividerX,
                totalWidthPx = totalWidthPx
            )
        }
        if (splitIndex >= text.length) {
            return TextParts(
                leftText = text,
                leftWords = words,
                isOverflow = isOverflow,
                safeSplitWidthPx = totalWidthPx,
                dividerX = dividerX,
                totalWidthPx = totalWidthPx
            )
        }

        if (words.isNullOrEmpty()) {
            return TextParts(
                leftText = text.substring(0, splitIndex),
                rightText = text.substring(splitIndex),
                isOverflow = isOverflow,
                safeSplitWidthPx = safeSplitWidthPx,
                dividerX = dividerX,
                totalWidthPx = totalWidthPx
            )
        }

        val (leftWords, rightWords) = splitWordsAtCharIndex(words, splitIndex)
        return TextParts(
            leftText = leftWords.joinToString("") { it.text.orEmpty() }
                .takeIf { it.isNotEmpty() },
            rightText = rightWords.joinToString("") { it.text.orEmpty() }
                .takeIf { it.isNotEmpty() },
            leftWords = leftWords,
            rightWords = rightWords,
            isOverflow = isOverflow,
            safeSplitWidthPx = safeSplitWidthPx,
            dividerX = dividerX,
            totalWidthPx = totalWidthPx
        )
    }

    private fun toRichLyricLine(line: IRichLyricLine): RichLyricLine {
        return line as? RichLyricLine ?: RichLyricLine(
            begin = line.begin,
            end = line.end,
            duration = line.duration,
            isAlignedRight = line.isAlignedRight,
            metadata = line.metadata,
            text = line.text,
            words = line.words,
            secondary = line.secondary,
            secondaryWords = line.secondaryWords,
            translation = line.translation,
            translationWords = line.translationWords,
            roma = line.roma
        )
    }

    /**
     * Splits word timing at a UTF-16 boundary. If a timed word crosses the boundary, its timing
     * is interpolated so both lyric views keep a valid local timeline.
     */
    private fun splitWordsAtCharIndex(
        words: List<LyricWord>,
        charIndex: Int
    ): Pair<List<LyricWord>, List<LyricWord>> {
        val leftWords = mutableListOf<LyricWord>()
        val rightWords = mutableListOf<LyricWord>()
        var charPos = 0

        for (word in words) {
            val wordText = word.text.orEmpty()
            val wordEnd = charPos + wordText.length

            when {
                wordEnd <= charIndex -> leftWords.add(word)
                charPos >= charIndex -> rightWords.add(word)
                else -> {
                    val leftLength = charIndex - charPos
                    val rightLength = wordText.length - leftLength
                    val duration = word.end - word.begin
                    val splitMs = word.begin + (duration * leftLength) / wordText.length

                    if (leftLength > 0) {
                        leftWords.add(
                            LyricWord(
                                begin = word.begin,
                                end = splitMs,
                                duration = splitMs - word.begin,
                                text = wordText.substring(0, leftLength),
                                metadata = word.metadata
                            )
                        )
                    }
                    if (rightLength > 0) {
                        rightWords.add(
                            LyricWord(
                                begin = splitMs,
                                end = word.end,
                                duration = word.end - splitMs,
                                text = wordText.substring(leftLength),
                                metadata = word.metadata
                            )
                        )
                    }
                }
            }
            charPos = wordEnd
        }
        return leftWords to rightWords
    }
}
