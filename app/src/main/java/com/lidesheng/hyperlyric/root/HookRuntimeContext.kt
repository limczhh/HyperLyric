// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root

import android.content.SharedPreferences
import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Executable

/**
 * Bridge implemented by `hook.HookRuntimeRegistry` and injected by `hook.HookEntry` at module
 * load / hot-reload time so `root/` never imports `hook/`.
 */
internal interface ManagedHookBridge {
    fun install(
        module: XposedModule,
        executable: Executable,
        capability: String,
        hooker: Hooker,
        deoptimize: Boolean = true,
    ): HookHandle

    fun forget(module: XposedModule, handle: HookHandle)
}

/**
 * Runtime facade populated by `hook.HookEntry` on load / hot-reload.
 * Provides preferences, module handle, and managed hook delegation to `root/` without
 * introducing reverse imports back to `hook/`.
 */
internal object HookRuntimeContext {
    @Volatile
    var module: XposedModule? = null
        private set

    @Volatile
    private var prefsProvider: (() -> SharedPreferences)? = null

    @Volatile
    private var hookBridge: ManagedHookBridge? = null

    val prefs: SharedPreferences?
        get() = prefsProvider?.invoke()

    fun attach(
        module: XposedModule,
        prefsProvider: () -> SharedPreferences,
        hookBridge: ManagedHookBridge,
    ) {
        this.module = module
        this.prefsProvider = prefsProvider
        this.hookBridge = hookBridge
    }

    internal fun setPrefsProviderForTest(provider: (() -> SharedPreferences)?) {
        this.prefsProvider = provider
    }

    fun installHook(
        module: XposedModule,
        executable: Executable,
        capability: String,
        hooker: Hooker,
        deoptimize: Boolean = true,
    ): HookHandle {
        val bridge = checkNotNull(hookBridge) {
            "HookRuntimeContext.hookBridge is not attached"
        }
        return bridge.install(
            module = module,
            executable = executable,
            capability = capability,
            hooker = hooker,
            deoptimize = deoptimize,
        )
    }

    fun forgetHook(module: XposedModule, handle: HookHandle) {
        hookBridge?.forget(module, handle)
    }
}

internal fun XposedModule.managedHook(
    executable: Executable,
    capability: String,
    hooker: Hooker,
    deoptimize: Boolean = true,
): HookHandle = HookRuntimeContext.installHook(
    module = this,
    executable = executable,
    capability = capability,
    hooker = hooker,
    deoptimize = deoptimize,
)
