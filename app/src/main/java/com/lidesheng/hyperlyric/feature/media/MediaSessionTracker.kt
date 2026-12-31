// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.lidesheng.hyperlyric.common.source.LyricPlaybackOrder
import com.lidesheng.hyperlyric.common.source.LyricPlaybackState
import com.lidesheng.hyperlyric.common.source.MetadataSource
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.feature.utils.AlbumImageHelper
import com.lidesheng.hyperlyric.utils.LogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MediaSessionTracker(
    private val context: Context,
    private val scope: CoroutineScope,
    private val componentName: ComponentName
) {
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeSessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val currentControllers = mutableListOf<MediaController>()
    private val playbackOrder = LyricPlaybackOrder<MediaSession.Token>()
    private var bitmapRetryJob: Job? = null
    private var bitmapRetryCount = 0
    private val maxBitmapRetries = 5
    private val bitmapRetryDelayMs = 500L
    private var currentSongIdentifier = ""
    private var lastAlbumBitmap: Bitmap? = null
    private var lastNotificationAlbumBitmap: Bitmap? = null
    private var lastNotificationAlbumBitmapCircular: Bitmap? = null

    val lyricUpdateFlow =
        MutableSharedFlow<SyncData>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val newSongFlow =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val activeController = selectLatestActiveController()
            syncToGlobalData(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val activeController = selectLatestActiveController()
            syncToGlobalData(activeController)
        }

        override fun onSessionDestroyed() {
            try {
                refreshActiveSessions()
            } catch (e: Exception) {
                LogManager.w(TAG, "会话销毁处理失败", e)
            }
        }
    }

    private fun selectLatestActiveController(): MediaController? =
        pickLatestController(currentControllers)

    private fun pickLatestController(controllers: List<MediaController>): MediaController? {
        if (controllers.isEmpty()) return null
        val aliveTokens = controllers.map { it.sessionToken }.toSet()
        playbackOrder.seed(controllers.map { it.sessionToken to LyricPlaybackState.isActive(it.playbackState) })
        controllers.forEach { controller ->
            playbackOrder.update(controller.sessionToken, LyricPlaybackState.isActive(controller.playbackState))
        }
        return controllers
            .filter { it.sessionToken in aliveTokens }
            .maxWithOrNull(
                compareBy<MediaController> { LyricPlaybackState.isActive(it.playbackState) }
                    .thenBy { playbackOrder.rank(it.sessionToken) }
            )
            ?: controllers.firstOrNull()
    }

    fun connect() {
        if (mediaSessionManager != null) return
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                updateCurrentController(controllers)
            }
            manager.addOnActiveSessionsChangedListener(listener, componentName)
            mediaSessionManager = manager
            activeSessionsListener = listener

            updateCurrentController(manager.getActiveSessions(componentName))
            LogManager.d(TAG, "媒体会话监听注册成功")
        } catch (e: Exception) {
            LogManager.e(TAG, "媒体会话监听注册失败", e)
        }
    }

    fun disconnect() {
        unregisterAllControllers()
        cancelBitmapRetry()
        activeSessionsListener?.let { listener ->
            mediaSessionManager?.removeOnActiveSessionsChangedListener(listener)
        }
        activeSessionsListener = null
        mediaSessionManager = null
    }

    fun clearState() {
        currentSongIdentifier = ""
        lastAlbumBitmap = null
        lastNotificationAlbumBitmap = null
        lastNotificationAlbumBitmapCircular = null
        cancelBitmapRetry()
    }

    private fun refreshActiveSessions() {
        mediaSessionManager?.let { manager ->
            updateCurrentController(manager.getActiveSessions(componentName))
        }
    }

    private fun updateCurrentController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            LogManager.d(TAG, "控制器列表为空，正在清除歌词状态")
            unregisterAllControllers()
            clearState()
            lyricUpdateFlow.tryEmit(
                SyncData(
                    identityTitle = "",
                    identityArtist = "",
                    identityAlbum = "",
                    dynamicTitle = "",
                    duration = 0L,
                    position = 0L,
                    speed = 1.0f,
                    isPlaying = false,
                    currentPackageName = "",
                    isNewSong = true,
                    albumBitmap = null,
                    notificationAlbumBitmap = null,
                    notificationAlbumBitmapCircular = null,
                    identifier = ""
                )
            )
            return
        }

        val aliveTokens = controllers.map { it.sessionToken }.toSet()
        val activeController = pickLatestController(controllers) ?: return
        LogManager.d(TAG, "控制器更新: 数量=${controllers.size}, 选中=${activeController.packageName}")

        val currentTokens = currentControllers.map { it.sessionToken }.toSet()
        if (currentTokens != aliveTokens) {
            unregisterAllControllers()
            for (controller in controllers) {
                currentControllers.add(controller)
                controller.registerCallback(mediaCallback)
            }
        }
        syncToGlobalData(activeController)
    }

    private fun unregisterAllControllers() {
        for (controller in currentControllers) {
            try {
                controller.unregisterCallback(mediaCallback)
            } catch (e: Exception) {
                LogManager.w(TAG, "注销媒体回调失败", e)
            }
        }
        currentControllers.clear()
    }

    private fun syncToGlobalData(controller: MediaController?) {
        controller ?: run {
            LogManager.d(TAG, "syncToGlobalData 跳过: controller 为 null")
            return
        }

        val metadata = controller.metadata ?: run {
            LogManager.d(TAG, "syncToGlobalData 跳过: metadata 为 null, pkg=${controller.packageName}")
            return
        }
        val playbackState = controller.playbackState ?: run {
            LogManager.d(TAG, "syncToGlobalData 跳过: playbackState 为 null, pkg=${controller.packageName}")
            return
        }
        val currentPackageName = controller.packageName ?: ""
        if (currentPackageName.isNotBlank() && LyricPlaybackState.isActive(playbackState)) {
            ConfigRepository.recordActivePackage(context, currentPackageName)
        }

        val rawTitle = (metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.lines()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?: "Playing~")
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val position = playbackState.position
        val speed = playbackState.playbackSpeed
        val isPlaying = playbackState.state == PlaybackState.STATE_PLAYING && speed > 0f

        val snapshot = MetadataSource.extract(metadata)
        val lyricInfoRaw = snapshot.lyricInfoRaw
        val lyricRaw = snapshot.lyricRaw
        val displayDescriptionRaw = snapshot.displayDescriptionRaw

        val newIdentifier = "$currentPackageName-$artist-$album-$duration"
        val isNewSong = (newIdentifier != currentSongIdentifier)
        LogManager.d(TAG, "同步元数据: pkg=$currentPackageName, 标题=$rawTitle, 艺术家=$artist, 专辑=$album, 时长=${duration}ms, 新歌=$isNewSong")

        if (isNewSong) {
            currentSongIdentifier = newIdentifier
            lastAlbumBitmap = null
            lastNotificationAlbumBitmap = null
            lastNotificationAlbumBitmapCircular = null

            cancelBitmapRetry()
            newSongFlow.tryEmit(Unit)
        }

        val shouldFetchBitmap = isNewSong || lastAlbumBitmap == null
        val albumBitmap = if (shouldFetchBitmap) {
            val raw = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            AlbumImageHelper.safeCopyBitmap(raw)
        } else {
            lastAlbumBitmap
        }

        val notificationAlbumBitmap = if (shouldFetchBitmap) {
            albumBitmap?.let { AlbumImageHelper.processAlbumBitmap(it) }
        } else {
            lastNotificationAlbumBitmap
        }

        val notificationAlbumBitmapCircular = if (shouldFetchBitmap) {
            albumBitmap?.let { AlbumImageHelper.processAlbumBitmapCircular(it) }
        } else {
            lastNotificationAlbumBitmapCircular
        }

        lastAlbumBitmap = albumBitmap
        lastNotificationAlbumBitmap = notificationAlbumBitmap
        lastNotificationAlbumBitmapCircular = notificationAlbumBitmapCircular

        val identityTitle = rawTitle
        val identityArtist = artist

        if (isNewSong && albumBitmap == null) {
            LogManager.d(TAG, "封面为空，正在启动重试")
            scheduleBitmapRetry(controller)
        } else if (isNewSong) {
            cancelBitmapRetry()
        }

        lyricUpdateFlow.tryEmit(
            SyncData(
                identityTitle, identityArtist, album, rawTitle,
                duration, position, speed, isPlaying,
                currentPackageName, isNewSong, albumBitmap, notificationAlbumBitmap,
                notificationAlbumBitmapCircular, newIdentifier,
                lyricInfoRaw, lyricRaw, displayDescriptionRaw
            )
        )
    }

    private fun scheduleBitmapRetry(controller: MediaController) {
        cancelBitmapRetry()
        bitmapRetryCount = 0
        bitmapRetryJob = scope.launch {
            while (bitmapRetryCount < maxBitmapRetries) {
                delay(bitmapRetryDelayMs.milliseconds)
                bitmapRetryCount++
                LogManager.d(TAG, "封面重试: 第${bitmapRetryCount}次/${maxBitmapRetries}次")
                val metadata = controller.metadata ?: continue
                val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
                if (bitmap != null) {
                    val pkg = controller.packageName ?: ""
                    val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
                    val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
                    val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
                    val retryIdentifier = "$pkg-$artist-$album-$duration"
                    if (retryIdentifier != currentSongIdentifier) {
                        LogManager.d(TAG, "封面重试中止: 歌曲已变更")
                        break
                    }
                    LogManager.d(TAG, "封面重试成功: 第${bitmapRetryCount}次")
                    syncToGlobalData(controller)
                    break
                }
            }
            if (bitmapRetryCount >= maxBitmapRetries) {
                LogManager.w(TAG, "封面重试超时: 已达最大次数 $maxBitmapRetries")
            }
        }
    }

    private fun cancelBitmapRetry() {
        bitmapRetryJob?.cancel()
        bitmapRetryJob = null
    }

    companion object {
        private const val TAG = "MediaSessionTracker"
    }
}
