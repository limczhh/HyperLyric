// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.line

import android.graphics.Paint
import android.text.TextPaint
import com.lidesheng.hyperlyric.lyric.view.line.model.LyricModel
import com.lidesheng.hyperlyric.lyric.view.line.model.WordModel
import com.lidesheng.hyperlyric.lyric.view.line.model.measureLyricTextWidth

/**
 * One visual row produced by two-line auto-wrapping of a single lyric line.
 *
 * All timing/progress coordinates are expressed in the source [LyricModel]'s linear 1D coordinate
 * space so [WordProgressController] and [ProgressAnimator] continue driving a single canonical
 * progress. When a secondary Paint is supplied, [secondModel] stores the second row measured with
 * that secondary style so rendering matches the secondary row's size, font and color exactly.
 */
internal data class WrappedVisualRow(
    val lineIndex: Int,
    val charStart: Int,
    val charEnd: Int,
    val linearStart: Float,
    val linearEnd: Float,
    val width: Float,
)

/**
 * Immutable two-line wrap layout for a single [LyricModel].
 *
 * - [first] is always stationary and fits within [wrapWidthPx] (except when a single glyph is
 *   wider than [wrapWidthPx]).
 * - [second] holds the entire remainder of the line. When [isSecondLineOverflow] is true,
 *   renderers keep [first] fixed and scroll only [second].
 * - [secondModel] is measured with the secondary row's [Paint] so the wrapped second line can be
 *   rendered with exact secondary typography, word spacing and highlight coordinates.
 */
internal class WrappedLineLayout(
    val first: WrappedVisualRow,
    val second: WrappedVisualRow,
    val wrapWidthPx: Float,
    val firstModel: LyricModel? = null,
    val secondModel: LyricModel? = null,
) {
    /** Actual unscaled horizontal footprint needed to display both wrapped rows. */
    val displayWidth: Float
        get() = maxOf(first.width, second.width)

    /** Checks whether the second row overflows the given logical viewport width. */
    fun isSecondLineOverflowIn(viewportWidthPx: Float): Boolean =
        viewportWidthPx > 0f && second.width > viewportWidthPx

    val isSecondLineOverflow: Boolean
        get() = isSecondLineOverflowIn(wrapWidthPx)

    companion object {
        /**
         * Builds a two-line wrap layout using the cached character coordinates in [model] for
         * word-timed lines, or [paint] widths for plain-text lines.
         *
         * Returns `null` when wrapping is unnecessary or cannot produce two non-empty rows.
         */
        fun build(
            model: LyricModel,
            paint: Paint,
            wrapWidthPx: Float,
            secondaryPaint: TextPaint? = null,
        ): WrappedLineLayout? {
            if (!wrapWidthPx.isFinite() || wrapWidthPx <= 0f) return null
            if (model.width <= wrapWidthPx) return null

            val sourceText = if (model.isPlainText) model.text else model.wordText
            if (sourceText.length < 2) return null

            val length = sourceText.length
            val charStarts = FloatArray(length)
            val charEnds = FloatArray(length)

            if (model.isPlainText) {
                val widths = FloatArray(length)
                paint.getTextWidths(sourceText, widths)
                var cursor = 0f
                for (i in 0 until length) {
                    charStarts[i] = cursor
                    cursor += widths[i]
                    charEnds[i] = cursor
                }
            } else {
                var offset = 0
                for (word in model.words) {
                    for (i in word.chars.indices) {
                        if (offset >= length) break
                        charStarts[offset] = word.charStartPositions[i]
                        charEnds[offset] = word.charEndPositions[i]
                        offset++
                    }
                }
                if (offset < 2) return null
            }

            val base = buildFromMetrics(
                text = sourceText,
                charStarts = charStarts,
                charEnds = charEnds,
                totalWidth = model.width,
                wrapWidthPx = wrapWidthPx,
            ) ?: return null

            val resolvedSecondaryPaint = secondaryPaint ?: paint
            val firstText = sourceText.substring(base.first.charStart, base.first.charEnd)
            val firstWords = if (model.isPlainText) {
                emptyList()
            } else {
                buildRowWords(model.words, base.first.charStart, base.first.charEnd)
            }
            val firstSubModel = LyricModel(
                begin = model.begin,
                end = model.end,
                duration = model.duration,
                text = firstText,
                words = firstWords,
                isAlignedRight = model.isAlignedRight,
                metadata = model.metadata,
            ).also { it.updateSizes(paint) }
            val firstMeasuredWidth = if (model.isPlainText) {
                measureLyricTextWidth(paint, firstText)
            } else {
                firstSubModel.width
            }

            val secondText = sourceText.substring(base.second.charStart, base.second.charEnd)
            val subWords = if (model.isPlainText) {
                emptyList()
            } else {
                buildRowWords(model.words, base.second.charStart, base.second.charEnd)
            }
            val subModel = LyricModel(
                begin = model.begin,
                end = model.end,
                duration = model.duration,
                text = secondText,
                words = subWords,
                isAlignedRight = model.isAlignedRight,
                metadata = model.metadata,
            ).also { it.updateSizes(resolvedSecondaryPaint) }
            val secondMeasuredWidth = if (model.isPlainText) {
                measureLyricTextWidth(resolvedSecondaryPaint, secondText)
            } else {
                subModel.width
            }
            return WrappedLineLayout(
                first = base.first.copy(width = firstMeasuredWidth),
                second = base.second.copy(width = secondMeasuredWidth),
                wrapWidthPx = base.wrapWidthPx,
                firstModel = firstSubModel,
                secondModel = subModel,
            )
        }

        private fun buildRowWords(
            sourceWords: List<WordModel>,
            charStart: Int,
            charEnd: Int,
        ): List<WordModel> {
            val result = mutableListOf<WordModel>()
            var previous: WordModel? = null
            var globalOffset = 0
            for (word in sourceWords) {
                val wordLen = word.text.length
                val wordStart = globalOffset
                val wordEnd = globalOffset + wordLen
                globalOffset = wordEnd
                if (wordEnd <= charStart || wordStart >= charEnd) continue

                val sliceStart = (charStart - wordStart).coerceIn(0, wordLen)
                val sliceEnd = (charEnd - wordStart).coerceIn(0, wordLen)
                if (sliceEnd <= sliceStart) continue

                val sliceText = word.text.substring(sliceStart, sliceEnd)
                val newWord = WordModel(
                    begin = word.begin,
                    end = word.end,
                    duration = word.duration,
                    text = sliceText,
                    metadata = word.metadata,
                ).apply {
                    this.sustainStrength = word.sustainStrength
                    this.previous = previous
                }
                previous?.next = newWord
                result.add(newWord)
                previous = newWord
            }
            return result
        }

        /**
         * Pure-geometry entry point suitable for JVM verification without Android [Paint].
         */
        fun buildFromMetrics(
            text: String,
            charStarts: FloatArray,
            charEnds: FloatArray,
            totalWidth: Float,
            wrapWidthPx: Float,
        ): WrappedLineLayout? {
            val length = text.length
            if (!wrapWidthPx.isFinite() || wrapWidthPx <= 0f) return null
            if (totalWidth <= wrapWidthPx || length < 2) return null
            if (charStarts.size < length || charEnds.size < length) return null

            var overflowIndex = -1
            var lastBreakOpportunity = -1

            for (i in 0 until length) {
                if (charEnds[i] > wrapWidthPx) {
                    overflowIndex = i
                    break
                }
                // Never break between surrogate pairs.
                if (Character.isHighSurrogate(text[i]) && i + 1 < length &&
                    Character.isLowSurrogate(text[i + 1])
                ) {
                    continue
                }
                val ch = text[i]
                if (isBreakAfter(ch)) {
                    lastBreakOpportunity = i + 1
                } else if (i + 1 < length && isCjkBreakUnit(ch)) {
                    lastBreakOpportunity = i + 1
                }
            }

            if (overflowIndex < 0) return null

            var splitIndex = when {
                lastBreakOpportunity in 1 until length -> lastBreakOpportunity
                overflowIndex >= 1 -> overflowIndex
                else -> 1
            }

            // Avoid splitting a UTF-16 surrogate pair.
            if (splitIndex in 1 until length &&
                Character.isHighSurrogate(text[splitIndex - 1]) &&
                Character.isLowSurrogate(text[splitIndex])
            ) {
                splitIndex = if (splitIndex + 1 < length) splitIndex + 1 else splitIndex - 1
            }

            if (splitIndex <= 0 || splitIndex >= length) return null

            // Trim trailing whitespace from the first line visually (keep coordinate monotonic).
            var firstEnd = splitIndex
            while (firstEnd > 1 && text[firstEnd - 1].isWhitespace()) {
                firstEnd--
            }

            // Skip leading whitespace on the second line so it aligns cleanly with the left edge.
            var secondStart = splitIndex
            while (secondStart < length && text[secondStart].isWhitespace()) {
                secondStart++
            }
            if (secondStart >= length) return null

            val firstLinearStart = charStarts[0]
            val firstLinearEnd = charEnds[firstEnd - 1]
            val firstWidth = (firstLinearEnd - firstLinearStart).coerceAtLeast(0f)

            val secondLinearStart = charStarts[secondStart]
            val secondLinearEnd = maxOf(charEnds[length - 1], totalWidth)
            val secondWidth = (secondLinearEnd - secondLinearStart).coerceAtLeast(0f)

            return WrappedLineLayout(
                first = WrappedVisualRow(
                    lineIndex = 0,
                    charStart = 0,
                    charEnd = firstEnd,
                    linearStart = firstLinearStart,
                    linearEnd = firstLinearEnd,
                    width = firstWidth,
                ),
                second = WrappedVisualRow(
                    lineIndex = 1,
                    charStart = secondStart,
                    charEnd = length,
                    linearStart = secondLinearStart,
                    linearEnd = secondLinearEnd,
                    width = secondWidth,
                ),
                wrapWidthPx = wrapWidthPx,
            )
        }

        private fun isBreakAfter(ch: Char): Boolean =
            ch.isWhitespace() ||
                ch == ',' || ch == '.' || ch == ';' || ch == ':' ||
                ch == '!' || ch == '?' || ch == '-' || ch == '/' ||
                ch == '，' || ch == '。' || ch == '；' || ch == '：' ||
                ch == '！' || ch == '？' || ch == '、' || ch == '—' ||
                ch == '…'

        private fun isCjkBreakUnit(ch: Char): Boolean {
            val block = Character.UnicodeBlock.of(ch)
            return block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
                block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
                block == Character.UnicodeBlock.HIRAGANA ||
                block == Character.UnicodeBlock.KATAKANA ||
                block == Character.UnicodeBlock.HANGUL_SYLLABLES ||
                block == Character.UnicodeBlock.HANGUL_JAMO ||
                block == Character.UnicodeBlock.HANGUL_COMPATIBILITY_JAMO
        }
    }
}
