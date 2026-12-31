// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.source

import android.app.Application
import android.content.ComponentName
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.HyperLogger
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.MediaIdentity
import com.lidesheng.hyperlyric.lyric.model.LyricMediaMetadata
import com.lidesheng.hyperlyric.lyric.source.LyricSink
import com.lidesheng.hyperlyric.lyric.source.LyricSource
import io.github.proify.lyricon.lyric.model.Song
import io.github.proify.lyricon.subscriber.ActivePlayerListener
import io.github.proify.lyricon.subscriber.ConnectionListener
import io.github.proify.lyricon.subscriber.LyriconFactory
import io.github.proify.lyricon.subscriber.LyriconSubscriber
import io.github.proify.lyricon.subscriber.ProviderInfo
import kotlinx.serialization.json.Json

class LyriconSource : LyricSource {

    companion object {
        private const val TAG = "LyriconSource"
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    }

    private fun Song.toLocalSong(): com.lidesheng.hyperlyric.lyric.model.Song {
        val jsonString = json.encodeToString(this)
        return json.decodeFromString(jsonString)
    }

    override val id = "lyricon"
    override val displayName = "Lyricon"

    @Volatile
    private var sink: LyricSink? = null
    private var app: Application? = null

    @Volatile
    private var subscriber: LyriconSubscriber? = null

    @Volatile
    private var cancelCentralReadyWait: (() -> Unit)? = null

    private var activeProviderPackageName: String? = null
    private var activePlayerPackageName: String? = null
    private var activeProviderDelayMs: Int = RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
    private var arbiter: LyricSessionArbiter? = null
    private var activePlayerListener: ActivePlayerListener? = null
    private var prefs: android.content.SharedPreferences? = null
    private var listenerComponent: ComponentName? = null
    private var logger: HyperLogger? = null
    private var centralReadyWaiter: ((() -> Unit) -> (() -> Unit))? = null


    override fun isAvailable(): Boolean = true

    override fun start(sink: LyricSink) {
        if (this.subscriber != null) {
            return
        }
        this.sink = sink
        val application = app ?: run {
            logger?.w(TAG, "数据源启动延后: reason=application_unavailable")
            return
        }
        val owner = LyricSessionArbiter(
            context = application,
            downstream = sink,
            sampleIntervalMs = 100L,
            listenerComponent = listenerComponent,
            logger = logger
        )
        arbiter = owner
        owner.start()
        initializeSubscriber(application, owner)
        logger?.d(TAG, "数据源已启动")
    }

    override fun stop() {
        cancelCentralReadyWait?.invoke()
        cancelCentralReadyWait = null
        val owner = arbiter
        owner?.close()
        try {
            activePlayerListener?.let { subscriber?.unsubscribeActivePlayer(it) }
            subscriber?.unregister()
            subscriber?.destroy()
        } catch (e: Exception) {
            logger?.e(TAG, "清理歌词订阅连接失败", e)
        } finally {
            subscriber = null
            activeProviderPackageName = null
            activePlayerPackageName = null
            if (owner == null) sink?.onStop()
            arbiter = null
            activePlayerListener = null
            sink = null
        }
        logger?.d(TAG, "数据源已停止")
    }

    fun initialize(
        app: Application,
        prefs: android.content.SharedPreferences?,
        listenerComponent: ComponentName? = null,
        logger: HyperLogger? = null,
        centralReadyWaiter: ((() -> Unit) -> (() -> Unit))? = null
    ) {
        this.app = app
        this.prefs = prefs
        this.listenerComponent = listenerComponent
        this.logger = logger
        this.centralReadyWaiter = centralReadyWaiter
    }

    fun onPreferenceChanged(key: String?) {
        val packageName = activeProviderPackageName ?: return
        if (key == providerDelayKey(packageName) || key == RootConstants.KEY_HOOK_GEEK_SETTINGS_ACTIVE) {
            activeProviderDelayMs = readProviderDelay(packageName)
        }
    }

    private fun providerDelayKey(packageName: String): String {
        return RootConstants.KEY_HOOK_LYRICON_PROVIDER_DELAY_PREFIX + packageName
    }

    private fun readProviderDelay(packageName: String): Int {
        val preferences = prefs ?: return RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
        if (!GeekModePolicy.isActive(preferences)) {
            return RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
        }
        return preferences.getInt(
            providerDelayKey(packageName),
            RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
        ).coerceIn(
            RootConstants.MIN_HOOK_LYRICON_PROVIDER_DELAY,
            RootConstants.MAX_HOOK_LYRICON_PROVIDER_DELAY
        )
    }


    private fun initializeSubscriber(app: Application, owner: LyricSessionArbiter) {
        val sub = LyriconFactory.createSubscriber(app)
        subscriber = sub

        val playerListener = createPlayerListener(owner)
        activePlayerListener = playerListener
        sub.addConnectionListener(createConnectionListener(owner))
        sub.subscribeActivePlayer(playerListener)
        cancelCentralReadyWait?.invoke()
        val waiter = centralReadyWaiter
        if (waiter != null) {
            cancelCentralReadyWait = waiter {
                cancelCentralReadyWait = null
                if (this@LyriconSource.subscriber === sub) {
                    sub.register()
                }
            }
        } else {
            cancelCentralReadyWait = null
            if (this@LyriconSource.subscriber === sub) {
                sub.register()
            }
        }
    }

    private fun createConnectionListener(owner: LyricSessionArbiter) = object : ConnectionListener {
        override fun onConnected(subscriber: LyriconSubscriber) {
            logger?.i(TAG, "订阅连接已建立")
        }

        override fun onReconnected(subscriber: LyriconSubscriber) {
            logger?.i(TAG, "订阅连接已恢复")
        }

        override fun onDisconnected(subscriber: LyriconSubscriber) {
            if (this@LyriconSource.subscriber !== subscriber) return
            logger?.w(TAG, "订阅连接已断开")
            owner.execute { clearActivePlayerState(owner) }
        }

        override fun onConnectTimeout(subscriber: LyriconSubscriber) {
            if (this@LyriconSource.subscriber !== subscriber) return
            logger?.w(TAG, "订阅连接超时")
            owner.execute { clearActivePlayerState(owner) }
        }
    }

    private fun createPlayerListener(owner: LyricSessionArbiter) = object : ActivePlayerListener {
        override fun onActiveProviderChanged(providerInfo: ProviderInfo?) {
            owner.execute {
                val previous = activePlayerPackageName
                val next = providerInfo?.playerPackageName
                if (previous != null && previous != next) owner.detachStreamingOwner(previous)
                activeProviderPackageName = providerInfo?.providerPackageName
                activePlayerPackageName = next
                activeProviderDelayMs = providerInfo?.providerPackageName?.let(::readProviderDelay)
                    ?: RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
            }
        }


        override fun onSongChanged(song: Song?) {
            val localSong = song?.toLocalSong()
            publish(owner) { packageName ->
                onSourceStateChanged(true, MediaIdentity(packageName = packageName, songId = localSong?.id))
                onSongChanged(localSong)
                onMetadata(LyricMediaMetadata(
                    sourceId = id, packageName = packageName, songId = localSong?.id,
                    title = localSong?.name, artist = localSong?.artist, album = localSong?.album,
                    duration = localSong?.duration?.takeIf { it > 0L }
                ))
            }
        }


        override fun onPlaybackStateChanged(isPlaying: Boolean) {
            publish(owner) { onPlaybackStateChanged(isPlaying) }
        }

        override fun onPositionChanged(position: Long) {
            publish(owner) { onPositionChanged(position) }
        }


        override fun onSeekTo(position: Long) {}

        override fun onReceiveText(text: String?) {
            publish(owner) { packageName ->
                onSourceStateChanged(true, MediaIdentity(packageName = packageName))
                onMetadata(LyricMediaMetadata(sourceId = id, packageName = packageName))
                onPlainText(text)
            }
        }

        // 提供器只负责提供歌词内容；翻译和罗马音是否显示由 HyperLyric 显示端配置决定。
        override fun onDisplayTranslationChanged(isDisplayTranslation: Boolean) = Unit

        override fun onDisplayRomaChanged(isDisplayRoma: Boolean) = Unit
    }

    private fun publish(owner: LyricSessionArbiter, block: LyricSink.(String) -> Unit) {
        owner.execute {
            val packageName = activePlayerPackageName?.takeIf { it.isNotBlank() } ?: return@execute
            owner.update(packageName, packageName, delayMs = activeProviderDelayMs) { block(packageName) }
        }
    }

    private fun clearActivePlayerState(owner: LyricSessionArbiter) {
        activeProviderPackageName = null
        activePlayerPackageName = null
        activeProviderDelayMs = RootConstants.DEFAULT_HOOK_LYRICON_PROVIDER_DELAY
        owner.clear()
    }
}
