// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view.animation

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants

/**
 * 根据偏好解析当前生效的歌词切换动画。
 *
 * 优先级（极客配置生效时）：自定义草稿 > 已保存的自定义动画 > 内置预设；
 * 极客配置未生效或解析失败时回退到内置预设，未知 id 回退到默认预设。
 */
object LyricAnimationResolver {

    private data class CacheKey(val id: String?, val custom: Boolean, val draft: String?, val list: String?)

    private data class CacheEntry(val key: CacheKey, val spec: LyricAnimSpec)

    @Volatile
    private var cache: CacheEntry? = null

    fun resolve(prefs: SharedPreferences): LyricAnimSpec {
        val id = prefs.getString(RootConstants.KEY_HOOK_ANIM_ID, RootConstants.DEFAULT_HOOK_ANIM_ID)
        if (!GeekModePolicy.isActive(prefs)) return builtinOrDefault(id)

        val custom = prefs.getBoolean(
            RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
            RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED
        )
        val draftRaw = if (custom) prefs.getString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, null) else null
        val listRaw = if (!custom && LyricAnimSpecCodec.isUserId(id)) {
            prefs.getString(RootConstants.KEY_HOOK_ANIM_USER_LIST, null)
        } else {
            null
        }

        val key = CacheKey(id, custom, draftRaw, listRaw)
        val cached = cache
        if (cached != null && cached.key == key) return cached.spec

        val spec = when {
            custom -> LyricAnimSpecCodec.decode(draftRaw) ?: builtinOrDefault(id)
            LyricAnimSpecCodec.isUserId(id) ->
                LyricAnimSpecCodec.decodeList(listRaw).firstOrNull { it.id == id } ?: LyricAnimationPresets.Default

            else -> builtinOrDefault(id)
        }
        cache = CacheEntry(key, spec)
        return spec
    }

    private fun builtinOrDefault(id: String?): LyricAnimSpec =
        LyricAnimationPresets.getById(id) ?: LyricAnimationPresets.Default
}
