// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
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
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPlan
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutRequest
import com.lidesheng.hyperlyric.common.media.layout.MediaSlotFrame
import com.lidesheng.hyperlyric.common.media.progress.SquigglySeekBar
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.island.IslandExpandedMediaMusicWaveController
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 媒体卡片布局引擎的视觉外观应用层：
 * 负责文本指标/字体缓存、封面圆角、图标素材与着色、进度条样式、Lottie 声波及动作按钮缩放。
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
            }
            return
        }

        val radiusPx = plan.coverCornerRadiusPx.coerceAtLeast(0f)
        val cached = albumImage.getTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX) as? Float
        if (cached != null && abs(cached - radiusPx) < 0.25f) return

        if (albumImage.getTag(MediaCardLayoutTags.ORIGINAL_OUTLINE_PROVIDER) == null) {
            albumImage.setTag(MediaCardLayoutTags.ORIGINAL_OUTLINE_PROVIDER, albumImage.outlineProvider)
        }
        val provider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val maxR = minOf(view.width, view.height) * 0.5f
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx.coerceAtMost(maxR))
            }
        }
        albumArt.outlineProvider = provider
        albumArt.clipToOutline = false
        albumImage.outlineProvider = provider
        albumImage.clipToOutline = true
        albumArt.invalidateOutline()
        albumImage.invalidateOutline()
        albumImage.setTag(MediaCardLayoutTags.COVER_CORNER_RADIUS_PX, radiusPx)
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

        if (progressBar is SquigglySeekBar) {
            val targetStroke = (plan.progressTrackHeightPx * 0.42f)
                .coerceIn(1.5f, plan.progressTrackHeightPx.coerceAtLeast(1.5f))
            if (abs(progressBar.strokeWidth - targetStroke) > 0.25f) {
                progressBar.strokeWidth = targetStroke
            }
            progressBar.thumbScale = plan.progressThumbScale

            val appliedThumbAsset = progressBar.getTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED) as? String
            if (appliedThumbAsset != frame.customAssetId) {
                progressBar.customThumbBitmap = frame.customAssetId?.let {
                    MediaCustomAssetStore.loadBitmapRemote(HookRuntimeContext.module, it)
                }
                progressBar.setTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED, frame.customAssetId)
            }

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
        } else {
            val vPad = plan.seekBarVerticalPaddingPx.roundToInt().coerceAtLeast(0)
            if (progressBar.paddingTop != vPad || progressBar.paddingBottom != vPad) {
                progressBar.setPadding(progressBar.paddingLeft, vPad, progressBar.paddingRight, vPad)
            }
            if (progressBar is SeekBar) {
                applyNativeSeekBarAppearance(progressBar, frame, plan, resolvedFg, resolvedBg)
            }
        }
    }

    private fun applyNativeSeekBarAppearance(
        seekBar: SeekBar,
        frame: MediaSlotFrame,
        plan: MediaCardLayoutPlan,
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

        val appliedKey = seekBar.getTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED) as? String
        val assetId = frame.customAssetId
        val desiredKey = if (assetId != null) {
            "$assetId#${(plan.progressThumbScale * 100f).roundToInt()}#${plan.unitPx.roundToInt()}"
        } else {
            null
        }
        if (desiredKey != null) {
            if (appliedKey != desiredKey) {
                val customThumbBmp = MediaCustomAssetStore.loadBitmapRemote(HookRuntimeContext.module, assetId)
                if (customThumbBmp != null) {
                    if (seekBar.getTag(MediaCardLayoutTags.ORIGINAL_SEEKBAR_THUMB) == null) {
                        seekBar.setTag(MediaCardLayoutTags.ORIGINAL_SEEKBAR_THUMB, seekBar.thumb ?: Any())
                    }
                    val thumbSize = (14f * plan.unitPx * plan.progressThumbScale)
                        .roundToInt()
                        .coerceIn(8, frame.rect.height().roundToInt().coerceAtLeast(16))
                    val scaledBmp = Bitmap.createScaledBitmap(customThumbBmp, thumbSize, thumbSize, true)
                    val drawable = BitmapDrawable(seekBar.resources, scaledBmp).apply {
                        setBounds(0, 0, thumbSize, thumbSize)
                    }
                    seekBar.thumb = drawable
                    seekBar.setTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED, desiredKey)
                }
            }
        } else if (appliedKey != null) {
            val orig = seekBar.getTag(MediaCardLayoutTags.ORIGINAL_SEEKBAR_THUMB)
            seekBar.thumb = orig as? Drawable
            seekBar.setTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED, null)
        }
    }

    fun applyMusicWaveAppearance(
        container: ViewGroup,
        musicWave: View,
        frame: MediaSlotFrame,
        isCustomSpec: Boolean,
        backgroundIsDark: Boolean,
    ) {
        val assetId = frame.customAssetId
        val appliedLottie = musicWave.getTag(MediaCardLayoutTags.CUSTOM_LOTTIE_KEY) as? String
        if (appliedLottie != assetId) {
            val lottieJson = assetId?.let { MediaCustomAssetStore.loadLottieJsonRemote(HookRuntimeContext.module, it) }
            if (lottieJson != null) {
                IslandExpandedMediaMusicWaveController.applyCustomLottie(
                    player = container,
                    assetKey = assetId,
                    lottieJson = lottieJson,
                )
            } else {
                IslandExpandedMediaMusicWaveController.applyCustomLottie(
                    player = container,
                    assetKey = null,
                    lottieJson = null,
                )
            }
            musicWave.setTag(MediaCardLayoutTags.CUSTOM_LOTTIE_KEY, assetId)
        }
        val isLottie = assetId != null &&
            MediaCustomAssetStore.loadLottieJsonRemote(HookRuntimeContext.module, assetId) != null
        val effectiveFrame = if (isLottie) frame.copy(customAssetId = null) else frame
        applyBoxContentAppearance(musicWave, effectiveFrame, isCustomSpec, backgroundIsDark)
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
        if (!isCustomSpec && frame.customAssetId == null && resolvedColor == null) return
        applyImageCustomAssetAndTint(
            imageView = imageView,
            assetId = frame.customAssetId,
            tintColor = resolvedColor,
            preserveOriginalColorWhenAssetPresent = true,
            applyTintAsOverlay = false,
        )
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
        if (!isCustomSpec && frame.customAssetId == null && resolvedColor == null) return
        applyImageCustomAssetAndTint(
            imageView = imageView,
            assetId = frame.customAssetId,
            tintColor = resolvedColor,
            preserveOriginalColorWhenAssetPresent = true,
            applyTintAsOverlay = false,
        )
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

        val pL = (basePadding[0] * clampedScale).roundToInt()
        val pT = (basePadding[1] * clampedScale).roundToInt()
        val pR = (basePadding[2] * clampedScale).roundToInt()
        val pB = (basePadding[3] * clampedScale).roundToInt()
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
        for (i in 0 until group.childCount) {
            findPrimaryImageView(group.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun applyImageCustomAssetAndTint(
        imageView: ImageView,
        assetId: String?,
        tintColor: Int?,
        preserveOriginalColorWhenAssetPresent: Boolean,
        applyTintAsOverlay: Boolean,
    ) {
        val appliedAsset = imageView.getTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED) as? String
        if (assetId != null) {
            if (appliedAsset != assetId) {
                val bmp = MediaCustomAssetStore.loadBitmapRemote(HookRuntimeContext.module, assetId)
                if (bmp != null) {
                    if (imageView.getTag(MediaCardLayoutTags.ORIGINAL_IMAGE_DRAWABLE) == null) {
                        imageView.setTag(
                            MediaCardLayoutTags.ORIGINAL_IMAGE_DRAWABLE,
                            imageView.drawable ?: Any()
                        )
                        imageView.setTag(
                            MediaCardLayoutTags.ORIGINAL_IMAGE_TINT,
                            imageView.imageTintList ?: Any()
                        )
                    }
                    imageView.setImageDrawable(BitmapDrawable(imageView.resources, bmp))
                    imageView.setTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED, assetId)
                }
            }
        } else if (appliedAsset != null) {
            val origDrawable = imageView.getTag(MediaCardLayoutTags.ORIGINAL_IMAGE_DRAWABLE)
            if (origDrawable is Drawable) {
                imageView.setImageDrawable(origDrawable)
            }
            val origTint = imageView.getTag(MediaCardLayoutTags.ORIGINAL_IMAGE_TINT)
            imageView.imageTintList = origTint as? ColorStateList
            imageView.setTag(MediaCardLayoutTags.CUSTOM_ASSET_APPLIED, null)
            imageView.setTag(MediaCardLayoutTags.ORIGINAL_IMAGE_DRAWABLE, null)
            imageView.setTag(MediaCardLayoutTags.ORIGINAL_IMAGE_TINT, null)
        }

        if (tintColor != null) {
            imageView.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
            if (applyTintAsOverlay) {
                imageView.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_ATOP)
            } else {
                imageView.clearColorFilter()
                if (imageView.imageTintList?.defaultColor != tintColor) {
                    imageView.imageTintList = ColorStateList.valueOf(tintColor)
                }
            }
        } else if (assetId != null && preserveOriginalColorWhenAssetPresent) {
            imageView.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, true)
            imageView.clearColorFilter()
            if (imageView.imageTintList != null) {
                imageView.imageTintList = null
            }
        } else if (imageView.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) == true) {
            imageView.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
            imageView.clearColorFilter()
        }
    }
}
