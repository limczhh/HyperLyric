package com.lidesheng.hyperlyric.feature.source

import android.content.Context
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.feature.lyric.LyricProviderFactory

class ServiceSourceManager(private val context: Context) {

    private val lyricProvider by lazy { LyricProviderFactory.create(context) }

    val metadataSource = MetadataLyricSource()
    private val onlineSource by lazy { OnlineLyricSource(lyricProvider) }

    /**
     * 根据设置的整型 ID 获取歌词源实例（旧值统一归一化）
     */
    fun getSource(sourceId: Int): ServiceLyricSource {
        return when (ServiceConstants.normalizeLyricSource(sourceId)) {
            ServiceConstants.LYRIC_SOURCE_ONLINE -> onlineSource
            else -> metadataSource
        }
    }
}
