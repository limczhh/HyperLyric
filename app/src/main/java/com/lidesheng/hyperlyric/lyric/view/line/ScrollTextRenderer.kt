/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package com.lidesheng.hyperlyric.lyric.view.line

import android.content.res.Resources
import android.graphics.Canvas
import android.text.TextPaint
import android.view.animation.LinearInterpolator
import androidx.core.graphics.withTranslation
import com.lidesheng.hyperlyric.lyric.view.dp
import com.lidesheng.hyperlyric.lyric.view.line.model.LyricModel
import kotlin.math.ceil

internal class ScrollTextRenderer : LineRenderer {

    companion object {
        private const val DEFAULT_SPEED_DP = 40f
    }

    private val interpolator = LinearInterpolator()

    var ghostSpacing: Float = 40f.dp
    var scrollSpeed: Float = pxPerMs(DEFAULT_SPEED_DP)
        set(value) {
            field = pxPerMs(value)
        }
    var initialDelayMs: Int = 400
    var loopDelayMs: Int = 800
    var repeatCount: Int = -1
    var stopAtEnd: Boolean = false
    var peerLineWidth: Float = 0f
    var wrappedLayout: WrappedLineLayout? = null
    var secondaryPaint: TextPaint? = null
    private var primaryWrapColors: IntArray = intArrayOf()
    private var secondaryWrapColors: IntArray = intArrayOf()
    private val firstWrapShaderCache = WrappedRainbowShaderCache()
    private val secondWrapShaderCache = WrappedRainbowShaderCache()

    fun setWrappedColors(primary: IntArray, secondary: IntArray) {
        primaryWrapColors = if (primary.isNotEmpty()) primary.copyOf() else intArrayOf()
        secondaryWrapColors = if (secondary.isNotEmpty()) secondary.copyOf() else intArrayOf()
        firstWrapShaderCache.clear()
        secondWrapShaderCache.clear()
    }

    override val isPlaying get() = isRunning || isPendingDelay
    override val isFinished get() = finished
    override val isStarted get() = true
    override var centerIfPossible = false
    override var rightIfPossible = false

    val scrollProgress get() = currentUnitOffset

    private var isRunning = false
    private var isPendingDelay = false
    private var finished = false
    private var currentRepeat = 0
    private var delayRemainingNanos = 0L
    private var currentUnitOffset = 0f
    private var _isAtTail = false
    private var cachedBaseline = 0f
    private var cachedViewHeight = -1

    override fun pendingDelayNanos(): Long =
        if (isPendingDelay && delayRemainingNanos > 0L) delayRemainingNanos else 0L

    override fun step(
        deltaNanos: Long,
        model: LyricModel,
        state: LineState,
        viewWidth: Int
    ): Boolean {
        if (finished) return false

        val wrapped = wrappedLayout
        val vw = if (wrapped != null) {
            if (viewWidth > 0) viewWidth.toFloat() else wrapped.wrapWidthPx
        } else {
            viewWidth.toFloat()
        }
        val scrollTargetWidth = wrapped?.second?.width ?: model.width
        if (scrollTargetWidth <= vw) {
            state.scrollOffset = 0f
            state.isScrollFinished = true
            markFinished(state)
            return false
        }

        var stepNanos = deltaNanos
        if (isPendingDelay) {
            delayRemainingNanos -= deltaNanos
            if (delayRemainingNanos <= 0) {
                val overflowNanos = -delayRemainingNanos
                delayRemainingNanos = 0L
                isPendingDelay = false
                isRunning = true
                // 延时到期：只消耗超出等待期的余量，避免把休眠时长算成位移，也不空转一帧
                stepNanos = overflowNanos
            } else {
                return false
            }
        }

        if (!isRunning) return false

        val unit = scrollTargetWidth + ghostSpacing
        val deltaPx = scrollSpeed * (stepNanos / 1_000_000f)
        currentUnitOffset += deltaPx

        // 无限循环 + stopAtEnd + 有对端行: 在尾部暂停，等待对端行也到达尾部
        if (stopAtEnd && repeatCount < 0 && !_isAtTail && peerLineWidth > 0) {
            val tailOffset = scrollTargetWidth - vw
            if (tailOffset > 0 && currentUnitOffset >= tailOffset) {
                currentUnitOffset = tailOffset
                state.scrollOffset = -tailOffset
                _isAtTail = true
                // 短行额外等待时间 = ceil((对端行宽度 - 本行宽度) / 速度)
                val extraDelayMs = if (peerLineWidth > scrollTargetWidth && scrollSpeed > 0) {
                    ceil((peerLineWidth - scrollTargetWidth).toDouble() / scrollSpeed).toLong()
                } else {
                    0L
                }
                scheduleDelay(extraDelayMs)
                return true
            }
        }

        val isLastRepeat = repeatCount > 0 && (currentRepeat + 1) >= repeatCount

        if (stopAtEnd && isLastRepeat) {
            val targetStopOffset = scrollTargetWidth - vw
            if (currentUnitOffset >= targetStopOffset) {
                currentUnitOffset = targetStopOffset
                state.scrollOffset = -targetStopOffset
                state.isScrollFinished = true
                markFinished(state)
                return true
            }
        }

        if (currentUnitOffset >= unit) {
            currentUnitOffset -= unit
            currentRepeat++
            _isAtTail = false  // 新循环开始，重新允许尾部检测

            if (repeatCount < 0 || currentRepeat < repeatCount) {
                scheduleDelay(loopDelayMs.toLong())
                state.scrollOffset = 0f
                state.isScrollFinished = false
            } else {
                state.scrollOffset = 0f
                state.isScrollFinished = true
                markFinished(state)
            }
            return true
        }

        val progress = (currentUnitOffset / unit).coerceIn(0f, 1f)
        val easedOffset = -interpolator.getInterpolation(progress) * unit
        state.scrollOffset = easedOffset
        state.isScrollFinished = false
        return true
    }

    override fun draw(
        canvas: Canvas,
        model: LyricModel,
        paint: TextPaint,
        state: LineState,
        viewWidth: Int,
        viewHeight: Int
    ) {
        val wrapped = wrappedLayout
        if (wrapped != null) {
            val vw = viewWidth.toFloat()
            val fm = paint.fontMetrics
            val secPaint = secondaryPaint ?: paint
            val secFm = secPaint.fontMetrics
            val firstLineHeight = (fm.descent - fm.ascent).coerceAtLeast(1f)
            val secondLineHeight = (secFm.descent - secFm.ascent).coerceAtLeast(1f)
            val contentTop = (viewHeight - (firstLineHeight + secondLineHeight)) / 2f
            val firstBaseline = contentTop - fm.ascent
            val secondBaseline = contentTop + firstLineHeight - secFm.ascent

            val firstW = wrapped.first.width.coerceAtLeast(0f)
            val second = wrapped.second
            val secondW = second.width.coerceAtLeast(0f)
            val totalGradWidth = firstW + secondW
            val firstColors = primaryWrapColors
            val secondColors = if (secondaryWrapColors.isNotEmpty()) secondaryWrapColors else primaryWrapColors

            val firstX = when {
                model.isAlignedRight || rightIfPossible -> vw - wrapped.first.width
                centerIfPossible -> (vw - wrapped.first.width) / 2f
                else -> 0f
            }
            val prevFirstShader = paint.shader
            val prevFirstAlpha = paint.alpha
            if (firstColors.size > 1) {
                paint.shader = firstWrapShaderCache.getOrCreate(0f, totalGradWidth, firstColors)
                paint.alpha = 255
            }
            canvas.withTranslation(x = firstX) {
                drawText(
                    model.text,
                    wrapped.first.charStart,
                    wrapped.first.charEnd,
                    0f,
                    firstBaseline,
                    paint
                )
            }
            if (firstColors.size > 1) {
                paint.shader = prevFirstShader
                paint.alpha = prevFirstAlpha
            }

            val secondOverflow = wrapped.isSecondLineOverflowIn(vw)
            val secondX = if (!secondOverflow) {
                when {
                    model.isAlignedRight || rightIfPossible -> vw - second.width
                    centerIfPossible -> (vw - second.width) / 2f
                    else -> 0f
                }
            } else {
                state.scrollOffset
            }
            val prevSecondShader = secPaint.shader
            val prevSecondAlpha = secPaint.alpha
            if (secondColors.size > 1) {
                secPaint.shader = secondWrapShaderCache.getOrCreate(-firstW, secondW, secondColors)
                secPaint.alpha = 255
            }
            if (secondX < vw && secondX + second.width > 0) {
                canvas.withTranslation(x = secondX) {
                    drawText(
                        model.text,
                        second.charStart,
                        second.charEnd,
                        0f,
                        secondBaseline,
                        secPaint
                    )
                }
            }
            if (secondOverflow) {
                val rightEdge = secondX + second.width
                if (rightEdge < vw) {
                    val ghostX = rightEdge + ghostSpacing
                    if (ghostX < vw) {
                        canvas.withTranslation(x = ghostX) {
                            drawText(
                                model.text,
                                second.charStart,
                                second.charEnd,
                                0f,
                                secondBaseline,
                                secPaint
                            )
                        }
                    }
                }
            }
            if (secondColors.size > 1) {
                secPaint.shader = prevSecondShader
                secPaint.alpha = prevSecondAlpha
            }
            return
        }

        val vw = viewWidth.toFloat()
        val offset = if (model.width <= vw) {
            when {
                model.isAlignedRight || rightIfPossible -> vw - model.width
                centerIfPossible -> (vw - model.width) / 2f
                else -> 0f
            }
        } else {
            state.scrollOffset
        }

        if (cachedViewHeight != viewHeight) {
            val fm = paint.fontMetrics
            cachedBaseline = (viewHeight - (fm.descent - fm.ascent)) / 2f - fm.ascent
            cachedViewHeight = viewHeight
        }

        if (offset < vw && offset + model.width > 0) {
            canvas.withTranslation(x = offset) {
                drawText(model.text, 0f, cachedBaseline, paint)
            }
        }

        if (model.width > vw) {
            val rightEdge = offset + model.width
            if (rightEdge < vw) {
                val ghostX = rightEdge + ghostSpacing
                if (ghostX < vw) {
                    canvas.withTranslation(x = ghostX) {
                        drawText(model.text, 0f, cachedBaseline, paint)
                    }
                }
            }
        }
    }

    override fun seek(
        model: LyricModel,
        state: LineState,
        posMs: Long,
        viewWidth: Int,
        viewHeight: Int
    ) {
        startFromBeginning(state)
    }

    override fun update(
        model: LyricModel,
        state: LineState,
        posMs: Long,
        viewWidth: Int,
        viewHeight: Int,
        playbackSpeed: Float
    ) {
        startFromBeginning(state)
    }

    /** Resolves this renderer from the shared island marquee clock instead of local start time. */
    fun synchronizeTo(
        activeTimeMs: Long,
        model: LyricModel,
        state: LineState,
        viewWidth: Int
    ) {
        val wrapped = wrappedLayout
        val targetWidth = wrapped?.second?.width ?: model.width
        val targetViewWidth = if (wrapped != null && viewWidth <= 0) {
            wrapped.wrapWidthPx.toInt()
        } else {
            viewWidth
        }
        val frame = MarqueeTimeline.resolve(
            elapsedMs = activeTimeMs,
            lineWidth = targetWidth,
            viewWidth = targetViewWidth,
            ghostSpacing = ghostSpacing,
            speedPxPerMs = scrollSpeed,
            initialDelayMs = initialDelayMs,
            loopDelayMs = loopDelayMs,
            repeatCount = repeatCount,
            stopAtEnd = stopAtEnd,
            peerLineWidth = peerLineWidth
        )
        isRunning = frame.isRunning
        isPendingDelay = frame.delayRemainingNanos > 0L
        finished = frame.isFinished
        currentRepeat = frame.repeat
        delayRemainingNanos = frame.delayRemainingNanos
        currentUnitOffset = frame.unitOffset
        _isAtTail = frame.isAtTail
        state.scrollOffset = -frame.unitOffset
        state.isScrollFinished = frame.isFinished
    }

    private fun startFromBeginning(state: LineState) {
        resetInternal()
        state.reset()

        if (repeatCount == 0) {
            markFinished(state)
            return
        }
        scheduleDelay(initialDelayMs.toLong())
    }

    override fun reset(state: LineState) {
        resetInternal()
        state.reset()
    }

    private fun resetInternal() {
        isRunning = false
        isPendingDelay = false
        finished = false
        currentRepeat = 0
        currentUnitOffset = 0f
        delayRemainingNanos = 0L
        _isAtTail = false
    }

    private fun scheduleDelay(delayMs: Long) {
        if (delayMs <= 0L) {
            isRunning = true
            isPendingDelay = false
        } else {
            delayRemainingNanos = delayMs * 1_000_000L
            isPendingDelay = true
            isRunning = false
        }
    }

    private fun markFinished(state: LineState) {
        isRunning = false
        isPendingDelay = false
        finished = true
        state.isScrollFinished = true
    }

    private fun pxPerMs(dpPerSec: Float): Float {
        return (dpPerSec * Resources.getSystem().displayMetrics.density) / 1000f
    }
}

