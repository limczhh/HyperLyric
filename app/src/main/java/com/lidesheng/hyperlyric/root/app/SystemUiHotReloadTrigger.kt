// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.lidesheng.hyperlyric.utils.LogManager
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.HotReloadResult
import io.github.libxposed.service.XposedService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class HotReloadOutcome {
    data object Dispatched : HotReloadOutcome()
    data object Succeeded : HotReloadOutcome()
    data object Unsupported : HotReloadOutcome()
    data object NoTarget : HotReloadOutcome()
    data class Failed(val detail: String?) : HotReloadOutcome()
}

internal object SystemUiHotReloadTrigger {
    private const val TAG = "SystemUiHotReloadTrigger"
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    private const val EXTRA_REASON = "reason"
    private const val PREF_SYNC_DELAY_MS = 80L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _outcomes = MutableSharedFlow<HotReloadOutcome>(extraBufferCapacity = 8)
    val outcomes: SharedFlow<HotReloadOutcome> = _outcomes.asSharedFlow()

    fun requestSystemUiHotReload(
        service: XposedService?,
        reason: String
    ): Boolean {
        val connected = service
        if (connected == null || connected.apiVersion < XposedService.API_102) {
            LogManager.d(TAG, "当前框架不支持主动热重载")
            _outcomes.tryEmit(HotReloadOutcome.Unsupported)
            return false
        }

        mainHandler.postDelayed({
            dispatchHotReload(connected, reason)
        }, PREF_SYNC_DELAY_MS)
        return true
    }

    private fun dispatchHotReload(connected: XposedService, reason: String) {
        val targets = try {
            connected.runningTargets.filter { it.processName == SYSTEM_UI_PACKAGE }
        } catch (e: Throwable) {
            LogManager.w(TAG, "查询运行中的 SystemUI 目标失败: reason=$reason", e)
            _outcomes.tryEmit(HotReloadOutcome.Failed(e.message))
            return
        }
        if (targets.isEmpty()) {
            LogManager.d(TAG, "未找到运行中的系统界面，跳过热重载")
            _outcomes.tryEmit(HotReloadOutcome.NoTarget)
            return
        }

        val data = Bundle().apply {
            putString(EXTRA_REASON, reason)
        }
        targets.forEach { target ->
            try {
                connected.hotReloadModule(
                    target,
                    data,
                    XposedService.HotReloadCallback { reloadedTarget: HookedTarget, result: HotReloadResult ->
                        val statusName = result.status().name
                        LogManager.d(TAG, "热重载结果: $statusName")
                        val outcome = if (statusName.equals("SUCCESS", ignoreCase = true) ||
                            statusName.equals("SUCCEEDED", ignoreCase = true) ||
                            statusName.equals("OK", ignoreCase = true)
                        ) {
                            HotReloadOutcome.Succeeded
                        } else {
                            HotReloadOutcome.Failed(result.message()?.takeIf { it.isNotBlank() } ?: statusName)
                        }
                        _outcomes.tryEmit(outcome)
                    }
                )
            } catch (e: Throwable) {
                LogManager.w(
                    TAG,
                    "触发 SystemUI 主动热重载失败: pid=${target.pid}, reason=$reason",
                    e
                )
                _outcomes.tryEmit(HotReloadOutcome.Failed(e.message))
            }
        }
    }
}
