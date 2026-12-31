// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.statusbar

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.root.utils.HookLogger
import java.lang.ref.WeakReference

/** Tracks the current status-bar roots without extending their lifetime. */
internal object StatusBarLyricHostRegistry {
    private const val TAG = "StatusBarLyricHostRegistry"
    private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    private const val STATUS_BAR_VIEW_CLASS =
        "com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView"
    private const val STATUS_BAR_ROOT_ID = "status_bar"
    private const val CLOCK_ID = "clock"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val hosts = mutableListOf<WeakReference<StatusBarLyricHost>>()

    fun registerInflatedRoot(root: ViewGroup) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { registerInflatedRoot(root) }
            return
        }

        val resources = root.resources
        val statusBarId = resources.getIdentifier(STATUS_BAR_ROOT_ID, "id", SYSTEM_UI_PACKAGE)
        if (statusBarId == 0 || root.id != statusBarId) return

        val clockId = resources.getIdentifier(CLOCK_ID, "id", SYSTEM_UI_PACKAGE)
        if (clockId == 0) {
            HookLogger.w(TAG, "状态栏歌词宿主未注册: reason=clock_id_unavailable")
            return
        }
        val clock = root.findViewById<View>(clockId)
        val parent = clock?.parent as? ViewGroup
        if (clock == null || parent == null || parent.indexOfChild(clock) < 0) {
            HookLogger.w(TAG, "状态栏歌词宿主未注册: reason=clock_parent_unavailable")
            return
        }
        StatusBarLyricRenderer.ensureKeyguardStateListener(root.context)

        val existing = root.getTag(R.id.hyperlyric_status_bar_lyric_host)
                as? StatusBarLyricHost
        if (existing != null && existing.matches(root, clock, parent)) {
            addIfMissing(existing)
            StatusBarLyricRenderer.onHostRegistered()
            return
        }
        existing?.releaseForHotReload()

        val host = StatusBarLyricHost(root, clock, parent, statusBarId, clockId)
        root.setTag(R.id.hyperlyric_status_bar_lyric_host, host)
        addIfMissing(host)
        StatusBarNotificationIconPositionHooker.currentIcons(root)?.let(host::attachNotificationIconContainer)
        StatusBarLyricRenderer.onHostRegistered()
    }

    fun liveHosts(): List<StatusBarLyricHost> {
        val live = ArrayList<StatusBarLyricHost>(hosts.size)
        val iterator = hosts.iterator()
        while (iterator.hasNext()) {
            val host = iterator.next().get()
            if (host == null) {
                iterator.remove()
            } else {
                live.add(host)
            }
        }
        return live
    }

    fun registerNotificationIconContainer(root: ViewGroup, iconContainer: View) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { registerNotificationIconContainer(root, iconContainer) }
            return
        }
        var host = root.getTag(R.id.hyperlyric_status_bar_lyric_host)
                as? StatusBarLyricHost
        if (host == null) {
            registerInflatedRoot(root)
            host = root.getTag(R.id.hyperlyric_status_bar_lyric_host)
                    as? StatusBarLyricHost
        }
        host?.attachNotificationIconContainer(iconContainer)
    }

    fun onNotificationIconNativeVisibilityRequested(view: View, visibility: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                onNotificationIconNativeVisibilityRequested(view, visibility)
            }
            return
        }
        liveHosts().forEach { host ->
            host.onNotificationIconContainerNativeVisibilityRequested(view, visibility)
        }
    }

    fun onNotificationIconLayoutUpdated(root: ViewGroup) {
        val host = root.getTag(R.id.hyperlyric_status_bar_lyric_host) as? StatusBarLyricHost
        host?.onNotificationIconLayoutUpdated()
    }

    fun refreshNotificationIconIslandBounds() {
        liveHosts().forEach(StatusBarLyricHost::refreshNotificationIconIslandBounds)
    }

    fun enforceManagedClockVisibility(clock: View, systemVisibility: Int? = null) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { enforceManagedClockVisibility(clock, systemVisibility) }
            return
        }
        liveHosts().forEach { host ->
            host.enforceManagedClockVisibility(clock, systemVisibility)
        }
    }

    fun managesClockVisibility(clock: View): Boolean =
        Looper.myLooper() == Looper.getMainLooper() &&
                liveHosts().any { host -> host.managesClockVisibility(clock) }

    fun prepareForHotReload(): List<ViewGroup> {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "StatusBarLyricHostRegistry.prepareForHotReload must run on the main thread"
        }
        val roots = liveHosts().mapNotNull { host ->
            host.rootView()?.also { host.releaseForHotReload() }
        }
        hosts.clear()
        return roots.distinct()
    }

    fun adoptHotReloadRoots(roots: List<ViewGroup>): Int {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "StatusBarLyricHostRegistry.adoptHotReloadRoots must run on the main thread"
        }
        val uniqueAttachedRoots = ArrayList<ViewGroup>(roots.size)
        roots.forEach { root ->
            if (root.isAttachedToWindow && uniqueAttachedRoots.none { it === root }) {
                uniqueAttachedRoots += root
            }
        }
        uniqueAttachedRoots.forEach(::registerInflatedRoot)
        return uniqueAttachedRoots.count { root ->
            root.getTag(R.id.hyperlyric_status_bar_lyric_host) is StatusBarLyricHost
        }
    }

    fun discoverExistingRoots(): List<ViewGroup> {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "StatusBarLyricHostRegistry.discoverExistingRoots must run on the main thread"
        }
        val windowRoots = collectWindowManagerRootViews()
        if (windowRoots.isEmpty()) return emptyList()

        val discovered = mutableListOf<ViewGroup>()
        val queue = ArrayDeque<View>()
        windowRoots.forEach(queue::addLast)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current is ViewGroup) {
                if (isStatusBarView(current) && current.isAttachedToWindow) {
                    if (discovered.none { it === current }) {
                        discovered += current
                    }
                    continue
                }
                for (index in 0 until current.childCount) {
                    current.getChildAt(index)?.let(queue::addLast)
                }
            }
        }
        return discovered
    }

    fun cleanupForHotReload() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "StatusBarLyricHostRegistry.cleanupForHotReload must run on the main thread"
        }
        liveHosts().forEach(StatusBarLyricHost::releaseForHotReload)
        hosts.clear()
    }

    private fun addIfMissing(host: StatusBarLyricHost) {
        if (hosts.any { it.get() === host }) return
        hosts += WeakReference(host)
    }

    private fun isStatusBarView(view: View): Boolean {
        var clazz: Class<*>? = view.javaClass
        while (clazz != null) {
            if (clazz.name == STATUS_BAR_VIEW_CLASS) return true
            clazz = clazz.superclass
        }
        return false
    }

    private fun collectWindowManagerRootViews(): List<View> {
        return runCatching {
            val wmgClass = Class.forName("android.view.WindowManagerGlobal")
            val instance = wmgClass.getDeclaredMethod("getInstance").invoke(null)
                ?: return emptyList()

            val fromField = runCatching {
                val viewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
                val lock = runCatching {
                    wmgClass.getDeclaredField("mLock").apply { isAccessible = true }.get(instance)
                }.getOrNull()
                val snapshot = if (lock != null) {
                    synchronized(lock) { (viewsField.get(instance) as? List<*>)?.toList().orEmpty() }
                } else {
                    (viewsField.get(instance) as? List<*>)?.toList().orEmpty()
                }
                snapshot.filterIsInstance<View>()
            }.getOrNull()
            if (!fromField.isNullOrEmpty()) return fromField

            val getNames = wmgClass.getDeclaredMethod("getViewRootNames").apply { isAccessible = true }
            val getRoot = wmgClass.getDeclaredMethod("getRootView", String::class.java).apply {
                isAccessible = true
            }
            val names = getNames.invoke(instance) as? Array<*> ?: return emptyList()
            names.mapNotNull { name ->
                (name as? String)?.let { getRoot.invoke(instance, it) as? View }
            }
        }.onFailure { error ->
            HookLogger.w(TAG, "扫描 WindowManagerGlobal 状态栏宿主失败: reason=${error.message}")
        }.getOrDefault(emptyList())
    }
}
