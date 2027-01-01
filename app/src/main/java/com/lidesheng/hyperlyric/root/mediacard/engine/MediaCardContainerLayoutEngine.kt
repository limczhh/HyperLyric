// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutEngine
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPlan
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutRequest
import com.lidesheng.hyperlyric.common.media.layout.MediaSeamlessRole
import com.lidesheng.hyperlyric.common.media.layout.MediaSlotFrame
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.mediacard.island.style.IslandExpandedMediaForegroundStyler
import com.lidesheng.hyperlyric.root.mediacard.notification.background.NotificationMediaBackgroundController
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 基于容器 `onMeasure` / `onLayout` 的统一媒体卡片布局引擎。
 *
 * - 脱离 `ConstraintSet` 反射与 XML 约束残留，直接根据宿主实测物理像素宽高求解并排布原生子 View；
 * - 超级岛容器 `PlayerIslandConstraintLayout` 经原厂 `calSizeByDensity()` 传入 EXACTLY 尺寸，
 *   引擎自动以实测 `(calWidth, calHeight)` 归一化，彻底消除 pluginDensity 与 uiDensity 错配；
 * - 非受管 `ConstraintLayout` 在首行 O(1) 无锁检查 Tag 与缓存类引用后直接放行，零额外开销。
 */
internal object MediaCardContainerLayoutEngine {
    private const val TAG = "MediaCardLayoutEngine"
    private const val CONSTRAINT_LAYOUT_CLASS = "androidx.constraintlayout.widget.ConstraintLayout"
    private const val NOTIFICATION_CONTROLLER_CLASS =
        "com.android.systemui.statusbar.notification.mediacontrol.MiuiMediaViewControllerImpl"
    private const val ISLAND_BINDER_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.MiuiIslandMediaViewBinderImpl"

    private val hookedClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )

    @Volatile
    private var cachedPlayerIslandClass: Class<*>? = null

    private val setMeasuredDimensionMethod: Method? = runCatching {
        View::class.java.getDeclaredMethod(
            "setMeasuredDimension",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        ).apply { isAccessible = true }
    }.getOrNull()

    fun prepareForHotReload() {
        hookedClassLoaders.clear()
        cachedPlayerIslandClass = null
        ViewSlots.clearCaches()
        MediaCardHeightHooks.clearForHotReload()
        MediaCardSlotAppearanceApplier.clearCaches()
    }

    fun install(xposedModule: XposedModule, classLoader: ClassLoader) {
        if (!MediaCardRuntimeConfig.current.enabled) return
        if (!shouldInstallEngine(classLoader)) return
        if (!hookedClassLoaders.add(classLoader)) return

        val constraintLayoutClass = runCatching {
            classLoader.loadClass(CONSTRAINT_LAYOUT_CLASS)
        }.getOrNull()
        if (constraintLayoutClass == null || setMeasuredDimensionMethod == null) {
            hookedClassLoaders.remove(classLoader)
            HookLogger.w(TAG, "跳过统一媒体卡片容器布局引擎: 缺少 ConstraintLayout 或 setMeasuredDimension")
            return
        }

        val intType = requireNotNull(Int::class.javaPrimitiveType)
        val boolType = requireNotNull(Boolean::class.javaPrimitiveType)
        val onMeasure = runCatching {
            constraintLayoutClass.getDeclaredMethod("onMeasure", intType, intType)
                .apply { isAccessible = true }
        }.getOrNull()
        val onLayout = runCatching {
            constraintLayoutClass.getDeclaredMethod(
                "onLayout",
                boolType,
                intType,
                intType,
                intType,
                intType
            ).apply { isAccessible = true }
        }.getOrNull()

        if (onMeasure == null || onLayout == null) {
            hookedClassLoaders.remove(classLoader)
            HookLogger.w(TAG, "跳过统一媒体卡片容器布局引擎: 缺少 onMeasure/onLayout")
            return
        }

        runCatching {
            xposedModule.managedHook(
                executable = onMeasure,
                capability = "media.card.engine.on_measure",
                hooker = OnMeasureHook(),
            )
            xposedModule.managedHook(
                executable = onLayout,
                capability = "media.card.engine.on_layout",
                hooker = OnLayoutHook(),
            )
            MediaCardHeightHooks.installNotificationHeaderHeightHooks(xposedModule, classLoader)
            MediaCardHeightHooks.installIslandPlayerHeightHooks(xposedModule, classLoader)
            installNativeForegroundColorHooks(xposedModule, classLoader)
            HookLogger.d(TAG, "统一媒体卡片容器布局引擎已安装")
        }.onFailure { error ->
            hookedClassLoaders.remove(classLoader)
            HookLogger.e(TAG, "安装统一媒体卡片容器布局引擎失败", error)
        }
    }

    fun installIslandPluginHeightHook(xposedModule: XposedModule, pluginClassLoader: ClassLoader) {
        MediaCardHeightHooks.installIslandPluginHeightHook(
            xposedModule = xposedModule,
            pluginClassLoader = pluginClassLoader,
            isManagedPlayer = ::isManagedPlayer,
        )
    }

    fun notificationCustomHeightPx(context: Context, inFullAod: Boolean = false): Int? =
        MediaCardHeightHooks.notificationCustomHeightPx(context, inFullAod)

    fun attachNotificationPlayer(player: ViewGroup) {
        if (!shouldManageNotification()) return
        val binding = ensureBinding(player, MediaCardHost.NOTIFICATION)
        val lp = player.layoutParams
        if (lp != null && player.getTag(MediaCardLayoutTags.ORIGINAL_PLAYER_HEIGHT) == null) {
            player.setTag(MediaCardLayoutTags.ORIGINAL_PLAYER_HEIGHT, lp.height)
        }
        val inFullAod = (player.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean) == true
        notificationCustomHeightPx(player.context, inFullAod)?.let { customH ->
            if (lp != null && lp.height != customH) lp.height = customH
            val parent = player.parent as? View
            if (parent != null && parent.javaClass.name == MediaCardHeightHooks.MEDIA_HEADER_VIEW_CLASS) {
                ViewSlots.findFieldCached(parent.javaClass, "mediaLockScreenHeight")?.let { field ->
                    try { field.setInt(parent, customH) } catch (_: Throwable) {}
                }
            }
        }
        if (isActivelyManaged(player, binding)) {
            player.requestLayout()
        }
    }

    fun attachIslandPlayer(player: ViewGroup) {
        if (!shouldManageIsland(player)) return
        ensureBinding(player, MediaCardHost.ISLAND_EXPANDED)
        player.requestLayout()
    }

    fun updateFullAodState(player: ViewGroup?, inFullAod: Boolean) {
        player ?: return
        val prev = player.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean
        if (prev == inFullAod) return
        player.setTag(MediaCardLayoutTags.CARD_IN_FULL_AOD, inFullAod)
        if (player.getTag(MediaCardLayoutTags.HOST_BINDING) !is HostBinding) return

        val lp = player.layoutParams
        if (lp != null) {
            if (player.getTag(MediaCardLayoutTags.ORIGINAL_PLAYER_HEIGHT) == null) {
                player.setTag(MediaCardLayoutTags.ORIGINAL_PLAYER_HEIGHT, lp.height)
            }
            val targetH = notificationCustomHeightPx(player.context, inFullAod)
                ?: (player.getTag(MediaCardLayoutTags.ORIGINAL_PLAYER_HEIGHT) as? Int)
            if (targetH != null && lp.height != targetH) {
                lp.height = targetH
            }
        }
        player.requestLayout()
    }

    /**
     * 供通知中心 / 超级岛背景与前景色控制器在完成自定义前景色应用或短路原生 `updateForegroundColors`
     * 时回传最新背景明暗状态，保证深浅自适应自定义颜色即时生效。
     */
    fun notifyBackgroundToneChanged(container: ViewGroup?, backgroundIsDark: Boolean?) {
        container ?: return
        if (!isManagedPlayer(container)) return
        onNativeForegroundColorsUpdated(container, backgroundIsDark)
    }

    fun isManagedPlayer(view: View?): Boolean {
        val container = view as? ViewGroup ?: return false
        val binding = container.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding ?: return false
        return isActivelyManaged(container, binding)
    }

    fun refreshSeamlessIfManaged(player: ViewGroup?) {
        player ?: return
        val binding = player.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding ?: return
        if (!isActivelyManaged(player, binding)) return
        val plan = binding.lastPlan ?: return
        val slots = binding.slots ?: return
        val seamless = slots.seamless ?: return
        if (!plan.seamless.visible || seamless.visibility != View.VISIBLE) return

        val isCustom = binding.lastRequest?.isCustomSpec == true
        val backgroundIsDark = resolveCardBackgroundIsDark(player, slots)
        MediaCardSlotAppearanceApplier.applyIconViewAppearance(
            seamless, plan.seamless, isCustom, backgroundIsDark
        )
        if (plan.seamlessRole == MediaSeamlessRole.DEVICE_SWITCH || plan.seamlessRole == MediaSeamlessRole.APP_ICON) {
            MediaCardSlotAppearanceApplier.applyActionButtonScale(seamless, plan.seamless.iconScale ?: 1.0f)
        }
    }

    fun applyActionIconScaleIfManaged(button: ImageButton) {
        val parent = button.parent as? ViewGroup ?: return
        val binding = parent.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding ?: return
        if (!isActivelyManaged(parent, binding)) return
        val plan = binding.lastPlan ?: return
        val slots = binding.slots ?: return
        val index = slots.actions.indexOfFirst { it === button }
        val frame = plan.actions.getOrNull(index) ?: return
        if (!frame.visible || button.visibility != View.VISIBLE) return

        val isCustom = binding.lastRequest?.isCustomSpec == true
        val backgroundIsDark = resolveCardBackgroundIsDark(parent, slots)
        MediaCardSlotAppearanceApplier.applyIconViewAppearance(button, frame, isCustom, backgroundIsDark)
        MediaCardSlotAppearanceApplier.applyActionButtonScale(button, frame.iconScale ?: 1.0f)
    }

    fun shouldManageNotificationNormal(): Boolean {
        val config = MediaCardRuntimeConfig.current.notification
        return config.hasCustomLayoutSpec ||
            config.layoutStyle != RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM
    }

    fun shouldManageNotification(): Boolean {
        return shouldManageNotificationNormal() ||
            MediaCardRuntimeConfig.current.alwaysOnDisplay.hasCustomLayoutSpec
    }

    fun shouldManageIsland(view: View? = null): Boolean {
        val config = MediaCardRuntimeConfig.current.islandExpanded
        return config.hasCustomLayoutSpec ||
            config.layoutStyle != RootConstants.ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE_SYSTEM
    }

    internal fun shouldInstallEngineForCurrentConfig(): Boolean =
        shouldManageNotification() || shouldManageIsland(null)

    private fun shouldInstallEngine(classLoader: ClassLoader): Boolean {
        if (!shouldInstallEngineForCurrentConfig()) {
            cachedPlayerIslandClass = null
            return false
        }
        cachedPlayerIslandClass = runCatching {
            classLoader.loadClass(MediaCardHeightHooks.PLAYER_ISLAND_CLASS)
        }.getOrNull()
        return true
    }

    private fun isActivelyManaged(container: ViewGroup, binding: HostBinding): Boolean {
        if (binding.host == MediaCardHost.ISLAND_EXPANDED) {
            return shouldManageIsland(container)
        }
        val inFullAod = (container.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean) == true
        return if (inFullAod) {
            MediaCardRuntimeConfig.current.alwaysOnDisplay.hasCustomLayoutSpec ||
                shouldManageNotificationNormal()
        } else {
            shouldManageNotificationNormal()
        }
    }

    private fun ensureBinding(player: ViewGroup, host: MediaCardHost): HostBinding {
        val existing = player.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding
        if (existing != null && existing.host == host) return existing
        return HostBinding(host).also {
            player.setTag(MediaCardLayoutTags.HOST_BINDING, it)
        }
    }

    private fun resolveBinding(view: ViewGroup): HostBinding? {
        (view.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding)?.let { return it }
        val islandCls = cachedPlayerIslandClass
        if (islandCls != null && islandCls.isInstance(view) && shouldManageIsland(view)) {
            return ensureBinding(view, MediaCardHost.ISLAND_EXPANDED)
        }
        return null
    }

    private class OnMeasureHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val container = chain.thisObject as? ViewGroup ?: return chain.proceed()
            val binding = resolveBinding(container) ?: return chain.proceed()
            if (!isActivelyManaged(container, binding)) return chain.proceed()
            val widthSpec = chain.args.getOrNull(0) as? Int ?: return chain.proceed()
            val heightSpec = chain.args.getOrNull(1) as? Int ?: return chain.proceed()

            val slots = binding.resolveSlots(container) ?: return chain.proceed()
            // 探测到第三方模块注入的子 View 时，先委托原生 ConstraintLayout 按其原有约束完成测量，
            // 再覆盖托管槽位与全卡背景层，避免第三方子 View 被强行拉满全卡或尺寸错乱。
            if (slots.hasThirdPartyChildren) {
                chain.proceed()
            }

            val handled = runCatching {
                performMeasure(container, binding, slots, widthSpec, heightSpec)
            }.onFailure { error ->
                HookLogger.e(TAG, "媒体卡片 onMeasure 执行失败，回退原生布局", error)
            }.getOrDefault(false)

            return if (handled) null else if (slots.hasThirdPartyChildren) null else chain.proceed()
        }
    }

    private class OnLayoutHook : Hooker {
        override fun intercept(chain: Chain): Any? {
            val container = chain.thisObject as? ViewGroup ?: return chain.proceed()
            val binding = container.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding
                ?: return chain.proceed()
            if (!isActivelyManaged(container, binding)) return chain.proceed()

            val slots = binding.resolveSlots(container) ?: return chain.proceed()
            if (slots.hasThirdPartyChildren) {
                chain.proceed()
            }

            val handled = runCatching {
                performLayout(container, binding, slots)
            }.onFailure { error ->
                HookLogger.e(TAG, "媒体卡片 onLayout 执行失败，回退原生布局", error)
            }.getOrDefault(false)

            return if (handled) null else if (slots.hasThirdPartyChildren) null else chain.proceed()
        }
    }

    private fun performMeasure(
        container: ViewGroup,
        binding: HostBinding,
        slots: ViewSlots,
        widthSpec: Int,
        heightSpec: Int,
    ): Boolean {
        val targetWidth = resolveContainerWidth(container, widthSpec)
        val targetHeight = resolveContainerHeight(container, binding.host, heightSpec)
        if (targetWidth <= 0 || targetHeight <= 0) return false

        val request = buildRequest(container, binding.host, targetWidth, targetHeight)
        val backgroundIsDark = resolveCardBackgroundIsDark(container, slots)
        val initialPlan = MediaCardLayoutEngine.solve(request)
        MediaCardSlotAppearanceApplier.applyTextMetrics(slots, initialPlan, backgroundIsDark)

        val measuredTitleH = measureTextHeight(slots.title, initialPlan.title)
        val measuredArtistH = measureTextHeight(slots.artist, initialPlan.artist)
        val measuredTimeH = measureTextHeight(slots.elapsedTime, initialPlan.elapsedTime)
        val measuredAppNameH = measureTextHeight(slots.miuiAppName, initialPlan.miuiAppName)

        val finalPlan = MediaCardLayoutEngine.solve(
            request.copy(
                measuredTitleHeightPx = measuredTitleH,
                measuredArtistHeightPx = measuredArtistH,
                measuredTimeHeightPx = measuredTimeH,
                measuredAppNameHeightPx = measuredAppNameH,
            )
        )
        binding.lastPlan = finalPlan
        binding.lastRequest = request
        binding.lastWidth = targetWidth
        binding.lastHeight = targetHeight

        val fullWidthSpec = View.MeasureSpec.makeMeasureSpec(targetWidth, View.MeasureSpec.EXACTLY)
        val fullHeightSpec = View.MeasureSpec.makeMeasureSpec(targetHeight, View.MeasureSpec.EXACTLY)
        // 仅对明确白名单内的全卡片背景层执行全卡拉伸，不再盲目拉伸第三方模块注入的子 View
        for (bg in slots.fullBleedBackgrounds) {
            if (bg.visibility != View.GONE) {
                bg.measure(fullWidthSpec, fullHeightSpec)
            }
        }

        slots.actionsAnchor?.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.EXACTLY),
        )

        measureAlbumArt(slots, finalPlan, request)
        measureSlotView(slots.title, finalPlan.title)
        measureSlotView(slots.artist, finalPlan.artist)
        measureSeamless(slots, finalPlan, request, backgroundIsDark)
        measureProgressBar(slots, finalPlan, backgroundIsDark)
        measureSlotView(slots.elapsedTime, finalPlan.elapsedTime)
        measureSlotView(slots.totalTime, finalPlan.totalTime)

        slots.actions.forEachIndexed { index, button ->
            val frame = finalPlan.actions.getOrNull(index) ?: MediaSlotFrame.GONE
            if (button != null) {
                measureSlotView(button, frame, preserveNativeHidden = true)
                if (frame.visible && button.visibility == View.VISIBLE) {
                    MediaCardSlotAppearanceApplier.applyIconViewAppearance(
                        button, frame, request.isCustomSpec, backgroundIsDark
                    )
                    MediaCardSlotAppearanceApplier.applyActionButtonScale(button, frame.iconScale ?: 1.0f)
                }
            }
        }

        measureSlotView(slots.musicWave, finalPlan.musicWave)
        if (finalPlan.musicWave.visible && slots.musicWave != null) {
            MediaCardSlotAppearanceApplier.applyBoxContentAppearance(
                slots.musicWave, finalPlan.musicWave, request.isCustomSpec, backgroundIsDark
            )
        }
        measureSlotView(slots.miuiAppName, finalPlan.miuiAppName)
        measureSlotView(slots.pixelAppIcon, finalPlan.pixelAppIcon)
        if (finalPlan.pixelAppIcon.visible && slots.pixelAppIcon != null) {
            MediaCardSlotAppearanceApplier.applyBoxContentAppearance(
                slots.pixelAppIcon, finalPlan.pixelAppIcon, request.isCustomSpec, backgroundIsDark
            )
        }

        setMeasuredDimensionMethod?.invoke(container, targetWidth, targetHeight)
        return true
    }

    private fun performLayout(container: ViewGroup, binding: HostBinding, slots: ViewSlots): Boolean {
        val width = container.measuredWidth.takeIf { it > 0 } ?: container.width
        val height = container.measuredHeight.takeIf { it > 0 } ?: container.height
        if (width <= 0 || height <= 0) return false

        val request = binding.lastRequest?.takeIf {
            binding.lastWidth == width && binding.lastHeight == height
        } ?: buildRequest(container, binding.host, width, height)

        val plan = binding.lastPlan?.takeIf {
            binding.lastWidth == width && binding.lastHeight == height
        } ?: MediaCardLayoutEngine.solve(request).also {
            binding.lastPlan = it
            binding.lastRequest = request
            binding.lastWidth = width
            binding.lastHeight = height
        }

        for (bg in slots.fullBleedBackgrounds) {
            if (bg.visibility != View.GONE) {
                bg.layout(0, 0, width, height)
            }
        }

        slots.actionsAnchor?.layout(0, 0, 0, 0)

        layoutSlotView(slots.albumArt, plan.albumArt)
        if (plan.albumArt.visible) {
            layoutAlbumArtChildren(slots, plan, request)
        }
        layoutSlotView(slots.title, plan.title)
        layoutSlotView(slots.artist, plan.artist)
        layoutSlotView(slots.seamless, plan.seamless)
        layoutSlotView(slots.progressBar, plan.progressBar)
        layoutSlotView(slots.elapsedTime, plan.elapsedTime)
        layoutSlotView(slots.totalTime, plan.totalTime)

        slots.actions.forEachIndexed { index, button ->
            val frame = plan.actions.getOrNull(index) ?: MediaSlotFrame.GONE
            layoutSlotView(button, frame, preserveNativeHidden = true)
        }

        layoutSlotView(slots.musicWave, plan.musicWave)
        layoutSlotView(slots.miuiAppName, plan.miuiAppName)
        layoutSlotView(slots.pixelAppIcon, plan.pixelAppIcon)
        return true
    }

    private fun resolveContainerWidth(container: ViewGroup, widthSpec: Int): Int {
        val mode = View.MeasureSpec.getMode(widthSpec)
        val size = View.MeasureSpec.getSize(widthSpec)
        return when (mode) {
            View.MeasureSpec.EXACTLY, View.MeasureSpec.AT_MOST -> size
            else -> container.resources.displayMetrics.widthPixels
        }
    }

    private fun resolveContainerHeight(
        container: ViewGroup,
        host: MediaCardHost,
        heightSpec: Int,
    ): Int {
        if (host == MediaCardHost.NOTIFICATION) {
            val inFullAod = (container.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean) == true
            notificationCustomHeightPx(container.context, inFullAod)?.let { return it }
        }
        val mode = View.MeasureSpec.getMode(heightSpec)
        val size = View.MeasureSpec.getSize(heightSpec)
        if (mode == View.MeasureSpec.EXACTLY && size > 0) return size

        val defaultPx = if (host == MediaCardHost.ISLAND_EXPANDED) {
            val islandCfg = MediaCardRuntimeConfig.current.islandExpanded
            val ratio = islandCfg.effectiveLayoutSpec.cardHeight /
                MediaCardHost.ISLAND_EXPANDED.defaultCardHeight
            val density = MediaCardHeightHooks.readPluginDensity(container.javaClass.classLoader)
                ?: container.resources.displayMetrics.density
            (MediaCardHost.ISLAND_EXPANDED.refHeight * ratio * density).roundToInt()
        } else {
            MediaCardHeightHooks.nativeNotificationExpandedHeightPx(container.context).roundToInt()
        }
        return if (mode == View.MeasureSpec.AT_MOST && size > 0) {
            minOf(size, defaultPx)
        } else {
            defaultPx
        }
    }

    private fun buildRequest(
        container: ViewGroup,
        host: MediaCardHost,
        widthPx: Int,
        heightPx: Int,
    ): MediaCardLayoutRequest {
        val snapshot = MediaCardRuntimeConfig.current
        val isRtl = container.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val fontScale = container.resources.configuration.fontScale.takeIf { it.isFinite() && it > 0f } ?: 1.0f
        return if (host == MediaCardHost.ISLAND_EXPANDED) {
            val cfg = snapshot.islandExpanded
            MediaCardLayoutRequest(
                host = host,
                widthPx = widthPx,
                heightPx = heightPx,
                spec = cfg.effectiveLayoutSpec,
                isCustomSpec = cfg.hasCustomLayoutSpec,
                coverHidden = cfg.coverStyle == RootConstants.ISLAND_EXPANDED_MEDIA_COVER_STYLE_HIDDEN,
                hideDeviceSwitch = cfg.hideDeviceSwitch,
                hideCustomActions = cfg.hideCustomActions,
                actionAlignLeft = cfg.actionAlignLeft,
                actionOrder = cfg.actionOrder,
                fontScale = fontScale,
                isRtl = isRtl,
            )
        } else {
            val cfg = snapshot.notification
            val aod = snapshot.alwaysOnDisplay
            val inFullAod = (container.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean) == true
            val resolvedSpec = when {
                inFullAod && aod.customLayoutSpec != null -> aod.customLayoutSpec
                inFullAod && !aod.disableMediaCardCollapsing -> {
                    val base = cfg.effectiveLayoutSpec
                    base.copy(
                        cardHeight = (base.cardHeight * MediaCardHeightHooks.fullAodHeightRatio()).coerceAtLeast(100f),
                        progressBar = base.progressBar.copy(visible = false),
                        elapsedTime = base.elapsedTime.copy(visible = false),
                        totalTime = base.totalTime.copy(visible = false),
                    ).clamped()
                }
                else -> cfg.effectiveLayoutSpec
            }
            MediaCardLayoutRequest(
                host = host,
                widthPx = widthPx,
                heightPx = heightPx,
                spec = resolvedSpec,
                isCustomSpec = (inFullAod && aod.customLayoutSpec != null) || cfg.hasCustomLayoutSpec,
                coverHidden = cfg.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN,
                hideDeviceSwitch = cfg.hideDeviceSwitch,
                hideCustomActions = cfg.hideCustomActions,
                actionAlignLeft = cfg.actionAlignLeft,
                actionOrder = cfg.actionOrder,
                fontScale = fontScale,
                isRtl = isRtl,
            )
        }
    }

    private fun installNativeForegroundColorHooks(
        xposedModule: XposedModule,
        classLoader: ClassLoader,
    ) {
        runCatching {
            val ctrlClass = classLoader.loadClass(NOTIFICATION_CONTROLLER_CLASS)
            val method = ctrlClass.declaredMethods.firstOrNull {
                it.name == "updateForegroundColors" && it.parameterCount == 0
            }?.apply { isAccessible = true } ?: return@runCatching
            xposedModule.managedHook(
                executable = method,
                capability = "media.card.engine.notification_foreground_colors",
                hooker = object : Hooker {
                    override fun intercept(chain: Chain): Any? {
                        val controller = chain.thisObject
                        val container = controller?.let(::extractNotificationPlayerContainer)
                        if (container != null && isManagedPlayer(container)) {
                            clearCustomColorOverridesForNativeSample(container)
                        }
                        val result = chain.proceed()
                        if (container != null && isManagedPlayer(container)) {
                            val explicitDark = NotificationMediaBackgroundController.currentBackgroundIsDark(controller)
                            onNativeForegroundColorsUpdated(container, explicitDark)
                        }
                        return result
                    }
                },
            )
        }.onFailure { error ->
            HookLogger.w(TAG, "跳过通知中心原生前景色同步 Hook: ${error.message}")
        }

        runCatching {
            val binderClass = classLoader.loadClass(ISLAND_BINDER_CLASS)
            val method = binderClass.declaredMethods.firstOrNull {
                it.name == "updateForegroundColors" && it.parameterCount == 1
            }?.apply { isAccessible = true } ?: return@runCatching
            xposedModule.managedHook(
                executable = method,
                capability = "media.card.engine.island_foreground_colors",
                hooker = object : Hooker {
                    override fun intercept(chain: Chain): Any? {
                        val holder = chain.args.firstOrNull()
                        val container = holder?.let(::extractIslandPlayerContainer)
                        if (container != null && isManagedPlayer(container)) {
                            clearCustomColorOverridesForNativeSample(container)
                        }
                        val result = chain.proceed()
                        if (container != null && isManagedPlayer(container)) {
                            val palettePrimary =
                                IslandExpandedMediaForegroundStyler.appliedPalette(holder)?.primary
                            val explicitDark = palettePrimary?.let {
                                ColorUtils.calculateLuminance(it) > 0.45
                            }
                            onNativeForegroundColorsUpdated(container, explicitDark)
                        }
                        return result
                    }
                },
            )
        }.onFailure { error ->
            HookLogger.w(TAG, "跳过超级岛原生前景色同步 Hook: ${error.message}")
        }
    }

    private fun extractNotificationPlayerContainer(controller: Any): ViewGroup? {
        val holder = ViewSlots.findFieldCached(controller.javaClass, "holder")
            ?.let { runCatching { it.get(controller) }.getOrNull() }
            ?: return null
        return ViewSlots.findFieldCached(holder.javaClass, "player")
            ?.let { runCatching { it.get(holder) as? ViewGroup }.getOrNull() }
            ?: ViewSlots.findFieldCached(holder.javaClass, "mediaView")
                ?.let { runCatching { it.get(holder) as? ViewGroup }.getOrNull() }
    }

    private fun extractIslandPlayerContainer(holder: Any): ViewGroup? =
        ViewSlots.findFieldCached(holder.javaClass, "player")
            ?.let { runCatching { it.get(holder) as? ViewGroup }.getOrNull() }

    private fun clearCustomColorOverridesForNativeSample(container: ViewGroup) {
        val binding = container.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding ?: return
        val slots = binding.slots ?: return
        slots.title?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        slots.artist?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        slots.elapsedTime?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        slots.totalTime?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        slots.progressBar?.let {
            it.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
            it.setTag(MediaCardLayoutTags.CUSTOM_SEEKBAR_COLOR_KEY, null)
        }
        slots.seamless?.let {
            MediaCardSlotAppearanceApplier.findPrimaryImageView(it)
                ?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
        }
        slots.actions.forEach { btn ->
            btn?.let {
                MediaCardSlotAppearanceApplier.findPrimaryImageView(it)
                    ?.setTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE, null)
            }
        }
    }

    private fun onNativeForegroundColorsUpdated(container: ViewGroup, explicitBackgroundIsDark: Boolean?) {
        val binding = container.getTag(MediaCardLayoutTags.HOST_BINDING) as? HostBinding ?: return
        val slots = binding.resolveSlots(container) ?: return
        val isDark = explicitBackgroundIsDark ?: inferBackgroundIsDarkFromNativeViews(container, slots)
        container.setTag(MediaCardLayoutTags.CARD_BACKGROUND_IS_DARK, isDark)
        val plan = binding.lastPlan ?: return
        val snapshot = MediaCardRuntimeConfig.current
        val inFullAod = (container.getTag(MediaCardLayoutTags.CARD_IN_FULL_AOD) as? Boolean) == true
        val isCustom = if (binding.host == MediaCardHost.ISLAND_EXPANDED) {
            snapshot.islandExpanded.hasCustomLayoutSpec
        } else {
            (inFullAod && snapshot.alwaysOnDisplay.hasCustomLayoutSpec) || snapshot.notification.hasCustomLayoutSpec
        }
        MediaCardSlotAppearanceApplier.applyTextMetrics(slots, plan, isDark)
        if (plan.progressBar.visible && slots.progressBar != null) {
            MediaCardSlotAppearanceApplier.applyProgressBarAppearance(slots.progressBar, plan.progressBar, plan, isDark)
        }
        if (plan.seamless.visible && slots.seamless != null) {
            MediaCardSlotAppearanceApplier.applyIconViewAppearance(slots.seamless, plan.seamless, isCustom, isDark)
            if (plan.seamlessRole == MediaSeamlessRole.DEVICE_SWITCH || plan.seamlessRole == MediaSeamlessRole.APP_ICON) {
                MediaCardSlotAppearanceApplier.applyActionButtonScale(slots.seamless, plan.seamless.iconScale ?: 1.0f)
            }
        }
        slots.actions.forEachIndexed { idx, btn ->
            val frame = plan.actions.getOrNull(idx) ?: return@forEachIndexed
            if (btn != null && frame.visible && btn.visibility == View.VISIBLE) {
                MediaCardSlotAppearanceApplier.applyIconViewAppearance(btn, frame, isCustom, isDark)
                MediaCardSlotAppearanceApplier.applyActionButtonScale(btn, frame.iconScale ?: 1.0f)
            }
        }
        if (plan.musicWave.visible && slots.musicWave != null) {
            MediaCardSlotAppearanceApplier.applyBoxContentAppearance(
                slots.musicWave, plan.musicWave, isCustom, isDark
            )
        }
        if (plan.pixelAppIcon.visible && slots.pixelAppIcon != null) {
            MediaCardSlotAppearanceApplier.applyBoxContentAppearance(
                slots.pixelAppIcon, plan.pixelAppIcon, isCustom, isDark
            )
        }
    }

    private fun resolveCardBackgroundIsDark(container: ViewGroup, slots: ViewSlots): Boolean {
        (container.getTag(MediaCardLayoutTags.CARD_BACKGROUND_IS_DARK) as? Boolean)?.let { return it }
        return inferBackgroundIsDarkFromNativeViews(container, slots)
    }

    private fun inferBackgroundIsDarkFromNativeViews(container: ViewGroup, slots: ViewSlots): Boolean {
        slots.title?.takeIf { it.getTag(MediaCardLayoutTags.CUSTOM_COLOR_OVERRIDE) != true }?.let { tv ->
            return ColorUtils.calculateLuminance(tv.currentTextColor) > 0.45
        }
        val nightMode = container.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun measureTextHeight(view: TextView?, frame: MediaSlotFrame): Int {
        if (view == null || !frame.visible) return 0
        val w = frame.rect.width().roundToInt().coerceAtLeast(1)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        return view.measuredHeight
    }

    private fun measureAlbumArt(
        slots: ViewSlots,
        plan: MediaCardLayoutPlan,
        request: MediaCardLayoutRequest,
    ) {
        val albumArt = slots.albumArt ?: return
        if (!plan.albumArt.visible) {
            if (albumArt.visibility != View.GONE) albumArt.visibility = View.GONE
            return
        }
        if (albumArt.visibility != View.VISIBLE) albumArt.visibility = View.VISIBLE
        val w = plan.albumArt.rect.width().roundToInt().coerceAtLeast(1)
        val h = plan.albumArt.rect.height().roundToInt().coerceAtLeast(1)

        slots.albumArtImage?.let { img ->
            val lp = img.layoutParams
            if (lp != null && (lp.width != w || lp.height != h)) {
                lp.width = w
                lp.height = h
            }
        }
        val hideCoverSource = if (request.host == MediaCardHost.ISLAND_EXPANDED) {
            MediaCardRuntimeConfig.current.islandExpanded.hideCoverSource
        } else {
            MediaCardRuntimeConfig.current.notification.hideCoverSource
        }
        slots.coverSource?.let { src ->
            val showSource = !hideCoverSource
            val targetVis = if (showSource) View.VISIBLE else View.GONE
            if (src.visibility != targetVis) src.visibility = targetVis
            if (showSource) {
                val sz = plan.coverSourceSizePx.roundToInt().coerceAtLeast(1)
                val lp = src.layoutParams
                if (lp != null && (lp.width != sz || lp.height != sz)) {
                    lp.width = sz
                    lp.height = sz
                }
            }
        }

        albumArt.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        slots.albumArtImage?.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        slots.coverSource?.takeIf { it.visibility == View.VISIBLE }?.let { src ->
            val sz = plan.coverSourceSizePx.roundToInt().coerceAtLeast(1)
            src.measure(
                View.MeasureSpec.makeMeasureSpec(sz, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(sz, View.MeasureSpec.EXACTLY),
            )
        }

        MediaCardSlotAppearanceApplier.applyCustomCoverRadius(slots, plan, request)
        if (abs(albumArt.alpha - plan.albumArt.alpha) > 0.005f) {
            albumArt.alpha = plan.albumArt.alpha
        }
        slots.albumArtImage?.let { img ->
            val scale = plan.albumArt.contentScale.coerceIn(0.25f, 2.5f)
            if (abs(img.scaleX - scale) > 0.005f) img.scaleX = scale
            if (abs(img.scaleY - scale) > 0.005f) img.scaleY = scale
        }
    }

    private fun layoutAlbumArtChildren(
        slots: ViewSlots,
        plan: MediaCardLayoutPlan,
        request: MediaCardLayoutRequest,
    ) {
        val w = plan.albumArt.rect.width().roundToInt().coerceAtLeast(1)
        val h = plan.albumArt.rect.height().roundToInt().coerceAtLeast(1)
        slots.albumArtImage?.layout(0, 0, w, h)
        val src = slots.coverSource ?: return
        if (src.visibility != View.VISIBLE) return
        val sz = plan.coverSourceSizePx.roundToInt().coerceAtLeast(1)
        val margin = plan.coverSourceMarginPx.roundToInt().coerceAtLeast(0)
        val left = if (request.isRtl) margin else (w - margin - sz).coerceAtLeast(0)
        val top = (h - margin - sz).coerceAtLeast(0)
        src.layout(left, top, left + sz, top + sz)
    }

    private fun measureSeamless(
        slots: ViewSlots,
        plan: MediaCardLayoutPlan,
        request: MediaCardLayoutRequest,
        backgroundIsDark: Boolean,
    ) {
        val seamless = slots.seamless ?: return
        if (!plan.seamless.visible) {
            if (seamless.visibility != View.GONE) seamless.visibility = View.GONE
            return
        }
        if (plan.seamlessRole == MediaSeamlessRole.APP_IDENTITY) {
            MediaCardSlotAppearanceApplier.syncOneUiIdentityMetrics(seamless, plan)
        }
        measureSlotView(seamless, plan.seamless)
        MediaCardSlotAppearanceApplier.applyIconViewAppearance(
            seamless, plan.seamless, request.isCustomSpec, backgroundIsDark
        )
        if (plan.seamlessRole == MediaSeamlessRole.DEVICE_SWITCH || plan.seamlessRole == MediaSeamlessRole.APP_ICON) {
            MediaCardSlotAppearanceApplier.applyActionButtonScale(seamless, plan.seamless.iconScale ?: 1.0f)
        }
    }

    private fun measureProgressBar(
        slots: ViewSlots,
        plan: MediaCardLayoutPlan,
        backgroundIsDark: Boolean,
    ) {
        val progressBar = slots.progressBar ?: return
        val frame = plan.progressBar
        if (!frame.visible) {
            if (progressBar.visibility != View.GONE) progressBar.visibility = View.GONE
            return
        }
        MediaCardSlotAppearanceApplier.applyProgressBarAppearance(progressBar, frame, plan, backgroundIsDark)
        measureSlotView(progressBar, frame)
    }

    private fun measureSlotView(
        view: View?,
        frame: MediaSlotFrame,
        preserveNativeHidden: Boolean = false,
    ) {
        view ?: return
        if (!frame.visible) {
            if (view.visibility != frame.visibility) {
                view.setTag(MediaCardLayoutTags.ENGINE_HIDDEN, true)
                view.visibility = frame.visibility
            }
            return
        }
        if (preserveNativeHidden && view.visibility != View.VISIBLE) {
            if (view.getTag(MediaCardLayoutTags.ENGINE_HIDDEN) != true) {
                // 尊重 SystemUI 原生隐藏的空动作槽位，不强行将其恢复可见
                return
            }
        }
        if (view.visibility != View.VISIBLE) {
            view.visibility = View.VISIBLE
        }
        if (view.getTag(MediaCardLayoutTags.ENGINE_HIDDEN) == true) {
            view.setTag(MediaCardLayoutTags.ENGINE_HIDDEN, null)
        }
        val w = frame.rect.width().roundToInt().coerceAtLeast(1)
        val h = frame.rect.height().roundToInt().coerceAtLeast(1)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
    }

    private fun layoutSlotView(
        view: View?,
        frame: MediaSlotFrame,
        preserveNativeHidden: Boolean = false,
    ) {
        view ?: return
        if (!frame.visible) {
            if (view.visibility != frame.visibility) {
                view.setTag(MediaCardLayoutTags.ENGINE_HIDDEN, true)
                view.visibility = frame.visibility
            }
            return
        }
        if (preserveNativeHidden && view.visibility != View.VISIBLE) {
            if (view.getTag(MediaCardLayoutTags.ENGINE_HIDDEN) != true) {
                return
            }
        }
        if (view.visibility != frame.visibility) view.visibility = frame.visibility
        val l = frame.rect.left.roundToInt()
        val t = frame.rect.top.roundToInt()
        val r = frame.rect.right.roundToInt().coerceAtLeast(l + 1)
        val b = frame.rect.bottom.roundToInt().coerceAtLeast(t + 1)
        view.layout(l, t, r, b)
    }
}
