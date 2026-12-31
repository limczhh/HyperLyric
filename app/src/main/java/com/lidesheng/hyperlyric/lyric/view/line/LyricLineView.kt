/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package com.lidesheng.hyperlyric.lyric.view.line

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Shader
import android.text.TextPaint
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import androidx.core.view.doOnAttach
import com.lidesheng.hyperlyric.lyric.model.LyricLine
import com.lidesheng.hyperlyric.lyric.view.Highlight
import com.lidesheng.hyperlyric.lyric.view.LyricPlayListener
import com.lidesheng.hyperlyric.lyric.view.Marquee
import com.lidesheng.hyperlyric.lyric.view.TextLook
import com.lidesheng.hyperlyric.lyric.view.UpdatableColor
import com.lidesheng.hyperlyric.lyric.view.WordHighlight
import com.lidesheng.hyperlyric.lyric.view.WordMotion
import com.lidesheng.hyperlyric.lyric.view.dp
import com.lidesheng.hyperlyric.lyric.view.drawWithinFadingEdges
import com.lidesheng.hyperlyric.lyric.view.isAmllCountdownLine
import com.lidesheng.hyperlyric.lyric.view.isCountdownLine
import com.lidesheng.hyperlyric.lyric.view.line.model.LyricModel
import com.lidesheng.hyperlyric.lyric.view.line.model.createModel
import com.lidesheng.hyperlyric.lyric.view.line.model.emptyLyricModel
import com.lidesheng.hyperlyric.lyric.view.line.model.measureLyricTextWidth
import com.lidesheng.hyperlyric.lyric.view.sp
import kotlin.math.ceil

open class LyricLineView(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs), UpdatableColor {

    private var configuredFadingEdgeLength: Int = 10.dp

    init {
        isHorizontalFadingEdgeEnabled = false
        setFadingEdgeLength(configuredFadingEdgeLength)
    }

    val textPaint: TextPaint = TextPaintX().apply { textSize = 24f.sp }
    private val drawingClipBounds = Rect()

    val model: LyricModel get() = _model
    private var _model: LyricModel = emptyLyricModel()

    val lineWidth: Float
        get() = when {
            _model.isAmllCountdownLine() -> amllCountdownRenderer.contentWidth()
            _model.isCountdownLine() -> countdownRenderer.contentWidth()
            else -> _model.width
        }

    /** Actual unscaled width occupied on screen (max of both rows when auto-wrapped). */
    val displayWidth: Float
        get() = wrappedLayout?.displayWidth ?: lineWidth

    // ---- Metadata marquee overrides (called from HyperLyric) ----
    fun setMarqueeSpeed(speed: Float) {
        scrollRenderer.scrollSpeed = speed
    }

    fun setMarqueeInitialDelay(ms: Int) {
        scrollRenderer.initialDelayMs = ms
    }

    fun setMarqueeLoopDelay(ms: Int) {
        scrollRenderer.loopDelayMs = ms
    }

    fun setMarqueeRepeatCount(count: Int) {
        scrollRenderer.repeatCount = count
    }

    fun setMarqueeStopAtEnd(stop: Boolean) {
        scrollRenderer.stopAtEnd = stop
    }

    fun setPeerLineWidth(width: Float) {
        scrollRenderer.peerLineWidth = width
    }

    val isPlainText: Boolean get() = activeRenderer === scrollRenderer
    val isWordSync: Boolean get() = activeRenderer !== scrollRenderer
    val isOverflow: Boolean
        get() {
            val wrapped = wrappedLayout
            return if (wrapped != null) {
                val viewportWidth = if (measuredWidth > 0) measuredWidth.toFloat() else wrapped.wrapWidthPx
                wrapped.isSecondLineOverflowIn(viewportWidth)
            } else {
                lineWidth > measuredWidth
            }
        }
    val isPlaying: Boolean get() = activeRenderer.isPlaying
    val isFinished: Boolean get() = activeRenderer.isFinished
    val isStarted: Boolean get() = activeRenderer.isStarted

    var isScrollOnly: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            syncRenderer.isScrollOnly = value
            requestLayout()
            invalidate()
        }

    var autoWrapEnabled: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            updateWrappedLayout()
            updateFadingEdgeEnabled()
            relayout()
            requestLayout()
            invalidate()
        }

    var autoWrapMaxWidthPx: Int = 0
        set(value) {
            val normalized = value.coerceAtLeast(0)
            if (field == normalized) return
            field = normalized
            updateWrappedLayout()
            updateFadingEdgeEnabled()
            relayout()
            requestLayout()
            invalidate()
        }

    var autoWrapSplitWidthPx: Int = 0
        set(value) {
            val normalized = value.coerceAtLeast(0)
            if (field == normalized) return
            field = normalized
            updateWrappedLayout()
            updateFadingEdgeEnabled()
            relayout()
            requestLayout()
            invalidate()
        }

    private var wrappedLayout: WrappedLineLayout? = null
    private val secondaryWrapPaint = TextPaintX()
    private var hasSecondaryWrapStyle = false
    private var secondaryPrimaryColors = intArrayOf()
    val isWrappedMultiLine: Boolean get() = wrappedLayout != null

    fun configureSecondaryWrapStyle(
        text: TextLook,
        highlight: Highlight,
        wordHighlight: WordHighlight,
    ) {
        hasSecondaryWrapStyle = text.size > 0f
        secondaryPrimaryColors = text.color.copyOf()
        secondaryWrapPaint.textSize = if (text.size > 0f) text.size else textPaint.textSize
        secondaryWrapPaint.applyFont(text.typeface, text.fontVariationSettings)
        secondaryWrapPaint.shader = null
        secondaryWrapPaint.color = text.color.firstOrNull() ?: Color.WHITE
        syncRenderer.setSecondaryStyle(
            size = secondaryWrapPaint.textSize,
            tf = text.typeface,
            variationSettings = text.fontVariationSettings,
            normColor = text.color,
            background = highlight.background,
            highlight = highlight.foreground,
            unsungOpacity = wordHighlight.unsungOpacity,
            sungOpacity = wordHighlight.sungOpacity,
        )
        scrollRenderer.secondaryPaint = syncRenderer.secondaryNormPaint
        lineTimelineRenderer.secondaryPaint = syncRenderer.secondaryNormPaint
        syncWrappedPlainColors()
        if (autoWrapEnabled) {
            updateWrappedLayout()
            updateFadingEdgeEnabled()
            relayout()
            requestLayout()
            invalidate()
        }
    }

    fun updateSecondaryWrapColor(primary: IntArray, background: IntArray, highlight: IntArray) {
        if (!hasSecondaryWrapStyle) return
        secondaryPrimaryColors = primary.copyOf()
        if (primary.isNotEmpty()) {
            secondaryWrapPaint.shader = null
            secondaryWrapPaint.color = primary[0]
        }
        syncRenderer.setSecondaryColors(primary, background, highlight)
        syncWrappedPlainColors()
        if (wrappedLayout != null) invalidate()
    }

    fun updateSecondaryWrapWordHighlight(wordHighlight: WordHighlight) {
        if (!hasSecondaryWrapStyle) return
        syncRenderer.setSecondaryWordHighlight(
            wordHighlight.unsungOpacity,
            wordHighlight.sungOpacity,
        )
        if (wrappedLayout != null) invalidate()
    }

    var centerIfPossible: Boolean = false
        set(value) {
            field = value
            syncRenderer.centerIfPossible = value
            scrollRenderer.centerIfPossible = value
            lineTimelineRenderer.centerIfPossible = value
            countdownRenderer.centerIfPossible = value
            amllCountdownRenderer.centerIfPossible = value
        }

    var hasSourceWordTiming: Boolean
        get() = syncRenderer.hasSourceWordTiming
        set(value) {
            if (syncRenderer.hasSourceWordTiming == value) return
            syncRenderer.hasSourceWordTiming = value
            requestLayout()
            invalidate()
        }

    var hasSimulatedWordTiming: Boolean
        get() = syncRenderer.hasSimulatedWordTiming
        set(value) {
            if (syncRenderer.hasSimulatedWordTiming == value) return
            syncRenderer.hasSimulatedWordTiming = value
            requestLayout()
            invalidate()
        }

    var rightIfPossible: Boolean = false
        set(value) {
            field = value
            syncRenderer.rightIfPossible = value
            scrollRenderer.rightIfPossible = value
            lineTimelineRenderer.rightIfPossible = value
            countdownRenderer.rightIfPossible = value
            amllCountdownRenderer.rightIfPossible = value
        }

    var playListener: LyricPlayListener? = null
        set(value) {
            field = value
            syncRenderer.playListener = value
        }

    var isWordCharMotionEnabled: Boolean
        get() = syncRenderer.isCharMotionEnabled
        set(value) {
            if (syncRenderer.isCharMotionEnabled == value) return
            syncRenderer.isCharMotionEnabled = value
            requestLayout()
            invalidate()
        }

    var wordReveal: Boolean
        get() = syncRenderer.isWordRevealEnabled
        set(value) {
            if (syncRenderer.isWordRevealEnabled == value) return
            syncRenderer.isWordRevealEnabled = value
            requestLayout()
            invalidate()
        }

    var wordRevealAnimation: WordRevealAnimation
        get() = syncRenderer.wordRevealAnimation
        set(value) {
            if (syncRenderer.wordRevealAnimation == value) return
            syncRenderer.wordRevealAnimation = value
            invalidate()
        }

    var wordRevealSpeedRate: Int
        get() = syncRenderer.wordRevealSpeedRate
        set(value) {
            if (syncRenderer.wordRevealSpeedRate == value) return
            syncRenderer.wordRevealSpeedRate = value
            invalidate()
        }

    var wordMotion: WordMotion = WordMotion()
        set(value) {
            if (field == value) return
            field = value
            syncRenderer.isCharMotionEnabled = value.enabled
            syncRenderer.cjkMotionLiftFactor = value.cjkLiftFactor
            syncRenderer.cjkMotionWaveFactor = value.cjkWaveFactor
            syncRenderer.latinMotionByCharacter = value.latinByCharacter
            syncRenderer.latinMotionLiftFactor = value.latinLiftFactor
            syncRenderer.latinMotionWaveFactor = value.latinWaveFactor
            requestLayout()
            invalidate()
        }

    var wordHighlight: WordHighlight = WordHighlight()
        set(value) {
            if (field == value) return
            field = value
            syncRenderer.unsungOpacity = value.unsungOpacity
            syncRenderer.sungOpacity = value.sungOpacity
            if (isStaticPreview) updatePlainTextColors()
            invalidate()
        }

    private val lineState = LineState()
    private val scrollRenderer = ScrollTextRenderer()
    private val syncRenderer = WordSyncRenderer(this)
    private val lineTimelineRenderer = LineTimelineRenderer()
    private val countdownRenderer = CountdownDotsRenderer()
    private val amllCountdownRenderer = AmllCountdownDotsRenderer()
    private val animator = Animator()

    private var activeRenderer: LineRenderer = scrollRenderer

    private var primaryColors = intArrayOf()
    private var backgroundColors = intArrayOf()
    private var highlightColors = intArrayOf()

    private var ghostSpacing: Float = 40f.dp
    private var scrollStarted = false
    private var scrollUnlocked = false
    private var playbackActive = true
    private var sharedMarqueeClockEnabled = false
    private var sharedMarqueeOriginActiveTimeMs = 0L
    private var sharedMarqueeActiveTimeMs = 0L
    private var lastSharedMarqueeSyncNanos = 0L

    /** 隐藏时记录时间戳，重新可见时一次性快进补齐，避免后台空转。 */
    internal var keepPlaybackClockRunningWhenHidden: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (!value) hiddenSinceNanos = 0L
            if (playbackActive && canAdvancePlaybackClock()) {
                resumePlaybackAnimation()
            } else if (!isShown) {
                animator.stop()
            }
        }

    private var hiddenSinceNanos: Long = 0L
    private val positionSyncClock = PositionSyncClock()

    internal fun useSharedMarqueeClock(enabled: Boolean, originActiveTimeMs: Long = 0L) {
        val resolvedOrigin = if (enabled) originActiveTimeMs.coerceAtLeast(0L) else 0L
        if (sharedMarqueeClockEnabled == enabled &&
            sharedMarqueeOriginActiveTimeMs == resolvedOrigin
        ) return
        sharedMarqueeClockEnabled = enabled
        sharedMarqueeOriginActiveTimeMs = resolvedOrigin
        sharedMarqueeActiveTimeMs = 0L
        lastSharedMarqueeSyncNanos = 0L
    }

    var isStaticPreview: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) {
                animator.stop()
                scrollUnlocked = false
                scrollStarted = false
                lineState.reset()
            }
            updatePlainTextColors()
            invalidate()
        }

    val textSize: Float get() = textPaint.textSize

    fun currentTextStartX(): Float = resolveTextStartX(lineWidth, _model.isAlignedRight)

    fun textStartX(text: String?, isAlignedRight: Boolean): Float =
        resolveTextStartX(
            measureLyricTextWidth(textPaint, text.orEmpty(), drawingClipBounds),
            isAlignedRight
        )

    fun currentBaselineInView(): Float {
        val fm = textPaint.fontMetrics
        return height / 2f - (fm.descent + fm.ascent) / 2f
    }

    fun setTextSize(size: Float) {
        val needsUpdate = textPaint.textSize != size || syncRenderer.bgPaint.textSize != size
        if (!needsUpdate) return
        textPaint.textSize = size
        syncRenderer.setTextSize(size)
        countdownRenderer.setTextSize(size)
        amllCountdownRenderer.setTextSize(size)
        refreshSizes()
        syncRenderer.updateLayout(_model, lineState, measuredWidth, measuredHeight)
        lineTimelineRenderer.updateLayout(_model, lineState, measuredWidth, measuredHeight)
        requestLayout()
        invalidate()
    }

    fun setLyric(rawLine: LyricLine?, useLineTimeline: Boolean = false) {
        val line = if (rawLine?.text.isNullOrBlank() && !rawLine.isCountdownLine()) null else rawLine

        reset()
        scrollUnlocked = false
        scrollStarted = false

        _model = line?.normalize()?.createModel() ?: emptyLyricModel()
        activeRenderer = when {
            _model.isAmllCountdownLine() -> amllCountdownRenderer
            _model.isCountdownLine() -> countdownRenderer
            useLineTimeline && _model.isPlainText -> lineTimelineRenderer
            _model.isPlainText -> scrollRenderer
            else -> syncRenderer
        }
        refreshSizes()
        updateColorsIfReady()
        requestLayout()
        invalidate()
    }

    /**
     * Replaces a plain-text line while keeping the current marquee state.
     * This is intentionally separate from [setLyric], which is expected to
     * start a new line from its initial delay.
     */
    fun setLyricPreservingScroll(rawLine: LyricLine?, useLineTimeline: Boolean = false) {
        val line = if (rawLine?.text.isNullOrBlank() && !rawLine.isCountdownLine()) null else rawLine
        val model = line?.normalize()?.createModel() ?: emptyLyricModel()
        val targetLineTimeline = useLineTimeline && model.isPlainText && !model.isCountdownLine()
        val currentLineTimeline = activeRenderer === lineTimelineRenderer

        if (!sharedMarqueeClockEnabled) {
            setLyric(rawLine, useLineTimeline)
            return
        }

        if (targetLineTimeline != currentLineTimeline ||
            (!targetLineTimeline && (!model.isPlainText || activeRenderer !== scrollRenderer))
        ) {
            setLyric(rawLine, useLineTimeline)
            return
        }

        if (targetLineTimeline) {
            _model = model
            refreshSizes()
            updateColorsIfReady()
            lineTimelineRenderer.updateLayout(
                _model, lineState, measuredWidth, measuredHeight
            )
            requestLayout()
            invalidate()
            return
        }

        _model = model
        refreshSizes()
        updateColorsIfReady()
        scrollRenderer.synchronizeTo(
            activeTimeMs = sharedMarqueeActiveTimeMs,
            model = _model,
            state = lineState,
            viewWidth = measuredWidth
        )
        if (playbackActive && scrollUnlocked && scrollRenderer.isPlaying) {
            animator.startIfNeeded()
        }
        requestLayout()
        invalidate()
    }

    /**
     * Measures a candidate line with the same model-building rules as [setLyric], without
     * replacing the line that is currently being displayed.
     */
    fun measureLineWidth(rawLine: LyricLine?): Float {
        val line = if (rawLine?.text.isNullOrBlank() && !rawLine.isCountdownLine()) null else rawLine
        val normalized = line?.normalize()
        if (normalized.isAmllCountdownLine()) return amllCountdownRenderer.contentWidth()
        if (normalized.isCountdownLine()) return countdownRenderer.contentWidth()
        return measureLyricTextWidth(textPaint, normalized?.text.orEmpty(), drawingClipBounds)
    }

    /** Measures a candidate line's unscaled wrapped footprint without mutating displayed state. */
    fun measureWrappedDisplayWidth(
        rawLine: LyricLine?,
        wrapWidthPx: Int,
        splitWidthPx: Int = wrapWidthPx,
    ): Float? {
        if (wrapWidthPx <= 0 || isStaticPreview) return null
        val line = if (rawLine?.text.isNullOrBlank() && !rawLine.isCountdownLine()) null else rawLine
        val normalized = line?.normalize() ?: return null
        if (normalized.isAmllCountdownLine() || normalized.isCountdownLine()) return null
        val candidateModel = normalized.createModel().apply { updateSizes(textPaint) }
        val secondaryPaint = if (hasSecondaryWrapStyle) secondaryWrapPaint else null
        val effectiveSplit = splitWidthPx.coerceAtLeast(wrapWidthPx)
        val wrapped = WrappedLineLayout.build(
            model = candidateModel,
            paint = textPaint,
            wrapWidthPx = effectiveSplit.toFloat(),
            secondaryPaint = secondaryPaint,
        ) ?: WrappedLineLayout.build(
            model = candidateModel,
            paint = textPaint,
            wrapWidthPx = wrapWidthPx.toFloat(),
            secondaryPaint = secondaryPaint,
        ) ?: return null
        return wrapped.displayWidth
    }

    fun configureWith(
        text: TextLook, highlight: Highlight, marquee: Marquee,
        gradient: Boolean, fadingEdge: Int, center: Boolean, right: Boolean
    ) {
        this.centerIfPossible = center
        this.rightIfPossible = right
        updateColor(text.color, highlight.background, highlight.foreground)
        setTextSize(text.size)
        textPaint.applyFont(text.typeface, text.fontVariationSettings)
        syncRenderer.setFont(text.typeface, text.fontVariationSettings)
        syncRenderer.isGradientEnabled = gradient
        countdownRenderer.isGradientEnabled = gradient

        scrollRenderer.apply {
            scrollSpeed = marquee.speed
            ghostSpacing = marquee.spacing
            initialDelayMs = marquee.initialDelay
            loopDelayMs = marquee.loopDelay
            repeatCount = marquee.repeatCount
            stopAtEnd = marquee.stopAtEnd
        }
        ghostSpacing = marquee.spacing

        configuredFadingEdgeLength = fadingEdge.coerceAtLeast(0)
        setFadingEdgeLength(configuredFadingEdgeLength)
        updateFadingEdgeEnabled()

        refreshSizes()
        requestLayout()
        animator.stop()
        if (!isStaticPreview && playbackActive) animator.startIfNeeded()
        invalidate()
    }

    fun requestScroll() {
        if (isStaticPreview) return
        doOnAttach {
            if (isStaticPreview) return@doOnAttach
            scrollUnlocked = true
            if (isPlainText && playbackActive) startScrolling()
        }
    }

    fun seekTo(posMs: Long) {
        if (isStaticPreview) return
        if (isPlainText) {
            if (playbackActive) startScrolling()
        } else {
            activeRenderer.seek(_model, lineState, posMs, measuredWidth, measuredHeight)
            positionSyncClock.record(posMs, System.nanoTime())
            animator.rebaseFrameClock()
            if (activeRenderer.isCountdownDotsRenderer || activeRenderer === lineTimelineRenderer) {
                invalidate()
            }
            if (playbackActive) {
                animator.startIfNeeded()
            } else {
                animator.stop()
                invalidate()
            }
        }
    }

    fun updatePosition(posMs: Long, playbackSpeed: Float = 1f) {
        if (isStaticPreview) return
        if (isWordSync) {
            if (activeRenderer === syncRenderer && syncRenderer.isScrollOnly && !isOverflow) return
            if (activeRenderer === lineTimelineRenderer && !isOverflow) return
            if (playbackActive) {
                val nowNanos = System.nanoTime()
                val shouldRebase = activeRenderer !== syncRenderer ||
                    positionSyncClock.shouldHardRebase(posMs, nowNanos)
                activeRenderer.update(
                    _model,
                    lineState,
                    posMs,
                    measuredWidth,
                    measuredHeight,
                    playbackSpeed
                )
                positionSyncClock.record(posMs, nowNanos, playbackSpeed)
                if (shouldRebase) {
                    animator.rebaseFrameClock()
                }
                if (activeRenderer.isCountdownDotsRenderer || activeRenderer === lineTimelineRenderer) {
                    invalidate()
                }
                if (activeRenderer.isPlaying && !activeRenderer.isFinished) {
                    animator.startIfNeeded()
                }
            } else {
                activeRenderer.seek(_model, lineState, posMs, measuredWidth, measuredHeight)
                animator.stop()
                invalidate()
            }
        } else {
            if (playbackActive) startScrolling()
        }
    }

    fun setPlaybackActive(active: Boolean) {
        if (playbackActive == active) {
            if (active) resumePlaybackAnimation() else animator.stop()
            return
        }
        playbackActive = active
        if (!active) {
            hiddenSinceNanos = 0L
            animator.stop()
            if (isPlainText) {
                sharedMarqueeActiveTimeMs = 0L
                lastSharedMarqueeSyncNanos = 0L
                scrollStarted = false
                scrollRenderer.reset(lineState)
                if (isShown) invalidate()
            }
            (activeRenderer as? WordSyncRenderer)?.let { renderer ->
                renderer.freeze(_model, lineState, measuredWidth)
                if (isShown) invalidate()
            }
            (activeRenderer as? LineTimelineRenderer)?.let { renderer ->
                renderer.freeze(_model, lineState, measuredWidth)
                if (isShown) invalidate()
            }
            if (activeRenderer.isCountdownDotsRenderer) {
                activeRenderer.freezeCountdownDots()
                if (isShown) invalidate()
            }
            return
        }

        resumePlaybackAnimation()
    }

    private fun resumePlaybackAnimation() {
        if (isPlainText) {
            if (!scrollUnlocked) return
            if (!scrollStarted) {
                startScrolling()
            } else if (activeRenderer.isPlaying) {
                animator.startIfNeeded()
            }
        } else if (activeRenderer.isPlaying && !activeRenderer.isFinished) {
            animator.startIfNeeded()
        }
    }

    fun refreshSizes() {
        _model.updateSizes(textPaint)
        updateWrappedLayout()
        updateFadingEdgeEnabled()
    }

    private fun updateWrappedLayout() {
        val next = if (
            autoWrapEnabled &&
            autoWrapMaxWidthPx > 0 &&
            !isStaticPreview &&
            !_model.isCountdownLine() &&
            !_model.isAmllCountdownLine()
        ) {
            val secondaryPaint = if (hasSecondaryWrapStyle) secondaryWrapPaint else null
            val effectiveSplit = autoWrapSplitWidthPx.coerceAtLeast(autoWrapMaxWidthPx)
            WrappedLineLayout.build(
                _model,
                textPaint,
                effectiveSplit.toFloat(),
                secondaryPaint = secondaryPaint,
            ) ?: WrappedLineLayout.build(
                _model,
                textPaint,
                autoWrapMaxWidthPx.toFloat(),
                secondaryPaint = secondaryPaint,
            )
        } else {
            null
        }
        wrappedLayout = next
        syncRenderer.wrappedLayout = next
        scrollRenderer.wrappedLayout = next
        lineTimelineRenderer.wrappedLayout = next
    }

    private fun updateFadingEdgeEnabled() {
        val enabled = configuredFadingEdgeLength > 0 && isOverflow
        if (isHorizontalFadingEdgeEnabled != enabled) {
            isHorizontalFadingEdgeEnabled = enabled
        }
    }

    fun relayout() {
        when (activeRenderer) {
            syncRenderer -> syncRenderer.updateLayout(_model, lineState, measuredWidth, measuredHeight)
            lineTimelineRenderer -> lineTimelineRenderer.updateLayout(
                _model, lineState, measuredWidth, measuredHeight
            )
        }
    }

    override fun updateColor(primary: IntArray, background: IntArray, highlight: IntArray) {
        if (primaryColors.contentEquals(primary) &&
            backgroundColors.contentEquals(background) &&
            highlightColors.contentEquals(highlight)
        ) return

        primaryColors = primary
        backgroundColors = background
        highlightColors = highlight
        applyColors()
    }

    fun reset() {
        hiddenSinceNanos = 0L
        lastSharedMarqueeSyncNanos = 0L
        positionSyncClock.reset()
        animator.stop()
        lineState.reset()
        scrollRenderer.reset(lineState)
        syncRenderer.reset(lineState)
        lineTimelineRenderer.reset(lineState)
        countdownRenderer.reset(lineState)
        amllCountdownRenderer.reset(lineState)
        _model = emptyLyricModel()
        wrappedLayout = null
        syncRenderer.wrappedLayout = null
        scrollRenderer.wrappedLayout = null
        lineTimelineRenderer.wrappedLayout = null
        activeRenderer = scrollRenderer
        refreshSizes()
        invalidate()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed) {
            relayout()
            updateFadingEdgeEnabled()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            refreshSizes()
            updateColorsIfReady()
        }
    }

    override fun onDraw(canvas: Canvas) {
        drawWithinFadingEdges(canvas, lineWidth, drawingClipBounds) {
            activeRenderer.draw(canvas, _model, textPaint, lineState, measuredWidth, measuredHeight)
        }
    }

    override fun getLeftFadingEdgeStrength(): Float {
        val wrapped = wrappedLayout
        if (wrapped != null && !wrapped.isSecondLineOverflowIn(width.toFloat())) return 0f
        if (lineWidth <= width || horizontalFadingEdgeLength <= 0) return 0f
        val edgeL = horizontalFadingEdgeLength.toFloat()

        val offsetInUnit = if (isPlainText) {
            scrollRenderer.scrollProgress
        } else {
            -lineState.scrollOffset
        }

        if (offsetInUnit <= 0f) return 0f
        if (isPlainText && offsetInUnit > (wrapped?.second?.width ?: lineWidth)) return 0f
        return (offsetInUnit / edgeL).coerceIn(0f, 1f)
    }

    override fun getRightFadingEdgeStrength(): Float {
        val wrapped = wrappedLayout
        if (wrapped != null && !wrapped.isSecondLineOverflowIn(width.toFloat())) return 0f
        val targetWidth = wrapped?.second?.width ?: lineWidth
        if (targetWidth <= width || horizontalFadingEdgeLength <= 0) return 0f
        val viewW = width.toFloat()
        val edgeL = horizontalFadingEdgeLength.toFloat()

        if (isPlainText) {
            if (lineState.isScrollFinished) {
                val remaining = targetWidth + lineState.scrollOffset - viewW
                return (remaining / edgeL).coerceIn(0f, 1f)
            }
            val offsetInUnit = scrollRenderer.scrollProgress
            val primaryRightEdge = targetWidth - offsetInUnit
            val ghostLeftEdge = primaryRightEdge + ghostSpacing
            return if (primaryRightEdge < viewW && ghostLeftEdge > viewW) 0f else 1.0f
        } else {
            if (isFinished) return 0f
        }

        val remaining = targetWidth + lineState.scrollOffset - viewW
        return (remaining / edgeL).coerceIn(0f, 1f)
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val charMotionPadding = ceil(syncRenderer.motionBottomPadding(_model)).toInt()
        val firstLineHeight = textPaint.descent() - textPaint.ascent()
        val textHeight = if (wrappedLayout != null) {
            val secPaint = if (hasSecondaryWrapStyle) secondaryWrapPaint else textPaint
            val secondLineHeight = secPaint.descent() - secPaint.ascent()
            (firstLineHeight + secondLineHeight).toInt() + charMotionPadding
        } else {
            firstLineHeight.toInt() + charMotionPadding
        }
        setMeasuredDimension(w, resolveSize(textHeight, hSpec))
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) {
            val pausedAt = hiddenSinceNanos
            hiddenSinceNanos = 0L
            if (playbackActive && keepPlaybackClockRunningWhenHidden && pausedAt > 0L) {
                if (sharedMarqueeClockEnabled && !isWordSync && measuredWidth > 0) {
                    val elapsedMs = if (lastSharedMarqueeSyncNanos > 0L) {
                        (System.nanoTime() - lastSharedMarqueeSyncNanos).coerceAtLeast(0L) / 1_000_000L
                    } else {
                        0L
                    }
                    scrollRenderer.synchronizeTo(
                        activeTimeMs = sharedMarqueeActiveTimeMs + elapsedMs,
                        model = _model,
                        state = lineState,
                        viewWidth = measuredWidth
                    )
                    invalidate()
                } else if (activeRenderer.isPlaying) {
                    val elapsedNanos = (System.nanoTime() - pausedAt).coerceAtLeast(0L)
                    if (elapsedNanos > 0L && activeRenderer.step(elapsedNanos, _model, lineState, measuredWidth)) {
                        invalidate()
                    }
                }
            }
            if (playbackActive) {
                resumePlaybackAnimation()
            } else {
                animator.stop()
            }
        } else {
            if (playbackActive && keepPlaybackClockRunningWhenHidden && hiddenSinceNanos == 0L) {
                hiddenSinceNanos = System.nanoTime()
            }
            animator.stop()
        }
    }

    /** Applies one canonical media-time sample without carrying local correction error. */
    internal fun synchronizePosition(
        posMs: Long,
        playbackSpeed: Float = 1f,
        activeTimeMs: Long = posMs
    ) {
        if (isStaticPreview) return
        if (!isWordSync) {
            sharedMarqueeActiveTimeMs =
                activeTimeMs.coerceAtLeast(sharedMarqueeOriginActiveTimeMs) -
                        sharedMarqueeOriginActiveTimeMs
            lastSharedMarqueeSyncNanos = System.nanoTime()
            if (sharedMarqueeClockEnabled && measuredWidth > 0) {
                // Anchor the marquee offset synchronously even before scrollUnlocked/startScrolling
                // so FakeView and RealView never flash at offset 0 on their first visible frame.
                scrollRenderer.synchronizeTo(
                    activeTimeMs = sharedMarqueeActiveTimeMs,
                    model = _model,
                    state = lineState,
                    viewWidth = measuredWidth
                )
            }
            if (playbackActive) startScrolling()
            synchronizeSharedMarquee()
            if (sharedMarqueeClockEnabled && isShown && !animator.isRunning) invalidate()
            return
        }
        if (activeRenderer === syncRenderer && syncRenderer.isScrollOnly && !isOverflow) return
        if (activeRenderer === lineTimelineRenderer && !isOverflow) return

        val nowNanos = System.nanoTime()
        if (playbackActive &&
            animator.isRunning &&
            positionSyncClock.isWithinDeadband(posMs, nowNanos, playbackSpeed)
        ) {
            return
        }

        activeRenderer.seek(_model, lineState, posMs, measuredWidth, measuredHeight)
        positionSyncClock.record(posMs, nowNanos, playbackSpeed)
        if (playbackActive) {
            activeRenderer.update(
                _model,
                lineState,
                posMs,
                measuredWidth,
                measuredHeight,
                playbackSpeed
            )
            animator.rebaseFrameClock()
            if (activeRenderer.isPlaying && !activeRenderer.isFinished) {
                animator.startIfNeeded()
            }
        } else {
            animator.stop()
        }
        if (isShown && !animator.isRunning) invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (playbackActive && canAdvancePlaybackClock()) {
            resumePlaybackAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        reset()
    }

    private fun startScrolling() {
        if (!playbackActive || isStaticPreview || !isPlainText || !scrollUnlocked || scrollStarted) return
        scrollStarted = true
        if (sharedMarqueeClockEnabled) {
            if (!isOverflow) return
            if (measuredWidth > 0) {
                val elapsedMs = if (lastSharedMarqueeSyncNanos > 0L) {
                    (System.nanoTime() - lastSharedMarqueeSyncNanos).coerceAtLeast(0L) / 1_000_000L
                } else {
                    0L
                }
                scrollRenderer.synchronizeTo(
                    activeTimeMs = sharedMarqueeActiveTimeMs + elapsedMs,
                    model = _model,
                    state = lineState,
                    viewWidth = measuredWidth
                )
                animator.stop()
                animator.startIfNeeded()
                return
            }
        } else {
            lineState.reset()
        }
        if (!isOverflow) return
        post {
            if (!scrollStarted || !playbackActive || isStaticPreview) return@post
            if (sharedMarqueeClockEnabled) {
                val elapsedMs = if (lastSharedMarqueeSyncNanos > 0L) {
                    (System.nanoTime() - lastSharedMarqueeSyncNanos).coerceAtLeast(0L) / 1_000_000L
                } else {
                    0L
                }
                scrollRenderer.synchronizeTo(
                    activeTimeMs = sharedMarqueeActiveTimeMs + elapsedMs,
                    model = _model,
                    state = lineState,
                    viewWidth = measuredWidth
                )
            } else {
                scrollRenderer.update(_model, lineState, 0, measuredWidth, measuredHeight, 1f)
            }
            animator.stop()
            animator.startIfNeeded()
        }
    }

    private fun synchronizeSharedMarquee() {
        if (!sharedMarqueeClockEnabled || !scrollUnlocked || !scrollStarted || !isPlainText) return
        scrollRenderer.synchronizeTo(
            activeTimeMs = sharedMarqueeActiveTimeMs,
            model = _model,
            state = lineState,
            viewWidth = measuredWidth
        )
        if (playbackActive && scrollRenderer.isPlaying) {
            animator.startIfNeeded()
        } else {
            animator.stop()
        }
        if (isShown) invalidate()
    }

    private fun canAdvancePlaybackClock(): Boolean {
        return isAttachedToWindow && isShown
    }

    private fun updateColorsIfReady() {
        if (primaryColors.isNotEmpty() && backgroundColors.isNotEmpty() && highlightColors.isNotEmpty()) {
            applyColors()
        }
    }

    private fun applyColors() {
        updatePlainTextColors()
        syncRenderer.setColors(backgroundColors, highlightColors)
        countdownRenderer.setColors(backgroundColors, highlightColors)
        amllCountdownRenderer.setColors(backgroundColors, highlightColors)
        invalidate()
    }

    private fun updatePlainTextColors() {
        val colors = if (isStaticPreview && backgroundColors.isNotEmpty()) {
            UnsungOpacity.tint(backgroundColors, wordHighlight.unsungOpacity)
        } else {
            primaryColors
        }
        syncRenderer.setNormColors(colors)
        syncWrappedPlainColors(colors)
        textPaint.apply {
            if (colors.size > 1) {
                shader = makeRainbowShader(colors)
                alpha = 255
            } else {
                shader = null
                color = colors.firstOrNull() ?: Color.BLACK
            }
        }
    }

    private fun syncWrappedPlainColors(
        primary: IntArray = if (isStaticPreview && backgroundColors.isNotEmpty()) {
            UnsungOpacity.tint(backgroundColors, wordHighlight.unsungOpacity)
        } else {
            primaryColors
        },
    ) {
        val secondary = if (hasSecondaryWrapStyle && secondaryPrimaryColors.isNotEmpty()) {
            secondaryPrimaryColors
        } else {
            primary
        }
        scrollRenderer.setWrappedColors(primary, secondary)
        lineTimelineRenderer.setWrappedColors(primary, secondary)
    }

    private fun resolveTextStartX(textWidth: Float, isAlignedRight: Boolean): Float {
        val availableWidth = measuredWidth.toFloat()
        return when {
            textWidth >= availableWidth -> 0f
            isAlignedRight || rightIfPossible -> availableWidth - textWidth
            centerIfPossible -> (availableWidth - textWidth) / 2f
            else -> 0f
        }
    }

    private var rainbowShader: Shader? = null
    private var rainbowShaderHash = 0
    private var rainbowShaderWidth = -1f

    private fun makeRainbowShader(colors: IntArray): Shader {
        val hash = colors.contentHashCode()
        if (rainbowShader != null && rainbowShaderHash == hash && rainbowShaderWidth == lineWidth) {
            return rainbowShader!!
        }
        rainbowShader = LyricGradientShader.create(0f, lineWidth, colors)
        rainbowShaderHash = hash
        rainbowShaderWidth = lineWidth
        return rainbowShader!!
    }

    private inner class Animator : Choreographer.FrameCallback {
        private var running = false
        private val frameClock = FrameDeltaTracker()

        val isRunning: Boolean
            get() = running

        fun startIfNeeded() {
            if (playbackActive && !running && canAdvancePlaybackClock()) {
                running = true
                frameClock.reset()
                postNextFrame()
            }
        }

        fun stop() {
            running = false
            Choreographer.getInstance().removeFrameCallback(this)
            frameClock.reset()
        }

        /** 位置样本落地后重锚帧间隔，下一帧不再累加样本已覆盖的时长。 */
        fun rebaseFrameClock() {
            hiddenSinceNanos = 0L
            frameClock.rebase(System.nanoTime())
        }

        private fun postNextFrame() {
            val pendingDelay = activeRenderer.pendingDelayNanos()
            if (pendingDelay > 0L) {
                val delayMs = ((pendingDelay + 999_999L) / 1_000_000L).coerceAtLeast(1L)
                Choreographer.getInstance().postFrameCallbackDelayed(this, delayMs)
                return
            }
            Choreographer.getInstance().postFrameCallback(this)
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!running || !playbackActive || !canAdvancePlaybackClock()) {
                running = false
                return
            }

            val deltaNanos = frameClock.deltaNanos(frameTimeNanos)

            val renderer = activeRenderer
            val changed = renderer.step(deltaNanos, _model, lineState, measuredWidth)
            if (changed && isShown) postInvalidateOnAnimation()

            if (running && renderer.isPlaying) {
                postNextFrame()
            } else {
                running = false
                frameClock.reset()
            }
        }
    }

}

internal class PositionSyncClock {
    private var lastSyncedPosMs: Long = Long.MIN_VALUE
    private var lastSyncedAtNanos: Long = 0L
    private var lastSyncedSpeed: Float = 1f

    fun record(posMs: Long, nowNanos: Long, playbackSpeed: Float = lastSyncedSpeed) {
        lastSyncedPosMs = posMs
        lastSyncedAtNanos = nowNanos
        lastSyncedSpeed = playbackSpeed
    }

    fun reset() {
        lastSyncedPosMs = Long.MIN_VALUE
        lastSyncedAtNanos = 0L
        lastSyncedSpeed = 1f
    }

    fun isWithinDeadband(posMs: Long, nowNanos: Long, playbackSpeed: Float): Boolean {
        if (lastSyncedPosMs == Long.MIN_VALUE || lastSyncedAtNanos <= 0L) return false
        if (playbackSpeed != lastSyncedSpeed) return false
        return kotlin.math.abs(posMs - estimatePosMs(nowNanos)) < POSITION_SYNC_DEADBAND_MS
    }

    fun shouldHardRebase(posMs: Long, nowNanos: Long): Boolean {
        if (lastSyncedPosMs == Long.MIN_VALUE || lastSyncedAtNanos <= 0L) return true
        if (posMs < lastSyncedPosMs) return true
        return kotlin.math.abs(posMs - estimatePosMs(nowNanos)) >= HARD_REBASE_THRESHOLD_MS
    }

    private fun estimatePosMs(nowNanos: Long): Long {
        val elapsedMs = (nowNanos - lastSyncedAtNanos).coerceAtLeast(0L) / 1_000_000.0
        return lastSyncedPosMs + (elapsedMs * lastSyncedSpeed).toLong()
    }

    private companion object {
        const val POSITION_SYNC_DEADBAND_MS = 40L
        const val HARD_REBASE_THRESHOLD_MS = 180L
    }
}


