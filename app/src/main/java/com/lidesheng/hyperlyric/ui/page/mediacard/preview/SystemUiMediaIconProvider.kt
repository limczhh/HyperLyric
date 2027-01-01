// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.preview

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.root.RootApplication
import java.util.concurrent.ConcurrentHashMap

/**
 * 媒体卡片统一静态图标提供器（供通知中心、超级岛、息屏 AOD 与布局编辑器共用）：
 * - 模块已激活时，优先通过 `PackageManager.getResourcesForApplication("com.android.systemui")`
 *   读取当前系统（含修改版 SystemUI / 主题）的真实媒体控制静态资源；
 * - 模块未激活或目标 ROM 缺失同名资源时，无缝回退到应用内置兜底资源；
 * - 仅处理 SystemUI 自身持有的静态槽位（上一首 / 播放暂停 / 下一首 / 设备切换）；
 *   `action0` / `action4` 属于各音乐 App 运行时下发的动态自定义动作，不在 SystemUI 静态资源中。
 */
internal enum class SystemUiMediaIcon(
    @param:DrawableRes val fallbackRes: Int,
    val systemUiNames: List<String>,
) {
    PREV(
        fallbackRes = R.drawable.ic_media_prev,
        systemUiNames = listOf("ic_media_prev"),
    ),
    NEXT(
        fallbackRes = R.drawable.ic_media_next,
        systemUiNames = listOf("ic_media_next"),
    ),
    /** 暂停→播放 AVD（静止首帧为暂停双杠，动画播放后变为播放三角）。 */
    PLAY_ANIM(
        fallbackRes = R.drawable.ic_media_play,
        systemUiNames = listOf("ic_media_play_animation"),
    ),
    /** 播放→暂停 AVD（静止首帧为播放三角，动画播放后变为暂停双杠）。 */
    PAUSE_ANIM(
        fallbackRes = R.drawable.ic_media_pause,
        systemUiNames = listOf("ic_media_pause_animation"),
    ),
    /** 静止播放三角图标（暂停态按钮 / 图层缩略图使用）。 */
    PLAY_STATIC(
        fallbackRes = R.drawable.ic_media_pause,
        systemUiNames = listOf("ic_media_play_button", "ic_media_pause_animation"),
    ),
    /** 静止暂停双杠图标（播放态按钮使用）。 */
    PAUSE_STATIC(
        fallbackRes = R.drawable.ic_media_play,
        systemUiNames = listOf("ic_media_pause_button", "ic_media_play_animation"),
    ),
    SEAMLESS(
        fallbackRes = R.drawable.ic_media_seamless,
        systemUiNames = listOf("ic_media_seamless"),
    ),
}

internal object SystemUiMediaIconProvider {
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    private val resIdCache = ConcurrentHashMap<String, Int>()

    @Composable
    fun rememberUseSystemUiIcons(): Boolean {
        val xposedConnected by RootApplication.xposedConnected.collectAsState()
        return xposedConnected
    }

    /**
     * 每次返回独立 `mutate()` 后的 Drawable 实例，避免多个预览卡片共用同一 `AnimatedVectorDrawable` 状态冲突。
     */
    fun loadDrawable(
        context: Context,
        icon: SystemUiMediaIcon,
        useSystemUi: Boolean,
    ): Drawable? {
        if (useSystemUi) {
            loadFromSystemUi(context, icon)?.let { return it }
        }
        return runCatching {
            ContextCompat.getDrawable(context, icon.fallbackRes)?.mutate()
        }.getOrNull()
    }

    /**
     * 加载播放/暂停切换态图标：
     * - 优先加载对应方向的 AVD 动画（仅当拿到的确为 `AnimatedVectorDrawable` 时返回 `shouldAnimate = true`）；
     * - 若目标 ROM 仅提供静态图标或主题替换为了非动画 Drawable，则回退为目标态静止图标，避免图标方向反转。
     */
    fun loadPlayPauseTransitionDrawable(
        context: Context,
        targetIsPlaying: Boolean,
        useSystemUi: Boolean,
    ): Pair<Drawable?, Boolean> {
        val animIcon = if (targetIsPlaying) SystemUiMediaIcon.PAUSE_ANIM else SystemUiMediaIcon.PLAY_ANIM
        if (useSystemUi) {
            val sysAnim = loadFromSystemUi(context, animIcon)
            if (sysAnim is AnimatedVectorDrawable) {
                return sysAnim to true
            }
            val staticIcon = if (targetIsPlaying) SystemUiMediaIcon.PAUSE_STATIC else SystemUiMediaIcon.PLAY_STATIC
            loadFromSystemUi(context, staticIcon)?.let { return it to false }
        }
        val fallback = runCatching {
            ContextCompat.getDrawable(context, animIcon.fallbackRes)?.mutate()
        }.getOrNull()
        return fallback to (fallback is AnimatedVectorDrawable)
    }

    @SuppressLint("DiscouragedApi")
    private fun loadFromSystemUi(context: Context, icon: SystemUiMediaIcon): Drawable? {
        val sysRes = resolveSystemUiResources(context) ?: return null
        for (name in icon.systemUiNames) {
            val id = resIdCache.getOrPut(name) {
                sysRes.getIdentifier(name, "drawable", SYSTEM_UI_PACKAGE)
            }
            if (id != 0) {
                val drawable = runCatching {
                    ResourcesCompat.getDrawable(sysRes, id, null)?.mutate()
                }.getOrNull()
                if (drawable != null) return drawable
                resIdCache.remove(name)
            }
        }
        return null
    }

    private fun resolveSystemUiResources(context: Context): Resources? {
        return runCatching {
            context.packageManager.getResourcesForApplication(SYSTEM_UI_PACKAGE)
        }.getOrNull()
    }
}
