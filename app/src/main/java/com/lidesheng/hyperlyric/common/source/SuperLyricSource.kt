// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.app.Application
import android.content.ComponentName
import com.hchen.superlyricapi.LyricListener
import com.hchen.superlyricapi.LyricView
import com.hchen.superlyricapi.Receiver
import com.hchen.superlyricapi.SessionSnapshot
import com.hchen.superlyricapi.SuperLyric
import com.hchen.superlyricapi.model.Line
import com.hchen.superlyricapi.model.Lyric
import com.hchen.superlyricapi.model.PlaybackState
import com.hchen.superlyricapi.model.Stop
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

    private inner class Session(
        application: Application,
        sink: LyricSink,
    ) {
        private val closed = AtomicBoolean(false)
        private val registered = AtomicBoolean(false)
        private val receivedCallback = AtomicBoolean(false)
        private val reportedPublishers = ConcurrentHashMap.newKeySet<String>()

        // 仅在 arbiter 主线程串行访问，记录各发布端最近一次下发的不可变 Lyric 文档实例
        private val lastLyrics = HashMap<String, Lyric>()

        @Volatile
        private var pendingTask: ScheduledFuture<*>? = null

        private val executor: ScheduledExecutorService =
            Executors.newSingleThreadScheduledExecutor { runnable ->
                Thread(runnable, "HyperLyric-SuperLyric").apply { isDaemon = true }
            }

        private val arbiter = LyricSessionArbiter(
            context = application,
            downstream = sink,
            sampleIntervalMs = 100L,
            listenerComponent = listenerComponent,
            logger = logger,
            onOwnerRemoved = { key -> lastLyrics.remove(key) }
        )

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
                arbiter.update(publisher, publisher) {
                    applyLyricView(publisher, view)
                }
            }

            override fun onStop(stop: Stop) {
                if (!isActive()) return
                receivedCallback.set(true)
                val publisher = stop.publisher?.takeIf { it.isNotBlank() }
                logger?.d(TAG, "onStop: publisher=${publisher ?: "<all>"}, reason=${stop.reason}")
                if (publisher != null) {
                    arbiter.update(publisher, publisher) {
                        lastLyrics.remove(publisher)
                        onPlaybackStateChanged(isPlaying = false, playbackSpeed = 0f, isActive = false)
                    }
                } else {
                    arbiter.execute {
                        lastLyrics.clear()
                        arbiter.clear()
                    }
                }
            }
        }

        fun isActive(): Boolean = activeSession === this && !closed.get()

        fun start() {
            arbiter.start()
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
            arbiter.close()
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
                    val status = runCatching { SuperLyric.status() }.getOrDefault(SuperLyric.ServiceStatus.UNAVAILABLE)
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
            // v4/v5 服务端注册时会自动推一帧 FULL；仅在短时间内未收到任何回调时补拉 latest()，
            // Legacy 3.x (apiVersion == 0) 则立即补拉。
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

        private fun LyricSink.applyLyricView(publisher: String, view: LyricView) {
            val lyric = view.lyric
            val songId = lyric.id.takeIf { it.isNotBlank() }
            onSourceStateChanged(true, MediaIdentity(packageName = publisher, songId = songId))

            // SuperLyricApi 的 LyricCache 在 STATE 帧间复用同一 Lyric 实例；仅文档变更时重转 Song
            if (lastLyrics[publisher] !== lyric) {
                lastLyrics[publisher] = lyric
                val title = lyric.title.takeIf { it.isNotBlank() }
                val artist = lyric.artist.takeIf { it.isNotBlank() }
                val album = lyric.album.takeIf { it.isNotBlank() }
                val duration = lyric.duration.coerceAtLeast(0L)

                onSongChanged(
                    Song(
                        id = songId,
                        name = title,
                        artist = artist,
                        album = album,
                        duration = duration,
                        lyrics = lyric.lines.map(::toRichLyricLine)
                    )
                )
                onMetadata(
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
            val speed = if (view.speed > 0f) view.speed else 1f
            onPlaybackStateChanged(isPlaying = isPlaying, playbackSpeed = speed, isActive = isActive)

            val position = view.positionAt()
            if (position >= 0L) {
                onPositionChanged(position, speed)
            }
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

        fun isServiceStatusReady(status: SuperLyric.ServiceStatus): Boolean = when (status) {
            SuperLyric.ServiceStatus.V5,
            SuperLyric.ServiceStatus.V4,
            SuperLyric.ServiceStatus.LEGACY -> true

            SuperLyric.ServiceStatus.UNAVAILABLE,
            SuperLyric.ServiceStatus.DENIED -> false
        }
    }
}
