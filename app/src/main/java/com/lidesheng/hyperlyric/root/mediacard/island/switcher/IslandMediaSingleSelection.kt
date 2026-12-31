// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.island.switcher

/** Browsing belongs to one expansion; the compact island always follows activity order. */
internal class IslandMediaSingleSelection {
    private var expanded = false
    private var browsedKey: String? = null

    val isBrowsing: Boolean get() = browsedKey != null

    fun replaceKey(oldKey: String, key: String) {
        if (browsedKey == oldKey) browsedKey = key
    }

    fun setExpanded(value: Boolean) {
        expanded = value
        if (!value) browsedKey = null
    }

    fun select(key: String) {
        if (expanded) browsedKey = key
    }

    fun selectedKey(orderedKeys: List<String>): String? {
        if (!expanded || browsedKey !in orderedKeys) browsedKey = null
        return browsedKey ?: orderedKeys.firstOrNull()
    }
}
