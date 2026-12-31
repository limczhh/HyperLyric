// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.media.asset.MonochromeAppIconAssets
import com.lidesheng.hyperlyric.ui.MainActivity
import com.lidesheng.hyperlyric.utils.LogManager

/**
 * 通知构造器：普通通知与焦点通知共享同一个基础 [NotificationCompat.Builder]。
 * 焦点通知仅在基础通知上附加 [FocusNotificationBuilder] 生成的 `miui.focus.*` Extras。
 */
object NotificationBuilder {
    private const val CHANNEL_ID = "hyper_lyric_live_v4"
    private const val CHANNEL_ID_FOCUS = "hyper_lyric_focus_v1"
    private const val ACTION_TOGGLE_PLAYBACK = "com.lidesheng.hyperlyric.ACTION_TOGGLE_PLAYBACK"
    const val NORMAL_NOTIFICATION_ID = 2002
    const val FOCUS_NOTIFICATION_ID = 2003

    data class UiState(
        val capsuleText: String,
        val islandLeft: String,
        val islandRight: String,
        val cardTitle: String = "",
        val cardContent: String = "",
        val songInfo: String,
        val color: Int,
        val colorEnd: Int,
        val progress: Int,
        val isPlaying: Boolean,
        val targetPackageName: String = "",
        val clickAction: Int = 0,
        val showIslandLeftAlbum: Boolean = false,
        val disableLyricSplit: Boolean = false,
        val notificationAlbumBitmap: Bitmap? = null,
        val notificationAlbumBitmapCircular: Bitmap? = null,
        val islandLeftIconStyle: Int = 0,
        val focusNotificationType: Int = 0,
        val showAlbumArt: Boolean = true,
        val highlightColorEnabled: Boolean = false,
        val songInfoHighlightColorEnabled: Boolean = false,
        val progressColorEnabled: Boolean = true,
        val focusShowNotification: Boolean = true
    )

    fun createNotificationChannel(context: Context, notificationManager: NotificationManager) {
        if (notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.channel_name_live),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    setShowBadge(false)
                    enableVibration(false)
                }
            )
        }

        if (notificationManager.getNotificationChannel(CHANNEL_ID_FOCUS) == null) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_FOCUS,
                    context.getString(R.string.channel_name_focus),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    setShowBadge(false)
                    enableVibration(false)
                }
            )
        }
    }

    fun buildNormalNotification(
        context: Context,
        uiState: UiState,
        duration: Long,
        showProgress: Boolean = true
    ): Notification {
        val appIconBitmap = loadAppIconIfNeeded(context, uiState)
        val selectedBitmap: Bitmap? = when (uiState.islandLeftIconStyle) {
            1 -> uiState.notificationAlbumBitmap?.takeIf { !it.isRecycled }
            2 -> uiState.notificationAlbumBitmapCircular?.takeIf { !it.isRecycled }
            else -> null
        }

        val smallIconCompat = when {
            selectedBitmap != null -> IconCompat.createWithBitmap(selectedBitmap)
            appIconBitmap != null -> IconCompat.createWithBitmap(appIconBitmap)
            else -> IconCompat.createWithResource(context, R.drawable.ic_media_lyric)
        }

        val builder = createBaseBuilder(context, CHANNEL_ID, uiState, smallIconCompat)

        uiState.notificationAlbumBitmap
            ?.takeIf { !it.isRecycled && uiState.showAlbumArt }
            ?.let { builder.setLargeIcon(Icon.createWithBitmap(it)) }

        if (duration > 1000L && showProgress) {
            applyProgressStyle(builder, uiState)
        }

        builder.setRequestPromotedOngoing(true)
        return builder.build()
    }

    fun buildFocusNotification(
        context: Context,
        uiState: UiState,
        showProgress: Boolean = true
    ): Notification {
        val appIconBitmap = loadAppIconIfNeeded(context, uiState)
        val smallIconCompat = appIconBitmap?.let {
            IconCompat.createWithBitmap(it)
        } ?: IconCompat.createWithResource(context, R.drawable.ic_media_lyric)

        val builder = createBaseBuilder(context, CHANNEL_ID_FOCUS, uiState, smallIconCompat)
        val focusExtras = FocusNotificationBuilder(uiState, showProgress).buildExtras(context, appIconBitmap)
        builder.addExtras(focusExtras)
        return builder.build()
    }

    fun cancelFocusNotification(notificationManager: NotificationManager) {
        try {
            notificationManager.cancel(FOCUS_NOTIFICATION_ID)
        } catch (e: Exception) {
            LogManager.e("NotificationBuilder", "取消焦点通知失败", e)
        }
    }

    fun cancelNormalNotification(notificationManager: NotificationManager) {
        try {
            notificationManager.cancel(NORMAL_NOTIFICATION_ID)
        } catch (e: Exception) {
            LogManager.e("NotificationBuilder", "取消普通通知失败", e)
        }
    }

    private fun createBaseBuilder(
        context: Context,
        channelId: String,
        uiState: UiState,
        smallIcon: IconCompat
    ): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCustomContentView(null)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(getClickPendingIntent(context, uiState.clickAction, uiState.targetPackageName))
            .setShortCriticalText(uiState.capsuleText)
            .setContentTitle(uiState.cardTitle)
            .setSubText(uiState.songInfo)
            .setContentText(uiState.cardContent)

    private fun applyProgressStyle(builder: NotificationCompat.Builder, uiState: UiState) {
        try {
            val remaining = 100 - uiState.progress
            val segments = ArrayList<NotificationCompat.ProgressStyle.Segment>(2)
            if (uiState.progress > 0) {
                val segment = NotificationCompat.ProgressStyle.Segment(uiState.progress)
                if (uiState.progressColorEnabled) {
                    segment.setColor(uiState.color)
                }
                segments.add(segment)
            }
            if (remaining > 0) {
                segments.add(NotificationCompat.ProgressStyle.Segment(remaining).setColor(0x40FFFFFF))
            }
            val style = NotificationCompat.ProgressStyle()
                .setProgressSegments(segments)
                .setStyledByProgress(false)
                .setProgress(uiState.progress)
            builder.setStyle(style)
        } catch (_: Exception) {
        }
    }

    private fun loadAppIconIfNeeded(context: Context, uiState: UiState): Bitmap? =
        if (uiState.islandLeftIconStyle == 0) {
            MonochromeAppIconAssets.load(context, uiState.targetPackageName)
        } else {
            null
        }

    private fun getClickPendingIntent(
        context: Context,
        action: Int,
        targetPackageName: String
    ): PendingIntent? {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return when (action) {
            1 -> {
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?: Intent(context, MainActivity::class.java).apply {
                        this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                PendingIntent.getActivity(context, 0, intent, flags)
            }
            2 -> {
                val intent = targetPackageName.takeIf { it.isNotBlank() }
                    ?.let { context.packageManager.getLaunchIntentForPackage(it) }
                if (intent != null) {
                    PendingIntent.getActivity(context, 0, intent, flags)
                } else {
                    togglePlaybackPendingIntent(context, flags)
                }
            }
            else -> togglePlaybackPendingIntent(context, flags)
        }
    }

    private fun togglePlaybackPendingIntent(context: Context, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_TOGGLE_PLAYBACK).setPackage(context.packageName),
            flags
        )
}
