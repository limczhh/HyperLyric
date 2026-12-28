package com.lidesheng.hyperlyric.feature.source

import android.content.Context
import com.lidesheng.hyperlyric.feature.lyric.LyricProviderFactory

class ServiceSourceManager(private val context: Context) {

    private val lyricProvider by lazy { LyricProviderFactory.create(context) }
    private val onlineSource by lazy { OnlineLyricSource(lyricProvider) }

    fun getSource(@Suppress("UNUSED_PARAMETER") sourceId: Int): ServiceLyricSource = onlineSource
}
