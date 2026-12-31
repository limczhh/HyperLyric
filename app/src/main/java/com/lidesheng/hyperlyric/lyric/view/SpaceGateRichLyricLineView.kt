/*
 * Copyright 2026 Proify, Tomakino
 * Licensed under the Apache License, Version 2.0
 * http://www.apache.org/licenses/LICENSE-2.0
 */

package com.lidesheng.hyperlyric.lyric.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.core.graphics.withScale
import androidx.core.view.forEach
import com.lidesheng.hyperlyric.lyric.policy.LyricSecondaryContent
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_AUTO_WRAP
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_DIVIDER_X
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_LYRIC_FRAGMENT
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_OVERFLOW
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_SAFE_LEFT_WIDTH_PX
import com.lidesheng.hyperlyric.lyric.policy.METADATA_SPLIT_SECONDARY_PLACEHOLDER
import com.lidesheng.hyperlyric.lyric.model.LyricMetadata
import com.lidesheng.hyperlyric.lyric.model.LyricLine
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.view.line.SpaceGateLyricLineView
import com.lidesheng.hyperlyric.lyric.view.animation.LyricSwitchAnimator

internal fun splitLyricRightAlignment(
    metadata: LyricMetadata?,
    centeredLeftSlot: Boolean,
    defaultRight: Boolean
): Boolean = defaultRight ||
        (centeredLeftSlot && metadata?.getBoolean(METADATA_SPLIT_LYRIC_FRAGMENT) == true)

@SuppressLint("ViewConstructor")
class SpaceGateRichLyricLineView(
    context: Context,
    var displayTranslation: Boolean = true,
    var enableRelativeProgress: Boolean = false,
    var enableRelativeProgressHighlight: Boolean = false,
    var displayRoma: Boolean = true,
    var displayBackgroundVocal: Boolean = true,
    var secondaryContentOrder: List<LyricSecondaryContent> = LyricSecondaryContent.DEFAULT_ORDER
) : LinearLayout(context), UpdatableColor {

    val main = SpaceGateLyricLineView(context)
    val secondary = SpaceGateLyricLineView(context).apply { visibleIfChanged = false }

    var alwaysShowSecondary = false

    var renderScale = 1.0f
        private set

    var multiLineScale = 1.0f
        private set

    private val assembler = LyricLineAssembler(
        displayTranslation = displayTranslation,
        displayRoma = displayRoma,
        displayBackgroundVocal = displayBackgroundVocal,
        enableRelativeProgress = enableRelativeProgress,
        enableRelativeHighlight = enableRelativeProgressHighlight,
        secondaryContentOrder = secondaryContentOrder
    )
    private var displayLineByLine = false
    private var centeredLeftSlot = false
    private var defaultRightAlignment = false

    private var pendingMainLineWillApply: ((Float) -> Boolean)? = null
    private var pendingMainLineApplied: (() -> Unit)? = null
    private var pendingMainLineCancelled: (() -> Unit)? = null
    private var requestMarquee = false
    private var lastPosition: Long = Long.MIN_VALUE
    private var lastPlaybackSpeed = Float.NaN

    var rawLine: IRichLyricLine? = null
    var rawSecondaryLine: IRichLyricLine? = null
    private var currentMainText: String? = null
    private var secondaryIsNextLinePreview = false
    private class IncomingPreviewOverlay(
        val text: String,
        val paint: TextPaint,
        val baseAlpha: Int,
        val startX: Float,
        val baselineY: Float,
        var translationY: Float,
        var alpha: Float
    )

    private var nextLineTransitionRunning = false
    private var incomingPreview: IncomingPreviewOverlay? = null

    var line: IRichLyricLine?
        get() = rawLine
        set(value) {
            setLineInternal(value, null, null, null, null)
        }

    fun setLineWithCallbacks(
        value: IRichLyricLine?,
        onMainLineWillApply: ((Float) -> Boolean)? = null,
        onMainLineApplied: (() -> Unit)? = null,
        onMainLineCancelled: (() -> Unit)? = null,
        secondaryLine: IRichLyricLine? = null
    ) {
        setLineInternal(
            value,
            onMainLineWillApply,
            onMainLineApplied,
            onMainLineCancelled,
            secondaryLine
        )
    }

    internal fun setMetadataLine(
        value: IRichLyricLine?,
        secondaryLine: IRichLyricLine? = null,
        preserveMarquee: Boolean = false
    ) {
        setLineInternal(
            value,
            null,
            null,
            null,
            secondaryLine,
            preserveMarquee = preserveMarquee
        )
    }

    fun updateMetadataLine(
        value: IRichLyricLine?,
        secondaryLine: IRichLyricLine? = null
    ) {
        setMetadataLine(value, secondaryLine, preserveMarquee = true)
    }

    private fun setLineInternal(
        value: IRichLyricLine?,
        onMainLineWillApply: ((Float) -> Boolean)?,
        onMainLineApplied: (() -> Unit)?,
        onMainLineCancelled: (() -> Unit)?,
        secondaryLine: IRichLyricLine?,
        preserveMarquee: Boolean = false
    ) {
        cancelNextLinePromotion()
        val cancellation = pendingMainLineCancelled
        pendingMainLineWillApply = null
        pendingMainLineApplied = null
        pendingMainLineCancelled = null
        preflightReadyGeneration = -1
        cancellation?.invoke()

        lineGeneration++
        pendingMainLineWillApply = onMainLineWillApply
        pendingMainLineApplied = onMainLineApplied
        pendingMainLineCancelled = onMainLineCancelled
        rawLine = value
        rawSecondaryLine = secondaryLine
        if (!preserveMarquee) {
            lastPosition = Long.MIN_VALUE
            lastPlaybackSpeed = Float.NaN
            requestMarquee = false
        }
        refreshLines(preserveMarquee = preserveMarquee)
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        clipChildren = false
        addView(main, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(secondary, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        main.setWrappedGradientPeer(isSecondRow = false, peer = secondary)
        secondary.setWrappedGradientPeer(isSecondRow = true, peer = main)
        updateLayoutTransitionX()
    }

    fun setSpaceGateConfig(isRightSide: Boolean, sibling: SpaceGateRichLyricLineView?) {
        main.isRightSide = isRightSide
        main.siblingView = sibling?.main
        secondary.isRightSide = isRightSide
        secondary.siblingView = sibling?.secondary
    }

    fun setSplitGradientConfig(isRightSide: Boolean, sibling: SpaceGateRichLyricLineView?) {
        main.setSplitGradientPeer(isRightSide, sibling?.main)
        secondary.setSplitGradientPeer(isRightSide, sibling?.secondary)
    }

    fun reset() {
        resetTransitionAnimations()
        mainContent.clear()
        secondaryContent.clear()
        line = null
        renderScale = 1.0f
        lastPosition = Long.MIN_VALUE
        lastPlaybackSpeed = Float.NaN
        currentMainText = null
        rawSecondaryLine = null
        secondaryIsNextLinePreview = false
        alwaysShowSecondary = false
        refreshLines()
    }

    fun setTransitionConfig(config: String?) {
        updateLayoutTransitionX(config)
    }

    fun notifyLineChanged() = refreshLines()

    fun seekTo(position: Long) {
        main.seekTo(position)
        secondary.seekTo(position)
    }

    fun setPosition(position: Long, playbackSpeed: Float = 1f) {
        val resolvedSpeed = if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            playbackSpeed
        } else {
            1f
        }
        if (lastPosition == position && lastPlaybackSpeed == resolvedSpeed) return
        lastPosition = position
        lastPlaybackSpeed = resolvedSpeed
        main.updatePosition(position, resolvedSpeed)
        secondary.updatePosition(position, resolvedSpeed)
    }

    internal fun synchronizePosition(
        position: Long,
        playbackSpeed: Float = 1f,
        activeTimeMs: Long = position,
        onlyChangedRows: Boolean = false
    ) {
        val resolvedSpeed = if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            playbackSpeed
        } else {
            1f
        }
        lastPosition = position
        lastPlaybackSpeed = resolvedSpeed
        if (!onlyChangedRows || mainNeedsSynchronization) {
            main.synchronizePosition(position, resolvedSpeed, activeTimeMs)
            mainNeedsSynchronization = false
        } else {
            main.updatePosition(position, resolvedSpeed)
        }
        if (!onlyChangedRows || secondaryNeedsSynchronization) {
            secondary.synchronizePosition(position, resolvedSpeed, activeTimeMs)
            secondaryNeedsSynchronization = false
        } else {
            secondary.updatePosition(position, resolvedSpeed)
        }
    }

    fun setPlaybackActive(active: Boolean) {
        main.setPlaybackActive(active)
        secondary.setPlaybackActive(active)
    }

    internal fun keepPlaybackClockRunningWhenHidden(enabled: Boolean) {
        main.keepPlaybackClockRunningWhenHidden = enabled
        secondary.keepPlaybackClockRunningWhenHidden = enabled
    }

    internal fun useSharedMarqueeClock(enabled: Boolean, originActiveTimeMs: Long = 0L) {
        main.useSharedMarqueeClock(enabled, originActiveTimeMs)
        secondary.useSharedMarqueeClock(enabled, originActiveTimeMs)
    }

    fun requestStartMarquee() {
        requestMarquee = true
        main.requestScroll()
        if (!secondaryIsNextLinePreview) secondary.requestScroll()
    }

    fun setMetadataMarqueeConfig(
        speed: Float, initialDelay: Int, loopDelay: Int,
        repeatCount: Int, stopAtEnd: Boolean
    ) {
        listOf(main, secondary).forEach {
            it.setMarqueeSpeed(speed)
            it.setMarqueeInitialDelay(initialDelay)
            it.setMarqueeLoopDelay(loopDelay)
            it.setMarqueeRepeatCount(repeatCount)
            it.setMarqueeStopAtEnd(stopAtEnd)
        }
    }

    fun setStyle(
        style: LyricViewStyle,
        isLeftSplitSide: Boolean = false,
        useSplitAlignment: Boolean = true
    ) {
        displayLineByLine = style.lineDisplay
        main.wordReveal = style.wordReveal
        secondary.wordReveal = style.wordReveal
        main.wordRevealAnimation = style.wordRevealAnimation
        secondary.wordRevealAnimation = style.wordRevealAnimation
        main.wordRevealSpeedRate = style.wordRevealSpeedRate
        secondary.wordRevealSpeedRate = style.wordRevealSpeedRate
        assembler.updateFlags(
            displayTranslation = displayTranslation,
            displayRoma = displayRoma,
            displayBackgroundVocal = displayBackgroundVocal,
            enableRelativeProgress = style.primary.relativeProgress,
            enableRelativeHighlight = style.primary.relativeHighlight,
            displayLineByLine = displayLineByLine,
            secondaryContentOrder = secondaryContentOrder
        )
        enableRelativeProgress = style.primary.relativeProgress
        enableRelativeProgressHighlight = style.primary.relativeHighlight
        multiLineScale = style.scaleMultiLine
        updateScaleForCurrentMode()

        setTransitionConfig(style.transitionConfig)

        // 只有拆分片段以槽位交界线为中心；完整对唱行保留演唱者方向。
        val centerIfPossible = style.centerIfPossible && !useSplitAlignment
        centeredLeftSlot = style.centerIfPossible && useSplitAlignment && isLeftSplitSide
        defaultRightAlignment = if (style.centerIfPossible && useSplitAlignment) {
            false
        } else {
            style.rightIfPossible
        }

        applyLineStyle(
            main,
            style.primary,
            style.highlight,
            style.marquee,
            style.gradient,
            style.fadingEdge,
            style.wordMotion,
            style.wordHighlight,
            centerIfPossible,
            rightAlignment(committedLine?.metadata)
        )
        applyLineStyle(
            secondary,
            style.secondary,
            style.secondaryHighlight ?: style.highlight,
            style.marquee,
            style.gradient,
            style.fadingEdge,
            style.wordMotion,
            style.secondaryWordHighlight ?: style.wordHighlight,
            centerIfPossible,
            rightAlignment(committedSecondaryLine?.metadata ?: committedLine?.metadata)
        )
    }

    override fun updateColor(primary: IntArray, background: IntArray, highlight: IntArray) {
        forEach { if (it is UpdatableColor) it.updateColor(primary, background, highlight) }
    }

    fun setMainLyricPlayListener(listener: LyricPlayListener?) {
        main.playListener = listener
    }

    fun setSecondaryLyricPlayListener(listener: LyricPlayListener?) {
        secondary.playListener = listener
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        if (renderScale != 1.0f && renderScale > 0) {
            // Both rows are laid out before the canvas is scaled. Give them the inverse
            // height as well as width so the secondary row is not clipped before drawing.
            val contentWSpec = MeasureSpec.makeMeasureSpec(
                (MeasureSpec.getSize(wSpec) / renderScale).toInt(), MeasureSpec.getMode(wSpec)
            )
            val contentHSpec = MeasureSpec.makeMeasureSpec(
                (MeasureSpec.getSize(hSpec) / renderScale).toInt(), MeasureSpec.getMode(hSpec)
            )
            super.onMeasure(contentWSpec, contentHSpec)
            setMeasuredDimension(
                resolveSize(kotlin.math.ceil(measuredWidth * renderScale).toInt(), wSpec),
                resolveSize(kotlin.math.ceil(measuredHeight * renderScale).toInt(), hSpec)
            )
        } else {
            super.onMeasure(wSpec, hSpec)
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (renderScale != 1.0f) {
            canvas.withScale(renderScale, renderScale, 0f, height / 2f) {
                super.dispatchDraw(this)
                drawIncomingPreview(this)
            }
        } else {
            super.dispatchDraw(canvas)
            drawIncomingPreview(canvas)
        }
    }

    private fun drawIncomingPreview(canvas: Canvas) {
        val overlay = incomingPreview ?: return
        if (overlay.alpha <= 0f) return
        val saveCount = canvas.save()
        canvas.clipRect(
            secondary.left.toFloat(),
            0f,
            secondary.right.toFloat(),
            height.toFloat() / renderScale.coerceAtLeast(0.01f) + overlay.translationY + secondary.height
        )
        canvas.translate(
            secondary.left + overlay.startX,
            secondary.top + overlay.translationY
        )
        canvas.drawText(overlay.text, 0f, overlay.baselineY, overlay.paint)
        canvas.restoreToCount(saveCount)
    }

    fun setRenderScale(scale: Float) {
        if (renderScale != scale) {
            renderScale = scale
            requestLayout()
            invalidate()
        }
    }

    private fun updateScaleForCurrentMode(isMultiLine: Boolean = alwaysShowSecondary || secondary.visibleIfChanged) {
        val targetScale = if (isMultiLine) multiLineScale else 1.0f
        setRenderScale(targetScale)
    }

    /**
     * 停掉这块歌词(或它的某一行)上正在跑的换行动画,并把变换复位。
     *
     * 换行预设可能只跑在单行上——对唱的第二行换行时第一行还在唱——只取消整块会漏掉那一行;
     * 而被取消的动画不得留下半截变换,否则复用的投影会停在淡出或位移的中途。
     */
    internal fun resetTransitionAnimations() {
        cancelNextLinePromotion()
        lineGeneration++
        preflightReadyGeneration = -1
        pendingMainLineWillApply = null
        pendingMainLineApplied = null
        val cancellation = pendingMainLineCancelled
        pendingMainLineCancelled = null
        cancellation?.invoke()
        resetAnimationState(this)
        resetAnimationState(main)
        resetAnimationState(secondary)
    }

    private fun resetAnimationState(target: View) {
        LyricSwitchAnimator.cancelAnimation(target)
        target.alpha = 1f
        target.translationX = 0f
        target.translationY = 0f
        target.scaleX = 1f
        target.scaleY = 1f
        target.rotation = 0f
        target.rotationX = 0f
        target.rotationY = 0f
    }

    override fun onDetachedFromWindow() {
        resetTransitionAnimations()
        super.onDetachedFromWindow()
        reset()
    }

    private var oldLine: IRichLyricLine? = null
    private var oldSecondaryLine: IRichLyricLine? = null
    private var lineGeneration = 0
    private var preflightReadyGeneration = -1

    internal val committedLine: IRichLyricLine? get() = oldLine
    internal val committedSecondaryLine: IRichLyricLine? get() = oldSecondaryLine
    internal val isTransitionOrPreflightPending: Boolean
        get() = nextLineTransitionRunning || preflightReadyGeneration == lineGeneration
    private val mainContent = LyricRowContent(main = true)
    private val secondaryContent = LyricRowContent(main = false)
    private var mainNeedsSynchronization = false
    private var secondaryNeedsSynchronization = false

    private fun refreshLines(
        allowNextLinePromotion: Boolean = true,
        bypassIdentityCheck: Boolean = false,
        skipMainLinePreflight: Boolean = false,
        preserveMarquee: Boolean = false
    ) {
        if (nextLineTransitionRunning) return
        if (skipMainLinePreflight) {
            preflightReadyGeneration = -1
        } else if (preflightReadyGeneration == lineGeneration) {
            return
        }
        if (!bypassIdentityCheck && oldLine === line &&
            oldSecondaryLine === rawSecondaryLine && line.isTitleLine()
        ) {
            pendingMainLineWillApply = null
            dispatchMainLineApplied()
            return
        }

        assembler.updateFlags(
            displayTranslation = displayTranslation,
            displayRoma = displayRoma,
            displayBackgroundVocal = displayBackgroundVocal,
            enableRelativeProgress = enableRelativeProgress,
            enableRelativeHighlight = enableRelativeProgressHighlight,
            displayLineByLine = displayLineByLine,
            secondaryContentOrder = secondaryContentOrder
        )
        val mainResult = assembler.buildMain(line)
        val secResult = assembler.buildSecondary(line, rawSecondaryLine)
        val mainContentWidth = main.measureLineWidth(mainResult.line)
        val secondaryContentWidth = secondary.measureLineWidth(secResult.line)
        val hasSecondaryPlaceholder =
            line?.metadata?.getBoolean(METADATA_SPLIT_SECONDARY_PLACEHOLDER) == true
        val effectiveAlwaysShowSecondary = secResult.alwaysShow || hasSecondaryPlaceholder

        if (!skipMainLinePreflight) {
            val onMainLineWillApply = pendingMainLineWillApply
            if (onMainLineWillApply != null) {
                pendingMainLineWillApply = null
                val generation = lineGeneration
                val candidateScale = if (effectiveAlwaysShowSecondary) multiLineScale else 1.0f
                val candidateWidth = maxOf(mainContentWidth, secondaryContentWidth) * candidateScale
                val shouldDefer = onMainLineWillApply.invoke(candidateWidth)
                if (generation != lineGeneration) return
                if (shouldDefer) {
                    preflightReadyGeneration = generation
                    if (isAttachedToWindow) {
                        postOnAnimation {
                            if (generation != lineGeneration || preflightReadyGeneration != generation) {
                                return@postOnAnimation
                            }
                            refreshLines(
                                allowNextLinePromotion = allowNextLinePromotion,
                                bypassIdentityCheck = bypassIdentityCheck,
                                skipMainLinePreflight = true,
                                preserveMarquee = preserveMarquee
                            )
                        }
                    } else {
                        preflightReadyGeneration = -1
                        refreshLines(
                            allowNextLinePromotion = allowNextLinePromotion,
                            bypassIdentityCheck = bypassIdentityCheck,
                            skipMainLinePreflight = true,
                            preserveMarquee = preserveMarquee
                        )
                    }
                    return
                }
            }
        }

        main.rightIfPossible = rightAlignment(line?.metadata)
        val hasMainVisualContent = currentMainText != null || main.model.isCountdownLine()
        val shouldPromote = allowNextLinePromotion &&
                secondaryIsNextLinePreview && secResult.isNextLinePreview &&
                hasMainVisualContent && currentMainText != mainResult.line.text &&
                secondary.model.text == mainResult.line.text &&
                isAttachedToWindow && main.height > 0 && secondary.height > 0
        if (shouldPromote) {
            animateNextLinePromotion(mainResult.line, secResult.line, effectiveAlwaysShowSecondary)
            return
        }

        main.hasSourceWordTiming = mainResult.hasSourceWordTiming
        main.hasSimulatedWordTiming = mainResult.hasSimulatedWordTiming
        val metadata = line?.metadata
        val isAutoWrapGradient = metadata?.getBoolean(METADATA_SPLIT_AUTO_WRAP) == true ||
                rawSecondaryLine?.metadata?.getBoolean(METADATA_SPLIT_AUTO_WRAP) == true
        main.setWrappedGradientEnabled(isAutoWrapGradient)
        secondary.setWrappedGradientEnabled(isAutoWrapGradient)
        main.crossIslandOverflow = if (metadata?.getBoolean(METADATA_SPLIT_OVERFLOW) == true) {
            val safeLeftWidthPx = metadata.getString(METADATA_SPLIT_SAFE_LEFT_WIDTH_PX)?.toFloatOrNull() ?: 0f
            val dividerX = metadata.getString(METADATA_SPLIT_DIVIDER_X)?.toFloatOrNull() ?: 0f
            SpaceGateLyricLineView.CrossIslandOverflowSpec(
                safeLeftWidthPx = safeLeftWidthPx,
                dividerX = dividerX
            )
        } else {
            null
        }
        // 内容没变就不重设:重设会 reset + 重新 seek 渲染器,长行还会重算滚动窗口——另一行换行时
        // 本行会跟着动一下(owner 2026-10-09 真机反馈「第二行会影响第一行」)。
        if (mainContent.changed(mainResult.line, mainResult.isLineTimeline)) {
            mainNeedsSynchronization = true
            if (preserveMarquee) {
                main.setLyricPreservingScroll(mainResult.line, mainResult.isLineTimeline)
            } else {
                main.setLyric(mainResult.line, mainResult.isLineTimeline)
            }
        }
        main.isScrollOnly = mainResult.isScrollOnly
        currentMainText = mainResult.line.text

        alwaysShowSecondary = effectiveAlwaysShowSecondary
        secondaryIsNextLinePreview = secResult.isNextLinePreview
        // Translation and preview render data can replace metadata; use the source row's marker.
        secondary.rightIfPossible = rightAlignment(rawSecondaryLine?.metadata ?: line?.metadata)
        secondary.visibleIfChanged = effectiveAlwaysShowSecondary
        updateScaleForCurrentMode(effectiveAlwaysShowSecondary)
        secondary.isStaticPreview = secResult.isNextLinePreview
        secondary.hasSourceWordTiming = secResult.hasSourceWordTiming
        secondary.hasSimulatedWordTiming = secResult.hasSimulatedWordTiming
        if (secondaryContent.changed(secResult.line, secResult.isLineTimeline)) {
            secondaryNeedsSynchronization = true
            if (preserveMarquee) {
                secondary.setLyricPreservingScroll(secResult.line, secResult.isLineTimeline)
            } else {
                secondary.setLyric(secResult.line, secResult.isLineTimeline)
            }
        }
        secondary.isScrollOnly = if (secResult.isNextLinePreview) false else secResult.isScrollOnly

        // 只有主、副行真正提交后，才把这一行标记为已应用。动态宽度预检可能会在此之前
        // 暂停刷新；过早更新 oldLine 会让后续重入误以为占位符已经显示，从而跳过 setLyric。
        oldLine = line
        oldSecondaryLine = rawSecondaryLine
        if (requestMarquee) requestStartMarquee()
        dispatchMainLineApplied()
    }

    private fun rightAlignment(metadata: LyricMetadata?): Boolean = splitLyricRightAlignment(
        metadata, centeredLeftSlot, defaultRightAlignment
    )

    private fun dispatchMainLineApplied() {
        val callback = pendingMainLineApplied
        pendingMainLineApplied = null
        pendingMainLineCancelled = null
        callback?.invoke()
    }

    private fun applyLineStyle(
        view: SpaceGateLyricLineView, text: TextLook, highlight: Highlight,
        marquee: Marquee, gradient: Boolean, fadingEdge: Int, wordMotion: WordMotion,
        wordHighlight: WordHighlight, centerIfPossible: Boolean, rightIfPossible: Boolean
    ) {
        view.wordMotion = wordMotion
        view.wordHighlight = wordHighlight
        view.configureWith(
            text, highlight, marquee, gradient, fadingEdge,
            centerIfPossible, rightIfPossible
        )
    }

    private fun updateLayoutTransitionX(config: String? = LayoutTransitionX.TRANSITION_CONFIG_SMOOTH) {
        val transition = layoutTransition as? LayoutTransitionX
        if (transition == null) {
            layoutTransition = LayoutTransitionX(config)
        } else {
            transition.configure(config)
        }
    }

    private fun animateNextLinePromotion(
        nextMainLine: LyricLine,
        nextSecondaryLine: LyricLine?,
        showNextSecondary: Boolean
    ) {
        nextLineTransitionRunning = true
        val targetMainWidth = main.measureLineWidth(nextMainLine)
        val targetMainStartX = main.textStartX(nextMainLine.text, nextMainLine.isAlignedRight)
        val geometry = LyricSwitchAnimator.resolveNextLinePromotionGeometry(
            mainLeft = main.left,
            mainTop = main.top,
            mainAvailableWidth = main.measuredWidth.toFloat(),
            mainTextSize = main.textSize,
            mainBaselineInView = main.currentBaselineInView(),
            currentMainTextWidth = main.lineWidth,
            currentMainTextStartX = main.currentTextStartX(),
            currentMainAlignRight = main.model.isAlignedRight || main.rightIfPossible,
            currentMainAlignCenter = main.centerIfPossible,
            targetMainTextWidth = targetMainWidth,
            targetMainTextStartX = targetMainStartX,
            targetMainAlignRight = nextMainLine.isAlignedRight || main.rightIfPossible,
            targetMainAlignCenter = main.centerIfPossible,
            secondaryLeft = secondary.left,
            secondaryTop = secondary.top,
            secondaryTextSize = secondary.textSize,
            secondaryBaselineInView = secondary.currentBaselineInView(),
            secondaryTextWidth = secondary.lineWidth,
            secondaryTextStartX = secondary.currentTextStartX()
        )
        val incomingText = if (showNextSecondary) {
            nextSecondaryLine?.text?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val overlay = incomingText?.let { text ->
            val paint = TextPaint(secondary.textPaint)
            IncomingPreviewOverlay(
                text = text,
                paint = paint,
                baseAlpha = paint.alpha,
                startX = secondary.textStartX(text, nextSecondaryLine?.isAlignedRight == true || rightAlignment(rawSecondaryLine?.metadata ?: line?.metadata)),
                baselineY = secondary.currentBaselineInView(),
                translationY = geometry.incomingStartOffsetY,
                alpha = 0f
            ).also { it.paint.alpha = 0 }
        }
        incomingPreview = overlay
        LyricSwitchAnimator.promoteNextLine(
            main = main,
            secondary = secondary,
            geometry = geometry,
            onIncomingProgress = overlay?.let { target ->
                { translationY, alpha ->
                    target.translationY = translationY
                    target.alpha = alpha
                    target.paint.alpha = (target.baseAlpha * alpha).toInt().coerceIn(0, 255)
                    postInvalidateOnAnimation()
                }
            },
            onCommit = {
                incomingPreview = null
                nextLineTransitionRunning = false
                refreshLines(allowNextLinePromotion = false, bypassIdentityCheck = true)
            }
        )
    }

    private fun cancelNextLinePromotion() {
        val hadOverlay = incomingPreview != null
        incomingPreview = null
        nextLineTransitionRunning = false
        LyricSwitchAnimator.cancelAnimation(main)
        LyricSwitchAnimator.cancelAnimation(secondary)
        if (hadOverlay) invalidate()
    }
}


