// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmllMatchIdTest {

    private fun item(
        names: List<String> = listOf("刹那芳华"),
        artists: List<String> = listOf("洛天依"),
        ncm: List<String>? = null,
        qq: List<String>? = null,
    ) = SongItem(
        id = 6156772118337245L,
        musicNames = names,
        artistNames = artists,
        ncmMusicIds = ncm,
        qqMusicIds = qq,
    )

    @Test
    fun `已知平台下 ID 相同判 MATCH`() {
        val verdict = AmllMatch.platformIdMatches(
            item(ncm = listOf("3348915450")),
            AmllPlatformIdField.NCM,
            "3348915450",
        )
        assertEquals(AmllIdVerdict.MATCH, verdict)
    }

    @Test
    fun `已知平台下 ID 不同判 MISMATCH`() {
        val verdict = AmllMatch.platformIdMatches(
            item(ncm = listOf("3348915450")),
            AmllPlatformIdField.NCM,
            "9999999999",
        )
        assertEquals(AmllIdVerdict.MISMATCH, verdict)
    }

    @Test
    fun `条目缺该平台 ID 时判 UNKNOWN 而不是拒绝`() {
        val verdict = AmllMatch.platformIdMatches(
            item(ncm = null),
            AmllPlatformIdField.NCM,
            "3348915450",
        )
        assertEquals(AmllIdVerdict.UNKNOWN, verdict)
    }

    @Test
    fun `平台未知时任一字段命中即 MATCH`() {
        val verdict = AmllMatch.platformIdMatches(
            item(ncm = null, qq = listOf("641593935")),
            null,
            "641593935",
        )
        assertEquals(AmllIdVerdict.MATCH, verdict)
    }

    @Test
    fun `平台未知且全不命中时判 UNKNOWN`() {
        val verdict = AmllMatch.platformIdMatches(
            item(ncm = listOf("3348915450")),
            null,
            "641593935",
        )
        assertEquals(AmllIdVerdict.UNKNOWN, verdict)
    }

    @Test
    fun `清洗标题与歌手都吻合时接受`() {
        assertTrue(AmllMatch.isCleanedTitleAccepted(item(), "刹那芳华", "洛天依Official"))
    }

    @Test
    fun `歌手明显不同则拒绝`() {
        assertFalse(AmllMatch.isCleanedTitleAccepted(item(), "刹那芳华", "裘丹莉"))
    }

    @Test
    fun `歌名不同则拒绝`() {
        assertFalse(AmllMatch.isCleanedTitleAccepted(item(names = listOf("夜航星")), "刹那芳华", "洛天依"))
    }
}
