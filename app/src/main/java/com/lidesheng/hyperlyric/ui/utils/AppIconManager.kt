// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.lidesheng.hyperlyric.BuildConfig
import com.lidesheng.hyperlyric.common.UIConstants

object AppIconManager {
    const val ICON_CLASSIC = 0
    const val ICON_V2 = 1

    private val allCombos = listOf(
        ICON_CLASSIC to false,
        ICON_CLASSIC to true,
        ICON_V2 to false,
        ICON_V2 to true,
    )

    private fun aliasName(icon: Int, monet: Boolean): String = when {
        icon == ICON_V2 && monet -> "${BuildConfig.APPLICATION_ID}.launcher_v2_monet"
        icon == ICON_V2 -> "${BuildConfig.APPLICATION_ID}.launcher_v2"
        monet -> "${BuildConfig.APPLICATION_ID}.launcher_monet"
        else -> "${BuildConfig.APPLICATION_ID}.launcher"
    }

    private fun component(context: Context, icon: Int, monet: Boolean) =
        ComponentName(context, aliasName(icon, monet))

    fun selectedIcon(context: Context): Int {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(UIConstants.KEY_APP_ICON, UIConstants.DEFAULT_APP_ICON)
    }

    fun isMonetEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(UIConstants.KEY_APP_ICON_MONET, UIConstants.DEFAULT_APP_ICON_MONET)
    }

    fun isHidden(context: Context): Boolean {
        val pm = context.packageManager
        return allCombos.all { (icon, monet) ->
            pm.getComponentEnabledSetting(component(context, icon, monet)) ==
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    }

    fun selectIcon(context: Context, icon: Int) {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(UIConstants.KEY_APP_ICON, icon).apply()
        if (isHidden(context)) return
        applySelection(context, icon, isMonetEnabled(context))
    }

    fun setMonetEnabled(context: Context, monet: Boolean) {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(UIConstants.KEY_APP_ICON_MONET, monet).apply()
        if (isHidden(context)) return
        applySelection(context, selectedIcon(context), monet)
    }

    fun setHidden(context: Context, hidden: Boolean) {
        val pm = context.packageManager
        if (hidden) {
            allCombos.forEach { (icon, monet) ->
                pm.setComponentEnabledSetting(
                    component(context, icon, monet),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } else {
            applySelection(context, selectedIcon(context), isMonetEnabled(context))
        }
    }

    private fun applySelection(context: Context, targetIcon: Int, targetMonet: Boolean) {
        val pm = context.packageManager
        allCombos.forEach { (icon, monet) ->
            val state = if (icon == targetIcon && monet == targetMonet) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                component(context, icon, monet),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
