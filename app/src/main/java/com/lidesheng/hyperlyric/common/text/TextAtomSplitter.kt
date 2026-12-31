// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.text

import android.graphics.Paint
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.abs

/**
 * Shared grapheme-cluster + ASCII-word atomic text splitter.
 *
 * Used by both module-side [com.lidesheng.hyperlyric.lyric.policy.RichLyricLineSplitter]
 * and notification-side slot formatting so both paths stay safe with emoji, combining marks,
 * and contiguous ASCII words.
 */
object TextAtomSplitter {

    /**
     * Pure text-width measurement seam so split algorithms can be unit-tested on the JVM
     * without requiring Android's native [Paint].
     */
    fun interface TextMeasurer {
        fun measure(text: String, start: Int, end: Int): Float
    }

    data class Atom(
        val startIndex: Int,
        val endIndex: Int,
        val startPx: Float,
        val endPx: Float
    )

    fun Paint.asTextMeasurer(): TextMeasurer = TextMeasurer { text, start, end ->
        if (start >= end) 0f else measureText(text, start, end)
    }

    /**
     * Returns the last atom index >= [startIdx] whose end width relative to [originPx] fits within
     * [capacityPx], or `startIdx - 1` if even the first atom cannot fit.
     */
    fun lastFittingAtomIndex(
        atoms: List<Atom>,
        startIdx: Int,
        originPx: Float,
        capacityPx: Float
    ): Int {
        var lastFit = startIdx - 1
        for (i in startIdx..atoms.lastIndex) {
            if (atoms[i].endPx - originPx <= capacityPx) {
                lastFit = i
            } else {
                break
            }
        }
        return lastFit
    }

    /**
     * Overflow split: returns the largest atom end whose pixel width does not exceed [leftWidthPx].
     * If even the first atom exceeds [leftWidthPx], returns 0 so the entire line starts on the right.
     */
    fun computeOverflowSplitIndex(
        atoms: List<Atom>,
        leftWidthPx: Float
    ): Int {
        var lastSafeEnd = 0
        for (atom in atoms) {
            if (atom.endPx <= leftWidthPx) {
                lastSafeEnd = atom.endIndex
            } else {
                break
            }
        }
        return lastSafeEnd
    }

    /**
     * Fitting split (`totalWidthPx <= leftWidthPx + rightWidthPx`): always aims for the most
     * visually balanced pixel midpoint (`W / 2`) clamped to `[max(0, W - R), min(W, L)]`.
     */
    fun computeFittingSplitIndex(
        atoms: List<Atom>,
        totalWidthPx: Float,
        leftWidthPx: Float,
        rightWidthPx: Float
    ): Int {
        val minLeft = (totalWidthPx - rightWidthPx).coerceAtLeast(0f)
        val maxLeft = leftWidthPx.coerceAtMost(totalWidthPx).coerceAtLeast(0f)
        val targetPx = (totalWidthPx / 2f).coerceIn(minLeft, maxLeft.coerceAtLeast(minLeft))

        if (targetPx <= 0f) return 0
        if (targetPx >= totalWidthPx) return atoms.last().endIndex

        for (atom in atoms) {
            if (targetPx <= atom.startPx) return atom.startIndex
            if (targetPx < atom.endPx) {
                return chooseAtomSide(
                    atom = atom,
                    targetPx = targetPx,
                    totalWidthPx = totalWidthPx,
                    leftWidthPx = leftWidthPx,
                    rightWidthPx = rightWidthPx
                )
            }
        }
        return atoms.last().endIndex
    }

    /**
     * Picks the most visually balanced non-empty atom boundary that fits inside both slots.
     */
    fun pickBalancedSplitIndex(
        atoms: List<Atom>,
        totalWidthPx: Float,
        leftWidthPx: Float,
        rightWidthPx: Float
    ): Int? {
        var bestIndex: Int? = null
        var bestDiff = Float.POSITIVE_INFINITY
        for (i in 0 until atoms.lastIndex) {
            val leftPx = atoms[i].endPx
            val rightPx = totalWidthPx - leftPx
            if (leftPx > leftWidthPx || rightPx > rightWidthPx) continue
            val diff = abs(leftPx - rightPx)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIndex = atoms[i].endIndex
            }
        }
        return bestIndex
    }

    /**
     * Builds indivisible atoms from [text]: grapheme clusters by default, with contiguous ASCII
     * letters/digits merged into a single word atom.
     */
    fun buildAtoms(text: String, measurer: TextMeasurer): List<Atom> {
        val boundaries = characterBoundaries(text)
        if (boundaries.size < 2) return emptyList()

        val atoms = ArrayList<Atom>(boundaries.size - 1)
        var i = 0
        while (i < boundaries.lastIndex) {
            val start = boundaries[i]
            var end = boundaries[i + 1]
            var nextIdx = i + 1

            if (isAsciiAlnumSpan(text, start, end)) {
                while (nextIdx < boundaries.lastIndex) {
                    val candStart = boundaries[nextIdx]
                    val candEnd = boundaries[nextIdx + 1]
                    if (isAsciiAlnumSpan(text, candStart, candEnd)) {
                        end = candEnd
                        nextIdx++
                    } else {
                        break
                    }
                }
            }

            val startPx = measurer.measure(text, 0, start)
            val endPx = measurer.measure(text, 0, end)
            atoms.add(Atom(start, end, startPx, endPx))
            i = nextIdx
        }
        return atoms
    }

    private fun chooseAtomSide(
        atom: Atom,
        targetPx: Float,
        totalWidthPx: Float,
        leftWidthPx: Float,
        rightWidthPx: Float
    ): Int {
        if (atom.endPx > leftWidthPx) return atom.startIndex

        val rightFits = (totalWidthPx - atom.startPx) <= rightWidthPx
        if (!rightFits) return atom.endIndex

        val distToRight = abs(targetPx - atom.startPx)
        val distToLeft = abs(atom.endPx - targetPx)
        return when {
            distToRight < distToLeft -> atom.startIndex
            distToLeft < distToRight -> atom.endIndex
            else -> {
                val balanceRight = abs(atom.startPx - (totalWidthPx - atom.startPx))
                val balanceLeft = abs(atom.endPx - (totalWidthPx - atom.endPx))
                if (balanceLeft < balanceRight) atom.endIndex else atom.startIndex
            }
        }
    }

    private fun isAsciiAlnumSpan(text: String, start: Int, end: Int): Boolean {
        if (end - start != 1) return false
        val c = text[start]
        return c.code < 128 && c.isLetterOrDigit()
    }

    /** Android's text layout is UTF-16 based, but a split must not cut a grapheme cluster. */
    private fun characterBoundaries(text: String): List<Int> {
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(text)
        val boundaries = ArrayList<Int>(text.length + 1)
        var boundary = iterator.first()
        while (boundary != BreakIterator.DONE) {
            boundaries.add(boundary)
            boundary = iterator.next()
        }
        return boundaries
    }
}
