package com.lidesheng.hyperlyric.service

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.service.notification.NotificationListenerService
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.source.LyriconSource
import com.lidesheng.hyperlyric.common.source.SuperLyricSource
import com.lidesheng.hyperlyric.feature.lyric.ConfigRepository
import com.lidesheng.hyperlyric.feature.lyric.DynamicLyricData
import com.lidesheng.hyperlyric.feature.media.MediaSessionTracker
import com.lidesheng.hyperlyric.feature.notification.AppLyricSink
import com.lidesheng.hyperlyric.feature.notification.LyricSplitter
import com.lidesheng.hyperlyric.feature.notification.NotificationLyricSink
import com.lidesheng.hyperlyric.feature.notification.NotificationPresenter
import com.lidesheng.hyperlyric.feature.utils.AlbumImageHelper
import com.lidesheng.hyperlyric.utils.LogManager
import androidx.core.graphics.toColorInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

class LiveLyricService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var prefs: SharedPreferences
    private lateinit var metadataSource: MediaSessionTracker
    private lateinit var appLyricSink: AppLyricSink
    private lateinit var notificationLyricSink: NotificationLyricSink
    private lateinit var notificationPresenter: NotificationPresenter

    private val lyriconSource = LyriconSource()
    private val superLyricSource = SuperLyricSource()
    private var activeSourceMode = -1
    private var lastCoverSongIdentifier = ""

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == ServiceConstants.KEY_SERVICE_LYRIC_SOURCE) {
            applyActiveLyricSource()
        }
    }

    override fun onCreate() {
        super.onCreate()

        prefs = getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val textPaint = createTextPaint()
        val lyricSplitter = LyricSplitter(textPaint, resources.displayMetrics)

        notificationPresenter = NotificationPresenter(this, serviceScope, lyricSplitter)
        notificationPresenter.register()

        ConfigRepository.initWhitelist(this)

        val componentName = ComponentName(this, LiveLyricService::class.java)
        metadataSource = MediaSessionTracker(this, serviceScope, componentName)
        appLyricSink = AppLyricSink(this, serviceScope, notificationPresenter)
        notificationLyricSink = NotificationLyricSink(this, serviceScope, notificationPresenter)

        lyriconSource.initialize(
            app = application,
            prefs = null,
            listenerComponent = componentName,
            logger = LogManager,
            centralReadyWaiter = null
        )
        superLyricSource.initialize(
            app = application,
            listenerComponent = componentName,
            logger = LogManager
        )

        // 在 Lyricon / SuperLyric 模式下继续监听封面快照与主题取色
        serviceScope.launch(Dispatchers.Default) {
            metadataSource.lyricUpdateFlow.conflate().collect { data ->
                notificationLyricSink.updateCoverSnapshot(data)
                if (activeSourceMode == ServiceConstants.LYRIC_SOURCE_LYRICON ||
                    activeSourceMode == ServiceConstants.LYRIC_SOURCE_SUPERLYRIC
                ) {
                    if (data.currentPackageName.isNotEmpty() &&
                        (data.isNewSong || lastCoverSongIdentifier != data.identifier)
                    ) {
                        lastCoverSongIdentifier = data.identifier
                        val shouldExtract =
                            prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_PROGRESS_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_COLOR) ||
                                prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR) ||
                                prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR)
                        val colors = if (shouldExtract) {
                            AlbumImageHelper.extractColors(data.albumBitmap)
                        } else {
                            val defaultColor = "#E0E0E0".toColorInt()
                            AlbumImageHelper.ExtractedColors(defaultColor, defaultColor)
                        }
                        DynamicLyricData.updateColor(colors.main, colors.secondary)
                        DynamicLyricData.updateBitmaps(
                            data.albumBitmap,
                            data.notificationAlbumBitmap,
                            data.notificationAlbumBitmapCircular
                        )
                    }
                }
            }
        }

        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyActiveLyricSource()

        serviceScope.launch {
            combine(
                DynamicLyricData.musicState,
                DynamicLyricData.progressFlow.onStart { emit(0f) },
                ConfigRepository.whitelistState
            ) { state, _, _ -> state }.collect { state ->
                notificationPresenter.updateState(state, force = false)
            }
        }
    }

    private fun applyActiveLyricSource() {
        val nextMode = ServiceConstants.normalizeLyricSource(
            prefs.getInt(
                ServiceConstants.KEY_SERVICE_LYRIC_SOURCE,
                ServiceConstants.DEFAULT_SERVICE_LYRIC_SOURCE
            )
        )
        if (nextMode == activeSourceMode) return

        // 停止旧源
        when (activeSourceMode) {
            ServiceConstants.LYRIC_SOURCE_METADATA,
            ServiceConstants.LYRIC_SOURCE_ONLINE -> appLyricSink.stop()
            ServiceConstants.LYRIC_SOURCE_LYRICON -> {
                notificationLyricSink.setActive(false)
                lyriconSource.stop()
            }
            ServiceConstants.LYRIC_SOURCE_SUPERLYRIC -> {
                notificationLyricSink.setActive(false)
                superLyricSource.stop()
            }
        }

        activeSourceMode = nextMode
        LogManager.i("LiveLyricService", "切换通知型歌词源: mode=$nextMode")

        // 启动新源
        when (nextMode) {
            ServiceConstants.LYRIC_SOURCE_LYRICON -> {
                notificationLyricSink.setActive(true)
                lyriconSource.start(notificationLyricSink)
            }
            ServiceConstants.LYRIC_SOURCE_SUPERLYRIC -> {
                notificationLyricSink.setActive(true)
                superLyricSource.start(notificationLyricSink)
            }
            else -> {
                appLyricSink.startCollecting(metadataSource.lyricUpdateFlow, metadataSource.newSongFlow)
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        metadataSource.connect()
    }

    override fun onDestroy() {
        super.onDestroy()
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        appLyricSink.stop()
        notificationLyricSink.setActive(false)
        lyriconSource.stop()
        superLyricSource.stop()
        metadataSource.disconnect()
        notificationPresenter.unregister()
        notificationPresenter.clearNotifications()
        serviceScope.cancel()
    }

    private fun createTextPaint(): Paint {
        val islandBitmapHeight = 128
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.LEFT
            textSize = 100f
            val rawHeight = fontMetrics.descent - fontMetrics.ascent
            textSize = 100f * (islandBitmapHeight.toFloat() / rawHeight)
        }
    }

    companion object {
        fun ensureListenerBound(context: Context) {
            LogManager.d("LiveLyricService", "正在尝试静默重连 NotificationListenerService")
            try {
                val pm = context.packageManager
                val cn = ComponentName(context, LiveLyricService::class.java)
                pm.setComponentEnabledSetting(cn, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
                pm.setComponentEnabledSetting(cn, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
                requestRebind(cn)
            } catch (e: Exception) {
                LogManager.e("LiveLyricService", "静默重连失败", e)
            }
        }
    }
}
