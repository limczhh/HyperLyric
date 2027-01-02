// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.notification.aod

import android.app.AlarmManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.dreams.DreamService
import android.view.Display
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.notification.NotificationMediaHostClasses
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap

/**
 * Full AOD 刷新频率控制（同时作用于 AOD 显示状态与通知中心媒体卡片进度轮询）：
 * - [RootConstants.AOD_REFRESH_RATE_DEFAULT]：保持 SystemUI 原生行为；
 * - [RootConstants.AOD_REFRESH_RATE_REALTIME]：在 Full AOD 亮屏期间拦截 `DreamService.setDozeScreenState`，
 *   将 `Display.STATE_DOZE_SUSPEND (4)` 改写为 `Display.STATE_DOZE (3)`，阻止系统挂起冻结画面，
 *   并保持媒体卡片 `MiuiMediaSeekBarProgressOwner` 轮询不断开；
 * - [RootConstants.AOD_REFRESH_RATE_PER_MINUTE]：复用 `MiuiFullAodManager.scheduleTimeTick()` 的整分钟唤醒，
 *   短促将屏幕切回 `STATE_DOZE (3)` 并脉冲同步进度，提交帧后恢复 `STATE_DOZE_SUSPEND (4)`；
 * - [RootConstants.AOD_REFRESH_RATE_30S] / [RootConstants.AOD_REFRESH_RATE_10S]：使用 `AlarmManager`
 *   按 30 秒 / 10 秒唤醒一次，短促切回 `STATE_DOZE (3)` 刷新画面与进度，提交帧后恢复 `STATE_DOZE_SUSPEND (4)`。
 *
 * 彻底息屏保护：绝不拦截 `Display.STATE_OFF (1)`；无论是点击显示 10 秒超时、智能显示熄屏还是定时关闭，
 * 一旦收到 `STATE_OFF` 或 `onDreamingStopped`，立即取消所有定时闹钟并强制注销媒体进度监听。
 */
internal object NotificationMediaFullAodRefreshHooker {
    private const val TAG = "NotificationMediaFullAodRefresh"
    private const val FULL_AOD_MANAGER_CLASS = "com.android.keyguard.fullaod.MiuiFullAodManager"
    private const val MIUI_DOZE_SERVICE_CLASS = "com.android.keyguard.doze.MiuiDozeService"
    private const val PROGRESS_OWNER_CLASS =
        "com.android.systemui.statusbar.notification.mediacontrol.MiuiMediaSeekBarProgressOwner"
    private const val PULSE_DURATION_MS = 300L
    private const val INTERVAL_30S_MS = 30_000L
    private const val INTERVAL_10S_MS = 10_000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val fullAodControllers = Collections.newSetFromMap(WeakHashMap<Any, Boolean>())
    private val bypassUnregisterGuard = ThreadLocal.withInitial { false }
    private val bypassDozeStateGuard = ThreadLocal.withInitial { false }

    @Volatile
    private var resolvedApi: RefreshApi? = null

    @Volatile
    private var displayManager: DisplayManager? = null

    @Volatile
    private var alarmManager: AlarmManager? = null

    @Volatile
    private var displayListenerRegistered = false

    @Volatile
    private var lastDisplayState: Int = Display.STATE_UNKNOWN

    @Volatile
    private var activeDozeServiceRef: WeakReference<DreamService>? = null

    @Volatile
    private var lastSystemRequestedDozeState: Int = Display.STATE_UNKNOWN

    @Volatile
    private var isDreamingFullAod: Boolean = false

    private var periodicScheduled = false
    private var fallbackPeriodicRunnable: Runnable? = null
    private var pendingPulseEndRunnable: Runnable? = null

    private val periodicAlarmListener = AlarmManager.OnAlarmListener {
        periodicScheduled = false
        onPeriodicTick()
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val state = queryDefaultDisplayState()
            if (state == lastDisplayState) return
            val prevState = lastDisplayState
            lastDisplayState = state
            onDefaultDisplayStateChanged(prevState, state)
        }
    }

    fun isEnabled(): Boolean =
        MediaCardRuntimeConfig.current.enabled &&
            MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate !=
            RootConstants.AOD_REFRESH_RATE_DEFAULT

    fun hook(module: XposedModule, classLoader: ClassLoader) {
        val mode = MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate
        if (!MediaCardRuntimeConfig.current.enabled || mode == RootConstants.AOD_REFRESH_RATE_DEFAULT) {
            return
        }
        val api = resolveApi(classLoader)
        if (api == null) {
            HookLogger.w(TAG, "当前 SystemUI 缺少 Full AOD 刷新所需类/成员，跳过安装")
            return
        }

        // 所有非默认模式都需要 Hook DreamService.setDozeScreenState，以区分 DOZE/DOZE_SUSPEND/STATE_OFF
        // 并在实时刷新时阻止 DOZE_SUSPEND 冻结画面、在定时刷新时短促唤醒渲染提交帧。
        api.setDozeScreenStateMethods.forEach { method ->
            module.managedHook(
                executable = method,
                capability = "mediacard.aod_refresh.doze_screen_state",
                hooker = DozeScreenStateHook(),
            )
        }
        api.onDreamingStoppedMethod?.let { method ->
            module.managedHook(
                executable = method,
                capability = "mediacard.aod_refresh.dreaming_stopped",
                hooker = DreamingStoppedHook(),
            )
        }

        when (mode) {
            RootConstants.AOD_REFRESH_RATE_REALTIME -> {
                api.unregisterMethod?.let { method ->
                    module.managedHook(
                        executable = method,
                        capability = "mediacard.aod_refresh.keep_registered",
                        hooker = KeepRegisteredHook(),
                    )
                }
                HookLogger.d(TAG, "已安装 Full AOD 实时刷新 Hook（含解除 DOZE_SUSPEND 限制）")
            }

            RootConstants.AOD_REFRESH_RATE_PER_MINUTE -> {
                val tickMethod = api.scheduleTimeTickMethod
                if (tickMethod == null) {
                    HookLogger.w(TAG, "缺少 MiuiFullAodManager.scheduleTimeTick，跳过每分钟刷新 Hook")
                    return
                }
                module.managedHook(
                    executable = tickMethod,
                    capability = "mediacard.aod_refresh.minute_tick",
                    hooker = MinuteTickHook(),
                )
                HookLogger.d(TAG, "已安装 Full AOD 每分钟刷新 Hook")
            }

            RootConstants.AOD_REFRESH_RATE_30S,
            RootConstants.AOD_REFRESH_RATE_10S -> {
                HookLogger.d(TAG, "已安装 Full AOD 定时刷新 Hook: mode=$mode")
            }
        }
    }

    fun onFullAodStateChanged(controller: Any, inFullAod: Boolean) {
        if (!isEnabled()) return
        runOnMain {
            if (inFullAod) {
                fullAodControllers.add(controller)
                resolvedApi?.getContext(controller)?.let(::ensureSystemServices)
                val state = queryDefaultDisplayState()
                lastDisplayState = state
                if (isAodActiveScreen(state)) {
                    activateMediaRefreshForController(controller)
                    schedulePeriodicAlarmIfNeeded()
                } else {
                    stopAllForScreenOff()
                }
            } else {
                fullAodControllers.remove(controller)
                if (fullAodControllers.isEmpty() && !isDreamingFullAod) {
                    cancelPulseEnd()
                    cancelPeriodicAlarm()
                    unregisterDisplayListenerIfIdle()
                }
            }
        }
    }

    fun onControllerDetached(controller: Any) {
        if (!isEnabled()) return
        runOnMain {
            fullAodControllers.remove(controller)
            if (fullAodControllers.isEmpty() && !isDreamingFullAod) {
                cancelPulseEnd()
                cancelPeriodicAlarm()
                unregisterDisplayListenerIfIdle()
            }
        }
    }

    private fun onDefaultDisplayStateChanged(prevState: Int, state: Int) {
        if (fullAodControllers.isEmpty() && !isDreamingFullAod) return
        if (state == Display.STATE_OFF) {
            stopAllForScreenOff()
        } else if (prevState == Display.STATE_OFF && isAodActiveScreen(state)) {
            if (MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate ==
                RootConstants.AOD_REFRESH_RATE_REALTIME
            ) {
                fullAodControllers.toList().forEach(::registerConsumer)
            } else {
                triggerPulseRefresh(wakeDisplayToDoze = false)
                schedulePeriodicAlarmIfNeeded()
            }
        }
    }

    private fun activateMediaRefreshForController(controller: Any) {
        when (MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate) {
            RootConstants.AOD_REFRESH_RATE_REALTIME -> registerConsumer(controller)
            RootConstants.AOD_REFRESH_RATE_PER_MINUTE,
            RootConstants.AOD_REFRESH_RATE_30S,
            RootConstants.AOD_REFRESH_RATE_10S -> triggerPulseRefresh(wakeDisplayToDoze = false)
        }
    }

    private fun stopAllForScreenOff() {
        cancelPeriodicAlarm()
        cancelPulseEnd()
        fullAodControllers.toList().forEach(::forceUnregisterConsumer)
    }

    private fun onMinuteTick() {
        if (MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate !=
            RootConstants.AOD_REFRESH_RATE_PER_MINUTE
        ) {
            return
        }
        runOnMain {
            if (fullAodControllers.isEmpty() && !isDreamingFullAod) return@runOnMain
            val state = queryDefaultDisplayState()
            lastDisplayState = state
            if (!isAodActiveScreen(state) || lastSystemRequestedDozeState == Display.STATE_OFF) {
                return@runOnMain
            }
            triggerPulseRefresh(wakeDisplayToDoze = lastSystemRequestedDozeState == Display.STATE_DOZE_SUSPEND)
        }
    }

    private fun onPeriodicTick() {
        val intervalMs = periodicIntervalMs() ?: return
        if (fullAodControllers.isEmpty() && !isDreamingFullAod) return
        val state = queryDefaultDisplayState()
        lastDisplayState = state
        if (!isAodActiveScreen(state) || lastSystemRequestedDozeState == Display.STATE_OFF) {
            stopAllForScreenOff()
            return
        }
        triggerPulseRefresh(wakeDisplayToDoze = lastSystemRequestedDozeState == Display.STATE_DOZE_SUSPEND)
        schedulePeriodicAlarm(intervalMs)
    }

    private fun periodicIntervalMs(): Long? = when (MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate) {
        RootConstants.AOD_REFRESH_RATE_30S -> INTERVAL_30S_MS
        RootConstants.AOD_REFRESH_RATE_10S -> INTERVAL_10S_MS
        else -> null
    }

    private fun schedulePeriodicAlarmIfNeeded() {
        val intervalMs = periodicIntervalMs() ?: return
        if (periodicScheduled || fallbackPeriodicRunnable != null) return
        if (lastSystemRequestedDozeState == Display.STATE_OFF) return
        schedulePeriodicAlarm(intervalMs)
    }

    private fun schedulePeriodicAlarm(intervalMs: Long) {
        cancelPeriodicAlarm()
        if (fullAodControllers.isEmpty() && !isDreamingFullAod) return
        val manager = alarmManager
        if (manager != null) {
            try {
                val triggerAt = SystemClock.elapsedRealtime() + intervalMs
                manager.setExact(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    TAG,
                    periodicAlarmListener,
                    mainHandler,
                )
                periodicScheduled = true
                return
            } catch (error: Throwable) {
                HookLogger.w(TAG, "AlarmManager.setExact 失败，回退 Handler 定时: ${error.message}")
            }
        }
        val runnable = Runnable {
            fallbackPeriodicRunnable = null
            onPeriodicTick()
        }
        fallbackPeriodicRunnable = runnable
        mainHandler.postDelayed(runnable, intervalMs)
    }

    private fun cancelPeriodicAlarm() {
        if (periodicScheduled) {
            try {
                alarmManager?.cancel(periodicAlarmListener)
            } catch (_: Throwable) {}
            periodicScheduled = false
        }
        fallbackPeriodicRunnable?.let(mainHandler::removeCallbacks)
        fallbackPeriodicRunnable = null
    }

    /**
     * 定时/分钟模式下的单次脉冲刷新：
     * 1. 若屏幕当前处于 `STATE_DOZE_SUSPEND`，短促切到 `STATE_DOZE` 让 SurfaceFlinger 提交新帧；
     * 2. 注册媒体进度监听触发一次原生进度计算与重绘；
     * 3. `PULSE_DURATION_MS` 后自动注销监听并恢复 `STATE_DOZE_SUSPEND`（若用户期间亮屏或彻底息屏则不覆盖）。
     */
    private fun triggerPulseRefresh(wakeDisplayToDoze: Boolean) {
        cancelPulseEnd()
        val service = activeDozeServiceRef?.get()
        var switchedToDoze = false
        if (wakeDisplayToDoze && service != null && isDreamingFullAod) {
            switchedToDoze = setDozeScreenStateBypass(service, Display.STATE_DOZE)
        }
        val controllers = fullAodControllers.toList()
        controllers.forEach(::registerConsumer)
        val endTask = Runnable {
            pendingPulseEndRunnable = null
            val currentState = queryDefaultDisplayState()
            if (currentState != Display.STATE_ON) {
                fullAodControllers.toList().forEach(::forceUnregisterConsumer)
            }
            if (switchedToDoze &&
                isDreamingFullAod &&
                lastSystemRequestedDozeState == Display.STATE_DOZE_SUSPEND &&
                currentState != Display.STATE_ON &&
                currentState != Display.STATE_OFF
            ) {
                activeDozeServiceRef?.get()?.let { s ->
                    setDozeScreenStateBypass(s, Display.STATE_DOZE_SUSPEND)
                }
            }
        }
        pendingPulseEndRunnable = endTask
        mainHandler.postDelayed(endTask, PULSE_DURATION_MS)
    }

    private fun cancelPulseEnd() {
        pendingPulseEndRunnable?.let(mainHandler::removeCallbacks)
        pendingPulseEndRunnable = null
    }

    private fun setDozeScreenStateBypass(service: DreamService, state: Int): Boolean {
        val method = resolvedApi?.setDozeScreenStateSingleArgMethod ?: return false
        bypassDozeStateGuard.set(true)
        return try {
            method.invoke(service, state)
            true
        } catch (error: Throwable) {
            HookLogger.w(TAG, "切换 Doze 屏幕状态($state)失败: ${error.message}")
            false
        } finally {
            bypassDozeStateGuard.set(false)
        }
    }

    private fun registerConsumer(controller: Any) {
        val api = resolvedApi ?: return
        val registerMethod = api.registerMethod ?: return
        if (api.getHolder(controller) == null) return
        val owner = api.getProgressOwner(controller) ?: return
        try {
            registerMethod.invoke(owner, controller)
        } catch (error: Throwable) {
            HookLogger.w(TAG, "Full AOD 注册进度监听失败: ${error.message}")
        }
    }

    private fun forceUnregisterConsumer(controller: Any) {
        val api = resolvedApi ?: return
        val unregisterMethod = api.unregisterMethod ?: return
        val owner = api.getProgressOwner(controller) ?: return
        bypassUnregisterGuard.set(true)
        try {
            unregisterMethod.invoke(owner, controller)
        } catch (error: Throwable) {
            HookLogger.w(TAG, "Full AOD 注销进度监听失败: ${error.message}")
        } finally {
            bypassUnregisterGuard.set(false)
        }
    }

    private fun shouldKeepRegisteredInFullAod(consumer: Any?): Boolean {
        if (consumer == null) return false
        if (bypassUnregisterGuard.get() == true) return false
        if (MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate !=
            RootConstants.AOD_REFRESH_RATE_REALTIME
        ) {
            return false
        }
        if (consumer !in fullAodControllers) return false
        val api = resolvedApi ?: return false
        if (api.getHolder(consumer) == null) return false
        val state = queryDefaultDisplayState()
        lastDisplayState = state
        return isAodActiveScreen(state) && lastSystemRequestedDozeState != Display.STATE_OFF
    }

    private fun isFullAodSettingEnabled(context: Context): Boolean {
        return try {
            val cr = context.contentResolver
            Settings.Secure.getInt(cr, "doze_always_on", 0) == 1 &&
                Settings.Secure.getInt(cr, "full_screen_aod_on", 0) == 1
        } catch (_: Throwable) {
            fullAodControllers.isNotEmpty()
        }
    }

    private fun ensureSystemServices(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (alarmManager == null) {
            alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        }
        if (displayListenerRegistered) return
        val manager = displayManager
            ?: (appCtx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)
                ?.also { displayManager = it }
            ?: return
        try {
            manager.registerDisplayListener(displayListener, mainHandler)
            displayListenerRegistered = true
        } catch (error: Throwable) {
            HookLogger.w(TAG, "注册 DisplayListener 失败: ${error.message}")
        }
    }

    private fun unregisterDisplayListenerIfIdle() {
        if (!displayListenerRegistered || fullAodControllers.isNotEmpty() || isDreamingFullAod) return
        val manager = displayManager ?: return
        try {
            manager.unregisterDisplayListener(displayListener)
        } catch (_: Throwable) {}
        displayListenerRegistered = false
        lastDisplayState = Display.STATE_UNKNOWN
    }

    private fun queryDefaultDisplayState(): Int {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        return display?.state ?: Display.STATE_UNKNOWN
    }

    /** 仅当明确处于 `Display.STATE_OFF` 时视为彻底息屏；进入 AOD 过渡帧（STATE_ON）及 DOZE/DOZE_SUSPEND 均视为可见。 */
    private fun isAodActiveScreen(displayState: Int): Boolean =
        displayState != Display.STATE_OFF

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }

    private class DozeScreenStateHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            if (bypassDozeStateGuard.get() == true) {
                return chain.proceed()
            }
            val service = chain.thisObject as? DreamService ?: return chain.proceed()
            val requestedState = chain.args.firstOrNull() as? Int ?: return chain.proceed()
            val mode = MediaCardRuntimeConfig.current.alwaysOnDisplay.refreshRate
            if (mode == RootConstants.AOD_REFRESH_RATE_DEFAULT) {
                return chain.proceed()
            }

            activeDozeServiceRef = WeakReference(service)
            lastSystemRequestedDozeState = requestedState

            if (requestedState == Display.STATE_OFF) {
                // 彻底息屏：绝不拦截，立即停止所有闹钟与轮询
                isDreamingFullAod = false
                runOnMain { stopAllForScreenOff() }
                return chain.proceed()
            }

            val fullAodOn = fullAodControllers.isNotEmpty() || isFullAodSettingEnabled(service)
            if (!fullAodOn) {
                return chain.proceed()
            }

            if (requestedState == Display.STATE_DOZE || requestedState == Display.STATE_DOZE_SUSPEND) {
                isDreamingFullAod = true
                runOnMain { ensureSystemServices(service) }
            }

            if (requestedState == Display.STATE_DOZE_SUSPEND) {
                if (mode == RootConstants.AOD_REFRESH_RATE_REALTIME) {
                    // 实时刷新：阻止系统进入 DOZE_SUSPEND 挂起冻结画面，保持在 STATE_DOZE 持续渲染
                    val newArgs = chain.args.toTypedArray()
                    newArgs[0] = Display.STATE_DOZE
                    runOnMain {
                        fullAodControllers.toList().forEach(::registerConsumer)
                    }
                    return chain.proceed(newArgs)
                }
                if (mode == RootConstants.AOD_REFRESH_RATE_30S || mode == RootConstants.AOD_REFRESH_RATE_10S) {
                    runOnMain { schedulePeriodicAlarmIfNeeded() }
                }
            }
            return chain.proceed()
        }
    }

    private class DreamingStoppedHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            isDreamingFullAod = false
            lastSystemRequestedDozeState = Display.STATE_UNKNOWN
            activeDozeServiceRef = null
            runOnMain {
                cancelPeriodicAlarm()
                cancelPulseEnd()
                unregisterDisplayListenerIfIdle()
            }
            return chain.proceed()
        }
    }

    private class KeepRegisteredHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val consumer = chain.args.firstOrNull()
            if (shouldKeepRegisteredInFullAod(consumer)) {
                return null
            }
            return chain.proceed()
        }
    }

    private class MinuteTickHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            onMinuteTick()
            return result
        }
    }

    private class RefreshApi(
        private val contextField: Field?,
        private val holderField: Field?,
        private val progressOwnerField: Field?,
        val registerMethod: Method?,
        val unregisterMethod: Method?,
        val scheduleTimeTickMethod: Method?,
        val setDozeScreenStateMethods: List<Method>,
        val setDozeScreenStateSingleArgMethod: Method?,
        val onDreamingStoppedMethod: Method?,
    ) {
        fun getContext(controller: Any): Context? =
            contextField?.let { runCatching { it.get(controller) as? Context }.getOrNull() }

        fun getHolder(controller: Any): Any? =
            holderField?.let { runCatching { it.get(controller) }.getOrNull() }

        fun getProgressOwner(controller: Any): Any? =
            progressOwnerField?.let { runCatching { it.get(controller) }.getOrNull() }
    }

    private fun resolveApi(classLoader: ClassLoader): RefreshApi? {
        resolvedApi?.let { return it }
        return runCatching {
            val setDozeMethods = DreamService::class.java.declaredMethods.filter { m ->
                m.name == "setDozeScreenState" &&
                    m.parameterCount >= 1 &&
                    m.parameterTypes[0] == Int::class.javaPrimitiveType
            }.onEach { it.isAccessible = true }
            if (setDozeMethods.isEmpty()) return null
            val singleArgSetDoze = setDozeMethods.firstOrNull { it.parameterCount == 1 }

            val onDreamingStoppedMethod = runCatching {
                classLoader.loadClass(MIUI_DOZE_SERVICE_CLASS)
                    .getDeclaredMethod("onDreamingStopped")
                    .apply { isAccessible = true }
            }.getOrNull()

            val viewControllerClass = runCatching {
                classLoader.loadClass(NotificationMediaHostClasses.VIEW_CONTROLLER)
            }.getOrNull()
            val progressOwnerClass = runCatching {
                classLoader.loadClass(PROGRESS_OWNER_CLASS)
            }.getOrNull()

            val contextField = viewControllerClass?.let { findField(it, "context") }
            val holderField = viewControllerClass?.let { findField(it, "holder") }
            val progressOwnerField = viewControllerClass?.let { findField(it, "seekBarProgressOwner") }
            val registerMethod = progressOwnerClass?.declaredMethods?.firstOrNull {
                it.name == "register" && it.parameterCount == 1
            }?.apply { isAccessible = true }
            val unregisterMethod = progressOwnerClass?.declaredMethods?.firstOrNull {
                it.name == "unregister" && it.parameterCount == 1
            }?.apply { isAccessible = true }

            val scheduleTimeTickMethod = runCatching {
                classLoader.loadClass(FULL_AOD_MANAGER_CLASS)
                    .getDeclaredMethod("scheduleTimeTick")
                    .apply { isAccessible = true }
            }.getOrNull()

            RefreshApi(
                contextField = contextField,
                holderField = holderField,
                progressOwnerField = progressOwnerField,
                registerMethod = registerMethod,
                unregisterMethod = unregisterMethod,
                scheduleTimeTickMethod = scheduleTimeTickMethod,
                setDozeScreenStateMethods = setDozeMethods,
                setDozeScreenStateSingleArgMethod = singleArgSetDoze,
                onDreamingStoppedMethod = onDreamingStoppedMethod,
            ).also { resolvedApi = it }
        }.getOrNull()
    }

    private fun findField(type: Class<*>, name: String): Field? {
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            runCatching {
                current.getDeclaredField(name).apply { isAccessible = true }
            }.getOrNull()?.let { return it }
            current = current.superclass
        }
        return null
    }
}
