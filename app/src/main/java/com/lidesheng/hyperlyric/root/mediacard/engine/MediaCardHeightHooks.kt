// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.content.Context
import android.view.View
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.mediacard.MediaCardRuntimeConfig
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * 媒体卡片双宿主（通知中心 / 超级岛展开态 / 超级岛插件侧）自定义卡片高度同步与插件密度读取。
 */
internal object MediaCardHeightHooks {
    private const val TAG = "MediaCardHeightHooks"
    private const val FULL_AOD_HEIGHT_RATIO = 138f / 185f

    internal const val PLAYER_ISLAND_CLASS =
        "com.android.systemui.statusbar.notification.mediaisland.PlayerIslandConstraintLayout"
    internal const val MEDIA_HEADER_VIEW_CLASS =
        "com.android.systemui.statusbar.notification.mediacontrol.MiuiMediaHeaderView"
    private const val PLUGIN_BASE_CONTENT_VIEW_CLASS =
        "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView"
    private const val PLUGIN_INJECTOR_CLASS =
        "com.android.systemui.statusbar.phone.NotificationListenerWithPluginsInjectorImpl"

    private val hookedPluginClassLoaders = Collections.synchronizedSet(
        Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
    )
    private val pluginCtxFields = Collections.synchronizedMap(WeakHashMap<ClassLoader, Field>())
    private val expandedDimenIdCache = ConcurrentHashMap<String, Int>()
    private val islandDataGetViewCache = ConcurrentHashMap<Class<*>, Method>()
    private val islandDataGetFakeViewCache = ConcurrentHashMap<Class<*>, Method>()

    fun clearForHotReload() {
        hookedPluginClassLoaders.clear()
        pluginCtxFields.clear()
        expandedDimenIdCache.clear()
        islandDataGetViewCache.clear()
        islandDataGetFakeViewCache.clear()
    }

    fun readPluginDensity(classLoader: ClassLoader?): Float? {
        classLoader ?: return null
        val field = pluginCtxFields[classLoader] ?: runCatching {
            val clazz = classLoader.loadClass(PLUGIN_INJECTOR_CLASS)
            clazz.getDeclaredField("pluginCtx").apply { isAccessible = true }
        }.getOrNull()?.also { pluginCtxFields[classLoader] = it } ?: return null
        return runCatching {
            val ctx = field.get(null) as? Context
            ctx?.resources?.displayMetrics?.density
        }.getOrNull()
    }

    @Suppress("DiscouragedApi")
    fun nativeNotificationExpandedHeightPx(context: Context): Float {
        val res = context.resources
        val id = expandedDimenIdCache.getOrPut(context.packageName) {
            res.getIdentifier("qs_media_session_height_expanded", "dimen", context.packageName)
        }
        return if (id != 0) {
            res.getDimensionPixelSize(id).toFloat()
        } else {
            MediaCardHost.NOTIFICATION.refHeight * res.displayMetrics.density
        }
    }

    fun notificationCustomHeightPx(context: Context, inFullAod: Boolean = false): Int? {
        val snapshot = MediaCardRuntimeConfig.current
        val cfg = snapshot.notification
        val aod = snapshot.alwaysOnDisplay
        val activeSpec = when {
            inFullAod && aod.customLayoutSpec != null -> aod.customLayoutSpec
            inFullAod && !aod.disableMediaCardCollapsing -> null
            else -> if (cfg.hasCustomCardHeight) cfg.effectiveLayoutSpec else null
        }
        val useFoldedRatio = inFullAod && aod.customLayoutSpec == null && !aod.disableMediaCardCollapsing
        if (activeSpec == null && !useFoldedRatio) return null

        val nativePx = nativeNotificationExpandedHeightPx(context)
        val ratio = if (activeSpec != null) {
            activeSpec.cardHeight / MediaCardHost.NOTIFICATION.defaultCardHeight
        } else {
            (cfg.effectiveLayoutSpec.cardHeight * FULL_AOD_HEIGHT_RATIO).coerceAtLeast(100f) /
                MediaCardHost.NOTIFICATION.defaultCardHeight
        }
        return (nativePx * ratio).roundToInt().coerceAtLeast(1)
    }

    fun fullAodHeightRatio(): Float = FULL_AOD_HEIGHT_RATIO

    fun installNotificationHeaderHeightHooks(
        xposedModule: XposedModule,
        classLoader: ClassLoader,
    ) {
        val snapshot = MediaCardRuntimeConfig.current
        if (!snapshot.notification.hasCustomCardHeight && !snapshot.alwaysOnDisplay.hasCustomLayoutSpec) {
            return
        }
        runCatching {
            val headerClass = classLoader.loadClass(MEDIA_HEADER_VIEW_CLASS)
            val isFullAodField = ViewSlots.findFieldCached(headerClass, "mInFullAod")
                ?: ViewSlots.findFieldCached(headerClass, "inFullAod")
            fun readHeaderFullAod(header: View): Boolean =
                isFullAodField?.let { f -> runCatching { f.getBoolean(header) }.getOrDefault(false) } ?: false

            val getMinHeight = headerClass.declaredMethods.firstOrNull { method ->
                method.name == "getMinHeight" &&
                    method.parameterCount == 1 &&
                    method.parameterTypes[0] == Boolean::class.javaPrimitiveType
            }?.apply { isAccessible = true }
            if (getMinHeight != null) {
                xposedModule.managedHook(
                    executable = getMinHeight,
                    capability = "media.card.engine.notification_header_height",
                    hooker = object : Hooker {
                        override fun intercept(chain: Chain): Any? {
                            val header = chain.thisObject as? View ?: return chain.proceed()
                            val customPx = notificationCustomHeightPx(header.context, readHeaderFullAod(header))
                                ?: return chain.proceed()
                            return customPx
                        }
                    },
                )
            }
            val getIntrinsicHeight = headerClass.declaredMethods.firstOrNull { method ->
                method.name == "getIntrinsicHeight" && method.parameterCount == 0
            }?.apply { isAccessible = true }
            val animateHeightField = ViewSlots.findFieldCached(headerClass, "mAnimateHeight")
            if (getIntrinsicHeight != null) {
                xposedModule.managedHook(
                    executable = getIntrinsicHeight,
                    capability = "media.card.engine.notification_header_intrinsic_height",
                    hooker = object : Hooker {
                        override fun intercept(chain: Chain): Any? {
                            val nativeHeight = chain.proceed()
                            val header = chain.thisObject as? View ?: return nativeHeight
                            if (header.visibility != View.VISIBLE) return nativeHeight
                            val animH = animateHeightField?.let { f ->
                                runCatching { f.getInt(header) }.getOrDefault(0)
                            } ?: 0
                            if (animH != 0) return nativeHeight
                            return notificationCustomHeightPx(header.context, readHeaderFullAod(header))
                                ?: nativeHeight
                        }
                    },
                )
            }
        }.onFailure { error ->
            HookLogger.w(TAG, "跳过通知中心媒体卡片外层高度 Hook: reason=${error.message}")
        }
    }

    fun installIslandPlayerHeightHooks(
        xposedModule: XposedModule,
        classLoader: ClassLoader,
    ) {
        if (!MediaCardRuntimeConfig.current.islandExpanded.hasCustomCardHeight) return
        runCatching {
            val playerClass = classLoader.loadClass(PLAYER_ISLAND_CLASS)
            val calSize = playerClass.declaredMethods.firstOrNull {
                it.name == "calSizeByDensity" && it.parameterCount == 0
            }?.apply { isAccessible = true } ?: return
            val calHeightField = playerClass.getDeclaredField("calHeight")
                .apply { isAccessible = true }
            xposedModule.managedHook(
                executable = calSize,
                capability = "media.card.engine.island_player_height",
                hooker = object : Hooker {
                    override fun intercept(chain: Chain): Any? {
                        val result = chain.proceed()
                        val islandCfg = MediaCardRuntimeConfig.current.islandExpanded
                        if (!islandCfg.hasCustomCardHeight) return result
                        val player = chain.thisObject as? View ?: return result
                        val density = readPluginDensity(player.javaClass.classLoader)
                            ?: player.resources.displayMetrics.density
                        val ratio = islandCfg.effectiveLayoutSpec.cardHeight /
                            MediaCardHost.ISLAND_EXPANDED.defaultCardHeight
                        val targetH = ((MediaCardHost.ISLAND_EXPANDED.refHeight * ratio * density) + 0.5f)
                            .toInt()
                            .coerceAtLeast(1)
                        calHeightField.setInt(player, targetH)
                        return result
                    }
                },
            )
        }.onFailure { error ->
            HookLogger.w(TAG, "跳过超级岛媒体容器高度 Hook: reason=${error.message}")
        }
    }

    /**
     * 安装插件侧超级岛展开高度 Hook：
     * 允许自定义高度突破原厂 [expanded_min_height(84dp), expanded_max_height(168dp)] 限制，
     * 同步更新 expandedViewHeight 与 real/fake View 的 LayoutParams。
     */
    fun installIslandPluginHeightHook(
        xposedModule: XposedModule,
        pluginClassLoader: ClassLoader,
        isManagedPlayer: (View) -> Boolean,
    ) {
        if (!MediaCardRuntimeConfig.current.enabled) return
        if (!MediaCardRuntimeConfig.current.islandExpanded.hasCustomCardHeight) return
        if (!hookedPluginClassLoaders.add(pluginClassLoader)) return

        runCatching {
            val baseContentClass = pluginClassLoader.loadClass(PLUGIN_BASE_CONTENT_VIEW_CLASS)
            val updateExpandedSize = baseContentClass.declaredMethods.firstOrNull { method ->
                method.name == "updateExpandedSize" &&
                    method.parameterCount == 3 &&
                    method.parameterTypes[0] == Int::class.javaPrimitiveType &&
                    method.parameterTypes[1] == Int::class.javaPrimitiveType
            }?.apply { isAccessible = true } ?: run {
                hookedPluginClassLoaders.remove(pluginClassLoader)
                return
            }
            val expandedHeightField = baseContentClass.getDeclaredField("expandedViewHeight")
                .apply { isAccessible = true }
            val expandedWidthField = baseContentClass.getDeclaredField("expandedViewWidth")
                .apply { isAccessible = true }
            val updateViewLp = baseContentClass.declaredMethods.firstOrNull { method ->
                method.name == "updateViewLayoutParams" &&
                    method.parameterCount == 3 &&
                    method.parameterTypes[1] == Int::class.javaPrimitiveType &&
                    method.parameterTypes[2] == Int::class.javaPrimitiveType
            }?.apply { isAccessible = true }

            xposedModule.managedHook(
                executable = updateExpandedSize,
                capability = "media.card.engine.island_plugin_height",
                hooker = object : Hooker {
                    override fun intercept(chain: Chain): Any? {
                        val result = chain.proceed()
                        val islandCfg = MediaCardRuntimeConfig.current.islandExpanded
                        if (!islandCfg.hasCustomCardHeight) return result
                        val contentView = chain.thisObject as? View ?: return result
                        val islandData = chain.args.getOrNull(2) ?: return result
                        runCatching {
                            val getView = islandDataGetViewCache.computeIfAbsent(islandData.javaClass) { cls ->
                                cls.methods.first { it.name == "getView" && it.parameterCount == 0 }
                            }
                            val view = getView.invoke(islandData) as? View ?: return@runCatching
                            if (view.javaClass.name != PLAYER_ISLAND_CLASS && !isManagedPlayer(view)) {
                                return@runCatching
                            }
                            val pluginDensity = contentView.resources.displayMetrics.density
                            val ratio = islandCfg.effectiveLayoutSpec.cardHeight /
                                MediaCardHost.ISLAND_EXPANDED.defaultCardHeight
                            val targetH = ((MediaCardHost.ISLAND_EXPANDED.refHeight * ratio * pluginDensity) + 0.5f)
                                .toInt()
                                .coerceAtLeast(1)
                            expandedHeightField.setInt(contentView, targetH)
                            val targetW = expandedWidthField.getInt(contentView)
                            updateViewLp?.invoke(contentView, view, targetW, targetH)
                            val getFakeView = runCatching {
                                islandDataGetFakeViewCache.computeIfAbsent(islandData.javaClass) { cls ->
                                    cls.methods.first { it.name == "getFakeView" && it.parameterCount == 0 }
                                }
                            }.getOrNull()
                            val fakeView = getFakeView?.invoke(islandData) as? View
                            if (fakeView != null) {
                                updateViewLp?.invoke(contentView, fakeView, targetW, targetH)
                            }
                        }.onFailure { error ->
                            HookLogger.w(TAG, "同步超级岛插件展开高度失败: ${error.message}")
                        }
                        return result
                    }
                },
            )
            HookLogger.d(TAG, "超级岛插件侧自定义卡片高度 Hook 已安装")
        }.onFailure { error ->
            hookedPluginClassLoaders.remove(pluginClassLoader)
            HookLogger.w(TAG, "跳过超级岛插件侧自定义卡片高度 Hook: reason=${error.message}")
        }
    }
}
