// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.root.SystemUiEnhancementGate
import com.lidesheng.hyperlyric.root.whitelist.UnlockFocusWhitelist
import com.lidesheng.hyperlyric.root.whitelist.UnlockIslandWhitelist
import com.lidesheng.hyperlyric.root.statusbar.StatusBarTextColorHooker
import com.lidesheng.hyperlyric.root.island.hooks.MediaIslandMiniWindowCompatHooker
import com.lidesheng.hyperlyric.root.island.hooks.SystemUIHookRegistry
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardConfigurationRefreshHooker
import com.lidesheng.hyperlyric.root.mediacard.MediaCardElementBehaviorHooker
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import com.lidesheng.hyperlyric.root.mediacard.progress.MediaProgressStyleHooker
import com.lidesheng.hyperlyric.root.mediacard.controlcenter.ControlCenterMediaLayoutHooker
import com.lidesheng.hyperlyric.root.mediacard.island.IslandExpandedMediaAmbientFlowHooker
import com.lidesheng.hyperlyric.root.mediacard.island.IslandExpandedMediaLayoutHooker
import com.lidesheng.hyperlyric.root.mediacard.island.switcher.IslandMediaSessionCoordinator
import com.lidesheng.hyperlyric.root.mediacard.notification.NotificationMediaAmbientFlowHooker
import com.lidesheng.hyperlyric.root.mediacard.notification.NotificationMediaCoverStyleHooker
import com.lidesheng.hyperlyric.root.mediacard.notification.aod.NotificationMediaFullAodRefreshHooker
import com.lidesheng.hyperlyric.root.mediacard.notification.switcher.NotificationMediaSingleCardSwitcherHooker
import com.lidesheng.hyperlyric.root.island.renderer.BaseIslandRenderer
import com.lidesheng.hyperlyric.root.island.renderer.SystemUiLyricRenderer
import com.lidesheng.hyperlyric.root.statusbar.StatusBarLyricHooker
import com.lidesheng.hyperlyric.root.statusbar.StatusBarLyricRenderer
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule

/**
 * 统一管理 SystemUI 与插件类加载器的 Hook 安装管线：
 * 1. 媒体卡片管线（独立于歌词总开关）
 * 2. 焦点通知白名单移除管线（独立于歌词总开关）
 * 3. 动态 ClassLoader 监听管线（始终为媒体卡片放行，按歌词总开关门控插件歌词 Hook）
 * 4. 歌词 / 超级岛管线（严格受歌词总开关门控）
 */
internal object SystemUiHookInstaller {
    private const val TAG = "SystemUiHookInstaller"

    fun installMediaCardHooks(
        module: XposedModule,
        classLoader: ClassLoader,
        prefs: SharedPreferences
    ) {
        ControlCenterMediaLayoutHooker.hook(module, classLoader, prefs)
        MediaCardRuntimeConfig.load(prefs)
        MediaCardContainerLayoutEngine.install(module, classLoader)
        IslandMediaSessionCoordinator.hook(module, classLoader)
        MediaCardConfigurationRefreshHooker.hook(module, classLoader)
        MediaProgressStyleHooker.hook(module, classLoader)
        MediaCardElementBehaviorHooker.hook(module, classLoader)
        IslandExpandedMediaAmbientFlowHooker.hook(module, classLoader)
        IslandExpandedMediaLayoutHooker.hook(module, classLoader)
        NotificationMediaAmbientFlowHooker.hook(module, classLoader)
        NotificationMediaCoverStyleHooker.hook(module, classLoader)
        NotificationMediaFullAodRefreshHooker.hook(module, classLoader)
        if (MediaCardRuntimeConfig.current.notification.cardSwitcherEnabled) {
            NotificationMediaSingleCardSwitcherHooker.hook(module, classLoader)
        } else {
            HookLogger.d(TAG, "通知中心多媒体卡片切换功能未启用，跳过媒体卡片切换 Hook")
        }
    }

    fun installFocusWhitelistHooks(
        module: XposedModule,
        classLoader: ClassLoader,
        hotReload: Boolean,
    ) {
        try {
            UnlockFocusWhitelist.hook(module, classLoader)
        } catch (e: Exception) {
            if (e is ClassNotFoundException || e is NoSuchMethodException) {
                HookLogger.w(
                    TAG,
                    if (hotReload) "热重载跳过不支持的解锁焦点通知白名单"
                    else "此系统版本不支持解锁焦点通知白名单"
                )
            } else {
                HookLogger.e(
                    TAG,
                    if (hotReload) "热重载安装解锁焦点白名单失败"
                    else "焦点通知白名单注入失败",
                    e
                )
            }
        }
    }

    fun installClassLoaderHook(
        module: XposedModule,
        prefs: SharedPreferences,
        hotReload: Boolean,
        onPluginClassLoader: (ClassLoader) -> Unit
    ) {
        runCatching {
            val clClass = Class.forName("dalvik.system.BaseDexClassLoader")
            clClass.declaredConstructors.forEach { constructor ->
                module.managedHook(
                    executable = constructor,
                    capability = "lifecycle.base_dex_constructor",
                    hooker = BaseDexClassLoaderHooker(module, prefs, onPluginClassLoader),
                )
            }
        }.onFailure { error ->
            if (error is ClassNotFoundException || error is NoSuchMethodException) {
                HookLogger.w(
                    TAG,
                    if (hotReload) "跳过热重载插件加载 Hook: target=BaseDexClassLoader"
                    else "跳过插件加载 Hook: target=BaseDexClassLoader"
                )
            } else {
                HookLogger.e(
                    TAG,
                    if (hotReload) "安装热重载插件加载 Hook 失败: target=BaseDexClassLoader"
                    else "安装插件加载 Hook 失败: target=BaseDexClassLoader",
                    error
                )
            }
        }
    }

    fun installLyricHooks(
        module: XposedModule,
        classLoader: ClassLoader,
        prefs: SharedPreferences,
        hotReload: Boolean,
        onApplicationCreate: (Application) -> Unit
    ) {
        installSuperIslandStatusBarHooks(module, classLoader, prefs)
        installSuperIslandLifecycleHooks(module, classLoader, hotReload, onApplicationCreate)
    }

    fun installPluginMediaCardHooks(module: XposedModule, classLoader: ClassLoader) {
        SystemUIHookRegistry.hookMediaCardOnly(module, classLoader)
    }

    fun installPluginLyricHooks(module: XposedModule, classLoader: ClassLoader) {
        SystemUIHookRegistry.hook(module, classLoader, installMediaCardHooks = false)
    }

    fun restoreSuperIslandWhitelistListeners(
        module: XposedModule,
        classLoader: ClassLoader?,
        restoreIsland: Boolean = true,
        restoreFocus: Boolean = true,
    ) {
        val loader = classLoader ?: return
        if (restoreIsland) {
            runCatching { UnlockIslandWhitelist.hook(module, loader) }
                .onFailure { HookLogger.w(TAG, "恢复超级岛下拉白名单监听失败", it) }
        }
        if (restoreFocus) {
            runCatching { UnlockFocusWhitelist.hook(module, loader) }
                .onFailure { HookLogger.w(TAG, "恢复焦点白名单监听失败", it) }
        }
    }

    private fun installSuperIslandStatusBarHooks(
        module: XposedModule,
        classLoader: ClassLoader,
        prefs: SharedPreferences
    ) {
        StatusBarTextColorHooker.setFollowStatusBarEnabled(
            StatusBarLyricPreferences.shouldFollowStatusBarTextColor(prefs)
        )
        StatusBarTextColorHooker.setTextColorChangedListener {
            SystemUiLyricRenderer.updateTextColors()
        }
        StatusBarTextColorHooker.setBackgroundToneChangedListener {
            StatusBarLyricRenderer.updateCoverPaletteForBackgroundChange()
            if (GeekModePolicy.isActive(prefs) &&
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_ISLAND_ADAPTIVE_BG_TONE,
                    RootConstants.DEFAULT_HOOK_ISLAND_ADAPTIVE_BG_TONE
                )
            ) {
                BaseIslandRenderer.updateTextColors()
            }
        }
        StatusBarTextColorHooker.hook(module, classLoader)
        StatusBarLyricHooker.hook(module, classLoader)
    }

    private fun installSuperIslandLifecycleHooks(
        module: XposedModule,
        classLoader: ClassLoader,
        hotReload: Boolean,
        onApplicationCreate: (Application) -> Unit
    ) {
        MediaIslandMiniWindowCompatHooker.hookSystemUi(module, classLoader)
        try {
            UnlockIslandWhitelist.hook(module, classLoader)
        } catch (e: Exception) {
            if (e is ClassNotFoundException || e is NoSuchMethodException) {
                HookLogger.w(
                    TAG,
                    if (hotReload) "热重载跳过不支持的超级岛下拉小窗白名单"
                    else "此系统版本不支持超级岛下拉小窗白名单"
                )
            } else {
                HookLogger.e(
                    TAG,
                    if (hotReload) "热重载安装超级岛下拉小窗白名单失败"
                    else "超级岛下拉小窗白名单注入失败",
                    e
                )
            }
        }

        runCatching {
            val appClass = classLoader.loadClass("android.app.Application")
            val onCreateMethod = appClass.getDeclaredMethod("onCreate")
            // SystemUI 在 ART speed AOT 编译下可能将 super.onCreate() 内联进 SystemUIApplication.onCreate()，
            // 仅对父类方法 deoptimize 会漏掉子类中的内联副本，因此需要一并对调用方执行 deoptimize。
            deoptimizeApplicationOnCreateCallers(module, classLoader)
            module.managedHook(
                executable = onCreateMethod,
                capability = "lifecycle.application.on_create",
                hooker = ApplicationCreateHooker(onApplicationCreate),
            )
        }.onFailure { error ->
            if (error is ClassNotFoundException || error is NoSuchMethodException) {
                HookLogger.w(
                    TAG,
                    if (hotReload) "热重载跳过生命周期 Hook: target=Application.onCreate"
                    else "跳过生命周期 Hook: target=Application.onCreate"
                )
            } else {
                HookLogger.e(
                    TAG,
                    if (hotReload) "热重载安装生命周期 Hook 失败: target=Application.onCreate"
                    else "安装生命周期 Hook 失败: target=Application.onCreate",
                    error
                )
            }
        }
    }

    private fun deoptimizeApplicationOnCreateCallers(module: XposedModule, classLoader: ClassLoader) {
        runCatching {
            val clazz = classLoader.loadClass("com.android.systemui.SystemUIApplication")
            val method = clazz.getDeclaredMethod("onCreate")
            val deoptimized = module.deoptimize(method)
            HookLogger.d(
                TAG,
                "生命周期调用方去优化: target=com.android.systemui.SystemUIApplication.onCreate, result=$deoptimized"
            )
        }.onFailure { error ->
            if (error is ClassNotFoundException || error is NoSuchMethodException) {
                HookLogger.d(
                    TAG,
                    "跳过不存在的生命周期调用方: target=com.android.systemui.SystemUIApplication.onCreate"
                )
            } else {
                HookLogger.w(
                    TAG,
                    "生命周期调用方去优化失败: target=com.android.systemui.SystemUIApplication.onCreate",
                    error
                )
            }
        }
    }

    private class BaseDexClassLoaderHooker(
        private val module: XposedModule,
        private val prefs: SharedPreferences,
        private val onPluginClassLoader: (ClassLoader) -> Unit
    ) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            val cl = chain.thisObject as? ClassLoader ?: return result
            try {
                ControlCenterMediaLayoutHooker.hook(module, cl, prefs)
                SystemUIHookRegistry.hookMediaCardOnly(module, cl)
                onPluginClassLoader(cl)
                if (SystemUiEnhancementGate.isLyricEnabled(prefs)) {
                    SystemUIHookRegistry.hook(module, cl, installMediaCardHooks = false)
                }
            } catch (e: Exception) {
                if (e !is ClassNotFoundException && e !is NoSuchMethodException) {
                    HookLogger.e(TAG, "注入超级岛插件失败", e)
                }
            }
            return result
        }
    }

    private class ApplicationCreateHooker(
        private val onApplicationCreate: (Application) -> Unit
    ) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            val app = chain.thisObject as? Application
            if (app != null) {
                onApplicationCreate(app)
            }
            return result
        }
    }
}
