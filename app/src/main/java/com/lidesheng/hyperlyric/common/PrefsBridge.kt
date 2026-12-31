// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common

import android.content.Context
import android.content.SharedPreferences
import com.lidesheng.hyperlyric.root.RootApplication

object PrefsBridge {
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getPrefs(): SharedPreferences {
        return prefs ?: throw IllegalStateException("PrefsBridge not initialized. Call init() first.")
    }

    fun getBoolean(key: String, default: Boolean): Boolean = getPrefs().getBoolean(key, default)
    fun getInt(key: String, default: Int): Int = getPrefs().getInt(key, default)
    fun getString(key: String, default: String? = null): String? = getPrefs().getString(key, default)
    fun getLong(key: String, default: Long): Long = getPrefs().getLong(key, default)
    fun getFloat(key: String, default: Float): Float = getFloatCompat(getPrefs(), key, default)
    fun getStringSet(key: String, default: Set<String>? = null): Set<String>? = getPrefs().getStringSet(key, default)

    fun putBoolean(key: String, value: Boolean) {
        val preferences = getPrefs()
        preferences.edit().putBoolean(key, value).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, value)
    }

    fun putInt(key: String, value: Int) {
        getPrefs().edit().putInt(key, value).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, value)
    }

    fun putString(key: String, value: String?) {
        getPrefs().edit().putString(key, value).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, value)
    }

    fun putLong(key: String, value: Long) {
        getPrefs().edit().putLong(key, value).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, value)
    }

    fun putFloat(key: String, value: Float) {
        val normalized = FloatPreferencePolicy.normalizeStoredFloat(key, value) ?: value
        getPrefs().edit().putFloat(key, normalized).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, normalized)
    }

    fun putStringSet(key: String, value: Set<String>?) {
        getPrefs().edit().putStringSet(key, value).apply()
        RootApplication.syncPreference(UIConstants.PREF_NAME, key, value)
    }

    fun syncAllToRemote() {
        RootApplication.syncAllPreferences()
    }
}
