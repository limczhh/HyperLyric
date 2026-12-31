// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.notification.background

import java.util.WeakHashMap

internal object MediaBackgroundRendererPool {
    private val lock = Any()
    private val renderers = WeakHashMap<ClassLoader, NotificationMediaBackgroundRenderer>()

    fun get(classLoader: ClassLoader): NotificationMediaBackgroundRenderer {
        return synchronized(lock) {
            renderers.getOrPut(classLoader) {
                NotificationMediaBackgroundRenderer(classLoader)
            }
        }
    }

}
