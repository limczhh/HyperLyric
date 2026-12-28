package com.lidesheng.hyperlyric.feature.notification

import android.content.Context
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.feature.lyric.ConfigRepository
import com.lidesheng.hyperlyric.feature.lyric.DynamicLyricData
import com.lidesheng.hyperlyric.feature.lyric.LrcLine
import com.lidesheng.hyperlyric.feature.media.SyncData
import com.lidesheng.hyperlyric.feature.scheduler.LyricScheduler
import com.lidesheng.hyperlyric.feature.scheduler.LyricSchedulerListener
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.model.interfaces.IRichLyricLine
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import kotlinx.coroutines.CoroutineScope

/**
 * 将统一 LyricSource（如 Lyricon / SuperLyric）的事件桥接到通知型歌词调度与展示。
 */
class NotificationLyricSink(
    private val context: Context,
    scope: CoroutineScope,
    private val notificationPresenter: NotificationPresenter
) : LyricSink, LyricSchedulerListener {

    private val lyricScheduler = LyricScheduler(context, scope, this)

    @Volatile
    private var active = false

    private var currentPackageName = ""
    private var currentSongId = ""
    private var currentTitle = ""
    private var currentArtist = ""
    private var currentAlbum = ""
    private var currentDuration = 0L
    private var currentPosition = 0L
    private var currentSpeed = 1f
    private var isPlaying = false
    private var hasSongTimeline = false
    private var lastDispatchedText = ""
    private var latestCoverData: SyncData? = null

    fun setActive(enabled: Boolean) {
        active = enabled
        if (!enabled) {
            clearState()
        }
    }

    /**
     * 接收 MetadataSource 的封面与基础信息快照，用于给 Lyricon / SuperLyric 补齐封面。
     */
    fun updateCoverSnapshot(data: SyncData) {
        latestCoverData = data
    }

    override fun onSourceStateChanged(sourceAvailable: Boolean, mediaIdentity: MediaIdentity?) {
        if (!active) return
        if (!sourceAvailable) {
            clearState()
            return
        }
        val pkg = mediaIdentity?.packageName?.takeIf { it.isNotBlank() }
        if (pkg != null) {
            currentPackageName = pkg
        }
        val songId = mediaIdentity?.songId?.takeIf { it.isNotBlank() }
        if (songId != null && songId != currentSongId) {
            currentSongId = songId
            hasSongTimeline = false
            lastDispatchedText = ""
            lyricScheduler.stop()
        }
    }

    override fun onMetadata(metadata: LyricMediaMetadata?) {
        if (!active) return
        if (metadata == null) return
        metadata.packageName?.takeIf { it.isNotBlank() }?.let { currentPackageName = it }
        metadata.songId?.takeIf { it.isNotBlank() }?.let { currentSongId = it }
        metadata.title?.takeIf { it.isNotBlank() }?.let { currentTitle = it }
        metadata.artist?.takeIf { it.isNotBlank() }?.let { currentArtist = it }
        metadata.album?.takeIf { it.isNotBlank() }?.let { currentAlbum = it }
        metadata.duration?.takeIf { it > 0L }?.let { currentDuration = it }

        if (!hasSongTimeline && isAllowedToDisplay()) {
            val placeholder = currentTitle.ifBlank { return }
            dispatchText(placeholder, isNewSong = false, hasScrollLyrics = false)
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
        if (song.duration > 0L) currentDuration = song.duration

        val lines = song.lyrics
            .orEmpty()
            .asSequence()
            .filter { !it.text.isNullOrBlank() }
            .map { LrcLine(it.begin, it.text!!.trim()) }
            .sortedBy { it.startTimeMs }
            .toList()

        if (!isAllowedToDisplay()) {
            lyricScheduler.stop()
            return
        }

        if (lines.isNotEmpty()) {
            hasSongTimeline = true
            lastDispatchedText = ""
            val syncData = buildSyncData(isNewSong = true)
            DynamicLyricData.updateAnchor(currentPosition, isPlaying, currentSpeed)
            lyricScheduler.updateLyrics(lines, isNewSong = true)
            lyricScheduler.updateSyncData(syncData)
            lyricScheduler.startSchedulers(isSongChanged = true, playStateChanged = true)
            notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
        } else {
            hasSongTimeline = false
            lyricScheduler.stop()
            val fallback = currentTitle
            if (fallback.isNotBlank()) {
                dispatchText(fallback, isNewSong = true, hasScrollLyrics = false)
            }
        }
    }

    override fun onLyricLine(line: IRichLyricLine) {
        if (!active) return
        val text = line.text?.trim().orEmpty()
        if (text.isEmpty()) return
        if (!isAllowedToDisplay()) return

        hasSongTimeline = false
        lyricScheduler.stop()
        dispatchText(text, isNewSong = false, hasScrollLyrics = true)
    }

    override fun onPlainText(text: String?) {
        if (!active) return
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return
        if (!isAllowedToDisplay()) return

        hasSongTimeline = false
        lyricScheduler.stop()
        dispatchText(trimmed, isNewSong = false, hasScrollLyrics = true)
    }

    override fun onPlaybackStateChanged(isPlaying: Boolean, playbackSpeed: Float, isActive: Boolean) {
        if (!active) return
        val playStateChanged = this.isPlaying != isPlaying
        this.isPlaying = isPlaying
        if (!playbackSpeed.isNaN() && playbackSpeed > 0f) {
            this.currentSpeed = playbackSpeed
        }
        DynamicLyricData.updateAnchor(currentPosition, isPlaying, currentSpeed)

        if (!isAllowedToDisplay()) {
            lyricScheduler.stop()
            return
        }

        val syncData = buildSyncData(isNewSong = false)
        if (hasSongTimeline) {
            lyricScheduler.updateSyncData(syncData)
            lyricScheduler.startSchedulers(isSongChanged = false, playStateChanged = playStateChanged)
        }
        if (playStateChanged) {
            notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
        }
    }

    override fun onPositionChanged(position: Long, playbackSpeed: Float) {
        if (!active) return
        if (position >= 0L) {
            this.currentPosition = position
        }
        if (!playbackSpeed.isNaN() && playbackSpeed > 0f) {
            this.currentSpeed = playbackSpeed
        }
        DynamicLyricData.updateAnchor(currentPosition, isPlaying, currentSpeed)
    }

    override fun onStop() {
        clearState()
    }

    override fun onLyricTick(lyricText: String, data: SyncData) {
        if (!active || !isAllowedToDisplay()) return
        notificationPresenter.dispatchLyricContent(lyricText, data, hasScrollLyrics = true)
        notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
    }

    override fun onProgressTick(progressPercent: Float) {
        if (!active) return
        DynamicLyricData.emitProgress(progressPercent)
    }

    private fun clearState() {
        lyricScheduler.stop()
        currentPackageName = ""
        currentSongId = ""
        currentTitle = ""
        currentArtist = ""
        currentAlbum = ""
        currentDuration = 0L
        currentPosition = 0L
        currentSpeed = 1f
        isPlaying = false
        hasSongTimeline = false
        lastDispatchedText = ""
        DynamicLyricData.updateFetchingLyrics(false)
        DynamicLyricData.updateAnchor(0L, false)
        DynamicLyricData.updateRightTitles(" ", " ", " ", " ", 0L, false, "")
        notificationPresenter.clearNotifications()
    }

    private fun isAllowedToDisplay(): Boolean {
        if (currentPackageName.isBlank()) return false
        val sp = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        if (!sp.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND)) {
            return false
        }
        return ConfigRepository.whitelistState.value.contains(currentPackageName)
    }

    private fun dispatchText(text: String, isNewSong: Boolean, hasScrollLyrics: Boolean) {
        if (!isNewSong && text == lastDispatchedText) return
        lastDispatchedText = text
        val syncData = buildSyncData(isNewSong = isNewSong)
        notificationPresenter.dispatchLyricContent(text, syncData, hasScrollLyrics = hasScrollLyrics)
        notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
    }

    private fun buildSyncData(isNewSong: Boolean): SyncData {
        val cover = latestCoverData?.takeIf {
            it.currentPackageName.isBlank() || currentPackageName.isBlank() || it.currentPackageName == currentPackageName
        }
        return SyncData(
            identityTitle = currentTitle.ifBlank { cover?.identityTitle ?: "" },
            identityArtist = currentArtist.ifBlank { cover?.identityArtist ?: "" },
            identityAlbum = currentAlbum.ifBlank { cover?.identityAlbum ?: "" },
            dynamicTitle = currentTitle.ifBlank { cover?.dynamicTitle ?: "" },
            duration = if (currentDuration > 0L) currentDuration else (cover?.duration ?: 0L),
            position = currentPosition,
            speed = currentSpeed,
            isPlaying = isPlaying,
            currentPackageName = currentPackageName,
            isNewSong = isNewSong,
            albumBitmap = cover?.albumBitmap,
            notificationAlbumBitmap = cover?.notificationAlbumBitmap,
            notificationAlbumBitmapCircular = cover?.notificationAlbumBitmapCircular,
            identifier = "$currentPackageName-$currentSongId-$currentArtist-$currentDuration"
        )
    }
}
