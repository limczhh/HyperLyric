package com.lidesheng.hyperlyric.hook

import android.app.Application
import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.hook.HookEntry
import com.lidesheng.hyperlyric.root.bridge.LyriconCentralHost
import com.lidesheng.hyperlyric.root.utils.HookLogger

internal object SystemUiEnhancementGate {
    private const val TAG = "SystemUiEnhancementGate"

    fun isEnabled(): Boolean = isLyricEnabled()

    fun isLyricEnabled(): Boolean {
        val entry = HookEntry.instance ?: return false
        return isLyricEnabled(entry.prefs)
    }

    fun isLyricEnabled(prefs: SharedPreferences): Boolean {
        return runCatching {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_ENABLE,
                RootConstants.DEFAULT_HOOK_ENABLE
            )
        }.getOrDefault(false)
    }

    fun isBuiltinLyriconCentralDisabled(prefs: SharedPreferences): Boolean {
        return runCatching {
            prefs.getBoolean(
                RootConstants.KEY_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL,
                RootConstants.DEFAULT_HOOK_DISABLE_BUILTIN_LYRICON_CENTRAL
            )
        }.getOrDefault(false)
    }

    fun applyBuiltinLyriconCentralPolicy(
        app: Application?,
        prefs: SharedPreferences,
        hotReload: Boolean
    ) {
        if (!isLyricEnabled(prefs)) {
            LyriconCentralHost.cancelPending()
            return
        }
        if (isBuiltinLyriconCentralDisabled(prefs)) {
            LyriconCentralHost.cancelPending()
            HookLogger.i(TAG, "已禁用内置 Lyricon Central")
            return
        }
        if (app != null) {
            LyriconCentralHost.ensureStarted(app, hotReload = hotReload)
        }
    }
}
