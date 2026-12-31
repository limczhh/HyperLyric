// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.whitelist

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule

object UnlockFocusWhitelist {
    private const val TAG = "UnlockFocusWhitelist"
    private const val TARGET_CLASS = "miui.systemui.notification.NotificationSettingsManager"
    private const val AUTH_CALLBACK_CLASS =
        $$"miui.systemui.notification.auth.AuthManager$AuthServiceCallback$onAuthResult$1"
    private const val PLUGIN_INSTANCE_CLASS = "com.android.systemui.shared.plugins.PluginInstance"

    internal lateinit var module: XposedModule
    private val hookedClassLoaders =
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<ClassLoader, Boolean>())
    private val whitelistHandles = mutableListOf<HookHandle>()
    private val knownClassLoaders = mutableSetOf<ClassLoader>()
    private var prefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun hook(xposedModule: XposedModule, defaultClassLoader: ClassLoader) {
        module = xposedModule
        val prefs = HookRuntimeContext.prefs ?: return
        val prefKey = RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST

        prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == prefKey) {
                val enabled =
                    prefs.getBoolean(prefKey, RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST)
                if (enabled) {
                    hookAllKnownClassLoaders()
                } else {
                    unhookWhitelist()
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)

        // Install before Plugin.onCreate()/listener callbacks can cache a whitelist result.
        runCatching {
            val factoryClass = defaultClassLoader.loadClass("$PLUGIN_INSTANCE_CLASS\$PluginFactory")
            factoryClass.declaredMethods.firstOrNull { method ->
                method.name == "createPluginContext" &&
                    Context::class.java.isAssignableFrom(method.returnType)
            }?.let { method ->
                method.isAccessible = true
                module.managedHook(
                    executable = method,
                    capability = "unlock.focus.plugin_context",
                    hooker = PluginContextHooker(),
                )
                HookLogger.d(TAG, "插件 Context 创建 Hook 已安装")
            }
        }.onFailure { error ->
            if (error !is ClassNotFoundException) {
                HookLogger.w(TAG, "安装插件 Context 创建 Hook 失败，使用插件加载回调", error)
            }
        }

        // PluginInstance 拦截器始终安装（检测动态加载的插件）
        runCatching {
            val pluginInstanceClass = defaultClassLoader.loadClass(PLUGIN_INSTANCE_CLASS)
            val method = pluginInstanceClass.declaredMethods.find { it.name == "loadPlugin" }
            if (method != null) {
                module.managedHook(
                    executable = method,
                    capability = "unlock.focus.plugin_load",
                    hooker = PluginLoadHooker(),
                )
            } else {
                HookLogger.w(TAG, "未找到 PluginInstance.loadPlugin")
            }
        }.onFailure { e ->
            if (e is ClassNotFoundException) {
                HookLogger.w(TAG, "$PLUGIN_INSTANCE_CLASS 未找到")
            } else {
                HookLogger.e(TAG, "安装插件加载 Hook 失败", e)
            }
        }

        if (prefs.getBoolean(prefKey, RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST)) {
            doHookInClassLoader(defaultClassLoader)
        } else {
            hookedClassLoaders.add(defaultClassLoader)
            knownClassLoaders.add(defaultClassLoader)
        }
    }

    internal fun doHookInClassLoader(cl: ClassLoader?) {
        if (cl == null || !hookedClassLoaders.add(cl)) return
        knownClassLoaders.add(cl)

        val prefs = HookRuntimeContext.prefs ?: return
        val enabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_REMOVE_FOCUS_WHITELIST,
            RootConstants.DEFAULT_HOOK_REMOVE_FOCUS_WHITELIST
        )
        if (!enabled) return

        installWhitelistHooks(cl)
    }

    /** Release only the preference callback; API 102 will hand the hook handles to the next gen. */
    fun prepareForHotReload(): Boolean {
        if (!::module.isInitialized) return true
        val listener = prefsListener
        if (listener != null) {
            val unregistered = runCatching {
                HookRuntimeContext.prefs
                    ?.unregisterOnSharedPreferenceChangeListener(listener)
            }.onFailure { error ->
                HookLogger.e(TAG, "注销焦点白名单偏好监听失败，拒绝热重载", error)
            }.isSuccess
            if (!unregistered) return false
        }
        prefsListener = null
        // Keep the old handle/class-loader indexes until the handoff is accepted.  If the
        // callback declines the reload later, hook() can restore only the listener; clearing these
        // indexes would make that recovery install a second copy of every old hook.
        return true
    }

    private fun installWhitelistHooks(cl: ClassLoader) {
        // Hook NotificationSettingsManager (canShowFocus, canCustomFocus)
        runCatching {
            val targetClass = cl.loadClass(TARGET_CLASS)
            val methods = targetClass.declaredMethods.filter {
                it.name == "canShowFocus" || it.name == "canCustomFocus"
            }

            if (methods.isNotEmpty()) {
                methods.forEach { method ->
                    val handle = module.managedHook(
                        executable = method,
                        capability = "unlock.focus.${method.name}",
                        hooker = ReturnTrueHooker(),
                    )
                    whitelistHandles.add(handle)
                }
                HookLogger.d(
                    TAG,
                    "焦点通知白名单 Hook 已安装: methods=${methods.joinToString { it.name }}"
                )
            }
        }.onFailure { e ->
            if (e !is ClassNotFoundException) {
                HookLogger.e(TAG, "注入焦点通知白名单失败: classLoader=$cl", e)
            }
        }

        // Hook AuthCallback (invokeSuspend)
        runCatching {
            val authClass = cl.loadClass(AUTH_CALLBACK_CLASS)
            val method = authClass.declaredMethods.find { it.name == "invokeSuspend" }

            if (method != null) {
                val handle = module.managedHook(
                    executable = method,
                    capability = "unlock.focus.auth_result",
                    hooker = AuthResultHooker(),
                )
                whitelistHandles.add(handle)
                HookLogger.d(TAG, "焦点通知授权 Hook 已安装")
            }
        }.onFailure { e ->
            if (e !is ClassNotFoundException) {
                HookLogger.e(TAG, "注入焦点通知授权失败: classLoader=$cl", e)
            }
        }
    }

    private fun hookAllKnownClassLoaders() {
        knownClassLoaders.toList().forEach { cl ->
            installWhitelistHooks(cl)
        }
    }

    private fun unhookWhitelist() {
        whitelistHandles.forEach { handle ->
            handle.unhook()
            HookRuntimeContext.forgetHook(module, handle)
        }
        whitelistHandles.clear()
        HookLogger.d(TAG, "焦点通知白名单 Hook 已移除")
    }

    private fun installPluginContextHooks(context: Context) {
        runCatching { UnlockIslandWhitelist.doHookInClassLoader(context.classLoader) }
            .onFailure { HookLogger.w(TAG, "安装插件下拉小窗白名单 Hook 失败", it) }
        runCatching { doHookInClassLoader(context.classLoader) }
            .onFailure { HookLogger.w(TAG, "安装插件焦点白名单 Hook 失败", it) }
    }

    class PluginContextHooker : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            (result as? Context)?.let(::installPluginContextHooks)
            return result
        }
    }

    class PluginLoadHooker : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            runCatching {
                val instance = chain.thisObject ?: return result
                val context = PluginContextResolver.resolve(instance)
                if (context != null) {
                    installPluginContextHooks(context)
                } else {
                    HookLogger.w(TAG, "插件加载回调未找到插件 Context: class=${instance.javaClass.name}")
                }
            }.onFailure { HookLogger.w(TAG, "处理插件加载回调失败", it) }
            return result
        }
    }

    class ReturnTrueHooker : Hooker {
        override fun intercept(chain: Chain): Any {
            // hook 存在即代表功能开启，无需读取偏好
            return true
        }
    }

    class AuthResultHooker : Hooker {
        override fun intercept(chain: Chain): Any? {
            // hook 存在即代表功能开启，直接执行注入逻辑
            try {
                val thisObj = chain.thisObject
                thisObj.javaClass.declaredFields.forEach { f ->
                    if (f.name.contains("authBundle")) {
                        f.isAccessible = true
                        (f.get(thisObj) as? Bundle)?.putInt("result_code", 0)
                    }
                }
            } catch (_: Throwable) {}
            return chain.proceed()
        }
    }
}
