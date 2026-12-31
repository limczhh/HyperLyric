// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.asset

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Xml
import androidx.core.graphics.PathParser
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 零第三方依赖的轻量矢量渲染器：
 * - 支持 Android VectorDrawable XML（`<vector>` / `<group>` / `<path>`）；
 * - 支持常见图标 SVG（`<svg>` / `<g>` / `<path>` / `<circle>` / `<ellipse>` / `<rect>` / `<line>` / `<polygon>` / `<polyline>`）。
 *
 * 在 App 预览和 SystemUI Hook 双端均可按目标物理像素无损光栅化为高清晰度 [Bitmap]。
 */
object MediaVectorAssetRenderer {
    private val SPLIT_NUMBERS_REGEX = Regex("[\\s,]+")
    private val SVG_TRANSFORM_REGEX = Regex("([a-zA-Z]+)\\s*\\(([^)]*)\\)")
    private val RGB_FUNC_REGEX = Regex("^rgba?\\(([^)]*)\\)$", RegexOption.IGNORE_CASE)
    private val SVG_NON_RENDERED_TAGS = setOf(
        "defs",
        "clippath",
        "mask",
        "symbol",
        "style",
        "title",
        "desc",
        "metadata",
        "lineargradient",
        "radialgradient",
        "filter",
    )

    fun looksLikeVectorXml(text: String): Boolean {
        val trimmed = text.trimStart('\uFEFF').trim()
        return trimmed.startsWith("<") && trimmed.contains("<vector", ignoreCase = true)
    }

    fun looksLikeSvg(text: String): Boolean {
        val trimmed = text.trimStart('\uFEFF').trim()
        return trimmed.startsWith("<") && trimmed.contains("<svg", ignoreCase = true)
    }

    fun renderVectorXml(xml: String, targetSizePx: Int = 192): Bitmap? = runCatching {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml.trimStart('\uFEFF').trim()))

        var vpW = 24f
        var vpH = 24f
        val matrixStack = ArrayDeque<Matrix>().apply { addLast(Matrix()) }
        val drawCommands = mutableListOf<DrawCommand>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "vector" -> {
                        vpW = attrFloat(parser, "viewportWidth")
                            ?: attrDimen(parser, "width")
                            ?: 24f
                        vpH = attrFloat(parser, "viewportHeight")
                            ?: attrDimen(parser, "height")
                            ?: 24f
                    }
                    "group" -> {
                        val m = Matrix(matrixStack.last())
                        val tx = attrFloat(parser, "translateX") ?: 0f
                        val ty = attrFloat(parser, "translateY") ?: 0f
                        val px = attrFloat(parser, "pivotX") ?: 0f
                        val py = attrFloat(parser, "pivotY") ?: 0f
                        val sx = attrFloat(parser, "scaleX") ?: 1f
                        val sy = attrFloat(parser, "scaleY") ?: 1f
                        val rot = attrFloat(parser, "rotation") ?: 0f
                        val local = Matrix().apply {
                            postTranslate(-px, -py)
                            postScale(sx, sy)
                            postRotate(rot)
                            postTranslate(px + tx, py + ty)
                        }
                        m.preConcat(local)
                        matrixStack.addLast(m)
                    }
                    "path" -> {
                        val pathData = attr(parser, "pathData")
                        if (!pathData.isNullOrBlank()) {
                            val path = PathParser.createPathFromPathData(pathData)
                            if (path != null) {
                                val fillType = attr(parser, "fillType")?.lowercase()
                                path.fillType = if (fillType == "evenodd") {
                                    Path.FillType.EVEN_ODD
                                } else {
                                    Path.FillType.WINDING
                                }
                                val currentMatrix = matrixStack.last()
                                path.transform(currentMatrix)
                                val fillColor = parseColor(attr(parser, "fillColor"), svgHexOrder = false)
                                val fillAlpha = attrFloat(parser, "fillAlpha") ?: 1f
                                val strokeColor = parseColor(attr(parser, "strokeColor"), svgHexOrder = false)
                                val strokeAlpha = attrFloat(parser, "strokeAlpha") ?: 1f
                                val strokeWidth = (attrFloat(parser, "strokeWidth") ?: 0f) *
                                    matrixScaleFactor(currentMatrix)
                                val cap = parseStrokeCap(attr(parser, "strokeLineCap"))
                                val join = parseStrokeJoin(attr(parser, "strokeLineJoin"))
                                drawCommands += DrawCommand(
                                    path = path,
                                    fillColor = fillColor,
                                    fillAlpha = fillAlpha,
                                    strokeColor = strokeColor,
                                    strokeAlpha = strokeAlpha,
                                    strokeWidth = strokeWidth,
                                    strokeCap = cap,
                                    strokeJoin = join,
                                )
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("group", ignoreCase = true) && matrixStack.size > 1) {
                        matrixStack.removeLast()
                    }
                }
            }
            event = parser.next()
        }

        if (drawCommands.isEmpty() || vpW <= 0f || vpH <= 0f) return null
        rasterize(drawCommands, 0f, 0f, vpW, vpH, targetSizePx)
    }.getOrNull()

    fun renderSvg(svg: String, targetSizePx: Int = 192): Bitmap? = runCatching {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(svg.trimStart('\uFEFF').trim()))

        var vbX = 0f
        var vbY = 0f
        var vbW = 24f
        var vbH = 24f
        var hasViewBox = false
        var skippedSubtreeDepth = 0
        val matrixStack = ArrayDeque<Matrix>().apply { addLast(Matrix()) }
        val styleStack = ArrayDeque<SvgStyle>().apply { addLast(SvgStyle()) }
        val drawCommands = mutableListOf<DrawCommand>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    if (skippedSubtreeDepth > 0) {
                        skippedSubtreeDepth++
                    } else if (tag in SVG_NON_RENDERED_TAGS) {
                        skippedSubtreeDepth = 1
                    } else {
                        if (tag == "svg") {
                            val vb = attr(parser, "viewBox")
                            if (!vb.isNullOrBlank()) {
                                val nums = vb.trim().split(SPLIT_NUMBERS_REGEX).mapNotNull { it.toFloatOrNull() }
                                if (nums.size == 4 && nums[2] > 0f && nums[3] > 0f) {
                                    vbX = nums[0]
                                    vbY = nums[1]
                                    vbW = nums[2]
                                    vbH = nums[3]
                                    hasViewBox = true
                                }
                            }
                            if (!hasViewBox) {
                                vbW = attrDimen(parser, "width") ?: 24f
                                vbH = attrDimen(parser, "height") ?: 24f
                            }
                        }

                        val nextMatrix = Matrix(matrixStack.last())
                        parseSvgTransform(attr(parser, "transform"))?.let { nextMatrix.preConcat(it) }
                        matrixStack.addLast(nextMatrix)

                        val nextStyle = mergeSvgStyle(styleStack.last(), parser)
                        styleStack.addLast(nextStyle)

                        val shapePath = when (tag) {
                            "path" -> attr(parser, "d")?.takeIf { it.isNotBlank() }?.let {
                                PathParser.createPathFromPathData(it)
                            }
                            "circle" -> {
                                val cx = attrFloat(parser, "cx") ?: 0f
                                val cy = attrFloat(parser, "cy") ?: 0f
                                val r = attrFloat(parser, "r") ?: 0f
                                if (r > 0f) Path().apply { addCircle(cx, cy, r, Path.Direction.CW) } else null
                            }
                            "ellipse" -> {
                                val cx = attrFloat(parser, "cx") ?: 0f
                                val cy = attrFloat(parser, "cy") ?: 0f
                                val rx = attrFloat(parser, "rx") ?: 0f
                                val ry = attrFloat(parser, "ry") ?: 0f
                                if (rx > 0f && ry > 0f) {
                                    Path().apply { addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW) }
                                } else null
                            }
                            "rect" -> {
                                val x = attrFloat(parser, "x") ?: 0f
                                val y = attrFloat(parser, "y") ?: 0f
                                val w = attrFloat(parser, "width") ?: 0f
                                val h = attrFloat(parser, "height") ?: 0f
                                val rx = attrFloat(parser, "rx") ?: attrFloat(parser, "ry") ?: 0f
                                val ry = attrFloat(parser, "ry") ?: rx
                                if (w > 0f && h > 0f) {
                                    Path().apply {
                                        if (rx > 0f || ry > 0f) {
                                            addRoundRect(RectF(x, y, x + w, y + h), rx, ry, Path.Direction.CW)
                                        } else {
                                            addRect(x, y, x + w, y + h, Path.Direction.CW)
                                        }
                                    }
                                } else null
                            }
                            "line" -> {
                                val x1 = attrFloat(parser, "x1") ?: 0f
                                val y1 = attrFloat(parser, "y1") ?: 0f
                                val x2 = attrFloat(parser, "x2") ?: 0f
                                val y2 = attrFloat(parser, "y2") ?: 0f
                                Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
                            }
                            "polygon", "polyline" -> {
                                val pts = attr(parser, "points")?.trim()
                                    ?.split(SPLIT_NUMBERS_REGEX)
                                    ?.mapNotNull { it.toFloatOrNull() }
                                    .orEmpty()
                                if (pts.size >= 4) {
                                    Path().apply {
                                        moveTo(pts[0], pts[1])
                                        var i = 2
                                        while (i + 1 < pts.size) {
                                            lineTo(pts[i], pts[i + 1])
                                            i += 2
                                        }
                                        if (tag == "polygon") close()
                                    }
                                } else null
                            }
                            else -> null
                        }

                        if (shapePath != null) {
                            shapePath.fillType = if (nextStyle.evenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
                            shapePath.transform(nextMatrix)
                            val fillColor = if (nextStyle.fillNone) null else (nextStyle.fillColor ?: Color.WHITE)
                            drawCommands += DrawCommand(
                                path = shapePath,
                                fillColor = fillColor,
                                fillAlpha = (nextStyle.fillAlpha * nextStyle.opacity).coerceIn(0f, 1f),
                                strokeColor = if (nextStyle.strokeNone) null else nextStyle.strokeColor,
                                strokeAlpha = (nextStyle.strokeAlpha * nextStyle.opacity).coerceIn(0f, 1f),
                                strokeWidth = nextStyle.strokeWidth * matrixScaleFactor(nextMatrix),
                                strokeCap = nextStyle.strokeCap,
                                strokeJoin = nextStyle.strokeJoin,
                            )
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (skippedSubtreeDepth > 0) {
                        skippedSubtreeDepth--
                    } else {
                        if (matrixStack.size > 1) matrixStack.removeLast()
                        if (styleStack.size > 1) styleStack.removeLast()
                    }
                }
            }
            event = parser.next()
        }

        if (drawCommands.isEmpty() || vbW <= 0f || vbH <= 0f) return null
        rasterize(drawCommands, vbX, vbY, vbW, vbH, targetSizePx)
    }.getOrNull()

    private data class DrawCommand(
        val path: Path,
        val fillColor: Int?,
        val fillAlpha: Float,
        val strokeColor: Int?,
        val strokeAlpha: Float,
        val strokeWidth: Float,
        val strokeCap: Paint.Cap,
        val strokeJoin: Paint.Join,
    )

    private data class SvgStyle(
        val fillColor: Int? = null,
        val fillNone: Boolean = false,
        val fillAlpha: Float = 1f,
        val strokeColor: Int? = null,
        val strokeNone: Boolean = true,
        val strokeAlpha: Float = 1f,
        val strokeWidth: Float = 1f,
        val strokeCap: Paint.Cap = Paint.Cap.BUTT,
        val strokeJoin: Paint.Join = Paint.Join.MITER,
        val opacity: Float = 1f,
        val evenOdd: Boolean = false,
    )

    private fun mergeSvgStyle(parent: SvgStyle, parser: XmlPullParser): SvgStyle {
        val inlineMap = HashMap<String, String>()
        attr(parser, "style")?.split(';')?.forEach { part ->
            val idx = part.indexOf(':')
            if (idx > 0) {
                inlineMap[part.substring(0, idx).trim().lowercase()] = part.substring(idx + 1).trim()
            }
        }
        fun prop(name: String): String? = inlineMap[name] ?: attr(parser, name)

        var fillColor = parent.fillColor
        var fillNone = parent.fillNone
        prop("fill")?.let { raw ->
            if (raw.equals("none", ignoreCase = true) || raw.equals("transparent", ignoreCase = true)) {
                fillNone = true
                fillColor = null
            } else {
                parseColor(raw, svgHexOrder = true)?.let {
                    fillNone = false
                    fillColor = it
                }
            }
        }
        var strokeColor = parent.strokeColor
        var strokeNone = parent.strokeNone
        prop("stroke")?.let { raw ->
            if (raw.equals("none", ignoreCase = true) || raw.equals("transparent", ignoreCase = true)) {
                strokeNone = true
                strokeColor = null
            } else {
                parseColor(raw, svgHexOrder = true)?.let {
                    strokeNone = false
                    strokeColor = it
                }
            }
        }
        return parent.copy(
            fillColor = fillColor,
            fillNone = fillNone,
            fillAlpha = prop("fill-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: parent.fillAlpha,
            strokeColor = strokeColor,
            strokeNone = strokeNone,
            strokeAlpha = prop("stroke-opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: parent.strokeAlpha,
            strokeWidth = prop("stroke-width")?.removeSuffix("px")?.toFloatOrNull() ?: parent.strokeWidth,
            strokeCap = prop("stroke-linecap")?.let(::parseStrokeCap) ?: parent.strokeCap,
            strokeJoin = prop("stroke-linejoin")?.let(::parseStrokeJoin) ?: parent.strokeJoin,
            opacity = prop("opacity")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: parent.opacity,
            evenOdd = prop("fill-rule")?.equals("evenodd", ignoreCase = true) ?: parent.evenOdd,
        )
    }

    private fun rasterize(
        commands: List<DrawCommand>,
        vbX: Float,
        vbY: Float,
        vbW: Float,
        vbH: Float,
        targetSizePx: Int,
    ): Bitmap {
        val maxEdge = targetSizePx.coerceIn(32, 512)
        val scale = min(maxEdge / vbW, maxEdge / vbH)
        val outW = (vbW * scale).roundToInt().coerceAtLeast(1)
        val outH = (vbH * scale).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.translate(-vbX, -vbY)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        commands.forEach { cmd ->
            if (cmd.fillColor != null && cmd.fillAlpha > 0f) {
                paint.style = Paint.Style.FILL
                paint.color = applyAlpha(cmd.fillColor, cmd.fillAlpha)
                canvas.drawPath(cmd.path, paint)
            }
            if (cmd.strokeColor != null && cmd.strokeWidth > 0f && cmd.strokeAlpha > 0f) {
                paint.style = Paint.Style.STROKE
                paint.color = applyAlpha(cmd.strokeColor, cmd.strokeAlpha)
                paint.strokeWidth = cmd.strokeWidth
                paint.strokeCap = cmd.strokeCap
                paint.strokeJoin = cmd.strokeJoin
                canvas.drawPath(cmd.path, paint)
            }
        }
        return bitmap
    }

    private fun matrixScaleFactor(matrix: Matrix): Float {
        val values = FloatArray(9)
        matrix.getValues(values)
        val sx = hypot(values[Matrix.MSCALE_X].toDouble(), values[Matrix.MSKEW_Y].toDouble()).toFloat()
        val sy = hypot(values[Matrix.MSKEW_X].toDouble(), values[Matrix.MSCALE_Y].toDouble()).toFloat()
        return ((sx + sy) * 0.5f).takeIf { it.isFinite() && it > 0f } ?: 1f
    }

    private fun applyAlpha(color: Int, factor: Float): Int {
        val baseA = Color.alpha(color)
        val finalA = (baseA * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (finalA shl 24)
    }

    private fun parseSvgTransform(raw: String?): Matrix? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val matrix = Matrix()
        SVG_TRANSFORM_REGEX.findAll(text).forEach { match ->
            val op = match.groupValues[1].lowercase()
            val nums = match.groupValues[2].trim().split(SPLIT_NUMBERS_REGEX).mapNotNull { it.toFloatOrNull() }
            when (op) {
                "translate" -> if (nums.isNotEmpty()) {
                    matrix.preTranslate(nums[0], nums.getOrElse(1) { 0f })
                }
                "scale" -> if (nums.isNotEmpty()) {
                    matrix.preScale(nums[0], nums.getOrElse(1) { nums[0] })
                }
                "rotate" -> when {
                    nums.size >= 3 -> matrix.preRotate(nums[0], nums[1], nums[2])
                    nums.isNotEmpty() -> matrix.preRotate(nums[0])
                }
                "matrix" -> if (nums.size == 6) {
                    val m = Matrix()
                    m.setValues(
                        floatArrayOf(
                            nums[0], nums[2], nums[4],
                            nums[1], nums[3], nums[5],
                            0f, 0f, 1f,
                        )
                    )
                    matrix.preConcat(m)
                }
            }
        }
        return matrix
    }

    private fun parseColor(raw: String?, svgHexOrder: Boolean): Int? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("none", ignoreCase = true) || clean.startsWith("@") || clean.startsWith("?")) {
            // 对 Android 主题引用（如 ?android:attr/colorControlNormal）默认用白色，便于后续按深浅色统一 tint
            return if (clean.startsWith("?") || clean.startsWith("@color/")) Color.WHITE else null
        }
        if (clean.equals("currentColor", ignoreCase = true)) return Color.WHITE
        if (clean.startsWith("#")) {
            val hex = clean.drop(1)
            val normalized = when (hex.length) {
                3 -> "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
                4 -> if (svgHexOrder) {
                    // SVG #RGBA -> Android #AARRGGBB
                    "#${hex[3]}${hex[3]}${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
                } else {
                    "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}${hex[3]}${hex[3]}"
                }
                6 -> clean
                8 -> if (svgHexOrder) {
                    // SVG #RRGGBBAA -> Android #AARRGGBB
                    "#${hex.substring(6, 8)}${hex.substring(0, 6)}"
                } else {
                    clean
                }
                else -> return null
            }
            return runCatching { Color.parseColor(normalized) }.getOrNull()
        }
        RGB_FUNC_REGEX.matchEntire(clean)?.let { m ->
            val parts = m.groupValues[1].trim().split(SPLIT_NUMBERS_REGEX)
            if (parts.size >= 3) {
                val r = parseRgbChannel(parts[0]) ?: return null
                val g = parseRgbChannel(parts[1]) ?: return null
                val b = parseRgbChannel(parts[2]) ?: return null
                val a = if (parts.size >= 4) {
                    val rawA = parts[3]
                    if (rawA.endsWith("%")) {
                        val pct = rawA.removeSuffix("%").toFloatOrNull() ?: return null
                        (pct * 2.55f).roundToInt().coerceIn(0, 255)
                    } else {
                        val f = rawA.toFloatOrNull() ?: return null
                        (if (f <= 1f) f * 255f else f).roundToInt().coerceIn(0, 255)
                    }
                } else {
                    255
                }
                return Color.argb(a, r, g, b)
            }
        }
        return runCatching { Color.parseColor(clean) }.getOrNull()
    }

    private fun parseRgbChannel(token: String): Int? = if (token.endsWith("%")) {
        token.removeSuffix("%").toFloatOrNull()?.let { (it * 2.55f).roundToInt().coerceIn(0, 255) }
    } else {
        token.toFloatOrNull()?.roundToInt()?.coerceIn(0, 255)
    }

    private fun parseStrokeCap(raw: String?): Paint.Cap = when (raw?.trim()?.lowercase()) {
        "round" -> Paint.Cap.ROUND
        "square" -> Paint.Cap.SQUARE
        else -> Paint.Cap.BUTT
    }

    private fun parseStrokeJoin(raw: String?): Paint.Join = when (raw?.trim()?.lowercase()) {
        "round" -> Paint.Join.ROUND
        "bevel" -> Paint.Join.BEVEL
        else -> Paint.Join.MITER
    }

    private fun attr(parser: XmlPullParser, localName: String): String? {
        for (i in 0 until parser.attributeCount) {
            val suffix = parser.getAttributeName(i).substringAfter(':')
            if (suffix == localName) return parser.getAttributeValue(i)?.trim()
        }
        return null
    }

    private fun attrFloat(parser: XmlPullParser, localName: String): Float? =
        attr(parser, localName)?.toFloatOrNull()

    private fun attrDimen(parser: XmlPullParser, localName: String): Float? =
        attr(parser, localName)
            ?.lowercase()
            ?.removeSuffix("dip")
            ?.removeSuffix("dp")
            ?.removeSuffix("px")
            ?.trim()
            ?.toFloatOrNull()
}
