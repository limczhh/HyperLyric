// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.source

interface LyricSource {
    val id: String
    val displayName: String
    fun start(sink: LyricSink)
    fun stop()
    fun isAvailable(): Boolean
}
