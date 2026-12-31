// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.island

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import com.lidesheng.hyperlyric.root.mediacard.engine.NativeMediaConstraintPatcher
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
 * - 非默认布局（内置预设或极客自定义 `LayoutSpec`）：交由 [MediaCardContainerLayoutEngine] 接管；
 * - 默认布局（`SYSTEM`）且仅启用了普通开关（隐藏封面来源、隐藏封面、按钮左对齐、按钮顺序）：
 *   绝不接管 `ConstraintLayout` 绝对坐标排版，而是通过 [NativeMediaConstraintPatcher] 对原生
 *   `ConstraintSet` 做增量局部补丁，完整保留原厂或修改版 SystemUI 的其余布局与自定义子 View；
 * - 全默认配置下不安装任何布局 Hook，零侵入。
 */
object IslandExpandedMediaLayoutHooker {
    private const val TAG = "IslandExpandedMediaLayoutHooker"
    private const val ISLAND_CONTROLLER_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaControllerImpl"
    private const val PLAYER_ISLAND_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.PlayerIslandConstraintLayout"
    private const val CONSTRAINT_SET_CLASS = "androidx.constraintlayout.widget.ConstraintSet"
    private const val TARGET_XML = "miui_media_session_island_normal"

    private val hookedClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )

    internal fun needsNativeDefaultPatch(config: MediaCardRuntimeConfig.IslandExpanded): Boolean {
        if (
            config.hasCustomLayoutSpec ||
            config.layoutStyle != RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM
        ) {
            return false
        }
        return config.coverStyle == RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN ||
            config.hideDeviceSwitch ||
            config.hideCustomActions ||
            config.actionAlignLeft ||
            config.actionOrder != RootConstants.ISLAND_EXPANDED_MEDIA_ACTION_ORDER_DEFAULT
    }

    internal fun shouldInstallIslandHooks(): Boolean {
        if (!MediaCardRuntimeConfig.current.enabled) return false
        val config = MediaCardRuntimeConfig.current.islandExpanded
        return MediaCardContainerLayoutEngine.shouldManageIsland(null) ||
            needsNativeDefaultPatch(config) ||
            config.hideCoverSource
    }

    fun hook(xposedModule: XposedModule, classLoader: ClassLoader) {
        MediaCardContainerLayoutEngine.install(xposedModule, classLoader)

        if (!shouldInstallIslandHooks()) {
            HookLogger.d(TAG, "超级岛展开态媒体布局均为默认配置，跳过布局 Hook")
            return
        }
        if (!hookedClassLoaders.add(classLoader)) return

        val api = runCatching { NativeApi.create(classLoader) }
            .onFailure { error ->
                HookLogger.w(TAG, "超级岛展开态媒体布局生命周期辅助 Hook 跳过: reason=${error.message}")
            }
            .getOrNull() ?: return

        val handles = mutableListOf<HookHandle>()
        if (needsNativeDefaultPatch(MediaCardRuntimeConfig.current.islandExpanded)) {
            api.constraintSetLoadMethods.forEach { method ->
                handles += xposedModule.managedHook(
                    executable = method,
                    capability = "media.island.layout.constraint_set",
                    hooker = ConstraintSetLoadHook(),
                )
            }
        }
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
                hooker = PlayerConstructorHook(api),
            )
        }
        HookLogger.d(TAG, "超级岛展开态媒体布局 Hook 已初始化: methods=${handles.size}")
    }

    private fun patchNativeConstraintSetIfNeeded(constraintSet: Any, context: Context) {
        val config = MediaCardRuntimeConfig.current.islandExpanded
        if (!needsNativeDefaultPatch(config)) return
        NativeMediaConstraintPatcher.patchConstraintSet(
            normalLayout = constraintSet,
            normalAlbumLayout = null,
            context = context,
            coverHidden = config.coverStyle == RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN,
            hideCoverSource = false,
            hideDeviceSwitch = config.hideDeviceSwitch,
            hideCustomActions = config.hideCustomActions,
            actionAlignLeft = config.actionAlignLeft,
            actionOrder = config.actionOrder,
        )
    }

    private class ConstraintSetLoadHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val resourceId = chain.args.firstOrNull { it is Int } as? Int
                ?: return chain.proceed()
            val context = chain.args.firstOrNull { it is Context } as? Context
                ?: return chain.proceed()
            if (!context.isTargetIslandLayout(resourceId)) return chain.proceed()

            val result = chain.proceed()
            if (!MediaCardRuntimeConfig.current.enabled) return result
            val constraintSet = chain.thisObject ?: return result
            runCatching {
                patchNativeConstraintSetIfNeeded(constraintSet, context)
            }.onFailure { HookLogger.e(TAG, "应用超级岛默认布局原生补丁失败", it) }
            return result
        }
    }

    private class ReinflateHook(private val api: NativeApi) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!MediaCardRuntimeConfig.current.enabled) return result
            runCatching {
                val controller = chain.thisObject ?: return@runCatching
                val config = MediaCardRuntimeConfig.current.islandExpanded
                if (needsNativeDefaultPatch(config)) {
                    val context = api.readContext(controller)
                    val layout = api.readNormalLayout(controller)
                    if (context != null && layout != null) {
                        patchNativeConstraintSetIfNeeded(layout, context)
                        api.applyConstraintSetToPlayers(controller, layout)
                    }
                }
                api.attachHolders(controller)
            }.onFailure { HookLogger.e(TAG, "同步超级岛 real/dummy 容器布局失败", it) }
            return result
        }
    }

    private class PlayerConstructorHook(private val api: NativeApi) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!MediaCardRuntimeConfig.current.enabled) return result
            runCatching {
                val player = chain.thisObject as? ViewGroup ?: return@runCatching
                val config = MediaCardRuntimeConfig.current.islandExpanded
                if (needsNativeDefaultPatch(config)) {
                    val context = chain.args.firstOrNull() as? Context ?: player.context
                    api.readNormalLayout(player)?.let { layout ->
                        patchNativeConstraintSetIfNeeded(layout, context)
                    }
                }
                MediaCardContainerLayoutEngine.attachIslandPlayer(player)
            }.onFailure { HookLogger.e(TAG, "初始化超级岛容器布局失败", it) }
            return result
        }
    }

    private class NativeApi(
        val constraintSetLoadMethods: List<Method>,
        val reInflateMethods: List<Method>,
        val playerConstructors: List<Constructor<*>>,
    ) {
        fun readContext(controller: Any): Context? =
            findField(controller.javaClass, "context")?.get(controller) as? Context

        fun readNormalLayout(owner: Any): Any? =
            findField(owner.javaClass, "normalLayoutIsland")?.get(owner)

        fun applyConstraintSetToPlayers(controller: Any, constraintSet: Any) {
            listOf("miuiPlayerHolder", "miuiDummyPlayerHolder")
                .mapNotNull { fieldName -> findField(controller.javaClass, fieldName)?.get(controller) }
                .mapNotNull { holder -> findField(holder.javaClass, "player")?.get(holder) }
                .forEach { player -> NativeMediaConstraintPatcher.applyToPlayer(constraintSet, player) }
        }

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
                val constraintSetClass = runCatching {
                    classLoader.loadClass(CONSTRAINT_SET_CLASS)
                }.getOrNull()
                val loadMethods = constraintSetClass?.declaredMethods
                    ?.filter { method ->
                        method.name == "load" &&
                            method.parameterCount == 2 &&
                            method.parameterTypes[0] == Context::class.java &&
                            method.parameterTypes[1] == Int::class.javaPrimitiveType
                    }
                    ?.onEach { it.isAccessible = true }
                    .orEmpty()
                return NativeApi(
                    constraintSetLoadMethods = loadMethods,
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

    private fun Context.isTargetIslandLayout(resourceId: Int): Boolean {
        return runCatching {
            packageName == "com.android.systemui" &&
                resources.getResourceTypeName(resourceId) == "xml" &&
                resources.getResourceEntryName(resourceId) == TARGET_XML
        }.getOrDefault(false)
    }
}
