// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.utils

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import com.lidesheng.hyperlyric.common.UIConstants

object AppUtils {
    fun clearLegacyPlatformLocale(context: Context) {
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
        if (!localeManager.applicationLocales.isEmpty) {
            localeManager.applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    @JvmStatic
    fun initPredictiveBackGesture(application: Application) {
        val prefs =
            application.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val enablePredictiveBack = prefs.getBoolean(
            UIConstants.KEY_PREDICTIVE_BACK_GESTURE,
            UIConstants.DEFAULT_PREDICTIVE_BACK_GESTURE
        )
        applyPredictiveBackGesture(application, enablePredictiveBack)
    }

    @JvmStatic
    fun applyPredictiveBackGesture(context: Context, enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions(
                    "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"
                )
                val method = android.content.pm.ApplicationInfo::class.java.getDeclaredMethod(
                    "setEnableOnBackInvokedCallback",
                    Boolean::class.javaPrimitiveType
                )
                method.isAccessible = true
                method.invoke(context.applicationContext.applicationInfo, enabled)
                if (context.applicationInfo !== context.applicationContext.applicationInfo) {
                    method.invoke(context.applicationInfo, enabled)
                }
            } catch (_: Throwable) {}
        }
    }
}
