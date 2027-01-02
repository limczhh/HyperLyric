// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import com.hchen.superlyricapi.LyricListener
import com.hchen.superlyricapi.LyricView
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.SessionSnapshot
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.Stop
import com.hchen.superlyricapi.model.StopReason
import com.lidesheng.hyperlyric.common.HyperLogger
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.LyricWord
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import com.lidesheng.hyperlyric.lyric.source.LyricSource
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class SuperLyricSource : LyricSource {

    override val id = "superlyric"
    override val displayName = "SuperLyric"

    private var app: Application? = null
    private var listenerComponent: ComponentName? = null
    private var logger: HyperLogger? = null
    private var onDetectedPackage: ((String) -> Unit)? = null

    @Volatile
    private var activeSession: Session? = null

    fun initialize(
        app: Application,
        listenerComponent: ComponentName? = null,
        logger: HyperLogger? = null,
        onDetectedPackage: ((String) -> Unit)? = null
    ) {
        this.app = app
        this.listenerComponent = listenerComponent
        this.logger = logger
        this.onDetectedPackage = onDetectedPackage
    }

    override fun isAvailable(): Boolean = runCatching {
        isServiceStatusReady(SuperLyric.status())
    }.onFailure {
        logger?.w(TAG, "检查 SuperLyric 服务可用性失败", it)
    }.getOrDefault(false)

    override fun start(sink: LyricSink) {
        if (activeSession != null) stop()
        val application = app
        if (application == null) {
            logger?.e(TAG, "start() 失败: app 为 null")
            return
        }
        val session = Session(application, sink)
        activeSession = session
        session.start()
    }

    override fun stop() {
        val session = activeSession ?: return
        activeSession = null
        session.close()
        logger?.d(TAG, "SuperLyric 数据源已停止")
    }

    private data class ClearedTrack(
        val publisher: String,
        val lyricId: String,
        val normalizedTitle: String?,
    )

    private inner class Session(
        private val application: Application,
        private val sink: LyricSink,
    ) {
        private val mainHandler = Handler(Looper.getMainLooper())
        private val closed = AtomicBoolean(false)
        private val registered = AtomicBoolean(false)
        private val receivedCallback = AtomicBoolean(false)
        private val reportedPublishers = ConcurrentHashMap.newKeySet<String>()

        // 仅在主线程串行访问，严格对应 SuperLyricApi 单一活跃流
        private var currentPublisher: String? = null
        private var currentLyric: Lyric? = null
        private var currentPlaying: Boolean? = null
        private var currentActive: Boolean? = null
        private var currentSpeed: Float = Float.NaN
        private var clearedTrack: ClearedTrack? = null

        @Volatile
        private var pendingTask: ScheduledFuture<*>? = null

        private val executor: ScheduledExecutorService =
            Executors.newSingleThreadScheduledExecutor { runnable ->
                Thread(runnable, "HyperLyric-SuperLyric").apply { isDaemon = true }
            }

        private val listener = object : LyricListener {
            override fun onLyric(view: LyricView) {
                if (!isActive()) return
                receivedCallback.set(true)
                val rawPublisher = view.publisher?.trim()?.takeIf { it.isNotEmpty() }
                val publisher = rawPublisher ?: "unknown"
                if (rawPublisher != null && view.lyric.lineCount > 0 && reportedPublishers.add(rawPublisher)) {
                    runCatching { onDetectedPackage?.invoke(rawPublisher) }
                        .onFailure { logger?.w(TAG, "上报 SuperLyric 动态锁定包名失败: $rawPublisher", it) }
                }
                logger?.d(
                    TAG,
                    "onLyric: publisher=$publisher, id=${view.lyric.id}, title=${view.lyric.title}, " +
                        "lines=${view.lyric.lineCount}, index=${view.index}, state=${view.state}"
                )
                runOnMain {
                    applyLyricView(publisher, view)
                }
            }

            override fun onStop(stop: Stop) {
                if (!isActive()) return
                receivedCallback.set(true)
                val publisher = stop.publisher?.trim()?.takeIf { it.isNotEmpty() }
                logger?.d(TAG, "onStop: publisher=${publisher ?: "<all>"}, id=${stop.id}, reason=${stop.reason}")
                runOnMain {
                    applyStop(publisher, stop)
                }
            }
        }

        fun isActive(): Boolean = activeSession === this && !closed.get()

        fun start() {
            runCatching {
                executor.execute(::registerReceiver)
            }.onFailure {
                if (isActive()) logger?.w(TAG, "调度 SuperLyric 注册任务失败", it)
            }
        }

        fun close() {
            if (!closed.compareAndSet(false, true)) return
            pendingTask?.cancel(false)
            pendingTask = null
            if (registered.compareAndSet(true, false)) {
                runCatching { SuperLyric.receiver().unregister(listener) }
                    .onFailure { logger?.w(TAG, "注销 SuperLyric 接收端失败", it) }
            }
            executor.shutdownNow()
            val cleanup = {
                mainHandler.removeCallbacksAndMessages(null)
                clearLocalState()
                sink.onStop()
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                cleanup()
            } else {
                mainHandler.post(cleanup)
            }
        }

        private fun runOnMain(block: () -> Unit) {
            val guarded = {
                if (isActive()) {
                    try {
                        block()
                    } catch (t: Throwable) {
                        logger?.w(TAG, "处理 SuperLyric 事件失败", t)
                    }
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                guarded()
            } else {
                mainHandler.post { guarded() }
            }
        }

        private fun registerReceiver() {
            if (!isActive()) return

            val result = try {
                SuperLyric.receiver().register(listener)
            } catch (t: Throwable) {
                logger?.e(TAG, "SuperLyric 注册调用异常", t)
                return
            }

            when (result) {
                Receiver.RegisterResult.OK,
                Receiver.RegisterResult.UNCONFIRMED -> {
                    if (!isActive()) {
                        runCatching { SuperLyric.receiver().unregister(listener) }
                            .onFailure { logger?.w(TAG, "会话已关闭，补注销接收端失败", it) }
                        return
                    }
                    registered.set(true)
                    val apiVersion = runCatching { SuperLyric.serverApiVersion() }.getOrDefault(0)
                    val status = runCatching { SuperLyric.status() }
                        .getOrDefault(SuperLyric.ServiceStatus.UNAVAILABLE)
                    logger?.i(
                        TAG,
                        "SuperLyric 注册完成: result=$result, status=$status, apiVersion=$apiVersion"
                    )
                    scheduleLatestFallback(apiVersion)
                }

                Receiver.RegisterResult.SERVICE_UNAVAILABLE,
                Receiver.RegisterResult.REJECTED,
                Receiver.RegisterResult.REJECTED_QUOTA -> {
                    logger?.e(TAG, "SuperLyric 接收端注册失败: result=$result")
                }
            }
        }

        private fun scheduleLatestFallback(apiVersion: Int) {
            if (!isActive() || receivedCallback.get()) return
            val delayMs = if (apiVersion > 0) V4_LATEST_FALLBACK_DELAY_MS else 0L
            runCatching {
                pendingTask = executor.schedule(
                    {
                        pendingTask = null
                        if (!isActive() || receivedCallback.get()) return@schedule
                        when (
                            val snapshot = runCatching { SuperLyric.receiver().latest() }
                                .onFailure { logger?.w(TAG, "拉取 latest() 失败", it) }
                                .getOrNull()
                        ) {
                            is SessionSnapshot.Active -> {
                                if (isActive() && !receivedCallback.get()) {
                                    logger?.d(TAG, "通过 latest() 补拉初始歌词: title=${snapshot.view.lyric.title}")
                                    listener.onLyric(snapshot.view)
                                }
                            }

                            is SessionSnapshot.Ended -> {
                                if (isActive() && !receivedCallback.get()) {
                                    logger?.d(TAG, "通过 latest() 补拉停止状态: publisher=${snapshot.stop.publisher}")
                                    listener.onStop(snapshot.stop)
                                }
                            }

                            SessionSnapshot.Idle,
                            SessionSnapshot.Unavailable,
                            null -> Unit
                        }
                    },
                    delayMs,
                    TimeUnit.MILLISECONDS
                )
            }.onFailure {
                if (isActive()) logger?.w(TAG, "调度 latest() 补拉失败", it)
            }
        }

        private fun applyLyricView(publisher: String, view: LyricView) {
            val lyric = view.lyric
            if (isLateFrameAfterClear(publisher, lyric)) {
                logger?.d(
                    TAG,
                    "忽略 CLEARED 后的过期 onLyric: publisher=$publisher, id=${lyric.id}, title=${lyric.title}"
                )
                return
            }

            val previousLyric = currentLyric
            val trackSwitched = previousLyric != null &&
                (currentPublisher != publisher || previousLyric.id != lyric.id)
            if (trackSwitched) {
                sink.onStop()
                resetPlaybackState()
            }

            val songId = lyric.id.takeIf { it.isNotBlank() }
            val docChanged = trackSwitched || previousLyric !== lyric
            if (docChanged) {
                currentPublisher = publisher
                currentLyric = lyric
                val title = lyric.title.takeIf { it.isNotBlank() }
                val artist = lyric.artist.takeIf { it.isNotBlank() }
                val album = lyric.album.takeIf { it.isNotBlank() }
                val duration = lyric.duration.coerceAtLeast(0L)

                sink.onSourceStateChanged(true, MediaIdentity(packageName = publisher, songId = songId))
                sink.onSongChanged(
                    Song(
                        id = songId,
                        name = title,
                        artist = artist,
                        album = album,
                        duration = duration,
                        lyrics = lyric.lines.map(::toRichLyricLine)
                    )
                )
                sink.onMetadata(
                    LyricMediaMetadata(
                        sourceId = id,
                        packageName = publisher,
                        songId = songId,
                        title = title,
                        artist = artist,
                        album = album,
                        duration = duration.takeIf { it > 0L }
                    )
                )
            }

            val isPlaying = view.state == null || view.state == PlaybackState.PLAYING
            val isActive = isPlaying || view.state == PlaybackState.BUFFERING
            val speed = if (view.speed.isFinite() && view.speed > 0f) view.speed else 1f
            val speedChanged = currentSpeed.isNaN() || abs(currentSpeed - speed) > SPEED_EPSILON
            if (docChanged || currentPlaying != isPlaying || currentActive != isActive || speedChanged) {
                currentPlaying = isPlaying
                currentActive = isActive
                currentSpeed = speed
                sink.onPlaybackStateChanged(isPlaying = isPlaying, playbackSpeed = speed, isActive = isActive)
            }

            val position = view.positionAt()
            if (position >= 0L) {
                sink.onPositionChanged(position, speed)
            }
        }

        private fun applyStop(publisher: String?, stop: Stop) {
            val stopId = stop.id?.takeIf { it.isNotBlank() }
            if (publisher != null && currentPublisher != null && currentPublisher != publisher) {
                logger?.d(
                    TAG,
                    "忽略非当前发布者的 onStop: stopPublisher=$publisher, currentPublisher=$currentPublisher"
                )
                return
            }
            val activeLyric = currentLyric
            if (publisher != null && stopId != null && activeLyric != null && activeLyric.id != stopId) {
                logger?.d(
                    TAG,
                    "忽略过期 onStop: publisher=$publisher, stopId=$stopId, currentId=${activeLyric.id}"
                )
                return
            }

            val shouldClear = when (stop.reason) {
                StopReason.CLEARED,
                StopReason.PROCESS_DIED,
                StopReason.ERROR -> true

                StopReason.STOPPED,
                null -> publisher == null
            }
            if (shouldClear) {
                val clearedTitle = activeLyric?.title?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                clearLocalState()
                if (stop.reason == StopReason.CLEARED && publisher != null && stopId != null && clearedTitle != null) {
                    clearedTrack = ClearedTrack(
                        publisher = publisher,
                        lyricId = stopId,
                        normalizedTitle = clearedTitle,
                    )
                }
                sink.onStop()
            } else if (activeLyric != null) {
                // 部分发布端/旧版协议在普通暂停时也会发 STOPPED；保留当前歌曲交由渲染层暂停策略处理。
                if (currentPlaying != false || currentActive != false || currentSpeed != 0f) {
                    currentPlaying = false
                    currentActive = false
                    currentSpeed = 0f
                    sink.onPlaybackStateChanged(isPlaying = false, playbackSpeed = 0f, isActive = false)
                }
            }
        }

        private fun isLateFrameAfterClear(publisher: String, lyric: Lyric): Boolean {
            val cleared = clearedTrack ?: return false
            if (cleared.publisher != publisher || cleared.lyricId != lyric.id) {
                clearedTrack = null
                return false
            }
            val sessionTitle = currentMediaTitle(publisher)
            val clearedTitle = cleared.normalizedTitle
            if (!sessionTitle.isNullOrEmpty() && !clearedTitle.isNullOrEmpty() && sessionTitle != clearedTitle) {
                return true
            }
            clearedTrack = null
            return false
        }

        private fun currentMediaTitle(packageName: String): String? = runCatching {
            val manager = application.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return null
            val matching = manager.getActiveSessions(listenerComponent)
                .filter { it.packageName == packageName }
            val controller = matching.firstOrNull {
                val state = it.playbackState?.state
                state == android.media.session.PlaybackState.STATE_PLAYING ||
                    state == android.media.session.PlaybackState.STATE_BUFFERING
            } ?: matching.singleOrNull() ?: return null
            controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()

        private fun clearLocalState() {
            currentPublisher = null
            currentLyric = null
            clearedTrack = null
            resetPlaybackState()
        }

        private fun resetPlaybackState() {
            currentPlaying = null
            currentActive = null
            currentSpeed = Float.NaN
        }
    }

    private fun toRichLyricLine(line: Line): RichLyricLine = RichLyricLine(
        begin = line.start,
        end = line.end,
        isAlignedRight = line.isDuet,
        text = line.text,
        words = line.words?.map { word ->
            LyricWord(begin = word.start, end = word.end, text = word.text)
        },
        translation = line.translation?.takeIf { it.isNotBlank() },
        translationWords = null,
        roma = line.phonetic?.takeIf { it.isNotBlank() }
    )

    companion object {
        private const val TAG = "SuperLyricSource"
        private const val V4_LATEST_FALLBACK_DELAY_MS = 250L
        private const val SPEED_EPSILON = 0.001f

        fun isServiceStatusReady(status: SuperLyric.ServiceStatus): Boolean = when (status) {
            SuperLyric.ServiceStatus.V5,
            SuperLyric.ServiceStatus.V4,
            SuperLyric.ServiceStatus.LEGACY -> true

            SuperLyric.ServiceStatus.UNAVAILABLE,
            SuperLyric.ServiceStatus.DENIED -> false
        }
    }
}
