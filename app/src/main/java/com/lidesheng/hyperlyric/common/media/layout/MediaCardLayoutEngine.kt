// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import android.graphics.RectF
import android.view.Gravity
import android.view.View
import com.lidesheng.hyperlyric.common.RootConstants
import kotlin.math.min

enum class MediaCardHost(
    val refHeight: Float,
    val defaultCardHeight: Float,
) {
    NOTIFICATION(
        refHeight = 185f,
        defaultCardHeight = MediaCardLayoutPresets.NOTIFICATION_DEFAULT_HEIGHT,
    ),
    ISLAND_EXPANDED(
        refHeight = 168f,
        defaultCardHeight = MediaCardLayoutPresets.ISLAND_DEFAULT_HEIGHT,
    ),
}

data class MediaCardLayoutRequest(
    val host: MediaCardHost,
    val widthPx: Int,
    val heightPx: Int,
    val spec: MediaCardLayoutSpec,
    val isCustomSpec: Boolean = false,
    val coverHidden: Boolean = false,
    val hideDeviceSwitch: Boolean = false,
    val hideCustomActions: Boolean = false,
    val actionAlignLeft: Boolean = false,
    val actionOrder: Int = RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT,
    val fontScale: Float = 1.0f,
    val isRtl: Boolean = false,
    val measuredTitleHeightPx: Int = 0,
    val measuredArtistHeightPx: Int = 0,
    val measuredTimeHeightPx: Int = 0,
    val measuredAppNameHeightPx: Int = 0,
)

data class MediaSlotFrame(
    val visible: Boolean = true,
    val visibility: Int = if (visible) View.VISIBLE else View.GONE,
    val rect: RectF = RectF(),
    val textSizePx: Float? = null,
    val iconScale: Float? = null,
    val gravity: Int? = null,
    val alpha: Float = 1f,
    val tintColor: Int? = null,
    val lightTintColor: Int? = null,
    val secondaryColor: Int? = null,
    val lightSecondaryColor: Int? = null,
    val contentScale: Float = 1f,
    val fontWeight: Int = 0,
    val fontFamily: String = "",
    val marquee: Boolean? = null,
) {
    fun resolvedTintColor(backgroundIsDark: Boolean): Int? =
        if (backgroundIsDark) tintColor else lightTintColor

    fun resolvedSecondaryColor(backgroundIsDark: Boolean): Int? =
        if (backgroundIsDark) secondaryColor else lightSecondaryColor

    companion object {
        val GONE = MediaSlotFrame(visible = false, visibility = View.GONE)
    }
}

data class MediaCardLayoutPlan(
    val unitPx: Float,
    val widthPx: Int,
    val heightPx: Int,
    val coverCornerRadiusPx: Float,
    val coverSourceSizePx: Float,
    val coverSourceMarginPx: Float,
    val seamlessRole: MediaSeamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
    val action4AsDeviceSwitch: Boolean = false,
    val albumArt: MediaSlotFrame = MediaSlotFrame.GONE,
    val title: MediaSlotFrame = MediaSlotFrame.GONE,
    val artist: MediaSlotFrame = MediaSlotFrame.GONE,
    val seamless: MediaSlotFrame = MediaSlotFrame.GONE,
    val progressBar: MediaSlotFrame = MediaSlotFrame.GONE,
    val elapsedTime: MediaSlotFrame = MediaSlotFrame.GONE,
    val totalTime: MediaSlotFrame = MediaSlotFrame.GONE,
    val actions: List<MediaSlotFrame> = List(5) { MediaSlotFrame.GONE },
    val musicWave: MediaSlotFrame = MediaSlotFrame.GONE,
    val miuiAppName: MediaSlotFrame = MediaSlotFrame.GONE,
    val pixelAppIcon: MediaSlotFrame = MediaSlotFrame.GONE,
    val oneUiIdentityIconSizePx: Float = 0f,
    val oneUiIdentityGapPx: Float = 0f,
    val oneUiIdentityTextSizePx: Float = 0f,
    /** 进度条轨道自身宽度（px，<=容器宽度）；容器宽度由 progressBar.rect.width() 控制。 */
    val progressTrackWidthPx: Float = 0f,
    /** 进度条轨道自身高度（px，与容器高度解耦，防止压扁容器裁切头部辉光）。 */
    val progressTrackHeightPx: Float = 0f,
)

/**
 * 纯声明式媒体卡片 DPI 归一化布局解释器。
 *
 * - 画布参考宽度固定为 [MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH] (360u)，高度为 `spec.cardHeight`；
 * - 所有组件按各自独立的 `(x, y, width, height / fontSize / iconScale)` 直接映射为物理像素矩形，
 *   无任何隐藏的跨元素联动或按样式硬编码分支；
 * - 内置预设（`isCustomSpec == false`）仍兼容“元素”页的全局开关（隐藏封面、按钮顺序、左对齐），
 *   自定义预设（`isCustomSpec == true`）100% 忠实执行 Spec 自身参数。
 */
object MediaCardLayoutEngine {
    fun solve(request: MediaCardLayoutRequest): MediaCardLayoutPlan {
        val w = request.widthPx.coerceAtLeast(1).toFloat()
        val h = request.heightPx.coerceAtLeast(1).toFloat()
        val rawSpec = request.spec.clamped()
        val effectiveSpec = if (request.isCustomSpec) {
            rawSpec
        } else {
            applyBuiltInGlobalOverrides(rawSpec, request)
        }

        val refW = MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH
        val refH = effectiveSpec.cardHeight
        val widthUnit = w / refW
        val heightUnit = h / refH
        val unit = min(widthUnit, heightUnit).coerceAtLeast(0.1f)
        val extraW = (w - refW * unit).coerceAtLeast(0f)
        val extraH = (h - refH * unit).coerceAtLeast(0f)
        val offsetY = extraH * 0.5f

        val fontFactor = if (request.host == MediaCardHost.ISLAND_EXPANDED) {
            1.0f
        } else {
            (1.0f + (request.fontScale - 1.0f) * 0.35f).coerceIn(0.88f, 1.18f)
        }

        fun u(v: Float): Float = v * unit

        /**
         * 横竖屏/宽屏自适应水平映射：
         * - 竖屏标准比例下 `extraW ≈ 0`，与原坐标 1:1 像素一致；
         * - 横屏卡片更宽（`extraW > 0`）时，保持等比 `unit` 不变形，同时让靠左元素贴左、靠右元素贴右、
         *   跨中宽条（进度条/宽文本）自动伸展填满中间、动作按钮按相对位置均匀展开；
         * - 横屏双栏变窄（`extraH > 0`）时，整体垂直居中 `offsetY`，避免挤在顶部留白。
         */
        fun resolveHorizontalSpan(
            x: Float,
            width: Float,
            stretchable: Boolean = false,
            uniformDistribution: Boolean = false,
            anchorLeft: Boolean = false,
            anchorRight: Boolean = false,
        ): Pair<Float, Float> {
            val baseLeft = u(x)
            val baseW = u(width)
            if (extraW <= 0.5f) return baseLeft to baseW

            if (stretchable && x < refW * 0.5f && (x + width) > refW * 0.5f) {
                return baseLeft to (baseW + extraW)
            }
            if (anchorLeft) return baseLeft to baseW
            if (anchorRight) return (baseLeft + extraW) to baseW
            val centerRatio = ((x + width * 0.5f) / refW).coerceIn(0f, 1f)
            val dx = if (uniformDistribution) {
                extraW * centerRatio
            } else {
                when {
                    centerRatio <= 0.35f -> 0f
                    centerRatio >= 0.65f -> extraW
                    else -> extraW * ((centerRatio - 0.35f) / 0.30f)
                }
            }
            return (baseLeft + dx) to baseW
        }

        fun solveBox(box: MediaBoxSpec, stretchable: Boolean = false): MediaSlotFrame {
            if (!box.visible) return MediaSlotFrame.GONE
            val (left, boxW) = resolveHorizontalSpan(box.x, box.width, stretchable = stretchable)
            val top = u(box.y) + offsetY
            return MediaSlotFrame(
                rect = RectF(
                    left,
                    top,
                    left + boxW,
                    top + u(box.height),
                ),
                alpha = box.alpha,
                tintColor = box.tintColor,
                lightTintColor = box.lightTintColor,
                secondaryColor = box.secondaryColor,
                lightSecondaryColor = box.lightSecondaryColor,
                contentScale = box.contentScale,
            )
        }

        fun solveText(
            text: MediaTextSpec,
            measuredH: Int,
            lineHeightMult: Float = 1.28f,
            anchorLeft: Boolean = false,
            anchorRight: Boolean = false,
        ): MediaSlotFrame {
            if (!text.visible) return MediaSlotFrame.GONE
            val sizePx = text.fontSize * unit * fontFactor
            val finalH = if (text.height > 0f) {
                u(text.height).coerceAtLeast(1f)
            } else {
                val estH = sizePx * lineHeightMult
                if (measuredH > sizePx * 0.8f && measuredH < sizePx * 2.0f) {
                    measuredH.toFloat()
                } else {
                    estH
                }
            }
            val (left, textW) = resolveHorizontalSpan(
                x = text.x,
                width = text.width,
                stretchable = text.width >= 120f,
                anchorLeft = anchorLeft,
                anchorRight = anchorRight,
            )
            val top = u(text.y) + offsetY
            return MediaSlotFrame(
                rect = RectF(
                    left,
                    top,
                    left + textW,
                    top + finalH,
                ),
                textSizePx = sizePx,
                gravity = text.align.toGravity(),
                alpha = text.alpha,
                tintColor = text.color,
                lightTintColor = text.lightColor,
                fontWeight = text.fontWeight,
                fontFamily = text.fontFamily,
                marquee = text.marquee,
            )
        }

        fun solveButton(
            button: MediaButtonSpec,
            uniformDistribution: Boolean = false,
        ): MediaSlotFrame {
            if (!button.visible) return MediaSlotFrame.GONE
            val (left, btnW) = resolveHorizontalSpan(
                x = button.x,
                width = button.width,
                stretchable = false,
                uniformDistribution = uniformDistribution,
            )
            val top = u(button.y) + offsetY
            return MediaSlotFrame(
                rect = RectF(
                    left,
                    top,
                    left + btnW,
                    top + u(button.height),
                ),
                iconScale = button.iconScale,
                alpha = button.alpha,
                tintColor = button.tintColor,
                lightTintColor = button.lightTintColor,
            )
        }

        val albumArt = solveBox(effectiveSpec.albumArt)
        val coverRefSize = if (albumArt.visible) {
            min(albumArt.rect.width(), albumArt.rect.height())
        } else {
            u(52f)
        }

        val seamless = if (effectiveSpec.seamlessRole == MediaSeamlessRole.NONE) {
            MediaSlotFrame.GONE
        } else {
            solveButton(effectiveSpec.seamless)
        }

        val progressBar = solveBox(effectiveSpec.progressBar, stretchable = true)
        val progW = (if (progressBar.visible) progressBar.rect.width() else u(230f)).coerceAtLeast(1f)
        val progH = (if (progressBar.visible) progressBar.rect.height() else u(36f)).coerceAtLeast(1f)
        // 轨道自身宽高与容器解耦：trackWidth == 0 表示填满容器宽，>0 则在容器内水平居中；
        // trackHeight 独立控制轨道粗细，容器高度保持足够空间承载触摸热区与头部辉光。
        val desiredTrackW = if (effectiveSpec.progressBar.trackWidth > 0f) {
            u(effectiveSpec.progressBar.trackWidth).coerceIn(u(8f), progW)
        } else {
            progW
        }
        val desiredTrackH = u(effectiveSpec.progressBar.effectiveTrackHeight())
            .coerceIn(u(1.5f), progH)
        val maxCoverRadiusPx = if (albumArt.visible) {
            (coverRefSize * 0.5f).coerceAtLeast(0f)
        } else {
            u(MediaCardLayoutSpec.Limits.COVER_RADIUS_MAX)
        }
        val effectiveCoverRadiusPx = u(effectiveSpec.coverCornerRadius).coerceIn(0f, maxCoverRadiusPx)

        val actions = effectiveSpec.actions().map { btn ->
            solveButton(btn, uniformDistribution = true)
        }

        val elapsedAnchorLeft = effectiveSpec.elapsedTime.align == MediaTextAlign.START &&
            effectiveSpec.elapsedTime.x < refW * 0.5f
        val totalAnchorRight = effectiveSpec.totalTime.align == MediaTextAlign.END &&
            (effectiveSpec.totalTime.x + effectiveSpec.totalTime.width) > refW * 0.5f

        val plan = MediaCardLayoutPlan(
            unitPx = unit,
            widthPx = request.widthPx,
            heightPx = request.heightPx,
            coverCornerRadiusPx = effectiveCoverRadiusPx,
            coverSourceSizePx = (coverRefSize * 0.28f).coerceIn(u(8f), u(22f)),
            coverSourceMarginPx = (coverRefSize * 0.065f).coerceIn(u(1.5f), u(6f)),
            seamlessRole = effectiveSpec.seamlessRole,
            action4AsDeviceSwitch = effectiveSpec.action4AsDeviceSwitch,
            albumArt = albumArt,
            title = solveText(effectiveSpec.title, request.measuredTitleHeightPx),
            artist = solveText(effectiveSpec.artist, request.measuredArtistHeightPx),
            seamless = seamless,
            progressBar = progressBar,
            elapsedTime = solveText(
                effectiveSpec.elapsedTime,
                request.measuredTimeHeightPx,
                lineHeightMult = 1.25f,
                anchorLeft = elapsedAnchorLeft,
            ),
            totalTime = solveText(
                effectiveSpec.totalTime,
                request.measuredTimeHeightPx,
                lineHeightMult = 1.25f,
                anchorRight = totalAnchorRight,
            ),
            actions = actions,
            musicWave = solveBox(effectiveSpec.musicWave),
            miuiAppName = solveText(effectiveSpec.appName, request.measuredAppNameHeightPx, 1.25f),
            pixelAppIcon = solveBox(effectiveSpec.appIcon),
            oneUiIdentityIconSizePx = u(effectiveSpec.oneUiIdentityIconSize),
            oneUiIdentityGapPx = u(effectiveSpec.oneUiIdentityGap),
            oneUiIdentityTextSizePx = (effectiveSpec.oneUiIdentityTextSize * unit * fontFactor)
                .coerceIn(u(8f), u(24f)),
            progressTrackWidthPx = desiredTrackW,
            progressTrackHeightPx = desiredTrackH,
        )

        return if (request.isRtl) mirrorRtl(plan, w) else plan
    }

    /**
     * 仅为内置预设应用“元素”页与“布局”页的全局开关（隐藏封面、按钮顺序、左对齐），
     * 保持既有用户习惯；自定义预设不走此叠加层，100% 尊重 Spec 自身声明。
     */
    private fun applyBuiltInGlobalOverrides(
        spec: MediaCardLayoutSpec,
        req: MediaCardLayoutRequest,
    ): MediaCardLayoutSpec {
        var next = spec

        if (req.coverHidden && next.albumArt.visible) {
            val coverLeft = next.albumArt.x
            val shiftDelta = (next.title.x - coverLeft).coerceAtLeast(0f)
            next = next.copy(
                albumArt = next.albumArt.copy(visible = false),
                title = next.title.copy(x = coverLeft, width = next.title.width + shiftDelta),
                artist = next.artist.copy(x = coverLeft, width = next.artist.width + shiftDelta),
                progressBar = if (next.id == "coloros") {
                    next.progressBar.copy(x = coverLeft, width = next.progressBar.width + shiftDelta)
                } else {
                    next.progressBar
                },
                elapsedTime = if (next.id == "coloros") {
                    next.elapsedTime.copy(x = coverLeft)
                } else {
                    next.elapsedTime
                },
            )
        }

        if (req.hideDeviceSwitch) {
            if (next.seamlessRole == MediaSeamlessRole.DEVICE_SWITCH && next.seamless.visible) {
                val seamlessRight = next.seamless.x + next.seamless.width
                val titleNewW = (seamlessRight - next.title.x).coerceAtLeast(next.title.width)
                val artistNewW = (seamlessRight - next.artist.x).coerceAtLeast(next.artist.width)
                next = next.copy(
                    seamless = next.seamless.copy(visible = false),
                    title = next.title.copy(width = titleNewW),
                    artist = next.artist.copy(width = artistNewW),
                )
            } else if (next.action4AsDeviceSwitch && next.action4.visible) {
                next = next.copy(
                    action4AsDeviceSwitch = false,
                    action4 = next.action4.copy(visible = false),
                )
            }
        }

        // 按钮顺序、隐藏自定义动作与靠左排布仅作用于常规横排按钮预设（Pixel 属于独立拆分布局）
        if (next.id != "pixel") {
            if (req.hideCustomActions) {
                next = next.copy(
                    action0 = next.action0.copy(visible = false),
                    action4 = if (next.action4AsDeviceSwitch) {
                        next.action4
                    } else {
                        next.action4.copy(visible = false)
                    },
                )
            }
            val ordered = when (req.actionOrder) {
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_CUSTOM_RIGHT -> listOf(1, 2, 3, 0, 4)
                RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_PLAY_LEFT -> listOf(2, 1, 3, 0, 4)
                else -> listOf(0, 1, 2, 3, 4)
            }
            val origButtons = next.actions()
            val slotPositions = origButtons.map { Pair(it.x, it.y) }
            val reordered = MutableList(5) { origButtons[it] }

            if (req.actionAlignLeft) {
                val baseX = if (next.id == "oneui") 24f else 12f
                val step = origButtons[0].width + 4f
                var cursor = baseX
                ordered.forEach { slotIndex ->
                    val btn = origButtons[slotIndex]
                    if (btn.visible) {
                        reordered[slotIndex] = btn.copy(x = cursor)
                        cursor += step
                    }
                }
            } else if (ordered != listOf(0, 1, 2, 3, 4)) {
                ordered.forEachIndexed { posIndex, slotIndex ->
                    val (tx, ty) = slotPositions[posIndex]
                    reordered[slotIndex] = origButtons[slotIndex].copy(x = tx, y = ty)
                }
            }

            next = next.copy(
                action0 = reordered[0],
                action1 = reordered[1],
                action2 = reordered[2],
                action3 = reordered[3],
                action4 = reordered[4],
            )
        }

        return next
    }

    private fun mirrorRtl(plan: MediaCardLayoutPlan, width: Float): MediaCardLayoutPlan {
        fun mirrorFrame(frame: MediaSlotFrame): MediaSlotFrame {
            if (!frame.visible && frame.visibility == View.GONE) return frame
            val mirroredRect = RectF(
                width - frame.rect.right,
                frame.rect.top,
                width - frame.rect.left,
                frame.rect.bottom,
            )
            // Gravity.START / Gravity.END 在 Android RTL 下由 TextView 自动解析，
            // 仅翻转显式物理方向 LEFT / RIGHT，避免 RTL 双重翻转导致文本对齐相反。
            val mirroredGravity = frame.gravity?.let { g ->
                if ((g and Gravity.RELATIVE_LAYOUT_DIRECTION) != 0) {
                    g
                } else {
                    when (g and Gravity.HORIZONTAL_GRAVITY_MASK) {
                        Gravity.LEFT -> (g and Gravity.VERTICAL_GRAVITY_MASK) or Gravity.RIGHT
                        Gravity.RIGHT -> (g and Gravity.VERTICAL_GRAVITY_MASK) or Gravity.LEFT
                        else -> g
                    }
                }
            }
            return frame.copy(rect = mirroredRect, gravity = mirroredGravity)
        }

        return plan.copy(
            albumArt = mirrorFrame(plan.albumArt),
            title = mirrorFrame(plan.title),
            artist = mirrorFrame(plan.artist),
            seamless = mirrorFrame(plan.seamless),
            progressBar = mirrorFrame(plan.progressBar),
            elapsedTime = mirrorFrame(plan.elapsedTime),
            totalTime = mirrorFrame(plan.totalTime),
            actions = plan.actions.map(::mirrorFrame),
            musicWave = mirrorFrame(plan.musicWave),
            miuiAppName = mirrorFrame(plan.miuiAppName),
            pixelAppIcon = mirrorFrame(plan.pixelAppIcon),
        )
    }
}
