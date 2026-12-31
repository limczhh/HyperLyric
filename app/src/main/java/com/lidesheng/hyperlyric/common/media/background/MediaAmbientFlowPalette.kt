// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.background

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.lidesheng.hyperlyric.common.color.ColorExtractor
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

internal data class MediaAmbientFlowPalette(
    val mainColor: Int,
    val colors: IntArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaAmbientFlowPalette) return false
        return mainColor == other.mainColor && colors.contentEquals(other.colors)
    }

    override fun hashCode(): Int = 31 * mainColor + colors.contentHashCode()
}

internal object MediaAmbientFlowPaletteExtractor {
    private const val MI_PALETTE_MAX_AREA = 12544
    private const val MI_PALETTE_TONE_THRESHOLD = 20.0
    private const val MI_PALETTE_CHROMA_THRESHOLD = 20.0
    val MI_PALETTE_DEFAULT_MAIN_COLOR: Int = Color.rgb(64, 126, 191)

    fun extractCoverMainColor(bitmap: Bitmap): Int? =
        ColorExtractor.extractThemePalette(bitmap, 3).onBlackBackground.firstOrNull()

    /**
     * 对齐 miuix.mipalette.MiPalette.getMainColorHCT(Bitmap) 的纯 Kotlin 取色实现：
     * - 面积超过 MAX_AREA(12544) 时按 sqrt(MAX_AREA / area) 缩放采样
     * - 在感知均匀 LAB/HCT 空间过滤 tone < 20、tone > 80 或 chroma < 20 的非主导像素
     * - 以 36 个 10° 色相桶平滑聚合并按面积×色度权重选出主色；全灰度图回退 DEFAULT_MAIN_COLORS(64, 126, 191)
     */
    fun extractMiPaletteMainColorHct(bitmap: Bitmap): Int {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return MI_PALETTE_DEFAULT_MAIN_COLOR
        }
        val width = bitmap.width
        val height = bitmap.height
        val area = width * height
        val sample = if (area <= MI_PALETTE_MAX_AREA) {
            bitmap
        } else {
            val scale = sqrt(MI_PALETTE_MAX_AREA.toDouble() / area.toDouble()).toFloat()
            val targetW = ceil(width * scale).toInt().coerceAtLeast(1)
            val targetH = ceil(height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, false)
        }

        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        if (sample !== bitmap) sample.recycle()

        val bucketCount = 36
        val bucketWeight = DoubleArray(bucketCount)
        val bucketL = DoubleArray(bucketCount)
        val bucketA = DoubleArray(bucketCount)
        val bucketB = DoubleArray(bucketCount)
        val lab = DoubleArray(3)
        var validWeightSum = 0.0

        for (pixel in pixels) {
            if (Color.alpha(pixel) < 0x80) continue
            ColorUtils.colorToLAB(pixel, lab)
            val tone = lab[0]
            val chroma = hypot(lab[1], lab[2])
            if (tone < MI_PALETTE_TONE_THRESHOLD ||
                tone > (100.0 - MI_PALETTE_TONE_THRESHOLD) ||
                chroma < MI_PALETTE_CHROMA_THRESHOLD
            ) {
                continue
            }
            var hueDeg = Math.toDegrees(atan2(lab[2], lab[1]))
            if (hueDeg < 0.0) hueDeg += 360.0
            val bucket = ((hueDeg / 10.0).toInt()).coerceIn(0, bucketCount - 1)
            val weight = 1.0 + (chroma - MI_PALETTE_CHROMA_THRESHOLD) * 0.04
            bucketWeight[bucket] += weight
            bucketL[bucket] += lab[0] * weight
            bucketA[bucket] += lab[1] * weight
            bucketB[bucket] += lab[2] * weight
            validWeightSum += weight
        }

        if (validWeightSum <= 0.0) {
            return MI_PALETTE_DEFAULT_MAIN_COLOR
        }

        var bestBucket = 0
        var bestScore = -1.0
        for (i in 0 until bucketCount) {
            val prev = (i - 1 + bucketCount) % bucketCount
            val next = (i + 1) % bucketCount
            val score = bucketWeight[i] + 0.5 * (bucketWeight[prev] + bucketWeight[next])
            if (score > bestScore) {
                bestScore = score
                bestBucket = i
            }
        }

        val prev = (bestBucket - 1 + bucketCount) % bucketCount
        val next = (bestBucket + 1) % bucketCount
        val totalW = bucketWeight[bestBucket] + 0.5 * (bucketWeight[prev] + bucketWeight[next])
        if (totalW <= 0.0) return MI_PALETTE_DEFAULT_MAIN_COLOR

        val avgL = (bucketL[bestBucket] + 0.5 * (bucketL[prev] + bucketL[next])) / totalW
        val avgA = (bucketA[bestBucket] + 0.5 * (bucketA[prev] + bucketA[next])) / totalW
        val avgB = (bucketB[bestBucket] + 0.5 * (bucketB[prev] + bucketB[next])) / totalW
        return ColorUtils.LABToColor(avgL, avgA, avgB)
    }
}
