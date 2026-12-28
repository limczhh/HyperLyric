package com.lidesheng.hyperlyric.feature.notification

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.toColorInt
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.source.MetadataSource
import com.lidesheng.hyperlyric.feature.lyric.ConfigRepository
import com.lidesheng.hyperlyric.feature.lyric.DynamicLyricData
import com.lidesheng.hyperlyric.feature.lyric.LrcLine
import com.lidesheng.hyperlyric.feature.media.SyncData
import com.lidesheng.hyperlyric.feature.scheduler.LyricScheduler
import com.lidesheng.hyperlyric.feature.scheduler.LyricSchedulerListener
import com.lidesheng.hyperlyric.feature.source.ServiceSourceManager
import com.lidesheng.hyperlyric.feature.utils.AlbumImageHelper
import com.lidesheng.hyperlyric.utils.LogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

class AppLyricSink(
    private val context: Context,
    private val scope: CoroutineScope,
    private val notificationPresenter: NotificationPresenter
) : LyricSchedulerListener {
    private var currentSongIdentifier = ""
    private var cachedNotificationEnabled = false
    private var lastPermissionCheckTime = 0L
    private val permissionCheckInterval = 30_000L

    private var cachedLyricLines: List<LrcLine>? = null
    private var cachedLyricSourceType: Int = -1
    private var cachedMetadataTier: MetadataSource.Tier = MetadataSource.Tier.NONE
    private var cachedLyricHash: Int = 0
    private var cachedFailedMetadataTier: MetadataSource.Tier = MetadataSource.Tier.NONE
    private var cachedFailedLyricHash: Int = 0

    private val sourceManager = ServiceSourceManager(context)
    private val lyricScheduler = LyricScheduler(context, scope, this)

    private var collectJob: Job? = null
    private var fetchJob: Job? = null
    private var isCurrentlyPlaying: Boolean = false
    private var lastDispatchedLrc: String = ""
    private var currentSyncData: SyncData? = null

    fun startCollecting(lyricUpdateFlow: Flow<SyncData>, @Suppress("UNUSED_PARAMETER") newSongFlow: Flow<Unit>) {
        collectJob = scope.launch(Dispatchers.Default) {
            lyricUpdateFlow.conflate().collectLatest { data -> processSyncData(data) }
        }
    }

    fun stop() {
        collectJob?.cancel()
        collectJob = null
        fetchJob?.cancel()
        fetchJob = null
        lyricScheduler.stop()
    }

    fun clearState() {
        fetchJob?.cancel()
        fetchJob = null
        currentSongIdentifier = ""
        isCurrentlyPlaying = false
        resetLyricCache()
        lastDispatchedLrc = ""
        lyricScheduler.stop()
        DynamicLyricData.updateLoadingAlbumArt(false)
        DynamicLyricData.updateFetchingLyrics(false)
        DynamicLyricData.updateAnchor(0L, false)
        DynamicLyricData.updateRightTitles(" ", " ", " ", " ", 0L, false, "")
        notificationPresenter.clearNotifications()
    }

    private fun resetLyricCache() {
        cachedLyricLines = null
        cachedLyricSourceType = -1
        cachedMetadataTier = MetadataSource.Tier.NONE
        cachedLyricHash = 0
        cachedFailedMetadataTier = MetadataSource.Tier.NONE
        cachedFailedLyricHash = 0
    }

    private suspend fun processSyncData(data: SyncData) {
        if (data.currentPackageName.isEmpty()) {
            clearState()
            return
        }

        val sp = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val enableDynamicIsland = sp.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND)
        val pauseListening = !enableDynamicIsland
        val isWhitelisted = ConfigRepository.whitelistState.value.contains(data.currentPackageName)
        LogManager.d("AppLyricSink", "processSyncData: 超级岛开关=$enableDynamicIsland, 白名单通过=$isWhitelisted, pkg=${data.currentPackageName}")

        if (pauseListening || !isWhitelisted) {
            isCurrentlyPlaying = false
            DynamicLyricData.updateAnchor(data.position, false, data.speed)
            DynamicLyricData.updateRightTitles(
                islandText = " ",
                notificationText = " ",
                newSongLyric = " ",
                newSongInfo = " ",
                newDuration = 0L,
                newIsPlaying = false,
                newPackageName = data.currentPackageName
            )
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastPermissionCheckTime > permissionCheckInterval) {
            cachedNotificationEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            lastPermissionCheckTime = now
        }
        if (!cachedNotificationEnabled) {
            LogManager.w("AppLyricSink", "通知权限未授予，跳过处理")
            return
        }

        DynamicLyricData.updateAnchor(data.position, data.isPlaying, data.speed)

        val isSongChanged = data.isNewSong || currentSongIdentifier != data.identifier

        if (isSongChanged) {
            val progressColorEnabled = sp.getBoolean(ServiceConstants.KEY_NOTIFICATION_PROGRESS_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_COLOR)
            val highlightColorEnabled = sp.getBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR)
            val songInfoHighlightColorEnabled = sp.getBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR)

            val shouldExtract = progressColorEnabled || highlightColorEnabled || songInfoHighlightColorEnabled

            val colors = if (shouldExtract) {
                AlbumImageHelper.extractColors(data.albumBitmap)
            } else {
                val default = "#E0E0E0".toColorInt()
                AlbumImageHelper.ExtractedColors(default, default)
            }
            LogManager.d("AppLyricSink", "正在提取封面取色: 主色=${String.format("#%06X", 0xFFFFFF and colors.main)}, 次色=${String.format("#%06X", 0xFFFFFF and colors.secondary)}")
            DynamicLyricData.updateColor(colors.main, colors.secondary)
        }

        // 1. 新歌初始化与缓存清空
        if (isSongChanged) {
            fetchJob?.cancel()
            fetchJob = null
            resetLyricCache()
            currentSongIdentifier = data.identifier
            lyricScheduler.stop()

            // 一切歌，就发送 艺术家 - 标题 的通知，当作占位符
            val placeholder = if (data.identityArtist.isNotBlank()) {
                "${data.identityArtist} - ${data.identityTitle}"
            } else {
                data.identityTitle
            }
            lastDispatchedLrc = placeholder
            notificationPresenter.dispatchLyricContent(placeholder, data, false)
            notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
        }

        val playStateChanged = data.isPlaying != isCurrentlyPlaying
        isCurrentlyPlaying = data.isPlaying
        currentSyncData = data

        val rawLyricSource = sp.getInt(ServiceConstants.KEY_SERVICE_LYRIC_SOURCE, ServiceConstants.DEFAULT_SERVICE_LYRIC_SOURCE)
        val lyricSource = ServiceConstants.normalizeLyricSource(rawLyricSource)
        if (cachedLyricSourceType != lyricSource) {
            fetchJob?.cancel()
            fetchJob = null
            resetLyricCache()
            cachedLyricSourceType = lyricSource
        }

        if (lyricSource == ServiceConstants.LYRIC_SOURCE_ONLINE) {
            handleOnlineSource(data, isSongChanged, playStateChanged)
        } else {
            handleMetadataSource(data, isSongChanged, playStateChanged)
        }
    }

    private fun handleMetadataSource(
        data: SyncData,
        isSongChanged: Boolean,
        playStateChanged: Boolean
    ) {
        val snapshot = MetadataSource.Snapshot(
            lyricInfoRaw = data.lyricInfoRaw,
            lyricRaw = data.lyricRaw,
            displayDescriptionRaw = data.displayDescriptionRaw,
            title = data.identityTitle,
            artist = data.identityArtist,
            album = data.identityAlbum,
            duration = data.duration
        )
        val candidate = MetadataSource.selectBestCandidate(snapshot)
        val hasCandidate = candidate.tier != MetadataSource.Tier.NONE
        val hasActiveLines = !cachedLyricLines.isNullOrEmpty()

        val shouldResolve = when {
            !hasCandidate -> false
            fetchJob != null && fetchJob?.isActive == true -> {
                // 仅当出现更高优先级的源时才打断当前解析任务
                candidate.tier.priority < cachedMetadataTier.priority
            }
            !hasActiveLines -> {
                // 当前无滚动歌词：只有新出现的候选与上次失败的 (tier, hash) 不同时才尝试解析
                candidate.tier != cachedFailedMetadataTier || candidate.hash != cachedFailedLyricHash
            }
            else -> {
                // 当前已有滚动歌词：仅在优先级提升，或同一优先级内容真正变化时重新解析
                // 单纯 title 变化不会触发重新解析
                candidate.tier.priority < cachedMetadataTier.priority ||
                    (candidate.tier == cachedMetadataTier && candidate.hash != cachedLyricHash)
            }
        }

        if (shouldResolve) {
            fetchJob?.cancel()
            val targetSongId = data.identifier
            cachedMetadataTier = candidate.tier
            fetchJob = scope.launch(Dispatchers.IO) {
                val result = MetadataSource.resolve(snapshot, acceptEmptyLyricInfoPayload = false)
                if (currentSongIdentifier != targetSongId) return@launch

                val lines = result.song?.lyrics
                    ?.mapNotNull { line ->
                        val text = line.text?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        LrcLine(line.begin, text)
                    }
                    ?.takeIf { it.isNotEmpty() }

                if (!lines.isNullOrEmpty()) {
                    cachedLyricLines = lines
                    cachedMetadataTier = result.tier
                    cachedLyricHash = result.rawHash
                    cachedFailedMetadataTier = MetadataSource.Tier.NONE
                    cachedFailedLyricHash = 0
                    lastDispatchedLrc = ""
                    lyricScheduler.updateLyrics(lines, isSongChanged)
                    val latestData = currentSyncData ?: data
                    lyricScheduler.updateSyncData(latestData)
                    lyricScheduler.startSchedulers(isSongChanged = true, playStateChanged = true)
                    notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
                } else {
                    cachedFailedMetadataTier = candidate.tier
                    cachedFailedLyricHash = candidate.hash
                    if (cachedLyricLines == null) {
                        cachedLyricLines = emptyList()
                        lyricScheduler.updateLyrics(null, isSongChanged)
                    }
                }
            }
        } else if (!hasCandidate && cachedLyricLines == null) {
            // 没有任何歌词字段，直接走 title 兜底通道
            cachedLyricLines = emptyList()
        }

        dispatchCachedOrFallback(
            data = data,
            isSongChanged = isSongChanged,
            playStateChanged = playStateChanged,
            useTitleFallback = true
        )
    }

    private fun handleOnlineSource(
        data: SyncData,
        isSongChanged: Boolean,
        playStateChanged: Boolean
    ) {
        val needFetchLyrics = cachedLyricLines == null && fetchJob == null
        if (needFetchLyrics) {
            val source = sourceManager.getSource(ServiceConstants.LYRIC_SOURCE_ONLINE)
            val targetSongId = data.identifier
            fetchJob?.cancel()
            fetchJob = scope.launch(Dispatchers.IO) {
                DynamicLyricData.updateFetchingLyrics(true)
                val rawLines = source.getLyrics(data)
                DynamicLyricData.updateFetchingLyrics(false)

                if (currentSongIdentifier == targetSongId) {
                    if (!rawLines.isNullOrEmpty()) {
                        cachedLyricLines = rawLines
                        lastDispatchedLrc = ""
                        lyricScheduler.updateLyrics(rawLines, isSongChanged)
                        val latestData = currentSyncData ?: data
                        lyricScheduler.updateSyncData(latestData)
                        lyricScheduler.startSchedulers(isSongChanged = true, playStateChanged = true)
                        notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
                    } else {
                        cachedLyricLines = emptyList()
                        lyricScheduler.updateLyrics(null, isSongChanged)

                        val noLyricText = context.getString(com.lidesheng.hyperlyric.R.string.no_lyric_data)
                        lastDispatchedLrc = noLyricText
                        notificationPresenter.dispatchLyricContent(noLyricText, data, false)
                        notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
                    }
                }
            }
        }

        dispatchCachedOrFallback(
            data = data,
            isSongChanged = isSongChanged,
            playStateChanged = playStateChanged,
            useTitleFallback = false
        )
    }

    private fun dispatchCachedOrFallback(
        data: SyncData,
        isSongChanged: Boolean,
        playStateChanged: Boolean,
        useTitleFallback: Boolean
    ) {
        val linesCache = cachedLyricLines ?: return
        if (linesCache.isNotEmpty()) {
            lyricScheduler.updateSyncData(data)
            lyricScheduler.startSchedulers(isSongChanged, playStateChanged)
            return
        }

        val fallbackText = if (useTitleFallback) {
            data.dynamicTitle
        } else {
            context.getString(com.lidesheng.hyperlyric.R.string.no_lyric_data)
        }
        val textChanged = fallbackText != lastDispatchedLrc
        if (isSongChanged || playStateChanged || textChanged) {
            lastDispatchedLrc = fallbackText
            notificationPresenter.dispatchLyricContent(fallbackText, data, false)
            notificationPresenter.updateState(DynamicLyricData.currentState, force = isSongChanged || playStateChanged)
        }

        if (isSongChanged || playStateChanged) {
            lyricScheduler.updateSyncData(data)
            lyricScheduler.startSchedulers(isSongChanged, playStateChanged)
        }
    }

    override fun onLyricTick(lyricText: String, data: SyncData) {
        notificationPresenter.dispatchLyricContent(lyricText, data, true)
        notificationPresenter.updateState(DynamicLyricData.currentState, force = true)
    }

    override fun onProgressTick(progressPercent: Float) {
        DynamicLyricData.emitProgress(progressPercent)
    }
}
