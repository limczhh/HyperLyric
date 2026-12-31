// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.hooks

import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.island.effects.glow.HookIslandGlow
import com.lidesheng.hyperlyric.root.island.effects.glow.IslandProgressGlowHooker
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import com.lidesheng.hyperlyric.root.utils.DynamicFinder
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedModule

/**
 * SystemUI hook registry.
 */
object SystemUIHookRegistry {
    private const val TAG = "SystemUIHookRegistry"

    lateinit var module: XposedModule

    private val hookedClassLoaders = java.util.Collections.synchronizedSet(
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<ClassLoader, Boolean>())
    )

    private val hookedMediaCardClassLoaders = java.util.Collections.synchronizedSet(
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<ClassLoader, Boolean>())
    )

    @Volatile
    var isHookedSuccess = false
        private set

    fun prepareForHotReload() {
        hookedClassLoaders.clear()
        hookedMediaCardClassLoaders.clear()
        MediaCardContainerLayoutEngine.prepareForHotReload()
        MediaIslandMiniWindowCompatHooker.prepareForHotReload()
        isHookedSuccess = false
    }

    private fun isIslandPluginClassLoader(cl: ClassLoader): Boolean {
        if (cl.javaClass.name.contains("BootClassLoader")) return false
        val islandPkg = "miui.systemui.dynamicisland"
        val found = runCatching {
            cl.loadClass("$islandPkg.template.IslandTemplateBuilder")
        }.getOrNull() ?: DynamicFinder.findClassByConstantString(
            cl,
            "$islandPkg.template",
            "IslandTemplateBuilder"
        )
        return found != null
    }

    /** 仅安装超级岛展开态媒体卡片切换相关插件 Hook（独立于歌词总开关）。 */
    fun hookMediaCardOnly(xposedModule: XposedModule, cl: ClassLoader) {
        if (!isIslandPluginClassLoader(cl)) return
        if (!hookedMediaCardClassLoaders.add(cl)) return
        module = xposedModule
        try {
            MediaCardContainerLayoutEngine.installIslandPluginHeightHook(module, cl)
            IslandMediaCardSwitcherHooker.hook(module, cl)
            IslandMediaSwipeHooker.hookCardSwitcher(module, cl)
        } catch (e: ClassNotFoundException) {
            HookLogger.w(TAG, "跳过不支持的超级岛媒体卡片插件: reason=${e.message}")
        } catch (e: Exception) {
            HookLogger.e(TAG, "注入超级岛媒体卡片插件失败", e)
        }
    }

    fun hook(xposedModule: XposedModule, cl: ClassLoader, installMediaCardHooks: Boolean = true) {
        if (!isIslandPluginClassLoader(cl)) return

        if (installMediaCardHooks) {
            hookMediaCardOnly(xposedModule, cl)
        }

        if (!hookedClassLoaders.add(cl)) return
        module = xposedModule

        try {
            IslandTextHooker.hook(module, cl)
            MediaIslandMiniWindowCompatHooker.hookPlugin(module, cl)
            IslandMediaSwipeHooker.hook(module, cl)
            HookIslandGlow.init(module, cl)
            IslandProgressGlowHooker.hook(module, cl)
            IslandMusicWaveColorHooker.hook(module, cl)
            IslandAlbumCoverStyleHooker.hook(module, cl)

            isHookedSuccess = true
            HookLogger.d(
                TAG,
                "超级岛 Hook 已初始化"
            )
        } catch (e: ClassNotFoundException) {
            HookLogger.w(TAG, "跳过不支持的超级岛插件: reason=${e.message}")
        } catch (e: Exception) {
            HookLogger.e(TAG, "注入超级岛插件失败", e)
        }
    }
}
