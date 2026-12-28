package com.lidesheng.hyperlyric.feature.source

import com.lidesheng.hyperlyric.feature.lyric.LrcLine
import com.lidesheng.hyperlyric.feature.media.SyncData

interface ServiceLyricSource {
    val id: String
    val displayName: String
    
    /**
     * 根据当前的媒体状态获取并解析滚动歌词行列表。
     * 如果不支持或者没有获取到，返回 null。
     */
    suspend fun getLyrics(data: SyncData): List<LrcLine>?
}
