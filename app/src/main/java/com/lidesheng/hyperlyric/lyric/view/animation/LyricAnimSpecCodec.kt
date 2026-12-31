// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import com.lidesheng.hyperlyric.common.RootConstants
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/**
 * [LyricAnimSpec] 的 JSON 编解码。解码时对所有数值做夹紧，缺失字段使用默认值；
 * 整体无法解析时返回 null / 空列表，由调用方回退到内置预设。
 */
object LyricAnimSpecCodec {
    const val FORMAT_VERSION = 1
    const val USER_ID_PREFIX = RootConstants.ANIM_USER_ID_PREFIX
    const val MAX_USER_ANIMATIONS = 10
    const val MAX_NAME_LENGTH = 24

    fun newUserId(): String = USER_ID_PREFIX + UUID.randomUUID().toString().take(8)

    fun isUserId(id: String?): Boolean = RootConstants.isUserAnimId(id)

    fun sanitizeName(raw: String?, fallback: String): String =
        raw?.trim()?.take(MAX_NAME_LENGTH)?.takeIf { it.isNotEmpty() } ?: fallback

    // ---- 编码 ----

    fun toJson(spec: LyricAnimSpec): JSONObject = JSONObject().apply {
        put("v", FORMAT_VERSION)
        put("id", spec.id)
        put("name", spec.name)
        put("out", phaseToJson(spec.out))
        put("in", phaseToJson(spec.into))
    }

    fun encode(spec: LyricAnimSpec): String = toJson(spec).toString()

    fun encodeList(list: List<LyricAnimSpec>): String =
        JSONArray().apply { list.forEach { put(toJson(it)) } }.toString()

    /** 导出文本：带版本号的包装对象，便于将来扩展。 */
    fun encodeExport(list: List<LyricAnimSpec>): String = JSONObject().apply {
        put("v", FORMAT_VERSION)
        put("animations", JSONArray().apply { list.forEach { put(toJson(it)) } })
    }.toString(2)

    private fun phaseToJson(p: LyricAnimPhase): JSONObject = JSONObject().apply {
        put("d", p.durationMs)
        put("dl", p.delayMs)
        put("e", p.easing.name)
        put("t", p.tension.toDouble())
        put("a", rangeToJson(p.alpha))
        put("x", rangeToJson(p.translationX))
        put("y", rangeToJson(p.translationY))
        put("sx", rangeToJson(p.scaleX))
        put("sy", rangeToJson(p.scaleY))
        put("r", rangeToJson(p.rotation))
        put("rx", rangeToJson(p.rotationX))
        put("ry", rangeToJson(p.rotationY))
        put("px", p.pivotX.toDouble())
        put("py", p.pivotY.toDouble())
    }

    private fun rangeToJson(r: FloatRange) =
        JSONArray().put(r.from.toDouble()).put(r.to.toDouble())

    // ---- 解码 ----

    fun decode(raw: String?): LyricAnimSpec? {
        if (raw.isNullOrBlank()) return null
        return try {
            fromJson(JSONObject(raw))
        } catch (_: JSONException) {
            null
        }
    }

    fun decodeList(raw: String?): List<LyricAnimSpec> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            parseArray(JSONArray(raw))
        } catch (_: JSONException) {
            emptyList()
        }
    }

    /**
     * 解析导入文本。接受：导出包装对象、单个动画对象、动画数组。
     * 返回的动画 id 均重新生成，避免与已有动画冲突。
     */
    fun decodeImport(raw: String?): List<LyricAnimSpec> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        val parsed = try {
            when {
                text.startsWith("[") -> parseArray(JSONArray(text), keepIds = true)
                else -> {
                    val obj = JSONObject(text)
                    val array = obj.optJSONArray("animations")
                    if (array != null) {
                        parseArray(array, keepIds = true)
                    } else {
                        listOfNotNull(fromJson(obj))
                    }
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
        return parsed.map { it.copy(id = newUserId()) }
    }

    private fun parseArray(array: JSONArray, keepIds: Boolean = true): List<LyricAnimSpec> {
        val result = ArrayList<LyricAnimSpec>()
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val spec = fromJson(obj) ?: continue
            val unique = if (keepIds && seen.add(spec.id)) spec else spec.copy(id = newUserId())
            result += unique
            if (result.size >= MAX_USER_ANIMATIONS) break
        }
        return result
    }

    fun fromJson(obj: JSONObject): LyricAnimSpec? {
        val outObj = obj.optJSONObject("out") ?: return null
        val inObj = obj.optJSONObject("in") ?: return null
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: newUserId()
        val name = sanitizeName(obj.optString("name"), id)
        return LyricAnimSpec(
            id = id,
            name = name,
            out = phaseFromJson(outObj),
            into = phaseFromJson(inObj)
        ).clamped()
    }

    private fun phaseFromJson(o: JSONObject): LyricAnimPhase {
        val d = LyricAnimPhase()
        return LyricAnimPhase(
            durationMs = o.optInt("d", d.durationMs),
            delayMs = o.optInt("dl", d.delayMs),
            easing = LyricEasing.parse(o.optString("e")) ?: d.easing,
            tension = o.optDouble("t", d.tension.toDouble()).toFloat(),
            alpha = rangeFrom(o, "a", d.alpha),
            translationX = rangeFrom(o, "x", d.translationX),
            translationY = rangeFrom(o, "y", d.translationY),
            scaleX = rangeFrom(o, "sx", d.scaleX),
            scaleY = rangeFrom(o, "sy", d.scaleY),
            rotation = rangeFrom(o, "r", d.rotation),
            rotationX = rangeFrom(o, "rx", d.rotationX),
            rotationY = rangeFrom(o, "ry", d.rotationY),
            pivotX = o.optDouble("px", d.pivotX.toDouble()).toFloat(),
            pivotY = o.optDouble("py", d.pivotY.toDouble()).toFloat()
        ).clamped()
    }

    private fun rangeFrom(o: JSONObject, key: String, fallback: FloatRange): FloatRange {
        val array = o.optJSONArray(key) ?: return fallback
        if (array.length() < 2) return fallback
        val from = array.optDouble(0, Double.NaN)
        val to = array.optDouble(1, Double.NaN)
        if (from.isNaN() || to.isNaN()) return fallback
        return FloatRange(from.toFloat(), to.toFloat())
    }
}
