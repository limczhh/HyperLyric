/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

@file:Suppress("unused")

package com.lidesheng.hyperlyric.lyric.view.line

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import com.lidesheng.hyperlyric.lyric.view.LyricPlayListener
import com.lidesheng.hyperlyric.lyric.view.line.model.LyricModel

internal class WordSyncRenderer(private val view: LyricLineView) : LineRenderer {

    val bgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val hlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private val progressController = WordProgressController()
    private val scrollStepper = ScrollStepper()
    private val textDrawer = TextDrawer()
    private val secondaryTextDrawer = TextDrawer()
    val secondaryBgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val secondaryHlPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val secondaryNormPaint = TextPaintX()
    private var hasSecondaryStyle = false

    var isScrollOnly = false
    var wrappedLayout: WrappedLineLayout? = null
    override var centerIfPossible = false
    override var rightIfPossible = false

    var isCharMotionEnabled = true
    var isWordRevealEnabled = false
    var wordRevealAnimation = WordRevealAnimation.NONE
    var wordRevealSpeedRate = 100
    private val baseRevealDurationMs = view.resources.getInteger(android.R.integer.config_shortAnimTime)
    private val revealDurationMs: Int
        get() = (baseRevealDurationMs.toLong() * 100L / wordRevealSpeedRate)
            .coerceAtLeast(1L)
            .toInt()

    var hasSourceWordTiming: Boolean
        get() = progressController.sustainAware
        set(value) {
            progressController.sustainAware = value
        }

    var hasSimulatedWordTiming = false

    fun motionBottomPadding(model: LyricModel): Float =
        if (isWordRevealEnabled && hasRevealWordTiming && !isScrollOnly) {
            0f
        } else if (isCharMotionEnabled && !isScrollOnly) {
            textDrawer.motionBottomPadding(model, bgPaint.textSize)
        } else {
            0f
        }

    var cjkMotionLiftFactor: Float
        get() = textDrawer.cjkLiftFactor
        set(value) {
            textDrawer.cjkLiftFactor = value
            secondaryTextDrawer.cjkLiftFactor = value
        }

    var cjkMotionWaveFactor: Float
        get() = textDrawer.cjkWaveFactor
        set(value) {
            textDrawer.cjkWaveFactor = value
            secondaryTextDrawer.cjkWaveFactor = value
        }

    var latinMotionByCharacter: Boolean
        get() = textDrawer.latinByCharacter
        set(value) {
            textDrawer.latinByCharacter = value
            secondaryTextDrawer.latinByCharacter = value
        }

    var latinMotionLiftFactor: Float
        get() = textDrawer.latinLiftFactor
        set(value) {
            textDrawer.latinLiftFactor = value
            secondaryTextDrawer.latinLiftFactor = value
        }

    var latinMotionWaveFactor: Float
        get() = textDrawer.latinWaveFactor
        set(value) {
            textDrawer.latinWaveFactor = value
            secondaryTextDrawer.latinWaveFactor = value
        }

    var isGradientEnabled = true
        set(value) {
            if (field != value) {
                field = value
                textDrawer.clearShaderCache()
                secondaryTextDrawer.clearShaderCache()
            }
        }

    /** 未演唱部分的绝对不透明度；代理给 [TextDrawer]，变化时重绘本行。 */
    var unsungOpacity: Float
        get() = textDrawer.unsungOpacity
        set(value) {
            if (textDrawer.unsungOpacity == value) return
            textDrawer.unsungOpacity = value
            view.invalidate()
        }

    /** 已演唱（高亮）部分的绝对不透明度；代理给 [TextDrawer]，变化时重绘本行。 */
    var sungOpacity: Float
        get() = textDrawer.sungOpacity
        set(value) {
            if (textDrawer.sungOpacity == value) return
            textDrawer.sungOpacity = value
            view.invalidate()
        }

    var playListener: LyricPlayListener? = null
        set(value) {
            field = value
            _playListener = value ?: NoOpPlayListener
        }

    private var _playListener: LyricPlayListener = NoOpPlayListener

    val lastPosition: Long get() = progressController.lastPosition

    override val isPlaying get() = progressController.animator.isAnimating
    override val isFinished get() = progressController.animator.hasFinished
    override val isStarted get() = progressController.animator.hasStarted

    fun setTextSize(size: Float) {
        bgPaint.textSize = size
        hlPaint.textSize = size
        textDrawer.updateMetrics(bgPaint)
        textDrawer.clearShaderCache()
    }

    fun setFont(tf: Typeface?, variationSettings: String?) {
        bgPaint.applyFont(tf, variationSettings)
        hlPaint.applyFont(tf, variationSettings)
        textDrawer.updateMetrics(bgPaint)
        textDrawer.clearShaderCache()
    }

    fun setColors(background: IntArray, highlight: IntArray) {
        if (background.isNotEmpty()) bgPaint.color = background[0]
        if (highlight.isNotEmpty()) hlPaint.color = highlight[0]
        textDrawer.setColors(background, highlight)
        textDrawer.clearShaderCache()
    }

    fun setNormColors(colors: IntArray) {
        textDrawer.setNormColors(colors)
    }

    fun setSecondaryStyle(
        size: Float,
        tf: Typeface?,
        variationSettings: String?,
        normColor: IntArray,
        background: IntArray,
        highlight: IntArray,
        unsungOpacity: Float,
        sungOpacity: Float,
    ) {
        hasSecondaryStyle = true
        secondaryBgPaint.textSize = size
        secondaryHlPaint.textSize = size
        secondaryNormPaint.textSize = size
        secondaryBgPaint.applyFont(tf, variationSettings)
        secondaryHlPaint.applyFont(tf, variationSettings)
        secondaryNormPaint.applyFont(tf, variationSettings)
        secondaryTextDrawer.updateMetrics(secondaryBgPaint)
        secondaryTextDrawer.unsungOpacity = unsungOpacity
        secondaryTextDrawer.sungOpacity = sungOpacity
        setSecondaryColors(normColor, background, highlight)
    }

    fun setSecondaryColors(normColor: IntArray, background: IntArray, highlight: IntArray) {
        if (normColor.isNotEmpty()) {
            secondaryNormPaint.shader = null
            secondaryNormPaint.color = normColor[0]
        }
        if (background.isNotEmpty()) secondaryBgPaint.color = background[0]
        if (highlight.isNotEmpty()) secondaryHlPaint.color = highlight[0]
        secondaryTextDrawer.setColors(background, highlight)
        secondaryTextDrawer.setNormColors(normColor)
        secondaryTextDrawer.clearShaderCache()
    }

    fun setSecondaryWordHighlight(unsungOpacity: Float, sungOpacity: Float) {
        secondaryTextDrawer.unsungOpacity = unsungOpacity
        secondaryTextDrawer.sungOpacity = sungOpacity
        secondaryTextDrawer.clearShaderCache()
    }

    fun updateLayout(model: LyricModel, state: LineState, viewWidth: Int, viewHeight: Int) {
        textDrawer.updateMetrics(bgPaint)
        if (progressController.animator.hasFinished) {
            progressController.animator.jumpTo(model.width)
        }
        updateScrollState(model, state, viewWidth)
    }

    override fun seek(
        model: LyricModel,
        state: LineState,
        posMs: Long,
        viewWidth: Int,
        viewHeight: Int
    ) {
        progressController.seek(posMs, model)
        updateScrollState(model, state, viewWidth)
        notifyProgress(model)
    }

    override fun update(
        model: LyricModel,
        state: LineState,
        posMs: Long,
        viewWidth: Int,
        viewHeight: Int,
        playbackSpeed: Float
    ) {
        val changed = progressController.update(posMs, playbackSpeed, model)
        if (changed && !progressController.animator.isAnimating) {
            updateScrollState(model, state, viewWidth)
            notifyProgress(model)
            view.postInvalidateOnAnimation()
        }
    }

    override fun step(
        deltaNanos: Long,
        model: LyricModel,
        state: LineState,
        viewWidth: Int
    ): Boolean {
        if (progressController.step(deltaNanos, model)) {
            updateScrollState(model, state, viewWidth)
            notifyProgress(model)
            return true
        }
        return false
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
            val secDrawer = if (hasSecondaryStyle) secondaryTextDrawer else textDrawer
            val secBg = if (hasSecondaryStyle) secondaryBgPaint else bgPaint
            val secHl = if (hasSecondaryStyle) secondaryHlPaint else hlPaint
            val secNorm = if (hasSecondaryStyle) secondaryNormPaint else paint
            textDrawer.drawWrappedTwoLine(
                canvas, model, wrapped, viewWidth, viewHeight,
                state.scrollOffset,
                progressController.animator.currentWidth,
                progressController.currentPositionMs,
                isWordRevealEnabled && hasRevealWordTiming,
                wordRevealAnimation, revealDurationMs,
                isGradientEnabled, isScrollOnly, isCharMotionEnabled,
                centerIfPossible, rightIfPossible,
                bgPaint, hlPaint, paint,
                0f, model.width,
                secondaryDrawer = secDrawer,
                secondaryBgPaint = secBg,
                secondaryHlPaint = secHl,
                secondaryNormPaint = secNorm,
            )
            return
        }
        textDrawer.draw(
            canvas, model, viewWidth, viewHeight,
            state.scrollOffset, model.width > viewWidth,
            progressController.animator.currentWidth,
            progressController.currentPositionMs,
            isWordRevealEnabled && hasRevealWordTiming,
            wordRevealAnimation, revealDurationMs,
            isGradientEnabled, isScrollOnly, isCharMotionEnabled,
            centerIfPossible, rightIfPossible,
            bgPaint, hlPaint, paint,
            0f, model.width
        )
    }

    private val hasRevealWordTiming: Boolean
        get() = hasSourceWordTiming || hasSimulatedWordTiming

    override fun reset(state: LineState) {
        progressController.reset()
        state.reset()
        textDrawer.clearShaderCache()
        secondaryTextDrawer.clearShaderCache()
    }

    fun freeze(model: LyricModel, state: LineState, viewWidth: Int) {
        progressController.freeze()
        updateScrollState(model, state, viewWidth)
        notifyProgress(model)
    }

    private fun updateScrollState(model: LyricModel, state: LineState, viewWidth: Int) {
        val wrapped = wrappedLayout
        val offset = if (wrapped != null) {
            val viewportWidth = if (viewWidth > 0) viewWidth.toFloat() else wrapped.wrapWidthPx
            if (!wrapped.isSecondLineOverflowIn(viewportWidth)) {
                0f
            } else {
                val second = wrapped.second
                val secondSpan = second.linearEnd - second.linearStart
                val secondHighlight = when {
                    progressController.animator.currentWidth <= second.linearStart -> 0f
                    progressController.animator.currentWidth >= second.linearEnd -> second.width
                    secondSpan <= 0f -> 0f
                    else -> ((progressController.animator.currentWidth - second.linearStart) / secondSpan) * second.width
                }
                scrollStepper.compute(
                    secondHighlight,
                    second.width,
                    viewportWidth,
                    progressController.animator.hasFinished,
                    state.isScrollFinished
                )
            }
        } else {
            scrollStepper.compute(
                progressController.animator.currentWidth, model.width,
                viewWidth.toFloat(), progressController.animator.hasFinished, state.isScrollFinished
            )
        }
        state.scrollOffset = offset
        if (progressController.animator.hasFinished) {
            state.isScrollFinished = true
        }
    }

    private fun notifyProgress(model: LyricModel) {
        val animator = progressController.animator
        val current = animator.currentWidth
        val total = model.width

        if (!animator.hasStarted && current > 0f) {
            animator.hasStarted = true
            _playListener.onPlayStarted(view)
        }
        if (!animator.hasFinished && current >= total) {
            animator.hasFinished = true
            _playListener.onPlayEnded(view)
        }
        _playListener.onPlayProgress(view, total, current)
    }

    companion object {
        private val NoOpPlayListener = object : LyricPlayListener {
            override fun onPlayStarted(view: LyricLineView) {}
            override fun onPlayEnded(view: LyricLineView) {}
            override fun onPlayProgress(view: LyricLineView, total: Float, progress: Float) {}
        }
    }
}

