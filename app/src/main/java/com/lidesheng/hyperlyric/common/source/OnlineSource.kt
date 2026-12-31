// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.lidesheng.hyperlyric.common.HyperLogger
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.parser.LrcParser
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import com.lidesheng.hyperlyric.lyric.source.LyricSource
import com.lidesheng.hyperlyric.feature.online.LrcCacheManager
import com.lidesheng.hyperlyric.feature.online.OnlineLyricTargeter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 统一的在线歌词源（仅限 App 进程调用，不注入 Root/SystemUI 渲染链路）。
 *
 * 与 LyriconSource / SuperLyricSource / MetadataSource 一样实现 [LyricSource]，
 * 通过 [LyricSessionArbiter] 输出统一的 [Song] 模型。
 */
class OnlineSource(
    private val context: Context,
    private val listenerComponent: ComponentName? = null,
    private val logger: HyperLogger? = null,
    private val titleWhitelistProvider: (() -> Set<String>)? = null
) : LyricSource {

    override val id = "online"
    override val displayName = "Online"

    override fun isAvailable(): Boolean = true

    private val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())

    private data class Session(
        val controller: MediaController,
        val callback: MediaController.Callback,
        var songKey: String = "",
        var fetchJob: Job? = null,
        var resolvedSong: Song? = null,
        var hasResult: Boolean = false
    )

    private class Run(val owner: LyricSessionArbiter, val scope: CoroutineScope) {
        val sessions = LinkedHashMap<MediaSession.Token, Session>()
        val destroyedTokens = HashSet<MediaSession.Token>()
        var listener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    }

    @Volatile
    private var activeRun: Run? = null

    override fun start(sink: LyricSink) {
        stop()
        val owner = LyricSessionArbiter(
            context = context,
            downstream = sink,
            sampleIntervalMs = 100L,
            sourceTracksMediaChanges = true,
            listenerComponent = listenerComponent,
            logger = logger
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val run = Run(owner, scope)
        activeRun = run
        owner.start()
        owner.execute {
            val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                if (activeRun === run) sync(run, controllers.orEmpty())
            }
            run.listener = sessionListener
            runCatching {
                manager.addOnActiveSessionsChangedListener(sessionListener, listenerComponent, handler)
                sync(run, manager.getActiveSessions(listenerComponent))
            }.onFailure { logger?.w(TAG, "媒体会话监听失败", it) }
        }
    }

    override fun stop() {
        val run = activeRun ?: return
        activeRun = null
        val cleanup = {
            run.listener?.let { try { manager.removeOnActiveSessionsChangedListener(it) } catch (_: Throwable) {} }
            run.sessions.values.forEach {
                it.fetchJob?.cancel()
                try { it.controller.unregisterCallback(it.callback) } catch (_: Throwable) {}
            }
            run.sessions.clear()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) cleanup() else handler.post { cleanup() }
        run.scope.cancel()
        run.owner.close()
    }

    private fun sync(run: Run, incomingControllers: List<MediaController>) {
        val controllers = incomingControllers.filter { it.sessionToken !in run.destroyedTokens }
        val owner = run.owner
        val sessions = run.sessions
        val tokens = controllers.map { it.sessionToken }.toSet()
        sessions.keys.filter { it !in tokens }.forEach { token ->
            sessions.remove(token)?.let {
                it.fetchJob?.cancel()
                try { it.controller.unregisterCallback(it.callback) } catch (_: Throwable) {}
            }
            owner.remove(token)
        }
        controllers.forEach { controller ->
            val token = controller.sessionToken
            if (token !in sessions) {
                val callback = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        if (activeRun === run && sessions[token]?.controller === controller) {
                            update(run, controller, metadata)
                        }
                    }

                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        if (activeRun === run && sessions[token]?.controller === controller) {
                            updatePlayback(run, controller, state)
                        }
                    }

                    override fun onSessionDestroyed() {
                        if (activeRun === run && sessions[token]?.controller === controller) {
                            run.destroyedTokens += token
                            sessions.remove(token)?.fetchJob?.cancel()
                            try { controller.unregisterCallback(this) } catch (_: Throwable) {}
                            owner.remove(token)
                        }
                    }
                }
                runCatching {
                    controller.registerCallback(callback, handler)
                    sessions[token] = Session(controller, callback)
                    update(run, controller, controller.metadata)
                }.onFailure { logger?.w(TAG, "媒体会话回调注册失败", it) }
            }
        }
    }

    private fun update(run: Run, controller: MediaController, metadata: MediaMetadata?) {
        val session = run.sessions[controller.sessionToken] ?: return
        if (metadata == null) return

        val pkg = controller.packageName ?: return
        val allowedByWhitelist = titleWhitelistProvider?.invoke()?.contains(pkg) ?: true
        if (!allowedByWhitelist) {
            session.fetchJob?.cancel()
            session.resolvedSong = null
            session.hasResult = false
            session.songKey = ""
            run.owner.remove(controller.sessionToken)
            return
        }
        val artist = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) }.getOrNull().orEmpty()
        val album = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) }.getOrNull().orEmpty()
        val duration = runCatching { metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) }.getOrDefault(0L)
        val title = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_TITLE) }.getOrNull()
            ?.lines()?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

        // 使用稳定的歌曲身份避免动态 title 变化触发重复联网请求
        val songKey = "$pkg-$artist-$album-$duration"
        if (songKey == session.songKey) {
            updatePlayback(run, controller, controller.playbackState)
            return
        }

        session.songKey = songKey
        session.resolvedSong = null
        session.hasResult = false
        session.fetchJob?.cancel()

        if (title.isBlank()) {
            run.owner.remove(controller.sessionToken)
            return
        }

        val token = controller.sessionToken
        session.fetchJob = run.scope.launch {
            val song = fetchSong(
                context = context,
                packageName = pkg,
                title = title,
                artist = artist,
                album = album,
                durationMs = duration,
                logger = logger
            )
            handler.post {
                if (activeRun !== run) return@post
                val current = run.sessions[token] ?: return@post
                if (current.songKey != songKey) return@post

                current.resolvedSong = song
                current.hasResult = true
                if (song == null) {
                    run.owner.remove(token)
                    return@post
                }
                val state = controller.playbackState
                run.owner.update(token, pkg, token) {
                    onSourceStateChanged(
                        true,
                        MediaIdentity(packageName = pkg, sessionToken = token, songId = song.id)
                    )
                    onSongChanged(song)
                    onMetadata(
                        LyricMediaMetadata(
                            sourceId = id,
                            packageName = pkg,
                            songId = song.id,
                            title = song.name,
                            artist = song.artist,
                            album = song.album,
                            duration = song.duration.takeIf { it > 0L },
                            sessionToken = token
                        )
                    )
                    onPlaybackStateChanged(
                        LyricPlaybackState.isAdvancing(state),
                        state?.playbackSpeed ?: Float.NaN,
                        LyricPlaybackState.isActive(state)
                    )
                }
            }
        }
    }

    private fun updatePlayback(run: Run, controller: MediaController, state: PlaybackState?) {
        val session = run.sessions[controller.sessionToken] ?: return
        if (!session.hasResult || session.resolvedSong == null) return
        val pkg = controller.packageName ?: return
        run.owner.update(controller.sessionToken, pkg, controller.sessionToken) {
            onPlaybackStateChanged(
                LyricPlaybackState.isAdvancing(state),
                state?.playbackSpeed ?: Float.NaN,
                LyricPlaybackState.isActive(state)
            )
        }
    }

    companion object {
        private const val TAG = "OnlineSource"

        suspend fun fetchSong(
            context: Context,
            packageName: String,
            title: String,
            artist: String,
            album: String = "",
            durationMs: Long = 0L,
            logger: HyperLogger? = null
        ): Song? = withContext(Dispatchers.IO) {
            logger?.d(TAG, "正在获取在线歌词: 标题=$title, 艺术家=$artist, pkg=$packageName, 时长=${durationMs}ms")

            val cachedLines = LrcCacheManager.getLyricFromCache(context, title, artist)
                ?.let { LrcParser.parseLines(it) }
                ?.takeIf { it.isNotEmpty() }

            val richLines: List<RichLyricLine>? = if (cachedLines != null) {
                logger?.d(TAG, "在线歌词缓存命中: 行数=${cachedLines.size}")
                cachedLines
            } else {
                logger?.d(TAG, "缓存未命中，开始在线搜索")
                val fetched = OnlineLyricTargeter.fetchBestLyric(
                    context = context,
                    pkgName = packageName,
                    title = title,
                    artist = artist,
                    durationMs = durationMs
                )
                if (!fetched.isNullOrEmpty()) {
                    val lrcString = buildLrcString(
                        fetched.mapNotNull { line ->
                            val text = line.text?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            line.begin to text
                        }
                    )
                    LrcCacheManager.saveLyricToCache(context, title, artist, lrcString)
                    fetched
                } else {
                    null
                }
            }

            richLines?.let {
                Song(
                    id = "$packageName-$artist-$album-$durationMs",
                    name = title,
                    artist = artist,
                    album = album,
                    duration = durationMs.coerceAtLeast(0L),
                    lyrics = it
                )
            }
        }

        private fun buildLrcString(lines: List<Pair<Long, String>>): String {
            return lines.joinToString("\n") { (totalMs, content) ->
                val min = totalMs / 60000
                val sec = (totalMs % 60000) / 1000
                val ms = (totalMs % 1000) / 10
                String.format("[%02d:%02d.%02d]%s", min, sec, ms, content)
            }
        }
    }
}
