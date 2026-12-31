// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.island

import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap

/**
 * 超级岛展开态媒体卡片布局宿主接入层。
 *
 * 实际测量与排布已全面迁移至 [MediaCardContainerLayoutEngine]，
 * 本类仅负责：
 * 1. 确保统一容器布局引擎已安装；
 * 2. 在 controller 重建（reInflateView*）与 PlayerIslandConstraintLayout 构造时，
 *    将 real/dummy 容器显式绑定到统一引擎并触发重排。
 */
object IslandExpandedMediaLayoutHooker {
    private const val TAG = "IslandExpandedMediaLayoutHooker"
    private const val ISLAND_CONTROLLER_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaControllerImpl"
    private const val PLAYER_ISLAND_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.PlayerIslandConstraintLayout"

    private val hookedClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )

    fun hook(xposedModule: XposedModule, classLoader: ClassLoader) {
        if (!hookedClassLoaders.add(classLoader)) return

        MediaCardContainerLayoutEngine.install(xposedModule, classLoader)

        val api = runCatching { NativeApi.create(classLoader) }
            .onFailure { error ->
                HookLogger.w(TAG, "超级岛展开态媒体布局生命周期辅助 Hook 跳过: reason=${error.message}")
            }
            .getOrNull() ?: return

        val handles = mutableListOf<HookHandle>()
        api.reInflateMethods.forEach { method ->
            handles += xposedModule.managedHook(
                executable = method,
                capability = "media.island.layout.reinflate",
                hooker = ReinflateHook(api),
            )
        }
        api.playerConstructors.forEach { constructor ->
            handles += xposedModule.managedHook(
                executable = constructor,
                capability = "media.island.layout.player_constructor",
                hooker = PlayerConstructorHook(),
            )
        }
        HookLogger.d(TAG, "超级岛展开态媒体布局 Hook 已初始化（容器引擎模式）: methods=${handles.size}")
    }

    private class ReinflateHook(private val api: NativeApi) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!MediaCardRuntimeConfig.current.enabled) return result
            runCatching {
                val controller = chain.thisObject ?: return@runCatching
                api.attachHolders(controller)
            }.onFailure { HookLogger.e(TAG, "同步超级岛 real/dummy 容器布局绑定失败", it) }
            return result
        }
    }

    private class PlayerConstructorHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!MediaCardRuntimeConfig.current.enabled) return result
            runCatching {
                val player = chain.thisObject as? ViewGroup ?: return@runCatching
                MediaCardContainerLayoutEngine.attachIslandPlayer(player)
            }.onFailure { HookLogger.e(TAG, "初始化超级岛容器布局绑定失败", it) }
            return result
        }
    }

    private class NativeApi(
        val reInflateMethods: List<Method>,
        val playerConstructors: List<Constructor<*>>,
    ) {
        fun attachHolders(controller: Any) {
            val hideCoverSource = MediaCardRuntimeConfig.current.islandExpanded.hideCoverSource
            listOf("miuiPlayerHolder", "miuiDummyPlayerHolder")
                .mapNotNull { fieldName -> findField(controller.javaClass, fieldName)?.get(controller) }
                .forEach { holder ->
                    val player = findField(holder.javaClass, "player")?.get(holder) as? ViewGroup
                    if (player != null) {
                        MediaCardContainerLayoutEngine.attachIslandPlayer(player)
                    }
                    if (hideCoverSource) {
                        (findField(holder.javaClass, "appIcon")?.get(holder) as? View)
                            ?.visibility = View.GONE
                    }
                }
        }

        companion object {
            fun create(classLoader: ClassLoader): NativeApi {
                val islandControllerClass = runCatching {
                    classLoader.loadClass(ISLAND_CONTROLLER_CLASS)
                }.getOrNull()
                val playerClass = runCatching {
                    classLoader.loadClass(PLAYER_ISLAND_CLASS)
                }.getOrNull()
                return NativeApi(
                    reInflateMethods = islandControllerClass?.declaredMethods
                        ?.filter { it.name.startsWith("reInflateView") }
                        ?.onEach { it.isAccessible = true }
                        .orEmpty(),
                    playerConstructors = playerClass?.declaredConstructors
                        ?.filter { it.parameterCount == 3 }
                        ?.onEach { it.isAccessible = true }
                        .orEmpty(),
                )
            }

            private fun findField(type: Class<*>, name: String): Field? {
                var current: Class<*>? = type
                while (current != null) {
                    runCatching { current.getDeclaredField(name) }.getOrNull()?.let { field ->
                        field.isAccessible = true
                        return field
                    }
                    current = current.superclass
                }
                return null
            }
        }
    }
}
