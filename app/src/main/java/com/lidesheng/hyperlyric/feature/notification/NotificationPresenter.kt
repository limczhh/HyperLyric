// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.utils.LogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 通知渲染所需的不可变快照（单向从 AppLyricSink 流向 NotificationPresenter）。
 */
data class NotificationLyricSnapshot(
    val packageName: String,
    val lyricText: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val progressPercent: Int,
    val isPlaying: Boolean,
    val albumBitmap: Bitmap? = null,
    val notificationAlbumBitmap: Bitmap? = null,
    val notificationAlbumBitmapCircular: Bitmap? = null,
    val albumColor: Int = android.graphics.Color.BLACK,
    val albumColorEnd: Int = android.graphics.Color.BLACK
)

/**
 * 单向通知展示控制器：PrefSnapshot 缓存 → LyricSplitter 分词 → 状态去重 → 暂停防抖 → 发射通知。
 */
class NotificationPresenter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val lyricSplitter: LyricSplitter
) {
    private val notificationManager by lazy { context.getSystemService(NotificationManager::class.java) }
    private val prefs by lazy { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
    private val powerManager by lazy { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    private val bypassController = FocusLimitBypassController(context, scope)

    private var lastUiState: NotificationBuilder.UiState? = null
    private var lastSnapshot: NotificationLyricSnapshot? = null
    private var pauseDebounceJob: Job? = null
    private var currentIsPlaying = false

    @Volatile
    var onPreferencesChanged: ((showProgress: Boolean) -> Unit)? = null

    @Volatile
    var onColorPreferenceChanged: (() -> Unit)? = null

    @Volatile
    private var prefSnapshot = readPrefSnapshot()

    val showProgressEnabled: Boolean
        get() = prefSnapshot.showProgress

    val featureEnabled: Boolean
        get() = prefSnapshot.dynamicIslandEnabled

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val prev = prefSnapshot
        val next = readPrefSnapshot()
        prefSnapshot = next

        if (next.showProgress != prev.showProgress) {
            onPreferencesChanged?.invoke(next.showProgress)
        }
        val colorTurnedOn =
            (!prev.highlightColorEnabled && next.highlightColorEnabled) ||
                (!prev.songInfoHighlightColorEnabled && next.songInfoHighlightColorEnabled) ||
                (!prev.progressColorEnabled && next.progressColorEnabled)
        if (colorTurnedOn) {
            onColorPreferenceChanged?.invoke()
        }

        if (!next.dynamicIslandEnabled) {
            clearNotifications()
        } else if (next != prev && currentIsPlaying) {
            lastSnapshot?.let { present(it, force = true) }
        }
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
        val titleStyle: Int,
        val clickAction: Int
    )

    private fun readPrefSnapshot(): PrefSnapshot {
        val notificationType = prefs.getInt(
            ServiceConstants.KEY_NOTIFICATION_TYPE,
            ServiceConstants.DEFAULT_NOTIFICATION_TYPE
        )
        val typedIconKey = if (notificationType == 1) {
            ServiceConstants.KEY_ISLAND_LEFT_ICON_FOCUS
        } else {
            ServiceConstants.KEY_ISLAND_LEFT_ICON_NORMAL
        }
        val fallbackIconStyle = prefs.getInt(
            ServiceConstants.KEY_ISLAND_LEFT_ICON,
            ServiceConstants.DEFAULT_ISLAND_LEFT_ICON
        )
        val iconStyle = prefs.getInt(typedIconKey, fallbackIconStyle)

        val progressStyle = prefs.getInt(
            ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE,
            ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE
        ).let { if (it in ServiceConstants.PROGRESS_STYLE_DEFAULT..ServiceConstants.PROGRESS_STYLE_HIDDEN) it else ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE }

        return PrefSnapshot(
            dynamicIslandEnabled = prefs.getBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND),
            bypassFocusLimitEnabled = prefs.getBoolean(ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT, ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT),
            disableLyricSplit = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT),
            notificationType = notificationType,
            islandLeftIconStyle = iconStyle,
            focusNotificationType = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE, ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_STYLE),
            showAlbumArt = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ALBUM, ServiceConstants.DEFAULT_NOTIFICATION_ALBUM),
            highlightColorEnabled = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR),
            songInfoHighlightColorEnabled = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR),
            progressColorEnabled = progressStyle == ServiceConstants.PROGRESS_STYLE_COVER_COLOR,
            focusShowNotification = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW, ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_SHOW),
            showProgress = progressStyle != ServiceConstants.PROGRESS_STYLE_HIDDEN,
            limitMaxWidth = prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH),
            maxWidth = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH, ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_MAX_WIDTH),
            titleStyle = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE, ServiceConstants.DEFAULT_NOTIFICATION_TITLE_STYLE),
            clickAction = prefs.getInt(ServiceConstants.KEY_NOTIFICATION_CLICK_ACTION, ServiceConstants.DEFAULT_NOTIFICATION_CLICK_ACTION)
        )
    }

    private val playbackToggleReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != ACTION_TOGGLE_PLAYBACK) return
            val audioManager = ctx?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val now = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0))
        }
    }

    fun register() {
        val filter = IntentFilter(ACTION_TOGGLE_PLAYBACK)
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
            LogManager.w(TAG, "注销播放控制接收器失败", e)
        }
        pauseDebounceJob?.cancel()
        pauseDebounceJob = null
    }

    fun present(snapshot: NotificationLyricSnapshot, force: Boolean = false) {
        val snap = prefSnapshot
        if (!snap.dynamicIslandEnabled || snapshot.packageName.isBlank()) {
            clearNotifications()
            return
        }

        lastSnapshot = snapshot
        currentIsPlaying = snapshot.isPlaying
        val text = snapshot.lyricText.ifBlank { snapshot.title }
        if (text.isBlank()) {
            clearNotifications()
            return
        }

        val showIslandLeftAlbum = snap.islandLeftIconStyle in 0..2
        val effectiveDisableSplit = snap.disableLyricSplit && showIslandLeftAlbum
        val mode = when {
            snap.notificationType == 0 -> LyricSplitter.NotificationMode.NORMAL
            snap.focusNotificationType == 1 -> LyricSplitter.NotificationMode.FOCUS_OS2
            else -> LyricSplitter.NotificationMode.FOCUS_OS3
        }
        val split = lyricSplitter.split(
            text,
            LyricSplitter.Config(
                mode = mode,
                showIslandLeftAlbum = showIslandLeftAlbum,
                showAlbumArt = snap.showAlbumArt,
                disableLyricSplit = effectiveDisableSplit,
                limitMaxWidth = snap.limitMaxWidth,
                maxWidth = snap.maxWidth
            )
        )

        val songInfo = formatSongInfo(snap.titleStyle, snapshot.title, snapshot.artist, snapshot.album)
        val uiState = NotificationBuilder.UiState(
            capsuleText = split.capsuleText,
            islandLeft = split.islandLeft.ifBlank { " " },
            islandRight = split.islandRight,
            cardTitle = split.cardTitle,
            cardContent = split.cardContent,
            songInfo = songInfo,
            color = snapshot.albumColor,
            colorEnd = snapshot.albumColorEnd,
            progress = snapshot.progressPercent.coerceIn(0, 100),
            isPlaying = snapshot.isPlaying,
            targetPackageName = snapshot.packageName,
            clickAction = snap.clickAction,
            showIslandLeftAlbum = showIslandLeftAlbum,
            disableLyricSplit = effectiveDisableSplit,
            notificationAlbumBitmap = snapshot.notificationAlbumBitmap?.takeIf { !it.isRecycled },
            notificationAlbumBitmapCircular = snapshot.notificationAlbumBitmapCircular?.takeIf { !it.isRecycled },
            islandLeftIconStyle = snap.islandLeftIconStyle,
            focusNotificationType = snap.focusNotificationType,
            showAlbumArt = snap.showAlbumArt,
            highlightColorEnabled = snap.highlightColorEnabled,
            songInfoHighlightColorEnabled = snap.songInfoHighlightColorEnabled,
            progressColorEnabled = snap.progressColorEnabled,
            focusShowNotification = snap.focusShowNotification
        )

        val isScreenOn = powerManager?.isInteractive == true
        if (!force && lastUiState != null) {
            if (uiState == lastUiState) return
            if (uiState.isProgressOnlyChange(lastUiState!!) && (!snap.showProgress || !isScreenOn)) {
                return
            }
        }

        if (uiState.isPlaying) {
            pauseDebounceJob?.cancel()
            pauseDebounceJob = null
            dispatchNotifications(snap, uiState, snapshot.durationMs.coerceAtLeast(100L), isScreenOn)
            lastUiState = uiState
        } else {
            lastUiState = uiState
            if (pauseDebounceJob?.isActive != true) {
                pauseDebounceJob = scope.launch {
                    delay(PAUSE_DEBOUNCE_MS)
                    if (!currentIsPlaying) {
                        clearNotifications()
                    }
                }
            }
        }
    }

    fun clearNotifications() {
        currentIsPlaying = false
        pauseDebounceJob?.cancel()
        pauseDebounceJob = null
        NotificationBuilder.cancelFocusNotification(notificationManager)
        NotificationBuilder.cancelNormalNotification(notificationManager)
        lastUiState = null
        if (prefSnapshot.bypassFocusLimitEnabled) {
            bypassController.restore()
        }
    }

    private fun dispatchNotifications(
        snap: PrefSnapshot,
        uiState: NotificationBuilder.UiState,
        durationMs: Long,
        isScreenOn: Boolean
    ) {
        val actualShowProgress = isScreenOn && snap.showProgress
        when (snap.notificationType) {
            0 -> {
                val notification = NotificationBuilder.buildNormalNotification(context, uiState, durationMs, actualShowProgress)
                notifySafe(NotificationBuilder.NORMAL_NOTIFICATION_ID, notification)
                NotificationBuilder.cancelFocusNotification(notificationManager)
            }
            1 -> {
                val notification = NotificationBuilder.buildFocusNotification(context, uiState, actualShowProgress)
                if (snap.bypassFocusLimitEnabled) {
                    bypassController.dispatch {
                        notifySafe(NotificationBuilder.FOCUS_NOTIFICATION_ID, notification)
                    }
                } else {
                    notifySafe(NotificationBuilder.FOCUS_NOTIFICATION_ID, notification)
                }
                NotificationBuilder.cancelNormalNotification(notificationManager)
            }
        }
    }

    private fun notifySafe(id: Int, notification: Notification) {
        try {
            notificationManager.notify(id, notification)
        } catch (e: Exception) {
            LogManager.e(TAG, "通知发送失败 id=$id", e)
        }
    }

    private fun formatSongInfo(style: Int, title: String, artist: String, album: String): String =
        when (style) {
            1 -> title
            2 -> artist
            3 -> album
            4 -> if (artist.isNotBlank()) "$title - $artist" else title
            5 -> if (artist.isNotBlank()) "$artist - $title" else title
            6 -> if (artist.isNotBlank()) "$artist - $album" else album
            else -> ""
        }

    private fun NotificationBuilder.UiState.isProgressOnlyChange(other: NotificationBuilder.UiState): Boolean =
        progress != other.progress &&
            focusShowNotification == other.focusShowNotification &&
            capsuleText == other.capsuleText &&
            islandLeft == other.islandLeft &&
            islandRight == other.islandRight &&
            cardTitle == other.cardTitle &&
            cardContent == other.cardContent &&
            songInfo == other.songInfo &&
            color == other.color &&
            colorEnd == other.colorEnd &&
            isPlaying == other.isPlaying &&
            clickAction == other.clickAction &&
            showIslandLeftAlbum == other.showIslandLeftAlbum &&
            disableLyricSplit == other.disableLyricSplit &&
            islandLeftIconStyle == other.islandLeftIconStyle &&
            focusNotificationType == other.focusNotificationType &&
            showAlbumArt == other.showAlbumArt &&
            highlightColorEnabled == other.highlightColorEnabled &&
            songInfoHighlightColorEnabled == other.songInfoHighlightColorEnabled &&
            progressColorEnabled == other.progressColorEnabled

    private companion object {
        const val TAG = "NotificationPresenter"
        const val ACTION_TOGGLE_PLAYBACK = "com.lidesheng.hyperlyric.ACTION_TOGGLE_PLAYBACK"
        const val PAUSE_DEBOUNCE_MS = 150L
    }
}
