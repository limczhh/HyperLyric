// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.notification.aod

import android.view.View
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker

/** Prevents the Full AOD transition from temporarily compressing a media card. */
internal class NotificationMediaFullAodAnimatedHeightHook(
    private val keepExpanded: () -> Boolean
) : Hooker {
    override fun intercept(chain: Chain): Any? {
        val requestedHeight = chain.args.firstOrNull() as? Int
            ?: return chain.proceed()
        // NotifiFullAodController uses 0 as the completion/reset sentinel.
        // It must reach MiuiMediaHeaderView.setAnimateHeight(0), otherwise
        // mAnimateHeight remains pinned to the expanded resource height and
        // the next layout/style pass starts with a stale parent height.
        if (requestedHeight == 0 || !keepExpanded()) return chain.proceed()

        val mediaHeader = chain.thisObject as? View ?: return chain.proceed()
        val expandedHeight = mediaHeader.expandedMediaHeightOrNull() ?: return chain.proceed()
        return chain.proceed(arrayOf<Any?>(expandedHeight))
    }

    @Suppress("DiscouragedApi")
    private fun View.expandedMediaHeightOrNull(): Int? {
        MediaCardContainerLayoutEngine.notificationCustomHeightPx(context, inFullAod = true)?.let { return it }
        val resourceId = resources.getIdentifier(
            "qs_media_session_height_expanded",
            "dimen",
            context.packageName
        )
        return resourceId.takeIf { it != 0 }?.let(resources::getDimensionPixelSize)
    }
}
