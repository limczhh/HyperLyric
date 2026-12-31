// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.hooks

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.media.session.MediaSession
import android.os.Bundle
import android.os.UserHandle
import android.service.notification.StatusBarNotification
import android.view.View
import com.lidesheng.hyperlyric.root.managedHook
import com.lidesheng.hyperlyric.root.utils.HookLogger
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModule
import java.util.Collections
import java.util.WeakHashMap

/**
 * Some media apps (such as Soda Music using a Service PendingIntent, or QQ Music Lite / Bodian
 * using a Broadcast PendingIntent) do not attach an Activity PendingIntent to their media
 * notification / session. HyperOS Dynamic Island's freeform eligibility check and launch path
 * require an Activity PendingIntent, so provide the app's launcher Activity temporarily during
 * eligibility checks and the final freeform launch for media islands.
 */
internal object MediaIslandMiniWindowCompatHooker {
    private const val TAG = "MediaIslandMiniWindow"
    private const val ISLAND_BASE_CONTENT_VIEW =
        "miui.systemui.dynamicisland.window.content.DynamicIslandBaseContentView"
    private const val ISLAND_CONTENT_VIEW =
        "miui.systemui.dynamicisland.window.content.DynamicIslandContentView"
    private const val DYNAMIC_ISLAND_CONTROLLER =
        "com.android.systemui.statusbar.notification.DynamicIslandController"
    private const val MEDIA_PACKAGE = "miui.pkg.name"
    private const val MEDIA_USER_ID = "miui.user.id"
    private const val MEDIA_SBN = "miui.sbn"
    private const val MEDIA_PENDING_INTENT = "miui.pending.intent"
    private const val OPEN_FREEFORM_CALLBACK = "onDynamicPluginCallback_openFreeform"
    private const val ACTIVITY_REQUEST_CODE_SALT = 0x484C4D57 // "HLMW"

    private val pluginClassLoaders = Collections.newSetFromMap(
        Collections.synchronizedMap(WeakHashMap<ClassLoader, Boolean>())
    )
    private val systemUiClassLoaders = Collections.newSetFromMap(
        Collections.synchronizedMap(WeakHashMap<ClassLoader, Boolean>())
    )
    private val loggedStages = Collections.synchronizedSet(mutableSetOf<String>())

    fun hookPlugin(module: XposedModule, classLoader: ClassLoader) {
        if (!pluginClassLoaders.add(classLoader)) return
        try {
            val baseView = classLoader.loadClass(ISLAND_BASE_CONTENT_VIEW)
            val contentView = classLoader.loadClass(ISLAND_CONTENT_VIEW)
            val method = baseView.getDeclaredMethod("canExpandedViewSlide", contentView)
            require(method.returnType == Boolean::class.javaPrimitiveType) {
                "Unexpected return type: $method"
            }
            method.isAccessible = true
            module.managedHook(
                executable = method,
                capability = "island.media.activity_intent.eligibility",
                hooker = SlideEligibilityHooker(),
            )
            HookLogger.d(TAG, "媒体超级岛小窗资格通用兼容 Hook 已安装: target=$method")
        } catch (error: ClassNotFoundException) {
            pluginClassLoaders.remove(classLoader)
            HookLogger.d(TAG, "当前插件没有媒体小窗兼容目标，跳过: ${error.message}")
        } catch (error: NoSuchMethodException) {
            pluginClassLoaders.remove(classLoader)
            HookLogger.d(TAG, "当前插件没有媒体小窗资格方法，跳过: ${error.message}")
        } catch (error: Throwable) {
            pluginClassLoaders.remove(classLoader)
            HookLogger.e(TAG, "安装媒体超级岛小窗资格通用兼容 Hook 失败", error)
        }
    }

    fun hookSystemUi(module: XposedModule, classLoader: ClassLoader) {
        if (!systemUiClassLoaders.add(classLoader)) return
        try {
            val targetClass = classLoader.loadClass(DYNAMIC_ISLAND_CONTROLLER)
            val method = targetClass.getDeclaredMethod(
                "onDynamicPluginCallback",
                String::class.java,
                Bundle::class.java,
            )
            method.isAccessible = true
            module.managedHook(
                executable = method,
                capability = "island.media.activity_intent.freeform_callback",
                hooker = FreeformCallbackHooker(),
            )
            HookLogger.d(TAG, "媒体超级岛 freeform 启动通用兼容 Hook 已安装: target=$method")
        } catch (error: ClassNotFoundException) {
            systemUiClassLoaders.remove(classLoader)
            HookLogger.d(TAG, "当前 SystemUI 没有媒体 freeform 兼容目标，跳过: ${error.message}")
        } catch (error: NoSuchMethodException) {
            systemUiClassLoaders.remove(classLoader)
            HookLogger.d(TAG, "当前 SystemUI 没有 freeform 回调方法，跳过: ${error.message}")
        } catch (error: Throwable) {
            systemUiClassLoaders.remove(classLoader)
            HookLogger.e(TAG, "安装媒体超级岛 freeform 启动通用兼容 Hook 失败", error)
        }
    }

    fun prepareForHotReload() {
        pluginClassLoaders.clear()
        systemUiClassLoaders.clear()
        loggedStages.clear()
    }

    fun resolveFreeformIntent(context: Context, extras: Bundle): PendingIntent? {
        val mutation = createActivityIntentMutation(context, listOf(extras), "ordinary_freeform")
        return try {
            readPendingIntent(extras)
        } finally {
            mutation?.restore()
        }
    }

    private class SlideEligibilityHooker : Hooker {
        override fun intercept(chain: Chain): Any? {
            val view = chain.args.firstOrNull() ?: return chain.proceed()
            val context = (chain.thisObject as? View)?.context ?: return chain.proceed()
            val bundles = islandDataBundles(chain.thisObject, view)
            val mutation = createActivityIntentMutation(context, bundles, "eligibility")
                ?: return chain.proceed()
            return try {
                chain.proceed()
            } finally {
                mutation.restore()
            }
        }
    }

    private class FreeformCallbackHooker : Hooker {
        override fun intercept(chain: Chain): Any? {
            if (chain.args.firstOrNull() != OPEN_FREEFORM_CALLBACK) return chain.proceed()
            val extras = chain.args.getOrNull(1) as? Bundle ?: return chain.proceed()
            val controller = chain.thisObject ?: return chain.proceed()
            val context = readField(controller, "context") as? Context ?: return chain.proceed()
            val mutation = createActivityIntentMutation(context, listOf(extras), "freeform")
                ?: return chain.proceed()
            return try {
                chain.proceed()
            } finally {
                mutation.restore()
            }
        }
    }

    private fun createActivityIntentMutation(
        context: Context,
        bundles: List<Bundle>,
        stage: String,
    ): IntentMutation? {
        val uniqueBundles = identityDistinct(bundles)
        if (uniqueBundles.isEmpty()) return null
        val statusBarNotifications = uniqueBundles.mapNotNull(::readStatusBarNotification)
        val mediaIntents = uniqueBundles.mapNotNull { bundle ->
            readPendingIntent(bundle)?.let { bundle to it }
        }
        val hasMediaSession = statusBarNotifications.any(::hasMediaSessionToken)
        // Restrict fallback strictly to media islands (identified by miui.pending.intent or
        // Notification.EXTRA_MEDIA_SESSION) so non-media notifications keep native behavior.
        if (mediaIntents.isEmpty() && !hasMediaSession) return null

        val packageName = uniqueBundles.firstNotNullOfOrNull { bundle ->
            bundle.getString(MEDIA_PACKAGE)?.takeIf(String::isNotEmpty)
        } ?: statusBarNotifications.firstOrNull()?.packageName?.takeIf(String::isNotEmpty)
            ?: return null

        val notificationIntents = statusBarNotifications.mapNotNull { sbn ->
            sbn.notification?.let { notification -> notification to notification.contentIntent }
        }
        val hasNonActivityNotificationIntent = notificationIntents.any { (_, pendingIntent) ->
            pendingIntent != null && !isActivity(pendingIntent)
        }
        val hasNonActivityMediaIntent = mediaIntents.any { (_, pendingIntent) ->
            !isActivity(pendingIntent)
        }
        val missingAllIntents = hasMediaSession &&
            mediaIntents.isEmpty() &&
            notificationIntents.isNotEmpty() &&
            notificationIntents.all { (_, pendingIntent) -> pendingIntent == null }

        if (!hasNonActivityNotificationIntent && !hasNonActivityMediaIntent && !missingAllIntents) {
            return null
        }

        val userId = uniqueBundles.firstNotNullOfOrNull { bundle ->
            if (bundle.containsKey(MEDIA_USER_ID)) bundle.getInt(MEDIA_USER_ID) else null
        } ?: statusBarNotifications.firstOrNull()?.let(::readStatusBarNotificationUserId)
            ?: 0
        val activityPendingIntent = createActivityPendingIntent(context, packageName, userId)
            ?: return null

        val restoreActions = mutableListOf<() -> Unit>()
        val seenNotifications = Collections.newSetFromMap(
            java.util.IdentityHashMap<Notification, Boolean>()
        )
        notificationIntents.forEach { (notification, original) ->
            val shouldReplace = if (original == null) missingAllIntents else !isActivity(original)
            if (shouldReplace && seenNotifications.add(notification)) {
                notification.contentIntent = activityPendingIntent
                restoreActions += {
                    if (notification.contentIntent === activityPendingIntent) {
                        notification.contentIntent = original
                    }
                }
            }
        }
        mediaIntents.forEach { (bundle, original) ->
            if (!isActivity(original)) {
                bundle.putParcelable(MEDIA_PENDING_INTENT, activityPendingIntent)
                restoreActions += {
                    val current = readPendingIntent(bundle)
                    if (current === activityPendingIntent) {
                        bundle.putParcelable(MEDIA_PENDING_INTENT, original)
                    }
                }
            }
        }
        if (restoreActions.isEmpty()) return null
        if (loggedStages.add("$stage:$packageName")) {
            HookLogger.d(TAG, "已为媒体应用临时提供 Activity PendingIntent: pkg=$packageName, stage=$stage")
        }
        return IntentMutation(restoreActions)
    }

    private fun createActivityPendingIntent(
        context: Context,
        packageName: String,
        userId: Int,
    ): PendingIntent? {
        return runCatching {
            val userContext = contextForUser(context, userId)
            val launchIntent = userContext.packageManager
                .getLaunchIntentForPackage(packageName)
                ?: return null
            val component = launchIntent.component
            if (component == null || component.packageName != packageName) return null
            PendingIntent.getActivity(
                userContext,
                requestCodeFor(packageName),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ).takeIf(::isActivity)
        }.onFailure { error ->
            HookLogger.w(TAG, "无法解析媒体应用启动 Activity: pkg=$packageName, reason=${error.message}")
        }.getOrNull()
    }

    private fun requestCodeFor(packageName: String): Int =
        ACTIVITY_REQUEST_CODE_SALT xor packageName.hashCode()

    private fun contextForUser(context: Context, userId: Int): Context {
        if (userId < 0) return context
        return runCatching {
            val user = UserHandle::class.java
                .getDeclaredMethod("of", Int::class.javaPrimitiveType)
                .invoke(null, userId)
            val createContextAsUser = Context::class.java.getDeclaredMethod(
                "createContextAsUser",
                UserHandle::class.java,
                Int::class.javaPrimitiveType,
            )
            createContextAsUser.isAccessible = true
            createContextAsUser.invoke(context, user, 0) as Context
        }.getOrDefault(context)
    }

    private fun islandDataBundles(receiver: Any?, contentView: Any): List<Bundle> {
        val data = buildList {
            callNoArg(contentView, "getCurrentIslandData")?.let(::add)
            readField(receiver, "currentIslandData")?.let(::add)
        }
        return data.mapNotNull { callNoArg(it, "getExtras") as? Bundle }
    }

    private fun readStatusBarNotification(bundle: Bundle): StatusBarNotification? =
        runCatching {
            bundle.getParcelable(MEDIA_SBN, StatusBarNotification::class.java)
        }.getOrNull()

    private fun hasMediaSessionToken(statusBarNotification: StatusBarNotification): Boolean =
        runCatching {
            statusBarNotification.notification?.extras?.getParcelable(
                Notification.EXTRA_MEDIA_SESSION,
                MediaSession.Token::class.java,
            ) != null
        }.getOrDefault(false)

    private fun readPendingIntent(bundle: Bundle): PendingIntent? = runCatching {
        bundle.getParcelable(MEDIA_PENDING_INTENT, PendingIntent::class.java)
    }.getOrNull()

    private fun readStatusBarNotificationUserId(
        statusBarNotification: StatusBarNotification,
    ): Int? {
        val user = runCatching { statusBarNotification.user }.getOrNull() ?: return null
        return runCatching {
            user.javaClass.methods.firstOrNull {
                it.name == "getIdentifier" && it.parameterTypes.isEmpty()
            }?.invoke(user) as? Int
        }.getOrNull()
    }

    private fun isActivity(pendingIntent: PendingIntent): Boolean =
        runCatching { pendingIntent.isActivity }.getOrDefault(false)

    private fun callNoArg(receiver: Any?, methodName: String): Any? {
        receiver ?: return null
        return runCatching {
            receiver.javaClass.methods.firstOrNull {
                it.name == methodName && it.parameterTypes.isEmpty()
            }?.invoke(receiver)
        }.getOrNull()
    }

    private fun readField(receiver: Any?, name: String): Any? {
        var current = receiver?.javaClass
        while (current != null) {
            val field = current.declaredFields.firstOrNull { it.name == name }
            if (field != null) {
                return runCatching {
                    field.isAccessible = true
                    field.get(receiver)
                }.getOrNull()
            }
            current = current.superclass
        }
        return null
    }

    private fun identityDistinct(values: List<Bundle>): List<Bundle> {
        val seen = Collections.newSetFromMap(java.util.IdentityHashMap<Bundle, Boolean>())
        return values.filter(seen::add)
    }

    private class IntentMutation(
        private val restoreActions: List<() -> Unit>,
    ) {
        fun restore() {
            restoreActions.asReversed().forEach { restore ->
                runCatching(restore).onFailure { error ->
                    HookLogger.e(TAG, "恢复媒体通知 PendingIntent 失败", error)
                }
            }
        }
    }
}
