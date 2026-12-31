// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.hook

import android.os.Bundle
import android.view.ViewGroup
import com.lidesheng.hyperlyric.root.island.SuperIslandHotReloadCoordinator
import com.lidesheng.hyperlyric.root.island.host.IslandViewRegistry
import com.lidesheng.hyperlyric.root.island.presentation.IslandPresentationCoordinator

internal data class HotReloadState(
    val runtimeReady: Boolean,
    val systemUiLoaded: Boolean,
    val statusBarTextColor: Int,
    val snapshot: Bundle?,
    val dispatcher: Any?,
    val islandTransfers: List<IslandPresentationCoordinator.HotReloadHostTransfer>,
    val statusBarRoots: List<ViewGroup>,
    val musicWaveCallbacks: List<Any?>,
    val knownPluginClassLoaders: List<ClassLoader>,
)

internal object HotReloadStateCodec {
    private const val HOT_RELOAD_TRANSFER_VERSION = 3
    private const val STATE_RUNTIME_READY = "runtime_ready"
    private const val STATE_SYSTEM_UI_LOADED = "system_ui_loaded"
    private const val STATE_STATUS_BAR_TEXT_COLOR = "status_bar_text_color"
    private const val STATE_SNAPSHOT = "snapshot"

    fun encode(
        runtimeReady: Boolean,
        systemUiLoaded: Boolean,
        snapshot: Bundle?,
        statusBarTextColor: Int,
        dispatcher: Any?,
        transfers: SuperIslandHotReloadCoordinator.HotReloadTransfers,
        knownPluginClassLoaders: Collection<ClassLoader>,
    ): Any {
        val meta = Bundle().apply {
            putBoolean(STATE_RUNTIME_READY, runtimeReady)
            putBoolean(STATE_SYSTEM_UI_LOADED, systemUiLoaded)
            putInt(STATE_STATUS_BAR_TEXT_COLOR, statusBarTextColor)
            snapshot?.let { putBundle(STATE_SNAPSHOT, it) }
        }
        val hosts = ArrayList<Any?>(transfers.islandHosts.size * 4)
        transfers.islandHosts.forEach { transfer ->
            hosts += transfer.root
            hosts += transfer.packageName
            hosts += transfer.kind.name
            hosts += transfer.moduleType
        }
        return ArrayList<Any?>(7).apply {
            add(HOT_RELOAD_TRANSFER_VERSION)
            add(meta)
            add(dispatcher)
            add(hosts)
            add(ArrayList(transfers.statusBarRoots))
            add(transfers.musicWaveCallbacks)
            add(ArrayList(knownPluginClassLoaders))
        }
    }

    fun decode(raw: Any?): HotReloadState? {
        val transfer = raw as? ArrayList<*> ?: return null
        val transferVersion = transfer.firstOrNull() as? Int ?: return null
        if (transferVersion !in 1..HOT_RELOAD_TRANSFER_VERSION) return null
        val meta = transfer.getOrNull(1) as? Bundle ?: return null
        val hosts = transfer.getOrNull(3) as? ArrayList<*> ?: return null
        val restoredHosts = mutableListOf<IslandPresentationCoordinator.HotReloadHostTransfer>()
        var index = 0
        while (index + 3 < hosts.size) {
            val root = hosts[index] as? ViewGroup
            val packageName = hosts[index + 1] as? String
            val kind = (hosts[index + 2] as? String)?.let {
                runCatching { IslandViewRegistry.HostKind.valueOf(it) }.getOrNull()
            }
            val moduleType = hosts[index + 3] as? String
            if (root != null && packageName != null && kind != null) {
                restoredHosts += IslandPresentationCoordinator.HotReloadHostTransfer(
                    root = root,
                    packageName = packageName,
                    kind = kind,
                    moduleType = moduleType,
                )
            }
            index += 4
        }
        return HotReloadState(
            runtimeReady = meta.getBoolean(STATE_RUNTIME_READY, false),
            systemUiLoaded = meta.getBoolean(STATE_SYSTEM_UI_LOADED, false),
            statusBarTextColor = meta.getInt(STATE_STATUS_BAR_TEXT_COLOR),
            snapshot = meta.getBundle(STATE_SNAPSHOT),
            dispatcher = transfer.getOrNull(2),
            islandTransfers = restoredHosts,
            statusBarRoots = (transfer.getOrNull(4) as? ArrayList<*>)
                ?.filterIsInstance<ViewGroup>()
                .orEmpty(),
            musicWaveCallbacks = (transfer.getOrNull(5) as? ArrayList<*>).orEmpty(),
            knownPluginClassLoaders = (transfer.getOrNull(6) as? ArrayList<*>)
                ?.filterIsInstance<ClassLoader>()
                .orEmpty(),
        )
    }
}
