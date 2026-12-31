// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import android.util.Xml
import com.lidesheng.hyperlyric.common.RootConstants
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import kotlin.math.abs

/**
 * 将 Android `<ConstraintSet>` XML 一次性求解并转换为 [MediaCardLayoutSpec]。
 *
 * 已对齐 HyperOS SystemUI 原生 `miui_media_session_normal.xml` / `miui_media_session_island_normal.xml`：
 * - 支持扁平 `<Constraint>` 属性及嵌套 `<Layout>` / `<PropertySet>` 子标签；
 * - 支持水平链（`spread` / `spread_inside` / `packed`）与 `layout_constraintHorizontal_weight`；
 * - 支持 `<Guideline>` 定位锚点（`guideBegin` / `guideEnd` / `guidePercent`）与忽略非视觉辅助节点；
 * - 提取 `android:alpha`、`android:gravity`（对齐方式）与 `visibility`；
 * - 内置常用 HyperOS `@dimen/xxx` 默认值映射，支持直接导入未展开的原生 XML。
 */
object MediaConstraintSetXmlParser {
    private const val MAX_SOLVE_PASSES = 10
    private const val MATCH_CONSTRAINT = 0f
    private const val MATCH_PARENT = -1f
    private const val WRAP_CONTENT = -2f

    private const val CHAIN_SPREAD = 0
    private const val CHAIN_SPREAD_INSIDE = 1
    private const val CHAIN_PACKED = 2

    /** 实测自最新版 MiuiSystemUI (17.03.260226.r) 的常用媒体卡片 dimen 默认值（dp）。 */
    private val NATIVE_DIMEN_DEFAULTS_DP = mapOf(
        "album_art_margin_bottom" to 23f,
        "album_art_margin_right" to 12f,
        "album_art_width" to 52.5f,
        "header_artist_margin_top" to 4f,
        "media_action_height" to 50f,
        "media_action_width" to 60f,
        "media_control_action_left_margin" to 6f,
        "media_control_seamless" to 34f,
        "media_control_seekbar_bottom_margin" to 16f,
        "media_control_title_top_margin" to 21f,
        "media_header_title_margin_end" to 6f,
        "media_hyper_seekbar_height" to 38f,
        "media_margin_left" to 16f,
        "media_progressbar_margin_top" to 2f,
        "media_time_width" to 52f,
        "qs_media_session_height_expanded" to 185f,
        "seamless_margin_right" to 25f,
        "seekbar_margin_left" to 2f,
    )

    private data class RectNode(
        var x: Float,
        var y: Float,
        var width: Float,
        var height: Float,
        var visible: Boolean = true,
    )

    private data class RawConstraint(
        val id: String,
        val visible: Boolean = true,
        val alpha: Float? = null,
        val textAlign: MediaTextAlign? = null,
        val rawWidth: Float? = null,
        val rawHeight: Float? = null,
        val marginAll: Float = 0f,
        val marginStart: Float? = null,
        val marginEnd: Float? = null,
        val marginTop: Float? = null,
        val marginBottom: Float? = null,
        val startToStartOf: String? = null,
        val startToEndOf: String? = null,
        val endToStartOf: String? = null,
        val endToEndOf: String? = null,
        val topToTopOf: String? = null,
        val topToBottomOf: String? = null,
        val bottomToTopOf: String? = null,
        val bottomToBottomOf: String? = null,
        val baselineToBaselineOf: String? = null,
        val horizontalBias: Float = 0.5f,
        val verticalBias: Float = 0.5f,
        val horizontalChainStyle: Int? = null,
        val horizontalWeight: Float = 0f,
        val isGuideline: Boolean = false,
        val guidelineVertical: Boolean = true,
        val guideBegin: Float? = null,
        val guideEnd: Float? = null,
        val guidePercent: Float? = null,
        val isBarrier: Boolean = false,
    ) {
        val mStart: Float get() = marginStart ?: marginAll
        val mEnd: Float get() = marginEnd ?: marginAll
        val mTop: Float get() = marginTop ?: marginAll
        val mBottom: Float get() = marginBottom ?: marginAll
    }

    fun looksLikeConstraintSetXml(raw: String?): Boolean {
        val text = raw?.trimStart('\uFEFF')?.trim().orEmpty()
        return text.startsWith("<") &&
            (text.contains("<ConstraintSet", ignoreCase = true) ||
                text.contains("<Constraint", ignoreCase = true))
    }

    fun parse(
        raw: String?,
        host: MediaCardHost = MediaCardHost.NOTIFICATION,
        name: String? = null,
    ): MediaCardLayoutSpec? {
        if (!looksLikeConstraintSetXml(raw)) return null
        val cleaned = raw!!.trimStart('\uFEFF').trim()
        val constraints = runCatching { parseXmlConstraints(cleaned) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return solveConstraints(constraints, host, name)
    }

    private fun solveConstraints(
        constraints: List<RawConstraint>,
        host: MediaCardHost,
        name: String?,
    ): MediaCardLayoutSpec? {
        val mappedElements = constraints.mapNotNull { c ->
            if (c.isGuideline || c.isBarrier) null else mapIdToElement(c.id)?.let { el -> el to c }
        }
        val bgConstraint = constraints.firstOrNull { isBackgroundId(it.id) }
        if (mappedElements.isEmpty() && bgConstraint == null) return null

        val base = MediaCardLayoutPresets.forStyle(
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM,
            host,
        )
        val rawHeightDp = bgConstraint?.rawHeight?.takeIf { it > 0f }
        val canvasW = MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH
        val canvasH = if (rawHeightDp != null) {
            (rawHeightDp * (host.defaultCardHeight / host.refHeight)).coerceIn(
                MediaCardLayoutSpec.Limits.CARD_HEIGHT_MIN,
                MediaCardLayoutSpec.Limits.CARD_HEIGHT_MAX,
            )
        } else {
            base.cardHeight
        }

        val nodes = HashMap<String, RectNode>()
        val rootRect = RectNode(0f, 0f, canvasW, canvasH, true)
        nodes["parent"] = rootRect
        nodes["media_bg"] = rootRect
        nodes["media_bg_view"] = rootRect
        bgConstraint?.let { nodes[it.id] = rootRect }

        // 预填默认几何（每个别名各自独立副本，避免后续修改互相污染）
        MediaLayoutElement.entries.forEach { el ->
            if (el == MediaLayoutElement.CANVAS) return@forEach
            val pos = base.elementPosition(el) ?: return@forEach
            val size = base.elementSize(el) ?: return@forEach
            val h = base.textSpecOf(el)?.effectiveHeight() ?: size.second
            elementAliases(el).forEach { alias ->
                nodes[alias] = RectNode(pos.first, pos.second, size.first, h, base.isElementVisible(el))
            }
        }

        val byId = constraints.associateBy { it.id }
        constraints.forEach { c ->
            if (isBackgroundId(c.id) || c.isBarrier) return@forEach
            if (c.isGuideline) {
                val gx = if (c.guidelineVertical) {
                    c.guideBegin ?: c.guideEnd?.let { canvasW - it } ?: c.guidePercent?.let { canvasW * it } ?: 0f
                } else 0f
                val gy = if (!c.guidelineVertical) {
                    c.guideBegin ?: c.guideEnd?.let { canvasH - it } ?: c.guidePercent?.let { canvasH * it } ?: 0f
                } else 0f
                nodes[c.id] = RectNode(gx, gy, 0f, 0f, false)
                return@forEach
            }
            val el = mapIdToElement(c.id)
            val node = nodes[c.id] ?: if (el != null) {
                val pos = base.elementPosition(el) ?: (0f to 0f)
                val size = base.elementSize(el) ?: (40f to 40f)
                val h = base.textSpecOf(el)?.effectiveHeight() ?: size.second
                RectNode(pos.first, pos.second, size.first, h, c.visible).also { nodes[c.id] = it }
            } else {
                // 透明锚点容器（如 actions）默认撑满宽度
                val defaultW = if (c.id == "actions") canvasW else 40f
                val defaultH = if (c.id == "actions") 50f else 40f
                RectNode(0f, 0f, defaultW, defaultH, c.visible).also { nodes[c.id] = it }
            }
            node.visible = c.visible
            when {
                c.rawWidth == MATCH_PARENT -> node.width = (canvasW - c.mStart - c.mEnd).coerceAtLeast(1f)
                c.rawWidth != null && c.rawWidth > 0f -> node.width = c.rawWidth
            }
            when {
                c.rawHeight == MATCH_PARENT -> node.height = (canvasH - c.mTop - c.mBottom).coerceAtLeast(1f)
                c.rawHeight != null && c.rawHeight > 0f -> node.height = c.rawHeight
            }
        }

        val horizontalChains = detectHorizontalChains(byId)
        val chainMemberIds = horizontalChains.flatMapTo(HashSet()) { it.map(RawConstraint::id) }

        repeat(MAX_SOLVE_PASSES) {
            var changed = false

            // 1. 先求解非水平链成员的 X 轴与所有成员的 Y 轴
            byId.values.forEach { c ->
                if (isBackgroundId(c.id) || c.isGuideline || c.isBarrier) return@forEach
                val node = nodes[c.id] ?: return@forEach

                if (c.id !in chainMemberIds) {
                    val leftEdge = c.startToStartOf?.let { nodes[it]?.let { a -> a.x + c.mStart } }
                        ?: c.startToEndOf?.let { nodes[it]?.let { a -> a.x + a.width + c.mStart } }
                    val rightEdge = c.endToEndOf?.let { nodes[it]?.let { a -> a.x + a.width - c.mEnd } }
                        ?: c.endToStartOf?.let { nodes[it]?.let { a -> a.x - c.mEnd } }

                    if (leftEdge != null && rightEdge != null) {
                        if (c.rawWidth == MATCH_CONSTRAINT || c.rawWidth == MATCH_PARENT) {
                            val nextW = (rightEdge - leftEdge).coerceAtLeast(1f)
                            if (abs(node.x - leftEdge) > 0.05f || abs(node.width - nextW) > 0.05f) {
                                node.x = leftEdge
                                node.width = nextW
                                changed = true
                            }
                        } else {
                            val freeSpace = rightEdge - leftEdge - node.width
                            val nextX = leftEdge + freeSpace * c.horizontalBias
                            if (abs(node.x - nextX) > 0.05f) {
                                node.x = nextX
                                changed = true
                            }
                        }
                    } else if (leftEdge != null) {
                        if (abs(node.x - leftEdge) > 0.05f) {
                            node.x = leftEdge
                            changed = true
                        }
                    } else if (rightEdge != null) {
                        val nextX = rightEdge - node.width
                        if (abs(node.x - nextX) > 0.05f) {
                            node.x = nextX
                            changed = true
                        }
                    }
                }

                val topEdge = c.topToTopOf?.let { nodes[it]?.let { a -> a.y + c.mTop } }
                    ?: c.topToBottomOf?.let { nodes[it]?.let { a -> a.y + a.height + c.mTop } }
                val bottomEdge = c.bottomToBottomOf?.let { nodes[it]?.let { a -> a.y + a.height - c.mBottom } }
                    ?: c.bottomToTopOf?.let { nodes[it]?.let { a -> a.y - c.mBottom } }
                val baselineAnchor = c.baselineToBaselineOf?.let { nodes[it] }

                if (topEdge != null && bottomEdge != null) {
                    if (c.rawHeight == MATCH_CONSTRAINT || c.rawHeight == MATCH_PARENT) {
                        val nextH = (bottomEdge - topEdge).coerceAtLeast(1f)
                        if (abs(node.y - topEdge) > 0.05f || abs(node.height - nextH) > 0.05f) {
                            node.y = topEdge
                            node.height = nextH
                            changed = true
                        }
                    } else {
                        val freeSpace = bottomEdge - topEdge - node.height
                        val nextY = topEdge + freeSpace * c.verticalBias
                        if (abs(node.y - nextY) > 0.05f) {
                            node.y = nextY
                            changed = true
                        }
                    }
                } else if (topEdge != null) {
                    if (abs(node.y - topEdge) > 0.05f) {
                        node.y = topEdge
                        changed = true
                    }
                } else if (bottomEdge != null) {
                    val nextY = bottomEdge - node.height
                    if (abs(node.y - nextY) > 0.05f) {
                        node.y = nextY
                        changed = true
                    }
                } else if (baselineAnchor != null) {
                    val nextY = baselineAnchor.y + (baselineAnchor.height - node.height) * 0.5f
                    if (abs(node.y - nextY) > 0.05f) {
                        node.y = nextY
                        changed = true
                    }
                }
            }

            // 2. 求解所有水平链（支持 spread / spread_inside / packed + weight）
            horizontalChains.forEach { chain ->
                if (solveHorizontalChain(chain, nodes)) {
                    changed = true
                }
            }

            if (!changed) return@repeat
        }

        val resolvedName = MediaCardLayoutSpecCodec.sanitizeName(name, "XML Layout")
        var spec = base.copy(
            id = MediaCardLayoutSpecCodec.newUserId(),
            name = resolvedName,
            cardHeight = canvasH,
        )

        mappedElements.forEach { (el, c) ->
            val node = nodes[c.id] ?: return@forEach
            val textSpec = spec.textSpecOf(el)
            spec = if (textSpec != null) {
                val explicitH = if (c.rawHeight != null && c.rawHeight > 0f) {
                    node.height.coerceIn(MediaTextSpec.Limits.HEIGHT_MIN, MediaTextSpec.Limits.HEIGHT_MAX)
                } else {
                    0f
                }
                spec.withTextSpec(
                    el,
                    textSpec.copy(
                        visible = node.visible,
                        x = node.x,
                        y = node.y,
                        width = node.width,
                        height = explicitH,
                        align = c.textAlign ?: textSpec.align,
                        alpha = c.alpha ?: textSpec.alpha,
                    ),
                )
            } else {
                spec.setElementPosition(el, node.x, node.y)
                    .setElementSize(el, node.width, node.height)
                    .let { cur ->
                        val withVis = if (cur.isElementVisible(el) != node.visible) cur.toggleElementVisible(el) else cur
                        c.alpha?.let { withVis.setElementAlpha(el, it) } ?: withVis
                    }
            }
        }

        return spec.clamped()
    }

    /**
     * 识别双向首尾相连的水平链（A.endToStartOf == B && B.startToEndOf == A），自动规避自环/循环链。
     */
    private fun detectHorizontalChains(byId: Map<String, RawConstraint>): List<List<RawConstraint>> {
        val nextOf = HashMap<String, String>()
        val prevOf = HashMap<String, String>()
        byId.values.forEach { a ->
            val bId = a.endToStartOf ?: return@forEach
            if (bId == a.id) return@forEach
            val b = byId[bId] ?: return@forEach
            if (b.startToEndOf == a.id) {
                nextOf[a.id] = b.id
                prevOf[b.id] = a.id
            }
        }
        val chains = mutableListOf<List<RawConstraint>>()
        val visited = HashSet<String>()
        nextOf.keys.forEach { startId ->
            if (startId in prevOf || startId in visited) return@forEach
            val chain = mutableListOf<RawConstraint>()
            var cur: String? = startId
            while (cur != null && visited.add(cur)) {
                byId[cur]?.let { chain += it }
                cur = nextOf[cur]
            }
            if (chain.size >= 2) {
                chains += chain
            }
        }
        return chains
    }

    private fun solveHorizontalChain(
        chain: List<RawConstraint>,
        nodes: Map<String, RectNode>,
    ): Boolean {
        val head = chain.first()
        val tail = chain.last()
        val leftBound = head.startToStartOf?.let { nodes[it]?.x }
            ?: head.startToEndOf?.let { nodes[it]?.let { a -> a.x + a.width } }
            ?: 0f
        val rightBound = tail.endToEndOf?.let { nodes[it]?.let { a -> a.x + a.width } }
            ?: tail.endToStartOf?.let { nodes[it]?.x }
            ?: MediaCardLayoutSpec.Limits.CANVAS_REF_WIDTH
        val totalSpan = (rightBound - leftBound).coerceAtLeast(1f)

        val visibleItems = chain.filter { nodes[it.id]?.visible != false }
        if (visibleItems.isEmpty()) return false

        val totalMargins = visibleItems.sumOf { (it.mStart + it.mEnd).toDouble() }.toFloat()
        val matchItems = visibleItems.filter { it.rawWidth == MATCH_CONSTRAINT }
        val totalWeight = matchItems.sumOf {
            (if (it.horizontalWeight > 0f) it.horizontalWeight else 1f).toDouble()
        }.toFloat()

        var changed = false
        if (matchItems.isNotEmpty() && totalWeight > 0f) {
            val fixedWidth = visibleItems
                .filter { it !in matchItems }
                .sumOf { (nodes[it.id]?.width ?: 0f).toDouble() }
                .toFloat()
            val remaining = (totalSpan - totalMargins - fixedWidth).coerceAtLeast(0f)
            var cursor = leftBound
            visibleItems.forEach { c ->
                val node = nodes[c.id] ?: return@forEach
                cursor += c.mStart
                val w = if (c in matchItems) {
                    val itemWeight = if (c.horizontalWeight > 0f) c.horizontalWeight else 1f
                    (remaining * (itemWeight / totalWeight)).coerceAtLeast(1f)
                } else {
                    node.width
                }
                if (abs(node.x - cursor) > 0.05f || abs(node.width - w) > 0.05f) {
                    node.x = cursor
                    node.width = w
                    changed = true
                }
                cursor += w + c.mEnd
            }
            return changed
        }

        val contentWidth = visibleItems.sumOf { (nodes[it.id]?.width ?: 0f).toDouble() }.toFloat()
        val freeSpace = (totalSpan - totalMargins - contentWidth).coerceAtLeast(0f)
        val style = head.horizontalChainStyle ?: CHAIN_SPREAD
        val count = visibleItems.size

        var cursor = when (style) {
            CHAIN_SPREAD_INSIDE -> leftBound
            CHAIN_PACKED -> leftBound + freeSpace * head.horizontalBias
            else -> leftBound + freeSpace / (count + 1)
        }
        val gap = when (style) {
            CHAIN_SPREAD_INSIDE -> if (count > 1) freeSpace / (count - 1) else 0f
            CHAIN_PACKED -> 0f
            else -> freeSpace / (count + 1)
        }

        visibleItems.forEachIndexed { idx, c ->
            val node = nodes[c.id] ?: return@forEachIndexed
            cursor += c.mStart
            if (abs(node.x - cursor) > 0.05f) {
                node.x = cursor
                changed = true
            }
            cursor += node.width + c.mEnd
            if (idx < count - 1) cursor += gap
        }
        return changed
    }

    private fun parseXmlConstraints(xml: String): List<RawConstraint> {
        val result = mutableListOf<RawConstraint>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var activeAttrs: MutableMap<String, String>? = null
        var activeDepth = -1

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name
                    if (tag.equals("Constraint", ignoreCase = true) ||
                        tag.equals("Guideline", ignoreCase = true) ||
                        tag.equals("Barrier", ignoreCase = true)
                    ) {
                        val map = HashMap<String, String>()
                        map["__tag"] = tag.lowercase()
                        collectAttributes(parser, map)
                        activeAttrs = map
                        activeDepth = parser.depth
                    } else if (activeAttrs != null &&
                        (tag.equals("Layout", ignoreCase = true) ||
                            tag.equals("PropertySet", ignoreCase = true))
                    ) {
                        collectAttributes(parser, activeAttrs)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (activeAttrs != null && parser.depth == activeDepth) {
                        buildRawConstraint(activeAttrs)?.let(result::add)
                        activeAttrs = null
                        activeDepth = -1
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun collectAttributes(parser: XmlPullParser, target: MutableMap<String, String>) {
        for (i in 0 until parser.attributeCount) {
            val local = parser.getAttributeName(i).substringAfter(':')
            val value = parser.getAttributeValue(i)?.trim() ?: continue
            target[local] = value
        }
    }

    private fun buildRawConstraint(attrs: Map<String, String>): RawConstraint? {
        val rawId = attrs["id"]?.let(::normalizeId) ?: return null
        if (rawId.isEmpty()) return null
        val tag = attrs["__tag"]
        val guideBegin = parseDimen(attrs["layout_constraintGuide_begin"])
        val guideEnd = parseDimen(attrs["layout_constraintGuide_end"])
        val guidePercent = parseFiniteFloat(attrs["layout_constraintGuide_percent"])?.coerceIn(0f, 1f)
        val isGuideline = tag == "guideline" || guideBegin != null || guideEnd != null || guidePercent != null
        val isBarrier = tag == "barrier" || attrs.containsKey("barrierDirection") || attrs.containsKey("constraint_referenced_ids")
        val orientation = attrs["orientation"]?.lowercase()
        val guidelineVertical = orientation != "horizontal" && orientation != "0"

        val visibility = attrs["visibility"]?.lowercase()
        val visible = visibility != "gone" && visibility != "invisible" && visibility != "8" && visibility != "4"
        val marginAll = parseDimen(attrs["layout_margin"]) ?: 0f
        return RawConstraint(
            id = rawId,
            visible = visible,
            alpha = parseFiniteFloat(attrs["alpha"])?.coerceIn(0f, 1f),
            textAlign = parseGravityToAlign(attrs["gravity"]),
            rawWidth = parseDimen(attrs["layout_width"]),
            rawHeight = parseDimen(attrs["layout_height"]),
            marginAll = marginAll,
            marginStart = parseDimen(attrs["layout_marginStart"]) ?: parseDimen(attrs["layout_marginLeft"]),
            marginEnd = parseDimen(attrs["layout_marginEnd"]) ?: parseDimen(attrs["layout_marginRight"]),
            marginTop = parseDimen(attrs["layout_marginTop"]),
            marginBottom = parseDimen(attrs["layout_marginBottom"]),
            startToStartOf = parseAnchor(attrs["layout_constraintStart_toStartOf"])
                ?: parseAnchor(attrs["layout_constraintLeft_toLeftOf"]),
            startToEndOf = parseAnchor(attrs["layout_constraintStart_toEndOf"])
                ?: parseAnchor(attrs["layout_constraintLeft_toRightOf"]),
            endToStartOf = parseAnchor(attrs["layout_constraintEnd_toStartOf"])
                ?: parseAnchor(attrs["layout_constraintRight_toLeftOf"]),
            endToEndOf = parseAnchor(attrs["layout_constraintEnd_toEndOf"])
                ?: parseAnchor(attrs["layout_constraintRight_toRightOf"]),
            topToTopOf = parseAnchor(attrs["layout_constraintTop_toTopOf"]),
            topToBottomOf = parseAnchor(attrs["layout_constraintTop_toBottomOf"]),
            bottomToTopOf = parseAnchor(attrs["layout_constraintBottom_toTopOf"]),
            bottomToBottomOf = parseAnchor(attrs["layout_constraintBottom_toBottomOf"]),
            baselineToBaselineOf = parseAnchor(attrs["layout_constraintBaseline_toBaselineOf"]),
            horizontalBias = parseFiniteFloat(attrs["layout_constraintHorizontal_bias"])?.coerceIn(0f, 1f) ?: 0.5f,
            verticalBias = parseFiniteFloat(attrs["layout_constraintVertical_bias"])?.coerceIn(0f, 1f) ?: 0.5f,
            horizontalChainStyle = parseChainStyle(attrs["layout_constraintHorizontal_chainStyle"]),
            horizontalWeight = parseFiniteFloat(attrs["layout_constraintHorizontal_weight"])?.coerceAtLeast(0f) ?: 0f,
            isGuideline = isGuideline,
            guidelineVertical = guidelineVertical,
            guideBegin = guideBegin,
            guideEnd = guideEnd,
            guidePercent = guidePercent,
            isBarrier = isBarrier,
        )
    }

    private fun parseFiniteFloat(raw: String?): Float? =
        raw?.toFloatOrNull()?.takeIf { it.isFinite() }

    private fun parseChainStyle(raw: String?): Int? = when (raw?.trim()?.lowercase()) {
        "spread", "0" -> CHAIN_SPREAD
        "spread_inside", "1" -> CHAIN_SPREAD_INSIDE
        "packed", "2" -> CHAIN_PACKED
        else -> null
    }

    private fun parseGravityToAlign(raw: String?): MediaTextAlign? {
        val text = raw?.trim()?.lowercase().orEmpty()
        if (text.isEmpty()) return null
        return when {
            text.contains("center_horizontal") || text == "center" || text == "0x11" || text == "0x00000011" ->
                MediaTextAlign.CENTER
            text.contains("end") || text.contains("right") -> MediaTextAlign.END
            text.contains("start") || text.contains("left") -> MediaTextAlign.START
            else -> null
        }
    }

    private fun normalizeId(raw: String): String =
        raw.trim()
            .removePrefix("@+id/")
            .removePrefix("@id/")
            .removePrefix("@android:id/")
            .trim()

    private fun parseAnchor(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean == "-1" || clean == "unset") return null
        if (clean.equals("parent", ignoreCase = true) || clean == "0") return "parent"
        return normalizeId(clean).takeIf { it.isNotEmpty() }
    }

    private fun parseDimen(raw: String?): Float? {
        val clean = raw?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return null
        if (clean == "match_parent" || clean == "-1") return MATCH_PARENT
        if (clean == "wrap_content" || clean == "-2") return WRAP_CONTENT
        if (clean.startsWith("@dimen/")) {
            val dimenName = clean.removePrefix("@dimen/")
            return NATIVE_DIMEN_DEFAULTS_DP[dimenName]
        }
        // 兼容常见输入/OCR 误差，例如 "Odp" -> "0dp"
        val normalized = if (clean.startsWith("odp") || clean.startsWith("opx")) {
            "0" + clean.drop(1)
        } else {
            clean
        }
        val isPx = normalized.endsWith("px")
        val numStr = normalized
            .removeSuffix("dip")
            .removeSuffix("dp")
            .removeSuffix("sp")
            .removeSuffix("px")
            .trim()
        val parsed = numStr.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        // 假设标准 xxhdpi (3px = 1dp) 将裸 px 近似折算回 dp，避免像素坐标直接溢出画布
        return if (isPx && parsed != 0f) parsed / 3f else parsed
    }

    private fun isBackgroundId(id: String): Boolean = when (id) {
        "media_bg", "media_bg_view", "qs_media_controls", "notification_media_bg" -> true
        else -> false
    }

    private fun mapIdToElement(id: String): MediaLayoutElement? = when (id) {
        "album_art" -> MediaLayoutElement.ALBUM_ART
        "header_title", "title" -> MediaLayoutElement.TITLE
        "header_artist", "artist" -> MediaLayoutElement.ARTIST
        "media_progress_bar", "seekbar", "seek_bar" -> MediaLayoutElement.PROGRESS_BAR
        "media_elapsed_time", "elapsed_time" -> MediaLayoutElement.ELAPSED_TIME
        "media_total_time", "total_time" -> MediaLayoutElement.TOTAL_TIME
        "media_seamless", "seamless" -> MediaLayoutElement.SEAMLESS
        "action0" -> MediaLayoutElement.ACTION_0
        "action1" -> MediaLayoutElement.ACTION_1
        "action2" -> MediaLayoutElement.ACTION_2
        "action3" -> MediaLayoutElement.ACTION_3
        "action4" -> MediaLayoutElement.ACTION_4
        "music_wave" -> MediaLayoutElement.MUSIC_WAVE
        "app_name" -> MediaLayoutElement.APP_NAME
        "app_icon" -> MediaLayoutElement.APP_ICON
        else -> null
    }

    private fun elementAliases(element: MediaLayoutElement): List<String> = when (element) {
        MediaLayoutElement.CANVAS -> emptyList()
        MediaLayoutElement.ALBUM_ART -> listOf("album_art")
        MediaLayoutElement.TITLE -> listOf("header_title", "title")
        MediaLayoutElement.ARTIST -> listOf("header_artist", "artist")
        MediaLayoutElement.PROGRESS_BAR -> listOf("media_progress_bar", "seekbar", "seek_bar")
        MediaLayoutElement.ELAPSED_TIME -> listOf("media_elapsed_time", "elapsed_time")
        MediaLayoutElement.TOTAL_TIME -> listOf("media_total_time", "total_time")
        MediaLayoutElement.SEAMLESS -> listOf("media_seamless", "seamless")
        MediaLayoutElement.ACTION_0 -> listOf("action0")
        MediaLayoutElement.ACTION_1 -> listOf("action1")
        MediaLayoutElement.ACTION_2 -> listOf("action2")
        MediaLayoutElement.ACTION_3 -> listOf("action3")
        MediaLayoutElement.ACTION_4 -> listOf("action4")
        MediaLayoutElement.MUSIC_WAVE -> listOf("music_wave")
        MediaLayoutElement.APP_NAME -> listOf("app_name")
        MediaLayoutElement.APP_ICON -> listOf("app_icon")
    }
}
