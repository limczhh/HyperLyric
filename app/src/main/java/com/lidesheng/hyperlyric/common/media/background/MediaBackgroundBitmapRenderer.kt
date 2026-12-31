// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.background

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.lidesheng.hyperlyric.common.RootConstants
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 通知中心 / 超级岛展开态媒体卡片与 App 预览共享的 5 种自定义背景像素渲染管线。
 * 不依赖 Xposed 或 SystemUI 私有 API，模糊步骤由调用方通过 blur 回调注入（真机可用
 * HardwareRenderer RenderEffect，预览侧可直接复用软件 3-pass 高斯模糊）。
 */
internal object MediaBackgroundBitmapRenderer {
    private const val MAX_BLUR_SOURCE_EDGE = 512

    fun renderCoverArt(
        artwork: Bitmap,
        backgroundStart: Int,
        darkMode: Boolean,
        seed: Int,
        width: Int,
        height: Int,
        blur: (Bitmap, Float) -> Bitmap = ::softwareBlurCopy
    ): Bitmap {
        if (width <= 0 || height <= 0 || artwork.isRecycled) return createBitmap(1, 1)
        val tile = artwork.scaleOwned(132, 132)
        val smallTile = tile.scaleOwned(66, 66)
        val mosaic = createBitmap(264, 264)
        val canvas = Canvas(mosaic)
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val matrix = Matrix()
        val random = Random(seed)
        val positions = arrayOf(0f to 0f, 132f to 0f, 0f to 132f, 132f to 132f, 99f to 99f)
        positions.forEachIndexed { index, position ->
            val source = if (index < 4) tile else smallTile
            matrix.reset()
            matrix.postRotate(random.nextInt(4) * 90f, source.width / 2f, source.height / 2f)
            matrix.postScale(
                if (random.nextBoolean()) -1f else 1f,
                if (random.nextBoolean()) -1f else 1f,
                source.width / 2f,
                source.height / 2f
            )
            matrix.postTranslate(position.first, position.second)
            canvas.drawBitmap(source, matrix, drawPaint)
        }
        tile.recycle()
        smallTile.recycle()

        val correction = when (calculateBrightness(mosaic)) {
            in 0f..<50f -> 40f
            in 50f..<100f -> 20f
            in 100f..<200f -> -20f
            else -> -40f
        }
        val colorMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, correction,
                0f, 1f, 0f, 0f, correction,
                0f, 0f, 1f, 0f, correction,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val corrected = createBitmap(mosaic.width, mosaic.height)
        val correctedCanvas = Canvas(corrected)
        correctedCanvas.drawBitmap(mosaic, 0f, 0f, Paint().apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        })
        mosaic.recycle()
        correctedCanvas.drawColor(backgroundStart.withAlpha(111))
        val overlay = if (darkMode) 0 else 248
        correctedCanvas.drawColor(Color.argb(20, overlay, overlay, overlay))

        val blurred = blur(corrected, 40f)
        if (blurred !== corrected) corrected.recycle()
        val result = blurred.centerCrop(width, height)
        if (result !== blurred) blurred.recycle()
        return result
    }

    fun renderBlurredCover(
        artwork: Bitmap,
        backgroundStart: Int,
        backgroundEnd: Int,
        blurAmount: Int,
        width: Int,
        height: Int,
        blur: (Bitmap, Float) -> Bitmap = ::softwareBlurCopy
    ): Bitmap {
        if (width <= 0 || height <= 0 || artwork.isRecycled) return createBitmap(1, 1)
        val maxEdge = max(artwork.width, artwork.height).coerceAtLeast(1)
        val targetMaxEdge = min(max(width, height), MAX_BLUR_SOURCE_EDGE).coerceAtLeast(64)
        val scale = if (maxEdge > targetMaxEdge) targetMaxEdge.toFloat() / maxEdge.toFloat() else 1f
        val baseW = (artwork.width * scale).roundToInt().coerceAtLeast(1)
        val baseH = (artwork.height * scale).roundToInt().coerceAtLeast(1)

        val base = createBitmap(baseW, baseH)
        val canvas = Canvas(base)
        canvas.drawColor(backgroundStart)
        canvas.drawBitmap(
            artwork,
            null,
            RectF(0f, 0f, baseW.toFloat(), baseH.toFloat()),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        canvas.drawCircleGradient(
            start = backgroundStart,
            end = backgroundEnd,
            startAlpha = 64,
            endAlpha = 255,
            radiusScale = 1.0f
        )
        val blurred = blur(base, height * blurAmount.coerceIn(1, 20) / 100f)
        if (blurred !== base) base.recycle()

        val squareSize = max(blurred.width, blurred.height)
        val square = createBitmap(squareSize, squareSize)
        Canvas(square).apply {
            drawColor(backgroundStart)
            drawBitmap(
                blurred,
                (squareSize - blurred.width) / 2f,
                (squareSize - blurred.height) / 2f,
                null
            )
        }
        blurred.recycle()
        val result = square.centerCrop(width, height)
        if (result !== square) square.recycle()
        return result
    }

    fun renderRadialGradient(
        artwork: Bitmap,
        backgroundStart: Int,
        backgroundEnd: Int,
        width: Int,
        height: Int
    ): Bitmap {
        if (width <= 0 || height <= 0 || artwork.isRecycled) return createBitmap(1, 1)
        val squareSize = max(width, height)
        val result = createBitmap(squareSize, squareSize)
        val canvas = Canvas(result)
        canvas.drawSquareArtwork(
            artwork = artwork,
            squareSize = squareSize,
            fill = false,
            backgroundColor = backgroundEnd
        )
        canvas.drawCircleGradient(
            start = backgroundStart,
            end = backgroundEnd,
            startAlpha = 64,
            endAlpha = 255,
            radiusScale = 1.0f
        )
        val cropped = result.centerCrop(width, height)
        if (cropped !== result) result.recycle()
        return cropped
    }

    fun renderLinearGradient(
        artwork: Bitmap,
        backgroundStart: Int,
        width: Int,
        height: Int
    ): Bitmap {
        if (width <= 0 || height <= 0 || artwork.isRecycled) return createBitmap(1, 1)
        val result = createBitmap(width, height)
        val canvas = Canvas(result)
        canvas.drawColor(backgroundStart)
        val coverSize = min(width, height)
        val coverLeft = (width - coverSize).coerceAtLeast(0)
        val coverTop = ((height - coverSize) / 2).coerceAtLeast(0)
        val cover = artwork.centerCrop(coverSize, coverSize)
        canvas.drawBitmap(cover, coverLeft.toFloat(), coverTop.toFloat(), null)
        cover.recycle()
        val shader = LinearGradient(
            coverLeft.toFloat(), 0f, width.toFloat(), 0f,
            intArrayOf(
                backgroundStart,
                backgroundStart.withAlpha(51)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(coverLeft.toFloat(), 0f, width.toFloat(), height.toFloat(), Paint().apply {
            this.shader = shader
        })
        return result
    }

    fun renderSoftCover(
        source: Bitmap?,
        rawColors: List<Int>,
        softCoverTone: Int,
        width: Int,
        height: Int,
        densityDpi: Int = 440
    ): Bitmap {
        val tone = if (softCoverTone == RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT) {
            MediaFlowTone.LIGHT
        } else {
            MediaFlowTone.DARK
        }
        return if (source != null && !source.isRecycled) {
            MediaSoftArtworkFactory.renderStatic(
                source = source,
                tone = tone,
                width = width,
                height = height,
                densityDpi = densityDpi
            )
        } else {
            MediaSoftArtworkFactory.renderStatic(
                palette = MediaSoftPaletteExtractor.fromColors(rawColors),
                tone = tone,
                width = width,
                height = height,
                densityDpi = densityDpi
            )
        }
    }

    fun calculateBrightness(bitmap: Bitmap): Float {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return 0f
        val step = 5
        var total = 0f
        var count = 0
        for (x in 0 until bitmap.width step step) {
            for (y in 0 until bitmap.height step step) {
                val pixel = bitmap.getPixel(x, y)
                total += Color.red(pixel) * 0.299f +
                    Color.green(pixel) * 0.587f +
                    Color.blue(pixel) * 0.114f
                count++
            }
        }
        return if (count == 0) 0f else total / count
    }

    fun fingerprint(bitmap: Bitmap): Long {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return 0L
        var hash = 1125899906842597L
        hash = hash * 31 + bitmap.width
        hash = hash * 31 + bitmap.height
        val stepX = max(1, bitmap.width / 16)
        val stepY = max(1, bitmap.height / 16)
        for (x in 0 until bitmap.width step stepX) {
            for (y in 0 until bitmap.height step stepY) {
                hash = hash * 31 + bitmap.getPixel(x, y).toLong()
            }
        }
        return hash
    }

    fun Bitmap.centerCrop(targetWidth: Int, targetHeight: Int): Bitmap {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        if (isRecycled || width <= 0 || height <= 0) return createBitmap(safeW, safeH)
        val scale = max(safeW / width.toFloat(), safeH / height.toFloat())
        val dx = (safeW - width * scale) * 0.5f
        val dy = (safeH - height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val out = createBitmap(safeW, safeH)
        Canvas(out).drawBitmap(
            this,
            matrix,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return out
    }

    fun softwareBlurCopy(source: Bitmap, radius: Float): Bitmap {
        val copy = source.copy(Bitmap.Config.ARGB_8888, true)
        val r = radius.toInt().coerceIn(1, 36)
        MediaSoftArtworkFactory.blurBitmap(copy, radius = r)
        return copy
    }

    private fun Bitmap.scaleOwned(targetWidth: Int, targetHeight: Int): Bitmap {
        val scaled = scale(targetWidth, targetHeight)
        return if (scaled === this) copy(Bitmap.Config.ARGB_8888, true) else scaled
    }

    private fun Canvas.drawSquareArtwork(
        artwork: Bitmap,
        squareSize: Int,
        fill: Boolean,
        backgroundColor: Int
    ) {
        drawColor(backgroundColor)
        val scale = if (fill) {
            max(squareSize / artwork.width.toFloat(), squareSize / artwork.height.toFloat())
        } else {
            min(squareSize / artwork.width.toFloat(), squareSize / artwork.height.toFloat())
        }
        val scaledWidth = artwork.width * scale
        val scaledHeight = artwork.height * scale
        val left = (squareSize - scaledWidth) / 2f
        val top = (squareSize - scaledHeight) / 2f
        drawBitmap(
            artwork,
            null,
            RectF(left, top, left + scaledWidth, top + scaledHeight),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
    }

    private fun Canvas.drawCircleGradient(
        start: Int,
        end: Int,
        centerXFraction: Float = 0.5f,
        centerYFraction: Float = 0.5f,
        startAlpha: Int = 48,
        endAlpha: Int = 235,
        radiusScale: Float = 0.85f
    ) {
        val shader = RadialGradient(
            width * centerXFraction,
            height * centerYFraction,
            max(width, height) * radiusScale,
            intArrayOf(
                start.withAlpha(startAlpha),
                end.withAlpha(endAlpha)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }

    private fun Int.withAlpha(alpha: Int): Int =
        (this and 0x00ffffff) or (alpha.coerceIn(0, 255) shl 24)
}
