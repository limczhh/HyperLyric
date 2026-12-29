/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package com.lidesheng.hyperlyric.lyric.view.line

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import android.text.TextPaint
import androidx.core.graphics.withSave
import com.lidesheng.hyperlyric.lyric.view.METADATA_PLACEHOLDER_WORD_MOTION
import com.lidesheng.hyperlyric.lyric.view.WordHighlight
import com.lidesheng.hyperlyric.lyric.view.line.model.LyricModel
import com.lidesheng.hyperlyric.lyric.view.line.model.WordModel
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal class TextDrawer {
    private val revealDrawer = WordRevealDrawer()
    private var bgColors = intArrayOf(Color.GRAY)
    private var hlColors = intArrayOf(Color.WHITE)
    private var normColors = intArrayOf()

    /** 按 [unsungOpacity] 烘好 alpha 的背景色；只在颜色或不透明度变化时重建，绘制期直接复用。 */
    private var effectiveBgColors = UnsungOpacity.tint(bgColors, WordHighlight.DEFAULT_UNSUNG_OPACITY)

    /** 按 [sungOpacity] 烘好 alpha 的高亮色；只在颜色或不透明度变化时重建，绘制期直接复用。 */
    private var effectiveHlColors = UnsungOpacity.tint(hlColors, WordHighlight.DEFAULT_SUNG_OPACITY)

    private val cjkMotionSpec = MotionSpec(
        animateByChar = true,
        distributeCharsEvenly = false,
        liftFactor = DEFAULT_CJK_LIFT_FACTOR,
        waveFactor = DEFAULT_CJK_WAVE_FACTOR
    )
    private val latinMotionSpec = MotionSpec(
        animateByChar = false,
        distributeCharsEvenly = false,
        liftFactor = DEFAULT_LATIN_LIFT_FACTOR,
        waveFactor = DEFAULT_LATIN_WAVE_FACTOR
    )

    var cjkLiftFactor: Float
        get() = cjkMotionSpec.liftFactor
        set(value) {
            cjkMotionSpec.liftFactor = value
        }
    var cjkWaveFactor: Float
        get() = cjkMotionSpec.waveFactor
        set(value) {
            cjkMotionSpec.waveFactor = value
        }
    var latinByCharacter: Boolean
        get() = latinMotionSpec.animateByChar
        set(value) {
            latinMotionSpec.animateByChar = value
            latinMotionSpec.distributeCharsEvenly = value
        }
    var latinLiftFactor: Float
        get() = latinMotionSpec.liftFactor
        set(value) {
            latinMotionSpec.liftFactor = value
        }
    var latinWaveFactor: Float
        get() = latinMotionSpec.waveFactor
        set(value) {
            latinMotionSpec.waveFactor = value
        }

    val isRainbowBg get() = bgColors.size > 1
    val isRainbowHl get() = hlColors.size > 1

    /**
     * 未演唱（背景色）部分的绝对不透明度：0.00 完全透明，1.00 与已演唱颜色一致。
     *
     * 变化时重建烘好 alpha 的背景色并清空 shader 缓存，绘制期不再做任何换算。
     */
    var unsungOpacity: Float = WordHighlight.DEFAULT_UNSUNG_OPACITY
        set(value) {
            val normalized = if (value.isFinite()) {
                value.coerceIn(0f, 1f)
            } else {
                WordHighlight.DEFAULT_UNSUNG_OPACITY
            }
            if (field == normalized) return
            field = normalized
            rebuildBackgroundColors()
            clearShaderCache()
        }

    /**
     * 已演唱（高亮色）部分的绝对不透明度：0.00 完全透明，1.00 为完全不透明（保持高亮色原样）。
     *
     * 变化时重建烘好 alpha 的高亮色并清空 shader 缓存，绘制期不再做任何换算。
     */
    var sungOpacity: Float = WordHighlight.DEFAULT_SUNG_OPACITY
        set(value) {
            val normalized = if (value.isFinite()) {
                value.coerceIn(0f, 1f)
            } else {
                WordHighlight.DEFAULT_SUNG_OPACITY
            }
            if (field == normalized) return
            field = normalized
            rebuildHighlightColors()
            clearShaderCache()
        }

    private val fontMetrics = Paint.FontMetrics()
    private var baselineOffset = 0f

    private val bgRainbowCache = RainbowShaderCache()
    private val hlRainbowCache = RainbowShaderCache()
    private val normRainbowCache = RainbowShaderCache()
    private var cachedAlphaMaskShader: LinearGradient? = null
    private var lastAlphaMaskFeatherWidth = -1f
    private var lastHighlightWidth = -1f
    private val alphaMaskMatrix = Matrix()
    private var cachedFeatherShader: ComposeShader? = null
    private var featherBaseShader: Shader? = null
    private var featherMaskShader: Shader? = null
    private var cachedSolidFeatherShader: LinearGradient? = null
    private var lastSolidFeatherWidth = -1f
    private var lastSolidFeatherColor = 0
    private var lastSolidFeatherHighlightWidth = -1f
    private val solidFeatherMatrix = Matrix()
    private var cachedSinglePassShader: LinearGradient? = null
    private var lastSinglePassFeatherWidth = -1f
    private var lastSinglePassBgColor = 0
    private var lastSinglePassHlColor = 0
    private var lastSinglePassHighlightWidth = -1f
    private val singlePassMatrix = Matrix()

    fun setColors(background: IntArray, highlight: IntArray) {
        if (background.isNotEmpty()) bgColors = background.copyOf()
        if (highlight.isNotEmpty()) hlColors = highlight.copyOf()
        rebuildBackgroundColors()
        rebuildHighlightColors()
        clearShaderCache()
    }

    fun setNormColors(colors: IntArray) {
        normColors = if (colors.isNotEmpty()) colors.copyOf() else intArrayOf()
        normRainbowCache.clear()
    }

    /** 把 [unsungOpacity] 烘进背景色；只在配置变化时调用，结果供每帧绘制直接复用。 */
    private fun rebuildBackgroundColors() {
        effectiveBgColors = UnsungOpacity.tint(bgColors, unsungOpacity)
    }

    /** 把 [sungOpacity] 烘进高亮色；只在配置变化时调用，结果供每帧绘制直接复用。 */
    private fun rebuildHighlightColors() {
        effectiveHlColors = UnsungOpacity.tint(hlColors, sungOpacity)
    }

    fun updateMetrics(paint: TextPaint) {
        paint.getFontMetrics(fontMetrics)
        baselineOffset = -(fontMetrics.descent + fontMetrics.ascent) / 2f
    }

    fun clearShaderCache() {
        bgRainbowCache.clear()
        hlRainbowCache.clear()
        normRainbowCache.clear()
        cachedAlphaMaskShader = null
        lastAlphaMaskFeatherWidth = -1f
        lastHighlightWidth = -1f
        cachedFeatherShader = null
        featherBaseShader = null
        featherMaskShader = null
        cachedSolidFeatherShader = null
        lastSolidFeatherWidth = -1f
        lastSolidFeatherColor = 0
        lastSolidFeatherHighlightWidth = -1f
        cachedSinglePassShader = null
        lastSinglePassFeatherWidth = -1f
        lastSinglePassBgColor = 0
        lastSinglePassHlColor = 0
        lastSinglePassHighlightWidth = -1f
    }

    fun motionBottomPadding(model: LyricModel, textSize: Float): Float {
        if (model.words.isEmpty() &&
            model.metadata?.getBoolean(METADATA_PLACEHOLDER_WORD_MOTION) != true
        ) return 0f
        val cjkOffset = cjkMotionSpec.effectiveOffset(textSize)
        val latinOffset = latinMotionSpec.effectiveOffset(textSize)
        return max(cjkOffset, latinOffset)
    }

    fun draw(
        canvas: Canvas,
        model: LyricModel,
        viewWidth: Int,
        viewHeight: Int,
        scrollX: Float,
        isOverflow: Boolean,
        highlightWidth: Float,
        positionMs: Double,
        revealWords: Boolean,
        revealAnimation: WordRevealAnimation,
        revealDurationMs: Int,
        useGradient: Boolean,
        scrollOnly: Boolean,
        charMotionEnabled: Boolean,
        centerIfPossible: Boolean,
        rightIfPossible: Boolean,
        bgPaint: TextPaint,
        hlPaint: TextPaint,
        normPaint: TextPaint,
        gradientStartX: Float,
        gradientEndX: Float,
        visibleWindowLeftOffset: Float = 0f
    ) {
        val motionPadding = if (revealWords && !scrollOnly) {
            0f
        } else if (charMotionEnabled && !scrollOnly) {
            motionBottomPadding(model, bgPaint.textSize)
        } else {
            0f
        }
        val y = viewHeight / 2f + baselineOffset
        val motionClipBottom = viewHeight.toFloat() + motionPadding
        canvas.withSave {
            val xOffset = when {
                isOverflow -> scrollX
                model.isAlignedRight || rightIfPossible -> viewWidth - model.width
                centerIfPossible -> (viewWidth - model.width) / 2f
                else -> 0f
            }
            translate(xOffset, 0f)
            val visibleStart = (visibleWindowLeftOffset - xOffset).coerceAtLeast(0f)
            val visibleEnd = (viewWidth - xOffset).coerceAtMost(model.width)
            if (visibleEnd <= visibleStart) return@withSave

            if (scrollOnly) {
                if (normColors.size > 1) {
                    val prevShader = normPaint.shader
                    val prevAlpha = normPaint.alpha
                    normPaint.shader = getOrCreateRainbowShader(
                        gradientStartX,
                        gradientEndX,
                        normColors,
                        normRainbowCache
                    )
                    normPaint.alpha = 255
                    canvas.drawText(model.wordText, 0f, y, normPaint)
                    normPaint.shader = prevShader
                    normPaint.alpha = prevAlpha
                } else {
                    canvas.drawText(model.wordText, 0f, y, normPaint)
                }
                return@withSave
            }

            if (revealWords) {
                // 高亮绘制会把不透明度写进画笔颜色/alpha，而逐字浮现复用同一支画笔；
                // 进入浮现分支前复位到原始高亮色，避免上一帧的透明画笔状态泄漏到浮现动画。
                hlPaint.color = hlColors[0]
                hlPaint.shader = if (isRainbowHl) {
                    getOrCreateRainbowShader(gradientStartX, gradientEndX, hlColors, hlRainbowCache)
                } else {
                    null
                }
                revealDrawer.draw(
                    canvas, model, positionMs, revealAnimation, revealDurationMs,
                    visibleStart, visibleEnd, viewHeight.toFloat(), y,
                    fontMetrics.descent - fontMetrics.ascent, hlPaint
                )
                return@withSave
            }

            if (!isRainbowBg && !isRainbowHl && highlightWidth > 0f) {
                if (highlightWidth >= model.width) {
                    hlPaint.shader = null
                    hlPaint.color = blendSrcOver(effectiveHlColors[0], effectiveBgColors[0])
                    canvas.drawText(model.wordText, 0f, y, hlPaint)
                    return@withSave
                }
                if (useGradient) {
                    val featherWidth = hlPaint.textSize * HIGHLIGHT_FEATHER_WIDTH_FACTOR
                    if (featherWidth > 0f) {
                        hlPaint.shader = getOrCreateSinglePassFeatherShader(
                            highlightWidth = highlightWidth,
                            featherWidth = featherWidth,
                            bgColor = effectiveBgColors[0],
                            hlColor = effectiveHlColors[0]
                        )
                        hlPaint.alpha = 255
                        if (charMotionEnabled) {
                            drawAnimatedUnits(
                                canvas,
                                model,
                                highlightWidth,
                                visibleStart,
                                visibleEnd,
                                motionClipBottom,
                                y,
                                hlPaint
                            )
                        } else {
                            canvas.drawText(model.wordText, 0f, y, hlPaint)
                        }
                        return@withSave
                    }
                }
            }

            // 未演唱部分按 unsungOpacity 的绝对值绘制：不透明度已烘进 effectiveBgColors。
            // 单色由画笔颜色承载 alpha；彩虹渐变由 shader 颜色承载 alpha，此时画笔 alpha 必须保持
            // 255，否则绘制时画笔 alpha 会与 shader 输出 alpha 再相乘一次（0.5 会变成 0.25）。
            if (isRainbowBg) {
                bgPaint.shader = getOrCreateRainbowShader(
                    gradientStartX,
                    gradientEndX,
                    effectiveBgColors,
                    bgRainbowCache
                )
                bgPaint.alpha = 255
            } else {
                bgPaint.shader = null
                bgPaint.color = effectiveBgColors[0]
            }

            if (charMotionEnabled) {
                val bgClipStart = if (useGradient) 0f else highlightWidth
                drawAnimatedUnits(
                    canvas,
                    model,
                    highlightWidth,
                    max(bgClipStart, visibleStart),
                    visibleEnd,
                    motionClipBottom,
                    y,
                    bgPaint
                )
            } else if (!useGradient) {
                canvas.withSave {
                    canvas.clipRect(highlightWidth, 0f, Float.MAX_VALUE, viewHeight.toFloat())
                    canvas.drawText(model.wordText, 0f, y, bgPaint)
                }
            } else {
                canvas.drawText(model.wordText, 0f, y, bgPaint)
            }

            if (highlightWidth > 0f) {
                val atEnd = highlightWidth >= model.width
                val featherWidth = if (useGradient && !atEnd) {
                    hlPaint.textSize * HIGHLIGHT_FEATHER_WIDTH_FACTOR
                } else {
                    0f
                }
                val hasFeather = featherWidth > 0f
                val highlightClipEnd = if (hasFeather) {
                    min(model.width, highlightWidth + featherWidth)
                } else {
                    min(model.width, highlightWidth)
                }
                canvas.withSave {
                    val clipBottom = if (charMotionEnabled) {
                        motionClipBottom
                    } else {
                        viewHeight.toFloat()
                    }
                    canvas.clipRect(0f, 0f, highlightClipEnd, clipBottom)

                    // 已演唱部分按 sungOpacity 的绝对值绘制：不透明度已烘进 effectiveHlColors。
                    // 与未演唱侧同一规则——用 shader 时 alpha 由 shader 颜色承载、画笔 alpha
                    // 保持 255；纯色时 alpha 写进画笔颜色，避免绘制时再相乘一次。
                    if (hasFeather) {
                        if (isRainbowHl) {
                            val baseShader = getOrCreateRainbowShader(
                                gradientStartX,
                                gradientEndX,
                                effectiveHlColors,
                                hlRainbowCache
                            )
                            val maskShader = getOrCreateAlphaMaskShader(
                                highlightWidth,
                                featherWidth
                            )
                            hlPaint.shader = getOrCreateFeatherShader(baseShader, maskShader)
                        } else {
                            hlPaint.shader = getOrCreateSolidFeatherShader(
                                highlightWidth = highlightWidth,
                                featherWidth = featherWidth,
                                color = effectiveHlColors[0]
                            )
                        }
                        hlPaint.alpha = 255
                    } else if (isRainbowHl) {
                        hlPaint.shader =
                            getOrCreateRainbowShader(
                                gradientStartX,
                                gradientEndX,
                                effectiveHlColors,
                                hlRainbowCache
                            )
                        hlPaint.alpha = 255
                    } else {
                        hlPaint.shader = null
                        hlPaint.color = effectiveHlColors[0]
                    }
                    if (charMotionEnabled) {
                        drawAnimatedUnits(
                            canvas,
                            model,
                            highlightWidth,
                            visibleStart,
                            min(highlightClipEnd, visibleEnd),
                            motionClipBottom,
                            y,
                            hlPaint
                        )
                    } else {
                        canvas.drawText(model.wordText, 0f, y, hlPaint)
                    }
                }
            }
        }
    }

    /**
     * Draws a two-line wrapped lyric by reusing [draw] directly for both rows:
     * - Row 0 uses this [TextDrawer], primary paints and [wrapped].firstModel.
     * - Row 1 uses [secondaryDrawer], secondary paints and [wrapped].secondModel so typography,
     *   color, highlight and opacity match the secondary lyric row.
     * - Both rows share one continuous gradient band (`[0, firstW + secondW]` and
     *   `[-firstW, secondW]`), matching the SpaceGate split-gradient convention.
     */
    fun drawWrappedTwoLine(
        canvas: Canvas,
        model: LyricModel,
        wrapped: WrappedLineLayout,
        viewWidth: Int,
        viewHeight: Int,
        secondScrollX: Float,
        highlightWidth: Float,
        positionMs: Double,
        revealWords: Boolean,
        revealAnimation: WordRevealAnimation,
        revealDurationMs: Int,
        useGradient: Boolean,
        scrollOnly: Boolean,
        charMotionEnabled: Boolean,
        centerIfPossible: Boolean,
        rightIfPossible: Boolean,
        bgPaint: TextPaint,
        hlPaint: TextPaint,
        normPaint: TextPaint,
        gradientStartX: Float,
        gradientEndX: Float,
        secondaryDrawer: TextDrawer = this,
        secondaryBgPaint: TextPaint = bgPaint,
        secondaryHlPaint: TextPaint = hlPaint,
        secondaryNormPaint: TextPaint = normPaint,
    ) {
        val firstModel = wrapped.firstModel ?: return
        val secondModel = wrapped.secondModel ?: return
        val motionPadding = if (revealWords && !scrollOnly) {
            0f
        } else if (charMotionEnabled && !scrollOnly) {
            max(
                motionBottomPadding(firstModel, bgPaint.textSize),
                secondaryDrawer.motionBottomPadding(secondModel, secondaryBgPaint.textSize)
            )
        } else {
            0f
        }
        val firstLineHeight = (fontMetrics.descent - fontMetrics.ascent).coerceAtLeast(1f)
        val secondLineHeight = (
            secondaryDrawer.fontMetrics.descent - secondaryDrawer.fontMetrics.ascent
        ).coerceAtLeast(1f)
        val totalHeight = firstLineHeight + secondLineHeight
        val contentTop = (viewHeight - motionPadding - totalHeight) / 2f

        val firstGradWidth = firstModel.width.coerceAtLeast(0f)
        val secondGradWidth = secondModel.width.coerceAtLeast(0f)
        val totalGradWidth = firstGradWidth + secondGradWidth

        val firstSpan = wrapped.first.linearEnd - wrapped.first.linearStart
        val firstHighlightWidth = when {
            highlightWidth <= wrapped.first.linearStart -> 0f
            highlightWidth >= wrapped.first.linearEnd -> firstModel.width
            firstSpan <= 0f -> 0f
            else -> ((highlightWidth - wrapped.first.linearStart) / firstSpan) * firstModel.width
        }
        val firstRowHeight = firstLineHeight.toInt().coerceAtLeast(1)
        canvas.withSave {
            translate(0f, contentTop)
            clipRect(0f, 0f, viewWidth.toFloat(), firstRowHeight.toFloat())
            draw(
                canvas = this,
                model = firstModel,
                viewWidth = viewWidth,
                viewHeight = firstRowHeight,
                scrollX = 0f,
                isOverflow = false,
                highlightWidth = firstHighlightWidth,
                positionMs = positionMs,
                revealWords = revealWords,
                revealAnimation = revealAnimation,
                revealDurationMs = revealDurationMs,
                useGradient = useGradient,
                scrollOnly = scrollOnly,
                charMotionEnabled = charMotionEnabled,
                centerIfPossible = centerIfPossible,
                rightIfPossible = rightIfPossible,
                bgPaint = bgPaint,
                hlPaint = hlPaint,
                normPaint = normPaint,
                gradientStartX = 0f,
                gradientEndX = totalGradWidth,
            )
        }

        val secondSpan = wrapped.second.linearEnd - wrapped.second.linearStart
        val secondHighlightWidth = when {
            highlightWidth <= wrapped.second.linearStart -> 0f
            highlightWidth >= wrapped.second.linearEnd -> secondModel.width
            secondSpan <= 0f -> 0f
            else -> ((highlightWidth - wrapped.second.linearStart) / secondSpan) * secondModel.width
        }
        val secondRowHeight = (secondLineHeight + motionPadding).toInt().coerceAtLeast(1)
        canvas.withSave {
            translate(0f, contentTop + firstLineHeight)
            clipRect(0f, 0f, viewWidth.toFloat(), secondRowHeight.toFloat())
            secondaryDrawer.draw(
                canvas = this,
                model = secondModel,
                viewWidth = viewWidth,
                viewHeight = secondRowHeight,
                scrollX = secondScrollX,
                isOverflow = wrapped.isSecondLineOverflowIn(viewWidth.toFloat()),
                highlightWidth = secondHighlightWidth,
                positionMs = positionMs,
                revealWords = revealWords,
                revealAnimation = revealAnimation,
                revealDurationMs = revealDurationMs,
                useGradient = useGradient,
                scrollOnly = scrollOnly,
                charMotionEnabled = charMotionEnabled,
                centerIfPossible = centerIfPossible,
                rightIfPossible = rightIfPossible,
                bgPaint = secondaryBgPaint,
                hlPaint = secondaryHlPaint,
                normPaint = secondaryNormPaint,
                gradientStartX = -firstGradWidth,
                gradientEndX = secondGradWidth,
            )
        }
    }

    private var animBatchStart = -1
    private var animBatchEnd = -1
    private var animBatchDrawX = 0f
    private var animBatchLiftY = 0f

    private fun flushAnimatedBatch(canvas: Canvas, fullText: String, baselineY: Float, paint: TextPaint) {
        if (animBatchStart >= 0 && animBatchEnd > animBatchStart) {
            canvas.drawText(
                fullText,
                animBatchStart,
                animBatchEnd,
                animBatchDrawX,
                baselineY + animBatchLiftY,
                paint
            )
        }
        animBatchStart = -1
        animBatchEnd = -1
    }

    private fun emitAnimatedUnit(
        canvas: Canvas,
        fullText: String,
        baselineY: Float,
        paint: TextPaint,
        globalStart: Int,
        globalEnd: Int,
        drawX: Float,
        liftY: Float
    ) {
        if (animBatchStart >= 0 && globalStart == animBatchEnd && abs(liftY - animBatchLiftY) < 0.01f) {
            animBatchEnd = globalEnd
        } else {
            flushAnimatedBatch(canvas, fullText, baselineY, paint)
            animBatchStart = globalStart
            animBatchEnd = globalEnd
            animBatchDrawX = drawX
            animBatchLiftY = liftY
        }
    }

    private fun drawAnimatedUnits(
        canvas: Canvas,
        model: LyricModel,
        highlightWidth: Float,
        clipStart: Float,
        clipEnd: Float,
        clipBottom: Float,
        baselineY: Float,
        paint: TextPaint
    ) {
        if (clipEnd <= clipStart) return
        val fullText = model.wordText
        if (fullText.isEmpty()) return

        animBatchStart = -1
        animBatchEnd = -1

        canvas.withSave {
            clipRect(clipStart, 0f, clipEnd, clipBottom)

            var wordCharOffset = 0
            for (word in model.words) {
                val wordLen = word.text.length
                val currentWordOffset = wordCharOffset
                wordCharOffset += wordLen
                if (wordLen == 0) continue

                if (word.animatedInkEnd <= clipStart || word.animatedInkStart >= clipEnd) {
                    flushAnimatedBatch(canvas, fullText, baselineY, paint)
                    continue
                }

                val motionSpec = word.motionSpec()
                if (!motionSpec.animateByChar) {
                    val inkStart = word.startPosition + word.inkStartOffset
                    val inkEnd = word.startPosition + word.inkEndOffset
                    if (inkEnd <= clipStart || inkStart >= clipEnd) {
                        flushAnimatedBatch(canvas, fullText, baselineY, paint)
                        continue
                    }
                    val liftY = computeUnitLift(
                        highlightWidth,
                        word.startPosition,
                        word.endPosition,
                        paint.textSize,
                        motionSpec
                    )
                    emitAnimatedUnit(
                        canvas,
                        fullText,
                        baselineY,
                        paint,
                        currentWordOffset,
                        currentWordOffset + wordLen,
                        word.startPosition,
                        liftY
                    )
                    continue
                }

                val evenMotionWidth = if (motionSpec.distributeCharsEvenly) {
                    word.textWidth / word.chars.size.coerceAtLeast(1)
                } else {
                    0f
                }
                for (i in word.chars.indices) {
                    val charStart = word.charStartPositions[i]
                    val inkStart = charStart + word.charInkStartOffsets[i]
                    val inkEnd = charStart + word.charInkEndOffsets[i]
                    if (inkEnd <= clipStart || inkStart >= clipEnd) {
                        flushAnimatedBatch(canvas, fullText, baselineY, paint)
                        continue
                    }
                    val charEnd = word.charEndPositions[i]
                    val motionStart = if (motionSpec.distributeCharsEvenly) {
                        word.startPosition + evenMotionWidth * i
                    } else {
                        charStart
                    }
                    val motionEnd = if (motionSpec.distributeCharsEvenly) {
                        motionStart + evenMotionWidth
                    } else {
                        charEnd
                    }
                    val liftY = computeUnitLift(
                        highlightWidth,
                        motionStart,
                        motionEnd,
                        paint.textSize,
                        motionSpec
                    )
                    emitAnimatedUnit(
                        canvas,
                        fullText,
                        baselineY,
                        paint,
                        currentWordOffset + i,
                        currentWordOffset + i + 1,
                        charStart,
                        liftY
                    )
                }
            }
            flushAnimatedBatch(canvas, fullText, baselineY, paint)
        }
    }

    private fun computeUnitLift(
        highlightWidth: Float,
        unitStart: Float,
        unitEnd: Float,
        textSize: Float,
        motionSpec: MotionSpec
    ): Float {
        if (motionSpec.liftFactor <= 0f || textSize <= 0f) return 0f
        val maxOffset = textSize * motionSpec.liftFactor
        if (highlightWidth <= 0f) return maxOffset

        val waveLength = textSize * motionSpec.waveFactor.coerceAtLeast(0f)
        val transitionStart = max(0f, unitStart - waveLength)
        val transitionLength = unitEnd - transitionStart
        if (transitionLength <= 0f) return 0f

        val phase = ((highlightWidth - transitionStart) / transitionLength)
            .coerceIn(0f, 1f)
        val easedPhase = LIFT_EASING.solve(phase)
        return maxOffset * (1f - easedPhase)
    }

    private fun WordModel.motionSpec(): MotionSpec =
        if (containsCjk) cjkMotionSpec else latinMotionSpec

    private class MotionSpec(
        var animateByChar: Boolean,
        var distributeCharsEvenly: Boolean,
        var liftFactor: Float,
        var waveFactor: Float
    ) {
        fun effectiveOffset(textSize: Float): Float =
            if (liftFactor > 0f) textSize * liftFactor else 0f
    }

    private fun getOrCreateRainbowShader(
        startX: Float,
        endX: Float,
        colors: IntArray,
        cache: RainbowShaderCache
    ): Shader {
        if (cache.shader == null || cache.startX != startX || cache.endX != endX) {
            cache.shader = LyricGradientShader.create(startX, endX, colors)
            cache.startX = startX
            cache.endX = endX
        }
        return cache.shader!!
    }

    private fun getOrCreateSolidFeatherShader(
        highlightWidth: Float,
        featherWidth: Float,
        color: Int
    ): Shader {
        val rebuild = cachedSolidFeatherShader == null ||
            lastSolidFeatherWidth != featherWidth ||
            lastSolidFeatherColor != color
        if (rebuild) {
            val baseAlpha = Color.alpha(color)
            val rgb = color and 0x00FFFFFF
            val colors = IntArray(HIGHLIGHT_FEATHER_ALPHAS.size) { index ->
                val a = (baseAlpha * HIGHLIGHT_FEATHER_ALPHAS[index] + 127) / 255
                (a shl 24) or rgb
            }
            cachedSolidFeatherShader = LinearGradient(
                0f,
                0f,
                featherWidth,
                0f,
                colors,
                HIGHLIGHT_FEATHER_STOPS,
                Shader.TileMode.CLAMP
            )
            lastSolidFeatherWidth = featherWidth
            lastSolidFeatherColor = color
        }
        if (rebuild || abs(lastSolidFeatherHighlightWidth - highlightWidth) >= 0.5f) {
            solidFeatherMatrix.setTranslate(highlightWidth, 0f)
            cachedSolidFeatherShader!!.setLocalMatrix(solidFeatherMatrix)
            lastSolidFeatherHighlightWidth = highlightWidth
        }
        return cachedSolidFeatherShader!!
    }

    private fun getOrCreateSinglePassFeatherShader(
        highlightWidth: Float,
        featherWidth: Float,
        bgColor: Int,
        hlColor: Int
    ): Shader {
        val rebuild = cachedSinglePassShader == null ||
            lastSinglePassFeatherWidth != featherWidth ||
            lastSinglePassBgColor != bgColor ||
            lastSinglePassHlColor != hlColor
        if (rebuild) {
            val hlBaseAlpha = Color.alpha(hlColor)
            val hlRgb = hlColor and 0x00FFFFFF
            val colors = IntArray(HIGHLIGHT_FEATHER_ALPHAS.size) { index ->
                val srcAlpha = (hlBaseAlpha * HIGHLIGHT_FEATHER_ALPHAS[index] + 127) / 255
                blendSrcOver((srcAlpha shl 24) or hlRgb, bgColor)
            }
            cachedSinglePassShader = LinearGradient(
                0f,
                0f,
                featherWidth,
                0f,
                colors,
                HIGHLIGHT_FEATHER_STOPS,
                Shader.TileMode.CLAMP
            )
            lastSinglePassFeatherWidth = featherWidth
            lastSinglePassBgColor = bgColor
            lastSinglePassHlColor = hlColor
        }
        if (rebuild || abs(lastSinglePassHighlightWidth - highlightWidth) >= 0.5f) {
            singlePassMatrix.setTranslate(highlightWidth, 0f)
            cachedSinglePassShader!!.setLocalMatrix(singlePassMatrix)
            lastSinglePassHighlightWidth = highlightWidth
        }
        return cachedSinglePassShader!!
    }

    private fun blendSrcOver(src: Int, dst: Int): Int {
        val sa = Color.alpha(src)
        if (sa == 0) return dst
        if (sa == 255) return src
        val da = Color.alpha(dst)
        if (da == 0) return src
        val invSa = 255 - sa
        val outA = sa + (da * invSa + 127) / 255
        if (outA <= 0) return Color.TRANSPARENT
        val sr = Color.red(src)
        val sg = Color.green(src)
        val sb = Color.blue(src)
        val dr = Color.red(dst)
        val dg = Color.green(dst)
        val db = Color.blue(dst)
        val outR = ((sr * sa * 255 + dr * da * invSa) / (outA * 255)).coerceIn(0, 255)
        val outG = ((sg * sa * 255 + dg * da * invSa) / (outA * 255)).coerceIn(0, 255)
        val outB = ((sb * sa * 255 + db * da * invSa) / (outA * 255)).coerceIn(0, 255)
        return Color.argb(outA, outR, outG, outB)
    }

    private fun getOrCreateAlphaMaskShader(
        highlightWidth: Float,
        featherWidth: Float
    ): Shader {
        val rebuild = cachedAlphaMaskShader == null || lastAlphaMaskFeatherWidth != featherWidth
        if (rebuild) {
            cachedAlphaMaskShader = LinearGradient(
                0f,
                0f,
                featherWidth,
                0f,
                HIGHLIGHT_FEATHER_COLORS,
                HIGHLIGHT_FEATHER_STOPS,
                Shader.TileMode.CLAMP
            )
            lastAlphaMaskFeatherWidth = featherWidth
        }
        if (rebuild || abs(lastHighlightWidth - highlightWidth) >= 0.5f) {
            alphaMaskMatrix.setTranslate(highlightWidth, 0f)
            cachedAlphaMaskShader!!.setLocalMatrix(alphaMaskMatrix)
            lastHighlightWidth = highlightWidth
        }
        return cachedAlphaMaskShader!!
    }

    private fun getOrCreateFeatherShader(base: Shader, mask: Shader): Shader {
        if (cachedFeatherShader == null || featherBaseShader !== base || featherMaskShader !== mask) {
            cachedFeatherShader = ComposeShader(base, mask, PorterDuff.Mode.DST_IN)
            featherBaseShader = base
            featherMaskShader = mask
        }
        return cachedFeatherShader!!
    }

    private class RainbowShaderCache {
        var shader: LinearGradient? = null
        var startX = Float.NaN
        var endX = Float.NaN

        fun clear() {
            shader = null
            startX = Float.NaN
            endX = Float.NaN
        }
    }

    private companion object {
        const val HIGHLIGHT_FEATHER_WIDTH_FACTOR = 0.45f
        val HIGHLIGHT_FEATHER_ALPHAS = intArrayOf(255, 244, 184, 92, 24, 0)
        val HIGHLIGHT_FEATHER_COLORS = intArrayOf(
            Color.BLACK,
            Color.argb(244, 0, 0, 0),
            Color.argb(184, 0, 0, 0),
            Color.argb(92, 0, 0, 0),
            Color.argb(24, 0, 0, 0),
            Color.TRANSPARENT
        )
        val HIGHLIGHT_FEATHER_STOPS = floatArrayOf(
            0f,
            0.18f,
            0.42f,
            0.66f,
            0.84f,
            1f
        )

        val LIFT_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        const val DEFAULT_CJK_LIFT_FACTOR = 0.12f
        const val DEFAULT_CJK_WAVE_FACTOR = 1.35f
        const val DEFAULT_LATIN_LIFT_FACTOR = 0.12f
        const val DEFAULT_LATIN_WAVE_FACTOR = 1.25f
    }
}

