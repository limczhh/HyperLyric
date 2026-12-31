// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.statusbar

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.model.lyricMetadataOf
import com.lidesheng.hyperlyric.lyric.view.RichLyricLineView
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.root.island.config.IslandSlotRuntimeConfigReader
import com.lidesheng.hyperlyric.root.island.view.MaxWidthFrameLayout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33, 36], manifest = Config.NONE)
class StatusBarMusicInfoLayoutTest {
    private lateinit var activity: ActivityController<Activity>
    private lateinit var prefs: SharedPreferences
    private lateinit var root: FrameLayout
    private lateinit var parent: LinearLayout
    private lateinit var host: StatusBarLyricHost

    @Before
    fun setup() {
        LyriconDataBridge.clearState()
        LyriconDataBridge.updateSourceState(true, null)
        activity = Robolectric.buildActivity(Activity::class.java).setup()
        val context = activity.get()
        prefs = context.getSharedPreferences("statusbar-metadata", Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putInt(RootConstants.KEY_HOOK_NO_LYRICS_LYRIC_BEHAVIOR, RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_MUSIC_INFO)
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE, "title")
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE, "artist")
            .putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND, true)
            .putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED, false)
            .putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH, 200)
            .putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, false)
            .commit()
        LyriconDataBridge.updateMediaMetadata(LyricMediaMetadata(
            sourceId = "test", title = "A long music title for checking the island boundary",
            artist = "Artist", duration = 100_000L,
        ))
        root = FrameLayout(context).apply { id = View.generateViewId() }
        parent = LinearLayout(context)
        root.addView(parent, FrameLayout.LayoutParams(600, 40))
        val clock = TextView(context).apply { id = View.generateViewId(); text = "12:00" }
        parent.addView(clock, LinearLayout.LayoutParams(40, 40))
        context.setContentView(root)
        host = StatusBarLyricHost(root, clock, parent, root.id, clock.id)
        layout()
        // The real renderer publishes visibility after its first host layout.
        StatusBarLyricIslandRegionDispatcher.updateAdjustmentEnabled(true)
        StatusBarLyricIslandRegionDispatcher.updateLyricsVisible(true)
    }

    @After
    fun cleanup() {
        host.releaseForHotReload()
        StatusBarLyricIslandRegionDispatcher.onNativeIslandRegionChanged(null)
        StatusBarLyricIslandRegionDispatcher.updateLyricsVisible(false)
        StatusBarLyricIslandRegionDispatcher.updateAdjustmentEnabled(false)
        LyriconDataBridge.clearState()
        activity.pause().stop().destroy()
    }

    @Test
    fun replacementMusicInfoAvoidsIslandAndExpandsWhenIslandDisappears() {
        checkIslandAvoidance(RootConstants.ISLAND_CONTENT_MODE_LYRIC)
    }

    @Test
    fun explicitMusicInfoAndProgressUpdatesUseTheSameIslandBoundary() {
        checkIslandAvoidance(RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO)
        prefs.edit()
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_FIRST_LINE, "elapsed")
            .putString(RootConstants.KEY_HOOK_ISLAND_MUSIC_INFO_SECOND_LINE, "progress_percent")
            .commit()
        host.render(prefs, force = true, suppressAnimation = true)
        layout()
        val wrapper = wrapper()
        val bounds = islandAt(wrapper, 30)
        StatusBarLyricIslandRegionDispatcher.onNativeIslandRegionChanged(bounds)
        host.updatePlaybackPosition(100_000L)
        host.refreshIslandWidth()
        layout()
        assertTrue(wrapper.width > 0)
        assertTrue(rightInWindow(wrapper) <= bounds.left)
    }

    @Test
    fun musicInfoToLyricCommitsTheNewWidthBeforeTheNextLayout() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.ISLAND_CONTENT_MODE_LYRIC)
            .commit()
        LyriconDataBridge.updateMediaMetadata(
            LyricMediaMetadata(
                sourceId = "test",
                title = "T",
                artist = "Artist",
                duration = 100_000L,
            )
        )
        host.render(prefs, force = true, suppressAnimation = true)
        layout()
        val metadataWidth = wrapper().width

        LyriconDataBridge.updateSong(
            Song(
                name = "T",
                duration = 100_000L,
                lyrics = listOf(
                    RichLyricLine(
                        text = "A deliberately longer lyric line for the width transition",
                        begin = 0L,
                        end = 100_000L,
                    )
                ),
            )
        )
        LyriconDataBridge.updatePosition(1_000L)
        host.render(prefs, force = true, suppressAnimation = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        layout()

        val wrapper = wrapper()
        assertTrue("metadata width=$metadataWidth, lyric width=${wrapper.width}",
            wrapper.width > metadataWidth)
        assertEquals(wrapper.desiredWidthPx, wrapper.width)
        assertTrue(host.isShowingLyric())
    }

    @Test
    fun tailTimeoutReplacementAnimatesAndRefreshesWidthAtCommit() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
            .putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.ISLAND_CONTENT_MODE_LYRIC)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.updateTailTimeoutDelaySeconds(1)
        LyriconDataBridge.updateTailTimeoutBehavior(RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
        val lyric = "A deliberately much longer lyric line for the width transition"
        LyriconDataBridge.updateSong(Song(
            name = "T",
            duration = 100_000L,
            lyrics = listOf(RichLyricLine(text = lyric, begin = 0L, end = 1_000L)),
        ))
        LyriconDataBridge.updateMediaMetadata(LyricMediaMetadata(
            sourceId = "test", title = "Short", artist = "A", duration = 100_000L
        ))
        LyriconDataBridge.updatePosition(0L)
        host.render(prefs, force = true, suppressAnimation = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        layout()
        val lyricWidth = wrapper().width

        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        try {
            assertTrue(LyriconDataBridge.updatePosition(3_000L))
            host.render(prefs)

            assertEquals("out phase keeps the lyric", lyric, lyricView().rawLine?.text)
            advance(100)
            assertEquals(lyric, lyricView().rawLine?.text)
            assertTrue("out phase animates opacity", lyricView().alpha < 1f)

            advance(150)
            assertEquals("Short", lyricView().rawLine?.text)
            assertEquals("A", lyricView().rawSecondaryLine?.text)

            advance(300)
            assertEquals(1f, lyricView().alpha)
            layout()
            val wrapper = wrapper()
            assertEquals(wrapper.desiredWidthPx, wrapper.width)
            assertTrue("lyric=$lyricWidth, musicInfo=${wrapper.width}",
                wrapper.width < lyricWidth)
        } finally {
            ShadowChoreographer.reset()
        }
    }

    @Test
    fun duetWidthRemainsLockedUntilMusicInfoCommits() {
        prefs.edit()
            .putBoolean(RootConstants.KEY_HOOK_LYRIC_AUTO_DUET, true)
            .putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, true)
            .putString(RootConstants.KEY_HOOK_ANIM_ID, "slide_left")
            .putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.ISLAND_CONTENT_MODE_LYRIC)
            .putInt(RootConstants.KEY_HOOK_TAIL_TIMEOUT_BEHAVIOR,
                RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
            .commit()
        IslandSlotRuntimeConfigReader.invalidateCache()
        LyriconDataBridge.updateTailTimeoutDelaySeconds(1)
        LyriconDataBridge.updateTailTimeoutBehavior(RootConstants.TAIL_TIMEOUT_BEHAVIOR_MUSIC_INFO)
        LyriconDataBridge.updateSong(Song(
            name = "T", duration = 100_000L,
            lyrics = listOf(
                RichLyricLine(text = "Hi", begin = 0L, end = 490L,
                    metadata = lyricMetadataOf("agent" to "a")),
                RichLyricLine(text = "Yo", begin = 500L, end = 1_000L, isAlignedRight = true,
                    metadata = lyricMetadataOf("agent" to "b")),
            ),
        ))
        LyriconDataBridge.updateMediaMetadata(LyricMediaMetadata(
            sourceId = "test", title = "ShortTitle", artist = "A", duration = 100_000L,
        ))
        LyriconDataBridge.updatePosition(600L)
        host.render(prefs, force = true, suppressAnimation = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        layout()
        val wrapper = wrapper()
        val lyrics = lyricView()
        val lockedWidth = wrapper.maxWidthPx
        assertEquals(lockedWidth, wrapper.width)
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        try {
            assertTrue(LyriconDataBridge.updatePosition(3_000L))
            host.render(prefs)
            advance(100)
            layout()
            assertEquals("Yo", lyrics.committedLine?.text)
            assertEquals(lockedWidth, wrapper.width)
            advance(200)
            layout()
            assertEquals("ShortTitle", lyrics.committedLine?.text)
            val infoWidth = wrapper.width
            assertTrue(infoWidth in 1 until lockedWidth)
            lyrics.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(lyrics.width / 2f, lyrics.pivotX, 0.01f)
            advance(500)

            assertTrue(LyriconDataBridge.updatePosition(600L))
            host.render(prefs)
            advance(100)
            layout()
            assertEquals("ShortTitle", lyrics.committedLine?.text)
            assertEquals(infoWidth, wrapper.width)
            advance(220)
            layout()
            assertEquals("Yo", lyrics.committedLine?.text)
            assertEquals(lockedWidth, wrapper.width)
            lyrics.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(lyrics.width / 2f, lyrics.pivotX, 0.01f)
            advance(500)
        } finally {
            ShadowChoreographer.reset()
        }
    }

    @Test
    fun cancelledLyricWidthPreflightDoesNotKeepTheUncommittedWidth() {
        prefs.edit()
            .putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.ISLAND_CONTENT_MODE_LYRIC)
            .commit()
        loadSong("Short", 0L)
        host.render(prefs, force = true, suppressAnimation = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        layout()
        val wrapper = wrapper()
        val committedWidth = wrapper.width

        loadSong("A deliberately much longer lyric line for cancellation", 1_000L)
        host.render(prefs, force = true, suppressAnimation = true)
        lyricView().resetTransitionAnimations()
        layout()

        assertEquals(committedWidth, wrapper.width)
        assertEquals(committedWidth, wrapper.desiredWidthPx)
    }

    @Test
    fun coverIconReservesItsConfiguredWidthBeforeArtworkArrives() {
        prefs.edit()
            .putBoolean(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED, true)
            .putInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE,
                RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER,
            )
            .commit()
        val row = LinearLayout(activity.get())
        val icon = ImageView(activity.get())
        val controller = StatusBarLyricIconController(row, icon)
        val config = StatusBarLyricLayoutConfig.from(prefs, root)
        val reservedWidth = config.iconSizePx + config.iconSpacingPx

        assertEquals(
            reservedWidth,
            controller.update(
                config = config,
                mediaPackage = null,
                artwork = null,
                lyricColor = Color.WHITE,
                isPlaying = false,
                contentWidthLimitPx = config.widthLimitPx,
            )
        )
        assertEquals(View.VISIBLE, icon.visibility)
        assertEquals(config.iconSizePx, icon.layoutParams.width)
        assertNull(icon.drawable)

        val artwork = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        assertEquals(
            reservedWidth,
            controller.update(
                config = config,
                mediaPackage = null,
                artwork = artwork,
                lyricColor = Color.WHITE,
                isPlaying = false,
                contentWidthLimitPx = config.widthLimitPx,
            )
        )
        assertNotNull(icon.drawable)
        controller.clear()
        artwork.recycle()
    }

    private fun checkIslandAvoidance(mode: Int) {
        prefs.edit().putInt(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE, mode).commit()
        host.render(prefs, force = true, suppressAnimation = true)
        layout()
        assertTrue(host.isShowingLyric())
        val wrapper = wrapper()
        val originalWidth = wrapper.width
        assertTrue("metadata width=$originalWidth, max=${wrapper.maxWidthPx}, desired=${wrapper.desiredWidthPx}", originalWidth > 70)
        val bounds = islandAt(wrapper, 70)
        StatusBarLyricIslandRegionDispatcher.onNativeIslandRegionChanged(bounds)
        host.refreshIslandWidth()
        layout()
        assertTrue("width=${wrapper.width}/$originalWidth height=${wrapper.height} max=${wrapper.maxWidthPx} desired=${wrapper.desiredWidthPx} laid=${wrapper.isLaidOut} bounds=${StatusBarLyricIslandRegionDispatcher.visibleIslandBounds()}", wrapper.width in 1 until originalWidth)
        assertTrue(rightInWindow(wrapper) <= bounds.left)

        StatusBarLyricIslandRegionDispatcher.onNativeIslandRegionChanged(islandAt(wrapper, 25))
        host.refreshIslandWidth()
        layout()
        assertTrue(wrapper.width in 1..25)

        StatusBarLyricIslandRegionDispatcher.onNativeIslandRegionChanged(null)
        host.refreshIslandWidth()
        layout()
        assertEquals(originalWidth, wrapper.width)
    }

    private fun wrapper() = (0 until parent.childCount)
        .map { parent.getChildAt(it) }.filterIsInstance<MaxWidthFrameLayout>().single()

    private fun lyricView() = wrapper().getChildAt(0)
        .let { row -> (row as LinearLayout).getChildAt(1) as RichLyricLineView }

    private fun loadSong(text: String, position: Long) {
        LyriconDataBridge.updateSong(
            Song(
                name = "T",
                duration = 100_000L,
                lyrics = listOf(RichLyricLine(text = text, begin = 0L, end = 100_000L)),
            )
        )
        LyriconDataBridge.updatePosition(position)
    }

    private fun islandAt(wrapper: View, available: Int): Rect {
        val location = IntArray(2)
        wrapper.getLocationInWindow(location)
        return Rect(location[0] + available, location[1], location[0] + available + 100,
            location[1] + wrapper.height)
    }

    private fun rightInWindow(view: View): Int {
        val location = IntArray(2)
        view.getLocationInWindow(location)
        return location[0] + view.width
    }

    private fun layout() {
        root.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(40, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 600, 40)
    }

    private fun advance(millis: Long) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        var remaining = millis
        while (remaining > 0L) {
            val step = minOf(remaining, 16L)
            looper.idleFor(Duration.ofMillis(step))
            remaining -= step
        }
    }
}
