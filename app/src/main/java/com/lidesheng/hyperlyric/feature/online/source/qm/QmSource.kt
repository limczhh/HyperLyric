// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.online.source.qm


import android.util.Base64
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.feature.online.model.SearchSource
import com.lidesheng.hyperlyric.feature.online.model.SongSearchResult
import com.lidesheng.hyperlyric.feature.online.model.Source
import com.lidesheng.hyperlyric.feature.online.utils.QmCryptoUtils
import com.lidesheng.hyperlyric.lyric.parser.QrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

class QmSource(
    private val api: QmApi
) : SearchSource {
    override val sourceType: Source = Source.QM

    private val comm = mapOf(
        "ct" to "11",
        "cv" to "1003006",
        "v" to "1003006",
        "os_ver" to "15",
        "phonetype" to "24122RKC7C",
        "tmeAppID" to "qqmusiclight",
        "nettype" to "NETWORK_WIFI"
    )

    override suspend fun search(
        keyword: String,
        page: Int,
        separator: String,
        pageSize: Int
    ): List<SongSearchResult> = withContext(Dispatchers.IO) {
        val param = buildJsonObject {
            put("search_id", Random.nextLong(10000000000000000L, 90000000000000000L).toString())
            put("remoteplace", "search.android.keyboard")
            put("query", keyword)
            put("search_type", 0)
            put("num_per_page", pageSize)
            put("page_num", page)
            put("highlight", 0)
            put("nqc_flag", 0)
            put("page_id", 1)
            put("grp", 1)
        }

        val reqBody = QmRequestBody(
            comm = comm,
            req0 = QmRequestModule(
                method = "DoSearchForQQMusicLite",
                module = "music.search.SearchCgiService",
                param = param
            )
        )

        try {
            val resp = api.searchSong(reqBody)
            val songs = resp.req0.data?.body?.songs ?: emptyList()

            songs.map { item ->
                val singerList = item.singer.map { it.name }
                val picUrl = if (item.album.name.isNotEmpty()) {
                    "https://y.gtimg.cn/music/photo_new/T002R800x800M000${item.album.mid}.jpg"
                } else {
                    ""
                }
                SongSearchResult(
                    id = item.id,
                    title = item.title,
                    artist = singerList.joinToString(separator),
                    album = item.album.name,
                    duration = item.interval * 1000L,
                    source = Source.QM,
                    date = item.timePublic ?: "",
                    trackerNumber = item.trackerNumber,
                    picUrl = picUrl
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun getLyrics(song: SongSearchResult): List<RichLyricLine>? =
        withContext(Dispatchers.IO) {
            if (song.id == "0") return@withContext null

            val param = buildJsonObject {
                put("songID", song.id.toLong())
                put("songName", Base64.encodeToString(song.title.toByteArray(), Base64.NO_WRAP))
                put("albumName", Base64.encodeToString(song.album.toByteArray(), Base64.NO_WRAP))
                put("singerName", Base64.encodeToString(song.artist.toByteArray(), Base64.NO_WRAP))
                put("crypt", 1)
                put("qrc", 1)
                put("trans", 1)
                put("roma", 1)
                put("cv", 2111)
                put("ct", 19)
                put("lrc_t", 0)
                put("qrc_t", 0)
                put("roma_t", 0)
                put("trans_t", 0)
                put("type", 0)
                put("interval", song.duration / 1000)
            }

            val reqBody = QmRequestBody(
                comm = comm,
                req0 = QmRequestModule(
                    method = "GetPlayLyricInfo",
                    module = "music.musichallSong.PlayLyricInfo",
                    param = param
                )
            )

            try {
                val resp = api.getLyrics(reqBody)
                val data = resp.req0.data ?: return@withContext null

                val (qrcText, transText, romaText) = withContext(Dispatchers.Default) {
                    val qrc = if (data.lyric.isNotEmpty()) QmCryptoUtils.decryptQrc(data.lyric) else ""
                    val trans = if (data.trans.isNotEmpty()) QmCryptoUtils.decryptQrc(data.trans) else null
                    val roma = if (data.roma.isNotEmpty()) QmCryptoUtils.decryptQrc(data.roma) else null
                    Triple(qrc, trans, roma)
                }

                QrcParser.parse(
                    original = qrcText.ifEmpty { null },
                    type = if (qrcText.isNotEmpty()) "qrc" else "lrc",
                    translated = transText,
                    romanization = romaText
                ).takeIf { it.isNotEmpty() }

            } catch (_: Exception) {
                null
            }
        }
}
