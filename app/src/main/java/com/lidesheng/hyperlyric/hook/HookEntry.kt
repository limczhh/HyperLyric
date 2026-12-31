// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.SharedPreferences
import com.lidesheng.hyperlyric.BuildConfig
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.SystemUiEnhancementGate
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.HotReloadedParam
import io.github.libxposed.api.XposedModuleInterface.HotReloadingParam
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import java.util.Collections
import java.util.WeakHashMap

private const val TAG = "HookEntry"

class HookEntry : XposedModule() {

    companion object {
        @JvmStatic
        var instance: HookEntry? = null
            private set
    }

    private var _prefs: SharedPreferences? = null
    private var systemUiClassLoader: ClassLoader? = null
    private var systemUiLoaded = false

    @Volatile
    private var lyricHooksInstalled = false
    private val knownPluginClassLoaders: MutableSet<ClassLoader> = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap())
    )

    val prefs: SharedPreferences
        get() {
            if (_prefs == null) {
                _prefs = getRemotePreferences(UIConstants.PREF_NAME)
            }
            return _prefs!!
        }

    private val runtimeController: SystemUiRuntimeController by lazy {
        SystemUiRuntimeController(
            module = this,
            prefsProvider = { prefs },
            ensureLyricHooksInstalled = ::ensureLyricHooksInstalledIfNeeded
        )
    }

    private val hotReloadOrchestrator: HookHotReloadOrchestrator by lazy {
        HookHotReloadOrchestrator(
            module = this,
            prefsProvider = { prefs },
            runtimeController = runtimeController,
            getSystemUiClassLoader = { systemUiClassLoader },
            setSystemUiLoaded = { loader ->
                systemUiClassLoader = loader
                systemUiLoaded = true
            },
            isSystemUiLoaded = { systemUiLoaded },
            getKnownPluginClassLoaders = {
                synchronized(knownPluginClassLoaders) { knownPluginClassLoaders.toSet() }
            },
            onLyricHooksReinstalled = { lyricHooksInstalled = true },
            onPluginClassLoaderDiscovered = ::recordPluginClassLoader,
            onApplicationCreate = ::handleApplicationCreate
        )
    }

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        super.onModuleLoaded(param)
        instance = this
        HookLogger.module = this
        HookRuntimeRegistry.activate(this)
        HookRuntimeContext.attach(this, { prefs }, HookRuntimeRegistry)
        HookLogger.i(
            TAG,
            "模块加载完成: ${BuildConfig.VERSION_CODE}-${BuildConfig.VERSION_NAME}"
        )
    }

    override fun onHotReloading(param: HotReloadingParam): Boolean {
        return hotReloadOrchestrator.onHotReloading(param)
    }

    override fun onHotReloaded(param: HotReloadedParam) {
        instance = this
        HookLogger.module = this
        HookRuntimeRegistry.activate(this)
        HookRuntimeContext.attach(this, { prefs }, HookRuntimeRegistry)
        hotReloadOrchestrator.onHotReloaded(param)
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        val processName = runCatching { Application.getProcessName() }.getOrNull() ?: ""
        if (processName.contains(":")) return

        when (param.packageName) {
            "com.android.systemui" -> {
                systemUiClassLoader = param.defaultClassLoader
                systemUiLoaded = true
                // 1. 媒体卡片、焦点白名单移除与动态类加载器监听独立于歌词总开关，始终按自身配置安装
                SystemUiHookInstaller.installMediaCardHooks(this, param.defaultClassLoader, prefs)
                SystemUiHookInstaller.installFocusWhitelistHooks(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    hotReload = false
                )
                SystemUiHookInstaller.installClassLoaderHook(
                    module = this,
                    prefs = prefs,
                    hotReload = false,
                    onPluginClassLoader = ::recordPluginClassLoader
                )
                // 2. 歌词/超级岛相关 Hook 受歌词总开关门控
                if (SystemUiEnhancementGate.isLyricEnabled(prefs)) {
                    runtimeController.activeMode = prefs.getInt(
                        RootConstants.KEY_HOOK_LYRIC_MODE,
                        RootConstants.DEFAULT_HOOK_LYRIC_MODE
                    )
                    SystemUiHookInstaller.installLyricHooks(
                        module = this,
                        classLoader = param.defaultClassLoader,
                        prefs = prefs,
                        hotReload = false,
                        onApplicationCreate = ::handleApplicationCreate
                    )
                    lyricHooksInstalled = true
                } else {
                    runtimeController.ensureGatePrefListener()
                    HookLogger.i(TAG, "歌词总开关已关闭，跳过歌词功能注入")
                }
            }

            "miui.systemui.plugin" -> {
                recordPluginClassLoader(param.defaultClassLoader)
                SystemUiHookInstaller.installPluginMediaCardHooks(this, param.defaultClassLoader)
                if (SystemUiEnhancementGate.isLyricEnabled(prefs)) {
                    SystemUiHookInstaller.installPluginLyricHooks(this, param.defaultClassLoader)
                }
            }
        }
    }

    private fun recordPluginClassLoader(loader: ClassLoader) {
        if (!loader.javaClass.name.contains("BootClassLoader")) {
            knownPluginClassLoaders.add(loader)
        }
    }

    private fun handleApplicationCreate(app: Application) {
        if (!runtimeController.isInitializedFor(app)) {
            runtimeController.initialize(app, hotReload = false)
        }
    }

    private fun ensureLyricHooksInstalledIfNeeded() {
        if (!lyricHooksInstalled) {
            systemUiClassLoader?.let { cl ->
                SystemUiHookInstaller.installLyricHooks(
                    module = this,
                    classLoader = cl,
                    prefs = prefs,
                    hotReload = false,
                    onApplicationCreate = ::handleApplicationCreate
                )
                lyricHooksInstalled = true
            }
        }
        val plugins = synchronized(knownPluginClassLoaders) { knownPluginClassLoaders.toList() }
        plugins.forEach { pcl ->
            SystemUiHookInstaller.installPluginLyricHooks(this, pcl)
        }
    }
}
