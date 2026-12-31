// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard

import android.widget.ImageView
import com.lidesheng.hyperlyric.root.utils.CoverRotationController

internal object MediaCoverRotationController {
    private val delegate = CoverRotationController()

    fun attach(
        view: ImageView,
        playbackActive: Boolean,
        deferStartMs: Long = 0L,
        groupKey: Any? = null
    ) {
        delegate.attach(view, playbackActive, deferStartMs, groupKey)
    }

    fun detach(view: ImageView) {
        delegate.detach(view)
    }

    fun cleanup() {
        delegate.cleanup()
    }
}
