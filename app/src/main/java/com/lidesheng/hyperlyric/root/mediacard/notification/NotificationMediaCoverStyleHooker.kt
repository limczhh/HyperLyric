// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.notification

import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaSeamlessRole
import com.lidesheng.hyperlyric.root.HookRuntimeContext
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.MediaCoverRotationController
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardContainerLayoutEngine
import com.lidesheng.hyperlyric.root.mediacard.engine.MediaCardHeightHooks
import com.lidesheng.hyperlyric.root.mediacard.engine.NativeMediaConstraintPatcher
import com.lidesheng.hyperlyric.root.mediacard.notification.aod.NotificationMediaFullAodAnimatedHeightHook
import com.lidesheng.hyperlyric.root.mediacard.notification.aod.NotificationMediaFullAodHook
import com.lidesheng.hyperlyric.root.mediacard.notification.aod.NotificationMediaFullAodRefreshHooker
import com.lidesheng.hyperlyric.root.mediacard.notification.background.NotificationMediaBackgroundController
import com.lidesheng.hyperlyric.root.mediacard.notification.accessory.NotificationMediaMiuiStyle
import com.lidesheng.hyperlyric.root.mediacard.notification.accessory.NotificationMediaOneUiStyle
import com.lidesheng.hyperlyric.root.mediacard.notification.accessory.NotificationMediaPixelStyle
import com.lidesheng.hyperlyric.root.mediacard.notification.style.NotificationMediaCoverStyler
import com.lidesheng.hyperlyric.root.mediacard.notification.style.NotificationMediaForegroundStyler
import com.lidesheng.hyperlyric.root.utils.HookLogger
import com.lidesheng.hyperlyric.root.managedHook
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Executable
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.roundToInt

object NotificationMediaCoverStyleHooker {
    private const val TAG = "NotificationMediaCoverStyleHooker"

    private val runtimeConfig: MediaCardRuntimeConfig.Snapshot
        get() = MediaCardRuntimeConfig.current

    private val hookedClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )
    private val nativeApis =
        Collections.synchronizedMap(WeakHashMap<ClassLoader, NotificationMediaHostApi>())
    private val nativeUnavailableClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )
    private val colorOsAppIconStates =
        Collections.synchronizedMap(WeakHashMap<ViewGroup, ColorOsAppIconState>())
    private val colorOsDeviceSwitchSources =
        Collections.synchronizedMap(WeakHashMap<ImageButton, ImageView>())
    private val boundSessionIdentities =
        Collections.synchronizedMap(WeakHashMap<Any, String>())

    fun hook(xposedModule: XposedModule, classLoader: ClassLoader) {
        if (!hookedClassLoaders.add(classLoader)) return

        val api = resolveApi(classLoader) ?: run {
            hookedClassLoaders.remove(classLoader)
            return
        }
        NotificationMediaForegroundStyler.setAppliedListener { controller ->
            val cfg = runtimeConfig.notification
            val spec = cfg.effectiveLayoutSpec
            val aodSpec = runtimeConfig.alwaysOnDisplay.customLayoutSpec
            val needsAppNameColor =
                cfg.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                    cfg.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                    spec.appName.visible ||
                    spec.seamlessRole == MediaSeamlessRole.APP_IDENTITY ||
                    (aodSpec?.appName?.visible == true) ||
                    (aodSpec?.seamlessRole == MediaSeamlessRole.APP_IDENTITY)
            if (needsAppNameColor) {
                runCatching { refreshAppNameColor(controller) }
                    .onFailure { HookLogger.e(TAG, "刷新媒体卡片应用名称颜色失败", it) }
            }
        }
        val methods = api.hookMethods.filter(::isHookRequired)
        val handles = mutableListOf<HookHandle>()
        methods.forEach { method ->
            runCatching {
                val hooker = hookerFor(method)
                    ?: error("No hooker for ${method.declaringClass.name}.${method.name}")
                handles += xposedModule.managedHook(
                    executable = method,
                    capability = "media.notification.cover.${method.name}",
                    hooker = hooker,
                )
            }.onFailure { error ->
                HookLogger.e(
                    TAG,
                    "安装通知中心媒体卡片 Hook 失败: " +
                            "method=${method.declaringClass.simpleName}.${method.name}",
                    error
                )
            }
        }

        if (handles.size != methods.size) {
            handles.forEach { handle ->
                HookRuntimeContext.forgetHook(xposedModule, handle)
                try { handle.unhook() } catch (_: Throwable) {}
            }
            hookedClassLoaders.remove(classLoader)
            HookLogger.w(TAG, "通知中心媒体卡片 Hook 安装不完整")
        } else {
            HookLogger.d(TAG, "通知中心媒体卡片 Hook 已初始化: methods=${handles.size}")
        }
    }

    fun isTargetMethod(method: Method): Boolean {
        return when (method.declaringClass.name) {
            NotificationMediaHostClasses.VIEW_CONTROLLER -> when (method.name) {
                "attach", "bindMediaData", "setSeamless" -> method.parameterCount == 1
                "detach" -> method.parameterCount == 0
                "onFullAodStateChanged" ->
                    method.parameterCount == 1 &&
                            method.parameterTypes[0] == Boolean::class.javaPrimitiveType
                "updateForegroundColors" -> method.parameterCount == 0
                else -> false
            }

            NotificationMediaHostClasses.ACTION_BUTTON_UTILS -> when (method.name) {
                "setSemanticButton" -> method.parameterCount == 2
                "bindButtonsCommon" -> method.parameterCount == 3
                else -> false
            }

            NotificationMediaHostClasses.MEDIA_HEADER_VIEW ->
                method.name == "setAnimateHeight" &&
                        method.parameterCount == 1 &&
                        method.parameterTypes[0] == Int::class.javaPrimitiveType

            NotificationMediaHostClasses.LAYOUT_CONTROLLER ->
                method.name in listOf("loadLayout\$1", "loadLayout") && method.parameterCount == 0

            else -> false
        }
    }

    fun hookerFor(executable: Executable): Hooker? {
        val method = executable as? Method ?: return null
        if (!isTargetMethod(method)) return null
        return when (method.declaringClass.name) {
            NotificationMediaHostClasses.VIEW_CONTROLLER -> when (method.name) {
                "onFullAodStateChanged" -> NotificationMediaFullAodHook(
                    keepExpanded = ::shouldKeepExpandedInFullAod,
                    onStateChanged = { controller, inFullAod ->
                        NotificationMediaFullAodRefreshHooker.onFullAodStateChanged(controller, inFullAod)
                        val api = resolveApi(controller.javaClass.classLoader) ?: return@NotificationMediaFullAodHook
                        val holder = api.getHolder(controller) ?: return@NotificationMediaFullAodHook
                        val player = api.getPlayer(holder) ?: return@NotificationMediaFullAodHook
                        MediaCardContainerLayoutEngine.updateFullAodState(player, inFullAod)
                    },
                    onApplied = { controller -> applyStyle(controller, null) },
                    onFailure = { error ->
                        HookLogger.e(TAG, "应用通知中心 Full AOD 媒体样式失败", error)
                    }
                )

                else -> ControllerHook(method.name)
            }

            NotificationMediaHostClasses.ACTION_BUTTON_UTILS -> ActionButtonHook()
            NotificationMediaHostClasses.MEDIA_HEADER_VIEW ->
                NotificationMediaFullAodAnimatedHeightHook(
                    keepExpanded = ::shouldKeepExpandedInFullAod
                )
            NotificationMediaHostClasses.LAYOUT_CONTROLLER -> LayoutLoadHook()
            else -> null
        }
    }

    private fun isHookRequired(method: Method): Boolean {
        if (!runtimeConfig.enabled) return false
        val config = runtimeConfig.notification
        val aodSpec = runtimeConfig.alwaysOnDisplay.customLayoutSpec
        val spec = config.effectiveLayoutSpec
        val hasAccessoryCapability =
            spec.appName.visible ||
                spec.appIcon.visible ||
                spec.seamlessRole == MediaSeamlessRole.APP_ICON ||
                spec.seamlessRole == MediaSeamlessRole.APP_IDENTITY ||
                spec.action4AsDeviceSwitch ||
                (aodSpec?.appName?.visible == true) ||
                (aodSpec?.appIcon?.visible == true) ||
                (aodSpec?.seamlessRole == MediaSeamlessRole.APP_ICON) ||
                (aodSpec?.seamlessRole == MediaSeamlessRole.APP_IDENTITY) ||
                (aodSpec?.action4AsDeviceSwitch == true)
        val managedLayout = MediaCardContainerLayoutEngine.shouldManageNotification()
        return when (method.declaringClass.name) {
            NotificationMediaHostClasses.VIEW_CONTROLLER -> when (method.name) {
                "attach", "bindMediaData" ->
                    managedLayout ||
                            config.coverStyle != RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_DEFAULT ||
                            config.hideCoverSource ||
                            config.hideDeviceSwitch ||
                            config.hideCustomActions ||
                            config.layoutStyle != RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
                "detach" ->
                    hasAccessoryCapability ||
                            NotificationMediaFullAodRefreshHooker.isEnabled() ||
                            config.coverStyle ==
                                RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE ||
                            config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS ||
                            config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                            config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                            config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
                "setSeamless" ->
                    managedLayout ||
                        hasAccessoryCapability ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL ||
                        config.backgroundStyle !=
                            RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT ||
                        config.ambientFlowMode !=
                            RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
                "onFullAodStateChanged" ->
                    managedLayout ||
                        runtimeConfig.alwaysOnDisplay.hasCustomLayoutSpec ||
                        shouldKeepExpandedInFullAod() ||
                        NotificationMediaFullAodRefreshHooker.isEnabled()
                "updateForegroundColors" ->
                    hasAccessoryCapability ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                        config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
                else -> false
            }

            NotificationMediaHostClasses.ACTION_BUTTON_UTILS ->
                managedLayout ||
                    MediaCardContainerLayoutEngine.shouldManageIsland(null) ||
                    config.hideCustomActions ||
                    config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                    config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                    config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
            NotificationMediaHostClasses.MEDIA_HEADER_VIEW ->
                managedLayout || runtimeConfig.alwaysOnDisplay.hasCustomLayoutSpec || shouldKeepExpandedInFullAod()
            NotificationMediaHostClasses.LAYOUT_CONTROLLER ->
                needsNativeDefaultPatch(config)
            else -> false
        }
    }

    internal fun needsNativeDefaultPatch(config: MediaCardRuntimeConfig.Notification): Boolean {
        if (
            config.hasCustomLayoutSpec ||
            config.layoutStyle != RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
        ) {
            return false
        }
        return config.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN ||
            config.hideCoverSource ||
            config.hideDeviceSwitch ||
            config.hideCustomActions ||
            config.actionAlignLeft ||
            config.actionOrder != RootConstants.NOTIFICATION_MEDIA_ACTION_ORDER_DEFAULT
    }

    private class LayoutLoadHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!runtimeConfig.enabled) return result
            val config = runtimeConfig.notification
            if (!needsNativeDefaultPatch(config)) return result
            val controller = chain.thisObject ?: return result
            runCatching {
                val api = resolveApi(controller.javaClass.classLoader) ?: return@runCatching
                val normalLayout = api.getNormalLayout(controller) ?: return@runCatching
                val context = api.getLayoutContext(controller) ?: return@runCatching
                NativeMediaConstraintPatcher.patchConstraintSet(
                    normalLayout = normalLayout,
                    normalAlbumLayout = api.getNormalAlbumLayout(controller),
                    context = context,
                    coverHidden = config.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN,
                    hideCoverSource = config.hideCoverSource,
                    hideDeviceSwitch = config.hideDeviceSwitch,
                    hideCustomActions = config.hideCustomActions,
                    actionAlignLeft = config.actionAlignLeft,
                    actionOrder = config.actionOrder,
                )
            }.onFailure { HookLogger.e(TAG, "应用通知中心默认布局原生补丁失败", it) }
            return result
        }
    }

    private class ControllerHook(private val methodName: String) : Hooker {
        override fun intercept(chain: Chain): Any? {
            val controller = chain.thisObject ?: return chain.proceed()
            if (methodName == "detach") {
                NotificationMediaFullAodRefreshHooker.onControllerDetached(controller)
                boundSessionIdentities.remove(controller)
                cleanupStyle(controller)
                return chain.proceed()
            }

            val boundMediaData = if (methodName == "bindMediaData") {
                chain.args.firstOrNull()
            } else {
                null
            }
            val previousSessionIdentity = boundSessionIdentities[controller]
            val nextSessionIdentity = boundMediaData?.let(NotificationMediaDataIdentity::sessionOf)
            val result = chain.proceed()
            if (methodName == "attach" || methodName == "bindMediaData") {
                runCatching {
                    if (methodName == "bindMediaData" &&
                        boundMediaData != null &&
                        previousSessionIdentity != null &&
                        previousSessionIdentity != nextSessionIdentity
                    ) {
                        resolveApi(controller.javaClass.classLoader)
                            ?.refreshArtwork(controller, boundMediaData)
                    }
                    if (nextSessionIdentity != null) {
                        boundSessionIdentities[controller] = nextSessionIdentity
                    }
                    applyStyle(controller, boundMediaData)
                }.onFailure { HookLogger.e(TAG, "应用通知中心媒体卡片样式失败", it) }
            }
            val activeSpec = runtimeConfig.notification.effectiveLayoutSpec
            if (methodName == "setSeamless" &&
                (activeSpec.seamlessRole == MediaSeamlessRole.APP_ICON || activeSpec.action4AsDeviceSwitch)
            ) {
                runCatching { applyColorOsAppIcon(controller) }
                    .onFailure { HookLogger.e(TAG, "应用 ColorOS 媒体卡片应用图标失败", it) }
            }
            if (methodName == "setSeamless" &&
                activeSpec.seamlessRole == MediaSeamlessRole.APP_IDENTITY
            ) {
                runCatching { applyOneUiStyle(controller) }
                    .onFailure { HookLogger.e(TAG, "应用 One UI 媒体卡片应用身份失败", it) }
            }
            if (methodName == "setSeamless" && activeSpec.appIcon.visible) {
                runCatching { refreshPixelAppIcon(controller) }
                    .onFailure { HookLogger.e(TAG, "刷新 Pixel 媒体卡片应用图标失败", it) }
            }
            if (methodName == "setSeamless" && shouldApplyUnifiedForeground(controller)) {
                runCatching { NotificationMediaAmbientFlowHooker.applyUnifiedForeground(controller) }
                    .onFailure { HookLogger.e(TAG, "刷新媒体卡片统一前景色失败", it) }
            }
            if (methodName == "setSeamless") {
                runCatching {
                    val api = resolveApi(controller.javaClass.classLoader)
                    val holder = api?.getHolder(controller)
                    val player = holder?.let(api::getPlayer)
                    MediaCardContainerLayoutEngine.refreshSeamlessIfManaged(player)
                }.onFailure { HookLogger.e(TAG, "刷新媒体卡片设备切换外观失败", it) }
            }
            if (
                methodName == "updateForegroundColors" &&
                    (activeSpec.appName.visible ||
                        activeSpec.seamlessRole == MediaSeamlessRole.APP_IDENTITY ||
                        activeSpec.appIcon.visible)
            ) {
                runCatching {
                    if (activeSpec.appIcon.visible) {
                        refreshPixelAppIcon(controller)
                    }
                    if (activeSpec.appName.visible || activeSpec.seamlessRole == MediaSeamlessRole.APP_IDENTITY) {
                        refreshAppNameColor(controller)
                    }
                }.onFailure { HookLogger.e(TAG, "刷新媒体卡片应用身份失败", it) }
            }
            return result
        }
    }

    private fun shouldApplyUnifiedForeground(controller: Any): Boolean {
        return NotificationMediaBackgroundController.isActive(controller) ||
            runtimeConfig.notification.ambientFlowMode !=
            RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
    }

    private class ActionButtonHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val result = chain.proceed()
            if (!shouldApplyActionButtonStyle()) return result
            (chain.args.firstOrNull() as? ImageButton)?.let { button ->
                val parent = button.parent as? View
                val isIslandButton =
                    parent?.javaClass?.name == MediaCardHeightHooks.PLAYER_ISLAND_CLASS
                if (isIslandButton) {
                    if (MediaCardContainerLayoutEngine.isManagedPlayer(parent)) {
                        MediaCardContainerLayoutEngine.applyActionIconScaleIfManaged(button)
                    }
                    return@let
                }
                when {
                    button.isColorOsDeviceSwitch() -> {
                        applyColorOsDeviceSwitchForButton(button)
                        MediaCardContainerLayoutEngine.applyActionIconScaleIfManaged(button)
                    }

                    MediaCardContainerLayoutEngine.isManagedPlayer(parent) -> {
                        MediaCardContainerLayoutEngine.applyActionIconScaleIfManaged(button)
                    }

                    runtimeConfig.notification.layoutStyle ==
                            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI -> {
                        NotificationMediaOneUiStyle.applyActionButton(button)
                    }

                    runtimeConfig.notification.layoutStyle ==
                            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI -> {
                        NotificationMediaMiuiStyle.applyActionButton(button)
                    }

                    runtimeConfig.notification.layoutStyle ==
                            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL -> {
                        NotificationMediaPixelStyle.applyActionButton(button)
                    }

                    runtimeConfig.notification.hideCustomActions -> {
                        applyCustomActionVisibility(button)
                    }
                }
            }
            return result
        }
    }

    private fun shouldApplyActionButtonStyle(): Boolean {
        val config = runtimeConfig.notification
        return MediaCardContainerLayoutEngine.shouldManageNotification() ||
                MediaCardContainerLayoutEngine.shouldManageIsland(null) ||
                config.hideCustomActions ||
                config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                config.layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
    }

    private fun applyCustomActionVisibility(button: ImageButton) {
        val entryName = runCatching { button.resources.getResourceEntryName(button.id) }.getOrNull()
        if (entryName == "action0" || entryName == "action4") {
            button.visibility = View.INVISIBLE
        }
    }

    private fun applyStyle(controller: Any, mediaData: Any?) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        val player = api.getPlayer(holder)
        if (player != null) {
            MediaCardContainerLayoutEngine.attachNotificationPlayer(player)
        }
        val albumView = api.getAlbumView(holder)
        val albumImage = api.getAlbumImage(holder)
        val config = runtimeConfig.notification
        val layoutStyle = config.layoutStyle
        val spec = config.effectiveLayoutSpec
        val managedLayout = MediaCardContainerLayoutEngine.isManagedPlayer(player)

        api.getSeekBar(holder)?.let { seekBar ->
            if (
                managedLayout ||
                layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS ||
                    layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS ||
                    layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                    layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ||
                    layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
            ) {
                api.removeSeekBarTrackInset(seekBar)
            }
            if (!managedLayout) {
                if (
                    layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS ||
                        layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ||
                        layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL
                ) {
                    applyExpandedMediaSeekBarPadding(seekBar)
                } else if (layoutStyle == RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI) {
                    applyMiuiMediaSeekBarPadding(seekBar)
                }
            }
        }
        if (spec.seamlessRole == MediaSeamlessRole.APP_ICON) {
            if (!managedLayout) applyColorOsTimeAlignment(api, holder)
            applyColorOsAppIcon(api, controller, holder)
        } else if (spec.action4AsDeviceSwitch) {
            applyColorOsDeviceSwitch(api, holder)
        }
        if (spec.seamlessRole == MediaSeamlessRole.APP_IDENTITY) {
            NotificationMediaOneUiStyle.apply(api, controller, holder, mediaData)
        }
        if (spec.appName.visible) {
            NotificationMediaMiuiStyle.apply(api, controller, holder, mediaData)
        }
        if (spec.appIcon.visible) {
            NotificationMediaPixelStyle.apply(api, controller, holder, mediaData)
        }
        if (!spec.elapsedTime.visible && !spec.totalTime.visible) {
            api.getElapsedTimeView(holder)?.visibility = View.GONE
            api.getTotalTimeView(holder)?.visibility = View.GONE
        }

        if (!spec.albumArt.visible) {
            MediaCoverRotationController.detach(albumImage)
            albumView.visibility = View.GONE
        } else when (config.coverStyle) {
            RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE -> {
                MediaCoverRotationController.detach(albumImage)
                NotificationMediaCoverStyler.applyCircle(albumView, albumImage)
            }

            RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE -> {
                NotificationMediaCoverStyler.applyCircle(albumView, albumImage)
                val currentMediaData = api.getMediaData(controller) ?: mediaData
                MediaCoverRotationController.attach(
                    albumImage,
                    api.isPlaying(currentMediaData)
                )
            }

            RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN -> {
                MediaCoverRotationController.detach(albumImage)
                if (!managedLayout && player != null) {
                    NativeMediaConstraintPatcher.applyHiddenCoverGoneMarginsToViews(
                        player = player,
                        albumView = albumView,
                        title = api.getTitleText(holder),
                        artist = api.getArtistText(holder),
                    )
                }
                albumView.visibility = View.GONE
            }
        }
        if (!managedLayout) {
            if (config.hideCoverSource) {
                api.getAppIconView(holder)?.visibility = View.GONE
            }
            if (config.hideDeviceSwitch) {
                api.getSeamlessContainer(holder)?.visibility = View.GONE
            }
            if (config.hideCustomActions) {
                api.getActionButtons(holder).forEach(::applyCustomActionVisibility)
            }
        }
    }

    private fun applyExpandedMediaSeekBarPadding(seekBar: View) {
        val verticalPadding = (16f * seekBar.resources.displayMetrics.density).roundToInt()
        if (
            seekBar.paddingTop == verticalPadding &&
                seekBar.paddingBottom == verticalPadding
        ) return
        seekBar.setPadding(
            seekBar.paddingLeft,
            verticalPadding,
            seekBar.paddingRight,
            verticalPadding
        )
    }

    private fun applyMiuiMediaSeekBarPadding(seekBar: View) {
        val verticalPadding = (16f * seekBar.resources.displayMetrics.density).roundToInt()
        if (
            seekBar.paddingTop == verticalPadding &&
                seekBar.paddingBottom == verticalPadding
        ) return
        seekBar.setPadding(
            seekBar.paddingLeft,
            verticalPadding,
            seekBar.paddingRight,
            verticalPadding
        )
    }

    private fun applyColorOsTimeAlignment(api: NotificationMediaHostApi, holder: Any) {
        api.getElapsedTimeView(holder)?.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        api.getTotalTimeView(holder)?.gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }

    private fun applyColorOsAppIcon(controller: Any) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        applyColorOsAppIcon(api, controller, holder)
    }

    private fun applyColorOsAppIcon(
        api: NotificationMediaHostApi,
        controller: Any,
        holder: Any
    ) {
        val container = api.getSeamlessContainer(holder) ?: return
        val sourceIcon = api.getSeamlessIcon(holder) ?: return
        api.getAppIconDrawable(controller)?.let { drawable ->
            colorOsAppIconStates.getOrPut(container) {
                ColorOsAppIconState(container, sourceIcon)
            }.apply(drawable)
        }
        applyColorOsDeviceSwitch(api, holder)
    }

    private fun applyOneUiStyle(controller: Any) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        NotificationMediaOneUiStyle.apply(api, controller, holder, null)
    }

    private fun refreshAppNameColor(controller: Any) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        val spec = runtimeConfig.notification.effectiveLayoutSpec
        if (spec.appName.visible) {
            NotificationMediaMiuiStyle.refreshAppNameColor(api, holder)
        }
        if (spec.seamlessRole == MediaSeamlessRole.APP_IDENTITY) {
            NotificationMediaOneUiStyle.refreshAppNameColor(api, holder)
        }
    }

    private fun refreshPixelAppIcon(controller: Any) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        NotificationMediaPixelStyle.refreshAppIcon(api, controller, holder)
    }

    private fun applyColorOsDeviceSwitch(api: NotificationMediaHostApi, holder: Any) {
        val action4 = api.getAction4(holder) ?: return
        val sourceIcon = api.getSeamlessIcon(holder) ?: return
        colorOsDeviceSwitchSources[action4] = sourceIcon
        applyColorOsDeviceSwitch(action4, sourceIcon)
    }

    private fun applyColorOsDeviceSwitchForButton(button: ImageButton) {
        colorOsDeviceSwitchSources[button]?.let { sourceIcon ->
            applyColorOsDeviceSwitch(button, sourceIcon)
        }
    }

    private fun applyColorOsDeviceSwitch(button: ImageButton, sourceIcon: ImageView) {
        val drawable = sourceIcon.drawable ?: return
        val copy = runCatching {
            drawable.constantState
                ?.newDrawable(button.resources, button.context.theme)
                ?.mutate()
        }.getOrNull() ?: drawable
        button.setImageDrawable(InsetDrawable(copy, 0.05f))
        button.contentDescription = sourceIcon.contentDescription
        button.isEnabled = true
        button.visibility = View.VISIBLE
        button.setOnClickListener { sourceIcon.performClick() }
    }

    private fun cleanupStyle(controller: Any) {
        val api = resolveApi(controller.javaClass.classLoader) ?: return
        val holder = api.getHolder(controller) ?: return
        NotificationMediaOneUiStyle.restore(api, holder)
        NotificationMediaMiuiStyle.restore(api, holder)
        NotificationMediaPixelStyle.restore(api, holder)
        api.getSeamlessContainer(holder)?.let { container ->
            colorOsAppIconStates.remove(container)?.restore()
        }
        api.getAction4(holder)?.let(colorOsDeviceSwitchSources::remove)
        MediaCoverRotationController.detach(api.getAlbumImage(holder))
    }

    private fun ImageButton.isColorOsDeviceSwitch(): Boolean {
        return runCatching {
            val cfg = runtimeConfig.notification
            cfg.effectiveLayoutSpec.action4AsDeviceSwitch &&
                    resources.getResourceEntryName(id) == "action4" &&
                    colorOsDeviceSwitchSources.containsKey(this)
        }.getOrDefault(false)
    }

    private data class ColorOsAppIconState(
        val container: ViewGroup,
        val sourceIcon: ImageView,
        val originalSourceVisibility: Int = sourceIcon.visibility,
        val originalContainerVisibility: Int = container.visibility,
        val originalContainerBackground: Drawable? = container.background,
        var appIconView: ImageView? = null
    ) {
        fun apply(drawable: Drawable) {
            val iconView = appIconView ?: ImageView(container.context).also { view ->
                view.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                view.scaleType = ImageView.ScaleType.FIT_CENTER
                view.isClickable = false
                view.isFocusable = false
                view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                container.addView(view)
                appIconView = view
            }
            val copy = runCatching {
                drawable.constantState
                    ?.newDrawable(iconView.resources, iconView.context.theme)
                    ?.mutate()
            }.getOrNull() ?: drawable
            iconView.setImageDrawable(copy)
            iconView.imageTintList = null
            iconView.alpha = 1f
            iconView.visibility = View.VISIBLE
            container.background = null
            sourceIcon.visibility = View.GONE
            container.visibility = View.VISIBLE
        }

        fun restore() {
            appIconView?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
            }
            appIconView = null
            container.background = originalContainerBackground
            sourceIcon.visibility = originalSourceVisibility
            container.visibility = originalContainerVisibility
        }
    }

    internal fun shouldKeepExpandedInFullAod(): Boolean {
        if (!runtimeConfig.enabled) return false
        return runtimeConfig.alwaysOnDisplay.hasCustomLayoutSpec ||
            runtimeConfig.alwaysOnDisplay.disableMediaCardCollapsing
    }

    private fun resolveApi(classLoader: ClassLoader?): NotificationMediaHostApi? {
        classLoader ?: return null
        nativeApis[classLoader]?.let { return it }
        return runCatching { NotificationMediaHostApi.create(classLoader) }
            .onSuccess {
                nativeApis[classLoader] = it
                nativeUnavailableClassLoaders.remove(classLoader)
            }
            .onFailure {
                if (nativeUnavailableClassLoaders.add(classLoader)) {
                    HookLogger.w(TAG, "通知中心媒体卡片接口不可用: reason=${it.message}")
                }
            }
            .getOrNull()
    }
}
