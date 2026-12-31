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
import android.view.ViewParent
import androidx.core.graphics.withSave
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

open class SpaceGateLyricLineView(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs), UpdatableColor {

    private var configuredFadingEdgeLength: Int = 10.dp

    init {
        isHorizontalFadingEdgeEnabled = false
        setFadingEdgeLength(configuredFadingEdgeLength)
    }

    // Space Gate synchronization settings
    var isRightSide = false
    var siblingView: SpaceGateLyricLineView? = null
    var spaceGateEnabled = true

    internal data class CrossIslandOverflowSpec(
        val safeLeftWidthPx: Float,
        val dividerX: Float
    )

    internal var crossIslandOverflow: CrossIslandOverflowSpec? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            splitGradientPeer?.invalidate()
        }

    private var splitGradientPeer: SpaceGateLyricLineView? = null
    private var isRightSplitGradientSide = false
    private var wrappedGradientRowPeer: SpaceGateLyricLineView? = null
    private var isWrappedSecondRow = false
    private var wrappedGradientEnabled = false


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

    fun setSplitGradientPeer(isRightSide: Boolean, peer: SpaceGateLyricLineView?) {
        if (isRightSplitGradientSide == isRightSide && splitGradientPeer === peer) return
        isRightSplitGradientSide = isRightSide
        splitGradientPeer = peer
        clearSplitGradientShaders()
    }

    fun setWrappedGradientPeer(isSecondRow: Boolean, peer: SpaceGateLyricLineView?) {
        if (isWrappedSecondRow == isSecondRow && wrappedGradientRowPeer === peer) return
        isWrappedSecondRow = isSecondRow
        wrappedGradientRowPeer = peer
        if (wrappedGradientEnabled) clearSplitGradientShaders()
    }

    fun setWrappedGradientEnabled(enabled: Boolean) {
        if (wrappedGradientEnabled == enabled) return
        wrappedGradientEnabled = enabled
        clearSplitGradientShaders()
    }

    private fun splitGradientPeerWidth(): Float = splitGradientPeer?.lineWidth
        ?.takeIf { it.isFinite() && it > 0f }
        ?: 0f

    private fun wrappedOtherRowTotalWidth(): Float {
        if (!wrappedGradientEnabled) return 0f
        val otherRow = wrappedGradientRowPeer ?: return 0f
        val otherWidth = otherRow.lineWidth.takeIf { it.isFinite() && it > 0f } ?: 0f
        val otherPeerWidth = otherRow.splitGradientPeerWidth()
        return otherWidth + otherPeerWidth
    }

    internal fun resolveSplitGradientStartX(): Float {
        val peerWidth = splitGradientPeerWidth()
        if (!wrappedGradientEnabled) {
            return if (isRightSplitGradientSide) -peerWidth else 0f
        }
        val otherRowTotal = wrappedOtherRowTotalWidth()
        return when {
            !isWrappedSecondRow && !isRightSplitGradientSide -> 0f
            !isWrappedSecondRow && isRightSplitGradientSide -> -peerWidth
            isWrappedSecondRow && !isRightSplitGradientSide -> -otherRowTotal
            else -> -(otherRowTotal + peerWidth)
        }
    }

    internal fun resolveSplitGradientEndX(localWidth: Float): Float {
        val safeLocal = localWidth.coerceAtLeast(0f)
        val peerWidth = splitGradientPeerWidth()
        if (!wrappedGradientEnabled) {
            return safeLocal + if (isRightSplitGradientSide) 0f else peerWidth
        }
        val otherRowTotal = wrappedOtherRowTotalWidth()
        return when {
            !isWrappedSecondRow && !isRightSplitGradientSide -> safeLocal + peerWidth + otherRowTotal
            !isWrappedSecondRow && isRightSplitGradientSide -> safeLocal + otherRowTotal
            isWrappedSecondRow && !isRightSplitGradientSide -> safeLocal + peerWidth
            else -> safeLocal
        }
    }

    val isPlainText: Boolean get() = activeRenderer === scrollRenderer
    val isWordSync: Boolean get() = activeRenderer !== scrollRenderer
    val isOverflow: Boolean get() = lineWidth > getSpaceGateVirtualWidth()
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
            siblingView?.requestLayout()
            siblingView?.invalidate()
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

    internal val lineState = LineState()
    internal val scrollRenderer = SpaceGateScrollTextRenderer()
    internal val syncRenderer = SpaceGateWordSyncRenderer(this)
    internal val lineTimelineRenderer = LineTimelineRenderer()
    private val countdownRenderer = CountdownDotsRenderer()
    private val amllCountdownRenderer = AmllCountdownDotsRenderer()
    private val animator = Animator()

    internal var activeRenderer: LineRenderer = scrollRenderer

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

    /** See [LyricLineView.keepPlaybackClockRunningWhenHidden]. */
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
            siblingView?.invalidate()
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
        syncRenderer.updateLayout(_model, lineState, getSpaceGateVirtualWidth(), measuredHeight)
        lineTimelineRenderer.updateLayout(
            _model, lineState, getSpaceGateVirtualWidth(), measuredHeight
        )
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
                _model, lineState, getSpaceGateVirtualWidth(), measuredHeight
            )
            requestLayout()
            invalidate()
            siblingView?.invalidate()
            return
        }

        _model = model
        refreshSizes()
        updateColorsIfReady()
        val virtualWidth = getSpaceGateVirtualWidth()
        scrollRenderer.synchronizeTo(
            activeTimeMs = sharedMarqueeActiveTimeMs,
            model = _model,
            state = lineState,
            viewWidth = virtualWidth
        )
        if (playbackActive && scrollUnlocked && scrollRenderer.isPlaying) {
            animator.startIfNeeded()
        }
        requestLayout()
        invalidate()
        siblingView?.invalidate()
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

        configuredFadingEdgeLength = if (spaceGateEnabled) 0 else fadingEdge.coerceAtLeast(0)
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
        if (!isRightSide && spaceGateEnabled) return // Slave view delegates animation to Master
        if (isPlainText) {
            if (playbackActive) startScrolling()
        } else {
            activeRenderer.seek(
                _model,
                lineState,
                posMs,
                getSpaceGateVirtualWidth(),
                measuredHeight
            )
            positionSyncClock.record(posMs, System.nanoTime())
            animator.rebaseFrameClock()
            if (activeRenderer.isCountdownDotsRenderer || activeRenderer === lineTimelineRenderer) {
                invalidate()
                siblingView?.invalidate()
            }
            if (playbackActive) {
                animator.startIfNeeded()
            } else {
                animator.stop()
                invalidate()
                siblingView?.invalidate()
            }
        }
    }

    fun updatePosition(posMs: Long, playbackSpeed: Float = 1f) {
        if (isStaticPreview) return
        if (!isRightSide && spaceGateEnabled) return // Slave view delegates animation to Master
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
                    getSpaceGateVirtualWidth(),
                    measuredHeight,
                    playbackSpeed
                )
                positionSyncClock.record(posMs, nowNanos, playbackSpeed)
                if (shouldRebase) {
                    animator.rebaseFrameClock()
                }
                if (activeRenderer.isCountdownDotsRenderer || activeRenderer === lineTimelineRenderer) {
                    invalidate()
                    siblingView?.invalidate()
                }
                if (activeRenderer.isPlaying && !activeRenderer.isFinished) {
                    animator.startIfNeeded()
                }
            } else {
                activeRenderer.seek(
                    _model,
                    lineState,
                    posMs,
                    getSpaceGateVirtualWidth(),
                    measuredHeight
                )
                animator.stop()
                invalidate()
                siblingView?.invalidate()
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
                siblingView?.takeIf { it.isShown }?.invalidate()
            }
            (activeRenderer as? SpaceGateWordSyncRenderer)?.let { renderer ->
                renderer.freeze(_model, lineState, getSpaceGateVirtualWidth())
                if (isShown) invalidate()
                siblingView?.takeIf { it.isShown }?.invalidate()
            }
            (activeRenderer as? LineTimelineRenderer)?.let { renderer ->
                renderer.freeze(_model, lineState, getSpaceGateVirtualWidth())
                if (isShown) invalidate()
                siblingView?.takeIf { it.isShown }?.invalidate()
            }
            if (activeRenderer.isCountdownDotsRenderer) {
                activeRenderer.freezeCountdownDots()
                if (isShown) invalidate()
                siblingView?.takeIf { it.isShown }?.invalidate()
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
        splitGradientPeer?.onSplitGradientGeometryChanged()
        if (wrappedGradientEnabled) {
            wrappedGradientRowPeer?.onSplitGradientGeometryChanged()
            wrappedGradientRowPeer?.splitGradientPeer?.onSplitGradientGeometryChanged()
        }
        updateFadingEdgeEnabled()
    }

    private fun updateFadingEdgeEnabled() {
        val enabled = !spaceGateEnabled && configuredFadingEdgeLength > 0 && isOverflow
        if (isHorizontalFadingEdgeEnabled != enabled) {
            isHorizontalFadingEdgeEnabled = enabled
        }
    }

    fun relayout() {
        when (activeRenderer) {
            syncRenderer -> syncRenderer.updateLayout(
                _model,
                lineState,
                getSpaceGateVirtualWidth(),
                measuredHeight
            )
            lineTimelineRenderer -> lineTimelineRenderer.updateLayout(
                _model,
                lineState,
                getSpaceGateVirtualWidth(),
                measuredHeight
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
        crossIslandOverflow = null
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
        if (!spaceGateEnabled) {
            val peer = splitGradientPeer
            if (peer != null) {
                val master = if (isRightSplitGradientSide) this else peer
                val masterScrollX = master.resolveCrossIslandScrollX()
                if (crossIslandOverflow != null || masterScrollX > 0f) {
                    drawCrossIslandOverflow(canvas, peer, master, masterScrollX)
                    return
                }
            }
            drawWithinFadingEdges(canvas, lineWidth, drawingClipBounds) {
                activeRenderer.draw(canvas, _model, textPaint, lineState, measuredWidth, measuredHeight)
            }
            return
        }

        val master = if (isRightSide) this else siblingView
        if (master == null) {
            activeRenderer.draw(canvas, _model, textPaint, lineState, measuredWidth, measuredHeight)
            return
        }

        val sibling = siblingView
        val (leftView, rightView) = if (isRightSide) {
            Pair(sibling ?: this, this)
        } else {
            Pair(this, sibling ?: this)
        }

        val virtualWidth = leftView.width + rightView.width
        val translationX = if (isRightSide) -leftView.width.toFloat() else 0f

        // Slave View copies Master View's drawing offset and renderer progress state
        if (!isRightSide) {
            this.lineState.scrollOffset = master.lineState.scrollOffset
            this.lineState.isScrollFinished = master.lineState.isScrollFinished
            val myRenderer = this.activeRenderer
            val masterRenderer = master.activeRenderer
            if (myRenderer is SpaceGateWordSyncRenderer && masterRenderer is SpaceGateWordSyncRenderer) {
                myRenderer.syncFrom(masterRenderer)
            } else if (myRenderer is SpaceGateScrollTextRenderer && masterRenderer is SpaceGateScrollTextRenderer) {
                myRenderer.syncFrom(masterRenderer)
            } else if (myRenderer is LineTimelineRenderer && masterRenderer is LineTimelineRenderer) {
                myRenderer.syncFrom(masterRenderer)
            } else if (myRenderer.isCountdownDotsRenderer && masterRenderer.isCountdownDotsRenderer) {
                myRenderer.syncCountdownDotsFrom(masterRenderer)
            }
        }

        canvas.withSave {
            translate(translationX, 0f)
            activeRenderer.draw(canvas, _model, textPaint, lineState, virtualWidth, measuredHeight)
        }

        // If we are Master, request Slave View to redraw in the next frame callback
        if (isRightSide) {
            sibling?.postInvalidateOnAnimation()
        }
    }

    private fun resolveCrossIslandScrollX(): Float = when {
        isPlainText -> scrollRenderer.scrollProgress.coerceAtLeast(0f)
        else -> (-lineState.scrollOffset).coerceAtLeast(0f)
    }

    private fun resolveLeftTrailingGap(leftSlotWidth: Float): Float {
        val leftTextWidth = crossIslandOverflow?.safeLeftWidthPx
            ?.takeIf { it.isFinite() && it > 0f }
            ?: lineWidth
        val totalGap = (leftSlotWidth - leftTextWidth).coerceAtLeast(0f)
        return when {
            rightIfPossible -> 0f
            centerIfPossible -> totalGap / 2f
            else -> totalGap
        }
    }

    private fun drawCrossIslandOverflow(
        canvas: Canvas,
        peer: SpaceGateLyricLineView,
        master: SpaceGateLyricLineView,
        scrollX: Float
    ) {
        val leftView = if (isRightSplitGradientSide) peer else this
        val viewWidth = measuredWidth.toFloat()
        val leftSlotWidth = leftView.width.toFloat()
            .takeIf { it > 0f }
            ?: crossIslandOverflow?.dividerX
            ?: viewWidth

        if (!isRightSplitGradientSide) {
            // Left slot:
            // Wait until the right slot's entering text closes the trailing blank space at the
            // end of the left slot's text, then push both segments left together with zero gap.
            val trailingGap = resolveLeftTrailingGap(leftSlotWidth)
            val leftPartX = -(scrollX - trailingGap).coerceAtLeast(0f)
            val leftFadingActive = !spaceGateEnabled && configuredFadingEdgeLength > 0 &&
                    (scrollX > 0f || isOverflow)
            if (isHorizontalFadingEdgeEnabled != leftFadingActive) {
                isHorizontalFadingEdgeEnabled = leftFadingActive
            }

            drawWithinFadingEdges(canvas, lineWidth + master.lineWidth, drawingClipBounds) {
                canvas.withSave {
                    clipRect(0f, 0f, viewWidth, measuredHeight.toFloat())
                    if (leftPartX + leftSlotWidth > 0f && leftPartX < viewWidth) {
                        canvas.withSave {
                            translate(leftPartX, 0f)
                            activeRenderer.draw(
                                canvas,
                                _model,
                                textPaint,
                                lineState,
                                measuredWidth,
                                measuredHeight
                            )
                        }
                    }
                    if (scrollX > 0f) {
                        canvas.withSave {
                            translate(leftSlotWidth, 0f)
                            val masterRenderer = master.activeRenderer
                            if (masterRenderer is SpaceGateWordSyncRenderer) {
                                // Keep the left slot's visible window [-leftSlotWidth, 0] active so
                                // words that already scrolled past master's left edge stay rendered
                                // with word highlight, reveal, and character motion intact.
                                masterRenderer.drawWithWindow(
                                    canvas = canvas,
                                    model = master._model,
                                    paint = master.textPaint,
                                    state = master.lineState,
                                    viewWidth = master.measuredWidth,
                                    viewHeight = master.measuredHeight,
                                    visibleWindowLeftOffset = -leftSlotWidth
                                )
                            } else {
                                masterRenderer.draw(
                                    canvas,
                                    master._model,
                                    master.textPaint,
                                    master.lineState,
                                    master.measuredWidth,
                                    master.measuredHeight
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Right slot (master): draw normally with its own renderer and scroll state.
            drawWithinFadingEdges(canvas, lineWidth, drawingClipBounds) {
                activeRenderer.draw(canvas, _model, textPaint, lineState, measuredWidth, measuredHeight)
            }
            if (scrollX > 0f || master.isPlaying) {
                peer.postInvalidateOnAnimation()
            }
        }
    }

    private fun getSpaceGateVirtualWidth(): Int {
        if (!spaceGateEnabled) return measuredWidth
        if (!isRightSide && siblingView == null) return measuredWidth

        val sibling = siblingView
        val (leftView, rightView) = if (isRightSide) {
            Pair(sibling ?: this, this)
        } else {
            Pair(this, sibling ?: this)
        }

        val virtualWidth = leftView.width + rightView.width
        return maxOf(measuredWidth, virtualWidth)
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

    /** Applies one canonical media-time sample without carrying local correction error. */
    internal fun synchronizePosition(
        posMs: Long,
        playbackSpeed: Float = 1f,
        activeTimeMs: Long = posMs
    ) {
        if (isStaticPreview) return
        if (!isRightSide && spaceGateEnabled) return
        if (!isWordSync) {
            sharedMarqueeActiveTimeMs =
                activeTimeMs.coerceAtLeast(sharedMarqueeOriginActiveTimeMs) -
                        sharedMarqueeOriginActiveTimeMs
            lastSharedMarqueeSyncNanos = System.nanoTime()
            val virtualWidth = getSpaceGateVirtualWidth()
            if (sharedMarqueeClockEnabled && virtualWidth > 0) {
                // Anchor the marquee offset synchronously even before scrollUnlocked/startScrolling
                // so FakeView and RealView never flash at offset 0 on their first visible frame.
                scrollRenderer.synchronizeTo(
                    activeTimeMs = sharedMarqueeActiveTimeMs,
                    model = _model,
                    state = lineState,
                    viewWidth = virtualWidth
                )
            }
            if (playbackActive) startScrolling()
            synchronizeSharedMarquee()
            if (sharedMarqueeClockEnabled && isShown && !animator.isRunning) {
                invalidate()
                siblingView?.takeIf { it.isShown }?.invalidate()
            }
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

        val virtualWidth = getSpaceGateVirtualWidth()
        activeRenderer.seek(_model, lineState, posMs, virtualWidth, measuredHeight)
        positionSyncClock.record(posMs, nowNanos, playbackSpeed)
        if (playbackActive) {
            activeRenderer.update(
                _model,
                lineState,
                posMs,
                virtualWidth,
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
        if (isShown && !animator.isRunning) {
            invalidate()
            siblingView?.takeIf { it.isShown }?.invalidate()
        }
    }

    override fun getLeftFadingEdgeStrength(): Float {
        if (!spaceGateEnabled && !isRightSplitGradientSide) {
            val master = splitGradientPeer
            if (master != null && horizontalFadingEdgeLength > 0) {
                val masterScrollX = master.resolveCrossIslandScrollX()
                if (masterScrollX > 0f) {
                    val leftSlotWidth = width.toFloat().coerceAtLeast(crossIslandOverflow?.dividerX ?: 0f)
                    val trailingGap = resolveLeftTrailingGap(leftSlotWidth)
                    val leftPushOffset = (masterScrollX - trailingGap).coerceAtLeast(0f)
                    return if (leftPushOffset <= 0f) {
                        0f
                    } else {
                        (leftPushOffset / horizontalFadingEdgeLength.toFloat()).coerceIn(0f, 1f)
                    }
                }
            }
        }
        val vw = getSpaceGateVirtualWidth()
        if (lineWidth <= vw || horizontalFadingEdgeLength <= 0) return 0f
        val edgeL = horizontalFadingEdgeLength.toFloat()

        val offsetInUnit = if (isPlainText) {
            scrollRenderer.scrollProgress
        } else {
            -lineState.scrollOffset
        }

        if (offsetInUnit <= 0f) return 0f
        if (isPlainText && offsetInUnit > lineWidth) return 0f
        return (offsetInUnit / edgeL).coerceIn(0f, 1f)
    }

    override fun getRightFadingEdgeStrength(): Float {
        if (!spaceGateEnabled && !isRightSplitGradientSide) {
            val master = splitGradientPeer
            if (master != null && horizontalFadingEdgeLength > 0) {
                val masterScrollX = master.resolveCrossIslandScrollX()
                if (masterScrollX > 0f) {
                    val edgeL = horizontalFadingEdgeLength.toFloat()
                    val masterTailInLeft = master.lineWidth - masterScrollX
                    return when {
                        masterTailInLeft <= 0f -> 0f
                        masterScrollX < edgeL -> (masterScrollX / edgeL).coerceIn(0f, 1f)
                        masterTailInLeft < edgeL -> (masterTailInLeft / edgeL).coerceIn(0f, 1f)
                        else -> 1f
                    }
                }
            }
        }
        val vw = getSpaceGateVirtualWidth()
        if (lineWidth <= vw || horizontalFadingEdgeLength <= 0) return 0f
        val viewW = vw.toFloat()
        val edgeL = horizontalFadingEdgeLength.toFloat()

        if (isPlainText) {
            if (lineState.isScrollFinished) {
                val remaining = lineWidth + lineState.scrollOffset - viewW
                return (remaining / edgeL).coerceIn(0f, 1f)
            }
            val offsetInUnit = scrollRenderer.scrollProgress
            val primaryRightEdge = lineWidth - offsetInUnit
            val ghostLeftEdge = primaryRightEdge + ghostSpacing
            return if (primaryRightEdge < viewW && ghostLeftEdge > viewW) 0f else 1.0f
        } else {
            if (isFinished) return 0f
        }

        val remaining = lineWidth + lineState.scrollOffset - viewW
        return (remaining / edgeL).coerceIn(0f, 1f)
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val charMotionPadding = ceil(syncRenderer.motionBottomPadding(_model)).toInt()
        val textHeight = (textPaint.descent() - textPaint.ascent()).toInt() + charMotionPadding
        setMeasuredDimension(w, resolveSize(textHeight, hSpec))
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) {
            val pausedAt = hiddenSinceNanos
            hiddenSinceNanos = 0L
            if (playbackActive && keepPlaybackClockRunningWhenHidden && pausedAt > 0L) {
                val virtualWidth = getSpaceGateVirtualWidth()
                if (sharedMarqueeClockEnabled && !isWordSync && virtualWidth > 0) {
                    val elapsedMs = if (lastSharedMarqueeSyncNanos > 0L) {
                        (System.nanoTime() - lastSharedMarqueeSyncNanos).coerceAtLeast(0L) / 1_000_000L
                    } else {
                        0L
                    }
                    scrollRenderer.synchronizeTo(
                        activeTimeMs = sharedMarqueeActiveTimeMs + elapsedMs,
                        model = _model,
                        state = lineState,
                        viewWidth = virtualWidth
                    )
                    invalidate()
                    siblingView?.takeIf { it.isShown }?.invalidate()
                } else if (activeRenderer.isPlaying) {
                    val elapsedNanos = (System.nanoTime() - pausedAt).coerceAtLeast(0L)
                    if (elapsedNanos > 0L && activeRenderer.step(elapsedNanos, _model, lineState, virtualWidth)) {
                        invalidate()
                        siblingView?.takeIf { it.isShown }?.invalidate()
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
        if (!isRightSide && spaceGateEnabled) return // Slave delegates animation
        if (!playbackActive || isStaticPreview || !isPlainText || !scrollUnlocked || scrollStarted) return
        scrollStarted = true
        if (sharedMarqueeClockEnabled) {
            if (!isOverflow) return
            val virtualWidth = getSpaceGateVirtualWidth()
            if (virtualWidth > 0) {
                val elapsedMs = if (lastSharedMarqueeSyncNanos > 0L) {
                    (System.nanoTime() - lastSharedMarqueeSyncNanos).coerceAtLeast(0L) / 1_000_000L
                } else {
                    0L
                }
                scrollRenderer.synchronizeTo(
                    activeTimeMs = sharedMarqueeActiveTimeMs + elapsedMs,
                    model = _model,
                    state = lineState,
                    viewWidth = virtualWidth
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
                    viewWidth = getSpaceGateVirtualWidth()
                )
            } else {
                scrollRenderer.update(
                    _model,
                    lineState,
                    0,
                    getSpaceGateVirtualWidth(),
                    measuredHeight,
                    1f
                )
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
            viewWidth = getSpaceGateVirtualWidth()
        )
        if (playbackActive && scrollRenderer.isPlaying) {
            animator.startIfNeeded()
        } else {
            animator.stop()
        }
        if (isShown) invalidate()
        siblingView?.takeIf { it.isShown }?.invalidate()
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

    private var rainbowShader: Shader? = null
    private var rainbowShaderHash = 0
    private var rainbowShaderStartX = Float.NaN
    private var rainbowShaderEndX = Float.NaN

    private fun makeRainbowShader(colors: IntArray): Shader {
        val hash = colors.contentHashCode()
        val startX = resolveSplitGradientStartX()
        val endX = resolveSplitGradientEndX(lineWidth)
        if (rainbowShader != null && rainbowShaderHash == hash &&
            rainbowShaderStartX == startX && rainbowShaderEndX == endX
        ) {
            return rainbowShader!!
        }
        rainbowShader = LyricGradientShader.create(startX, endX, colors)
        rainbowShaderHash = hash
        rainbowShaderStartX = startX
        rainbowShaderEndX = endX
        return rainbowShader!!
    }

    private fun clearSplitGradientShaders() {
        rainbowShader = null
        rainbowShaderStartX = Float.NaN
        rainbowShaderEndX = Float.NaN
        syncRenderer.clearGradientShaderCache()
        updatePlainTextColors()
        invalidate()
    }

    private fun onSplitGradientGeometryChanged() {
        clearSplitGradientShaders()
    }

    private inner class Animator : Choreographer.FrameCallback {
        private var running = false
        private val frameClock = FrameDeltaTracker()

        val isRunning: Boolean
            get() = running

        fun startIfNeeded() {
            if (!isRightSide && spaceGateEnabled) return // Slave doesn't run frame callback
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

            val virtualWidth = getSpaceGateVirtualWidth()
            val deltaNanos = frameClock.deltaNanos(frameTimeNanos)

            val renderer = activeRenderer
            val changed = renderer.step(deltaNanos, _model, lineState, virtualWidth)
            if (changed && isShown) {
                postInvalidateOnAnimation()
                siblingView?.takeIf { it.isShown }?.postInvalidateOnAnimation()
                splitGradientPeer?.takeIf { it.isShown }?.postInvalidateOnAnimation()
            }

            if (running && renderer.isPlaying) {
                postNextFrame()
            } else {
                running = false
                frameClock.reset()
            }
        }
    }

}


