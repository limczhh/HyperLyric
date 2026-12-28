package com.lidesheng.hyperlyric.feature.source

import com.lidesheng.hyperlyric.feature.lyric.LrcLine
import com.lidesheng.hyperlyric.feature.media.SyncData
import com.lidesheng.hyperlyric.feature.lyric.ILyricProvider
import com.lidesheng.hyperlyric.feature.lyric.LyricSearchParams

class OnlineLyricSource(private val lyricProvider: ILyricProvider) : ServiceLyricSource {
    override val id = "online"
    override val displayName = "Online"

    override suspend fun getLyrics(data: SyncData): List<LrcLine>? {
        return try {
            lyricProvider.fetchLyrics(
                LyricSearchParams(
                    title = data.identityTitle,
                    artist = data.identityArtist,
                    album = data.identityAlbum,
                    packageName = data.currentPackageName,
                    duration = data.duration
                )
            )
        } catch (_: Exception) {
            null
        }
    }
}
