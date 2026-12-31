// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.preview

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.color.ColorExtractor
import com.lidesheng.hyperlyric.common.media.background.MediaFlowTone
import com.lidesheng.hyperlyric.common.media.background.MediaSoftArtworkFactory

internal data class MediaPreviewTrack(
    @param:DrawableRes val coverRes: Int,
    val title: String,
    val artist: String,
    val appName: String,
    val durationMs: Int,
    val durationText: String
)

internal val previewMediaTracks = listOf(
    MediaPreviewTrack(
        coverRes = R.drawable.media_album_cover_1,
        title = "一直很安静",
        artist = "阿桑",
        appName = "网易云音乐",
        durationMs = 250_000,
        durationText = "04:10"
    ),
    MediaPreviewTrack(
        coverRes = R.drawable.media_album_cover_2,
        title = "叶子",
        artist = "阿桑",
        appName = "网易云音乐",
        durationMs = 292_000,
        durationText = "04:52"
    )
)

internal data class PreviewMediaColorConfig(
    val textPrimary: Color,
    val textSecondary: Color,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val backgroundIsDark: Boolean
)

/**
 * 1:1 对应 NotificationMediaBackgroundRenderer 的调色板角色：
 * 在 App 进程内无法加载 SystemUI 私有的 Monet ColorScheme，因此基于封面
 * ColorExtractor 提取结果与预校色表构建等价的 tonal 色阶，保证 5 种自定义背景
 * （含线性渐变自动反色）与柔和封面的背景/前景色与实机高度一致。
 */
internal object PreviewMediaStyleConfig {

    private data class TrackMonetShades(
        val accent1Shade2: Int,
        val accent1Shade3: Int,
        val accent1Shade8: Int,
        val accent1Shade9: Int,
        val accent2Shade9: Int,
        val neutral1Shade1: Int,
        val neutral2Shade3: Int
    )

    private fun shadesForTrack(trackIndex: Int, bitmap: Bitmap?): TrackMonetShades {
        return when (trackIndex) {
            0 -> TrackMonetShades(
                accent1Shade2 = 0xffffede5.toInt(),
                accent1Shade3 = 0xffffdbc9.toInt(),
                accent1Shade8 = 0xff8e4d27.toInt(),
                accent1Shade9 = 0xff70370f.toInt(),
                accent2Shade9 = 0xff5f402d.toInt(),
                neutral1Shade1 = 0xfffffbff.toInt(),
                neutral2Shade3 = 0xfff5ded2.toInt()
            )

            1 -> TrackMonetShades(
                accent1Shade2 = 0xffffede8.toInt(),
                accent1Shade3 = 0xffffdad2.toInt(),
                accent1Shade8 = 0xff96482e.toInt(),
                accent1Shade9 = 0xff733424.toInt(),
                accent2Shade9 = 0xff603e36.toInt(),
                neutral1Shade1 = 0xfffffbff.toInt(),
                neutral2Shade3 = 0xfff6ddd7.toInt()
            )

            else -> deriveShadesFromBitmap(bitmap)
        }
    }

    private fun deriveShadesFromBitmap(bitmap: Bitmap?): TrackMonetShades {
        val seed = bitmap?.let {
            ColorExtractor.extractThemePalette(it, 3).rawColors.firstOrNull()
        } ?: 0xff8e4d27.toInt()
        val hsl = FloatArray(3).also { ColorUtils.colorToHSL(seed, it) }
        val hue = hsl[0]
        val sat = hsl[1].coerceIn(0.35f, 0.78f)
        fun tone(s: Float, l: Float): Int = ColorUtils.HSLToColor(floatArrayOf(hue, s, l))
        return TrackMonetShades(
            accent1Shade2 = tone(sat * 0.9f, 0.95f),
            accent1Shade3 = tone(sat * 0.85f, 0.88f),
            accent1Shade8 = tone(sat, 0.35f),
            accent1Shade9 = tone(sat, 0.25f),
            accent2Shade9 = tone(sat * 0.45f, 0.27f),
            neutral1Shade1 = tone(0.15f, 0.98f),
            neutral2Shade3 = tone(0.28f, 0.88f)
        )
    }

    fun getColorConfig(
        trackIndex: Int,
        style: Int,
        isDarkTheme: Boolean = false,
        autoInvert: Boolean = false,
        artworkBrightness: Float = 128f,
        bitmap: Bitmap? = null
    ): PreviewMediaColorConfig {
        val shades = shadesForTrack(trackIndex, bitmap)
        return when (style) {
            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_COVER_ART -> {
                val primary = Color(shades.accent1Shade2)
                PreviewMediaColorConfig(
                    textPrimary = primary,
                    textSecondary = primary.copy(alpha = 0.72f),
                    backgroundStart = Color(shades.accent1Shade8),
                    backgroundEnd = Color(shades.accent1Shade8),
                    backgroundIsDark = true
                )
            }

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER,
            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_RADIAL_GRADIENT -> {
                PreviewMediaColorConfig(
                    textPrimary = Color(shades.neutral1Shade1),
                    textSecondary = Color(shades.neutral2Shade3),
                    backgroundStart = Color(shades.accent2Shade9),
                    backgroundEnd = Color(shades.accent1Shade9),
                    backgroundIsDark = true
                )
            }

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT -> {
                val reverse = autoInvert && (artworkBrightness >= 145f || trackIndex == 1)
                val bg = Color(if (reverse) shades.accent1Shade3 else shades.accent1Shade8)
                val fg = Color(if (reverse) shades.accent1Shade8 else shades.accent1Shade2)
                PreviewMediaColorConfig(
                    textPrimary = fg,
                    textSecondary = fg.copy(alpha = 0.72f),
                    backgroundStart = bg,
                    backgroundEnd = bg,
                    backgroundIsDark = !reverse
                )
            }

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER -> {
                val tone = if (isDarkTheme) MediaFlowTone.DARK else MediaFlowTone.LIGHT
                val surface = Color(MediaSoftArtworkFactory.appearance(tone).surface)
                if (isDarkTheme) {
                    PreviewMediaColorConfig(
                        textPrimary = Color(0xFFFFFFFF),
                        textSecondary = Color(0xB3FFFFFF),
                        backgroundStart = surface,
                        backgroundEnd = surface,
                        backgroundIsDark = true
                    )
                } else {
                    PreviewMediaColorConfig(
                        textPrimary = Color(0xFF1D1D1F),
                        textSecondary = Color(0x991D1D1F),
                        backgroundStart = surface,
                        backgroundEnd = surface,
                        backgroundIsDark = false
                    )
                }
            }

            else -> {
                if (isDarkTheme) {
                    PreviewMediaColorConfig(
                        textPrimary = Color(0xFFF2F2F2),
                        textSecondary = Color(0x8CF2F2F2),
                        backgroundStart = Color(0xFF242424),
                        backgroundEnd = Color(0xFF242424),
                        backgroundIsDark = true
                    )
                } else {
                    PreviewMediaColorConfig(
                        textPrimary = Color(0xFF000000),
                        textSecondary = Color(0x80000000),
                        backgroundStart = Color(0xFFFFFFFF),
                        backgroundEnd = Color(0xFFFFFFFF),
                        backgroundIsDark = false
                    )
                }
            }
        }
    }

    fun formatTimeMs(ms: Int): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d".format(minutes, seconds)
    }
}
