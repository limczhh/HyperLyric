// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.graphics.Paint
import android.util.DisplayMetrics
import android.util.TypedValue
import com.lidesheng.hyperlyric.common.text.TextAtomSplitter
import com.lidesheng.hyperlyric.common.text.TextAtomSplitter.asTextMeasurer

/**
 * 通知槽位适配器：根据目标通知类型（普通通知 / OS2 焦点 / OS3 焦点）
 * 复用 [TextAtomSplitter] 计算各槽位实际需要展示的文本，避免无用切分和字素簇截断。
 */
class LyricSplitter(
    private val paint: Paint,
    displayMetrics: DisplayMetrics
) {
    enum class NotificationMode {
        NORMAL,
        FOCUS_OS3,
        FOCUS_OS2
    }

    data class NotificationSlots(
        val capsuleText: String,
        val islandLeft: String,
        val islandRight: String,
        val cardTitle: String,
        val cardContent: String
    )

    data class Config(
        val mode: NotificationMode,
        val showIslandLeftAlbum: Boolean,
        val showAlbumArt: Boolean,
        val disableLyricSplit: Boolean,
        val limitMaxWidth: Boolean,
        val maxWidth: Int
    )

    private val measurer = paint.asTextMeasurer()
    private val defaultSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13f, displayMetrics)

    private fun scalePxToInternalLimit(targetLimitPx: Float): Float {
        return targetLimitPx * (paint.textSize / defaultSizePx.coerceAtLeast(1f))
    }

    fun split(text: String, config: Config): NotificationSlots {
        if (text.isBlank()) {
            return NotificationSlots(
                capsuleText = "HyperLyric",
                islandLeft = "",
                islandRight = "HyperLyric",
                cardTitle = "",
                cardContent = "HyperLyric"
            )
        }

        val atoms = TextAtomSplitter.buildAtoms(text, measurer)
        val totalWidth = atoms.lastOrNull()?.endPx ?: 0f

        val (islandLeft, islandRight) = if (config.mode == NotificationMode.NORMAL) {
            "" to ""
        } else {
            resolveIslandSlots(text, atoms, totalWidth, config)
        }

        val (cardTitle, cardContent) = resolveCardSlots(text, atoms, totalWidth, config)

        return NotificationSlots(
            capsuleText = text,
            islandLeft = islandLeft,
            islandRight = islandRight,
            cardTitle = cardTitle,
            cardContent = cardContent
        )
    }

    private fun resolveIslandSlots(
        text: String,
        atoms: List<TextAtomSplitter.Atom>,
        totalWidth: Float,
        config: Config
    ): Pair<String, String> {
        if (config.disableLyricSplit) {
            val right = if (config.limitMaxWidth) {
                val halfMaxWidthPx = scalePxToInternalLimit(config.maxWidth.toFloat()) / 2f
                truncateToWidth(text, atoms, halfMaxWidthPx)
            } else {
                text
            }
            return "" to right
        }

        if (atoms.isEmpty()) return "" to text

        val leftLimitPx: Float
        val rightLimitPx: Float
        val truncateRight: Boolean

        if (config.limitMaxWidth) {
            val maxWidthPx = scalePxToInternalLimit(config.maxWidth.toFloat())
            val halfLimitPx = maxWidthPx / 2f
            leftLimitPx = if (config.showIslandLeftAlbum) {
                (halfLimitPx - scalePxToInternalLimit(LEFT_ALBUM_RESERVE_PX)).coerceAtLeast(0f)
            } else {
                halfLimitPx
            }
            rightLimitPx = halfLimitPx
            truncateRight = true
        } else {
            val cutLimitPx = scalePxToInternalLimit(
                if (config.showIslandLeftAlbum) STD_TOTAL_WITH_ALBUM_PX else STD_TOTAL_NO_ALBUM_PX
            )
            leftLimitPx = scalePxToInternalLimit(
                if (config.showIslandLeftAlbum) STD_LEFT_WITH_ALBUM_PX else STD_LEFT_NO_ALBUM_PX
            )
            rightLimitPx = (cutLimitPx - leftLimitPx).coerceAtLeast(0f)
            truncateRight = false
        }

        val splitIndex = if (totalWidth <= leftLimitPx + rightLimitPx) {
            TextAtomSplitter.computeFittingSplitIndex(
                atoms = atoms,
                totalWidthPx = totalWidth,
                leftWidthPx = leftLimitPx,
                rightWidthPx = rightLimitPx
            )
        } else {
            TextAtomSplitter.computeOverflowSplitIndex(atoms, leftLimitPx)
        }

        var left = text.substring(0, splitIndex).trim()
        var right = text.substring(splitIndex).trim()
        if (truncateRight && totalWidth > leftLimitPx + rightLimitPx && right.isNotEmpty()) {
            val rightAtoms = TextAtomSplitter.buildAtoms(right, measurer)
            right = truncateToWidth(right, rightAtoms, rightLimitPx)
        }

        if (right.isEmpty() && left.isNotEmpty()) {
            right = left
            left = ""
        }
        return left to right
    }

    private fun resolveCardSlots(
        text: String,
        atoms: List<TextAtomSplitter.Atom>,
        totalWidth: Float,
        config: Config
    ): Pair<String, String> {
        // OS2 焦点通知的 content 槽位被 songInfo 占用，歌词只占 title，保留完整文本交给系统省略/滚动
        if (config.mode == NotificationMode.FOCUS_OS2) {
            return text to ""
        }

        val focusLimitPx = scalePxToInternalLimit(
            if (config.showAlbumArt) CARD_LIMIT_WITH_ALBUM_PX else CARD_LIMIT_NO_ALBUM_PX
        )
        if (atoms.isEmpty() || totalWidth <= focusLimitPx) {
            return text to " "
        }

        val cutIndex = TextAtomSplitter.computeOverflowSplitIndex(atoms, focusLimitPx)
            .takeIf { it > 0 }
            ?: return text to " "
        return text.substring(0, cutIndex).trim() to text.substring(cutIndex).trim()
    }

    private fun truncateToWidth(
        text: String,
        atoms: List<TextAtomSplitter.Atom>,
        maxWidthPx: Float
    ): String {
        if (atoms.isEmpty() || atoms.last().endPx <= maxWidthPx) return text
        val cutIndex = TextAtomSplitter.computeOverflowSplitIndex(atoms, maxWidthPx)
        return if (cutIndex > 0) text.substring(0, cutIndex).trim() else ""
    }

    private companion object {
        const val LEFT_ALBUM_RESERVE_PX = 80f
        const val STD_TOTAL_WITH_ALBUM_PX = 650f
        const val STD_TOTAL_NO_ALBUM_PX = 720f
        const val STD_LEFT_WITH_ALBUM_PX = 280f
        const val STD_LEFT_NO_ALBUM_PX = 360f
        const val CARD_LIMIT_WITH_ALBUM_PX = 560f
        const val CARD_LIMIT_NO_ALBUM_PX = 680f
    }
}
