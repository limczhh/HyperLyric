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
import com.lidesheng.hyperlyric.lyric.model.Song
import com.lidesheng.hyperlyric.lyric.parser.LrcParser
import com.lidesheng.hyperlyric.lyric.parser.LyricInfoParser
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import com.lidesheng.hyperlyric.lyric.source.LyricSource

/**
 * 统一的 Metadata 歌词源（App 侧与 SystemUI/Root 侧共用）。
 *
 * 优先级：lyricInfo > LYRIC > DISPLAY_DESCRIPTION。
 * 不把纯 title 当成有歌词资格（模块端无白名单，避免普通媒体会话劫持宿主）；
 * 应用端白名单场景下如需 title 兜底，由上层 Sink 自行处理。
 */
class MetadataSource(
    private val context: Context,
    private val listenerComponent: ComponentName? = null,
    private val logger: HyperLogger? = null
) : LyricSource {

    // 保留 "lyricinfo" 作为持久化 ID，兼容已有配置、备份与 AppFunction；展示名称统一为 Metadata。
    override val id = "lyricinfo"
    override val displayName = "Metadata"
    override fun isAvailable() = true

    enum class Tier(val priority: Int) {
        LYRIC_INFO(1),
        LYRIC(2),
        DISPLAY_DESCRIPTION(3),
        NONE(Int.MAX_VALUE)
    }

    data class Snapshot(
        val lyricInfoRaw: String? = null,
        val lyricRaw: String? = null,
        val displayDescriptionRaw: String? = null,
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val duration: Long = 0L,
        val mediaId: String? = null
    )

    data class Candidate(
        val tier: Tier,
        val raw: String?
    ) {
        val hash: Int = raw?.hashCode() ?: 0
    }

    data class ResolveResult(
        val tier: Tier,
        val rawHash: Int,
        val song: Song?,
        val songId: String? = null,
        val title: String? = null,
        val artist: String? = null,
        val album: String? = null
    )

    private val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val handler = Handler(Looper.getMainLooper())

    private data class Session(
        val controller: MediaController,
        val callback: MediaController.Callback,
        var resolvedTier: Tier = Tier.NONE,
        var resolvedHash: Int = 0,
        var failedTier: Tier = Tier.NONE,
        var failedHash: Int = 0,
        var hasConfirmedSource: Boolean = false,
        var mediaId: String? = null
    )

    private class Run(val owner: LyricSessionArbiter) {
        val sessions = LinkedHashMap<MediaSession.Token, Session>()
        val destroyedTokens = HashSet<MediaSession.Token>()
        var listener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    }

    @Volatile
    private var activeRun: Run? = null

    override fun start(sink: LyricSink) {
        val owner = LyricSessionArbiter(
            context = context,
            downstream = sink,
            sampleIntervalMs = 100L,
            sourceTracksMediaChanges = true,
            listenerComponent = listenerComponent,
            logger = logger
        )
        val run = Run(owner)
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
            run.listener?.let { runCatching { manager.removeOnActiveSessionsChangedListener(it) } }
            run.sessions.values.forEach { runCatching { it.controller.unregisterCallback(it.callback) } }
            run.sessions.clear()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) cleanup() else handler.post { cleanup() }
        run.owner.close()
    }

    private fun sync(run: Run, incomingControllers: List<MediaController>) {
        val controllers = incomingControllers.filter { it.sessionToken !in run.destroyedTokens }
        val owner = run.owner
        val sessions = run.sessions
        val tokens = controllers.map { it.sessionToken }.toSet()
        sessions.keys.filter { it !in tokens }.forEach { token ->
            sessions.remove(token)?.let { runCatching { it.controller.unregisterCallback(it.callback) } }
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
                            update(run, controller, controller.metadata)
                        }
                    }

                    override fun onSessionDestroyed() {
                        if (activeRun === run && sessions[token]?.controller === controller) {
                            run.destroyedTokens += token
                            sessions.remove(token)
                            runCatching { controller.unregisterCallback(this) }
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
        val owner = run.owner
        val session = run.sessions[controller.sessionToken] ?: return
        if (metadata == null) return

        val snapshot = extract(metadata)
        val mediaId = snapshot.mediaId
        val trackChanged = mediaId != null && session.mediaId != null && mediaId != session.mediaId
        if (trackChanged) {
            session.resolvedTier = Tier.NONE
            session.resolvedHash = 0
            session.failedTier = Tier.NONE
            session.failedHash = 0
            session.hasConfirmedSource = false
        }
        session.mediaId = mediaId ?: session.mediaId

        val candidate = selectBestCandidate(snapshot)
        val hasCandidate = candidate.tier != Tier.NONE
        val shouldResolve = when {
            !hasCandidate -> false
            !session.hasConfirmedSource -> {
                candidate.tier != session.failedTier || candidate.hash != session.failedHash
            }
            else -> {
                // 仅在出现更高优先级源，或同优先级内容真正变更时重新解析；单纯 title 变化不触发重解析。
                candidate.tier.priority < session.resolvedTier.priority ||
                    (candidate.tier == session.resolvedTier && candidate.hash != session.resolvedHash)
            }
        }

        val resolved = if (shouldResolve) {
            resolve(snapshot, acceptEmptyLyricInfoPayload = true)
        } else null

        if (resolved != null) {
            if (resolved.song != null) {
                session.resolvedTier = resolved.tier
                session.resolvedHash = resolved.rawHash
                session.failedTier = Tier.NONE
                session.failedHash = 0
                session.hasConfirmedSource = true
            } else {
                session.failedTier = candidate.tier
                session.failedHash = candidate.hash
                if (trackChanged) {
                    session.hasConfirmedSource = false
                }
            }
        }

        val state = controller.playbackState
        logger?.d(
            TAG,
            "媒体回调: package=${controller.packageName}, mediaId=$mediaId, " +
                "candidateTier=${candidate.tier}, sourceAvailable=${session.hasConfirmedSource}, " +
                "playbackState=${state?.state}"
        )
        if (!session.hasConfirmedSource) {
            owner.remove(controller.sessionToken)
            return
        }
        owner.update(controller.sessionToken, controller.packageName, controller.sessionToken) {
            onSourceStateChanged(
                true,
                MediaIdentity(
                    packageName = controller.packageName,
                    sessionToken = controller.sessionToken,
                    mediaId = session.mediaId
                )
            )
            if (resolved?.song != null) {
                onSongChanged(resolved.song)
                onMetadata(
                    LyricMediaMetadata(
                        sourceId = id,
                        packageName = controller.packageName,
                        songId = resolved.songId,
                        title = resolved.title,
                        artist = resolved.artist,
                        album = resolved.album,
                        duration = snapshot.duration.takeIf { it > 0L },
                        sessionToken = controller.sessionToken,
                        mediaId = session.mediaId
                    )
                )
            }
            onPlaybackStateChanged(
                LyricPlaybackState.isAdvancing(state),
                state?.playbackSpeed ?: Float.NaN,
                LyricPlaybackState.isActive(state)
            )
        }
    }

    companion object {
        private const val TAG = "MetadataSource"

        fun extract(metadata: MediaMetadata): Snapshot {
            val lyricInfoRaw = runCatching {
                metadata.description.extras?.getString("lyricInfo")
                    ?: metadata.description.extras?.getString("lyricinfo")
                    ?: metadata.getString("lyricInfo")
                    ?: metadata.getString("lyricinfo")
            }.getOrNull()
            val lyricRaw = runCatching { metadata.getString("android.media.metadata.LYRIC") }.getOrNull()
            val displayDescriptionRaw = runCatching {
                metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)
            }.getOrNull()
            val title = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_TITLE) }.getOrNull()
            val artist = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) }.getOrNull()
            val album = runCatching { metadata.getString(MediaMetadata.METADATA_KEY_ALBUM) }.getOrNull()
            val duration = runCatching { metadata.getLong(MediaMetadata.METADATA_KEY_DURATION) }.getOrDefault(0L)
            val mediaId = runCatching {
                metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)?.takeIf { it.isNotBlank() }
            }.getOrNull()

            return Snapshot(
                lyricInfoRaw = lyricInfoRaw,
                lyricRaw = lyricRaw,
                displayDescriptionRaw = displayDescriptionRaw,
                title = title,
                artist = artist,
                album = album,
                duration = duration.coerceAtLeast(0L),
                mediaId = mediaId
            )
        }

        fun selectBestCandidate(snapshot: Snapshot): Candidate {
            val lyricInfo = snapshot.lyricInfoRaw?.takeIf { it.isNotBlank() }
            if (lyricInfo != null) return Candidate(Tier.LYRIC_INFO, lyricInfo)

            val lyricRaw = snapshot.lyricRaw?.takeIf { it.isNotBlank() }
            if (lyricRaw != null) return Candidate(Tier.LYRIC, lyricRaw)

            val displayDescRaw = snapshot.displayDescriptionRaw?.takeIf { it.isNotBlank() }
            if (displayDescRaw != null) return Candidate(Tier.DISPLAY_DESCRIPTION, displayDescRaw)

            return Candidate(Tier.NONE, null)
        }

        /**
         * 解析快照中的最高优先级可用歌词。
         *
         * @param acceptEmptyLyricInfoPayload 为 true 时（如 Root 侧语义），
         *   合法但无歌词行的 lyricInfo JSON 仍视为确认源所有权。
         */
        fun resolve(snapshot: Snapshot, acceptEmptyLyricInfoPayload: Boolean = false): ResolveResult {
            val lyricInfo = snapshot.lyricInfoRaw?.takeIf { it.isNotBlank() }
            if (lyricInfo != null) {
                val payload = runCatching { LyricInfoParser.parsePayload(lyricInfo) }.getOrNull()
                if (payload != null) {
                    val hasLines = !payload.song.lyrics.isNullOrEmpty()
                    if (hasLines || acceptEmptyLyricInfoPayload) {
                        return ResolveResult(
                            tier = Tier.LYRIC_INFO,
                            rawHash = lyricInfo.hashCode(),
                            song = payload.song,
                            songId = payload.songId,
                            title = payload.title,
                            artist = payload.artist,
                            album = payload.album
                        )
                    }
                }
            }

            val lyricRaw = snapshot.lyricRaw?.takeIf { it.isNotBlank() }
            if (lyricRaw != null) {
                val song = runCatching {
                    LrcParser.parseSong(
                        lrcText = lyricRaw,
                        id = snapshot.mediaId,
                        duration = snapshot.duration
                    )
                }.getOrNull()
                if (song != null) {
                    return ResolveResult(
                        tier = Tier.LYRIC,
                        rawHash = lyricRaw.hashCode(),
                        song = song,
                        songId = snapshot.mediaId
                    )
                }
            }

            val displayDescRaw = snapshot.displayDescriptionRaw?.takeIf { it.isNotBlank() }
            if (displayDescRaw != null) {
                val song = runCatching {
                    LrcParser.parseSong(
                        lrcText = displayDescRaw,
                        id = snapshot.mediaId,
                        duration = snapshot.duration
                    )
                }.getOrNull()
                if (song != null) {
                    return ResolveResult(
                        tier = Tier.DISPLAY_DESCRIPTION,
                        rawHash = displayDescRaw.hashCode(),
                        song = song,
                        songId = snapshot.mediaId
                    )
                }
            }

            val fallback = selectBestCandidate(snapshot)
            return ResolveResult(
                tier = fallback.tier,
                rawHash = fallback.hash,
                song = null,
                songId = snapshot.mediaId
            )
        }
    }
}
