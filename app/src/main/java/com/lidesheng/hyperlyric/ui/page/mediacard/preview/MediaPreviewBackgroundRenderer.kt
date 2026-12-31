// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.ColorUtils
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.background.MediaAmbientFlowPaletteExtractor
import com.lidesheng.hyperlyric.common.media.background.MediaBackgroundBitmapRenderer
import com.lidesheng.hyperlyric.common.media.background.MediaFlowArtwork
import com.lidesheng.hyperlyric.common.media.background.MediaFlowBackgroundView
import com.lidesheng.hyperlyric.common.media.background.MediaFlowTimeline
import com.lidesheng.hyperlyric.common.media.background.MediaFlowTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 媒体卡片预览背景层：
 * - backgroundStyle 1..5：复用 common/media/MediaBackgroundBitmapRenderer 的真实像素渲染管线，
 *   并响应 backgroundColorAnimation、backgroundBlur、backgroundAutoInvert、softCoverTone。
 * - backgroundStyle == 0：渲染卡片主题底色 + 氛围流光（DYNAMIC / COVER_COLOR / CUSTOM_FULL），
 *   其中 CUSTOM_FULL 直接复用 common/media/MediaFlowBackgroundView，DYNAMIC / COVER_COLOR
 *   使用 1:1 复刻自 MusicBgShader 的 GPU AGSL 底部起伏流光。
 */
@Composable
internal fun MediaPreviewBackgroundLayer(
    trackIndex: Int,
    coverBitmap: Bitmap?,
    colorConfig: PreviewMediaColorConfig,
    backgroundStyle: Int,
    backgroundBlur: Int,
    backgroundAutoInvert: Boolean,
    backgroundColorAnimation: Boolean,
    isCardDark: Boolean,
    isSoftCoverDark: Boolean,
    ambientFlowMode: Int,
    removeAmbientFlowOnPause: Boolean,
    playing: Boolean,
    useGlassBackdrop: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    if (backgroundStyle > RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT) {
        val renderKey = CustomBackgroundRenderKey(
            trackIndex = trackIndex,
            style = backgroundStyle,
            blurAmount = backgroundBlur,
            isSoftCoverDark = isSoftCoverDark,
            isCardDark = isCardDark,
            bgStartArgb = colorConfig.backgroundStart.toArgb(),
            bgEndArgb = colorConfig.backgroundEnd.toArgb()
        )
        var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }

        LaunchedEffect(renderKey, coverBitmap) {
            val source = coverBitmap
            if (source == null) {
                renderedBitmap = null
                return@LaunchedEffect
            }
            renderedBitmap = withContext(Dispatchers.Default) {
                PreviewBackgroundBitmapEngine.render(
                    context = context,
                    source = source,
                    key = renderKey
                )
            }
        }

        val fallbackColor = colorConfig.backgroundStart
        if (backgroundColorAnimation) {
            Crossfade(
                targetState = renderedBitmap,
                animationSpec = tween(durationMillis = 380),
                modifier = modifier,
                label = "media_preview_bg_crossfade"
            ) { bmp ->
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(fallbackColor)
                    )
                }
            }
        } else {
            val bmp = renderedBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            } else {
                Box(modifier = modifier.background(fallbackColor))
            }
        }
        return
    }

    // backgroundStyle == DEFAULT (0): 卡片主题底色（玻璃模糊开启时改为半透明 tint 以透出实时模糊）+ 氛围流光层
    val cardBaseColor = if (useGlassBackdrop) {
        if (isCardDark) Color(0xFF1A1A1A).copy(alpha = 0.42f) else Color.White.copy(alpha = 0.48f)
    } else {
        if (isCardDark) Color(0xFF242424) else Color.White
    }
    Box(modifier = modifier.background(cardBaseColor)) {
        val showFlow = ambientFlowMode != RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED &&
            !(removeAmbientFlowOnPause && !playing)
        val flowAlpha by animateFloatAsState(
            targetValue = if (showFlow) 1f else 0f,
            animationSpec = tween(durationMillis = if (showFlow) 220 else 180),
            label = "ambient_flow_alpha"
        )

        if (flowAlpha > 0.005f) {
            when (ambientFlowMode) {
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL -> {
                    CustomFullFlowPreview(
                        coverBitmap = coverBitmap,
                        isDark = isCardDark,
                        playing = playing,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(flowAlpha)
                    )
                }

                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR -> {
                    val coverMainColor = remember(coverBitmap) {
                        coverBitmap?.let(MediaAmbientFlowPaletteExtractor::extractCoverMainColor)
                            ?: 0xFFD97B48.toInt()
                    }
                    NativeMusicWaveFlowPreview(
                        mainColor = coverMainColor,
                        playing = playing,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(flowAlpha)
                    )
                }

                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DYNAMIC -> {
                    val nativeMainColor = remember(coverBitmap) {
                        coverBitmap?.let(MediaAmbientFlowPaletteExtractor::extractMiPaletteMainColorHct)
                            ?: MediaAmbientFlowPaletteExtractor.MI_PALETTE_DEFAULT_MAIN_COLOR
                    }
                    NativeMusicWaveFlowPreview(
                        mainColor = nativeMainColor,
                        playing = playing,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(flowAlpha)
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomFullFlowPreview(
    coverBitmap: Bitmap?,
    isDark: Boolean,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    var flowArtwork by remember { mutableStateOf<MediaFlowArtwork?>(null) }
    LaunchedEffect(coverBitmap) {
        val source = coverBitmap ?: return@LaunchedEffect
        flowArtwork = withContext(Dispatchers.Default) {
            MediaFlowArtwork.prepare(source)
        }
    }
    val tone = if (isDark) MediaFlowTone.DARK else MediaFlowTone.LIGHT

    AndroidView(
        factory = { context ->
            MediaFlowBackgroundView(context).apply {
                update(artwork = flowArtwork, tone = tone, playing = playing)
            }
        },
        update = { view ->
            view.update(artwork = flowArtwork, tone = tone, playing = playing)
        },
        modifier = modifier
    )
}

@Composable
private fun NativeMusicWaveFlowPreview(
    mainColor: Int,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            MiuiAmbientWaveFlowView(context).apply {
                update(mainColor = mainColor, playing = playing)
            }
        },
        update = { view ->
            view.update(mainColor = mainColor, playing = playing)
        },
        modifier = modifier
    )
}

/**
 * 纯 GPU AGSL 硬件管线：1:1 还原小米原生 MusicBgShader 数学模型与 600ms 颜色线性过渡。
 */
private class MiuiAmbientWaveFlowView(
    context: Context
) : View(context), Choreographer.FrameCallback {

    private val timeline = MediaFlowTimeline()
    private val runtimeShader = RuntimeShader(MIUI_MUSIC_BG_SHADER)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = runtimeShader }

    private var fromColor = MediaAmbientFlowPaletteExtractor.MI_PALETTE_DEFAULT_MAIN_COLOR
    private var targetColor = fromColor
    private var playing = false
    private var animationTime = 0f
    private var transitionStartedAtMs: Long? = null
    private var frameScheduled = false
    private var aggregatedVisible = false

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    fun update(
        mainColor: Int,
        playing: Boolean
    ) {
        animationTime = timeline.currentTimeSeconds()
        val colorChanged = targetColor != mainColor
        val playingChanged = this.playing != playing

        if (colorChanged) {
            if (isAttachedToWindow && isShown) {
                fromColor = currentBlendedColor()
                targetColor = mainColor
                transitionStartedAtMs = SystemClock.elapsedRealtime()
            } else {
                fromColor = mainColor
                targetColor = mainColor
                transitionStartedAtMs = null
            }
        }

        if (playingChanged) {
            this.playing = playing
            timeline.setPlaying(playing)
            if (!playing && transitionStartedAtMs == null) {
                stopFrames()
            }
        }

        if (shouldScheduleFrames()) {
            scheduleFrame()
        }
        if (colorChanged || playingChanged) {
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        aggregatedVisible = isShown
        scheduleFrame()
    }

    override fun onDetachedFromWindow() {
        aggregatedVisible = false
        stopFrames()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        aggregatedVisible = isVisible
        if (isVisible) scheduleFrame() else stopFrames()
    }

    override fun doFrame(frameTimeNanos: Long) {
        frameScheduled = false
        if (!shouldScheduleFrames()) return
        animationTime = timeline.currentTimeSeconds()
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
        frameScheduled = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val blended = currentBlendedColor()
        runtimeShader.setFloatUniform("uResolution", width.toFloat(), height.toFloat())
        runtimeShader.setFloatUniform("uTime", animationTime)
        runtimeShader.setFloatUniform(
            "uGradientColor",
            android.graphics.Color.red(blended) / 255f,
            android.graphics.Color.green(blended) / 255f,
            android.graphics.Color.blue(blended) / 255f,
            android.graphics.Color.alpha(blended) / 255f
        )

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        val transitionStart = transitionStartedAtMs
        if (transitionStart != null &&
            SystemClock.elapsedRealtime() - transitionStart >= COLOR_TRANSITION_MS
        ) {
            fromColor = targetColor
            transitionStartedAtMs = null
            if (!playing) stopFrames()
        }
    }

    private fun currentBlendedColor(): Int {
        val start = transitionStartedAtMs ?: return targetColor
        val t = ((SystemClock.elapsedRealtime() - start).toFloat() / COLOR_TRANSITION_MS)
            .coerceIn(0f, 1f)
        return ColorUtils.blendARGB(fromColor, targetColor, t)
    }

    private fun shouldScheduleFrames(): Boolean =
        (playing || transitionStartedAtMs != null) &&
            isAttachedToWindow &&
            windowVisibility == VISIBLE &&
            isShown &&
            aggregatedVisible

    private fun scheduleFrame() {
        if (!shouldScheduleFrames() || frameScheduled) return
        Choreographer.getInstance().postFrameCallback(this)
        frameScheduled = true
    }

    private fun stopFrames() {
        if (frameScheduled) {
            Choreographer.getInstance().removeFrameCallback(this)
        }
        frameScheduled = false
    }

    companion object {
        private const val COLOR_TRANSITION_MS = 600L

        private const val MIUI_MUSIC_BG_SHADER = """
            uniform float2 uResolution;
            uniform float uTime;
            uniform float4 uGradientColor;

            float hash2d(float2 st) {
                return fract(sin(dot(st, float2(12.9898, 78.233))) * 43758.5453123);
            }

            float valueNoise(float2 st) {
                float2 i = floor(st);
                float2 f = fract(st);
                float a = hash2d(i);
                float b = hash2d(i + float2(1.0, 0.0));
                float c = hash2d(i + float2(0.0, 1.0));
                float d = hash2d(i + float2(1.0, 1.0));
                float2 u = f * f * (3.0 - 2.0 * f);
                return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
            }

            float3 rgbToHsv(float3 c) {
                float4 K = float4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
                float4 p = mix(float4(c.bg, K.wz), float4(c.gb, K.xy), step(c.b, c.g));
                float4 q = mix(float4(p.xyw, c.r), float4(c.r, p.yzx), step(p.x, c.r));
                float d = q.x - min(q.w, q.y);
                float e = 1e-10;
                return float3(
                    abs(q.z + (q.w - q.y) / (6.0 * d + e)),
                    d / (q.x + e),
                    q.x
                );
            }

            float3 hsvToRgb(float3 c) {
                float4 K = float4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                float3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            float4 evalBall(
                float2 basePos,
                float nx,
                float ny,
                float na,
                float hueOffset,
                float2 uv,
                float vUvY,
                float3 baseHsv
            ) {
                float ox = mix(-0.50, 0.50, nx);
                float oy = mix(0.00, 0.03, ny);
                float oa = mix(0.80, 1.00, na);

                float2 delta = basePos + float2(ox, oy) - uv;
                float dist = length(delta * 1.2);

                float factor = smoothstep(2.0, 0.0, dist);
                factor = pow(factor, 2.5);
                factor = smoothstep(0.1, 1.0, factor);
                factor += smoothstep(0.8, 0.0, vUvY) * 0.2;

                float s = factor * oa;

                float3 ballHsv = baseHsv;
                ballHsv.x += hueOffset;
                ballHsv.y = 0.8;
                ballHsv.z += pow(factor, 2.0) * 0.2;

                float3 ballColor = hsvToRgb(ballHsv);
                ballColor = mix(float3(0.0), ballColor, 0.8);
                ballColor += pow(factor, 2.0) * 0.2;
                ballColor += smoothstep(0.3, 0.0, vUvY) * 0.1 * oa;
                ballColor = pow(max(ballColor, float3(0.0)), float3(1.5));

                return float4(ballColor * s, s);
            }

            half4 main(float2 fragCoord) {
                float2 vUv = fragCoord / max(uResolution, float2(1.0));
                vUv.y = 1.0 - vUv.y;

                float2 uv = vUv - 0.5;
                uv.y *= uResolution.y / max(uResolution.x, 1.0);
                uv += 0.5;

                float fx = 0.3;
                float fy = 2.0;
                float fa = 1.0;

                float3 baseHsv = rgbToHsv(uGradientColor.rgb);
                float ballAlpha = uGradientColor.a;

                float4 color = float4(0.0);
                color += evalBall(
                    float2(0.9, -0.21),
                    valueNoise(float2(1.0, uTime * fx)),
                    valueNoise(float2(2.0, uTime * fy)),
                    valueNoise(float2(1.5, uTime * fa)),
                    -0.08,
                    uv,
                    vUv.y,
                    baseHsv
                ) * ballAlpha;
                color += evalBall(
                    float2(0.1, -0.26),
                    valueNoise(float2(3.0, uTime * fx)),
                    valueNoise(float2(4.0, uTime * fy)),
                    valueNoise(float2(3.5, uTime * fa)),
                    0.0,
                    uv,
                    vUv.y,
                    baseHsv
                ) * ballAlpha;
                color += evalBall(
                    float2(0.5, -0.28),
                    valueNoise(float2(5.0, uTime * fx)),
                    valueNoise(float2(6.0, uTime * fy)),
                    valueNoise(float2(5.5, uTime * fa)),
                    0.08,
                    uv,
                    vUv.y,
                    baseHsv
                ) * ballAlpha;

                color = min(float4(1.0), color);
                return half4(color);
            }
        """
    }
}

internal data class CustomBackgroundRenderKey(
    val trackIndex: Int,
    val style: Int,
    val blurAmount: Int,
    val isSoftCoverDark: Boolean,
    val isCardDark: Boolean,
    val bgStartArgb: Int,
    val bgEndArgb: Int
)

internal object PreviewBackgroundBitmapEngine {
    private const val PREVIEW_W = 540
    private const val PREVIEW_H = 278
    private val renderCache = object : android.util.LruCache<CustomBackgroundRenderKey, Bitmap>(12) {}

    fun decodeCoverBitmap(context: Context, resId: Int): Bitmap? =
        runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()

    fun render(
        context: Context,
        source: Bitmap,
        key: CustomBackgroundRenderKey
    ): Bitmap? {
        if (source.isRecycled) return null
        renderCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        val rendered = when (key.style) {
            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_COVER_ART ->
                MediaBackgroundBitmapRenderer.renderCoverArt(
                    artwork = source,
                    backgroundStart = key.bgStartArgb,
                    darkMode = key.isCardDark,
                    seed = key.trackIndex * 9973 + 17,
                    width = PREVIEW_W,
                    height = PREVIEW_H,
                    blur = { bmp, _ -> MediaBackgroundBitmapRenderer.softwareBlurCopy(bmp, 26f) }
                )

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_BLURRED_COVER ->
                MediaBackgroundBitmapRenderer.renderBlurredCover(
                    artwork = source,
                    backgroundStart = key.bgStartArgb,
                    backgroundEnd = key.bgEndArgb,
                    blurAmount = key.blurAmount,
                    width = PREVIEW_W,
                    height = PREVIEW_H
                )

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_RADIAL_GRADIENT ->
                MediaBackgroundBitmapRenderer.renderRadialGradient(
                    artwork = source,
                    backgroundStart = key.bgStartArgb,
                    backgroundEnd = key.bgEndArgb,
                    width = PREVIEW_W,
                    height = PREVIEW_H
                )

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_LINEAR_GRADIENT ->
                MediaBackgroundBitmapRenderer.renderLinearGradient(
                    artwork = source,
                    backgroundStart = key.bgStartArgb,
                    width = PREVIEW_W,
                    height = PREVIEW_H
                )

            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER ->
                MediaBackgroundBitmapRenderer.renderSoftCover(
                    source = source,
                    rawColors = emptyList(),
                    softCoverTone = if (key.isSoftCoverDark) {
                        RootConstants.MEDIA_SOFT_COVER_TONE_DARK
                    } else {
                        RootConstants.MEDIA_SOFT_COVER_TONE_LIGHT
                    },
                    width = PREVIEW_W,
                    height = PREVIEW_H,
                    densityDpi = context.resources.configuration.densityDpi
                )

            else -> null
        }
        if (rendered != null && !rendered.isRecycled) {
            renderCache.put(key, rendered)
        }
        return rendered
    }
}
