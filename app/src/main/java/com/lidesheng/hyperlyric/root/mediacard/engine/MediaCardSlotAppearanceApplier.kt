// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.res.ColorStateList
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RuntimeShader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPlan
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutRequest
import com.lidesheng.hyperlyric.common.media.layout.MediaSlotFrame
import com.lidesheng.hyperlyric.common.media.progress.SquigglySeekBar
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 媒体卡片布局引擎的视觉外观应用层：
 * 负责文本指标/字体缓存、封面圆角、图标着色、进度条样式、Lottie 声波及动作按钮缩放。
 * 所有高频路径严格按 Tag diff 跳过冗余更新，避免在 `onMeasure` 中触发高频反射、磁盘/IPC 读取或二次 relayout。
 */
internal object MediaCardSlotAppearanceApplier {
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()

    fun clearCaches() {
        typefaceCache.clear()
    }

    fun applyTextMetrics(slots: ViewSlots, plan: MediaCardLayoutPlan, backgroundIsDark: Boolean) {
        applySingleTextMetric(slots.title, plan.title, resetHorizontalPadding = false, backgroundIsDark = backgroundIsDark)
        applySingleTextMetric(slots.artist, plan.artist, resetHorizontalPadding = false, backgroundIsDark = backgroundIsDark)
        applySingleTextMetric(slots.elapsedTime, plan.elapsedTime, resetHorizontalPadding = true, backgroundIsDark = backgroundIsDark)
        applySingleTextMetric(slots.totalTime, plan.totalTime, resetHorizontalPadding = true, backgroundIsDark = backgroundIsDark)
        applySingleTextMetric(slots.miuiAppName, plan.miuiAppName, resetHorizontalPadding = false, backgroundIsDark = backgroundIsDark)
    }

    fun applySingleTextMetric(
        view: TextView?,
        frame: MediaSlotFrame,
        resetHorizontalPadding: Boolean,
        backgroundIsDark: Boolean,
    ) {
        view ?: return
        val targetSize = frame.textSizePx
        if (targetSize != null && targetSize > 1f && abs(view.textSize - targetSize) > 0.25f) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_PX, targetSize)
        }
        frame.gravity?.let { g ->
            if (view.gravity != g) view.gravity = g
        }
        if (resetHorizontalPadding) {
            if (view.minEms != 0) view.minEms = 0
            if (view.paddingLeft != 0 || view.paddingRight != 0) {
                view.setPadding(0, view.paddingTop, 0, view.paddingBottom)
            }
        }

        if (abs(view.alpha - frame.alpha) > 0.005f) {
            view.alpha = frame.alpha
        }

        val customColor = frame.resolvedTintColor(backgroundIsDark)
        if (customColor != null) {
            view.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
            if (view.currentTextColor != customColor) {
                view.setTextColor(customColor)
            }
        } else if (view.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) == true) {
            view.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        }

        val tfKey = "${frame.fontFamily}#${frame.fontWeight}"
        val appliedKey = view.getTag(MediaCardLayoutTags.CUSTOM_TYPEFACE_KEY) as? String
        if (frame.fontFamily.isNotEmpty() || frame.fontWeight > 0) {
            if (appliedKey != tfKey) {
                val resolved = resolveCachedTypeface(frame.fontFamily, frame.fontWeight)
                if (resolved != null) {
                    view.typeface = resolved
                    view.setTag(MediaCardLayoutTags.CUSTOM_TYPEFACE_KEY, tfKey)
                }
            }
        } else if (appliedKey != null) {
            view.typeface = Typeface.DEFAULT
            view.setTag(MediaCardLayoutTags.CUSTOM_TYPEFACE_KEY, null)
        }

        when (frame.marquee) {
            true -> {
                if (view.ellipsize != TextUtils.TruncateAt.MARQUEE) {
                    view.isSingleLine = true
                    view.ellipsize = TextUtils.TruncateAt.MARQUEE
                    view.marqueeRepeatLimit = -1
                    view.setHorizontallyScrolling(true)
                }
                if (!view.isSelected) view.isSelected = true
            }
            false -> {
                if (view.ellipsize != TextUtils.TruncateAt.END) {
                    view.isSingleLine = true
                    view.ellipsize = TextUtils.TruncateAt.END
                }
                if (view.isSelected) view.isSelected = false
            }
            null -> Unit
        }
    }

    /**
     * 远程字体加载失败时不把回退 `Typeface.DEFAULT` 永久写入缓存，确保远端文件补同步后可自动恢复。
     */
    private fun resolveCachedTypeface(family: String, weight: Int): Typeface? {
        val key = "$family#$weight"
        typefaceCache[key]?.let { return it }

        val isRemote = CustomFontStore.isRemoteToken(family)
        val base = if (family.isNotEmpty()) {
            CustomFontStore.loadTypefaceRemote(HookRuntimeContext.module, family)
                ?: if (isRemote) {
                    return null
                } else {
                    when (family.lowercase()) {
                        "sans-serif" -> Typeface.SANS_SERIF
                        "serif" -> Typeface.SERIF
                        "monospace" -> Typeface.MONOSPACE
                        "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
                        else -> Typeface.DEFAULT
                    }
                }
        } else {
            Typeface.DEFAULT
        }
        val built = if (weight > 0) {
            Typeface.create(base, weight.coerceIn(100, 900), false)
        } else {
            base
        }
        typefaceCache[key] = built
        return built
    }

    fun applyCustomCoverRadius(
        slots: ViewSlots,
        plan: MediaCardLayoutPlan,
        request: MediaCardLayoutRequest,
    ) {
        val coverStyle = if (request.host == MediaCardHost.ISLAND_EXPANDED) {
            MediaCardRuntimeConfig.current.islandExpanded.coverStyle
        } else {
            MediaCardRuntimeConfig.current.notification.coverStyle
        }
        val isCircle = coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE ||
            coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE
        val albumArt = slots.albumArt ?: return
        val albumImage = slots.albumArtImage ?: return

        if (isCircle) return

        val shouldRestoreDefault = !request.isCustomSpec && abs(request.spec.coverCornerRadius - 10f) < 0.5f
        if (shouldRestoreDefault) {
            if (albumImage.getTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX) != null) {
                val orig = albumImage.getTag(MediaCardLayoutTags.ORIGINAL_OUTLINE_PROVIDER) as? ViewOutlineProvider
                albumImage.outlineProvider = orig ?: ViewOutlineProvider.BACKGROUND
                albumArt.outlineProvider = ViewOutlineProvider.BACKGROUND
                albumImage.invalidateOutline()
                albumArt.invalidateOutline()
                albumImage.setTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX, null)
                albumImage.setTag(MediaCardLayoutTags.APPLIED_COVER_OUTLINE_PROVIDER, null)
            }
            return
        }

        val radiusPx = plan.coverCornerRadiusPx.coerceAtLeast(0f)
        val cached = albumImage.getTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX) as? Float
        val appliedProvider = albumImage.getTag(MediaCardLayoutTags.APPLIED_COVER_OUTLINE_PROVIDER) as? ViewOutlineProvider
        val alreadyIntact = cached != null &&
            abs(cached - radiusPx) < 0.25f &&
            appliedProvider != null &&
            albumImage.outlineProvider === appliedProvider &&
            albumImage.clipToOutline &&
            albumArt.outlineProvider === appliedProvider &&
            !albumArt.clipToOutline
        if (alreadyIntact) return

        if (albumImage.getTag(MediaCardLayoutTags.ORIGINAL_OUTLINE_PROVIDER) == null) {
            albumImage.setTag(MediaCardLayoutTags.ORIGINAL_OUTLINE_PROVIDER, albumImage.outlineProvider)
        }
        val provider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (radiusPx <= 0.5f) {
                    outline.setRect(0, 0, view.width, view.height)
                } else {
                    val maxR = minOf(view.width, view.height) * 0.5f
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx.coerceAtMost(maxR))
                }
            }
        }
        // SystemUI 原生（如 MiuiIslandMediaViewHolder）对 album_art 设了 10dp 圆角 + clipToOutline=true；
        // 同步替换两者 outlineProvider 并关闭 album_art 的 clipToOutline，由 album_art_image 精确裁切，
        // 既能让 0u 直角彻底生效，又不裁切右下角 coverSource 角标。
        albumArt.outlineProvider = provider
        albumArt.clipToOutline = false
        albumImage.outlineProvider = provider
        albumImage.clipToOutline = true
        albumArt.invalidateOutline()
        albumImage.invalidateOutline()
        albumImage.setTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX, radiusPx)
        albumImage.setTag(MediaCardLayoutTags.APPLIED_COVER_OUTLINE_PROVIDER, provider)
    }

    fun syncOneUiIdentityMetrics(seamless: View, plan: MediaCardLayoutPlan) {
        val group = seamless as? ViewGroup ?: return
        for (i in 0 until group.childCount) {
            val row = group.getChildAt(i) as? LinearLayout ?: continue
            if (row.orientation != LinearLayout.HORIZONTAL || row.childCount != 2) continue
            val icon = row.getChildAt(0) as? ImageView ?: continue
            val label = row.getChildAt(1) as? TextView ?: continue
            val iconSize = plan.oneUiIdentityIconSizePx.roundToInt().coerceAtLeast(1)
            val gap = plan.oneUiIdentityGapPx.roundToInt().coerceAtLeast(0)
            (icon.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                if (lp.width != iconSize || lp.height != iconSize) {
                    lp.width = iconSize
                    lp.height = iconSize
                }
            }
            (label.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                if (lp.marginStart != gap) lp.marginStart = gap
            }
            if (abs(label.textSize - plan.oneUiIdentityTextSizePx) > 0.25f) {
                label.setTextSize(TypedValue.COMPLEX_UNIT_PX, plan.oneUiIdentityTextSizePx)
            }
            break
        }
    }

    fun applyProgressBarAppearance(
        progressBar: View,
        frame: MediaSlotFrame,
        plan: MediaCardLayoutPlan,
        backgroundIsDark: Boolean,
    ) {
        if (abs(progressBar.alpha - frame.alpha) > 0.005f) {
            progressBar.alpha = frame.alpha
        }
        val resolvedFg = frame.resolvedTintColor(backgroundIsDark)
        val resolvedBg = frame.resolvedSecondaryColor(backgroundIsDark)

        val viewW = frame.rect.width().coerceAtLeast(1f)
        val viewH = frame.rect.height().coerceAtLeast(1f)
        val targetTrackW = plan.progressTrackWidthPx.takeIf { it > 0f }?.coerceIn(1f, viewW) ?: viewW
        val targetTrackH = plan.progressTrackHeightPx.takeIf { it > 0f }?.coerceIn(1.5f, viewH) ?: (6f * plan.unitPx)
        val hInset = ((viewW - targetTrackW) * 0.5f).coerceAtLeast(0f)

        if (progressBar is SquigglySeekBar) {
            val targetStroke = (targetTrackH * 0.42f).coerceIn(1.5f, targetTrackH)
            if (abs(progressBar.strokeWidth - targetStroke) > 0.25f) {
                progressBar.strokeWidth = targetStroke
            }
            progressBar.trackHorizontalInsetPx = hInset.roundToInt()

            if (resolvedFg != null || resolvedBg != null) {
                val colorKey = "${resolvedFg ?: "n"}#${resolvedBg ?: "n"}"
                if (progressBar.getTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY) != colorKey) {
                    progressBar.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
                    progressBar.setTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY, colorKey)
                    resolvedFg?.let { progressBar.setWaveForegroundColor(it) }
                    resolvedBg?.let { progressBar.setWaveTrackColor(it) }
                }
            } else if (progressBar.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) == true) {
                progressBar.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
                progressBar.setTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY, null)
                progressBar.clearWaveColors()
            }
        } else if (progressBar is SeekBar) {
            applyNativeSeekBarGeometry(progressBar, viewW, viewH, targetTrackW, targetTrackH, hInset)
            applyNativeSeekBarColors(progressBar, resolvedFg, resolvedBg)
        }
    }

    /**
     * 解耦 HyperProgressSeekBar 容器尺寸与轨道自身宽高：
     * - 覆写内部 mProgressPaddingOffset，消除原厂写死的 12dp 水平缩进并精确支持独立轨道宽度；
     * - 辉光 Shader 模式：同步 uTrackPosition（修复原厂写死 19dp 垂直偏心）、uTrackSize、mProgressHeight，
     *   保持 View padding 为 0 让容器高度完整承载头部辉光不裁切；
     * - 普通模式（mDeviceLevel == 0）：同步 mProgressHeight / minHeight / maxHeight 并居中垂直 padding。
     */
    private fun applyNativeSeekBarGeometry(
        seekBar: SeekBar,
        viewW: Float,
        viewH: Float,
        targetTrackW: Float,
        targetTrackH: Float,
        hInset: Float,
    ) {
        val clazz = seekBar.javaClass
        val hInsetInt = hInset.roundToInt().coerceAtLeast(0)
        var trackHInt = targetTrackH.roundToInt().coerceAtLeast(2)
        if (trackHInt % 2 != 0 && trackHInt > 2) trackHInt -= 1

        val paddingOffsetField = ViewSlots.findFieldCached(clazz, "mProgressPaddingOffset")
        paddingOffsetField?.let { f ->
            try {
                if (f.getInt(seekBar) != hInsetInt) f.setInt(seekBar, hInsetInt)
            } catch (_: Throwable) {}
        }
        ViewSlots.findFieldCached(clazz, "mProgressHeight")?.let { f ->
            try {
                if (f.getInt(seekBar) != trackHInt) f.setInt(seekBar, trackHInt)
            } catch (_: Throwable) {}
        }
        ViewSlots.findFieldCached(clazz, "mProgressSeekBarMinHeight")?.let { f ->
            try {
                if (f.getInt(seekBar) != trackHInt) f.setInt(seekBar, trackHInt)
            } catch (_: Throwable) {}
        }
        ViewSlots.findFieldCached(clazz, "mProgressSeekBarMaxHeight")?.let { f ->
            try {
                val maxH = (trackHInt * 2).coerceAtMost(viewH.roundToInt().coerceAtLeast(trackHInt))
                if (f.getInt(seekBar) != maxH) f.setInt(seekBar, maxH)
            } catch (_: Throwable) {}
        }

        val shader = ViewSlots.findFieldCached(clazz, "runtimeShader")?.let { f ->
            try { f.get(seekBar) } catch (_: Throwable) { null }
        }
        if (shader != null) {
            if (seekBar.paddingLeft != 0 || seekBar.paddingTop != 0 || seekBar.paddingRight != 0 || seekBar.paddingBottom != 0) {
                seekBar.setPadding(0, 0, 0, 0)
            }
            val posArr = ViewSlots.findFieldCached(clazz, "uTrackPosition")?.let { f ->
                try { f.get(seekBar) as? FloatArray } catch (_: Throwable) { null }
            }
            val sizeArr = ViewSlots.findFieldCached(clazz, "uTrackSize")?.let { f ->
                try { f.get(seekBar) as? FloatArray } catch (_: Throwable) { null }
            }
            val canvasArr = ViewSlots.findFieldCached(clazz, "uTrackCanvasSize")?.let { f ->
                try { f.get(seekBar) as? FloatArray } catch (_: Throwable) { null }
            }
            posArr?.let {
                if (it.size >= 2) {
                    it[0] = hInset
                    it[1] = viewH * 0.5f
                }
            }
            sizeArr?.let {
                if (it.size >= 2) {
                    it[0] = targetTrackW
                    it[1] = trackHInt.toFloat()
                }
            }
            canvasArr?.let {
                if (it.size >= 2) {
                    it[0] = viewW
                    it[1] = viewH
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader is RuntimeShader) {
                try {
                    posArr?.let { shader.setFloatUniform("uTrackPosition", it) }
                    sizeArr?.let { shader.setFloatUniform("uTrackSize", it) }
                    canvasArr?.let {
                        shader.setFloatUniform("uTrackCanvasSize", it)
                        shader.setFloatUniform("uResolution", it)
                    }
                } catch (_: Throwable) {}
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                if (seekBar.minHeight != trackHInt) seekBar.minHeight = trackHInt
                if (seekBar.maxHeight != trackHInt) seekBar.maxHeight = trackHInt
            }
            val vPad = ((viewH - trackHInt) * 0.5f).roundToInt().coerceAtLeast(0)
            // HyperProgressSeekBar 由 mProgressPaddingOffset 控制水平缩进；普通 SeekBar 降级路径则通过左右 padding 实现居中
            val hPad = if (paddingOffsetField != null) 0 else hInsetInt
            if (seekBar.paddingLeft != hPad || seekBar.paddingTop != vPad || seekBar.paddingRight != hPad || seekBar.paddingBottom != vPad) {
                seekBar.setPadding(hPad, vPad, hPad, vPad)
            }
        }
    }

    private fun applyNativeSeekBarColors(
        seekBar: SeekBar,
        resolvedFg: Int?,
        resolvedBg: Int?,
    ) {
        if (resolvedFg != null || resolvedBg != null) {
            val colorKey = "${resolvedFg ?: "n"}#${resolvedBg ?: "n"}"
            if (seekBar.getTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY) != colorKey) {
                seekBar.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
                seekBar.setTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY, colorKey)
                resolvedFg?.let { fg ->
                    val csl = ColorStateList.valueOf(fg)
                    seekBar.progressTintList = csl
                    seekBar.thumbTintList = csl
                    val filter = PorterDuffColorFilter(fg, PorterDuff.Mode.SRC_IN)
                    ViewSlots.findFieldCached(seekBar.javaClass, "mPaint")?.let { f ->
                        try { (f.get(seekBar) as? Paint)?.colorFilter = filter } catch (_: Throwable) {}
                    }
                    ViewSlots.findFieldCached(seekBar.javaClass, "mProgressDrawable")?.let { f ->
                        try { (f.get(seekBar) as? Drawable)?.colorFilter = filter } catch (_: Throwable) {}
                    }
                }
                resolvedBg?.let { bg ->
                    seekBar.progressBackgroundTintList = ColorStateList.valueOf(bg)
                    val filter = PorterDuffColorFilter(bg, PorterDuff.Mode.SRC_IN)
                    ViewSlots.findFieldCached(seekBar.javaClass, "mBackgroundDrawable")?.let { f ->
                        try { (f.get(seekBar) as? Drawable)?.colorFilter = filter } catch (_: Throwable) {}
                    }
                }
            }
        } else if (seekBar.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) == true) {
            seekBar.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
            seekBar.setTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY, null)
            ViewSlots.findFieldCached(seekBar.javaClass, "mPaint")?.let { f ->
                try { (f.get(seekBar) as? Paint)?.colorFilter = null } catch (_: Throwable) {}
            }
            ViewSlots.findFieldCached(seekBar.javaClass, "mProgressDrawable")?.let { f ->
                try { (f.get(seekBar) as? Drawable)?.colorFilter = null } catch (_: Throwable) {}
            }
            ViewSlots.findFieldCached(seekBar.javaClass, "mBackgroundDrawable")?.let { f ->
                try { (f.get(seekBar) as? Drawable)?.colorFilter = null } catch (_: Throwable) {}
            }
        }
    }

    fun applyIconViewAppearance(
        view: View,
        frame: MediaSlotFrame,
        isCustomSpec: Boolean,
        backgroundIsDark: Boolean,
    ) {
        if (abs(view.alpha - frame.alpha) > 0.005f) {
            view.alpha = frame.alpha
        }
        val imageView = findPrimaryImageView(view) ?: return
        val resolvedColor = frame.resolvedTintColor(backgroundIsDark)
        if (!isCustomSpec && resolvedColor == null) return
        applyImageTint(imageView, resolvedColor)
    }

    fun applyBoxContentAppearance(
        view: View,
        frame: MediaSlotFrame,
        isCustomSpec: Boolean,
        backgroundIsDark: Boolean,
    ) {
        if (abs(view.alpha - frame.alpha) > 0.005f) {
            view.alpha = frame.alpha
        }
        val scale = frame.contentScale.coerceIn(0.25f, 2.5f)
        if (abs(view.scaleX - scale) > 0.005f) view.scaleX = scale
        if (abs(view.scaleY - scale) > 0.005f) view.scaleY = scale
        val imageView = findPrimaryImageView(view) ?: return
        val resolvedColor = frame.resolvedTintColor(backgroundIsDark)
        if (!isCustomSpec && resolvedColor == null) return
        applyImageTint(imageView, resolvedColor)
    }

    fun applyActionButtonScale(button: View, scale: Float) {
        val clampedScale = scale.coerceIn(0.30f, 2.50f)
        val basePadding = (button.getTag(MediaCardLayoutTags.ACTION_BASE_PADDING) as? IntArray)
            ?: intArrayOf(
                button.paddingLeft,
                button.paddingTop,
                button.paddingRight,
                button.paddingBottom
            ).also { button.setTag(MediaCardLayoutTags.ACTION_BASE_PADDING, it) }

        // 缩小图标时保留原始 padding，放大图标时收缩 padding 为图标腾出绘制空间，避免 padding 与缩放反向打架
        val padFactor = if (clampedScale > 1.0f) (1.0f / clampedScale) else 1.0f
        val pL = (basePadding[0] * padFactor).roundToInt()
        val pT = (basePadding[1] * padFactor).roundToInt()
        val pR = (basePadding[2] * padFactor).roundToInt()
        val pB = (basePadding[3] * padFactor).roundToInt()
        if (
            button.paddingLeft != pL ||
            button.paddingTop != pT ||
            button.paddingRight != pR ||
            button.paddingBottom != pB
        ) {
            button.setPadding(pL, pT, pR, pB)
        }

        if (abs(clampedScale - 1.0f) > 0.02f) {
            MediaActionIconScaler.apply(button, clampedScale)
        } else {
            MediaActionIconScaler.restore(button)
        }
    }

    fun findPrimaryImageView(view: View): ImageView? {
        if (view is ImageView) return view
        val group = view as? ViewGroup ?: return null
        // media_seamless 内含 GONE 的 media_seamless_button，优先精确匹配 media_seamless_image 并跳过不可见子树
        val seamlessImgId = ViewSlots.cachedResourceId(view, "id", "media_seamless_image")
        if (seamlessImgId != 0) {
            (group.findViewById<View>(seamlessImgId) as? ImageView)?.let { return it }
        }
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child.visibility == View.GONE) continue
            findPrimaryImageView(child)?.let { return it }
        }
        return null
    }

    private fun applyImageTint(imageView: ImageView, tintColor: Int?) {
        if (tintColor != null) {
            if (imageView.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true) {
                imageView.setTag(
                    MediaCardLayoutTags.ORIGINAL_IMAGE_TINT,
                    imageView.imageTintList ?: Any()
                )
            }
            imageView.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
            imageView.clearColorFilter()
            if (imageView.imageTintList?.defaultColor != tintColor) {
                imageView.imageTintList = ColorStateList.valueOf(tintColor)
            }
        } else if (imageView.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) == true) {
            val origTint = imageView.getTag(MediaCardLayoutTags.ORIGINAL_IMAGE_TINT)
            imageView.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
            imageView.setTag(MediaCardLayoutTags.ORIGINAL_IMAGE_TINT, null)
            imageView.clearColorFilter()
            imageView.imageTintList = origTint as? ColorStateList
        }
    }
}
