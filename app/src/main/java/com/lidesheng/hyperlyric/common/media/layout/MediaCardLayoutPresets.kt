// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import com.lidesheng.hyperlyric.common.RootConstants

/**
 * 内置媒体卡片布局预设（对齐 LyricAnimationPresets 设计哲学）。
 *
 * 每一套内置预设（System / iOS / ColorOS / One UI / MIUI / Pixel）都不再依赖硬编码算法分支，
 * 而是直接由一份纯声明式 [MediaCardLayoutSpec] 参数定义；用户新建自定义预设时，
 * 直接复制对应预设的完整参数作为起点，编辑任意元素均彼此独立、互不拉扯。
 */
object MediaCardLayoutPresets {
    const val NOTIFICATION_DEFAULT_HEIGHT = 175f
    const val ISLAND_DEFAULT_HEIGHT = 166f

    private fun rowButtons(
        xs: List<Float>,
        y: Float,
        w: Float,
        h: Float,
        iconScale: Float = 1.0f,
        action4IconScale: Float = iconScale,
    ): List<MediaButtonSpec> = xs.mapIndexed { idx, x ->
        MediaButtonSpec(
            visible = true,
            x = x,
            y = y,
            width = w,
            height = h,
            iconScale = if (idx == 4) action4IconScale else iconScale,
        )
    }

    // ==================== 通知中心内置预设（360 × 175u） ====================

    val notificationSystem: MediaCardLayoutSpec = run {
        val btns = rowButtons(listOf(6f, 78.75f, 151.5f, 224.25f, 297f), y = 75f, w = 57f, h = 47f)
        MediaCardLayoutSpec(
            id = "system",
            name = "system",
            cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 15f, y = 15f, width = 50f, height = 50f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 76f, y = 20f, width = 222f, fontSize = 17f),
            artist = MediaTextSpec(visible = true, x = 76f, y = 45f, width = 222f, fontSize = 11.5f, alpha = 0.8f),
            progressBar = MediaBoxSpec(visible = true, x = 65f, y = 125f, width = 230f, height = 38f, trackWidth = 206f, trackHeight = 6f),
            elapsedTime = MediaTextSpec(visible = true, x = 15f, y = 137f, width = 48f, fontSize = 11.5f, align = MediaTextAlign.CENTER),
            totalTime = MediaTextSpec(visible = true, x = 297f, y = 137f, width = 48f, fontSize = 11.5f, align = MediaTextAlign.CENTER),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = MediaButtonSpec(visible = true, x = 304f, y = 22f, width = 32f, height = 32f, iconScale = 1.0f),
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val notificationIos: MediaCardLayoutSpec = run {
        val btns = rowButtons(listOf(12f, 82f, 152f, 222f, 292f), y = 118f, w = 56f, h = 46f)
        MediaCardLayoutSpec(
            id = "ios",
            name = "ios",
            cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 15f, y = 15f, width = 57f, height = 57f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 83f, y = 21f, width = 222f, fontSize = 17f),
            artist = MediaTextSpec(visible = true, x = 83f, y = 46f, width = 222f, fontSize = 11.5f),
            progressBar = MediaBoxSpec(visible = true, x = 56f, y = 80f, width = 248f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 10f, y = 91f, width = 46f, fontSize = 11.5f, align = MediaTextAlign.CENTER),
            totalTime = MediaTextSpec(visible = true, x = 304f, y = 91f, width = 46f, fontSize = 11.5f, align = MediaTextAlign.CENTER),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = MediaButtonSpec(visible = true, x = 312f, y = 21f, width = 32f, height = 32f, iconScale = 1.0f),
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val notificationColorOs: MediaCardLayoutSpec = run {
        val btns = rowButtons(listOf(12f, 82f, 152f, 222f, 292f), y = 119f, w = 56f, h = 46f)
        MediaCardLayoutSpec(
            id = "coloros",
            name = "coloros",
            cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 16f, y = 16f, width = 79f, height = 79f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 106f, y = 16f, width = 210f, fontSize = 17f),
            artist = MediaTextSpec(visible = true, x = 106f, y = 40f, width = 238f, fontSize = 11.5f),
            progressBar = MediaBoxSpec(visible = true, x = 106f, y = 54f, width = 238f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 106f, y = 82f, width = 110f, fontSize = 10.5f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 234f, y = 82f, width = 110f, fontSize = 10.5f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.APP_ICON,
            seamless = MediaButtonSpec(visible = true, x = 323f, y = 16f, width = 21f, height = 21f, iconScale = 1.0f),
            action4AsDeviceSwitch = true,
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val notificationOneUi: MediaCardLayoutSpec = run {
        val btns = rowButtons(
            listOf(59.5f, 108.5f, 157.5f, 206.5f, 255.5f),
            y = 128f,
            w = 45f,
            h = 38f,
            iconScale = 0.80f
        )
        MediaCardLayoutSpec(
            id = "oneui",
            name = "oneui",
            cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = false, x = 16f, y = 16f, width = 52f, height = 52f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 24f, y = 43f, width = 312f, fontSize = 17f),
            artist = MediaTextSpec(visible = true, x = 24f, y = 65f, width = 312f, fontSize = 11.5f),
            progressBar = MediaBoxSpec(visible = true, x = 24f, y = 79f, width = 312f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 24f, y = 107f, width = 140f, fontSize = 10.5f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 196f, y = 107f, width = 140f, fontSize = 10.5f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.APP_IDENTITY,
            seamless = MediaButtonSpec(visible = true, x = 24f, y = 15f, width = 312f, height = 18f, iconScale = 1.0f),
            oneUiIdentityIconSize = 15f,
            oneUiIdentityGap = 6f,
            oneUiIdentityTextSize = 11.5f,
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val notificationMiui: MediaCardLayoutSpec = run {
        val btns = rowButtons(
            listOf(12f, 59f, 106f, 153f, 200f),
            y = 77f,
            w = 45f,
            h = 38f,
            iconScale = 0.80f
        )
        MediaCardLayoutSpec(
            id = "miui",
            name = "miui",
            cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = false, x = 16f, y = 16f, width = 52f, height = 52f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 20f, y = 31f, width = 320f, fontSize = 17f),
            artist = MediaTextSpec(visible = true, x = 20f, y = 55f, width = 320f, fontSize = 11.5f),
            progressBar = MediaBoxSpec(visible = true, x = 20f, y = 121f, width = 320f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 20f, y = 149f, width = 140f, fontSize = 8f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 200f, y = 149f, width = 140f, fontSize = 8f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = MediaButtonSpec(visible = true, x = 308f, y = 80f, width = 32f, height = 32f, iconScale = 1.0f),
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
            appName = MediaTextSpec(visible = true, x = 20f, y = 16f, width = 320f, fontSize = 9.5f),
        )
    }

    private val notificationPixel: MediaCardLayoutSpec = MediaCardLayoutSpec(
        id = "pixel",
        name = "pixel",
        cardHeight = NOTIFICATION_DEFAULT_HEIGHT,
        albumArt = MediaBoxSpec(visible = false, x = 16f, y = 16f, width = 52f, height = 52f),
        coverCornerRadius = 10f,
        title = MediaTextSpec(visible = true, x = 16f, y = 55f, width = 264f, fontSize = 17f),
        artist = MediaTextSpec(visible = true, x = 16f, y = 80f, width = 264f, fontSize = 11.5f),
        progressBar = MediaBoxSpec(visible = true, x = 50f, y = 129f, width = 168f, height = 36f),
        elapsedTime = MediaTextSpec(visible = false, x = 16f, y = 112f, width = 60f, fontSize = 10.5f, align = MediaTextAlign.START),
        totalTime = MediaTextSpec(visible = false, x = 284f, y = 112f, width = 60f, fontSize = 10.5f, align = MediaTextAlign.END),
        seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
        seamless = MediaButtonSpec(visible = true, x = 312f, y = 12f, width = 32f, height = 32f, iconScale = 1.0f),
        action0 = MediaButtonSpec(visible = true, x = 268f, y = 129f, width = 34f, height = 36f, iconScale = 0.60f),
        action1 = MediaButtonSpec(visible = true, x = 8f, y = 129f, width = 34f, height = 36f, iconScale = 0.60f),
        action2 = MediaButtonSpec(visible = true, x = 293f, y = 56f, width = 51f, height = 43f, iconScale = 0.90f),
        action3 = MediaButtonSpec(visible = true, x = 226f, y = 129f, width = 34f, height = 36f, iconScale = 0.60f),
        action4 = MediaButtonSpec(visible = true, x = 310f, y = 129f, width = 34f, height = 36f, iconScale = 0.60f),
        appIcon = MediaBoxSpec(visible = true, x = 16f, y = 15f, width = 23f, height = 23f),
    )

    // ==================== 超级岛展开态内置预设（360 × 166u） ====================

    private val islandSystem: MediaCardLayoutSpec = run {
        val btns = rowButtons(listOf(6f, 78.25f, 150.5f, 222.75f, 295f), y = 70f, w = 59f, h = 49f)
        MediaCardLayoutSpec(
            id = "system",
            name = "system",
            cardHeight = ISLAND_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 15.5f, y = 15.5f, width = 52f, height = 52f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 79.5f, y = 20.5f, width = 216f, fontSize = 18f),
            artist = MediaTextSpec(visible = true, x = 79.5f, y = 46f, width = 216f, fontSize = 12f, alpha = 0.8f),
            progressBar = MediaBoxSpec(visible = true, x = 67f, y = 118f, width = 226f, height = 38f, trackWidth = 202f, trackHeight = 6f),
            elapsedTime = MediaTextSpec(visible = true, x = 15.5f, y = 130f, width = 50f, fontSize = 12f, align = MediaTextAlign.CENTER),
            totalTime = MediaTextSpec(visible = true, x = 294.5f, y = 130f, width = 50f, fontSize = 12f, align = MediaTextAlign.CENTER),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = MediaButtonSpec(visible = true, x = 301.5f, y = 22.5f, width = 34f, height = 34f, iconScale = 1.0f),
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val islandIos: MediaCardLayoutSpec = run {
        val btns = rowButtons(
            listOf(8f, 79.5f, 151f, 222.5f, 294f),
            y = 110f,
            w = 58f,
            h = 48f,
            iconScale = 1.0f,
            action4IconScale = 0.90f,
        )
        MediaCardLayoutSpec(
            id = "ios",
            name = "ios",
            cardHeight = ISLAND_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 15f, y = 15f, width = 54f, height = 54f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 81f, y = 21f, width = 224f, fontSize = 18f),
            artist = MediaTextSpec(visible = true, x = 81f, y = 46f, width = 224f, fontSize = 12f),
            progressBar = MediaBoxSpec(visible = true, x = 57f, y = 74f, width = 246f, height = 37f),
            elapsedTime = MediaTextSpec(visible = true, x = 10f, y = 85f, width = 47f, fontSize = 12f, align = MediaTextAlign.CENTER),
            totalTime = MediaTextSpec(visible = true, x = 303f, y = 85f, width = 47f, fontSize = 12f, align = MediaTextAlign.CENTER),
            seamlessRole = MediaSeamlessRole.NONE,
            seamless = MediaButtonSpec(visible = false, x = 306f, y = 22f, width = 34f, height = 34f, iconScale = 1.0f),
            action4AsDeviceSwitch = true,
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
            musicWave = MediaBoxSpec(visible = true, x = 313f, y = 24f, width = 23f, height = 23f),
        )
    }

    private val islandColorOs: MediaCardLayoutSpec = run {
        val btns = rowButtons(listOf(8f, 79.5f, 151f, 222.5f, 294f), y = 109f, w = 58f, h = 48f)
        MediaCardLayoutSpec(
            id = "coloros",
            name = "coloros",
            cardHeight = ISLAND_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = true, x = 16f, y = 15f, width = 71f, height = 71f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 97f, y = 15f, width = 218f, fontSize = 18f),
            artist = MediaTextSpec(visible = true, x = 97f, y = 40f, width = 247f, fontSize = 12f),
            progressBar = MediaBoxSpec(visible = true, x = 97f, y = 53f, width = 247f, height = 37f),
            elapsedTime = MediaTextSpec(visible = true, x = 97f, y = 80f, width = 115f, fontSize = 11f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 229f, y = 80f, width = 115f, fontSize = 11f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.APP_ICON,
            seamless = MediaButtonSpec(visible = true, x = 322f, y = 15f, width = 22f, height = 22f, iconScale = 1.0f),
            action4AsDeviceSwitch = true,
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val islandOneUi: MediaCardLayoutSpec = run {
        val btns = rowButtons(
            listOf(62f, 110f, 158f, 206f, 254f),
            y = 120f,
            w = 44f,
            h = 37f,
            iconScale = 0.75f
        )
        MediaCardLayoutSpec(
            id = "oneui",
            name = "oneui",
            cardHeight = ISLAND_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = false, x = 16f, y = 15f, width = 52f, height = 52f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 25f, y = 40f, width = 310f, fontSize = 18f),
            artist = MediaTextSpec(visible = true, x = 25f, y = 63f, width = 310f, fontSize = 12f),
            progressBar = MediaBoxSpec(visible = true, x = 25f, y = 76f, width = 310f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 25f, y = 103f, width = 140f, fontSize = 11f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 195f, y = 103f, width = 140f, fontSize = 11f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.APP_IDENTITY,
            seamless = MediaButtonSpec(visible = true, x = 25f, y = 14f, width = 310f, height = 18f, iconScale = 1.0f),
            oneUiIdentityIconSize = 16f,
            oneUiIdentityGap = 6f,
            oneUiIdentityTextSize = 12f,
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
        )
    }

    private val islandMiui: MediaCardLayoutSpec = run {
        val btns = rowButtons(
            listOf(12f, 61f, 110f, 159f, 208f),
            y = 73f,
            w = 47f,
            h = 39f,
            iconScale = 0.80f
        )
        MediaCardLayoutSpec(
            id = "miui",
            name = "miui",
            cardHeight = ISLAND_DEFAULT_HEIGHT,
            albumArt = MediaBoxSpec(visible = false, x = 16f, y = 15f, width = 52f, height = 52f),
            coverCornerRadius = 10f,
            title = MediaTextSpec(visible = true, x = 21f, y = 30f, width = 318f, fontSize = 18f),
            artist = MediaTextSpec(visible = true, x = 21f, y = 54f, width = 318f, fontSize = 12f),
            progressBar = MediaBoxSpec(visible = true, x = 21f, y = 115f, width = 318f, height = 36f),
            elapsedTime = MediaTextSpec(visible = true, x = 21f, y = 142f, width = 140f, fontSize = 8f, align = MediaTextAlign.START),
            totalTime = MediaTextSpec(visible = true, x = 199f, y = 142f, width = 140f, fontSize = 8f, align = MediaTextAlign.END),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = MediaButtonSpec(visible = true, x = 305f, y = 76f, width = 34f, height = 34f, iconScale = 1.0f),
            action0 = btns[0],
            action1 = btns[1],
            action2 = btns[2],
            action3 = btns[3],
            action4 = btns[4],
            appName = MediaTextSpec(visible = true, x = 21f, y = 15f, width = 318f, fontSize = 10f),
        )
    }

    private val islandPixel: MediaCardLayoutSpec = MediaCardLayoutSpec(
        id = "pixel",
        name = "pixel",
        cardHeight = ISLAND_DEFAULT_HEIGHT,
        albumArt = MediaBoxSpec(visible = false, x = 16f, y = 15f, width = 52f, height = 52f),
        coverCornerRadius = 10f,
        title = MediaTextSpec(visible = true, x = 17f, y = 53f, width = 262f, fontSize = 18f),
        artist = MediaTextSpec(visible = true, x = 17f, y = 78f, width = 262f, fontSize = 12f),
        progressBar = MediaBoxSpec(visible = true, x = 51f, y = 119f, width = 164f, height = 37f),
        elapsedTime = MediaTextSpec(visible = false, x = 17f, y = 105f, width = 60f, fontSize = 11f, align = MediaTextAlign.START),
        totalTime = MediaTextSpec(visible = false, x = 283f, y = 105f, width = 60f, fontSize = 11f, align = MediaTextAlign.END),
        seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
        seamless = MediaButtonSpec(visible = true, x = 309f, y = 12f, width = 34f, height = 34f, iconScale = 1.0f),
        action0 = MediaButtonSpec(visible = true, x = 266f, y = 119f, width = 35f, height = 37f, iconScale = 0.60f),
        action1 = MediaButtonSpec(visible = true, x = 8f, y = 119f, width = 35f, height = 37f, iconScale = 0.60f),
        action2 = MediaButtonSpec(visible = true, x = 290f, y = 54f, width = 53f, height = 44f, iconScale = 0.90f),
        action3 = MediaButtonSpec(visible = true, x = 223f, y = 119f, width = 35f, height = 37f, iconScale = 0.60f),
        action4 = MediaButtonSpec(visible = true, x = 309f, y = 119f, width = 35f, height = 37f, iconScale = 0.60f),
        appIcon = MediaBoxSpec(visible = true, x = 17f, y = 15f, width = 24f, height = 24f),
    )

    fun forStyle(style: Int, host: MediaCardHost): MediaCardLayoutSpec = when (host) {
        MediaCardHost.NOTIFICATION -> when (style) {
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS -> notificationIos
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS -> notificationColorOs
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI -> notificationOneUi
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI -> notificationMiui
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL -> notificationPixel
            else -> notificationSystem
        }

        MediaCardHost.ISLAND_EXPANDED -> when (style) {
            RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_IOS -> islandIos
            RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_COLOROS -> islandColorOs
            RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_ONEUI -> islandOneUi
            RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_MIUI -> islandMiui
            RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_PIXEL -> islandPixel
            else -> islandSystem
        }
    }
}
