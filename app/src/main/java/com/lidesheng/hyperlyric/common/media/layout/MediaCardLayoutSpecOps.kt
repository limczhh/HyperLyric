// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import com.lidesheng.hyperlyric.common.CustomFontStore
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * [MediaCardLayoutSpec] 的编辑器变换、查询、对齐与资产引用扩展操作。
 */

fun MediaCardLayoutSpec.isElementVisible(element: MediaLayoutElement): Boolean = when (element) {
    MediaLayoutElement.CANVAS -> true
    MediaLayoutElement.ALBUM_ART -> albumArt.visible
    MediaLayoutElement.TITLE -> title.visible
    MediaLayoutElement.ARTIST -> artist.visible
    MediaLayoutElement.PROGRESS_BAR -> progressBar.visible
    MediaLayoutElement.ELAPSED_TIME -> elapsedTime.visible
    MediaLayoutElement.TOTAL_TIME -> totalTime.visible
    MediaLayoutElement.ACTION_0 -> action0.visible
    MediaLayoutElement.ACTION_1 -> action1.visible
    MediaLayoutElement.ACTION_2 -> action2.visible
    MediaLayoutElement.ACTION_3 -> action3.visible
    MediaLayoutElement.ACTION_4 -> action4.visible
    MediaLayoutElement.SEAMLESS -> seamlessRole != MediaSeamlessRole.NONE && seamless.visible
    MediaLayoutElement.APP_NAME -> appName.visible
    MediaLayoutElement.APP_ICON -> appIcon.visible
    MediaLayoutElement.MUSIC_WAVE -> musicWave.visible
}

fun MediaCardLayoutSpec.elementPosition(element: MediaLayoutElement): Pair<Float, Float>? = when (element) {
    MediaLayoutElement.CANVAS -> null
    MediaLayoutElement.ALBUM_ART -> albumArt.x to albumArt.y
    MediaLayoutElement.TITLE -> title.x to title.y
    MediaLayoutElement.ARTIST -> artist.x to artist.y
    MediaLayoutElement.PROGRESS_BAR -> progressBar.x to progressBar.y
    MediaLayoutElement.ELAPSED_TIME -> elapsedTime.x to elapsedTime.y
    MediaLayoutElement.TOTAL_TIME -> totalTime.x to totalTime.y
    MediaLayoutElement.ACTION_0 -> action0.x to action0.y
    MediaLayoutElement.ACTION_1 -> action1.x to action1.y
    MediaLayoutElement.ACTION_2 -> action2.x to action2.y
    MediaLayoutElement.ACTION_3 -> action3.x to action3.y
    MediaLayoutElement.ACTION_4 -> action4.x to action4.y
    MediaLayoutElement.SEAMLESS -> seamless.x to seamless.y
    MediaLayoutElement.APP_NAME -> appName.x to appName.y
    MediaLayoutElement.APP_ICON -> appIcon.x to appIcon.y
    MediaLayoutElement.MUSIC_WAVE -> musicWave.x to musicWave.y
}

fun MediaCardLayoutSpec.toggleElementVisible(element: MediaLayoutElement): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.CANVAS -> this
    MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(visible = !albumArt.visible))
    MediaLayoutElement.TITLE -> copy(title = title.copy(visible = !title.visible))
    MediaLayoutElement.ARTIST -> copy(artist = artist.copy(visible = !artist.visible))
    MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(visible = !progressBar.visible))
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(visible = !elapsedTime.visible))
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(visible = !totalTime.visible))
    MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(visible = !action0.visible))
    MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(visible = !action1.visible))
    MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(visible = !action2.visible))
    MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(visible = !action3.visible))
    MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(visible = !action4.visible))
    MediaLayoutElement.SEAMLESS -> {
        val currentlyVisible = seamlessRole != MediaSeamlessRole.NONE && seamless.visible
        val nextRole = if (seamlessRole == MediaSeamlessRole.NONE) MediaSeamlessRole.DEVICE_SWITCH else seamlessRole
        copy(
            seamlessRole = nextRole,
            seamless = seamless.copy(visible = !currentlyVisible),
        )
    }
    MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(visible = !appName.visible))
    MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(visible = !appIcon.visible))
    MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(visible = !musicWave.visible))
}

/**
 * 返回组件当前尺寸：
 * - 盒状 / 按钮组件：`(width, height)`；
 * - 文字组件：`(width, fontSize)`（若需要文字容器高度请使用 `textSpecOf(element)?.effectiveHeight()`）。
 */
fun MediaCardLayoutSpec.elementSize(element: MediaLayoutElement): Pair<Float, Float>? = when (element) {
    MediaLayoutElement.CANVAS -> null
    MediaLayoutElement.ALBUM_ART -> albumArt.width to albumArt.height
    MediaLayoutElement.TITLE -> title.width to title.fontSize
    MediaLayoutElement.ARTIST -> artist.width to artist.fontSize
    MediaLayoutElement.PROGRESS_BAR -> progressBar.width to progressBar.height
    MediaLayoutElement.ELAPSED_TIME -> elapsedTime.width to elapsedTime.fontSize
    MediaLayoutElement.TOTAL_TIME -> totalTime.width to totalTime.fontSize
    MediaLayoutElement.ACTION_0 -> action0.width to action0.height
    MediaLayoutElement.ACTION_1 -> action1.width to action1.height
    MediaLayoutElement.ACTION_2 -> action2.width to action2.height
    MediaLayoutElement.ACTION_3 -> action3.width to action3.height
    MediaLayoutElement.ACTION_4 -> action4.width to action4.height
    MediaLayoutElement.SEAMLESS -> seamless.width to seamless.height
    MediaLayoutElement.APP_NAME -> appName.width to appName.fontSize
    MediaLayoutElement.APP_ICON -> appIcon.width to appIcon.height
    MediaLayoutElement.MUSIC_WAVE -> musicWave.width to musicWave.height
}

fun MediaCardLayoutSpec.isTextElement(element: MediaLayoutElement): Boolean = when (element) {
    MediaLayoutElement.TITLE,
    MediaLayoutElement.ARTIST,
    MediaLayoutElement.ELAPSED_TIME,
    MediaLayoutElement.TOTAL_TIME,
    MediaLayoutElement.APP_NAME -> true
    else -> false
}

fun MediaCardLayoutSpec.supportsCustomAsset(element: MediaLayoutElement): Boolean = when (element) {
    MediaLayoutElement.PROGRESS_BAR,
    MediaLayoutElement.ACTION_0,
    MediaLayoutElement.ACTION_1,
    MediaLayoutElement.ACTION_2,
    MediaLayoutElement.ACTION_3,
    MediaLayoutElement.ACTION_4,
    MediaLayoutElement.SEAMLESS,
    MediaLayoutElement.APP_ICON,
    MediaLayoutElement.MUSIC_WAVE -> true
    else -> false
}

fun MediaCardLayoutSpec.supportsTintColor(element: MediaLayoutElement): Boolean =
    element != MediaLayoutElement.CANVAS && element != MediaLayoutElement.ALBUM_ART

fun MediaCardLayoutSpec.supportsCustomize(element: MediaLayoutElement): Boolean = when (element) {
    MediaLayoutElement.ALBUM_ART,
    MediaLayoutElement.APP_ICON,
    MediaLayoutElement.MUSIC_WAVE -> true
    else -> isTextElement(element)
}

fun MediaCardLayoutSpec.referencedCustomAssetIds(): Set<String> = buildSet {
    progressBar.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action0.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action1.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action2.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action2.secondaryAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action3.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    action4.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    seamless.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    appIcon.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
    musicWave.customAssetId?.takeIf { it.isNotBlank() }?.let(::add)
}

fun MediaCardLayoutSpec.remapCustomAssetIds(idMap: Map<String, String>): MediaCardLayoutSpec {
    if (idMap.isEmpty()) return this
    fun mapId(id: String?): String? = id?.let { idMap[it] ?: it }
    return copy(
        progressBar = progressBar.copy(customAssetId = mapId(progressBar.customAssetId)),
        action0 = action0.copy(customAssetId = mapId(action0.customAssetId)),
        action1 = action1.copy(customAssetId = mapId(action1.customAssetId)),
        action2 = action2.copy(
            customAssetId = mapId(action2.customAssetId),
            secondaryAssetId = mapId(action2.secondaryAssetId),
        ),
        action3 = action3.copy(customAssetId = mapId(action3.customAssetId)),
        action4 = action4.copy(customAssetId = mapId(action4.customAssetId)),
        seamless = seamless.copy(customAssetId = mapId(seamless.customAssetId)),
        appIcon = appIcon.copy(customAssetId = mapId(appIcon.customAssetId)),
        musicWave = musicWave.copy(customAssetId = mapId(musicWave.customAssetId)),
    )
}

fun MediaCardLayoutSpec.referencedCustomFontTokens(): Set<String> = buildSet {
    listOf(title, artist, elapsedTime, totalTime, appName).forEach { text ->
        if (text.fontFamily.startsWith(CustomFontStore.TOKEN_PREFIX)) {
            add(text.fontFamily)
        }
    }
}

fun MediaCardLayoutSpec.elementAlpha(element: MediaLayoutElement): Float = when (element) {
    MediaLayoutElement.CANVAS -> 1f
    MediaLayoutElement.ALBUM_ART -> albumArt.alpha
    MediaLayoutElement.TITLE -> title.alpha
    MediaLayoutElement.ARTIST -> artist.alpha
    MediaLayoutElement.PROGRESS_BAR -> progressBar.alpha
    MediaLayoutElement.ELAPSED_TIME -> elapsedTime.alpha
    MediaLayoutElement.TOTAL_TIME -> totalTime.alpha
    MediaLayoutElement.ACTION_0 -> action0.alpha
    MediaLayoutElement.ACTION_1 -> action1.alpha
    MediaLayoutElement.ACTION_2 -> action2.alpha
    MediaLayoutElement.ACTION_3 -> action3.alpha
    MediaLayoutElement.ACTION_4 -> action4.alpha
    MediaLayoutElement.SEAMLESS -> seamless.alpha
    MediaLayoutElement.APP_NAME -> appName.alpha
    MediaLayoutElement.APP_ICON -> appIcon.alpha
    MediaLayoutElement.MUSIC_WAVE -> musicWave.alpha
}

fun MediaCardLayoutSpec.setElementAlpha(element: MediaLayoutElement, alpha: Float): MediaCardLayoutSpec {
    val a = alpha.sane(1f).coerceIn(0f, 1f)
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(alpha = a).clamped())
        MediaLayoutElement.TITLE -> copy(title = title.copy(alpha = a).clamped())
        MediaLayoutElement.ARTIST -> copy(artist = artist.copy(alpha = a).clamped())
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(alpha = a).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(alpha = a).clamped())
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(alpha = a).clamped())
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(alpha = a).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(alpha = a).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(alpha = a).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(alpha = a).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(alpha = a).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(alpha = a).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(alpha = a).clamped())
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(alpha = a).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(alpha = a).clamped())
    }
}

fun MediaCardLayoutSpec.textSpecOf(element: MediaLayoutElement): MediaTextSpec? = when (element) {
    MediaLayoutElement.TITLE -> title
    MediaLayoutElement.ARTIST -> artist
    MediaLayoutElement.ELAPSED_TIME -> elapsedTime
    MediaLayoutElement.TOTAL_TIME -> totalTime
    MediaLayoutElement.APP_NAME -> appName
    else -> null
}

fun MediaCardLayoutSpec.withTextSpec(element: MediaLayoutElement, next: MediaTextSpec): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.TITLE -> copy(title = next.clamped())
    MediaLayoutElement.ARTIST -> copy(artist = next.clamped())
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = next.clamped())
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = next.clamped())
    MediaLayoutElement.APP_NAME -> copy(appName = next.clamped())
    else -> this
}

fun MediaCardLayoutSpec.elementTintColor(element: MediaLayoutElement, forDarkBg: Boolean = true): Int? = when (element) {
    MediaLayoutElement.CANVAS,
    MediaLayoutElement.ALBUM_ART -> null
    MediaLayoutElement.TITLE -> if (forDarkBg) title.color else title.lightColor
    MediaLayoutElement.ARTIST -> if (forDarkBg) artist.color else artist.lightColor
    MediaLayoutElement.PROGRESS_BAR -> if (forDarkBg) progressBar.tintColor else progressBar.lightTintColor
    MediaLayoutElement.ELAPSED_TIME -> if (forDarkBg) elapsedTime.color else elapsedTime.lightColor
    MediaLayoutElement.TOTAL_TIME -> if (forDarkBg) totalTime.color else totalTime.lightColor
    MediaLayoutElement.ACTION_0 -> if (forDarkBg) action0.tintColor else action0.lightTintColor
    MediaLayoutElement.ACTION_1 -> if (forDarkBg) action1.tintColor else action1.lightTintColor
    MediaLayoutElement.ACTION_2 -> if (forDarkBg) action2.tintColor else action2.lightTintColor
    MediaLayoutElement.ACTION_3 -> if (forDarkBg) action3.tintColor else action3.lightTintColor
    MediaLayoutElement.ACTION_4 -> if (forDarkBg) action4.tintColor else action4.lightTintColor
    MediaLayoutElement.SEAMLESS -> if (forDarkBg) seamless.tintColor else seamless.lightTintColor
    MediaLayoutElement.APP_NAME -> if (forDarkBg) appName.color else appName.lightColor
    MediaLayoutElement.APP_ICON -> if (forDarkBg) appIcon.tintColor else appIcon.lightTintColor
    MediaLayoutElement.MUSIC_WAVE -> if (forDarkBg) musicWave.tintColor else musicWave.lightTintColor
}

fun MediaCardLayoutSpec.setElementTintColor(
    element: MediaLayoutElement,
    color: Int?,
    forDarkBg: Boolean = true,
): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.CANVAS,
    MediaLayoutElement.ALBUM_ART -> this
    MediaLayoutElement.TITLE -> copy(title = if (forDarkBg) title.copy(color = color) else title.copy(lightColor = color))
    MediaLayoutElement.ARTIST -> copy(artist = if (forDarkBg) artist.copy(color = color) else artist.copy(lightColor = color))
    MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = if (forDarkBg) progressBar.copy(tintColor = color) else progressBar.copy(lightTintColor = color))
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = if (forDarkBg) elapsedTime.copy(color = color) else elapsedTime.copy(lightColor = color))
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = if (forDarkBg) totalTime.copy(color = color) else totalTime.copy(lightColor = color))
    MediaLayoutElement.ACTION_0 -> copy(action0 = if (forDarkBg) action0.copy(tintColor = color) else action0.copy(lightTintColor = color))
    MediaLayoutElement.ACTION_1 -> copy(action1 = if (forDarkBg) action1.copy(tintColor = color) else action1.copy(lightTintColor = color))
    MediaLayoutElement.ACTION_2 -> copy(action2 = if (forDarkBg) action2.copy(tintColor = color) else action2.copy(lightTintColor = color))
    MediaLayoutElement.ACTION_3 -> copy(action3 = if (forDarkBg) action3.copy(tintColor = color) else action3.copy(lightTintColor = color))
    MediaLayoutElement.ACTION_4 -> copy(action4 = if (forDarkBg) action4.copy(tintColor = color) else action4.copy(lightTintColor = color))
    MediaLayoutElement.SEAMLESS -> copy(seamless = if (forDarkBg) seamless.copy(tintColor = color) else seamless.copy(lightTintColor = color))
    MediaLayoutElement.APP_NAME -> copy(appName = if (forDarkBg) appName.copy(color = color) else appName.copy(lightColor = color))
    MediaLayoutElement.APP_ICON -> copy(appIcon = if (forDarkBg) appIcon.copy(tintColor = color) else appIcon.copy(lightTintColor = color))
    MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = if (forDarkBg) musicWave.copy(tintColor = color) else musicWave.copy(lightTintColor = color))
}

fun MediaCardLayoutSpec.elementCustomAssetId(element: MediaLayoutElement): String? = when (element) {
    MediaLayoutElement.PROGRESS_BAR -> progressBar.customAssetId
    MediaLayoutElement.ACTION_0 -> action0.customAssetId
    MediaLayoutElement.ACTION_1 -> action1.customAssetId
    MediaLayoutElement.ACTION_2 -> action2.customAssetId
    MediaLayoutElement.ACTION_3 -> action3.customAssetId
    MediaLayoutElement.ACTION_4 -> action4.customAssetId
    MediaLayoutElement.SEAMLESS -> seamless.customAssetId
    MediaLayoutElement.APP_ICON -> appIcon.customAssetId
    MediaLayoutElement.MUSIC_WAVE -> musicWave.customAssetId
    else -> null
}

fun MediaCardLayoutSpec.setElementCustomAssetId(element: MediaLayoutElement, assetId: String?): MediaCardLayoutSpec {
    val clean = assetId?.trim()?.takeIf { it.isNotEmpty() }
    return when (element) {
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(customAssetId = clean))
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(customAssetId = clean))
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(customAssetId = clean))
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(customAssetId = clean))
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(customAssetId = clean))
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(customAssetId = clean))
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(customAssetId = clean))
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(customAssetId = clean))
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(customAssetId = clean))
        else -> this
    }
}

fun MediaCardLayoutSpec.elementSecondaryAssetId(element: MediaLayoutElement): String? = when (element) {
    MediaLayoutElement.ACTION_2 -> action2.secondaryAssetId
    else -> null
}

fun MediaCardLayoutSpec.setElementSecondaryAssetId(element: MediaLayoutElement, assetId: String?): MediaCardLayoutSpec {
    val clean = assetId?.trim()?.takeIf { it.isNotEmpty() }
    return when (element) {
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(secondaryAssetId = clean))
        else -> this
    }
}

fun MediaCardLayoutSpec.resizeElement(
    element: MediaLayoutElement,
    dw: Float,
    dh: Float,
): MediaCardLayoutSpec {
    fun resizeText(t: MediaTextSpec): MediaTextSpec {
        val baseH = t.effectiveHeight()
        val nextH = if (abs(dh) > 0.001f) {
            (baseH + dh).coerceIn(MediaTextSpec.Limits.HEIGHT_MIN, MediaTextSpec.Limits.HEIGHT_MAX)
        } else {
            t.height
        }
        return t.copy(width = t.width + dw, height = nextH).clamped()
    }
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(width = albumArt.width + dw, height = albumArt.height + dh).clamped())
        MediaLayoutElement.TITLE -> copy(title = resizeText(title))
        MediaLayoutElement.ARTIST -> copy(artist = resizeText(artist))
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(width = progressBar.width + dw, height = progressBar.height + dh).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = resizeText(elapsedTime))
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = resizeText(totalTime))
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(width = action0.width + dw, height = action0.height + dh).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(width = action1.width + dw, height = action1.height + dh).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(width = action2.width + dw, height = action2.height + dh).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(width = action3.width + dw, height = action3.height + dh).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(width = action4.width + dw, height = action4.height + dh).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(width = seamless.width + dw, height = seamless.height + dh).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = resizeText(appName))
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(width = appIcon.width + dw, height = appIcon.height + dh).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(width = musicWave.width + dw, height = musicWave.height + dh).clamped())
    }
}

fun MediaCardLayoutSpec.setElementSize(element: MediaLayoutElement, w: Float, h: Float): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.CANVAS -> this
    MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(width = w, height = h).clamped())
    MediaLayoutElement.TITLE -> copy(title = title.copy(width = w, height = h).clamped())
    MediaLayoutElement.ARTIST -> copy(artist = artist.copy(width = w, height = h).clamped())
    MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(width = w, height = h).clamped())
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(width = w, height = h).clamped())
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(width = w, height = h).clamped())
    MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(width = w, height = h).clamped())
    MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(width = w, height = h).clamped())
    MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(width = w, height = h).clamped())
    MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(width = w, height = h).clamped())
    MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(width = w, height = h).clamped())
    MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(width = w, height = h).clamped())
    MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(width = w, height = h).clamped())
    MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(width = w, height = h).clamped())
    MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(width = w, height = h).clamped())
}

/**
 * 等比缩放指定元素（供尺寸面板右侧的竖直速度滑杆调用）：
 * - 盒状 / 按钮元素：按当前宽高比同比增减宽高；
 * - 文字元素：同步缩放字号、区域宽度与显式高度。
 */
fun MediaCardLayoutSpec.scaleElementProportionally(element: MediaLayoutElement, deltaUnits: Float): MediaCardLayoutSpec {
    if (deltaUnits == 0f || deltaUnits.isNaN() || deltaUnits.isInfinite()) return this
    fun scaleBox(b: MediaBoxSpec): MediaBoxSpec {
        val base = maxOf(b.width, b.height, 1f)
        val ratio = ((base + deltaUnits) / base).coerceIn(0.2f, 5f)
        return b.copy(width = b.width * ratio, height = b.height * ratio).clamped()
    }
    fun scaleButton(b: MediaButtonSpec): MediaButtonSpec {
        val base = maxOf(b.width, b.height, 1f)
        val ratio = ((base + deltaUnits) / base).coerceIn(0.2f, 5f)
        return b.copy(width = b.width * ratio, height = b.height * ratio).clamped()
    }
    fun scaleText(t: MediaTextSpec): MediaTextSpec {
        val baseFont = t.fontSize.coerceAtLeast(1f)
        val nextFont = (t.fontSize + deltaUnits * 0.25f)
            .coerceIn(MediaTextSpec.Limits.FONT_MIN, MediaTextSpec.Limits.FONT_MAX)
        val ratio = nextFont / baseFont
        return t.copy(
            width = t.width * ratio,
            height = if (t.height > 0f) t.height * ratio else 0f,
            fontSize = nextFont,
        ).clamped()
    }
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = scaleBox(albumArt))
        MediaLayoutElement.TITLE -> copy(title = scaleText(title))
        MediaLayoutElement.ARTIST -> copy(artist = scaleText(artist))
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = scaleBox(progressBar))
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = scaleText(elapsedTime))
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = scaleText(totalTime))
        MediaLayoutElement.ACTION_0 -> copy(action0 = scaleButton(action0))
        MediaLayoutElement.ACTION_1 -> copy(action1 = scaleButton(action1))
        MediaLayoutElement.ACTION_2 -> copy(action2 = scaleButton(action2))
        MediaLayoutElement.ACTION_3 -> copy(action3 = scaleButton(action3))
        MediaLayoutElement.ACTION_4 -> copy(action4 = scaleButton(action4))
        MediaLayoutElement.SEAMLESS -> copy(seamless = scaleButton(seamless))
        MediaLayoutElement.APP_NAME -> copy(appName = scaleText(appName))
        MediaLayoutElement.APP_ICON -> copy(appIcon = scaleBox(appIcon))
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = scaleBox(musicWave))
    }
}

fun MediaCardLayoutSpec.snapElementSize(element: MediaLayoutElement, step: Float = 0.5f): MediaCardLayoutSpec {
    fun snap(v: Float): Float = (v / step).roundToInt() * step
    fun snapText(t: MediaTextSpec): MediaTextSpec = t.copy(
        width = snap(t.width),
        height = if (t.height > 0f) snap(t.height) else 0f,
        fontSize = snap(t.fontSize),
    ).clamped()
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(width = snap(albumArt.width), height = snap(albumArt.height)).clamped())
        MediaLayoutElement.TITLE -> copy(title = snapText(title))
        MediaLayoutElement.ARTIST -> copy(artist = snapText(artist))
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(width = snap(progressBar.width), height = snap(progressBar.height)).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = snapText(elapsedTime))
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = snapText(totalTime))
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(width = snap(action0.width), height = snap(action0.height)).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(width = snap(action1.width), height = snap(action1.height)).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(width = snap(action2.width), height = snap(action2.height)).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(width = snap(action3.width), height = snap(action3.height)).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(width = snap(action4.width), height = snap(action4.height)).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(width = snap(seamless.width), height = snap(seamless.height)).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = snapText(appName))
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(width = snap(appIcon.width), height = snap(appIcon.height)).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(width = snap(musicWave.width), height = snap(musicWave.height)).clamped())
    }
}

fun MediaCardLayoutSpec.setElementPosition(element: MediaLayoutElement, x: Float, y: Float): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.CANVAS -> this
    MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(x = x, y = y).clamped())
    MediaLayoutElement.TITLE -> copy(title = title.copy(x = x, y = y).clamped())
    MediaLayoutElement.ARTIST -> copy(artist = artist.copy(x = x, y = y).clamped())
    MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(x = x, y = y).clamped())
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(x = x, y = y).clamped())
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(x = x, y = y).clamped())
    MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(x = x, y = y).clamped())
    MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(x = x, y = y).clamped())
    MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(x = x, y = y).clamped())
    MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(x = x, y = y).clamped())
    MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(x = x, y = y).clamped())
    MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(x = x, y = y).clamped())
    MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(x = x, y = y).clamped())
    MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(x = x, y = y).clamped())
    MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(x = x, y = y).clamped())
}

/**
 * 将内置预设中复用的槽位（如 ColorOS 的 action4 设备切换、OneUI 的 seamless 应用身份）
 * 展开为编辑器中完全正交的独立组件：设备切换按钮、独立应用图标、独立应用名称、5 个独立动作按钮。
 */
fun MediaCardLayoutSpec.normalizedForEditor(): MediaCardLayoutSpec {
    var next = clamped()
    if (next.seamlessRole == MediaSeamlessRole.APP_ICON && next.seamless.visible) {
        next = next.copy(
            appIcon = MediaBoxSpec(
                visible = true,
                x = next.seamless.x,
                y = next.seamless.y,
                width = next.seamless.width,
                height = next.seamless.height,
            ),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = next.seamless.copy(visible = false),
        )
    } else if (next.seamlessRole == MediaSeamlessRole.APP_IDENTITY && next.seamless.visible) {
        val iconSz = next.oneUiIdentityIconSize
        val gap = next.oneUiIdentityGap
        next = next.copy(
            appIcon = MediaBoxSpec(
                visible = true,
                x = next.seamless.x,
                y = next.seamless.y + ((next.seamless.height - iconSz) * 0.5f).coerceAtLeast(0f),
                width = iconSz,
                height = iconSz,
            ),
            appName = MediaTextSpec(
                visible = true,
                x = next.seamless.x + iconSz + gap,
                y = next.seamless.y + ((next.seamless.height - next.oneUiIdentityTextSize * 1.2f) * 0.5f).coerceAtLeast(0f),
                width = (next.seamless.width - iconSz - gap).coerceAtLeast(32f),
                fontSize = next.oneUiIdentityTextSize,
                align = MediaTextAlign.START,
            ),
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = next.seamless.copy(visible = false),
        )
    } else if (next.seamlessRole == MediaSeamlessRole.NONE) {
        next = next.copy(
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = next.seamless.copy(visible = false),
        )
    }

    if (next.action4AsDeviceSwitch) {
        next = next.copy(
            seamlessRole = MediaSeamlessRole.DEVICE_SWITCH,
            seamless = next.action4.copy(visible = next.action4.visible),
            action4AsDeviceSwitch = false,
            action4 = next.action4.copy(visible = false),
        )
    }
    return next.clamped()
}

fun MediaCardLayoutSpec.translateElement(element: MediaLayoutElement, dx: Float, dy: Float): MediaCardLayoutSpec = when (element) {
    MediaLayoutElement.CANVAS -> this
    MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(x = albumArt.x + dx, y = albumArt.y + dy).clamped())
    MediaLayoutElement.TITLE -> copy(title = title.copy(x = title.x + dx, y = title.y + dy).clamped())
    MediaLayoutElement.ARTIST -> copy(artist = artist.copy(x = artist.x + dx, y = artist.y + dy).clamped())
    MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(x = progressBar.x + dx, y = progressBar.y + dy).clamped())
    MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(x = elapsedTime.x + dx, y = elapsedTime.y + dy).clamped())
    MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(x = totalTime.x + dx, y = totalTime.y + dy).clamped())
    MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(x = action0.x + dx, y = action0.y + dy).clamped())
    MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(x = action1.x + dx, y = action1.y + dy).clamped())
    MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(x = action2.x + dx, y = action2.y + dy).clamped())
    MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(x = action3.x + dx, y = action3.y + dy).clamped())
    MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(x = action4.x + dx, y = action4.y + dy).clamped())
    MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(x = seamless.x + dx, y = seamless.y + dy).clamped())
    MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(x = appName.x + dx, y = appName.y + dy).clamped())
    MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(x = appIcon.x + dx, y = appIcon.y + dy).clamped())
    MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(x = musicWave.x + dx, y = musicWave.y + dy).clamped())
}

fun MediaCardLayoutSpec.snapElementPosition(element: MediaLayoutElement, step: Float = 0.5f): MediaCardLayoutSpec {
    fun snap(v: Float): Float = (v / step).roundToInt() * step
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(x = snap(albumArt.x), y = snap(albumArt.y)).clamped())
        MediaLayoutElement.TITLE -> copy(title = title.copy(x = snap(title.x), y = snap(title.y)).clamped())
        MediaLayoutElement.ARTIST -> copy(artist = artist.copy(x = snap(artist.x), y = snap(artist.y)).clamped())
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(x = snap(progressBar.x), y = snap(progressBar.y)).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(x = snap(elapsedTime.x), y = snap(elapsedTime.y)).clamped())
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(x = snap(totalTime.x), y = snap(totalTime.y)).clamped())
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(x = snap(action0.x), y = snap(action0.y)).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(x = snap(action1.x), y = snap(action1.y)).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(x = snap(action2.x), y = snap(action2.y)).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(x = snap(action3.x), y = snap(action3.y)).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(x = snap(action4.x), y = snap(action4.y)).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(x = snap(seamless.x), y = snap(seamless.y)).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(x = snap(appName.x), y = snap(appName.y)).clamped())
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(x = snap(appIcon.x), y = snap(appIcon.y)).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(x = snap(musicWave.x), y = snap(musicWave.y)).clamped())
    }
}

fun MediaCardLayoutSpec.centerElementHorizontally(element: MediaLayoutElement): MediaCardLayoutSpec {
    fun centerX(w: Float): Float = ((MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH - w) * 0.5f * 2f).roundToInt() / 2f
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(x = centerX(albumArt.width)).clamped())
        MediaLayoutElement.TITLE -> copy(title = title.copy(x = centerX(title.width)).clamped())
        MediaLayoutElement.ARTIST -> copy(artist = artist.copy(x = centerX(artist.width)).clamped())
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(x = centerX(progressBar.width)).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(x = centerX(elapsedTime.width)).clamped())
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(x = centerX(totalTime.width)).clamped())
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(x = centerX(action0.width)).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(x = centerX(action1.width)).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(x = centerX(action2.width)).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(x = centerX(action3.width)).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(x = centerX(action4.width)).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(x = centerX(seamless.width)).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(x = centerX(appName.width)).clamped())
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(x = centerX(appIcon.width)).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(x = centerX(musicWave.width)).clamped())
    }
}

fun MediaCardLayoutSpec.centerElementVertically(element: MediaLayoutElement): MediaCardLayoutSpec {
    fun centerY(h: Float): Float = ((cardHeight - h) * 0.5f * 2f).roundToInt() / 2f
    return when (element) {
        MediaLayoutElement.CANVAS -> this
        MediaLayoutElement.ALBUM_ART -> copy(albumArt = albumArt.copy(y = centerY(albumArt.height)).clamped())
        MediaLayoutElement.TITLE -> copy(title = title.copy(y = centerY(title.effectiveHeight(1.28f))).clamped())
        MediaLayoutElement.ARTIST -> copy(artist = artist.copy(y = centerY(artist.effectiveHeight(1.28f))).clamped())
        MediaLayoutElement.PROGRESS_BAR -> copy(progressBar = progressBar.copy(y = centerY(progressBar.height)).clamped())
        MediaLayoutElement.ELAPSED_TIME -> copy(elapsedTime = elapsedTime.copy(y = centerY(elapsedTime.effectiveHeight(1.25f))).clamped())
        MediaLayoutElement.TOTAL_TIME -> copy(totalTime = totalTime.copy(y = centerY(totalTime.effectiveHeight(1.25f))).clamped())
        MediaLayoutElement.ACTION_0 -> copy(action0 = action0.copy(y = centerY(action0.height)).clamped())
        MediaLayoutElement.ACTION_1 -> copy(action1 = action1.copy(y = centerY(action1.height)).clamped())
        MediaLayoutElement.ACTION_2 -> copy(action2 = action2.copy(y = centerY(action2.height)).clamped())
        MediaLayoutElement.ACTION_3 -> copy(action3 = action3.copy(y = centerY(action3.height)).clamped())
        MediaLayoutElement.ACTION_4 -> copy(action4 = action4.copy(y = centerY(action4.height)).clamped())
        MediaLayoutElement.SEAMLESS -> copy(seamless = seamless.copy(y = centerY(seamless.height)).clamped())
        MediaLayoutElement.APP_NAME -> copy(appName = appName.copy(y = centerY(appName.effectiveHeight(1.25f))).clamped())
        MediaLayoutElement.APP_ICON -> copy(appIcon = appIcon.copy(y = centerY(appIcon.height)).clamped())
        MediaLayoutElement.MUSIC_WAVE -> copy(musicWave = musicWave.copy(y = centerY(musicWave.height)).clamped())
    }
}

private fun MediaCardLayoutSpec.elementBounds(element: MediaLayoutElement): FloatArray? = when (element) {
    MediaLayoutElement.CANVAS -> null
    MediaLayoutElement.ALBUM_ART -> floatArrayOf(albumArt.x, albumArt.y, albumArt.x + albumArt.width, albumArt.y + albumArt.height)
    MediaLayoutElement.TITLE -> floatArrayOf(title.x, title.y, title.x + title.width, title.y + title.effectiveHeight(1.28f))
    MediaLayoutElement.ARTIST -> floatArrayOf(artist.x, artist.y, artist.x + artist.width, artist.y + artist.effectiveHeight(1.28f))
    MediaLayoutElement.PROGRESS_BAR -> floatArrayOf(progressBar.x, progressBar.y, progressBar.x + progressBar.width, progressBar.y + progressBar.height)
    MediaLayoutElement.ELAPSED_TIME -> floatArrayOf(elapsedTime.x, elapsedTime.y, elapsedTime.x + elapsedTime.width, elapsedTime.y + elapsedTime.effectiveHeight(1.25f))
    MediaLayoutElement.TOTAL_TIME -> floatArrayOf(totalTime.x, totalTime.y, totalTime.x + totalTime.width, totalTime.y + totalTime.effectiveHeight(1.25f))
    MediaLayoutElement.ACTION_0 -> floatArrayOf(action0.x, action0.y, action0.x + action0.width, action0.y + action0.height)
    MediaLayoutElement.ACTION_1 -> floatArrayOf(action1.x, action1.y, action1.x + action1.width, action1.y + action1.height)
    MediaLayoutElement.ACTION_2 -> floatArrayOf(action2.x, action2.y, action2.x + action2.width, action2.y + action2.height)
    MediaLayoutElement.ACTION_3 -> floatArrayOf(action3.x, action3.y, action3.x + action3.width, action3.y + action3.height)
    MediaLayoutElement.ACTION_4 -> floatArrayOf(action4.x, action4.y, action4.x + action4.width, action4.y + action4.height)
    MediaLayoutElement.SEAMLESS -> floatArrayOf(seamless.x, seamless.y, seamless.x + seamless.width, seamless.y + seamless.height)
    MediaLayoutElement.APP_NAME -> floatArrayOf(appName.x, appName.y, appName.x + appName.width, appName.y + appName.effectiveHeight(1.25f))
    MediaLayoutElement.APP_ICON -> floatArrayOf(appIcon.x, appIcon.y, appIcon.x + appIcon.width, appIcon.y + appIcon.height)
    MediaLayoutElement.MUSIC_WAVE -> floatArrayOf(musicWave.x, musicWave.y, musicWave.x + musicWave.width, musicWave.y + musicWave.height)
}

/**
 * 多选水平居中：按选区整体包围盒中心平移，保持组件间相对间距不变；单选时等同于 [centerElementHorizontally]。
 */
fun MediaCardLayoutSpec.centerElementsHorizontally(elements: Collection<MediaLayoutElement>): MediaCardLayoutSpec {
    val targets = elements.filter { it != MediaLayoutElement.CANVAS }
    if (targets.isEmpty()) return this
    if (targets.size == 1) return centerElementHorizontally(targets.first())
    val bounds = targets.mapNotNull(::elementBounds)
    if (bounds.isEmpty()) return this
    val minLeft = bounds.minOf { it[0] }
    val maxRight = bounds.maxOf { it[2] }
    val deltaX = (((MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH - (minLeft + maxRight)) * 0.5f) * 2f).roundToInt() / 2f
    var next = this
    targets.forEach { el -> next = next.translateElement(el, deltaX, 0f) }
    return next
}

/**
 * 多选垂直居中：按选区整体包围盒中心平移，保持组件间相对间距不变；单选时等同于 [centerElementVertically]。
 */
fun MediaCardLayoutSpec.centerElementsVertically(elements: Collection<MediaLayoutElement>): MediaCardLayoutSpec {
    val targets = elements.filter { it != MediaLayoutElement.CANVAS }
    if (targets.isEmpty()) return this
    if (targets.size == 1) return centerElementVertically(targets.first())
    val bounds = targets.mapNotNull(::elementBounds)
    if (bounds.isEmpty()) return this
    val minTop = bounds.minOf { it[1] }
    val maxBottom = bounds.maxOf { it[3] }
    val deltaY = (((cardHeight - (minTop + maxBottom)) * 0.5f) * 2f).roundToInt() / 2f
    var next = this
    targets.forEach { el -> next = next.translateElement(el, 0f, deltaY) }
    return next
}

fun MediaCardLayoutSpec.isCenterAligned(
    element: MediaLayoutElement,
    tolerance: Float = 1.5f,
): Pair<Boolean, Boolean> {
    val b = elementBounds(element) ?: return false to false
    val midX = MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH * 0.5f
    val midY = cardHeight * 0.5f
    val cx = (b[0] + b[2]) * 0.5f
    val cy = (b[1] + b[3]) * 0.5f
    return (abs(cx - midX) <= tolerance) to (abs(cy - midY) <= tolerance)
}
