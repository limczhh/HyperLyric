// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root

import android.app.Application
import android.content.Context
import com.lidesheng.hyperlyric.utils.FairMemoryReceiver
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.FloatPreferencePolicy
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.root.app.HotReloadOutcome
import com.lidesheng.hyperlyric.root.app.SystemUiHotReloadTrigger
import com.lidesheng.hyperlyric.utils.AppUtils
import com.lidesheng.hyperlyric.utils.LogManager
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class RootApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppUtils.clearLegacyPlatformLocale(this)
        AppUtils.initPredictiveBackGesture(this)
        LogManager.init(this)
        PrefsBridge.init(this)
        FloatPreferencePolicy.normalizeInPlace(PrefsBridge.getPrefs())
        SyllablePreferencePolicy.normalizeInPlace(PrefsBridge.getPrefs())
        appContext = this
        FairMemoryReceiver.register(this)

        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                xposedService = service
                mutableXposedConnected.value = true
                reconcileRemotePreferences(this@RootApplication, service)
                Thread({
                    CustomFontStore.syncAllLocalFontsToRemote(this@RootApplication)
                    MediaCustomAssetStore.syncAllLocalAssetsToRemote(this@RootApplication)
                }, "hl-remote-file-sync").start()
                completeXposedServiceReady(service)
            }

            override fun onServiceDied(service: XposedService) {
                if (xposedService === service) {
                    xposedService = null
                    mutableXposedConnected.value = false
                    resetXposedServiceReady()
                }
            }
        })
    }

    companion object {
        private const val TAG = "RootApplication"
        private const val REMOTE_PREFS_RECONCILIATION_VERSION = 1

        private val xposedServiceLock = Any()
        private var xposedServiceReady = CompletableDeferred<XposedService>()

        private val mutableXposedConnected = MutableStateFlow(false)
        val xposedConnected: StateFlow<Boolean> = mutableXposedConnected.asStateFlow()

        @JvmStatic
        var xposedService: XposedService? = null
            private set

        private fun completeXposedServiceReady(service: XposedService) {
            synchronized(xposedServiceLock) {
                if (!xposedServiceReady.isCompleted) {
                    xposedServiceReady.complete(service)
                }
            }
        }

        private fun resetXposedServiceReady() {
            synchronized(xposedServiceLock) {
                if (xposedServiceReady.isCompleted) {
                    xposedServiceReady = CompletableDeferred()
                }
            }
        }

        suspend fun awaitXposedServiceReady(timeoutMs: Long = 1500L): XposedService? {
            xposedService?.let { return it }
            val deferred = synchronized(xposedServiceLock) { xposedServiceReady }
            return withTimeoutOrNull(timeoutMs) { deferred.await() } ?: xposedService
        }

        @JvmStatic
        val hotReloadOutcomes
            get() = SystemUiHotReloadTrigger.outcomes

        @JvmStatic
        fun requestSystemUiHotReload(reason: String): Boolean {
            return SystemUiHotReloadTrigger.requestSystemUiHotReload(xposedService, reason)
        }

        @JvmStatic
        fun syncPreference(group: String, key: String, value: Any?) {
            val remotePrefs = try {
                xposedService?.getRemotePreferences(group)
            } catch (_: Exception) {
                null
            } ?: return

            remotePrefs.edit().apply {
                when (value) {
                    null -> remove(key)
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is String -> putString(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is Set<*> -> @Suppress("UNCHECKED_CAST") putStringSet(key, value as Set<String>)
                }
                apply()
            }
        }

        @JvmStatic
        private fun syncAllPreferences(
            context: Context,
            service: XposedService? = xposedService,
            replaceRemote: Boolean = false
        ): Boolean {
            val connectedService = service ?: return false
            val remotePrefs = try {
                connectedService.getRemotePreferences(UIConstants.PREF_NAME)
            } catch (e: Exception) {
                LogManager.w(TAG, "获取 Xposed 远程配置失败", e)
                null
            } ?: return false

            val localPrefs = context.getSharedPreferences(UIConstants.PREF_NAME, MODE_PRIVATE)
            FloatPreferencePolicy.normalizeInPlace(localPrefs)
            SyllablePreferencePolicy.normalizeInPlace(localPrefs)
            val hostSynced = try {
                val editor = remotePrefs.edit()
                // LSPosed's RemotePreferences service persists the explicit delete set; its
                // wrapper-only clear flag is ignored by older service implementations. Rewrite
                // the group with explicit removals when replacing the remote snapshot.
                if (replaceRemote) remotePrefs.all.keys.forEach(editor::remove)
                localPrefs.all.forEach { (key, value) ->
                    when (value) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is String -> editor.putString(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Set<*> -> @Suppress("UNCHECKED_CAST") editor.putStringSet(
                            key,
                            value as Set<String>
                        )
                    }
                }
                editor.commit()
            } catch (e: Exception) {
                LogManager.w(TAG, "同步 Xposed 远程配置失败", e)
                false
            }
            if (!hostSynced) return false
            return true
        }

        @JvmStatic
        fun syncAllPreferences() {
            val context = appContext ?: return
            syncAllPreferences(context)
        }

        private fun reconcileRemotePreferences(context: Context, service: XposedService) {
            val marker = File(
                context.noBackupFilesDir,
                "remote_preferences_v$REMOTE_PREFS_RECONCILIATION_VERSION"
            )
            val replaceRemote = !marker.exists()
            if (!syncAllPreferences(context, service, replaceRemote)) return

            if (replaceRemote) {
                runCatching {
                    marker.parentFile?.mkdirs()
                    if (!marker.exists() && !marker.createNewFile()) {
                        error("无法创建远程配置对账标记")
                    }
                }.onSuccess {
                    LogManager.d(TAG, "已按当前安装数据重置 Xposed 远程配置")
                }.onFailure {
                    LogManager.w(TAG, "保存 Xposed 远程配置对账状态失败", it)
                }
            }
        }

        private var appContext: Context? = null
    }

}
