package com.lidesheng.hyperlyric.feature.notification

import android.app.Notification
import android.app.NotificationManager
import com.lidesheng.hyperlyric.utils.LogManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.PowerManager
import android.view.KeyEvent
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.feature.notification.LyricSplitter
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.feature.lyric.DynamicLyricData
import com.lidesheng.hyperlyric.feature.media.SyncData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.lidesheng.hyperlyric.utils.shizuku.ShizukuManager
import com.lidesheng.hyperlyric.feature.notification.NotificationBuilder

/**
 * 通知展示调度中心。
 *
 * 息屏降频优化和通知发射逻辑。LiveLyricService 仅在开关打开时，
 *
 * 管理播控广播接收器 (ACTION_TOGGLE_PLAYBACK)
 */
class NotificationPresenter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val lyricSplitter: LyricSplitter
) {
    private val notificationManager by lazy { context.getSystemService(NotificationManager::class.java) }
    private val prefs by lazy { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
    private val powerManager by lazy { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    private var lastUiState: NotificationBuilder.UiState? = null
    private var pauseDebounceJob: Job? = null
    private val pauseDebounceMs = 150L

    private var networkCutJob: Job? = null
    private val networkCutMutex = kotlinx.coroutines.sync.Mutex()
    private val networkCutDurationMs = 100L
    private var networkCutSeq = 0L

    @Volatile
    private var prefSnapshot = readPrefSnapshot()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        prefSnapshot = readPrefSnapshot()
    }

    private data class PrefSnapshot(
        val dynamicIslandEnabled: Boolean,
        val bypassFocusLimitEnabled: Boolean,
        val disableLyricSplit: Boolean,
        val notificationType: Int,
        val islandLeftIconStyle: Int,
        val focusNotificationType: Int,
        val showAlbumArt: Boolean,
        val highlightColorEnabled: Boolean,
        val songInfoHighlightColorEnabled: Boolean,
        val progressColorEnabled: Boolean,
        val focusShowNotification: Boolean,
        val showProgress: Boolean,
        val limitMaxWidth: Boolean,
        val maxWidth: Int,
        val titleStyle: Int
    )

    private fun readPrefSnapshot(): PrefSnapshot = PrefSnapshot(
        dynamicIslandEnabled = prefs.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND),
        bypassFocusLimitEnabled = prefs.getBoolean(ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT, ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT),
        disableLyricSplit = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT),
        notificationType = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_TYPE, ServiceConstants.DEFAULT_NOTIFICATION_TYPE),
        islandLeftIconStyle = prefs.getInt(ServiceConstants.KEY_ISLAND_LEFT_ICON, ServiceConstants.DEFAULT_ISLAND_LEFT_ICON),
        focusNotificationType = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE, ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_STYLE),
        showAlbumArt = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ALBUM, ServiceConstants.DEFAULT_NOTIFICATION_ALBUM),
        highlightColorEnabled = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR),
        songInfoHighlightColorEnabled = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR),
        progressColorEnabled = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_PROGRESS_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_COLOR),
        focusShowNotification = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW, ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_SHOW),
        showProgress = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_SHOW_PROGRESS, ServiceConstants.DEFAULT_NOTIFICATION_SHOW_PROGRESS),
        limitMaxWidth = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH),
        maxWidth = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_MAX_WIDTH),
        titleStyle = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE, ServiceConstants.DEFAULT_NOTIFICATION_TITLE_STYLE)
    )

    private val isBypassFocusLimitEnabled: Boolean
        get() = prefSnapshot.bypassFocusLimitEnabled

    private val isDisableLyricSplit: Boolean
        get() = prefSnapshot.disableLyricSplit

    private val notificationType: Int
        get() = prefSnapshot.notificationType

    // ─── 播控广播接收器 ───────────────────────────────────
    private val playbackToggleReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == "com.lidesheng.hyperlyric.ACTION_TOGGLE_PLAYBACK") {
                val audioManager = ctx?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val eventTime = android.os.SystemClock.uptimeMillis()
                val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                audioManager?.dispatchMediaKeyEvent(downEvent)
                val upEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                audioManager?.dispatchMediaKeyEvent(upEvent)
            }
        }
    }

    // ─── 生命周期 ─────────────────────────────────────────

    fun register() {
        val filter = IntentFilter("com.lidesheng.hyperlyric.ACTION_TOGGLE_PLAYBACK")
        context.registerReceiver(playbackToggleReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        prefSnapshot = readPrefSnapshot()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        NotificationBuilder.createNotificationChannel(context, notificationManager)
    }

    fun unregister() {
        try {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        } catch (_: Exception) {
        }
        try {
            context.unregisterReceiver(playbackToggleReceiver)
        } catch (e: Exception) {
            LogManager.w("NotificationPresenter", "注销播放控制接收器失败", e)
        }
        pauseDebounceJob?.cancel()
        pauseDebounceJob = null
    }

    // ─── 核心入口：接收数据并决定是否发射通知 ──────────────

    /**
     * 由 LiveLyricService 在每次状态变更时调用。
     * 内部完成：开关检查、白名单过滤、状态去重、息屏降频、防抖，最终发射通知。
     */
    fun updateState(globalState: com.lidesheng.hyperlyric.feature.lyric.LyricState, force: Boolean) {
        if (globalState.targetPackageName.isEmpty()) {
            clearNotifications()
            return
        }

        val snap = prefSnapshot
        if (!snap.dynamicIslandEnabled) {
            clearNotifications()
            return
        }

        val duration = globalState.duration
        val safeDuration = if (duration > 0) duration else 100L
        val currentPos = with(DynamicLyricData) { globalState.getCurrentPosition() }.coerceIn(0, safeDuration)
        val progressPercent = if (safeDuration > 1000) ((currentPos.toDouble() / safeDuration.toDouble()) * 100).roundToInt().coerceIn(0, 100) else 0

        val currentUiState = NotificationBuilder.UiState(
            title = globalState.islandTitleRight,
            songLyric = globalState.songLyric,
            songInfo = globalState.songInfo,
            islandTitleLeft = globalState.islandTitleLeft,
            notificationTitleLeft = globalState.notificationTitleLeft,
            notificationTitleRight = globalState.notificationTitleRight,
            albumBitmap = globalState.albumBitmap?.takeIf { !it.isRecycled },
            color = globalState.albumColor,
            colorEnd = globalState.albumColorEnd,
            progress = progressPercent,
            isPlaying = globalState.isPlaying,
            targetPackageName = globalState.targetPackageName,
            showIslandLeftAlbum = globalState.showIslandLeftAlbum,
            disableLyricSplit = snap.disableLyricSplit,
            notificationAlbumBitmap = globalState.notificationAlbumBitmap?.takeIf { !it.isRecycled },
            notificationAlbumBitmapCircular = globalState.notificationAlbumBitmapCircular?.takeIf { !it.isRecycled },
            islandLeftIconStyle = snap.islandLeftIconStyle,
            focusNotificationType = snap.focusNotificationType,
            showAlbumArt = snap.showAlbumArt,
            highlightColorEnabled = snap.highlightColorEnabled,
            songInfoHighlightColorEnabled = snap.songInfoHighlightColorEnabled,
            progressColorEnabled = snap.progressColorEnabled,
            focusShowNotification = snap.focusShowNotification
        )

        val isScreenOn = powerManager?.isInteractive == true
        val showProgressSetting = snap.showProgress

        if (!force && lastUiState != null) {
            if (currentUiState == lastUiState) {
                LogManager.d("NotificationPresenter", "updateState 跳过: 状态未变化")
                return
            }
            val progressOnly = currentUiState.isProgressOnlyChange(lastUiState!!)
            if (progressOnly) {
                // 如果当前关闭了进度条显示，或者屏幕处于关闭状态，则不因进度变化触发通知
                if (!showProgressSetting || !isScreenOn) {
                    LogManager.d("NotificationPresenter", "updateState 跳过: 仅进度变化, 进度条开关=$showProgressSetting, 屏幕=$isScreenOn")
                    return
                }
            }
            LogManager.d("NotificationPresenter", "updateState: 强制=$force, 仅进度变化=$progressOnly, 播放中=${currentUiState.isPlaying}")
        }

        if (currentUiState.isPlaying) {
            pauseDebounceJob?.cancel()
            pauseDebounceJob = null

            dispatchNotifications(currentUiState, safeDuration, isScreenOn)
            lastUiState = currentUiState
        } else {
            lastUiState = currentUiState
            if (pauseDebounceJob == null || pauseDebounceJob?.isActive != true) {
                pauseDebounceJob = scope.launch {
                    delay(pauseDebounceMs)
                    if (DynamicLyricData.currentState.isPlaying) return@launch
                    clearNotifications()
                }
            }
        }
    }

    // ─── 内部方法 ─────────────────────────────────────────

    private fun NotificationBuilder.UiState.isProgressOnlyChange(other: NotificationBuilder.UiState): Boolean {
        return progress != other.progress &&
                focusShowNotification == other.focusShowNotification &&
                title == other.title &&
                islandTitleLeft == other.islandTitleLeft &&
                notificationTitleLeft == other.notificationTitleLeft &&
                notificationTitleRight == other.notificationTitleRight &&
                songLyric == other.songLyric &&
                songInfo == other.songInfo &&
                isPlaying == other.isPlaying &&
                showIslandLeftAlbum == other.showIslandLeftAlbum &&
                islandLeftIconStyle == other.islandLeftIconStyle
    }

    private fun dispatchNotifications(uiState: NotificationBuilder.UiState, duration: Long, isScreenOn: Boolean) {
        val snap = prefSnapshot
        val actualShowProgress = isScreenOn && snap.showProgress
        LogManager.d("NotificationPresenter", "正在发送通知: 类型=${if (snap.notificationType == 1) "焦点" else "普通"}, bypass=${snap.bypassFocusLimitEnabled}, 进度=$actualShowProgress")

        when (snap.notificationType) {
            0 -> {
                // 实时通知
                val notification = NotificationBuilder.buildNormalNotification(context, uiState, duration, actualShowProgress)
                notifyWrapper(NotificationBuilder.NORMAL_NOTIFICATION_ID, notification)
                NotificationBuilder.cancelFocusNotification(notificationManager)
            }
            1 -> {
                // 焦点通知
                val focusNotification = NotificationBuilder.buildFocusNotification(context, uiState, actualShowProgress)
                if (isBypassFocusLimitEnabled) {
                    networkCutJob?.cancel()
                    val seq = ++networkCutSeq
                    networkCutJob = scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        networkCutMutex.lock()
                        try {
                            // 1. 闪断 XMSF 联网
                            ShizukuManager.setXmsfNetworkingEnabled(context, false)
                            
                            // 2. 极速在主线程发射通知
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                notifyWrapper(NotificationBuilder.FOCUS_NOTIFICATION_ID, focusNotification)
                            }
                            
                            // 3. 保持盲区防抖窗口 (100ms)
                            try {
                                kotlinx.coroutines.delay(networkCutDurationMs)
                            } catch (_: kotlinx.coroutines.CancellationException) {
                                // 被新发生的发送任务 cancel，自动延续断网状态
                            }
                            
                            // 4. 到期安全自动恢复网络
                            if (seq == networkCutSeq) {
                                ShizukuManager.setXmsfNetworkingEnabled(context, true)
                            }
                        } finally {
                            networkCutMutex.unlock()
                        }
                    }
                } else {
                    notifyWrapper(NotificationBuilder.FOCUS_NOTIFICATION_ID, focusNotification)
                }
                NotificationBuilder.cancelNormalNotification(notificationManager)
            }
        }
    }

    private fun notifyWrapper(id: Int, notification: Notification) {
        try {
            notificationManager.notify(id, notification)
        } catch (e: Exception) {
            LogManager.e("NotificationPresenter", "通知发送失败 id=$id", e)
        }
    }

    fun clearNotifications() {
        pauseDebounceJob?.cancel()
        pauseDebounceJob = null
        NotificationBuilder.cancelFocusNotification(notificationManager)
        NotificationBuilder.cancelNormalNotification(notificationManager)
        lastUiState = null
        lastDispatchedIslandLeft = ""
        lastDispatchedIsPlaying = false
        lastDispatchedShowAlbum = false

        if (isBypassFocusLimitEnabled) {
            networkCutJob?.cancel()
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                ShizukuManager.setXmsfNetworkingEnabled(context, true)
            }
        }
    }

    private var lastDispatchedIslandLeft = ""
    private var lastDispatchedIsPlaying = false
    private var lastDispatchedShowAlbum = false

    fun dispatchLyricContent(targetText: String, data: SyncData, hasScrollLyrics: Boolean) {
        val songLyric = if (hasScrollLyrics) targetText else data.dynamicTitle
        val snap = prefSnapshot

        val islandLeftIconStyle = snap.islandLeftIconStyle
        val showIslandLeftAlbum = islandLeftIconStyle in 0..2
        val showAlbumArt = snap.showAlbumArt
        val disableLyricSplit = snap.disableLyricSplit || snap.notificationType == 0
        val limitMaxWidth = snap.limitMaxWidth
        val maxWidth = snap.maxWidth

        val splitResult = lyricSplitter.split(
            songLyric,
            LyricSplitter.Config(
                showIslandLeftAlbum = showIslandLeftAlbum,
                showAlbumArt = showAlbumArt,
                disableLyricSplit = disableLyricSplit,
                limitMaxWidth = limitMaxWidth,
                maxWidth = maxWidth
            )
        )

        val finalIslandLeft = splitResult.islandLeft
        val finalIslandRight = splitResult.islandRight
        val finalNotificationLeft = splitResult.notificationLeft
        val finalNotificationRight = splitResult.notificationRight

        val titleStyle = snap.titleStyle
        val songInfo = when (titleStyle) {
            0 -> ""
            1 -> data.identityTitle
            2 -> data.identityArtist
            3 -> data.identityAlbum
            4 -> "${data.identityTitle} - ${data.identityArtist}"
            5 -> "${data.identityArtist} - ${data.identityTitle}"
            6 -> "${data.identityArtist} - ${data.identityAlbum}"
            else -> ""
        }
        LogManager.d("NotificationPresenter", "分发歌词: islandLeft=$finalIslandLeft, islandRight=$finalIslandRight, songInfo=$songInfo")

        val shouldUpdateBitmap = data.isNewSong ||
                                finalIslandLeft != lastDispatchedIslandLeft ||
                                data.isPlaying != lastDispatchedIsPlaying ||
                                showIslandLeftAlbum != lastDispatchedShowAlbum

        if (shouldUpdateBitmap) {
            lastDispatchedIslandLeft = finalIslandLeft
            lastDispatchedIsPlaying = data.isPlaying
            lastDispatchedShowAlbum = showIslandLeftAlbum
        }

        DynamicLyricData.updateBitmaps(data.albumBitmap, data.notificationAlbumBitmap, data.notificationAlbumBitmapCircular)
        DynamicLyricData.updateIslandLeftIconStyle(islandLeftIconStyle)
        DynamicLyricData.updateLeftTitles(finalIslandLeft, finalNotificationLeft)
        DynamicLyricData.updateRightTitles(finalIslandRight,
            finalNotificationRight, songLyric, songInfo, data.duration, data.isPlaying, data.currentPackageName, showIslandLeftAlbum)
    }
}
