// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.shared

import android.view.ViewGroup

internal object MediaFlowOverlayLayout {
    fun createConstraintFill(source: ViewGroup.LayoutParams): ViewGroup.LayoutParams? {
        val sourceClass = source.javaClass
        return runCatching {
            val intType = Int::class.javaPrimitiveType ?: error("No primitive int type")
            val params = sourceClass.getDeclaredConstructor(intType, intType)
                .apply { isAccessible = true }
                .newInstance(0, 0) as ViewGroup.LayoutParams
            listOf("leftToLeft", "topToTop", "rightToRight", "bottomToBottom")
                .forEach { fieldName ->
                    sourceClass.getDeclaredField(fieldName).apply {
                        isAccessible = true
                        setInt(params, 0)
                    }
                }
            params
        }.getOrNull()
    }

    fun copyForOverlay(source: ViewGroup.LayoutParams): ViewGroup.LayoutParams? {
        val sourceClass = source.javaClass
        return runCatching {
            sourceClass.getDeclaredConstructor(sourceClass).apply { isAccessible = true }
                .newInstance(source) as ViewGroup.LayoutParams
        }.recoverCatching {
            sourceClass.getDeclaredConstructor(ViewGroup.LayoutParams::class.java)
                .apply { isAccessible = true }
                .newInstance(source) as ViewGroup.LayoutParams
        }.recoverCatching {
            val intType = Int::class.javaPrimitiveType ?: error("No primitive int type")
            sourceClass.getDeclaredConstructor(intType, intType).apply { isAccessible = true }
                .newInstance(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ) as ViewGroup.LayoutParams
        }.getOrNull()
    }
}
