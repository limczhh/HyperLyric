// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.utils

import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import java.io.File
import java.util.Collections

object FontHelper {

    data class LoadedFont(
        val typeface: Typeface,
        val variationSettings: String?
    )

    private const val TAG = "FontHelper"

    private val loggedFontFailures = Collections.synchronizedSet(mutableSetOf<String>())
    private val loggedFontLoads = Collections.synchronizedSet(mutableSetOf<String>())
    private val narrowTypefaceLock = Any()

    @Volatile
    private var narrowTypefaceCache: NarrowTypefaceCacheEntry? = null

    fun loadFont(prefs: SharedPreferences): LoadedFont {
        val config = readFontConfig(prefs)
        val narrowEnabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_NARROW_LATIN_FONT,
            RootConstants.DEFAULT_HOOK_NARROW_LATIN_FONT
        )
        if (narrowEnabled) {
            loadNarrowTypeface(config)?.let {
                return LoadedFont(
                    typeface = it,
                    variationSettings = "'wght' ${config.weight}"
                )
            }
        }
        return LoadedFont(
            typeface = loadBaseTypeface(config),
            variationSettings = null
        )
    }

    private fun readFontConfig(prefs: SharedPreferences): FontConfig {
        return FontConfig(
            weight = prefs.getInt(
                RootConstants.KEY_HOOK_FONT_WEIGHT,
                RootConstants.DEFAULT_HOOK_FONT_WEIGHT
            ).coerceIn(FontStyle.FONT_WEIGHT_MIN, FontStyle.FONT_WEIGHT_MAX),
            italic = prefs.getBoolean(
                RootConstants.KEY_HOOK_FONT_ITALIC,
                RootConstants.DEFAULT_HOOK_FONT_ITALIC
            ),
            customFontPath = prefs.getString(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH, null)
                ?.takeIf { it.isNotBlank() }
        )
    }

    private fun loadBaseTypeface(config: FontConfig): Typeface {
        var baseTf: Typeface? = null

        config.customFontPath?.let { customFontPath ->
            try {
                if (CustomFontStore.isRemoteToken(customFontPath)) {
                    baseTf = CustomFontStore.loadTypefaceRemote(HookRuntimeContext.module, customFontPath)
                    if (baseTf != null) {
                        if (HookLogger.isDebugEnabled && loggedFontLoads.add(customFontPath)) {
                            HookLogger.d(TAG, "自定义导入字体加载成功：$customFontPath")
                        }
                    } else if (loggedFontFailures.add(customFontPath)) {
                        HookLogger.w(TAG, "自定义导入字体加载失败：$customFontPath")
                    }
                } else {
                    val file = File(customFontPath)
                    if (file.exists() && file.canRead()) {
                        baseTf = Typeface.createFromFile(file)
                        if (HookLogger.isDebugEnabled && loggedFontLoads.add(customFontPath)) {
                            HookLogger.d(TAG, "自定义字体加载成功：$customFontPath")
                        }
                    } else {
                        if (loggedFontFailures.add(customFontPath)) {
                            HookLogger.w(
                                TAG,
                                "自定义字体文件不存在或无法读取：$customFontPath (存在: ${file.exists()}, 可读: ${file.canRead()})"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (loggedFontFailures.add(customFontPath)) {
                    HookLogger.w(
                        TAG,
                        "无法从文件创建字体：$customFontPath，原因: ${e.message}"
                    )
                }
            }
        }

        val finalBaseTf = baseTf ?: Typeface.DEFAULT
        return Typeface.create(finalBaseTf, config.weight, config.italic)
    }

    private fun loadNarrowTypeface(config: FontConfig): Typeface? {
        val key = NarrowTypefaceCacheKey(
            narrowFont = FontFileState.read(NARROW_FONT_PATH),
            customFont = config.customFontPath?.let(FontFileState::read),
            defaultTypeface = Typeface.DEFAULT,
            weight = config.weight,
            italic = config.italic
        )
        narrowTypefaceCache?.takeIf { it.key == key }?.let { return it.typeface }

        return synchronized(narrowTypefaceLock) {
            narrowTypefaceCache?.takeIf { it.key == key }?.let {
                return@synchronized it.typeface
            }
            val result = buildNarrowTypeface(key)
            if (result.cacheable) {
                narrowTypefaceCache = NarrowTypefaceCacheEntry(key, result.typeface)
            }
            result.typeface
        }
    }

    private data class NarrowBuildResult(
        val typeface: Typeface?,
        val cacheable: Boolean,
    )

    private fun buildNarrowTypeface(key: NarrowTypefaceCacheKey): NarrowBuildResult {
        val narrowFontState = key.narrowFont
        if (!narrowFontState.exists || !narrowFontState.readable) {
            if (loggedFontFailures.add(NARROW_FONT_PATH)) {
                HookLogger.w(
                    TAG,
                    "小米窄字体文件不存在或无法读取：$NARROW_FONT_PATH " +
                            "(存在: ${narrowFontState.exists}, 可读: ${narrowFontState.readable})"
                )
            }
            return NarrowBuildResult(null, cacheable = true)
        }

        return try {
            val variationWeight = key.weight.coerceIn(
                NARROW_FONT_WEIGHT_MIN,
                NARROW_FONT_WEIGHT_MAX
            )
            val narrowFont = Font.Builder(File(NARROW_FONT_PATH))
                .setFontVariationSettings(
                    "'wght' $variationWeight, 'wdth' $NARROW_FONT_WIDTH"
                )
                .setWeight(variationWeight)
                .build()
            val builder = Typeface.CustomFallbackBuilder(
                FontFamily.Builder(narrowFont).build()
            )

            var remoteCustomFontFailed = false
            key.customFont?.let { customFontState ->
                val family = buildCustomFallbackFamily(customFontState)
                if (family != null) {
                    builder.addCustomFallback(family)
                } else if (CustomFontStore.isRemoteToken(customFontState.path)) {
                    remoteCustomFontFailed = true
                }
            }

            // 保持 system fallback 未命名，使 Android 使用当前 Typeface.DEFAULT。
            // 这会保留小米主题商店或字体模块替换后的系统字体及其字重映射。
            val fallbackTypeface = builder.build()

            val built = Typeface.create(fallbackTypeface, key.weight, key.italic)
                .also {
                    if (HookLogger.isDebugEnabled && loggedFontLoads.add(NARROW_FONT_PATH)) {
                        HookLogger.d(TAG, "小米窄字体回退链创建成功：$NARROW_FONT_PATH")
                    }
                }
            NarrowBuildResult(built, cacheable = !remoteCustomFontFailed)
        } catch (e: Exception) {
            if (loggedFontFailures.add(NARROW_FONT_PATH)) {
                HookLogger.w(TAG, "无法创建小米窄字体：$NARROW_FONT_PATH，原因: ${e.message}")
            }
            NarrowBuildResult(null, cacheable = false)
        }
    }

    private fun buildCustomFallbackFamily(state: FontFileState): FontFamily? {
        if (CustomFontStore.isRemoteToken(state.path)) {
            return CustomFontStore.loadFontFamilyRemote(HookRuntimeContext.module, state.path)?.also {
                if (HookLogger.isDebugEnabled && loggedFontLoads.add(state.path)) {
                    HookLogger.d(TAG, "自定义导入字体已加入窄字体回退链：${state.path}")
                }
            } ?: run {
                if (loggedFontFailures.add(state.path)) {
                    HookLogger.w(TAG, "无法从远程文件创建字体回退链：${state.path}")
                }
                null
            }
        }
        if (!state.exists || !state.readable) {
            if (loggedFontFailures.add(state.path)) {
                HookLogger.w(
                    TAG,
                    "自定义字体文件不存在或无法读取：${state.path} " +
                            "(存在: ${state.exists}, 可读: ${state.readable})"
                )
            }
            return null
        }

        return try {
            FontFamily.Builder(Font.Builder(File(state.path)).build())
                .build()
                .also {
                    if (HookLogger.isDebugEnabled && loggedFontLoads.add(state.path)) {
                        HookLogger.d(TAG, "自定义字体已加入窄字体回退链：${state.path}")
                    }
                }
        } catch (e: Exception) {
            if (loggedFontFailures.add(state.path)) {
                HookLogger.w(TAG, "无法从文件创建字体：${state.path}，原因: ${e.message}")
            }
            null
        }
    }

    private data class FontConfig(
        val weight: Int,
        val italic: Boolean,
        val customFontPath: String?
    )

    private data class FontFileState(
        val path: String,
        val exists: Boolean,
        val readable: Boolean,
        val length: Long,
        val lastModified: Long
    ) {
        companion object {
            fun read(path: String): FontFileState {
                if (CustomFontStore.isRemoteToken(path)) {
                    return FontFileState(
                        path = path,
                        exists = true,
                        readable = true,
                        length = 0L,
                        lastModified = 0L
                    )
                }
                val file = File(path)
                return FontFileState(
                    path = path,
                    exists = file.exists(),
                    readable = file.canRead(),
                    length = file.length(),
                    lastModified = file.lastModified()
                )
            }
        }
    }

    private data class NarrowTypefaceCacheKey(
        val narrowFont: FontFileState,
        val customFont: FontFileState?,
        val defaultTypeface: Typeface,
        val weight: Int,
        val italic: Boolean
    )

    private data class NarrowTypefaceCacheEntry(
        val key: NarrowTypefaceCacheKey,
        val typeface: Typeface?
    )

    private const val NARROW_FONT_PATH = "/product/fonts/MiSansCondensed2T.ttf"
    private const val NARROW_FONT_WIDTH = 30
    private const val NARROW_FONT_WEIGHT_MIN = 100
    private const val NARROW_FONT_WEIGHT_MAX = 900
}
