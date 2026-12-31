// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import com.lidesheng.hyperlyric.R
import org.json.JSONObject

/**
 * 构建小米焦点通知附加 Extras（`mFocusNotification` + `miui.focus.param` JSON + `miui.focus.pics`）。
 * 焦点通知本身复用 [NotificationBuilder] 的基础通知，此类只负责 OS2 / OS3 样式的协议载荷。
 */
class FocusNotificationBuilder(
    private val uiState: NotificationBuilder.UiState,
    private val showProgress: Boolean
) {
    private val isOs2: Boolean get() = uiState.focusNotificationType == 1

    fun buildExtras(context: Context, appIconBitmap: Bitmap?): Bundle {
        val extras = Bundle()
        extras.putBoolean("mFocusNotification", true)
        extras.putString("miui.focus.param", build())
        if (uiState.color != 0) {
            extras.putInt("mipush_focus_color", uiState.color)
        }

        val picsBundle = Bundle()
        val albumBitmapForFocus: Bitmap? = when (uiState.islandLeftIconStyle) {
            2 -> uiState.notificationAlbumBitmapCircular?.takeIf { !it.isRecycled }
            else -> uiState.notificationAlbumBitmap?.takeIf { !it.isRecycled }
        }
        val albumIcon = albumBitmapForFocus?.let { Icon.createWithBitmap(it) }
            ?: Icon.createWithResource(context, R.drawable.ic_media_lyric)
        picsBundle.putParcelable(PIC_ALBUM, albumIcon)

        if (uiState.islandLeftIconStyle == 0) {
            val appIcon = appIconBitmap?.takeIf { !it.isRecycled }?.let { Icon.createWithBitmap(it) }
                ?: Icon.createWithResource(context, R.drawable.ic_media_lyric)
            picsBundle.putParcelable(PIC_NOTE, appIcon)
        }

        extras.putBundle("miui.focus.pics", picsBundle)
        return extras
    }

    /**
     * 构建小米焦点通知所需的 JSON 字符串 (param_v2)。
     */
    fun build(): String {
        val paramV2 = JSONObject().apply {
            put("islandFirstFloat", false)
            put("updatable", true)
            put("reopen", "reopen")
            put("isShowNotification", uiState.focusShowNotification)
            put("param_island", buildParamIsland())
            put("baseInfo", buildBaseInfo())
            if (uiState.showAlbumArt) {
                put("picInfo", buildPicInfo(2))
            }
            if (isOs2) {
                applyOs2Fields(this)
            } else {
                applyOs3Fields(this)
            }
            put("aodTitle", uiState.capsuleText)
            put("aodPic", PIC_ALBUM)
        }
        return JSONObject().put("param_v2", paramV2).toString()
    }

    private fun applyOs2Fields(paramV2: JSONObject) {
        if (showProgress) {
            paramV2.put("progressInfo", JSONObject().apply {
                put("progress", uiState.progress)
                val color = if (uiState.progressColorEnabled) getColorHex(uiState.color) else DEFAULT_HEX_COLOR
                val colorEnd = if (uiState.progressColorEnabled) getColorHex(uiState.colorEnd) else DEFAULT_HEX_COLOR
                put("colorProgress", color)
                put("colorProgressEnd", colorEnd)
            })
        }
        paramV2.put("ticker", uiState.capsuleText)
        paramV2.put("tickerPic", PIC_ALBUM)
        paramV2.put("tickerPicDark", PIC_ALBUM)
    }

    private fun applyOs3Fields(paramV2: JSONObject) {
        if (showProgress) {
            paramV2.put("multiProgressInfo", JSONObject().apply {
                put("title", uiState.songInfo)
                put("progress", uiState.progress)
                if (uiState.progressColorEnabled) {
                    put("color", getColorHex(uiState.color))
                }
                if (uiState.songInfoHighlightColorEnabled) {
                    applySongInfoHighlightColors(this)
                }
            })
        }
    }

    private fun buildParamIsland(): JSONObject = JSONObject().apply {
        if (uiState.highlightColorEnabled) {
            put("highlightColor", getColorHex(uiState.color))
        }
        put("bigIslandArea", buildBigIslandArea())
        put("smallIslandArea", buildSmallIslandArea())
    }

    private fun buildBigIslandArea(): JSONObject {
        val style = uiState.islandLeftIconStyle
        val showPic = style in 0..2
        val picKey = if (style == 0) PIC_NOTE else PIC_ALBUM

        val imageTextLeft = JSONObject().apply {
            put("type", 1)
            if (showPic) {
                put("picInfo", buildPicInfo(1, picKey))
            }
            if (!(uiState.disableLyricSplit && showPic)) {
                put("textInfo", JSONObject().apply {
                    put("title", uiState.islandLeft)
                    put("showHighlightColor", uiState.highlightColorEnabled)
                })
            }
        }

        val islandTitleText = JSONObject().apply {
            put("title", uiState.islandRight)
            put("showHighlightColor", uiState.highlightColorEnabled)
        }

        return JSONObject().apply {
            put("imageTextInfoLeft", imageTextLeft)
            put("textInfo", islandTitleText)
        }
    }

    private fun buildSmallIslandArea(): JSONObject {
        val style = uiState.islandLeftIconStyle
        val combinePicInfo = JSONObject().apply {
            if (style in 0..2) {
                val picKey = if (style == 0) PIC_NOTE else PIC_ALBUM
                put("picInfo", buildPicInfo(1, picKey))
            }
            if (showProgress) {
                put("progressInfo", JSONObject().apply {
                    put("progress", uiState.progress)
                    put("colorReach", getColorHex(uiState.colorEnd))
                    put("isCCW", true)
                })
            }
        }
        return JSONObject().put("combinePicInfo", combinePicInfo)
    }

    private fun buildBaseInfo(): JSONObject = JSONObject().apply {
        put("type", 2)
        put("title", uiState.cardTitle)
        put("content", if (isOs2) uiState.songInfo else uiState.cardContent)
        if (uiState.songInfoHighlightColorEnabled) {
            applySongInfoHighlightColors(this)
        }
    }

    private fun applySongInfoHighlightColors(target: JSONObject) {
        val hex = getColorHex(uiState.color)
        target.put("colorTitle", hex)
        target.put("colorTitleDark", hex)
        target.put("colorContent", hex)
        target.put("colorContentDark", hex)
    }

    private fun buildPicInfo(type: Int, picKey: String = PIC_ALBUM): JSONObject = JSONObject().apply {
        put("type", type)
        put("pic", picKey)
        if (type == 2) {
            put("picDark", picKey)
        }
    }

    private fun getColorHex(color: Int): String =
        if (color != 0) String.format("#FF%06X", 0xFFFFFF and color) else DEFAULT_HEX_COLOR

    private companion object {
        const val PIC_ALBUM = "miui.focus.pic_album"
        const val PIC_NOTE = "miui.focus.pic_note"
        const val DEFAULT_HEX_COLOR = "#3482FF"
    }
}
