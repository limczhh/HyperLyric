// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.effects.album

import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.lidesheng.hyperlyric.root.bridge.LyriconDataBridge
import com.lidesheng.hyperlyric.common.source.LyricPlaybackState
import com.lidesheng.hyperlyric.root.utils.CoverRotationController
import com.lidesheng.hyperlyric.root.utils.HookLogger

internal object IslandAlbumCoverRotationController {
    private const val TAG = "IslandAlbumCoverRotation"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val delegate = CoverRotationController()
    private val sharedGroupKey = Any()

    @Volatile
    private var playbackActive = true

    private var boundController: MediaController? = null
    private var boundToken: MediaSession.Token? = null
    private var controllerCallback: MediaController.Callback? = null

    fun attach(view: ImageView, controller: MediaController? = null) {
        runOnMain {
            if (controller != null) {
                bindControllerOnMain(controller)
            } else if (boundController == null) {
                applyPlaybackActiveOnMain(LyriconDataBridge.isPlaybackActive())
            }
            delegate.attach(view, playbackActive, groupKey = sharedGroupKey)
        }
    }

    fun detach(view: ImageView) {
        runOnMain {
            delegate.detach(view)
            if (delegate.isEmpty()) {
                unbindControllerOnMain()
            }
        }
    }

    fun setPlaybackActive(active: Boolean) {
        runOnMain {
            // 当已直接绑定 MediaController 时，以 MediaController 的真实 PlaybackState 为准
            if (boundController != null) return@runOnMain
            applyPlaybackActiveOnMain(active)
        }
    }

    fun cleanup() {
        runOnMain {
            unbindControllerOnMain()
            playbackActive = true
            delegate.cleanup()
        }
    }

    private fun bindControllerOnMain(controller: MediaController) {
        val token = controller.sessionToken
        val state = controller.playbackState
        val resolvedActive = if (state != null) {
            LyricPlaybackState.isActive(state)
        } else {
            LyriconDataBridge.isPlaybackActive()
        }
        if (boundToken == token && boundController != null) {
            applyPlaybackActiveOnMain(resolvedActive)
            return
        }
        unbindControllerOnMain()

        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                runOnMain {
                    if (boundToken != token) return@runOnMain
                    applyPlaybackActiveOnMain(LyricPlaybackState.isActive(state))
                }
            }

            override fun onSessionDestroyed() {
                runOnMain {
                    if (boundToken != token) return@runOnMain
                    unbindControllerOnMain()
                    applyPlaybackActiveOnMain(false)
                }
            }
        }
        boundController = controller
        boundToken = token
        controllerCallback = callback
        runCatching {
            controller.registerCallback(callback, mainHandler)
        }.onFailure { error ->
            HookLogger.w(TAG, "registerCallback 失败", error)
            boundController = null
            boundToken = null
            controllerCallback = null
        }
        applyPlaybackActiveOnMain(resolvedActive)
    }

    private fun unbindControllerOnMain() {
        val controller = boundController
        val callback = controllerCallback
        boundController = null
        boundToken = null
        controllerCallback = null
        if (controller != null && callback != null) {
            try { controller.unregisterCallback(callback) } catch (_: Throwable) {}
        }
    }

    private fun applyPlaybackActiveOnMain(active: Boolean) {
        if (playbackActive == active) return
        playbackActive = active
        delegate.setAllPlaybackActive(active)
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }
}
