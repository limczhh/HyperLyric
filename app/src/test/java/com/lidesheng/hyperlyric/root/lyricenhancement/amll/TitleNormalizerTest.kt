// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.amll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleNormalizerTest {

    @Test
    fun `半角尾部括号被剥离`() {
        assertEquals("刹那芳华", TitleNormalizer.stripTrailingBrackets("刹那芳华 (2026哔哩哔哩拜年纪单品)"))
    }

    @Test
    fun `全角尾部括号被剥离`() {
        assertEquals("刹那芳华", TitleNormalizer.stripTrailingBrackets("刹那芳华（2026哔哩哔哩拜年纪单品）"))
    }

    @Test
    fun `嵌套括号按深度匹配`() {
        assertEquals("A", TitleNormalizer.stripTrailingBrackets("A (B (C))"))
    }

    @Test
    fun `连续多个尾部括号全部剥离`() {
        assertEquals("歌名", TitleNormalizer.stripTrailingBrackets("歌名 (Live) [Remastered]"))
    }

    @Test
    fun `尾部连接符一并清理`() {
        assertEquals("刹那芳华", TitleNormalizer.stripTrailingBrackets("刹那芳华 - (Live)"))
    }

    @Test
    fun `无括号返回空变体`() {
        assertNull(TitleNormalizer.stripTrailingBrackets("群青"))
        assertTrue(TitleNormalizer.cleanedVariants("群青").isEmpty())
        assertTrue(TitleNormalizer.cleanedVariants(null).isEmpty())
    }

    @Test
    fun `括号未配对不改变标题`() {
        assertNull(TitleNormalizer.stripTrailingBrackets("歌名 (Live"))
    }

    @Test
    fun `整串都是括号时不产生空标题`() {
        assertNull(TitleNormalizer.stripTrailingBrackets("(Live)"))
        assertTrue(TitleNormalizer.cleanedVariants("(Live)").isEmpty())
    }
}
