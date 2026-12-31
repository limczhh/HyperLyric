// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.SharedPreferences
import android.view.ViewGroup
import com.lidesheng.hyperlyric.root.SystemUiEnhancementGate
import com.lidesheng.hyperlyric.root.whitelist.UnlockFocusWhitelist
import com.lidesheng.hyperlyric.root.whitelist.UnlockIslandWhitelist
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.SuperIslandHotReloadCoordinator
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.statusbar.StatusBarTextColorHooker
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.HotReloadedParam
import io.github.libxposed.api.XposedModuleInterface.HotReloadingParam
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.util.concurrent.TimeUnit

/**
 * 编排 SystemUI 模块热重载的旧代际交接（onHotReloading）与新代际重建（onHotReloaded）。
 */
internal class HookHotReloadOrchestrator(
    private val module: XposedModule,
    private val prefsProvider: () -> SharedPreferences,
    private val runtimeController: SystemUiRuntimeController,
    private val getSystemUiClassLoader: () -> ClassLoader?,
    private val setSystemUiLoaded: (ClassLoader) -> Unit,
    private val isSystemUiLoaded: () -> Boolean,
    private val getKnownPluginClassLoaders: () -> Set<ClassLoader>,
    private val onLyricHooksReinstalled: () -> Unit,
    private val onPluginClassLoaderDiscovered: (ClassLoader) -> Unit,
    private val onApplicationCreate: (Application) -> Unit,
) {
    private val superIslandCoordinator = SuperIslandHotReloadCoordinator(
        object : SuperIslandHotReloadCoordinator.MainThreadExecutor {
            override fun <T> execute(block: () -> T): T =
                SystemUiRuntimeController.runOnMainAndWait(block)
        }
    )
    private val disabledStateLock = Any()
    private val stashedStatusBarRoots = mutableListOf<WeakReference<ViewGroup>>()
    private var stashedStatusBarTextColor: Int? = null
    private var stashedDispatcher: WeakReference<Any>? = null

    fun onHotReloading(param: HotReloadingParam): Boolean {
        HookLogger.d(TAG, "开始热重载")
        val runtimeReady = runtimeController.runtimeApp != null
        val systemUiWasLoaded = isSystemUiLoaded()
        val snapshot = LyriconDataBridge.exportHotReloadSnapshot()
        val statusBarTextColor = synchronized(disabledStateLock) { stashedStatusBarTextColor }
            ?: StatusBarTextColorHooker.currentTextColor()
        val dispatcher = StatusBarTextColorHooker.dispatcherForHotReload()
            ?: synchronized(disabledStateLock) { stashedDispatcher?.get() }

        if (runtimeReady || systemUiWasLoaded) {
            runCatching { SystemUiRuntimeController.runOnMainAndWait { Unit } }.onFailure { error ->
                HookLogger.e(TAG, "拒绝热重载: 无法取得 SystemUI 主线程交接点", error)
                return false
            }
        }

        val islandWhitelistPrepared = runCatching {
            UnlockIslandWhitelist.prepareForHotReload()
        }.getOrDefault(false)
        val focusWhitelistPrepared = runCatching {
            UnlockFocusWhitelist.prepareForHotReload()
        }.getOrDefault(false)
        if (!islandWhitelistPrepared || !focusWhitelistPrepared) {
            SystemUiHookInstaller.restoreSuperIslandWhitelistListeners(
                module = module,
                classLoader = getSystemUiClassLoader(),
                restoreIsland = islandWhitelistPrepared,
                restoreFocus = focusWhitelistPrepared,
            )
            HookLogger.e(TAG, "拒绝热重载: 超级岛白名单偏好监听未能注销")
            return false
        }

        if (!HookRuntimeRegistry.deactivateAndAwait(module, 2500L, TimeUnit.MILLISECONDS)) {
            HookRuntimeRegistry.activate(module)
            SystemUiHookInstaller.restoreSuperIslandWhitelistListeners(module, getSystemUiClassLoader())
            HookLogger.e(TAG, "拒绝热重载: 旧代 Hook 回调未在交接期限内退出")
            return false
        }
        val transfers = try {
            superIslandCoordinator.prepareForHotReload()
        } catch (error: Throwable) {
            HookRuntimeRegistry.activate(module)
            SystemUiHookInstaller.restoreSuperIslandWhitelistListeners(module, getSystemUiClassLoader())
            HookLogger.e(TAG, "拒绝热重载: 超级岛宿主无法安全交接", error)
            return false
        }

        val cleanupSucceeded = runtimeController.cleanup()
        if (!cleanupSucceeded) {
            HookRuntimeRegistry.activate(module)
            SystemUiHookInstaller.restoreSuperIslandWhitelistListeners(module, getSystemUiClassLoader())
            runCatching {
                superIslandCoordinator.adoptStatusBarRoots(transfers.statusBarRoots)
            }.onFailure { error ->
                HookLogger.e(TAG, "恢复被拒绝热重载前的状态栏歌词宿主失败", error)
            }
            HookLogger.e(TAG, "拒绝热重载: 旧运行时仍有异步任务未退出")
            return false
        }

        val mergedTransfers = transfers.copy(
            statusBarRoots = mergeStatusBarRoots(transfers.statusBarRoots)
        )
        val knownPlugins = getKnownPluginClassLoaders()
        param.setSavedInstanceState(
            HotReloadStateCodec.encode(
                runtimeReady = runtimeReady,
                systemUiLoaded = systemUiWasLoaded,
                snapshot = snapshot,
                statusBarTextColor = statusBarTextColor,
                dispatcher = dispatcher,
                transfers = mergedTransfers,
                knownPluginClassLoaders = knownPlugins,
            )
        )
        clearStashedDisabledState()
        HookLogger.d(TAG, "热重载准备完成")
        HookLogger.module = null
        HookRuntimeRegistry.release(module)
        return true
    }

    fun onHotReloaded(param: HotReloadedParam) {
        val prefs = prefsProvider()
        HookRuntimeRegistry.beginHotReload(module, param.oldHookHandles)

        val state = HotReloadStateCodec.decode(param.savedInstanceState)
        state?.knownPluginClassLoaders?.forEach(onPluginClassLoaderDiscovered)
        val app = SystemUiRuntimeController.findCurrentApplication()
        val classLoader = app?.classLoader
            ?: param.oldHookHandles.asSequence()
                .map { it.executable.declaringClass.classLoader }
                .firstOrNull { loader -> loader != null && !loader.javaClass.name.contains("BootClassLoader") }

        try {
            val pluginClassLoaders = param.oldHookHandles.asSequence()
                .map { it.executable.declaringClass.classLoader }
                .filterNotNull()
                .filterNot { it.javaClass.name.contains("BootClassLoader") }
                .toMutableSet()
            state?.knownPluginClassLoaders?.forEach { loader ->
                if (!loader.javaClass.name.contains("BootClassLoader")) {
                    pluginClassLoaders.add(loader)
                }
            }
            classLoader?.let(pluginClassLoaders::add)

            if (!SystemUiEnhancementGate.isLyricEnabled(prefs)) {
                if (classLoader != null) {
                    setSystemUiLoaded(classLoader)
                    // 焦点白名单移除与动态类加载器监听独立于歌词总开关
                    SystemUiHookInstaller.installFocusWhitelistHooks(
                        module = module,
                        classLoader = classLoader,
                        hotReload = true
                    )
                    SystemUiHookInstaller.installClassLoaderHook(
                        module = module,
                        prefs = prefs,
                        hotReload = true,
                        onPluginClassLoader = onPluginClassLoaderDiscovered
                    )
                }
                pluginClassLoaders.forEach { pluginClassLoader ->
                    UnlockFocusWhitelist.doHookInClassLoader(pluginClassLoader)
                }
                val reconcile = HookRuntimeRegistry.finishHotReload(module)
                if (!reconcile.succeeded) {
                    throw IllegalStateException("hook replacement failed", reconcile.failure)
                }
                runtimeController.cleanup()
                runtimeController.ensureGatePrefListener()
                val stashedSummary = stashDisabledGenerationState(state)
                HookLogger.i(
                    TAG,
                    "歌词总开关已关闭，跳过歌词功能注入" +
                            " (stashedStatusBar=${stashedSummary.statusBarRoots}, " +
                            "hasDispatcher=${stashedSummary.hasDispatcher})"
                )
                return
            }

            if (state?.systemUiLoaded == true && classLoader == null) {
                error("SystemUI ClassLoader unavailable after hot reload")
            }
            if (classLoader != null) {
                setSystemUiLoaded(classLoader)
                SystemUiHookInstaller.installFocusWhitelistHooks(
                    module = module,
                    classLoader = classLoader,
                    hotReload = true
                )
                SystemUiHookInstaller.installClassLoaderHook(
                    module = module,
                    prefs = prefs,
                    hotReload = true,
                    onPluginClassLoader = onPluginClassLoaderDiscovered
                )
                SystemUiHookInstaller.installLyricHooks(
                    module = module,
                    classLoader = classLoader,
                    prefs = prefs,
                    hotReload = true,
                    onApplicationCreate = onApplicationCreate
                )
                onLyricHooksReinstalled()
            }

            pluginClassLoaders.forEach { pluginClassLoader ->
                UnlockIslandWhitelist.doHookInClassLoader(pluginClassLoader)
                UnlockFocusWhitelist.doHookInClassLoader(pluginClassLoader)
            }
            superIslandCoordinator.installPluginHooks(module, pluginClassLoaders)

            IslandMusicWaveColorHooker.restoreDynamicHooks(
                module,
                HookRuntimeRegistry.pendingExecutables(
                    module, IslandMusicWaveColorHooker.NATIVE_GRADIENT_CAPABILITY
                ).filterIsInstance<Method>(),
                pluginClassLoaders,
            )

            val unmatchedBeforeFinish = HookRuntimeRegistry.unmatched(module)
            if (unmatchedBeforeFinish.isNotEmpty()) {
                error(
                    "reloadable hook was not reinstalled: " +
                            unmatchedBeforeFinish.joinToString {
                                it.declaringClass.name + "." + it.name
                            }
                )
            }

            val reconcile = HookRuntimeRegistry.finishHotReload(module)
            if (!reconcile.succeeded) {
                throw IllegalStateException("hook replacement failed", reconcile.failure)
            }

            if (state != null) {
                superIslandCoordinator.restoreStatusBarAfterHotReload(
                    textColor = state.statusBarTextColor,
                    dispatcher = state.dispatcher,
                )
            }

            if (app != null) {
                if (!runtimeController.initialize(app, hotReload = true)) {
                    error("runtime reinitialization returned failure")
                }
                SystemUiRuntimeController.runOnMainAndWait {
                    IslandMusicWaveColorHooker.adoptHotReloadCallbacks(state?.musicWaveCallbacks.orEmpty())
                }
                val restoredSnapshot = if (state?.runtimeReady == true) {
                    runtimeController.restoreSuperLyricSnapshotIfNeeded(state.snapshot)
                } else {
                    false
                }
                val adopted = state?.let {
                    superIslandCoordinator.adoptHotReloadHosts(it.islandTransfers)
                } ?: 0
                val adoptedFromTransfer = state?.let {
                    superIslandCoordinator.adoptStatusBarRoots(it.statusBarRoots)
                } ?: 0
                val adoptedStatusBarRoots = if (adoptedFromTransfer > 0) {
                    adoptedFromTransfer
                } else {
                    superIslandCoordinator.discoverAndAdoptStatusBarRoots()
                }
                if (state?.islandTransfers?.isNotEmpty() == true || adoptedStatusBarRoots > 0 || restoredSnapshot) {
                    superIslandCoordinator.refreshRestoredPresentation()
                }
                HookLogger.d(
                    TAG,
                    "SystemUI 热重载宿主恢复完成: adoptedIsland=$adopted, " +
                            "adoptedStatusBar=$adoptedStatusBarRoots, restoredSnapshot=$restoredSnapshot"
                )
            }

            HookLogger.i(TAG, "热重载完成")
        } catch (error: Throwable) {
            val hooksQuiescent = HookRuntimeRegistry.abortAndAwait(module, 2500L, TimeUnit.MILLISECONDS)
            if (!hooksQuiescent) {
                HookLogger.e(TAG, "热重载失败代际仍有 Hook 回调未退出")
            }
            val runtimeCleaned = runCatching { runtimeController.cleanup() }.getOrElse {
                HookLogger.e(TAG, "热重载失败代际的歌词运行时清理异常", it)
                false
            }
            val islandCleaned = superIslandCoordinator.cleanupFailedGeneration()
            val islandWhitelistCleaned = runCatching {
                UnlockIslandWhitelist.prepareForHotReload()
            }.getOrDefault(false)
            val focusWhitelistCleaned = runCatching {
                UnlockFocusWhitelist.prepareForHotReload()
            }.getOrDefault(false)
            val cleanupComplete = hooksQuiescent && runtimeCleaned && islandCleaned &&
                    islandWhitelistCleaned && focusWhitelistCleaned
            HookLogger.e(
                TAG,
                if (cleanupComplete) {
                    "超级岛热重载失败，已清理新运行时并恢复原生展示"
                } else {
                    "超级岛热重载失败，部分清理未确认完成，已尽力恢复原生展示"
                },
                error
            )
        }
    }

    private fun stashDisabledGenerationState(state: HotReloadState?): StashedDisabledStateSummary {
        synchronized(disabledStateLock) {
            stashedStatusBarRoots.clear()
            stashedStatusBarTextColor = null
            stashedDispatcher = null
            if (state == null) {
                return StashedDisabledStateSummary(statusBarRoots = 0, hasDispatcher = false)
            }
            state.statusBarRoots.forEach { root ->
                if (stashedStatusBarRoots.none { it.get() === root }) {
                    stashedStatusBarRoots += WeakReference(root)
                }
            }
            stashedStatusBarTextColor = state.statusBarTextColor
            stashedDispatcher = state.dispatcher?.let(::WeakReference)
            return StashedDisabledStateSummary(
                statusBarRoots = stashedStatusBarRoots.size,
                hasDispatcher = state.dispatcher != null,
            )
        }
    }

    private fun clearStashedDisabledState() {
        synchronized(disabledStateLock) {
            stashedStatusBarRoots.clear()
            stashedStatusBarTextColor = null
            stashedDispatcher = null
        }
    }

    private fun mergeStatusBarRoots(activeRoots: List<ViewGroup>): List<ViewGroup> {
        val merged = ArrayList<ViewGroup>(activeRoots.size + stashedStatusBarRoots.size)
        activeRoots.forEach { root ->
            if (merged.none { it === root }) {
                merged += root
            }
        }
        synchronized(disabledStateLock) {
            val iterator = stashedStatusBarRoots.iterator()
            while (iterator.hasNext()) {
                val root = iterator.next().get()
                if (root == null) {
                    iterator.remove()
                } else if (merged.none { it === root }) {
                    merged += root
                }
            }
        }
        return merged
    }

    private data class StashedDisabledStateSummary(
        val statusBarRoots: Int,
        val hasDispatcher: Boolean,
    )

    companion object {
        private const val TAG = "HookHotReloadOrchestrator"
    }
}
