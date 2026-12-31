// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

/**
 * AMLL 平台 ID 字段枚举
 *
 * 对应 AMLL TTML DataBase `/v1/lyrics/get` 接口的平台 ID 查询参数。
 */
internal enum class AmllPlatformIdField(val queryParam: String) {
    /** 网易云音乐（ncmMusicId） */
    NCM("ncmMusicId"),

    /** QQ 音乐（qqMusicId） */
    QQ("qqMusicId"),

    /** Apple Music（appleMusicId） */
    APPLE("appleMusicId"),

    /** Spotify（spotifyId） */
    SPOTIFY("spotifyId")
}

/**
 * 平台 ID 解析器
 *
 * 通过歌词源包名直接映射平台；未知包名时以「ID 格式预判 + 多平台探测 +
 * 命中条目交叉校验」作为回退。已知包名可经 [mapPackageName] 单次直查。
 */
internal object AmllPlatformId {

    /** 包名 → AMLL 平台 ID 字段映射（main 分支原样映射表，预留） */
    private val PACKAGE_TO_FIELD = mapOf(
        "com.netease.cloudmusic" to AmllPlatformIdField.NCM,
        "com.tencent.qqmusic" to AmllPlatformIdField.QQ,
        "com.apple.android.music" to AmllPlatformIdField.APPLE,
        "com.spotify.music" to AmllPlatformIdField.SPOTIFY
    )

    /** QQ 音乐 songmid 格式：14 位、00 前缀、base62 */
    private val QQ_MID_PATTERN = Regex("00[0-9A-Za-z]{12}")

    /**
     * 将歌词源包名映射到 AMLL 平台 ID 字段。
     *
     * @param packageName 歌词源包名
     * @return 对应的平台字段；未知包名返回 null（调用方回退到探测/搜索模糊匹配）
     */
    fun mapPackageName(packageName: String?): AmllPlatformIdField? =
        packageName?.let { PACKAGE_TO_FIELD[it] }

    /** 判断歌曲 ID 是否为 QQ 音乐 songmid 格式 */
    fun isQqMid(id: String): Boolean = QQ_MID_PATTERN.matches(id)

    /**
     * 判断 ID 形态是否属于指定平台（用于 MediaSession mediaId 兜底时的粗筛）。
     *
     * 只做格式校验、不保证该 ID 真实存在：命中结果仍要经 AMLL 查询与条目交叉校验。
     */
    fun looksLikePlatformId(field: AmllPlatformIdField, id: String): Boolean {
        if (id.isBlank()) return false
        return when (field) {
            AmllPlatformIdField.NCM,
            AmllPlatformIdField.APPLE -> id.length >= 5 && id.all { it.isDigit() }

            AmllPlatformIdField.QQ ->
                (id.length >= 5 && id.all { it.isDigit() }) || isQqMid(id)

            AmllPlatformIdField.SPOTIFY ->
                id.length >= 16 && id.all { it.isLetterOrDigit() }
        }
    }

    /**
     * 按歌曲 ID 格式预判平台探测顺序：
     * - 纯数字 ID → NCM → QQ → APPLE（三家歌曲 ID 均为纯数字，国内用户 NCM 命中率最高）
     * - QQ mid → QQ → SPOTIFY
     * - 其余（base62 等）→ 仅 SPOTIFY
     *
     * 每个平台的命中结果仍须经条目交叉校验（防跨平台 ID 撞号误匹配）。
     */
    fun probeOrderFor(songId: String): List<AmllPlatformIdField> {
        return if (songId.isNotEmpty() && songId.all { it.isDigit() }) {
            listOf(
                AmllPlatformIdField.NCM,
                AmllPlatformIdField.QQ,
                AmllPlatformIdField.APPLE
            )
        } else if (isQqMid(songId)) {
            listOf(
                AmllPlatformIdField.QQ,
                AmllPlatformIdField.SPOTIFY
            )
        } else {
            listOf(AmllPlatformIdField.SPOTIFY)
        }
    }
}
