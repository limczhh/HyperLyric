// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import android.view.Gravity

/** 媒体卡片可编辑目标枚举（画布 + 全部独立组件）。 */
enum class MediaLayoutElement {
    CANVAS,
    ALBUM_ART,
    TITLE,
    ARTIST,
    PROGRESS_BAR,
    ELAPSED_TIME,
    TOTAL_TIME,
    ACTION_0,
    ACTION_1,
    ACTION_2,
    ACTION_3,
    ACTION_4,
    SEAMLESS,
    APP_NAME,
    APP_ICON,
    MUSIC_WAVE,
}

/** 媒体卡片文字对齐方式。 */
enum class MediaTextAlign(val wireName: String) {
    START("START"),
    CENTER("CENTER"),
    END("END");

    fun toGravity(): Int = when (this) {
        START -> Gravity.START or Gravity.CENTER_VERTICAL
        CENTER -> Gravity.CENTER
        END -> Gravity.END or Gravity.CENTER_VERTICAL
    }

    companion object {
        fun parse(name: String?): MediaTextAlign = when (name?.trim()?.uppercase()) {
            "CENTER" -> CENTER
            "END" -> END
            else -> START
        }
    }
}

/** 原生 seamless 槽位承担的角色（完全由 Spec 声明，不再锁死到某个预设名）。 */
enum class MediaSeamlessRole(val wireName: String) {
    NONE("NONE"),
    DEVICE_SWITCH("DEVICE_SWITCH"),
    APP_ICON("APP_ICON"),
    APP_IDENTITY("APP_IDENTITY");

    companion object {
        fun parse(name: String?): MediaSeamlessRole = when (name?.trim()?.uppercase()) {
            "NONE" -> NONE
            "APP_ICON" -> APP_ICON
            "APP_IDENTITY" -> APP_IDENTITY
            else -> DEVICE_SWITCH
        }
    }
}

/** 独立矩形组件规格（封面、进度条、声波、独立应用图标）。 */
data class MediaBoxSpec(
    val visible: Boolean = true,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 52f,
    val height: Float = 52f,
    val alpha: Float = 1f,
    /** 深色卡片背景下的前景色（null 表示跟随系统原生前景色）。 */
    val tintColor: Int? = null,
    /** 浅色卡片背景下的前景色（null 表示跟随系统原生前景色）。 */
    val lightTintColor: Int? = null,
    /** 深色卡片背景下的次色（进度条轨道底色）。 */
    val secondaryColor: Int? = null,
    /** 浅色卡片背景下的次色（进度条轨道底色）。 */
    val lightSecondaryColor: Int? = null,
    /** 内容缩放比：对封面/图标/声波为内部内容相对容器的缩放。 */
    val contentScale: Float = 1.0f,
    /** 进度条轨道自身宽度（仅进度条使用；0f 表示自动贴合容器宽度，>0f 时在容器内水平居中）。 */
    val trackWidth: Float = 0f,
    /** 进度条轨道自身高度（仅进度条使用；0f 表示默认 6u，与容器高度解耦以避免裁切辉光）。 */
    val trackHeight: Float = 0f,
) {
    fun effectiveTrackHeight(): Float =
        if (trackHeight > 0f) {
            trackHeight.sane(Limits.DEFAULT_TRACK_HEIGHT).coerceIn(Limits.TRACK_HEIGHT_MIN, Limits.TRACK_HEIGHT_MAX)
        } else {
            Limits.DEFAULT_TRACK_HEIGHT
        }

    fun clamped(): MediaBoxSpec = copy(
        x = x.sane().coerceIn(Limits.COORD_X_MIN, Limits.COORD_X_MAX),
        y = y.sane().coerceIn(Limits.COORD_Y_MIN, Limits.COORD_Y_MAX),
        width = width.sane(52f).coerceIn(Limits.SIZE_MIN, Limits.WIDTH_MAX),
        height = height.sane(52f).coerceIn(Limits.SIZE_MIN, Limits.HEIGHT_MAX),
        alpha = alpha.sane(1f).coerceIn(0f, 1f),
        contentScale = contentScale.sane(1.0f).coerceIn(Limits.CONTENT_SCALE_MIN, Limits.CONTENT_SCALE_MAX),
        trackWidth = if (trackWidth.sane(0f) <= 0f) 0f else trackWidth.sane(0f).coerceIn(Limits.TRACK_WIDTH_MIN, Limits.TRACK_WIDTH_MAX),
        trackHeight = if (trackHeight.sane(0f) <= 0f) 0f else trackHeight.sane(0f).coerceIn(Limits.TRACK_HEIGHT_MIN, Limits.TRACK_HEIGHT_MAX),
    )

    object Limits {
        const val COORD_X_MIN = -120f
        const val COORD_X_MAX = 480f
        const val COORD_Y_MIN = -120f
        const val COORD_Y_MAX = 480f
        const val SIZE_MIN = 8f
        const val WIDTH_MAX = 420f
        const val HEIGHT_MAX = 420f
        const val CONTENT_SCALE_MIN = 0.25f
        const val CONTENT_SCALE_MAX = 2.50f
        const val TRACK_WIDTH_MIN = 20f
        const val TRACK_WIDTH_MAX = 420f
        const val TRACK_HEIGHT_MIN = 1.5f
        const val TRACK_HEIGHT_MAX = 24f
        const val DEFAULT_TRACK_HEIGHT = 6f
    }
}

/** 独立文字组件规格（歌名、歌手、当前时间、总时间、独立应用名）。 */
data class MediaTextSpec(
    val visible: Boolean = true,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 200f,
    /** 独立容器高度（0f 表示自动贴合字号，>0f 时使用显式容器高度并与字号完全分离）。 */
    val height: Float = 0f,
    val fontSize: Float = 16f,
    val align: MediaTextAlign = MediaTextAlign.START,
    val alpha: Float = 1f,
    /** 深色卡片背景下的文字颜色（null 表示跟随系统原生前景色）。 */
    val color: Int? = null,
    /** 浅色卡片背景下的文字颜色（null 表示跟随系统原生前景色）。 */
    val lightColor: Int? = null,
    /** 字重：0 = 系统默认；支持 100..900（常用 300/400/500/600/700/800）。 */
    val fontWeight: Int = 0,
    /** 字体："" 默认，或导入的自定义字体 token（`remote:<file>|<name>`），兼容旧路径。 */
    val fontFamily: String = "",
    /** 过长是否跑马灯滚动：null = 跟随系统，true = 强制滚动，false = 禁止滚动末尾省略。 */
    val marquee: Boolean? = null,
) {
    fun effectiveHeight(lineHeightMult: Float = 1.28f): Float =
        if (height > 0f) height else fontSize * lineHeightMult

    fun clamped(): MediaTextSpec = copy(
        x = x.sane().coerceIn(Limits.COORD_X_MIN, Limits.COORD_X_MAX),
        y = y.sane().coerceIn(Limits.COORD_Y_MIN, Limits.COORD_Y_MAX),
        width = width.sane(200f).coerceIn(Limits.WIDTH_MIN, Limits.WIDTH_MAX),
        height = if (height.sane(0f) <= 0f) 0f else height.sane(0f).coerceIn(Limits.HEIGHT_MIN, Limits.HEIGHT_MAX),
        fontSize = fontSize.sane(16f).coerceIn(Limits.FONT_MIN, Limits.FONT_MAX),
        alpha = alpha.sane(1f).coerceIn(0f, 1f),
        fontWeight = if (fontWeight <= 0) 0 else fontWeight.coerceIn(100, 900),
        fontFamily = fontFamily.trim(),
    )

    object Limits {
        const val COORD_X_MIN = -120f
        const val COORD_X_MAX = 480f
        const val COORD_Y_MIN = -120f
        const val COORD_Y_MAX = 480f
        const val WIDTH_MIN = 16f
        const val WIDTH_MAX = 420f
        const val HEIGHT_MIN = 8f
        const val HEIGHT_MAX = 240f
        const val FONT_MIN = 6f
        const val FONT_MAX = 40f
    }
}

/** 独立按钮组件规格（设备切换槽位与 5 个独立动作按钮 action0..action4）。 */
data class MediaButtonSpec(
    val visible: Boolean = true,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 56f,
    val height: Float = 46f,
    val iconScale: Float = 1.0f,
    val alpha: Float = 1f,
    /** 深色卡片背景下的图标颜色（null 跟随系统）。 */
    val tintColor: Int? = null,
    /** 浅色卡片背景下的图标颜色（null 跟随系统）。 */
    val lightTintColor: Int? = null,
) {
    fun clamped(): MediaButtonSpec = copy(
        x = x.sane().coerceIn(Limits.COORD_X_MIN, Limits.COORD_X_MAX),
        y = y.sane().coerceIn(Limits.COORD_Y_MIN, Limits.COORD_Y_MAX),
        width = width.sane(56f).coerceIn(Limits.SIZE_MIN, Limits.SIZE_MAX),
        height = height.sane(46f).coerceIn(Limits.SIZE_MIN, Limits.SIZE_MAX),
        iconScale = iconScale.sane(1.0f).coerceIn(Limits.SCALE_MIN, Limits.SCALE_MAX),
        alpha = alpha.sane(1f).coerceIn(0f, 1f),
    )

    object Limits {
        const val COORD_X_MIN = -120f
        const val COORD_X_MAX = 480f
        const val COORD_Y_MIN = -120f
        const val COORD_Y_MAX = 480f
        const val SIZE_MIN = 14f
        const val SIZE_MAX = 360f
        const val SCALE_MIN = 0.30f
        const val SCALE_MAX = 2.50f
    }
}

/**
 * 纯声明式媒体卡片布局规格（对齐 LyricAnimSpec 设计哲学）。
 *
 * - 画布参考宽度固定归一化为 [Limits.CANVAS_REF_WIDTH] (360u)，画布高度为 [cardHeight] (64~420u)；
 * - 运行时按容器实测物理宽 `unit = widthPx / 360f` 等比映射，天然适配不同 DPI / 最小宽度 / 超级岛插件密度；
 * - 每个组件完全独立声明显隐、坐标、尺寸、对齐与缩放，绝无隐式跨元素联动拉扯；
 * - 所有内置预设（System / iOS / ColorOS / One UI / MIUI / Pixel）本身就是一份 [MediaCardLayoutSpec]。
 */
data class MediaCardLayoutSpec(
    val id: String,
    val name: String,
    val cardHeight: Float,
    val albumArt: MediaBoxSpec,
    val coverCornerRadius: Float = 10f,
    val title: MediaTextSpec,
    val artist: MediaTextSpec,
    val progressBar: MediaBoxSpec,
    val elapsedTime: MediaTextSpec,
    val totalTime: MediaTextSpec,
    val seamlessRole: MediaSeamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
    val seamless: MediaButtonSpec,
    val oneUiIdentityIconSize: Float = 15f,
    val oneUiIdentityGap: Float = 6f,
    val oneUiIdentityTextSize: Float = 11.5f,
    val action4AsDeviceSwitch: Boolean = false,
    val action0: MediaButtonSpec,
    val action1: MediaButtonSpec,
    val action2: MediaButtonSpec,
    val action3: MediaButtonSpec,
    val action4: MediaButtonSpec,
    val musicWave: MediaBoxSpec = MediaBoxSpec(visible = false, x = 313f, y = 24f, width = 23f, height = 23f),
    val appName: MediaTextSpec = MediaTextSpec(visible = false, x = 20f, y = 16f, width = 320f, fontSize = 10f),
    val appIcon: MediaBoxSpec = MediaBoxSpec(visible = false, x = 16f, y = 15f, width = 23f, height = 23f),
) {
    fun actions(): List<MediaButtonSpec> = listOf(action0, action1, action2, action3, action4)

    fun clamped(): MediaCardLayoutSpec = copy(
        cardHeight = cardHeight.sane(175f).coerceIn(Limits.CARD_HEIGHT_MIN, Limits.CARD_HEIGHT_MAX),
        albumArt = albumArt.clamped().copy(
            tintColor = null,
            lightTintColor = null,
            secondaryColor = null,
            lightSecondaryColor = null,
        ),
        coverCornerRadius = coverCornerRadius.sane(10f)
            .coerceIn(Limits.COVER_RADIUS_MIN, Limits.COVER_RADIUS_MAX),
        title = title.clamped(),
        artist = artist.clamped(),
        progressBar = progressBar.clamped(),
        elapsedTime = elapsedTime.clamped(),
        totalTime = totalTime.clamped(),
        seamless = seamless.clamped(),
        oneUiIdentityIconSize = oneUiIdentityIconSize.sane(15f).coerceIn(8f, 36f),
        oneUiIdentityGap = oneUiIdentityGap.sane(6f).coerceIn(0f, 24f),
        oneUiIdentityTextSize = oneUiIdentityTextSize.sane(11.5f).coerceIn(7f, 24f),
        action0 = action0.clamped(),
        action1 = action1.clamped(),
        action2 = action2.clamped(),
        action3 = action3.clamped(),
        action4 = action4.clamped(),
        musicWave = musicWave.clamped(),
        appName = appName.clamped(),
        appIcon = appIcon.clamped(),
    )

    object Limits {
        const val CANVAS_REF_WIDTH = 360f
        const val CARD_HEIGHT_MIN = 64f
        const val CARD_HEIGHT_MAX = 420f
        const val COVER_RADIUS_MIN = 0f
        const val COVER_RADIUS_MAX = 120f
    }
}

internal fun Float.sane(fallback: Float = 0f): Float = if (isNaN() || isInfinite()) fallback else this
