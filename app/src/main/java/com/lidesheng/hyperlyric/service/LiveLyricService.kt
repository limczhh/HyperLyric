// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.service

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.service.notification.NotificationListenerService
import androidx.core.graphics.toColorInt
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.common.source.LyriconSource
import com.lidesheng.hyperlyric.common.source.MetadataSource
import com.lidesheng.hyperlyric.common.source.OnlineSource
import com.lidesheng.hyperlyric.common.source.SuperLyricSource
import com.lidesheng.hyperlyric.feature.media.MediaSessionTracker
import com.lidesheng.hyperlyric.feature.notification.AppLyricSink
import com.lidesheng.hyperlyric.feature.notification.CoverSnapshot
import com.lidesheng.hyperlyric.feature.notification.LyricSplitter
import com.lidesheng.hyperlyric.feature.notification.NotificationPresenter
import com.lidesheng.hyperlyric.feature.utils.AlbumImageHelper
import com.lidesheng.hyperlyric.lyric.source.LyricSource
import com.lidesheng.hyperlyric.utils.LogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

class LiveLyricService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private lateinit var prefs: SharedPreferences
    private lateinit var coverTracker: MediaSessionTracker
    private lateinit var appLyricSink: AppLyricSink
    private lateinit var notificationPresenter: NotificationPresenter

    private val lyriconSource = LyriconSource()
    private val superLyricSource = SuperLyricSource()
    private lateinit var metadataSource: MetadataSource
    private lateinit var onlineSource: OnlineSource

    private var activeSource: LyricSource? = null
    private var activeSourceMode = -1
    private var lastCoverSongIdentifier = ""
    private var lastAlbumColor = Color.BLACK
    private var lastAlbumColorEnd = Color.BLACK
    private var lastColorsExtracted = false
    private var lastCoverData: com.lidesheng.hyperlyric.feature.media.SyncData? = null

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
            RootConstants.KEY_HOOK_LYRIC_SOURCE,
            ServiceConstants.KEY_NOTIFICATION_ONLINE_LYRIC -> {
                applyActiveLyricSource()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        prefs = getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val textPaint = createTextPaint()
        val lyricSplitter = LyricSplitter(textPaint, resources.displayMetrics)

        notificationPresenter = NotificationPresenter(this, serviceScope, lyricSplitter)
        notificationPresenter.register()

        ConfigRepository.init(this)

        val componentName = ComponentName(this, LiveLyricService::class.java)
        coverTracker = MediaSessionTracker(this, serviceScope, componentName)
        appLyricSink = AppLyricSink(serviceScope, notificationPresenter)
        notificationPresenter.onColorPreferenceChanged = {
            reExtractColorsIfNeeded()
        }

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
            logger = LogManager,
            onDetectedPackage = { pkg ->
                ConfigRepository.recordDetectedSuperLyricPackage(this, pkg)
            }
        )
        metadataSource = MetadataSource(
            context = this,
            listenerComponent = componentName,
            logger = LogManager,
            onDetectedPackage = { pkg, tier ->
                ConfigRepository.recordDetectedMetadataPackage(this, pkg, tier)
            },
            onActivePackageChanged = { pkg ->
                ConfigRepository.recordActivePackage(this, pkg)
            },
            titleWhitelistProvider = {
                if (prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)) {
                    ConfigRepository.whitelistState.value
                } else {
                    emptySet()
                }
            },
            knownDetectedPackagesProvider = {
                ConfigRepository.detectedMetadataTiersState.value.keys
            }
        )
        onlineSource = OnlineSource(
            context = this,
            listenerComponent = componentName,
            logger = LogManager,
            titleWhitelistProvider = { ConfigRepository.whitelistState.value }
        )

        // 统一维护封面快照与主题取色，供所有 LyricSource 共享
        serviceScope.launch(Dispatchers.Default) {
            coverTracker.lyricUpdateFlow.conflate().collect { data ->
                lastCoverData = data
                if (data.currentPackageName.isEmpty()) {
                    lastCoverSongIdentifier = ""
                    lastAlbumColor = Color.BLACK
                    lastAlbumColorEnd = Color.BLACK
                    lastColorsExtracted = false
                } else {
                    val isSongChanged = data.isNewSong || lastCoverSongIdentifier != data.identifier
                    if (isSongChanged) {
                        lastCoverSongIdentifier = data.identifier
                        val defaultColor = "#E0E0E0".toColorInt()
                        lastAlbumColor = defaultColor
                        lastAlbumColorEnd = defaultColor
                        lastColorsExtracted = false
                    }
                    if (!lastColorsExtracted && data.albumBitmap != null && shouldExtractCoverColors()) {
                        val colors = AlbumImageHelper.extractColors(data.albumBitmap)
                        lastAlbumColor = colors.main
                        lastAlbumColorEnd = colors.secondary
                        lastColorsExtracted = true
                    }
                }
                pushCoverSnapshot(data)
            }
        }

        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyActiveLyricSource()
    }

    private fun applyActiveLyricSource() {
        val enabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
            RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
        )
        appLyricSink.setFeatureEnabled(enabled)
        if (!enabled) {
            stopActiveSourceAndClear()
            return
        }

        val useOnline = prefs.getBoolean(
            ServiceConstants.KEY_NOTIFICATION_ONLINE_LYRIC,
            ServiceConstants.DEFAULT_NOTIFICATION_ONLINE_LYRIC
        )
        val nextMode = if (useOnline) {
            ServiceConstants.LYRIC_SOURCE_ONLINE
        } else {
            when (prefs.getString(RootConstants.KEY_HOOK_LYRIC_SOURCE, RootConstants.DEFAULT_HOOK_LYRIC_SOURCE)) {
                "lyricon" -> ServiceConstants.LYRIC_SOURCE_LYRICON
                "superlyric" -> ServiceConstants.LYRIC_SOURCE_SUPERLYRIC
                else -> ServiceConstants.LYRIC_SOURCE_METADATA
            }
        }
        if (nextMode == activeSourceMode && activeSource != null) return

        // 切源前先失效旧会话代次并立即关闭旧通知，防止新源无歌词/不可用时残留
        stopActiveSourceAndClear()

        activeSourceMode = nextMode
        val nextSource = when (nextMode) {
            ServiceConstants.LYRIC_SOURCE_ONLINE -> onlineSource
            ServiceConstants.LYRIC_SOURCE_LYRICON -> lyriconSource
            ServiceConstants.LYRIC_SOURCE_SUPERLYRIC -> superLyricSource
            else -> metadataSource
        }
        if (!nextSource.isAvailable()) {
            LogManager.w("LiveLyricService", "目标歌词源不可用，保持通知关闭: source=${nextSource.id}")
            return
        }
        LogManager.i("LiveLyricService", "切换通知型歌词源: source=${nextSource.id}, mode=$nextMode")

        activeSource = nextSource
        appLyricSink.setActive(true)
        nextSource.start(appLyricSink)
    }

    private fun stopActiveSourceAndClear() {
        appLyricSink.setActive(false)
        activeSource?.stop()
        activeSource = null
        activeSourceMode = -1
        notificationPresenter.clearNotifications()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        coverTracker.connect()
    }

    override fun onDestroy() {
        super.onDestroy()
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        appLyricSink.setActive(false)
        activeSource?.stop()
        activeSource = null
        coverTracker.disconnect()
        notificationPresenter.unregister()
        notificationPresenter.clearNotifications()
        serviceScope.cancel()
    }

    private fun shouldExtractCoverColors(): Boolean =
        prefs.getInt(ServiceConstants.KEY_NOTIFICATION_PROGRESS_STYLE, ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_STYLE) ==
            ServiceConstants.PROGRESS_STYLE_COVER_COLOR ||
            prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR) ||
            prefs.getBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR)

    private fun reExtractColorsIfNeeded() {
        val data = lastCoverData ?: return
        if (lastColorsExtracted || data.albumBitmap == null || data.currentPackageName.isEmpty()) return
        if (!shouldExtractCoverColors()) return
        serviceScope.launch(Dispatchers.Default) {
            val colors = AlbumImageHelper.extractColors(data.albumBitmap)
            lastAlbumColor = colors.main
            lastAlbumColorEnd = colors.secondary
            lastColorsExtracted = true
            pushCoverSnapshot(data)
        }
    }

    private fun pushCoverSnapshot(data: com.lidesheng.hyperlyric.feature.media.SyncData) {
        appLyricSink.updateCoverSnapshot(
            CoverSnapshot(
                packageName = data.currentPackageName,
                title = data.identityTitle,
                artist = data.identityArtist,
                album = data.identityAlbum,
                durationMs = data.duration,
                albumBitmap = data.albumBitmap,
                notificationAlbumBitmap = data.notificationAlbumBitmap,
                notificationAlbumBitmapCircular = data.notificationAlbumBitmapCircular,
                albumColor = lastAlbumColor,
                albumColorEnd = lastAlbumColorEnd
            )
        )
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
