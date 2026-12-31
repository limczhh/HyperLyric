// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.proify.lyricon.central.BridgeCentral
import io.github.proify.lyricon.subscriber.IRemoteService
import io.github.proify.lyricon.subscriber.ISubscriberBinder
import io.github.proify.lyricon.subscriber.SubscriberInfo
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

/**
 * HyperLyric 内置 Lyricon Central 宿主。
 *
 * 与 HyperLyric 自身的歌词显示开关、歌词源选择完全解耦：
 * - 只要注入 `com.android.systemui` 主进程，就独立检查并按需承担 Central 职责；
 * - 若检测到进程内已有其他活跃 Central（外部模块或热重载前旧代留下的内置 Central），
 *   则静默退让，避免多个 Central 同时竞争注册广播导致脑裂。
 */
object LyriconCentralHost {

    private const val TAG = "LyriconCentralHost"

    private const val ACTION_REGISTER_SUBSCRIBER =
        "io.github.proify.lyricon.lyric.bridge.REGISTER_SUBSCRIBER"
    private const val ACTION_CENTRAL_BOOT_COMPLETED =
        "io.github.proify.lyricon.lyric.bridge.CENTRAL_BOOT_COMPLETED"
    private const val EXTRA_BUNDLE = "bundle"
    private const val EXTRA_BINDER = "binder"
    private const val SYSTEM_UI_PACKAGE_NAME = "com.android.systemui"

    private const val COLD_START_WAIT_WINDOW_MS = 1_500L
    private const val PROBE_TIMEOUT_MS = 400L

    enum class State {
        IDLE,
        PROBING,
        RUNNING_EMBEDDED,
        YIELDED_TO_EXISTING,
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val probeJson = Json { encodeDefaults = true }

    private val lock = Any()
    private val readyCallbacks = LinkedHashSet<(State) -> Unit>()

    @Volatile
    var state: State = State.IDLE
        private set

    private var appContext: Context? = null
    private var bootReceiver: BroadcastReceiver? = null
    private var pendingRunnable: Runnable? = null
    private var generation: Long = 0L

    /**
     * 在 Central 探测结束（内置已启动、已退让给外部 Central，或处于未探测的 [State.IDLE]）时回调。
     *
     * 若当前不处于 [State.PROBING]，会立即同步执行 [callback]；
     * 返回取消函数供调用方在提前停止时注销等待。
     */
    fun whenReady(callback: (State) -> Unit): () -> Unit {
        val immediateState: State? = synchronized(lock) {
            if (state == State.PROBING) {
                readyCallbacks.add(callback)
                null
            } else {
                state
            }
        }
        if (immediateState != null) {
            callback(immediateState)
            return {}
        }
        return {
            synchronized(lock) {
                readyCallbacks.remove(callback)
            }
        }
    }

    /**
     * 启动检测流程；若进程内不存在其他 Central，则初始化内置 [BridgeCentral]。
     *
     * @param context SystemUI Application Context
     * @param hotReload 热重载场景下跳过冷启动等待窗口，直接执行协议级探测
     */
    fun ensureStarted(context: Context, hotReload: Boolean) {
        val appCtx = context.applicationContext ?: context
        val currentGen: Long
        synchronized(lock) {
            if (state != State.IDLE) return
            state = State.PROBING
            appContext = appCtx
            currentGen = ++generation
        }

        if (hotReload) {
            HookLogger.d(TAG, "热重载场景直接执行 Lyricon Central 协议探测")
            mainHandler.post { runProtocolProbe(appCtx, currentGen) }
            return
        }

        registerBootWindowReceiver(appCtx, currentGen)
        val delayedProbe = Runnable {
            unregisterBootReceiver()
            runProtocolProbe(appCtx, currentGen)
        }
        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            pendingRunnable = delayedProbe
        }
        HookLogger.d(TAG, "开始等待外部 Lyricon Central 启动窗口: ${COLD_START_WAIT_WINDOW_MS}ms")
        mainHandler.postDelayed(delayedProbe, COLD_START_WAIT_WINDOW_MS)
    }

    /**
     * 取消尚未完成的延迟等待或探测任务（供热重载清理调用）。
     *
     * 若内置 Central 已正式启动，因上游 [BridgeCentral] 无反注册接口，
     * 会保持原实例常驻，由新代通过协议探测自动避让。
     */
    fun cancelPending() {
        val runnable: Runnable?
        val callbacks: List<(State) -> Unit>
        synchronized(lock) {
            if (state != State.PROBING) return
            generation++
            runnable = pendingRunnable
            pendingRunnable = null
            state = State.IDLE
            callbacks = readyCallbacks.toList()
            readyCallbacks.clear()
        }
        runnable?.let { mainHandler.removeCallbacks(it) }
        unregisterBootReceiver()
        notifyReadyCallbacks(callbacks, State.IDLE)
    }

    private fun registerBootWindowReceiver(context: Context, currentGen: Long) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_CENTRAL_BOOT_COMPLETED) return
                yieldToExisting(currentGen, reason = "central_boot_completed_broadcast")
            }
        }
        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            bootReceiver = receiver
        }
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(ACTION_CENTRAL_BOOT_COMPLETED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        } catch (error: Throwable) {
            HookLogger.w(TAG, "注册外部 Central 启动广播监听失败，将继续执行主动探测", error)
            synchronized(lock) {
                if (bootReceiver === receiver) bootReceiver = null
            }
        }
    }

    private fun unregisterBootReceiver() {
        val ctx: Context?
        val receiver: BroadcastReceiver?
        synchronized(lock) {
            ctx = appContext
            receiver = bootReceiver
            bootReceiver = null
        }
        if (ctx != null && receiver != null) {
            try {
                ctx.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }

    private fun runProtocolProbe(context: Context, currentGen: Long) {
        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            pendingRunnable = null
        }

        val probeAnswered = AtomicBoolean(false)
        val probeInfoBytes = try {
            val info = SubscriberInfo(
                packageName = context.packageName,
                processName = "hyperlyric-central-probe",
            )
            probeJson.encodeToString(SubscriberInfo.serializer(), info).toByteArray(Charsets.UTF_8)
        } catch (_: Throwable) {
            ByteArray(0)
        }

        val probeBinder = object : ISubscriberBinder.Stub() {
            override fun onRegistrationCallback(service: IRemoteService?) {
                try {
                    service?.disconnect()
                } catch (_: Throwable) {
                }
                if (probeAnswered.compareAndSet(false, true)) {
                    yieldToExisting(currentGen, reason = "active_central_probe_callback")
                }
            }

            override fun getSubscriberInfo(): ByteArray = probeInfoBytes
        }

        val timeoutRunnable = Runnable {
            if (probeAnswered.compareAndSet(false, true)) {
                startEmbeddedCentral(context, currentGen)
            }
        }

        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            pendingRunnable = timeoutRunnable
        }

        val sent = try {
            context.sendBroadcast(
                Intent(ACTION_REGISTER_SUBSCRIBER).apply {
                    setPackage(SYSTEM_UI_PACKAGE_NAME)
                    putExtra(
                        EXTRA_BUNDLE,
                        Bundle().apply {
                            putBinder(EXTRA_BINDER, probeBinder)
                        },
                    )
                }
            )
            true
        } catch (error: Throwable) {
            HookLogger.w(TAG, "发送 Lyricon Central 探测广播失败", error)
            false
        }

        if (!sent) {
            if (probeAnswered.compareAndSet(false, true)) {
                startEmbeddedCentral(context, currentGen)
            }
            return
        }

        mainHandler.postDelayed(timeoutRunnable, PROBE_TIMEOUT_MS)
    }

    private fun yieldToExisting(currentGen: Long, reason: String) {
        val runnable: Runnable?
        val callbacks: List<(State) -> Unit>
        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            state = State.YIELDED_TO_EXISTING
            runnable = pendingRunnable
            pendingRunnable = null
            callbacks = readyCallbacks.toList()
            readyCallbacks.clear()
        }
        runnable?.let { mainHandler.removeCallbacks(it) }
        unregisterBootReceiver()
        HookLogger.i(TAG, "检测到已有活跃 Lyricon Central，跳过内置启动: reason=$reason")
        notifyReadyCallbacks(callbacks, State.YIELDED_TO_EXISTING)
    }

    private fun startEmbeddedCentral(context: Context, currentGen: Long) {
        synchronized(lock) {
            if (generation != currentGen || state != State.PROBING) return
            pendingRunnable = null
            state = State.RUNNING_EMBEDDED
        }
        unregisterBootReceiver()

        val finalState: State = try {
            BridgeCentral.initialize(context)
            BridgeCentral.sendBootCompleted()
            HookLogger.i(TAG, "内置 Lyricon Central 已启动")
            State.RUNNING_EMBEDDED
        } catch (error: Throwable) {
            synchronized(lock) {
                if (generation == currentGen) state = State.IDLE
            }
            HookLogger.e(TAG, "内置 Lyricon Central 启动失败", error)
            State.IDLE
        }

        val callbacks = synchronized(lock) {
            val snapshot = readyCallbacks.toList()
            readyCallbacks.clear()
            snapshot
        }
        notifyReadyCallbacks(callbacks, finalState)
    }

    private fun notifyReadyCallbacks(callbacks: List<(State) -> Unit>, finalState: State) {
        callbacks.forEach { callback ->
            try {
                callback(finalState)
            } catch (error: Throwable) {
                HookLogger.w(TAG, "通知 Lyricon Central 就绪回调失败", error)
            }
        }
    }
}
