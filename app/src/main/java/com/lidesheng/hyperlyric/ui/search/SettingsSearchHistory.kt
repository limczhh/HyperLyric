// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.search

import android.content.SharedPreferences
import androidx.core.content.edit
import com.lidesheng.hyperlyric.common.UIConstants
import org.json.JSONArray

object SettingsSearchHistory {
    private const val MAX_HISTORY_SIZE = 12

    fun load(prefs: SharedPreferences): List<String> {
        val raw = prefs.getString(UIConstants.KEY_SEARCH_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty() && value !in this) {
                        add(value)
                    }
                    if (size >= MAX_HISTORY_SIZE) break
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun record(prefs: SharedPreferences, query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return load(prefs)
        val updated = buildList {
            add(trimmed)
            load(prefs).forEach { item ->
                if (!item.equals(trimmed, ignoreCase = false) && size < MAX_HISTORY_SIZE) {
                    add(item)
                }
            }
        }
        save(prefs, updated)
        return updated
    }

    fun clear(prefs: SharedPreferences): List<String> {
        prefs.edit { remove(UIConstants.KEY_SEARCH_HISTORY) }
        return emptyList()
    }

    private fun save(prefs: SharedPreferences, items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        prefs.edit { putString(UIConstants.KEY_SEARCH_HISTORY, array.toString()) }
    }
}
