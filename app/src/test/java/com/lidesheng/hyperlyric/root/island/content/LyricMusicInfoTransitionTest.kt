// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.content

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaMetadataHelper
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.lyric.view.SpaceGateRichLyricLineView
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfig
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfigReader
import com.lidesheng.hyperlyric.root.island.host.IslandProbeUtils
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.renderer.IslandContentUpdateCoordinator
import com.lidesheng.hyperlyric.root.presentation.LyricPresentationScheduler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36], manifest = Config.NONE)
class LyricMusicInfoTransitionTest {
    private lateinit var prefs: SharedPreferences
    private lateinit var activity: ActivityController<Activity>
    private lateinit var root: FrameLayout
    private lateinit var view: RichLyricLineView
    private val media = MediaMetadataHelper.MediaInfo(
        title = "Song title", artist = "Artist", album = "Album", duration = 30_000L
    )

    @Before
    fun setup() {
        activity = Robolectric.buildActivity(Activity::class.java).setup()
        prefs = activity.get().getSharedPreferences("transition", Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE, "title")
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE, "artist")
            .putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION, false)
            .putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_ROMA, false)
            .putBoolean(RootConstants.KEY_HOOK_ONLY_SECONDARY, false)
            .putBoolean(RootConstants.KEY_HOOK_SWAP_SECONDARY, false)
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO)
            .putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
            .putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, true)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.clearState()
        LyriconDataBridge.updateSourceState(true, null)
        LyriconDataBridge.updateTailTimeoutDelaySeconds(1)
        LyriconDataBridge.updateTailTimeoutBehavior(RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
        LyriconDataBridge.updateLyricPreviewEnabled(false)
        LyriconDataBridge.updateLongInterludeCountdownEnabled(false)
        LyriconDataBridge.updatePlaceholderFormat(RootConstants.DEFAULT_HOOK_PLACEHOLDER_FORMAT)
        publishMetadata()
        root = FrameLayout(activity.get())
        view = RichLyricLineView(activity.get())
        root.addView(view, FrameLayout.LayoutParams(400, 120))
        activity.get().setContentView(root)
        assertTrue(view.isAttachedToWindow)
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
    }

    @After
    fun cleanup() {
        LyriconDataBridge.clearState()
        LyriconDataBridge.updateShowLyricAuthorEnabled(false)
        LyriconDataBridge.updateAuthorCreditTexts(null)
        IslandSlotRuntimeConfigReader.invalidateCache()
        SlotContentCoordinator.invalidate()
        activity.pause().stop().destroy()
        ShadowChoreographer.reset()
    }

    @Test
    fun tailTimeoutReplacementFadesOutBeforeCommitAndFadesInAfter() {
        loadSong()
        render(suppressAnimation = true)
        assertEquals("Original lyric", view.rawLine?.text)

        triggerTailTimeout()
        assertTrue(LyricPresentationScheduler.snapshot(prefs).hasMusicInfo)
        render()

        assertEquals("out phase keeps the lyric until it finishes", "Original lyric",
            view.rawLine?.text)
        idle(100)
        assertEquals("Original lyric", view.rawLine?.text)
        assertTrue("out phase animates opacity", view.alpha < 1f)

        idle(200)
        assertEquals("Song title", view.rawLine?.text)
        assertEquals("Artist", view.rawSecondaryLine?.text)
        assertTrue("entering phase starts faded", view.alpha < 1f)

        idle(500)
        assertEquals(1f, view.alpha)
        assertEquals(0f, view.translationY)
    }

    @Test
    fun disabledLyricAnimationFallsBackToCrossFade() {
        prefs.edit().putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, false).commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        loadSong()
        render(suppressAnimation = true)
        assertEquals("Original lyric", view.rawLine?.text)

        triggerTailTimeout()
        render()

        assertEquals("Original lyric", view.rawLine?.text)
        idle(100)
        assertEquals("Original lyric", view.rawLine?.text)
        assertTrue("fallback out phase animates opacity", view.alpha < 1f)

        idle(120)
        assertEquals("Song title", view.rawLine?.text)
        assertTrue("fallback entering phase starts faded", view.alpha < 1f)

        idle(300)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun suppressedModeSwitchCommitsImmediately() {
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        render(suppressAnimation = true)

        assertEquals("Song title", view.rawLine?.text)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun seekingBackDuringOutPhaseCancelsScheduledModeSwitch() {
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        render()
        idle(100)
        assertEquals("Original lyric", view.rawLine?.text)
        assertTrue(view.alpha < 1f)

        assertTrue(LyriconDataBridge.updatePosition(500))
        assertTrue(LyricPresentationScheduler.snapshot(prefs).hasLyrics)
        render()

        assertEquals(1f, view.alpha)
        assertEquals("Original lyric", view.rawLine?.text)
        idle(1000)
        assertEquals("Original lyric", view.rawLine?.text)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun sameTargetRefreshKeepsTheExitDeadlineAndLatestMetadata() {
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        render()
        val updatedMedia = media.copy(title = "Updated title")
        repeat(2) {
            idle(100)
            assertEquals("Original lyric", view.rawLine?.text)
            val alpha = view.alpha
            assertTrue(alpha < 1f)
            SlotContentCoordinator.invalidateContent()
            renderSlot(view, false, false, updatedMedia)
            assertEquals(alpha, view.alpha)
        }
        idle(100)
        assertEquals("Updated title", view.rawLine?.text)
        idle(500)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun invalidatingDuringLyricEntryPreservesTheFade() {
        startReturnToLyrics()
        idle(340)
        assertEquals("Original lyric", view.committedLine?.text)
        val alpha = view.alpha
        assertTrue(alpha > 0f && alpha < 1f)
        SlotContentCoordinator.invalidateContent()
        render()
        assertEquals(alpha, view.alpha)
        idle(500)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun sameSongMetadataEnrichmentKeepsTheReturnToLyrics() {
        startReturnToLyrics()
        idle(90)
        assertTrue(LyriconDataBridge.applyResolvedMediaInfo(media))
        idle(800)
        assertEquals("Original lyric", view.committedLine?.text)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun changingSongRetiresThePreviousSubmission() {
        startReturnToLyrics()
        idle(90)
        loadSong()
        idle(800)
        assertEquals("Song title", view.committedLine?.text)
        assertEquals(1f, view.alpha)
        render()
        idle(800)
        assertEquals("Original lyric", view.committedLine?.text)
    }

    private fun startReturnToLyrics() {
        loadSong()
        triggerTailTimeout()
        render(suppressAnimation = true)
        assertTrue(LyriconDataBridge.updatePosition(500))
        render()
        assertEquals("Song title", view.committedLine?.text)
    }

    @Test
    fun animationSpeedRateScalesTheModeSwitchPreset() {
        prefs.edit()
            .putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, true)
            .putString(RootConstants.KEY_HOOK_ANIM_ID, "fade")
            .putInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, 200)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        render()

        idle(70)
        assertEquals("Original lyric", view.rawLine?.text)
        idle(90)
        assertEquals("scaled out phase (125ms) has finished", "Song title", view.rawLine?.text)
        idle(250)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun emptyOldContentSkipsTheOutPhase() {
        startEntryFromEmptySlot()
        assertEquals("Song title", view.committedLine?.text)
        assertTrue(view.alpha < 1f)
        idle(300)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun cancellingBeforeLayoutRetiresThePendingEntry() {
        startEntryFromEmptySlot()
        assertEquals(0f, view.alpha)
        loadSong()
        render(suppressAnimation = true)
        view.viewTreeObserver.dispatchOnPreDraw()
        idle(100)
        assertEquals("Original lyric", view.committedLine?.text)
        assertEquals(1f, view.alpha)
    }

    private fun startEntryFromEmptySlot() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP)
            .putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, false)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.updateLyric(null)
        render(suppressAnimation = true)
        assertNull(view.rawLine)

        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        render()
    }

    @Test
    fun contentCacheInvalidationKeepsTheModeSwitchAnimation() {
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        SlotContentCoordinator.invalidateContent()
        render()

        assertEquals("Original lyric", view.rawLine?.text)
        idle(100)
        assertEquals("Original lyric", view.rawLine?.text)
        assertTrue(view.alpha < 1f)
        idle(200)
        assertEquals("Song title", view.rawLine?.text)
        idle(500)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun playbackRenderingDoesNotWriteMetadataDuringTheOutPhase() {
        loadSong()
        render(suppressAnimation = true)
        triggerTailTimeout()
        render()
        idle(60)

        assertFalse(SlotContentCoordinator.updatePlaybackProgress(view, 3_500))
        assertEquals("Original lyric", view.rawLine?.text)
    }

    @Test
    fun placeholderToMusicInfoSwitchStaysDirect() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP)
            .putInt(RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT,
                RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.updatePlaceholderFormat(RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST)
        LyriconDataBridge.updateLyric(null)
        render(suppressAnimation = true, statusBarStyle = true)
        assertEquals("Song title - Artist", view.rawLine?.text)

        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        render(statusBarStyle = true)

        assertEquals("Song title", view.rawLine?.text)
        assertEquals("Artist", view.rawSecondaryLine?.text)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun musicInfoToPlaceholderSwitchStaysDirect() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO)
            .putInt(RootConstants.KEY_HOOK_PLACEHOLDER_FORMAT,
                RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.updatePlaceholderFormat(RootConstants.PLACEHOLDER_FORMAT_TITLE_ARTIST)
        LyriconDataBridge.updateLyric(null)
        render(suppressAnimation = true, statusBarStyle = true)
        assertEquals("Song title", view.rawLine?.text)

        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR,
                RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        render(statusBarStyle = true)

        assertEquals("Song title - Artist", view.rawLine?.text)
        assertEquals(1f, view.alpha)
    }

    @Test
    fun splitSpaceGateSlotsAlsoPlayTheModeSwitchTransition() {
        val slot = SpaceGateRichLyricLineView(activity.get())
        root.removeAllViews()
        root.addView(slot, FrameLayout.LayoutParams(400, 120))
        loadSong()
        render(slot, suppressAnimation = true)
        assertEquals("Original lyric", slot.rawLine?.text)

        triggerTailTimeout()
        render(slot)

        assertEquals("Original lyric", slot.rawLine?.text)
        idle(100)
        assertEquals("Original lyric", slot.rawLine?.text)
        idle(200)
        assertEquals("Song title", slot.rawLine?.text)
        assertEquals("Artist", slot.rawSecondaryLine?.text)
        idle(500)
        assertEquals(1f, slot.alpha)
    }

    @Test
    fun splitTranslationOnAnEmptyPrimaryRowStillPlaysTheExit() {
        prefs.edit().putInt(RootConstants.KEY_HOOK_LYRIC_MODE, 1)
            .putBoolean(RootConstants.KEY_HOOK_LYRIC_SHOW_TRANSLATION, true).commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        root.removeAllViews()
        fun slot(tag: String) = SpaceGateRichLyricLineView(activity.get()).also {
            it.tag = tag
            root.addView(it, FrameLayout.LayoutParams(400, 120))
        }
        val left = slot(IslandProbeUtils.LEFT_TEST_VIEW_TAG)
        val right = slot(IslandProbeUtils.RIGHT_TEST_VIEW_TAG)
        val line = RichLyricLine(
            text = "A", translation = "A rather long translation for the same short line",
            begin = 0L, end = 1_000L,
        )
        LyriconDataBridge.updateSong(Song(name = media.title, duration = 30_000L, lyrics = listOf(line)))
        publishMetadata()
        LyriconDataBridge.updatePosition(0L)
        render(left, suppressAnimation = true)
        render(right, suppressAnimation = true)
        val translationOnly = listOf(left, right).single { it.main.model.text.isBlank() }
        assertEquals(View.VISIBLE, translationOnly.secondary.visibility)
        assertTrue(translationOnly.secondary.model.text.isNotBlank())
        assertNull(translationOnly.committedSecondaryLine)

        triggerTailTimeout()
        render(left)
        render(right)
        idle(100)
        assertTrue(left.alpha < 1f && right.alpha < 1f)
        assertTrue(translationOnly.main.model.text.isBlank())
        idle(200)
        assertEquals("Song title", left.committedLine?.text)
        assertEquals("Artist", right.committedLine?.text)
    }

    @Test
    fun restoringAnIslandSlotAfterSeekingPastTheOutroCommitsImmediately() {
        loadSong()
        view.tag = IslandProbeUtils.LEFT_TEST_VIEW_TAG
        render(suppressAnimation = true)
        assertEquals("Original lyric", view.committedLine?.text)
        root.visibility = View.GONE
        triggerTailTimeout()
        root.visibility = View.VISIBLE
        val config = IslandSlotRuntimeConfig.from(prefs).copy(
            leftMode = RootConstants.ISLAND_CONTENT_MODE_LYRIC,
            rightMode = RootConstants.ISLAND_CONTENT_MODE_NONE,
        )
        IslandContentUpdateCoordinator.updateContentForView(
            view = root,
            packageName = activity.get().packageName,
            prefs = prefs,
            config = config,
            playbackActive = true,
            hostKind = IslandViewRegistry.HostKind.FAKE,
            suppressAnimation = true,
        )
        assertEquals("Song title", view.committedLine?.text)
        assertEquals(1f, view.alpha)
        idle(100)
        assertEquals(1f, view.alpha)
    }

    private fun loadSong() {
        LyriconDataBridge.updateSong(
            Song(
                name = media.title,
                duration = 30_000,
                lyrics = listOf(RichLyricLine(
                    text = "Original lyric",
                    begin = 0L,
                    end = 1_000L,
                )),
            )
        )
        publishMetadata()
        LyriconDataBridge.updatePosition(0L)
    }

    private fun triggerTailTimeout() {
        assertTrue(LyriconDataBridge.updatePosition(3_000L))
        assertTrue(LyriconDataBridge.isInTailTimeout)
    }

    private fun publishMetadata() {
        LyriconDataBridge.updateMediaMetadata(LyricMediaMetadata(
            sourceId = "test", title = media.title, artist = media.artist,
            album = media.album, duration = media.duration
        ))
        LyriconDataBridge.currentResolvedMediaInfo = media
    }

    private fun render(
        target: RichLyricLineView = view,
        suppressAnimation: Boolean = false,
        statusBarStyle: Boolean = false
    ) = renderSlot(target, suppressAnimation, statusBarStyle)

    private fun render(
        target: SpaceGateRichLyricLineView,
        suppressAnimation: Boolean = false
    ) = renderSlot(target, suppressAnimation, false)

    private fun renderSlot(
        target: android.view.View,
        suppressAnimation: Boolean,
        statusBarStyle: Boolean,
        mediaInfo: MediaMetadataHelper.MediaInfo = media
    ) {
        SlotContentCoordinator.applySlotContent(
            view = target,
            prefs = prefs,
            config = IslandSlotRuntimeConfig.from(prefs),
            mode = RootConstants.ISLAND_CONTENT_MODE_LYRIC,
            force = true,
            playbackActive = false,
            suppressAnimation = suppressAnimation,
            mediaInfo = mediaInfo,
            playbackClock = LyriconDataBridge.PlaybackClockReading(0L, 1f, 0L),
            forceUnsplit = statusBarStyle,
            allowNoLyricsPlaceholder = statusBarStyle,
        )
    }

    private fun idle(millis: Long) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        var remaining = millis
        while (remaining > 0L) {
            val step = minOf(remaining, 16L)
            looper.idleFor(Duration.ofMillis(step))
            remaining -= step
        }
    }
}
