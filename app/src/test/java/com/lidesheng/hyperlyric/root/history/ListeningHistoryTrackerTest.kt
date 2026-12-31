// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.history

import com.lidesheng.hyperlyric.common.history.ListeningAudioOutput
import com.lidesheng.hyperlyric.common.history.ListeningHistoryCodec
import com.lidesheng.hyperlyric.common.history.ListeningPlayEventPayload
import com.lidesheng.hyperlyric.common.history.TrackKeyNormalizer
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningHistoryTrackerTest {

    private class Harness {
        var elapsedMs = 1_000L
        var wallMs = 1_700_000_000_000L
        var output = ListeningAudioOutput(ListeningAudioOutput.TYPE_BLUETOOTH, "Xiaomi Buds 5")
        val committed = mutableListOf<ListeningPlayEventPayload>()
        var pendingPauseRunnable: Runnable? = null
        var uuidSeq = 0

        val tracker = ListeningHistoryTracker(
            audioOutputProvider = { output },
            onCommit = { committed.add(it) },
            schedulePauseFlush = { _, r -> pendingPauseRunnable = r },
            cancelPauseFlush = { r -> if (pendingPauseRunnable === r) pendingPauseRunnable = null },
            elapsedRealtimeMs = { elapsedMs },
            wallClockMs = { wallMs },
            tzOffsetMinProvider = { 480 },
            uuidProvider = { "uuid-${++uuidSeq}" },
        )

        fun advance(ms: Long) {
            elapsedMs += ms
            wallMs += ms
        }

        fun firePauseFlush() {
            val r = pendingPauseRunnable
            pendingPauseRunnable = null
            r?.run()
        }
    }

    @Test
    fun shortListenRecordsDurationButNotEffectiveCount() {
        val h = Harness()
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onMetadata(
            title = "晴天",
            artist = "周杰伦",
            album = "叶惠美",
            durationMs = 269_000L,
            packageName = "com.netease.cloudmusic",
        )
        h.advance(8_000L)
        h.tracker.onStop()

        assertEquals(1, h.committed.size)
        val event = h.committed.single()
        assertEquals(8_000L, event.playedMs)
        assertFalse(event.isEffective)
        assertFalse(event.isCompleted)
        assertEquals("com.netease.cloudmusic", event.packageName)
        assertEquals(ListeningAudioOutput.TYPE_BLUETOOTH, event.outputDeviceType)
        assertEquals("Xiaomi Buds 5", event.outputDeviceName)
    }

    @Test
    fun subSecondJitterIsDropped() {
        val h = Harness()
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onMetadata("瞬间切歌", "歌手", null, 180_000L, "com.tencent.qqmusic")
        h.advance(500L)
        h.tracker.onStop()

        assertTrue(h.committed.isEmpty())
    }

    @Test
    fun effectiveThresholdAndOriginalLyricsDeduplication() {
        val h = Harness()
        val song = Song(
            name = "七里香",
            artist = "周杰伦",
            album = "七里香",
            duration = 299_000L,
            lyrics = listOf(
                RichLyricLine(begin = 0L, end = 10_000L, duration = 10_000L, text = "窗外的麻雀", translation = "Sparrow outside"),
                RichLyricLine(begin = 10_000L, end = 20_000L, duration = 10_000L, text = "在电线杆上多嘴", translation = "Chattering"),
                RichLyricLine(begin = 20_000L, end = 30_000L, duration = 10_000L, text = "窗外的麻雀", translation = "Sparrow outside"),
            ),
        )
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onSongChanged(song, packageName = "com.netease.cloudmusic")
        h.tracker.onColorsUpdated(primaryColor = 0xFFE60012.toInt(), secondaryColor = 0xFF123456.toInt())

        h.tracker.onPositionChanged(2_000L)
        h.advance(10_000L)
        h.tracker.onPositionChanged(12_000L)
        h.advance(10_000L)
        h.tracker.onPositionChanged(22_000L)
        h.advance(5_000L)
        h.tracker.onStop()

        assertEquals(1, h.committed.size)
        val event = h.committed.single()
        assertEquals(25_000L, event.playedMs)
        assertTrue(event.isEffective)
        assertFalse(event.isPureMusic)
        assertEquals(0xFFE60012.toInt(), event.primaryColor)
        assertEquals(0xFF123456.toInt(), event.secondaryColor)
        assertEquals(2, event.lyricLines.size)
        assertEquals("窗外的麻雀", event.lyricLines[0].lineText)
        assertEquals(2, event.lyricLines[0].playCount)
        assertEquals("在电线杆上多嘴", event.lyricLines[1].lineText)
        assertEquals(1, event.lyricLines[1].playCount)
    }

    @Test
    fun singleSongRepeatSplitsIntoTwoEventsWhileCallbackRefreshDoesNot() {
        val h = Harness()
        val song = Song(name = "夜曲", artist = "周杰伦", duration = 226_000L)
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onSongChanged(song, "com.netease.cloudmusic")
        h.advance(5_000L)
        // Callback refresh before effective threshold must not split
        h.tracker.onSongChanged(song, "com.netease.cloudmusic")
        assertTrue(h.committed.isEmpty())

        h.advance(25_000L)
        h.tracker.onPositionChanged(30_000L)
        // Loop back to start after >= 20s triggers a new repeat round
        h.tracker.onPositionChanged(1_000L)
        assertEquals(1, h.committed.size)
        assertEquals(30_000L, h.committed[0].playedMs)
        assertTrue(h.committed[0].isEffective)

        h.advance(22_000L)
        h.tracker.close()
        assertEquals(2, h.committed.size)
        assertEquals(22_000L, h.committed[1].playedMs)
        assertNotEquals(h.committed[0].eventUuid, h.committed[1].eventUuid)
    }

    @Test
    fun pauseFlushTimerCommitsOnTimeoutAndCancelsOnResume() {
        val h = Harness()
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onMetadata("青花瓷", "周杰伦", null, 239_000L, "com.netease.cloudmusic")
        h.advance(10_000L)
        h.tracker.onPlaybackStateChanged(isPlaying = false)
        assertTrue(h.committed.isEmpty())

        // Resume before timeout cancels flush and continues accumulating
        h.advance(5_000L)
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.advance(15_000L)
        h.tracker.onPlaybackStateChanged(isPlaying = false)
        h.firePauseFlush()

        assertEquals(1, h.committed.size)
        assertEquals(25_000L, h.committed.single().playedMs)
        assertTrue(h.committed.single().isEffective)
    }

    @Test
    fun trackKeyPreservesVersionTagsAndNormalizesArtists() {
        val key1 = TrackKeyNormalizer.buildTrackKey("晴天", "周杰伦 / 梁心颐")
        val key2 = TrackKeyNormalizer.buildTrackKey("晴天", "梁心颐、周杰伦")
        val keyLive = TrackKeyNormalizer.buildTrackKey("晴天 (Live)", "周杰伦 / 梁心颐")
        assertEquals(key1, key2)
        assertNotEquals(key1, keyLive)
    }

    @Test
    fun codecRoundTripWorks() {
        val h = Harness()
        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onMetadata("以父之名", "周杰伦", "叶惠美", 342_000L, "com.netease.cloudmusic")
        h.tracker.onDirectLyricText("微凉的晨露沾湿黑礼服")
        h.advance(25_000L)
        h.tracker.onStop()

        val encoded = ListeningHistoryCodec.encode(h.committed.single())
        val decoded = ListeningHistoryCodec.decode(encoded)
        assertEquals(h.committed.single(), decoded)
    }

    @Test
    fun activeTrackMatchAndColorPresenceGuardAgainstStaleColors() {
        val h = Harness()
        assertFalse(h.tracker.hasActiveColors())
        assertFalse(h.tracker.matchesActiveTrack("晴天"))

        h.tracker.onPlaybackStateChanged(isPlaying = true)
        h.tracker.onMetadata("晴天", "周杰伦", "叶惠美", 269_000L, "com.netease.cloudmusic")

        assertTrue(h.tracker.matchesActiveTrack("  晴天 "))
        assertFalse(h.tracker.matchesActiveTrack("七里香"))
        assertFalse(h.tracker.hasActiveColors())

        h.tracker.onColorsUpdated(0xFFE60012.toInt(), 0xFF112233.toInt())
        assertTrue(h.tracker.hasActiveColors())
    }
}
