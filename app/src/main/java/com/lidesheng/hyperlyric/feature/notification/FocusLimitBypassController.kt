// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.content.Context
import com.lidesheng.hyperlyric.utils.shizuku.ShizukuManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * 绕过焦点通知限制时的 XMSF 闪断控制器。
 */
internal class FocusLimitBypassController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var networkCutJob: Job? = null
    private val networkCutMutex = Mutex()
    private var networkCutSeq = 0L

    @Volatile
    private var isCutActive = false

    fun dispatch(sendNotification: () -> Unit) {
        networkCutJob?.cancel()
        val seq = ++networkCutSeq
        networkCutJob = scope.launch(Dispatchers.IO) {
            networkCutMutex.lock()
            try {
                isCutActive = true
                ShizukuManager.setXmsfNetworkingEnabled(context, false)
                withContext(Dispatchers.Main) { sendNotification() }
                try {
                    delay(NETWORK_CUT_DURATION_MS)
                } catch (_: CancellationException) {
                    // 被新任务取消时延续断网窗口
                }
                if (seq == networkCutSeq) {
                    ShizukuManager.setXmsfNetworkingEnabled(context, true)
                    isCutActive = false
                }
            } finally {
                networkCutMutex.unlock()
            }
        }
    }

    fun restore() {
        networkCutJob?.cancel()
        networkCutJob = null
        if (!isCutActive) return
        isCutActive = false
        scope.launch(Dispatchers.IO) {
            ShizukuManager.setXmsfNetworkingEnabled(context, true)
        }
    }

    private companion object {
        const val NETWORK_CUT_DURATION_MS = 100L
    }
}
