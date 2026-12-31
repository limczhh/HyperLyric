// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

/**
 * 与宿主 SystemUI 资源 ID（0x7f...）隔离的私有 View Tag 键集合。
 * 使用高位 0x7e48596x 命名空间，供容器布局引擎 O(1) 无锁识别受管宿主与动态附属视图。
 */
internal object MediaCardLayoutTags {
    const val HOST_BINDING = 0x7e485960
    const val MUSIC_WAVE = 0x7e485961
    const val MIUI_APP_NAME = 0x7e485962
    const val PIXEL_APP_ICON = 0x7e485963
    const val ACTION_BASE_PADDING = 0x7e485964
    const val COVER_CORNER_RADIUS_PX = 0x7e485965
    const val CUSTOM_COLOR_OVERRIDE = 0x7e485966
    const val CUSTOM_TYPEFACE_KEY = 0x7e485967
    const val CUSTOM_ASSET_APPLIED = 0x7e485968
    const val ORIGINAL_IMAGE_DRAWABLE = 0x7e485969
    const val ORIGINAL_IMAGE_TINT = 0x7e48596a
    const val ORIGINAL_SEEKBAR_THUMB = 0x7e48596b
    const val CARD_BACKGROUND_IS_DARK = 0x7e48596c
    const val CARD_IS_PLAYING = 0x7e48596d
    const val CARD_IN_FULL_AOD = 0x7e48596e
    const val ORIGINAL_PLAYER_HEIGHT = 0x7e48596f
    const val ENGINE_HIDDEN = 0x7e485970
    const val ORIGINAL_OUTLINE_PROVIDER = 0x7e485971
    const val CUSTOM_LOTTIE_KEY = 0x7e485972
    const val CUSTOM_SEEKBAR_COLOR_KEY = 0x7e485973
}
