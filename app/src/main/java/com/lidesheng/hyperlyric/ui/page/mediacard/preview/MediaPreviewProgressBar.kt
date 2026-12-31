// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.preview

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.widget.SeekBar
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lidesheng.hyperlyric.common.media.progress.SquigglySeekBar
import com.lidesheng.hyperlyric.common.media.progress.ThumbStyle

@Composable
internal fun MediaPreviewProgressBar(
    wave: Boolean,
    progressHeadGlow: Boolean,
    thumbStyle: ThumbStyle,
    primaryColor: Color,
    secondaryColor: Color,
    playing: Boolean,
    durationMs: Int,
    positionMs: Int,
    onSeek: (Int) -> Unit,
    trackHeightPx: Float? = null,
    thumbScale: Float = 1f,
    customTrackColor: Color? = null,
    customThumbBitmap: Bitmap? = null,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestDuration by rememberUpdatedState(durationMs.coerceAtLeast(1))

    if (wave) {
        val primaryArgb = primaryColor.toArgb()
        val trackArgb = (customTrackColor ?: secondaryColor.copy(alpha = 0.35f)).toArgb()
        AndroidView(
            factory = { context ->
                val density = context.resources.displayMetrics.density
                SquigglySeekBar(context).apply {
                    max = latestDuration
                    progress = positionMs.coerceIn(0, latestDuration)
                    waveLength = 20f * density
                    lineAmplitude = 1.5f * density
                    phaseSpeed = 8f * density
                    strokeWidth = 2f * density
                    isEnabled = interactive
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                        ) {
                            if (fromUser) {
                                latestOnSeek(progress.coerceIn(0, latestDuration))
                            }
                        }

                        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                    })
                }
            },
            update = { seekBar ->
                if (seekBar.isEnabled != interactive) {
                    seekBar.isEnabled = interactive
                }
                if (seekBar.max != latestDuration) {
                    seekBar.max = latestDuration
                }
                val targetProgress = positionMs.coerceIn(0, latestDuration)
                if (kotlin.math.abs(seekBar.progress - targetProgress) > 300) {
                    seekBar.progress = targetProgress
                }
                val desiredStroke = if (trackHeightPx != null && trackHeightPx > 0f) {
                    (trackHeightPx * 0.42f).coerceIn(1.5f, trackHeightPx)
                } else {
                    2f * seekBar.resources.displayMetrics.density
                }
                if (kotlin.math.abs(seekBar.strokeWidth - desiredStroke) > 0.2f) {
                    seekBar.strokeWidth = desiredStroke
                }
                seekBar.thumbScale = thumbScale
                seekBar.customThumbBitmap = customThumbBitmap
                val colorTag = (primaryArgb.toLong() shl 32) or (trackArgb.toLong() and 0xFFFFFFFFL)
                if (seekBar.tag != colorTag) {
                    seekBar.tag = colorTag
                    seekBar.progressTintList = ColorStateList.valueOf(primaryArgb)
                    seekBar.setWaveColors(primaryArgb, trackArgb)
                }
                if (seekBar.thumbStyle != thumbStyle) {
                    seekBar.thumbStyle = thumbStyle
                }
                seekBar.animate = playing
            },
            onRelease = { seekBar ->
                seekBar.animate = false
            },
            modifier = modifier
        )
        return
    }

    val fraction = (positionMs.toFloat() / latestDuration.toFloat()).coerceIn(0f, 1f)
    val seekGestureModifier = if (interactive) {
        modifier
            .pointerInput(latestDuration) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        val next = ((offset.x / size.width).coerceIn(0f, 1f) * latestDuration).toInt()
                        latestOnSeek(next)
                    }
                }
            }
            .pointerInput(latestDuration) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        val next = ((change.position.x / size.width).coerceIn(0f, 1f) * latestDuration).toInt()
                        latestOnSeek(next)
                    }
                }
            }
    } else {
        modifier
    }

    val customThumbPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val thumbRect = remember { RectF() }

    if (progressHeadGlow && customTrackColor == null) {
        val shader = remember { RuntimeShader(HYPER_PROGRESS_TRACKER_SHADER) }
        val primaryArgb = primaryColor.toArgb()
        val colorFilter = remember(primaryArgb) { PorterDuffColorFilter(primaryArgb, PorterDuff.Mode.SRC_IN) }
        val paint = remember {
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        }

        Canvas(modifier = seekGestureModifier) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val desiredTrackH = trackHeightPx ?: 6.dp.toPx()
            val safeTrackH = desiredTrackH.coerceIn(1.5f, h.coerceAtLeast(1.5f))
            shader.setFloatUniform("uResolution", w, h)
            shader.setFloatUniform("uTrackPosition", 0f, h / 2f)
            shader.setFloatUniform("uTrackSize", w, safeTrackH)
            shader.setFloatUniform("uTrackProgress", fraction)
            shader.setFloatUniform("uHeadGlowAlpha", 1f)
            paint.colorFilter = colorFilter

            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
                val bmp = customThumbBitmap?.takeIf { !it.isRecycled }
                if (bmp != null) {
                    val drawSize = (14.dp.toPx() * thumbScale).coerceIn(4f, h.coerceAtLeast(4f))
                    val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.3f, 3.0f)
                    val drawW = if (ratio >= 1f) drawSize else drawSize * ratio
                    val drawH = if (ratio >= 1f) drawSize / ratio else drawSize
                    val cx = (w * fraction).coerceIn(drawW * 0.5f, (w - drawW * 0.5f).coerceAtLeast(drawW * 0.5f))
                    val cy = h * 0.5f
                    thumbRect.set(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)
                    canvas.nativeCanvas.drawBitmap(bmp, null, thumbRect, customThumbPaint)
                }
            }
        }
        return
    }

    Canvas(modifier = seekGestureModifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val desiredTrackH = trackHeightPx ?: 6.dp.toPx()
        val safeTrackH = desiredTrackH.coerceIn(1.5f, h.coerceAtLeast(1.5f))
        val trackTop = (h - safeTrackH) / 2f
        val minEnd = (safeTrackH / 2f).coerceAtMost(w)
        val activeEnd = (w * fraction).coerceIn(minEnd, w)
        val trackRadius = CornerRadius(safeTrackH / 2f)

        drawRoundRect(
            color = customTrackColor ?: secondaryColor.copy(alpha = 0.24f),
            topLeft = Offset(0f, trackTop),
            size = Size(w, safeTrackH),
            cornerRadius = trackRadius
        )

        drawRoundRect(
            color = primaryColor,
            topLeft = Offset(0f, trackTop),
            size = Size(activeEnd, safeTrackH),
            cornerRadius = trackRadius
        )

        val bmp = customThumbBitmap?.takeIf { !it.isRecycled }
        if (bmp != null) {
            drawIntoCanvas { canvas ->
                val drawSize = (14.dp.toPx() * thumbScale).coerceIn(4f, h.coerceAtLeast(4f))
                val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.3f, 3.0f)
                val drawW = if (ratio >= 1f) drawSize else drawSize * ratio
                val drawH = if (ratio >= 1f) drawSize / ratio else drawSize
                val cx = (w * fraction).coerceIn(drawW * 0.5f, (w - drawW * 0.5f).coerceAtLeast(drawW * 0.5f))
                val cy = h * 0.5f
                thumbRect.set(cx - drawW * 0.5f, cy - drawH * 0.5f, cx + drawW * 0.5f, cy + drawH * 0.5f)
                canvas.nativeCanvas.drawBitmap(bmp, null, thumbRect, customThumbPaint)
            }
        } else if (thumbStyle == ThumbStyle.VerticalBar) {
            val barW = (4.dp.toPx() * thumbScale).coerceIn(2f, h.coerceAtLeast(2f))
            val barH = (14.dp.toPx() * thumbScale).coerceIn(4f, h.coerceAtLeast(4f))
            val cx = (w * fraction).coerceIn(barW * 0.5f, (w - barW * 0.5f).coerceAtLeast(barW * 0.5f))
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(cx - barW * 0.5f, (h - barH) * 0.5f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW * 0.5f),
            )
        } else if (thumbStyle == ThumbStyle.Circle && kotlin.math.abs(thumbScale - 1f) > 0.02f) {
            val r = (5.dp.toPx() * thumbScale).coerceIn(2f, (h * 0.5f).coerceAtLeast(2f))
            val cx = (w * fraction).coerceIn(r, (w - r).coerceAtLeast(r))
            drawCircle(color = primaryColor, radius = r, center = Offset(cx, h * 0.5f))
        }
    }
}

/**
 * 1:1 对齐 HyperProgressSeekBar (music_player_tracker.frag) 的轨道与彗星拖尾光头算法。
 */
private const val HYPER_PROGRESS_TRACKER_SHADER = """
    uniform float2 uResolution;
    uniform float uTrackProgress;
    uniform float2 uTrackSize;
    uniform float2 uTrackPosition;
    uniform float uHeadGlowAlpha;

    float4 alphaBlend(float4 src, float4 dst) {
        float3 color = src.rgb + (1.0 - src.a) * dst.rgb;
        float alpha = src.a + dst.a * (1.0 - src.a);
        return float4(color, alpha);
    }

    float rbx(float2 p, float2 b, float4 r) {
        r.xy = (p.x > 0.0) ? r.xy : r.zw;
        r.x = (p.y > 0.0) ? r.x : r.y;
        float2 q = abs(p) - b + r.x;
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
    }

    float capsule(float2 uv, float2 pos, float2 size) {
        float2 p = uv - float2(0.5);
        p.x *= uResolution.x / uResolution.y;

        float2 b = size / uResolution.y / 2.0;
        p.y += (uResolution.y / 2.0 - pos.y - size.y / 2.0) / uResolution.y;
        p.x -= pos.x / uResolution.y + b.x - uResolution.x / uResolution.y / 2.0;

        float4 r = float4(min(size.x, size.y) / uResolution.y / 2.0);
        return rbx(p, b, r);
    }

    float4 evalHeadGlow(float2 st) {
        if (st.x < 0.0 || st.x > 1.0 || st.y < 0.0 || st.y > 1.0) {
            return float4(0.0);
        }
        float2 p = float2(st.x * 75.0, (st.y - 0.5) * 38.0);
        float clampedX = clamp(p.x, 8.0, 54.0);
        float distCore = length(float2(p.x - clampedX, p.y));
        float tailFade = smoothstep(4.0, 52.0, p.x);
        float tipCutoff = smoothstep(66.0, 52.0, p.x);

        float core = smoothstep(4.6, 1.4, distCore) * tailFade;
        float halo = exp(-distCore * 0.24) * 0.55 * tailFade * tipCutoff;
        float tipBloom = exp(-(pow((p.x - 53.0) * 0.16, 2.0) + pow(p.y * 0.20, 2.0))) * 0.42;

        float intensity = clamp(core * 0.92 + halo + tipBloom, 0.0, 1.0);
        return float4(intensity);
    }

    float4 drawTrack(float2 uv) {
        float d = capsule(uv, float2(uTrackPosition.x, uResolution.y - uTrackPosition.y - uTrackSize.y / 2.0), uTrackSize);
        float a = smoothstep(1.0 / uResolution.y, -1.0 / uResolution.y, d);
        return float4(0.2 * a);
    }

    float4 drawTrackProgress(float2 uv, float progress) {
        float m = min(uTrackSize.x, uTrackSize.y);
        float2 size = uTrackSize;
        size.x = mix(m, uTrackSize.x, progress);

        float d = capsule(uv, float2(uTrackPosition.x, uResolution.y - uTrackPosition.y - uTrackSize.y / 2.0), size);
        float a = smoothstep(1.0 / uResolution.y, -1.0 / uResolution.y, d) * 0.6;

        float2 hsize = float2(75.0, 38.0) * 2.7551020408;
        float thight = 6.0 * 2.7551020408;
        float xoffset = 52.0 * 2.7551020408;

        float2 st = uv;
        st.x = (st.x - uTrackPosition.x / uResolution.x) / (uTrackSize.x / uResolution.x);
        st.y -= (uResolution.y - uTrackPosition.y - uTrackSize.y / 2.0) / uResolution.y;
        st.y *= uResolution.y / uTrackSize.y;

        float startFade = smoothstep(0.0, uTrackSize.y / uTrackSize.x * (hsize.x / hsize.y) * 1.5, st.x);
        st.x -= mix(uTrackSize.y / 2.0, uTrackSize.x - uTrackSize.y / 2.0, progress) / uTrackSize.x;

        st.y -= 0.5;
        st.x /= (uTrackSize.y / thight) * (hsize.x / uTrackSize.x);
        st.y /= (uTrackSize.y / thight) * (hsize.y / uTrackSize.y);
        st.y += 0.5;

        st.x -= -xoffset / hsize.x;

        float4 head = evalHeadGlow(st) * startFade * uHeadGlowAlpha;
        return alphaBlend(head, float4(a));
    }

    half4 main(float2 fragCoord) {
        float2 vUv = fragCoord / max(uResolution, float2(1.0));
        float4 color = float4(0.0);
        color = alphaBlend(drawTrack(vUv), color);
        color = alphaBlend(drawTrackProgress(vUv, uTrackProgress), color);
        return half4(color);
    }
"""
