// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.layout

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

/**
 * [MediaCardLayoutSpec] 的紧凑 JSON 编解码与导入导出工具（对齐 LyricAnimSpecCodec 契约）。
 */
object MediaCardLayoutSpecCodec {
    const val FORMAT_VERSION = 2
    const val USER_ID_PREFIX = "user_"
    const val MAX_USER_PRESETS = 20
    const val MAX_NAME_LENGTH = 24

    fun newUserId(): String = USER_ID_PREFIX + UUID.randomUUID().toString().take(8)

    fun sanitizeName(raw: String?, fallback: String): String =
        raw?.trim()?.take(MAX_NAME_LENGTH)?.takeIf { it.isNotEmpty() } ?: fallback

    fun generateUniqueName(baseName: String, takenNames: Set<String>): String {
        val cleanBase = sanitizeName(baseName, baseName)
        if (cleanBase !in takenNames) return cleanBase
        var index = 2
        while (true) {
            val suffix = " ($index)"
            val maxBaseLen = (MAX_NAME_LENGTH - suffix.length).coerceAtLeast(1)
            val candidate = cleanBase.take(maxBaseLen) + suffix
            if (candidate !in takenNames) return candidate
            index++
        }
    }

    fun toJson(spec: MediaCardLayoutSpec): JSONObject {
        val s = spec.clamped()
        return JSONObject().apply {
            put("v", FORMAT_VERSION)
            put("id", s.id)
            put("name", s.name)
            put("h", s.cardHeight.toDouble())
            put("cover", boxToJson(s.albumArt))
            put("cr", s.coverCornerRadius.toDouble())
            put("title", textToJson(s.title))
            put("artist", textToJson(s.artist))
            put("prog", boxToJson(s.progressBar))
            put("et", textToJson(s.elapsedTime))
            put("tt", textToJson(s.totalTime))
            put("sr", s.seamlessRole.wireName)
            put("seamless", buttonToJson(s.seamless))
            put("oui_is", s.oneUiIdentityIconSize.toDouble())
            put("oui_gap", s.oneUiIdentityGap.toDouble())
            put("oui_ts", s.oneUiIdentityTextSize.toDouble())
            put("a4dev", s.action4AsDeviceSwitch)
            put("a0", buttonToJson(s.action0))
            put("a1", buttonToJson(s.action1))
            put("a2", buttonToJson(s.action2))
            put("a3", buttonToJson(s.action3))
            put("a4", buttonToJson(s.action4))
            put("wave", boxToJson(s.musicWave))
            put("appName", textToJson(s.appName))
            put("appIcon", boxToJson(s.appIcon))
        }
    }

    fun encode(spec: MediaCardLayoutSpec): String = toJson(spec).toString()

    fun decode(raw: String?): MediaCardLayoutSpec? {
        if (raw.isNullOrBlank()) return null
        return try {
            fromJson(JSONObject(raw))
        } catch (_: JSONException) {
            null
        }
    }

    fun encodeList(list: List<MediaCardLayoutSpec>): String =
        JSONArray().apply { list.forEach { put(toJson(it)) } }.toString()

    fun decodeList(raw: String?): List<MediaCardLayoutSpec> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            parseArray(JSONArray(raw), keepIds = true)
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun encodeExport(
        list: List<MediaCardLayoutSpec>,
        assets: Map<String, String> = emptyMap(),
    ): String = JSONObject().apply {
        put("v", FORMAT_VERSION)
        put("type", "hyperlyric_media_layout_spec")
        put("presets", JSONArray().apply { list.forEach { put(toJson(it)) } })
        if (assets.isNotEmpty()) {
            put("assets", JSONObject().apply {
                assets.forEach { (id, payload) -> put(id, payload) }
            })
        }
    }.toString(2)

    fun decodeImport(
        raw: String?,
        host: MediaCardHost = MediaCardHost.NOTIFICATION,
        maxCount: Int = MAX_USER_PRESETS,
        importAssetPayload: ((String) -> String?)? = null,
    ): List<MediaCardLayoutSpec> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || maxCount <= 0) return emptyList()
        if (MediaConstraintSetXmlParser.looksLikeConstraintSetXml(text)) {
            return listOfNotNull(MediaConstraintSetXmlParser.parse(text, host = host)).take(maxCount)
        }
        val rawAssets = HashMap<String, String>()
        val parsed = try {
            when {
                text.startsWith("[") -> parseArray(JSONArray(text), keepIds = true)
                else -> {
                    val obj = JSONObject(text)
                    val array = obj.optJSONArray("presets")
                    val presets = if (array != null) {
                        parseArray(array, keepIds = true)
                    } else {
                        listOfNotNull(fromJson(obj))
                    }
                    if (presets.isNotEmpty()) {
                        val assetsObj = obj.optJSONObject("assets")
                        if (assetsObj != null) {
                            val keys = assetsObj.keys()
                            while (keys.hasNext()) {
                                val oldId = keys.next()
                                val payload = assetsObj.optNonNullString(oldId)
                                if (!payload.isNullOrBlank()) {
                                    rawAssets[oldId] = payload
                                }
                            }
                        }
                    }
                    presets
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
        if (parsed.isEmpty()) return emptyList()

        val kept = parsed.take(maxCount)
        val assetIdMap = HashMap<String, String>()
        if (rawAssets.isNotEmpty() && importAssetPayload != null) {
            val neededIds = kept.flatMapTo(HashSet()) { it.referencedCustomAssetIds() }
            neededIds.forEach { oldId ->
                val payload = rawAssets[oldId] ?: return@forEach
                val newId = importAssetPayload(payload)
                if (!newId.isNullOrBlank()) {
                    assetIdMap[oldId] = newId
                }
            }
        }
        return kept.map { spec ->
            spec.copy(id = newUserId()).remapCustomAssetIds(assetIdMap)
        }
    }

    private fun parseArray(array: JSONArray, keepIds: Boolean): List<MediaCardLayoutSpec> {
        val result = ArrayList<MediaCardLayoutSpec>()
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val spec = fromJson(obj) ?: continue
            val unique = if (keepIds && seen.add(spec.id)) spec else spec.copy(id = newUserId())
            result += unique
            if (result.size >= MAX_USER_PRESETS) break
        }
        return result
    }

    fun fromJson(obj: JSONObject): MediaCardLayoutSpec? {
        if (!obj.has("h") || obj.optJSONObject("title") == null || obj.optJSONObject("a2") == null) {
            return null
        }
        val fallback = MediaCardLayoutPresets.notificationSystem
        val id = obj.optNonNullString("id")?.takeIf { it.isNotBlank() } ?: newUserId()
        val name = sanitizeName(obj.optNonNullString("name"), id)
        return MediaCardLayoutSpec(
            id = id,
            name = name,
            cardHeight = obj.optDouble("h", fallback.cardHeight.toDouble()).toFloat(),
            albumArt = boxFromJson(obj.optJSONObject("cover"), fallback.albumArt),
            coverCornerRadius = obj.optDouble("cr", fallback.coverCornerRadius.toDouble()).toFloat(),
            title = textFromJson(obj.optJSONObject("title"), fallback.title),
            artist = textFromJson(obj.optJSONObject("artist"), fallback.artist),
            progressBar = boxFromJson(obj.optJSONObject("prog"), fallback.progressBar),
            elapsedTime = textFromJson(obj.optJSONObject("et"), fallback.elapsedTime),
            totalTime = textFromJson(obj.optJSONObject("tt"), fallback.totalTime),
            seamlessRole = MediaSeamlessRole.parse(obj.optNonNullString("sr") ?: fallback.seamlessRole.wireName),
            seamless = buttonFromJson(obj.optJSONObject("seamless"), fallback.seamless),
            oneUiIdentityIconSize = obj.optDouble("oui_is", fallback.oneUiIdentityIconSize.toDouble()).toFloat(),
            oneUiIdentityGap = obj.optDouble("oui_gap", fallback.oneUiIdentityGap.toDouble()).toFloat(),
            oneUiIdentityTextSize = obj.optDouble("oui_ts", fallback.oneUiIdentityTextSize.toDouble()).toFloat(),
            action4AsDeviceSwitch = obj.optBoolean("a4dev", false),
            action0 = buttonFromJson(obj.optJSONObject("a0"), fallback.action0),
            action1 = buttonFromJson(obj.optJSONObject("a1"), fallback.action1),
            action2 = buttonFromJson(obj.optJSONObject("a2"), fallback.action2),
            action3 = buttonFromJson(obj.optJSONObject("a3"), fallback.action3),
            action4 = buttonFromJson(obj.optJSONObject("a4"), fallback.action4),
            musicWave = boxFromJson(obj.optJSONObject("wave"), fallback.musicWave),
            appName = textFromJson(obj.optJSONObject("appName"), fallback.appName),
            appIcon = boxFromJson(obj.optJSONObject("appIcon"), fallback.appIcon),
        ).clamped()
    }

    private fun boxToJson(b: MediaBoxSpec): JSONObject = JSONObject().apply {
        put("v", b.visible)
        put("x", b.x.toDouble())
        put("y", b.y.toDouble())
        put("w", b.width.toDouble())
        put("h", b.height.toDouble())
        if (abs(b.alpha - 1f) > 0.001f) put("al", b.alpha.toDouble())
        b.tintColor?.let { put("c", it) }
        b.lightTintColor?.let { put("lc", it) }
        b.secondaryColor?.let { put("c2", it) }
        b.lightSecondaryColor?.let { put("lc2", it) }
        if (abs(b.contentScale - 1f) > 0.001f) put("cs", b.contentScale.toDouble())
        if (abs(b.thumbScale - 1f) > 0.001f) put("ts", b.thumbScale.toDouble())
        b.customAssetId?.let { put("as", it) }
    }

    private fun boxFromJson(obj: JSONObject?, fallback: MediaBoxSpec): MediaBoxSpec {
        if (obj == null) return fallback
        return MediaBoxSpec(
            visible = obj.optBoolean("v", fallback.visible),
            x = obj.optDouble("x", fallback.x.toDouble()).toFloat(),
            y = obj.optDouble("y", fallback.y.toDouble()).toFloat(),
            width = obj.optDouble("w", fallback.width.toDouble()).toFloat(),
            height = obj.optDouble("h", fallback.height.toDouble()).toFloat(),
            alpha = obj.optDouble("al", fallback.alpha.toDouble()).toFloat(),
            tintColor = obj.optIntOrFallback("c", fallback.tintColor),
            lightTintColor = obj.optIntOrFallback("lc", fallback.lightTintColor),
            secondaryColor = obj.optIntOrFallback("c2", fallback.secondaryColor),
            lightSecondaryColor = obj.optIntOrFallback("lc2", fallback.lightSecondaryColor),
            contentScale = obj.optDouble("cs", fallback.contentScale.toDouble()).toFloat(),
            thumbScale = obj.optDouble("ts", fallback.thumbScale.toDouble()).toFloat(),
            customAssetId = obj.optNonNullString("as")?.takeIf { it.isNotBlank() } ?: fallback.customAssetId,
        ).clamped()
    }

    private fun textToJson(t: MediaTextSpec): JSONObject = JSONObject().apply {
        put("v", t.visible)
        put("x", t.x.toDouble())
        put("y", t.y.toDouble())
        put("w", t.width.toDouble())
        if (t.height > 0f) put("h", t.height.toDouble())
        put("s", t.fontSize.toDouble())
        put("a", t.align.wireName)
        if (abs(t.alpha - 1f) > 0.001f) put("al", t.alpha.toDouble())
        t.color?.let { put("c", it) }
        t.lightColor?.let { put("lc", it) }
        if (t.fontWeight > 0) put("fw", t.fontWeight)
        if (t.fontFamily.isNotEmpty()) put("ff", t.fontFamily)
        t.marquee?.let { put("mq", it) }
    }

    private fun textFromJson(obj: JSONObject?, fallback: MediaTextSpec): MediaTextSpec {
        if (obj == null) return fallback
        return MediaTextSpec(
            visible = obj.optBoolean("v", fallback.visible),
            x = obj.optDouble("x", fallback.x.toDouble()).toFloat(),
            y = obj.optDouble("y", fallback.y.toDouble()).toFloat(),
            width = obj.optDouble("w", fallback.width.toDouble()).toFloat(),
            height = obj.optDouble("h", fallback.height.toDouble()).toFloat(),
            fontSize = obj.optDouble("s", fallback.fontSize.toDouble()).toFloat(),
            align = MediaTextAlign.parse(obj.optNonNullString("a") ?: fallback.align.wireName),
            alpha = obj.optDouble("al", fallback.alpha.toDouble()).toFloat(),
            color = obj.optIntOrFallback("c", fallback.color),
            lightColor = obj.optIntOrFallback("lc", fallback.lightColor),
            fontWeight = obj.optInt("fw", fallback.fontWeight),
            fontFamily = obj.optNonNullString("ff") ?: fallback.fontFamily,
            marquee = if (obj.has("mq") && !obj.isNull("mq")) obj.optBoolean("mq") else fallback.marquee,
        ).clamped()
    }

    private fun buttonToJson(b: MediaButtonSpec): JSONObject = JSONObject().apply {
        put("v", b.visible)
        put("x", b.x.toDouble())
        put("y", b.y.toDouble())
        put("w", b.width.toDouble())
        put("h", b.height.toDouble())
        put("sc", b.iconScale.toDouble())
        if (abs(b.alpha - 1f) > 0.001f) put("al", b.alpha.toDouble())
        b.tintColor?.let { put("c", it) }
        b.lightTintColor?.let { put("lc", it) }
        b.customAssetId?.let { put("as", it) }
        b.secondaryAssetId?.let { put("as2", it) }
    }

    private fun buttonFromJson(obj: JSONObject?, fallback: MediaButtonSpec): MediaButtonSpec {
        if (obj == null) return fallback
        return MediaButtonSpec(
            visible = obj.optBoolean("v", fallback.visible),
            x = obj.optDouble("x", fallback.x.toDouble()).toFloat(),
            y = obj.optDouble("y", fallback.y.toDouble()).toFloat(),
            width = obj.optDouble("w", fallback.width.toDouble()).toFloat(),
            height = obj.optDouble("h", fallback.height.toDouble()).toFloat(),
            iconScale = obj.optDouble("sc", fallback.iconScale.toDouble()).toFloat(),
            alpha = obj.optDouble("al", fallback.alpha.toDouble()).toFloat(),
            tintColor = obj.optIntOrFallback("c", fallback.tintColor),
            lightTintColor = obj.optIntOrFallback("lc", fallback.lightTintColor),
            customAssetId = obj.optNonNullString("as")?.takeIf { it.isNotBlank() } ?: fallback.customAssetId,
            secondaryAssetId = obj.optNonNullString("as2")?.takeIf { it.isNotBlank() } ?: fallback.secondaryAssetId,
        ).clamped()
    }

    /** 规避 Android `JSONObject.optString` 在值为 JSON `null` 时返回字面量 `"null"` 的行为。 */
    private fun JSONObject.optNonNullString(key: String): String? =
        if (has(key) && !isNull(key)) opt(key)?.toString() else null

    private fun JSONObject.optIntOrFallback(key: String, fallback: Int?): Int? {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return (value as? Number)?.toInt() ?: fallback
    }
}
