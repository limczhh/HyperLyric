// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.online.model

import com.lidesheng.hyperlyric.lyric.model.RichLyricLine

interface SearchSource {
    val sourceType: Source
    suspend fun search(
        keyword: String,
        page: Int = 1,
        separator: String = "/",
        pageSize: Int = 20
    ): List<SongSearchResult>

    suspend fun getLyrics(song: SongSearchResult): List<RichLyricLine>?
}
