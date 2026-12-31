// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.graphics.Bitmap
import android.graphics.Color
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.feature.scheduler.LyricScheduler
import com.lidesheng.hyperlyric.feature.scheduler.LyricSchedulerListener
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import kotlinx.coroutines.CoroutineScope

/**
 * 封面与主题色轻量快照，由 LiveLyricService 提供给 AppLyricSink。
 */
data class CoverSnapshot(
    val packageName: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val albumBitmap: Bitmap? = null,
    val notificationAlbumBitmap: Bitmap? = null,
    val notificationAlbumBitmapCircular: Bitmap? = null,
    val albumColor: Int = Color.BLACK,
    val albumColorEnd: Int = Color.BLACK
)

/**
 * App 侧统一 LyricSink：单向将任意 LyricSource 事件收敛为 [NotificationLyricSnapshot] 推送给 [NotificationPresenter]。
 */
class AppLyricSink(
    scope: CoroutineScope,
    private val notificationPresenter: NotificationPresenter
) : LyricSink, LyricSchedulerListener {

    private val lyricScheduler = LyricScheduler(scope, this)

    @Volatile
    private var active = false
    @Volatile
    private var featureEnabled = true

    private var currentPackageName = ""
    private var currentSongId = ""
    private var currentTitle = ""
    private var currentArtist = ""
    private var currentAlbum = ""
    private var currentDurationMs = 0L
    private var currentProgressPercent = 0
    private var currentLyricText = ""
    private var isPlaying = false
    private var hasSongTimeline = false
    private var latestCover: CoverSnapshot? = null

    init {
        lyricScheduler.setShowProgress(notificationPresenter.showProgressEnabled)
        notificationPresenter.onPreferencesChanged = { showProgress ->
            lyricScheduler.setShowProgress(showProgress)
        }
    }

    fun setFeatureEnabled(enabled: Boolean) {
        featureEnabled = enabled
        if (!enabled) clearState()
    }

    fun setActive(enabled: Boolean) {
        active = enabled
        clearState()
    }

    fun updateCoverSnapshot(snapshot: CoverSnapshot) {
        latestCover = snapshot
        if (active && featureEnabled && isMatchingPackage(snapshot.packageName) && currentLyricText.isNotBlank()) {
            pushSnapshot(force = false)
        }
    }

    override fun onSourceStateChanged(sourceAvailable: Boolean, mediaIdentity: MediaIdentity?) {
        if (!active) return
        if (!sourceAvailable) {
            clearState()
            return
        }
        mediaIdentity?.packageName?.takeIf { it.isNotBlank() }?.let { currentPackageName = it }
        val songId = mediaIdentity?.songId?.takeIf { it.isNotBlank() }
        if (songId != null && songId != currentSongId) {
            currentSongId = songId
            hasSongTimeline = false
            currentLyricText = ""
            lyricScheduler.stop()
        }
    }

    override fun onMetadata(metadata: LyricMediaMetadata?) {
        if (!active || metadata == null) return
        metadata.packageName?.takeIf { it.isNotBlank() }?.let { currentPackageName = it }
        metadata.songId?.takeIf { it.isNotBlank() }?.let { currentSongId = it }
        metadata.title?.takeIf { it.isNotBlank() }?.let { currentTitle = it }
        metadata.artist?.takeIf { it.isNotBlank() }?.let { currentArtist = it }
        metadata.album?.takeIf { it.isNotBlank() }?.let { currentAlbum = it }
        metadata.duration?.takeIf { it > 0L }?.let {
            currentDurationMs = it
            lyricScheduler.setDuration(it)
        }

        if (!hasSongTimeline && isAllowedToDisplay() && currentTitle.isNotBlank()) {
            currentLyricText = currentTitle
            pushSnapshot(force = true)
        }
    }

    override fun onSongChanged(song: Song?) {
        if (!active) return
        if (song == null) {
            hasSongTimeline = false
            lyricScheduler.stop()
            return
        }

        song.id?.takeIf { it.isNotBlank() }?.let { currentSongId = it }
        song.name?.takeIf { it.isNotBlank() }?.let { currentTitle = it }
        song.artist?.takeIf { it.isNotBlank() }?.let { currentArtist = it }
        song.album?.takeIf { it.isNotBlank() }?.let { currentAlbum = it }
        if (song.duration > 0L) currentDurationMs = song.duration

        val lines = song.lyrics
            .orEmpty()
            .asSequence()
            .filter { !it.text.isNullOrBlank() }
            .sortedBy { it.begin }
            .toList()

        if (!isAllowedToDisplay()) {
            lyricScheduler.stop()
            return
        }

        if (lines.isNotEmpty()) {
            hasSongTimeline = true
            currentLyricText = ""
            currentProgressPercent = computeProgressPercent(lyricScheduler.currentPositionMs())
            lyricScheduler.setShowProgress(notificationPresenter.showProgressEnabled)
            lyricScheduler.setTimeline(lines, effectiveDurationMs(), resetText = true)
            lyricScheduler.restart()
        } else {
            hasSongTimeline = false
            lyricScheduler.stop()
            if (currentTitle.isNotBlank()) {
                currentLyricText = currentTitle
                pushSnapshot(force = true)
            }
        }
    }

    override fun onLyricLine(line: IRichLyricLine) {
        if (!active) return
        val text = line.text?.trim().orEmpty()
        if (text.isEmpty() || !isAllowedToDisplay()) return
        hasSongTimeline = false
        lyricScheduler.stop()
        if (text != currentLyricText) {
            currentLyricText = text
            pushSnapshot(force = true)
        }
    }

    override fun onPlainText(text: String?) {
        if (!active) return
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty() || !isAllowedToDisplay()) return
        hasSongTimeline = false
        lyricScheduler.stop()
        if (trimmed != currentLyricText) {
            currentLyricText = trimmed
            pushSnapshot(force = true)
        }
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean, playbackSpeed: Float, isActive: Boolean) {
        if (!active) return
        val changed = this.isPlaying != isPlaying
        this.isPlaying = isPlaying
        val pos = lyricScheduler.currentPositionMs()
        lyricScheduler.updateAnchor(pos, isPlaying, playbackSpeed)

        if (!isAllowedToDisplay()) {
            lyricScheduler.stop()
            return
        }
        if (hasSongTimeline) {
            lyricScheduler.restart()
        }
        if (changed) {
            pushSnapshot(force = true)
        }
    }

    override fun onPositionChanged(position: Long, playbackSpeed: Float) {
        if (!active) return
        val safePos = position.coerceAtLeast(0L)
        lyricScheduler.updateAnchor(safePos, isPlaying, playbackSpeed)
        currentProgressPercent = computeProgressPercent(safePos)
        if (hasSongTimeline && isPlaying) {
            lyricScheduler.restart()
        }
    }

    override fun onStop() {
        clearState()
    }

    override fun onLyricLineChanged(text: String) {
        if (!active || !isAllowedToDisplay()) return
        currentLyricText = text
        currentProgressPercent = computeProgressPercent(lyricScheduler.currentPositionMs())
        pushSnapshot(force = true)
    }

    override fun onProgressTick(progressPercent: Int) {
        if (!active || !isAllowedToDisplay()) return
        currentProgressPercent = progressPercent
        pushSnapshot(force = false)
    }

    private fun clearState() {
        lyricScheduler.stop()
        currentPackageName = ""
        currentSongId = ""
        currentTitle = ""
        currentArtist = ""
        currentAlbum = ""
        currentDurationMs = 0L
        currentProgressPercent = 0
        currentLyricText = ""
        isPlaying = false
        hasSongTimeline = false
        notificationPresenter.clearNotifications()
    }

    private fun isAllowedToDisplay(): Boolean =
        active && featureEnabled && notificationPresenter.featureEnabled && currentPackageName.isNotBlank()

    private fun isMatchingPackage(pkg: String): Boolean =
        pkg.isBlank() || currentPackageName.isBlank() || pkg == currentPackageName

    private fun effectiveDurationMs(): Long {
        if (currentDurationMs > 0L) return currentDurationMs
        return latestCover?.takeIf { isMatchingPackage(it.packageName) }?.durationMs ?: 0L
    }

    private fun computeProgressPercent(posMs: Long): Int {
        val duration = effectiveDurationMs()
        if (duration <= 1_000L) return 0
        return ((posMs.coerceIn(0L, duration).toDouble() / duration.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun pushSnapshot(force: Boolean) {
        val cover = latestCover?.takeIf { isMatchingPackage(it.packageName) }
        notificationPresenter.present(
            NotificationLyricSnapshot(
                packageName = currentPackageName,
                lyricText = currentLyricText,
                title = currentTitle.ifBlank { cover?.title ?: "" },
                artist = currentArtist.ifBlank { cover?.artist ?: "" },
                album = currentAlbum.ifBlank { cover?.album ?: "" },
                durationMs = effectiveDurationMs(),
                progressPercent = currentProgressPercent,
                isPlaying = isPlaying,
                albumBitmap = cover?.albumBitmap,
                notificationAlbumBitmap = cover?.notificationAlbumBitmap,
                notificationAlbumBitmapCircular = cover?.notificationAlbumBitmapCircular,
                albumColor = cover?.albumColor ?: Color.BLACK,
                albumColorEnd = cover?.albumColorEnd ?: Color.BLACK
            ),
            force = force
        )
    }
}
