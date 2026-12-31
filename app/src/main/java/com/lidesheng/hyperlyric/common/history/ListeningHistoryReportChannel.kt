// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.history

import android.content.Context
import android.net.Uri
import android.os.Bundle
import com.lidesheng.hyperlyric.common.enhancement.LyricEnhancementCacheResultChannel
import com.lidesheng.hyperlyric.root.utils.HookLogger
import java.util.ArrayDeque
import java.util.concurrent.Executors

/**
 * SystemUI -> App 单向听歌记录上报通道。
 *
 * 复用 App 侧已导出的 LyricEnhancementCacheResultProvider，单条独立投递避免触及 Binder 1MB 上限，
 * 并在后台单线程串行执行，避免阻塞 SystemUI 渲染主线程。
 */
object ListeningHistoryReportChannel {
    private const val TAG = "ListeningHistoryReport"
    const val METHOD_RECORD_PLAY_EVENT = "record_play_event"
    const val EXTRA_PAYLOAD = "payload"
    private const val MAX_PENDING_EVENTS = 10

    private val providerUri: Uri =
        Uri.parse("content://${LyricEnhancementCacheResultChannel.RESULT_PROVIDER_AUTHORITY}")

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hyperlyric-history-ipc").apply { isDaemon = true }
    }

    private val pendingLock = Any()
    private val pendingQueue = ArrayDeque<String>(MAX_PENDING_EVENTS)

    fun submitPlayEvent(context: Context, payload: ListeningPlayEventPayload) {
        val appContext = context.applicationContext ?: context
        val encoded = runCatching { ListeningHistoryCodec.encode(payload) }
            .onFailure { HookLogger.w(TAG, "听歌记录序列化失败: title=${payload.title}", it) }
            .getOrNull()
            ?: return

        executor.execute {
            val batch = ArrayList<String>(MAX_PENDING_EVENTS + 1)
            synchronized(pendingLock) {
                while (pendingQueue.isNotEmpty()) {
                    batch.add(pendingQueue.removeFirst())
                }
            }
            batch.add(encoded)

            val failed = ArrayList<String>()
            for (item in batch) {
                if (!deliverSingle(appContext, item)) {
                    failed.add(item)
                }
            }

            if (failed.isNotEmpty()) {
                synchronized(pendingLock) {
                    for (item in failed) {
                        while (pendingQueue.size >= MAX_PENDING_EVENTS) {
                            pendingQueue.removeFirst()
                        }
                        pendingQueue.addLast(item)
                    }
                }
            }
        }
    }

    private fun deliverSingle(context: Context, encodedPayload: String): Boolean {
        return runCatching {
            val extras = Bundle().apply {
                putString(EXTRA_PAYLOAD, encodedPayload)
            }
            val result = context.contentResolver.call(
                providerUri,
                METHOD_RECORD_PLAY_EVENT,
                null,
                extras,
            )
            result?.getBoolean(LyricEnhancementCacheResultChannel.EXTRA_ACCEPTED, false) == true
        }.onFailure { error ->
            HookLogger.w(TAG, "听歌记录跨进程投递失败，已入队待重试", error)
        }.getOrDefault(false)
    }
}
