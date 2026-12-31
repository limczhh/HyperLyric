// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.lyric.view

import android.app.Application
import android.content.res.Configuration
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplaySettings
import com.lidesheng.hyperlyric.lyric.policy.LyricPresentationResolver
import com.lidesheng.hyperlyric.lyric.policy.LyricSecondaryContent
import com.lidesheng.hyperlyric.lyric.policy.METADATA_KEY_AUTHOR_CREDIT
import com.lidesheng.hyperlyric.lyric.policy.METADATA_KEY_TTML_AUTHOR
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AuthorCreditRenderTest {

    @Test
    fun packagedEnglishCreditKeepsTheSpacingAroundLogins() {
        val app = RuntimeEnvironment.getApplication()
        val config = Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val resources = app.createConfigurationContext(config).resources
        val line = RichLyricLine(
            begin = 1_000L,
            end = 2_000L,
            text = "Lyrics",
            metadata = lyricMetadataOf(METADATA_KEY_TTML_AUTHOR to "alice\nbob")
        )
        val texts = AuthorCreditTexts(
            mainFormat = resources.getString(R.string.amll_author_credit_format),
            separator = resources.getString(R.string.amll_author_credit_separator),
            secondary = resources.getString(R.string.amll_author_credit_powered_by)
        )
        val credit = authorCreditLine(listOf(line), texts)
        assertEquals("Lyrics by @alice, @bob", credit?.text)
        assertEquals("Powered by AMLL TTML DB", credit?.secondary)
    }

    private fun creditLine(): RichLyricLine =
        RichLyricLine(
            begin = 6_000L,
            end = 11_000L,
            duration = 5_000L,
            text = "歌词作者：@alice",
            secondary = "由 AMLL TTML DB 强力驱动"
        ).apply {
            metadata = lyricMetadataOf(METADATA_KEY_AUTHOR_CREDIT to "true")
        }

    @Test
    fun secondaryAlwaysShowsEvenWhenAllContentDisabled() {
        val assembler = LyricLineAssembler(
            displayTranslation = false,
            displayRoma = false,
            displayBackgroundVocal = false
        )
        val result = assembler.buildSecondary(creditLine())
        assertTrue(result.alwaysShow)
        assertEquals("由 AMLL TTML DB 强力驱动", result.line.text)
        assertTrue(result.line.words.isNullOrEmpty())
    }

    @Test
    fun mainHasNoSimulatedWordsWithRelativeProgress() {
        val assembler = LyricLineAssembler(enableRelativeProgress = true)
        val result = assembler.buildMain(creditLine())
        assertTrue(result.line.words.isNullOrEmpty())
        assertFalse(result.hasSimulatedWordTiming)
        assertEquals("歌词作者：@alice", result.line.text)
    }

    @Test
    fun resolverForcesSecondaryContentForCreditLine() {
        val settings = LyricContentDisplaySettings(
            showTranslation = false,
            showRoma = false,
            showNextLyric = false,
            order = LyricSecondaryContent.DEFAULT_ORDER,
            showBackgroundVocal = false,
            showOverlappingLine = false
        )
        val presentation = LyricPresentationResolver.resolve(
            activeLines = listOf(creditLine()),
            nextLine = null,
            songLines = null,
            settings = settings,
            autoDuet = false
        )
        assertEquals(LyricSecondaryContent.BACKGROUND_VOCAL, presentation.secondaryContent)
        assertEquals("歌词作者：@alice", presentation.primary?.text)
    }
}