// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.history

import android.os.SystemClock
import com.lidesheng.hyperlyric.common.history.ListeningAudioOutput
import com.lidesheng.hyperlyric.common.history.ListeningLyricLineRecord
import com.lidesheng.hyperlyric.common.history.ListeningPlayEventPayload
import com.lidesheng.hyperlyric.common.history.TrackKeyNormalizer
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.policy.isPureMusicMarkerLine
import com.lidesheng.hyperlyric.lyric.policy.isPureMusicSongLyrics
import java.util.TimeZone
import java.util.UUID

/**
 * Hook 模式听歌记录状态机（运行在 SystemUI 进程，仅维护当前单条活跃会话）。
 *
 * 规则：
 * - 总听歌时长不设阈值（仅丢弃 < 1s 的切歌抖动），使用 elapsedRealtime() 保证锁屏/Doze 期间准确计时。
 * - 有效播放次数按阈值判定：曲长 >= 40s 时需 >= 20s；曲长 < 40s 时需 >= 曲长 50%；未知曲长时需 >= 20s。
 * - 仅记录原词（不存翻译/副歌词/罗马音），同曲同句按归一化哈希去重并累加行级播放次数。
 */
internal class ListeningHistoryTracker(
    private val audioOutputProvider: () -> ListeningAudioOutput,
    private val onCommit: (ListeningPlayEventPayload) -> Unit,
    private val schedulePauseFlush: (delayMs: Long, Runnable) -> Unit,
    private val cancelPauseFlush: (Runnable) -> Unit,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClockMs: () -> Long = { System.currentTimeMillis() },
    private val tzOffsetMinProvider: () -> Int = {
        TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000
    },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() },
) {
    companion object {
        const val MIN_COMMIT_PLAYED_MS = 1_000L
        const val EFFECTIVE_PLAY_THRESHOLD_MS = 20_000L
        const val SHORT_TRACK_THRESHOLD_MS = 40_000L
        const val PAUSE_FLUSH_DELAY_MS = 30_000L
        const val REPEAT_START_WINDOW_MS = 5_000L
        const val COMPLETION_PLAYED_RATIO = 0.80
        const val COMPLETION_POSITION_RATIO = 0.85
    }

    private data class TimedOriginalLine(
        val begin: Long,
        val end: Long,
        val text: String,
        val hash: String,
    )

    private class LyricLineAccumulator(
        val lineHash: String,
        val lineOrder: Int,
        val lineText: String,
        var playCount: Int = 0,
    )

    private class ActiveSession(
        var trackKey: String,
        var title: String,
        var artist: String?,
        var album: String?,
        var packageName: String?,
        var durationMs: Long,
        var isPureMusic: Boolean,
        var primaryColor: Int?,
        var secondaryColor: Int?,
        val startedAtWallMs: Long,
        val tzOffsetMin: Int,
        var playbackSpeed: Float,
        var isPlaying: Boolean,
        var segmentStartElapsedMs: Long,
        var accumulatedPlayedMs: Long = 0L,
        var maxPositionMs: Long = 0L,
        var lastPositionMs: Long = Long.MIN_VALUE,
        var timeline: List<TimedOriginalLine> = emptyList(),
        var lastTimelineIndex: Int = -1,
        var lastDirectLineHash: String? = null,
        val lyricLines: LinkedHashMap<String, LyricLineAccumulator> = LinkedHashMap(),
        var nextLineOrder: Int = 0,
        val outputDurations: LinkedHashMap<ListeningAudioOutput, Long> = LinkedHashMap(),
        var currentOutput: ListeningAudioOutput,
    )

    private var activeSession: ActiveSession? = null
    private var latestPlaying: Boolean = false
    private var latestPlaybackSpeed: Float = 1f
    private var pendingPackageName: String? = null
    private var closed: Boolean = false

    private val pauseFlushRunnable = Runnable {
        if (!closed) {
            flushActiveSession()
        }
    }

    fun onSongChanged(song: Song?, packageName: String? = null) {
        if (closed) return
        packageName?.trim()?.takeIf { it.isNotEmpty() }?.let { pendingPackageName = it }
        if (song == null) {
            flushActiveSession()
            return
        }

        val title = song.name?.trim().orEmpty()
        val artist = song.artist?.trim()?.takeIf { it.isNotEmpty() }
        val album = song.album?.trim()?.takeIf { it.isNotEmpty() }
        val durationMs = song.duration.coerceAtLeast(0L)
        val timeline = extractTimeline(song)
        val isPureMusic = isPureMusicSongLyrics(song.lyrics.orEmpty().map { it.text }) || timeline.isEmpty()

        val incomingKey = if (title.isNotEmpty()) {
            TrackKeyNormalizer.buildTrackKey(title, artist)
        } else {
            ""
        }

        val current = activeSession
        if (current != null && incomingKey.isNotEmpty() && current.trackKey == incomingKey) {
            val playedSoFar = currentPlayedMs(current, elapsedRealtimeMs())
            if (isRepeatBoundary(current, playedSoFar, incomingPositionMs = 0L)) {
                flushActiveSession()
                startSession(
                    trackKey = incomingKey,
                    title = title,
                    artist = artist,
                    album = album,
                    packageName = packageName ?: pendingPackageName,
                    durationMs = durationMs,
                    isPureMusic = isPureMusic,
                    timeline = timeline,
                )
            } else {
                // Same song refreshed (e.g. callback refresh / lyric enhancement applied)
                enrichSession(current, title, artist, album, packageName, durationMs)
                if (timeline.isNotEmpty() && current.timeline.isEmpty()) {
                    current.timeline = timeline
                    current.isPureMusic = isPureMusic
                }
            }
            return
        }

        if (incomingKey.isNotEmpty()) {
            flushActiveSession()
            startSession(
                trackKey = incomingKey,
                title = title,
                artist = artist,
                album = album,
                packageName = packageName ?: pendingPackageName,
                durationMs = durationMs,
                isPureMusic = isPureMusic,
                timeline = timeline,
            )
        } else if (current != null && timeline.isNotEmpty()) {
            // Song arrived without title (metadata will follow); attach timeline if empty
            if (current.timeline.isEmpty()) {
                current.timeline = timeline
                current.isPureMusic = isPureMusic
            }
        }
    }

    fun onMetadata(
        title: String?,
        artist: String?,
        album: String?,
        durationMs: Long,
        packageName: String?,
        song: Song? = null,
    ) {
        if (closed) return
        val cleanPkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanPkg != null) pendingPackageName = cleanPkg

        val cleanTitle = title?.trim().orEmpty()
        val cleanArtist = artist?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAlbum = album?.trim()?.takeIf { it.isNotEmpty() }
        val cleanDuration = durationMs.coerceAtLeast(0L)

        if (cleanTitle.isEmpty()) {
            activeSession?.let { session ->
                if (session.packageName.isNullOrBlank() && cleanPkg != null) {
                    session.packageName = cleanPkg
                }
            }
            return
        }

        val incomingKey = TrackKeyNormalizer.buildTrackKey(cleanTitle, cleanArtist)
        val current = activeSession
        if (current == null) {
            val timeline = song?.let(::extractTimeline).orEmpty()
            val isPureMusic = if (song != null) {
                isPureMusicSongLyrics(song.lyrics.orEmpty().map { it.text }) || timeline.isEmpty()
            } else {
                false
            }
            startSession(
                trackKey = incomingKey,
                title = cleanTitle,
                artist = cleanArtist,
                album = cleanAlbum,
                packageName = cleanPkg ?: pendingPackageName,
                durationMs = cleanDuration,
                isPureMusic = isPureMusic,
                timeline = timeline,
            )
            return
        }

        if (current.trackKey == incomingKey ||
            (current.artist.isNullOrBlank() && TrackKeyNormalizer.normalizeText(current.title) == TrackKeyNormalizer.normalizeText(cleanTitle))
        ) {
            // Same track or artist filled in later
            current.trackKey = incomingKey
            enrichSession(current, cleanTitle, cleanArtist, cleanAlbum, cleanPkg, cleanDuration)
            if (song != null && current.timeline.isEmpty()) {
                val timeline = extractTimeline(song)
                if (timeline.isNotEmpty()) {
                    current.timeline = timeline
                    current.isPureMusic = isPureMusicSongLyrics(song.lyrics.orEmpty().map { it.text })
                }
            }
            return
        }

        // Different track detected via metadata
        flushActiveSession()
        val timeline = song?.let(::extractTimeline).orEmpty()
        val isPureMusic = if (song != null) {
            isPureMusicSongLyrics(song.lyrics.orEmpty().map { it.text }) || timeline.isEmpty()
        } else {
            false
        }
        startSession(
            trackKey = incomingKey,
            title = cleanTitle,
            artist = cleanArtist,
            album = cleanAlbum,
            packageName = cleanPkg ?: pendingPackageName,
            durationMs = cleanDuration,
            isPureMusic = isPureMusic,
            timeline = timeline,
        )
    }

    fun onColorsUpdated(primaryColor: Int?, secondaryColor: Int?) {
        if (closed) return
        val session = activeSession ?: return
        if (primaryColor != null) session.primaryColor = primaryColor
        if (secondaryColor != null) session.secondaryColor = secondaryColor
    }

    fun hasActiveColors(): Boolean = activeSession?.primaryColor != null

    fun matchesActiveTrack(title: String?): Boolean {
        val session = activeSession ?: return false
        val incoming = TrackKeyNormalizer.normalizeText(title)
        if (incoming.isEmpty()) return false
        val active = TrackKeyNormalizer.normalizeText(session.title)
        return active.isNotEmpty() && active == incoming
    }

    fun onPlaybackStateChanged(isPlaying: Boolean, playbackSpeed: Float = Float.NaN) {
        if (closed) return
        val nowElapsed = elapsedRealtimeMs()
        latestPlaying = isPlaying
        if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            latestPlaybackSpeed = playbackSpeed
        }

        val session = activeSession ?: return
        if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            session.playbackSpeed = playbackSpeed
        }

        if (isPlaying) {
            cancelPauseFlush(pauseFlushRunnable)
            if (!session.isPlaying) {
                session.isPlaying = true
                session.segmentStartElapsedMs = nowElapsed
                session.currentOutput = audioOutputProvider()
            }
        } else {
            if (session.isPlaying) {
                settlePlayingSegment(session, nowElapsed)
                session.isPlaying = false
            }
            cancelPauseFlush(pauseFlushRunnable)
            schedulePauseFlush(PAUSE_FLUSH_DELAY_MS, pauseFlushRunnable)
        }
    }

    fun onPositionChanged(positionMs: Long, playbackSpeed: Float = Float.NaN) {
        if (closed || positionMs < 0L) return
        val nowElapsed = elapsedRealtimeMs()
        if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            latestPlaybackSpeed = playbackSpeed
        }

        val session = activeSession ?: return
        if (playbackSpeed.isFinite() && playbackSpeed > 0f) {
            session.playbackSpeed = playbackSpeed
        }

        // Detect single-song repeat when position loops back to the start
        val playedSoFar = currentPlayedMs(session, nowElapsed)
        if (session.lastPositionMs > REPEAT_START_WINDOW_MS &&
            positionMs <= REPEAT_START_WINDOW_MS &&
            isRepeatBoundary(session, playedSoFar, incomingPositionMs = positionMs)
        ) {
            val snapshotTitle = session.title
            val snapshotArtist = session.artist
            val snapshotAlbum = session.album
            val snapshotPkg = session.packageName
            val snapshotDuration = session.durationMs
            val snapshotPure = session.isPureMusic
            val snapshotTimeline = session.timeline
            val snapshotPrimary = session.primaryColor
            val snapshotSecondary = session.secondaryColor
            val snapshotKey = session.trackKey

            flushActiveSession()
            startSession(
                trackKey = snapshotKey,
                title = snapshotTitle,
                artist = snapshotArtist,
                album = snapshotAlbum,
                packageName = snapshotPkg,
                durationMs = snapshotDuration,
                isPureMusic = snapshotPure,
                timeline = snapshotTimeline,
            )
            activeSession?.let { restarted ->
                restarted.primaryColor = snapshotPrimary
                restarted.secondaryColor = snapshotSecondary
                restarted.lastPositionMs = positionMs
                restarted.maxPositionMs = positionMs
                recordTimelineLineAt(restarted, positionMs)
            }
            return
        }

        session.lastPositionMs = positionMs
        if (positionMs > session.maxPositionMs) {
            session.maxPositionMs = positionMs
        }
        if (session.isPlaying) {
            recordTimelineLineAt(session, positionMs)
        }
    }

    /**
     * Records a line from line-by-line sources (onLyricLine / onPlainText).
     * Callers must pass only original lyric text (never translation/secondary/roma).
     */
    fun onDirectLyricText(rawText: String?) {
        if (closed) return
        val session = activeSession ?: return
        if (session.timeline.isNotEmpty()) return
        val normalized = TrackKeyNormalizer.normalizeLyricLine(rawText)
        if (normalized.isEmpty()) return
        if (isPureMusicMarkerLine(normalized)) {
            session.isPureMusic = true
            return
        }
        val hash = TrackKeyNormalizer.hashLyricLine(normalized)
        if (hash == session.lastDirectLineHash) return
        session.lastDirectLineHash = hash
        session.isPureMusic = false
        incrementLyricLine(session, hash, normalized)
    }

    fun onStop() {
        if (closed) return
        latestPlaying = false
        flushActiveSession()
    }

    fun close() {
        if (closed) return
        closed = true
        cancelPauseFlush(pauseFlushRunnable)
        flushActiveSession()
    }

    private fun startSession(
        trackKey: String,
        title: String,
        artist: String?,
        album: String?,
        packageName: String?,
        durationMs: Long,
        isPureMusic: Boolean,
        timeline: List<TimedOriginalLine>,
    ) {
        cancelPauseFlush(pauseFlushRunnable)
        val nowElapsed = elapsedRealtimeMs()
        val nowWall = wallClockMs()
        activeSession = ActiveSession(
            trackKey = trackKey,
            title = title,
            artist = artist,
            album = album,
            packageName = packageName,
            durationMs = durationMs,
            isPureMusic = isPureMusic,
            primaryColor = null,
            secondaryColor = null,
            startedAtWallMs = nowWall,
            tzOffsetMin = tzOffsetMinProvider(),
            playbackSpeed = latestPlaybackSpeed,
            isPlaying = latestPlaying,
            segmentStartElapsedMs = nowElapsed,
            timeline = timeline,
            currentOutput = audioOutputProvider(),
        )
        if (!latestPlaying) {
            schedulePauseFlush(PAUSE_FLUSH_DELAY_MS, pauseFlushRunnable)
        }
    }

    private fun enrichSession(
        session: ActiveSession,
        title: String,
        artist: String?,
        album: String?,
        packageName: String?,
        durationMs: Long,
    ) {
        if (session.title.isBlank() && title.isNotBlank()) session.title = title
        if (session.artist.isNullOrBlank() && !artist.isNullOrBlank()) session.artist = artist
        if (session.album.isNullOrBlank() && !album.isNullOrBlank()) session.album = album
        if (session.packageName.isNullOrBlank() && !packageName.isNullOrBlank()) {
            session.packageName = packageName
        }
        if (session.durationMs <= 0L && durationMs > 0L) {
            session.durationMs = durationMs
        }
    }

    private fun flushActiveSession() {
        cancelPauseFlush(pauseFlushRunnable)
        val session = activeSession ?: return
        activeSession = null

        val nowElapsed = elapsedRealtimeMs()
        if (session.isPlaying) {
            settlePlayingSegment(session, nowElapsed)
            session.isPlaying = false
        }

        val playedMs = session.accumulatedPlayedMs
        if (playedMs < MIN_COMMIT_PLAYED_MS) return
        if (session.title.isBlank() || session.trackKey.isBlank()) return

        val effectiveThreshold = effectiveThresholdMs(session.durationMs)
        val isEffective = playedMs >= effectiveThreshold
        val isCompleted = session.durationMs > 0L && (
            playedMs >= (session.durationMs * COMPLETION_PLAYED_RATIO).toLong() ||
                session.maxPositionMs >= (session.durationMs * COMPLETION_POSITION_RATIO).toLong()
        )
        val dominantOutput = session.outputDurations.maxByOrNull { it.value }?.key
            ?: session.currentOutput

        val lyricRecords = session.lyricLines.values
            .filter { it.playCount > 0 }
            .map {
                ListeningLyricLineRecord(
                    lineHash = it.lineHash,
                    lineOrder = it.lineOrder,
                    lineText = it.lineText,
                    playCount = it.playCount,
                )
            }

        val payload = ListeningPlayEventPayload(
            eventUuid = uuidProvider(),
            trackKey = session.trackKey,
            title = session.title,
            artist = session.artist,
            album = session.album,
            packageName = session.packageName,
            durationMs = session.durationMs,
            playedMs = playedMs,
            maxPositionMs = session.maxPositionMs,
            playbackSpeed = session.playbackSpeed,
            startedAt = session.startedAtWallMs,
            endedAt = wallClockMs().coerceAtLeast(session.startedAtWallMs),
            tzOffsetMin = session.tzOffsetMin,
            isEffective = isEffective,
            isCompleted = isCompleted,
            isPureMusic = session.isPureMusic,
            primaryColor = session.primaryColor,
            secondaryColor = session.secondaryColor,
            outputDeviceType = dominantOutput.type,
            outputDeviceName = dominantOutput.name,
            lyricLines = lyricRecords,
        )
        onCommit(payload)
    }

    private fun settlePlayingSegment(session: ActiveSession, nowElapsed: Long) {
        val delta = (nowElapsed - session.segmentStartElapsedMs).coerceAtLeast(0L)
        if (delta > 0L) {
            session.accumulatedPlayedMs += delta
            val prev = session.outputDurations[session.currentOutput] ?: 0L
            session.outputDurations[session.currentOutput] = prev + delta
        }
        session.segmentStartElapsedMs = nowElapsed
    }

    private fun currentPlayedMs(session: ActiveSession, nowElapsed: Long): Long {
        if (!session.isPlaying) return session.accumulatedPlayedMs
        return session.accumulatedPlayedMs + (nowElapsed - session.segmentStartElapsedMs).coerceAtLeast(0L)
    }

    private fun effectiveThresholdMs(durationMs: Long): Long {
        if (durationMs in 1L until SHORT_TRACK_THRESHOLD_MS) {
            return (durationMs / 2L).coerceAtLeast(MIN_COMMIT_PLAYED_MS)
        }
        return EFFECTIVE_PLAY_THRESHOLD_MS
    }

    private fun isRepeatBoundary(
        session: ActiveSession,
        playedSoFar: Long,
        incomingPositionMs: Long,
    ): Boolean {
        if (incomingPositionMs > REPEAT_START_WINDOW_MS) return false
        return playedSoFar >= effectiveThresholdMs(session.durationMs)
    }

    private fun extractTimeline(song: Song): List<TimedOriginalLine> {
        val rawLines = song.lyrics.orEmpty()
        if (rawLines.isEmpty()) return emptyList()
        val result = ArrayList<TimedOriginalLine>(rawLines.size)
        for (line in rawLines) {
            val normalized = TrackKeyNormalizer.normalizeLyricLine(line.text)
            if (normalized.isEmpty() || isPureMusicMarkerLine(normalized)) continue
            val begin = line.begin.coerceAtLeast(0L)
            val end = if (line.end > begin) line.end else begin + line.duration.coerceAtLeast(0L)
            result.add(
                TimedOriginalLine(
                    begin = begin,
                    end = end,
                    text = normalized,
                    hash = TrackKeyNormalizer.hashLyricLine(normalized),
                )
            )
        }
        result.sortBy { it.begin }
        return result
    }

    private fun recordTimelineLineAt(session: ActiveSession, positionMs: Long) {
        val timeline = session.timeline
        if (timeline.isEmpty()) return
        val index = findActiveLineIndex(timeline, positionMs)
        if (index < 0 || index == session.lastTimelineIndex) return
        session.lastTimelineIndex = index
        val entry = timeline[index]
        incrementLyricLine(session, entry.hash, entry.text)
    }

    private fun findActiveLineIndex(timeline: List<TimedOriginalLine>, positionMs: Long): Int {
        var lo = 0
        var hi = timeline.lastIndex
        var candidate = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (timeline[mid].begin <= positionMs) {
                candidate = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (candidate < 0) return -1
        val line = timeline[candidate]
        if (line.end > line.begin && positionMs > line.end) {
            return -1
        }
        return candidate
    }

    private fun incrementLyricLine(session: ActiveSession, hash: String, text: String) {
        val existing = session.lyricLines[hash]
        if (existing != null) {
            existing.playCount += 1
        } else {
            session.lyricLines[hash] = LyricLineAccumulator(
                lineHash = hash,
                lineOrder = session.nextLineOrder++,
                lineText = text,
                playCount = 1,
            )
        }
    }
}
