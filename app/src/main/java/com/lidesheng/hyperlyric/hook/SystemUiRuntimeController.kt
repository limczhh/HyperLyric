// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.lidesheng.hyperlyric.BuildConfig
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.source.SourceManager
import com.lidesheng.hyperlyric.lyric.view.AuthorCreditTexts
import com.lidesheng.hyperlyric.root.SystemUiEnhancementGate
import com.lidesheng.hyperlyric.root.bridge.LyriconCentralHost
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.lyricenhancement.LyricEnhancementCoordinator
import com.lidesheng.hyperlyric.root.island.effects.album.IslandAlbumCoverStyleHooker
import com.lidesheng.hyperlyric.root.island.effects.color.IslandMusicWaveColorHooker
import com.lidesheng.hyperlyric.root.island.effects.glow.IslandProgressGlowController
import com.lidesheng.hyperlyric.root.island.renderer.BaseIslandRenderer
import com.lidesheng.hyperlyric.root.island.renderer.IslandSettingsRefreshCoordinator
import com.lidesheng.hyperlyric.root.island.renderer.SystemUiLyricRenderer
import com.lidesheng.hyperlyric.common.source.LyriconSource
import com.lidesheng.hyperlyric.common.source.MetadataReportChannel
import com.lidesheng.hyperlyric.common.source.MetadataSource
import com.lidesheng.hyperlyric.common.source.SuperLyricSource
import com.lidesheng.hyperlyric.root.source.RootLyricSink
import com.lidesheng.hyperlyric.root.statusbar.StatusBarLyricRenderer
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedModule
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * 管理 SystemUI 侧歌词运行时生命周期：歌词源、增强协调器、偏好监听、快照恢复与主线程同步。
 */
internal class SystemUiRuntimeController(
    private val module: XposedModule,
    private val prefsProvider: () -> SharedPreferences,
    private val ensureLyricHooksInstalled: () -> Unit,
) {
    private val lyriconSource = LyriconSource()
    private val superLyricSource = SuperLyricSource()
    private var metadataSource: MetadataSource? = null
    private var sourceManager: SourceManager? = null
    private var lyricEnhancementCoordinator: LyricEnhancementCoordinator? = null
    private var rootLyricSink: RootLyricSink? = null
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    @Volatile
    var runtimeApp: Application? = null
        private set

    @Volatile
    var activeMode: Int = 0

    fun isInitializedFor(app: Application): Boolean =
        runtimeApp === app && sourceManager != null

    fun hasActiveRuntime(): Boolean = runtimeApp != null || sourceManager != null

    fun initialize(app: Application, hotReload: Boolean = false): Boolean {
        val prefs = prefsProvider()
        return try {
            cleanup()
            runtimeApp = app
            SystemUiEnhancementGate.applyBuiltinLyriconCentralPolicy(
                app = app,
                prefs = prefs,
                hotReload = hotReload
            )

            LyriconDataBridge.updateLongInterludeCountdownEnabled(
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN,
                    RootConstants.DEFAULT_HOOK_LYRIC_LONG_INTERLUDE_COUNTDOWN
                )
            )
            LyriconDataBridge.updateLyricPreviewEnabled(
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_LYRIC_PREVIEW,
                    RootConstants.DEFAULT_HOOK_LYRIC_PREVIEW
                )
            )
            LyriconDataBridge.updateTailTimeoutDelaySeconds(
                GeekModePolicy.readEffectiveTailTimeoutDelaySeconds(prefs)
            )
            LyriconDataBridge.updatePlaceholderMinDurationSeconds(
                GeekModePolicy.readEffectivePlaceholderMinDurationSeconds(prefs)
            )
            LyriconDataBridge.updateLongInterludeMinGapSeconds(
                GeekModePolicy.readEffectiveLongInterludeMinGapSeconds(prefs)
            )
            LyriconDataBridge.updateTailTimeoutBehavior(
                prefs.getInt(
                    RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                    RootConstants.DEFAULT_HOOK_TAIL_TIMEOUT_BEHAVIOR
                )
            )
            LyriconDataBridge.updateAuthorCreditTexts(resolveAuthorCreditTexts(app))
            LyriconDataBridge.updateShowLyricAuthorEnabled(
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_AMLL_TTML_SHOW_AUTHOR,
                    RootConstants.DEFAULT_HOOK_AMLL_TTML_SHOW_AUTHOR
                )
            )

            val renderer = SystemUiLyricRenderer
            lyricEnhancementCoordinator = runCatching {
                LyricEnhancementCoordinator(module, app)
            }.onFailure { error ->
                HookLogger.w(TAG, "内置歌词增强初始化失败，继续使用原有歌词链路", error)
            }.getOrNull()
            val sink = RootLyricSink(renderer, app, prefs, lyricEnhancementCoordinator)
            rootLyricSink = sink

            lyriconSource.initialize(
                app = app,
                prefs = prefs,
                logger = HookLogger,
                centralReadyWaiter = { ready -> LyriconCentralHost.whenReady { ready() } }
            )
            superLyricSource.initialize(
                app = app,
                logger = HookLogger,
                onDetectedPackage = { pkg ->
                    MetadataReportChannel.reportSuperLyricPackage(app, pkg)
                }
            )
            val infoSource = MetadataSource(
                context = app,
                logger = HookLogger,
                onDetectedPackage = { pkg, tier ->
                    MetadataReportChannel.reportMetadataPackage(app, pkg, tier)
                },
                onActivePackageChanged = { pkg ->
                    MetadataReportChannel.reportActivePackage(app, pkg)
                },
                titleWhitelistProvider = {
                    if (GeekModePolicy.isActive(prefs)) {
                        prefs.getStringSet(ServiceConstants.KEY_NOTIFICATION_WHITELIST, emptySet()).orEmpty()
                    } else {
                        emptySet()
                    }
                },
                knownDetectedPackagesProvider = {
                    prefs.getStringSet(ServiceConstants.KEY_METADATA_DETECTED_PACKAGES, emptySet())
                        .orEmpty()
                        .mapNotNull { entry ->
                            val sep = entry.lastIndexOf('|')
                            val pkg = if (sep > 0) entry.substring(0, sep) else entry
                            pkg.trim().takeIf { it.isNotEmpty() }
                        }
                        .toSet()
                }
            )
            metadataSource = infoSource

            sourceManager = SourceManager(
                sources = listOf(lyriconSource, superLyricSource, infoSource),
                prefs = prefs,
                sink = sink,
                prefKey = RootConstants.KEY_HOOK_LYRIC_SOURCE,
                defaultSourceId = RootConstants.DEFAULT_HOOK_LYRIC_SOURCE,
                logger = HookLogger
            )
            activeMode = prefs.getInt(
                RootConstants.KEY_HOOK_LYRIC_MODE,
                RootConstants.DEFAULT_HOOK_LYRIC_MODE
            )
            val configuredSourceId = prefs.getString(
                RootConstants.KEY_HOOK_LYRIC_SOURCE,
                RootConstants.DEFAULT_HOOK_LYRIC_SOURCE
            )
            val shouldRun = SystemUiEnhancementGate.isLyricEnabled(prefs)
            HookLogger.d(TAG, "初始化歌词源管理器: configuredSource=$configuredSourceId, shouldRun=$shouldRun")
            if (shouldRun) {
                sourceManager?.start()
                HookLogger.d(TAG, "歌词源管理器已启动: activeSource=${sourceManager?.getActiveSource()?.id}")
            }
            renderer.updateLyricLine()

            val dispatcher = HookPrefDispatcher(
                prefs = prefs,
                lyriconSource = lyriconSource,
                getRuntimeApp = { runtimeApp },
                getSourceManager = { sourceManager },
                getActiveMode = { activeMode },
                setActiveMode = { activeMode = it },
                onLyricMasterSwitchChanged = { enabled ->
                    if (enabled) {
                        ensureLyricHooksInstalled()
                    }
                    updateSystemUiEnhancements(enabled)
                }
            )
            prefListener = dispatcher
            prefs.registerOnSharedPreferenceChangeListener(dispatcher)

            HookLogger.d(
                TAG,
                "系统环境初始化完成: enabled=$shouldRun, " +
                        "source=${sourceManager?.getActiveSource()?.displayName ?: "inactive"}, " +
                        "mode=$activeMode"
            )
            true
        } catch (e: Exception) {
            HookLogger.e(TAG, "系统环境初始化失败", e)
            false
        }
    }

    /** 总开关关闭跳过初始化时，注册轻量门控监听，同步日志级别并兼容不支持热重载的框架免重启补装。 */
    fun ensureGatePrefListener() {
        if (prefListener != null) return
        val prefs = prefsProvider()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == UIConstants.KEY_LOG_LEVEL) {
                HookLogger.refreshLogLevel()
                HookLogger.d(TAG, "日志级别已刷新: level=${prefs.getInt(key, UIConstants.DEFAULT_LOG_LEVEL)}")
                return@OnSharedPreferenceChangeListener
            }
            if (key == RootConstants.KEY_HOOK_ENABLE && SystemUiEnhancementGate.isLyricEnabled(prefs)) {
                Handler(Looper.getMainLooper()).post {
                    ensureLyricHooksInstalled()
                    val app = runtimeApp ?: findCurrentApplication()
                    if (app != null && sourceManager == null) {
                        initialize(app, hotReload = false)
                    } else {
                        updateSystemUiEnhancements(true)
                    }
                    StatusBarLyricRenderer.discoverAndAdoptExistingRootsIfEmpty()
                }
            }
        }
        prefListener = listener
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun updateSystemUiEnhancements(enabled: Boolean) {
        if (enabled) {
            sourceManager?.start()
            IslandMusicWaveColorHooker.refresh()
            IslandSettingsRefreshCoordinator.request()
        } else {
            sourceManager?.stop()
            LyriconDataBridge.clearState()
            BaseIslandRenderer.clearAllViews()
            IslandProgressGlowController.clearAll()
            IslandAlbumCoverStyleHooker.refresh()
            IslandMusicWaveColorHooker.refresh()
        }
        StatusBarLyricRenderer.updateLyricLine()
        HookLogger.d(TAG, "更新系统界面增强状态: enabled=$enabled")
    }

    fun cleanup(): Boolean {
        val prefs = prefsProvider()
        var succeeded = true
        LyriconCentralHost.cancelPending()
        sourceManager?.let { manager ->
            runCatching { manager.stop() }.onFailure { error ->
                succeeded = false
                HookLogger.e(TAG, "歌词源停止失败", error)
            }
        }
        prefListener?.let { listener ->
            runCatching { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
                .onFailure { error ->
                    succeeded = false
                    HookLogger.e(TAG, "注销歌词偏好监听失败", error)
                }
        }
        prefListener = null
        val enhancement = lyricEnhancementCoordinator
        if (enhancement != null && !runCatching { enhancement.closeAndAwait() }.getOrElse {
                succeeded = false
                HookLogger.e(TAG, "歌词增强任务清理失败", it)
                false
            }
        ) {
            succeeded = false
        }
        lyricEnhancementCoordinator = null
        sourceManager = null
        runCatching {
            runOnMainAndWait { rootLyricSink?.close() }
        }.onFailure {
            succeeded = false
            HookLogger.e(TAG, "歌词接收端主线程清理失败", it)
        }
        rootLyricSink = null
        metadataSource = null
        runtimeApp = null
        LyriconDataBridge.clearState()
        return succeeded
    }

    fun restoreSuperLyricSnapshotIfNeeded(snapshot: Bundle?): Boolean {
        if (snapshot == null || sourceManager?.getActiveSource()?.id != superLyricSource.id) {
            return false
        }
        if (
            LyriconDataBridge.currentSong != null ||
            LyriconDataBridge.currentLyricLine != null ||
            LyriconDataBridge.currentLyric != null
        ) {
            return false
        }
        val packageName = snapshot.getString("package")?.takeIf { it.isNotBlank() }
            ?: return false
        val currentPackage = LyriconDataBridge.currentLyricPackageName
        if (!currentPackage.isNullOrBlank() && currentPackage != packageName) {
            HookLogger.w(
                TAG,
                "丢弃过期 SuperLyric 快照: snapshotPackage=$packageName, currentPackage=$currentPackage"
            )
            return false
        }
        val sourceId = snapshot.getString("source")
        if (sourceId != null && sourceId != superLyricSource.id) return false

        val restored = LyriconDataBridge.restoreHotReloadSnapshot(snapshot)
        if (restored) {
            HookLogger.d(TAG, "已恢复 SuperLyric 中立热重载快照: package=$packageName")
        }
        return restored
    }

    private fun resolveAuthorCreditTexts(app: Application): AuthorCreditTexts? = runCatching {
        val moduleContext = app.createPackageContext(
            BuildConfig.APPLICATION_ID,
            Context.CONTEXT_IGNORE_SECURITY
        )
        val resources = moduleContext.resources
        AuthorCreditTexts(
            mainFormat = resources.getString(R.string.amll_author_credit_format),
            separator = resources.getString(R.string.amll_author_credit_separator),
            secondary = resources.getString(R.string.amll_author_credit_powered_by)
        )
    }.getOrNull()

    companion object {
        private const val TAG = "SystemUiRuntimeController"

        fun <T> runOnMainAndWait(block: () -> T): T {
            if (Looper.myLooper() == Looper.getMainLooper()) return block()

            val latch = CountDownLatch(1)
            var value: T? = null
            var error: Throwable? = null
            Handler(Looper.getMainLooper()).post {
                try {
                    value = block()
                } catch (throwable: Throwable) {
                    error = throwable
                } finally {
                    latch.countDown()
                }
            }
            if (!latch.await(2_500L, TimeUnit.MILLISECONDS)) {
                throw TimeoutException("main-thread hot reload handoff timed out")
            }
            error?.let { throw it }
            @Suppress("UNCHECKED_CAST")
            return value as T
        }

        fun findCurrentApplication(): Application? {
            return runCatching {
                val activityThreadClass = Class.forName("android.app.ActivityThread")
                val currentApplication = activityThreadClass.getDeclaredMethod("currentApplication")
                currentApplication.invoke(null) as? Application
            }.getOrNull()
        }
    }
}
