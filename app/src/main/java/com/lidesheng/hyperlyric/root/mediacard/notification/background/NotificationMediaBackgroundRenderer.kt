// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.notification.background

import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.util.LruCache
import androidx.core.graphics.createBitmap
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.color.ColorExtractor
import com.lidesheng.hyperlyric.common.media.background.MediaBackgroundBitmapRenderer
import com.lidesheng.hyperlyric.common.media.background.MediaFlowTone
import com.lidesheng.hyperlyric.common.media.background.MediaSoftArtworkFactory
import com.lidesheng.hyperlyric.root.mediacard.shared.MediaCardForegroundColorSource

internal data class NotificationMediaColorConfig(
    /** Tone measured from the final rendered background bitmap. */
    val backgroundIsDark: Boolean,
    val foregroundSource: MediaCardForegroundColorSource? = null
)

private data class BaseBackgroundColors(
    val backgroundStart: Int,
    val backgroundEnd: Int
)

internal data class RenderedNotificationMediaBackground(
    val bitmap: Bitmap,
    val colors: NotificationMediaColorConfig,
    val artworkFingerprint: Long
)

internal class NotificationMediaBackgroundRenderer(
    private val classLoader: ClassLoader
) {
    private val monet = MonetApi.create(classLoader)
    private val cacheLock = Any()

    @Volatile
    private var closed = false
    private val profileCache = LruCache<Long, ArtworkProfile>(12)
    private val renderCache = object : LruCache<RenderCacheKey, CachedBackground>(8) {
        override fun entryRemoved(
            evicted: Boolean,
            key: RenderCacheKey,
            oldValue: CachedBackground,
            newValue: CachedBackground?
        ) {
            if (oldValue.bitmap !== newValue?.bitmap && !oldValue.bitmap.isRecycled) {
                oldValue.bitmap.recycle()
            }
        }
    }

    fun close() {
        synchronized(cacheLock) {
            closed = true
            renderCache.evictAll()
            profileCache.evictAll()
        }
    }

    fun render(
        context: Context,
        artworkIcon: Icon?,
        packageName: String,
        style: Int,
        blurAmount: Int,
        autoInvert: Boolean,
        softCoverTone: Int,
        width: Int,
        height: Int
    ): RenderedNotificationMediaBackground? {
        val artwork = runCatching {
            artworkIcon?.loadDrawable(context)
                ?: context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        return renderArtwork(
            context,
            artwork,
            style,
            blurAmount,
            autoInvert,
            softCoverTone,
            width,
            height
        )
    }

    fun renderDrawable(
        context: Context,
        artworkDrawable: Drawable?,
        packageName: String,
        style: Int,
        blurAmount: Int,
        autoInvert: Boolean,
        softCoverTone: Int,
        width: Int,
        height: Int
    ): RenderedNotificationMediaBackground? {
        val artwork = runCatching {
            artworkDrawable?.constantState
                ?.newDrawable(context.resources)
                ?.mutate()
                ?: artworkDrawable
                ?: context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        return renderArtwork(
            context,
            artwork,
            style,
            blurAmount,
            autoInvert,
            softCoverTone,
            width,
            height
        )
    }

    private fun renderArtwork(
        context: Context,
        artwork: Drawable,
        style: Int,
        blurAmount: Int,
        autoInvert: Boolean,
        softCoverTone: Int,
        width: Int,
        height: Int
    ): RenderedNotificationMediaBackground? {
        if (closed || width <= 0 || height <= 0) return null
        val source = artwork.toBitmapSafe() ?: return null
        val fingerprint = MediaBackgroundBitmapRenderer.fingerprint(source)
        val darkMode = context.resources.configuration.uiMode and 0x30 == 0x20
        val cacheKey = RenderCacheKey(
            fingerprint,
            style,
            blurAmount,
            autoInvert,
            softCoverTone,
            darkMode,
            width,
            height
        )
        cachedBackground(cacheKey)?.let { cached ->
            source.recycle()
            return cached
        }
        val profile = artworkProfile(source, fingerprint) ?: run {
            source.recycle()
            return null
        }
        val baseColors = colorConfig(style, profile, autoInvert, softCoverTone)
        val result = when (style) {
            1 -> MediaBackgroundBitmapRenderer.renderCoverArt(
                artwork = source,
                backgroundStart = baseColors.backgroundStart,
                darkMode = darkMode,
                seed = (fingerprint xor (fingerprint ushr 32)).toInt(),
                width = width,
                height = height,
                blur = { bmp, radius -> bmp.hardwareBlur(radius) }
            )

            2 -> MediaBackgroundBitmapRenderer.renderBlurredCover(
                artwork = source,
                backgroundStart = baseColors.backgroundStart,
                backgroundEnd = baseColors.backgroundEnd,
                blurAmount = blurAmount,
                width = width,
                height = height,
                blur = { bmp, radius -> bmp.hardwareBlur(radius) }
            )

            3 -> MediaBackgroundBitmapRenderer.renderRadialGradient(
                artwork = source,
                backgroundStart = baseColors.backgroundStart,
                backgroundEnd = baseColors.backgroundEnd,
                width = width,
                height = height
            )

            4 -> MediaBackgroundBitmapRenderer.renderLinearGradient(
                artwork = source,
                backgroundStart = baseColors.backgroundStart,
                width = width,
                height = height
            )

            5 -> MediaBackgroundBitmapRenderer.renderSoftCover(
                source = source,
                rawColors = profile.rawColors,
                softCoverTone = softCoverTone,
                width = width,
                height = height,
                densityDpi = context.resources.configuration.densityDpi
            )

            else -> null
        }
        source.recycle()
        result ?: return null
        val colors = NotificationMediaColorConfig(
            backgroundIsDark = MediaBackgroundBitmapRenderer.calculateBrightness(result) < 192f,
            foregroundSource = when (style) {
                1 -> MediaCardForegroundColorSource.Monet(
                    primary = profile.palette.accent1[2]
                )

                2 -> MediaCardForegroundColorSource.Monet(
                    primary = profile.palette.neutral1[1],
                    secondary = profile.palette.neutral2[3]
                )

                3 -> MediaCardForegroundColorSource.Monet(
                    primary = profile.palette.neutral1[1],
                    secondary = profile.palette.neutral2[3]
                )

                4 -> {
                    val reverse = autoInvert && profile.brightness >= 192f
                    MediaCardForegroundColorSource.Monet(
                        primary = profile.palette.accent1[if (reverse) 8 else 2]
                    )
                }

                5 -> null

                else -> null
            }
        )
        cacheBackground(cacheKey, result, colors)
        return RenderedNotificationMediaBackground(result, colors, fingerprint)
    }

    private fun colorConfig(
        style: Int,
        profile: ArtworkProfile,
        autoInvert: Boolean,
        softCoverTone: Int
    ): BaseBackgroundColors {
        val palette = profile.palette
        return when (style) {
            1 -> BaseBackgroundColors(
                backgroundStart = palette.accent1[8],
                backgroundEnd = palette.accent1[8]
            )

            2, 3 -> BaseBackgroundColors(
                backgroundStart = palette.accent2[9],
                backgroundEnd = palette.accent1[9]
            )

            4 -> {
                val reverse = autoInvert && profile.brightness >= 192f
                val background = palette.accent1[if (reverse) 3 else 8]
                BaseBackgroundColors(
                    backgroundStart = background,
                    backgroundEnd = background
                )
            }

            5 -> {
                val tone = if (softCoverTone == RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT) {
                    MediaFlowTone.LIGHT
                } else {
                    MediaFlowTone.DARK
                }
                val surface = MediaSoftArtworkFactory.appearance(tone).surface
                BaseBackgroundColors(
                    backgroundStart = surface,
                    backgroundEnd = surface
                )
            }

            else -> BaseBackgroundColors(
                backgroundStart = Color.BLACK,
                backgroundEnd = Color.BLACK
            )
        }
    }

    private fun artworkProfile(bitmap: Bitmap, fingerprint: Long): ArtworkProfile? {
        synchronized(cacheLock) {
            profileCache.get(fingerprint)?.let { return it }
        }
        val extracted = ColorExtractor.extractThemePalette(bitmap, 3).rawColors
        val wallpaperColors = runCatching {
            WallpaperColors.fromBitmap(bitmap)
        }.getOrElse {
            if (extracted.isEmpty()) return null
            WallpaperColors(
                Color.valueOf(extracted[0]),
                extracted.getOrNull(1)?.let { Color.valueOf(it) },
                extracted.getOrNull(2)?.let { Color.valueOf(it) }
            )
        }
        val palette = monet.palette(wallpaperColors) ?: return null
        val profile = ArtworkProfile(
            palette,
            MediaBackgroundBitmapRenderer.calculateBrightness(bitmap),
            extracted.toList()
        )
        synchronized(cacheLock) {
            if (!closed) profileCache.put(fingerprint, profile)
        }
        return profile
    }

    private fun cachedBackground(key: RenderCacheKey): RenderedNotificationMediaBackground? {
        return synchronized(cacheLock) {
            if (closed) return@synchronized null
            renderCache.get(key)?.let { cached ->
                RenderedNotificationMediaBackground(
                    cached.bitmap.copy(Bitmap.Config.ARGB_8888, true),
                    cached.colors,
                    key.fingerprint
                )
            }
        }
    }

    private fun cacheBackground(
        key: RenderCacheKey,
        bitmap: Bitmap,
        colors: NotificationMediaColorConfig
    ) {
        synchronized(cacheLock) {
            if (closed) return
            val cacheBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            renderCache.put(key, CachedBackground(cacheBitmap, colors))
        }
    }

    private fun Drawable.toBitmapSafe(): Bitmap? {
        val width = intrinsicWidth.takeIf { it > 0 } ?: return null
        val height = intrinsicHeight.takeIf { it > 0 } ?: return null
        return runCatching {
            val bitmap = createBitmap(width, height)
            val originalBounds = Rect(bounds)
            try {
                setBounds(0, 0, width, height)
                draw(Canvas(bitmap))
            } finally {
                bounds = originalBounds
            }
            bitmap
        }.getOrNull()
    }

    private fun Bitmap.hardwareBlur(radius: Float): Bitmap {
        val reader = ImageReader.newInstance(
            width, height, PixelFormat.RGBA_8888, 1,
            HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        )
        val node = RenderNode("HyperLyricMediaBlur")
        val renderer = HardwareRenderer()
        try {
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            node.setPosition(0, 0, width, height)
            node.setRenderEffect(
                RenderEffect.createBlurEffect(
                    radius,
                    radius,
                    Shader.TileMode.MIRROR
                )
            )
            node.beginRecording().also { canvas ->
                canvas.drawBitmap(this, 0f, 0f, null)
                node.endRecording()
            }
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            reader.acquireNextImage().use { image ->
                val buffer = image?.hardwareBuffer ?: error("No blur output buffer")
                buffer.use {
                    return Bitmap.wrapHardwareBuffer(buffer, null)
                        ?.copy(Bitmap.Config.ARGB_8888, false)
                        ?: error("Unable to copy blur output")
                }
            }
        } finally {
            node.discardDisplayList()
            renderer.destroy()
            reader.close()
        }
    }

    private data class ArtworkProfile(
        val palette: MonetPalette,
        val brightness: Float,
        val rawColors: List<Int>
    )

    private data class CachedBackground(
        val bitmap: Bitmap,
        val colors: NotificationMediaColorConfig
    )

    private data class RenderCacheKey(
        val fingerprint: Long,
        val style: Int,
        val blurAmount: Int,
        val autoInvert: Boolean,
        val softCoverTone: Int,
        val darkMode: Boolean,
        val width: Int,
        val height: Int
    )

    private data class MonetPalette(
        val neutral1: List<Int>,
        val neutral2: List<Int>,
        val accent1: List<Int>,
        val accent2: List<Int>
    )

    private class MonetApi private constructor(
        private val constructor: java.lang.reflect.Constructor<*>,
        private val styleContent: Any,
        private val allShadesField: java.lang.reflect.Field,
        private val neutral1Field: java.lang.reflect.Field?,
        private val neutral2Field: java.lang.reflect.Field?,
        private val accent1Field: java.lang.reflect.Field,
        private val accent2Field: java.lang.reflect.Field
    ) {
        @Suppress("UNCHECKED_CAST")
        fun palette(colors: WallpaperColors): MonetPalette? = runCatching {
            val scheme = if (constructor.parameterCount == 3) {
                constructor.newInstance(colors, true, styleContent)
            } else {
                constructor.newInstance(colors, styleContent)
            }
            val neutral1 = shades(neutral1Field ?: accent1Field, scheme)
            val neutral2 = shades(neutral2Field ?: accent2Field, scheme)
            val accent1 = shades(accent1Field, scheme)
            val accent2 = shades(accent2Field, scheme)
            MonetPalette(
                neutral1 = neutral1,
                neutral2 = neutral2,
                accent1 = accent1,
                accent2 = accent2
            )
        }.getOrNull()

        @Suppress("UNCHECKED_CAST")
        private fun shades(field: java.lang.reflect.Field, scheme: Any): List<Int> =
            allShadesField.get(field.get(scheme)) as List<Int>

        companion object {
            fun create(classLoader: ClassLoader): MonetApi {
                val schemeClass = classLoader.loadClass("com.android.systemui.monet.ColorScheme")
                val paletteClass = classLoader.loadClass("com.android.systemui.monet.TonalPalette")
                val booleanType = Boolean::class.javaPrimitiveType
                val intType = Int::class.javaPrimitiveType
                val constructors = schemeClass.declaredConstructors.filter { constructor ->
                    val types = constructor.parameterTypes
                    types.firstOrNull() == WallpaperColors::class.java &&
                        (types.last().isEnum || types.last() == intType) &&
                        (types.size == 2 || (types.size == 3 && types[1] == booleanType))
                }
                val constructor = constructors.singleOrNull { it.parameterCount == 3 }
                    ?: constructors.single { it.parameterCount == 2 }
                constructor.isAccessible = true
                val styleClass = constructor.parameterTypes.last()
                val contentStyle = if (styleClass == intType) {
                    // New AOSP Monet uses Style.CONTENT = 6 (the SchemeContent branch).
                    6
                } else {
                    styleClass.getDeclaredMethod("valueOf", String::class.java)
                        .apply { isAccessible = true }.invoke(null, "CONTENT")
                        ?: error("Monet CONTENT style is unavailable")
                }
                return MonetApi(
                    constructor,
                    contentStyle,
                    paletteClass.requiredField("allShades"),
                    schemeClass.optionalField("mNeutral1", "neutral1"),
                    schemeClass.optionalField("mNeutral2", "neutral2"),
                    schemeClass.requiredField("mAccent1", "accent1"),
                    schemeClass.requiredField("mAccent2", "accent2")
                )
            }

            private fun Class<*>.requiredField(vararg names: String): java.lang.reflect.Field {
                names.forEach { name ->
                    runCatching { getDeclaredField(name) }.getOrNull()?.let {
                        it.isAccessible = true
                        return it
                    }
                }
                error("Missing field ${names.joinToString()} in $name")
            }

            private fun Class<*>.optionalField(
                vararg names: String
            ): java.lang.reflect.Field? {
                names.forEach { name ->
                    runCatching { getDeclaredField(name) }.getOrNull()?.let {
                        it.isAccessible = true
                        return it
                    }
                }
                return null
            }
        }
    }
}
