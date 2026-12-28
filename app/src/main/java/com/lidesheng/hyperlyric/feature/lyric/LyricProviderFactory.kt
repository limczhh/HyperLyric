package com.lidesheng.hyperlyric.feature.lyric

import android.content.Context

object LyricProviderFactory {
    fun create(context: Context): ILyricProvider {
        return LyricProviderImpl(context)
    }
}
