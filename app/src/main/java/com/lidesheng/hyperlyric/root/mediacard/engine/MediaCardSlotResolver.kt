// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.mediacard.engine

import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPlan
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutRequest
import com.lidesheng.hyperlyric.common.media.progress.SquigglySeekBar
import java.lang.reflect.Field
import java.util.concurrent.ConcurrentHashMap

internal class HostBinding(val host: MediaCardHost) {
    var slots: ViewSlots? = null
    var lastChildCount: Int = -1
    var lastPlan: MediaCardLayoutPlan? = null
    var lastRequest: MediaCardLayoutRequest? = null
    var lastWidth: Int = -1
    var lastHeight: Int = -1

    fun resolveSlots(container: ViewGroup): ViewSlots? {
        val existing = slots
        if (existing != null && lastChildCount == container.childCount && existing.stillValid(container)) {
            return existing
        }
        val resolved = ViewSlots.resolve(container) ?: return null
        slots = resolved
        lastChildCount = container.childCount
        return resolved
    }
}

internal data class ViewSlots(
    val albumArt: View?,
    val albumArtImage: ImageView?,
    val coverSource: View?,
    val title: TextView?,
    val artist: TextView?,
    val seamless: View?,
    val progressBar: View?,
    val hiddenNativeProgressBar: View?,
    val elapsedTime: TextView?,
    val totalTime: TextView?,
    val actionsAnchor: View?,
    val actions: List<View?>,
    val musicWave: View?,
    val miuiAppName: TextView?,
    val pixelAppIcon: View?,
) {
    private val managedSet: Set<View> = buildSet {
        albumArt?.let(::add)
        title?.let(::add)
        artist?.let(::add)
        seamless?.let(::add)
        progressBar?.let(::add)
        hiddenNativeProgressBar?.let(::add)
        elapsedTime?.let(::add)
        totalTime?.let(::add)
        actionsAnchor?.let(::add)
        actions.filterNotNull().forEach(::add)
        musicWave?.let(::add)
        miuiAppName?.let(::add)
        pixelAppIcon?.let(::add)
    }

    fun isManagedChild(child: View): Boolean = child in managedSet

    fun stillValid(container: ViewGroup): Boolean {
        if (title != null && title.parent !== container) return false
        if (progressBar != null && progressBar.parent !== container) return false
        if (albumArt != null && albumArt.parent !== container) return false
        if (musicWave != null && musicWave.parent !== container) return false
        if (miuiAppName != null && miuiAppName.parent !== container) return false
        if (pixelAppIcon != null && pixelAppIcon.parent !== container) return false
        return true
    }

    companion object {
        private val idCache = ConcurrentHashMap<String, Int>()
        private val fieldCache = ConcurrentHashMap<String, Field>()
        private val missingFields = ConcurrentHashMap.newKeySet<String>()

        internal fun clearCaches() {
            idCache.clear()
            fieldCache.clear()
            missingFields.clear()
        }

        internal fun findFieldCached(clazz: Class<*>, name: String): Field? {
            val key = "${clazz.name}#$name"
            fieldCache[key]?.let { return it }
            if (key in missingFields) return null
            var cur: Class<*>? = clazz
            while (cur != null && cur != Any::class.java) {
                val found = runCatching {
                    cur.getDeclaredField(name).apply { isAccessible = true }
                }.getOrNull()
                if (found != null) {
                    fieldCache[key] = found
                    return found
                }
                cur = cur.superclass
            }
            missingFields.add(key)
            return null
        }

        @Suppress("DiscouragedApi")
        internal fun cachedResourceId(container: View, type: String, name: String): Int {
            val pkg = container.context.packageName
            val key = "$pkg:$type/$name"
            return idCache.getOrPut(key) {
                container.resources.getIdentifier(name, type, pkg)
            }
        }

        fun resolve(container: ViewGroup): ViewSlots? {
            fun idOf(name: String): Int = cachedResourceId(container, "id", name)

            val albumArtId = idOf("album_art")
            val albumArtImageId = idOf("album_art_image")
            val coverSourceId = idOf("icon")
            val titleId = idOf("header_title")
            val artistId = idOf("header_artist")
            val seamlessId = idOf("media_seamless")
            val progressId = idOf("media_progress_bar")
            val elapsedId = idOf("media_elapsed_time")
            val totalId = idOf("media_total_time")
            val actionsId = idOf("actions")
            val actionIds = IntArray(5) { idOf("action$it") }

            var albumArt: View? = null
            var title: TextView? = null
            var artist: TextView? = null
            var seamless: View? = null
            var squigglyProgress: View? = null
            var nativeProgress: View? = null
            var elapsedTime: TextView? = null
            var totalTime: TextView? = null
            var actionsAnchor: View? = null
            val actions = arrayOfNulls<View>(5)
            var musicWave: View? = null
            var miuiAppName: TextView? = null
            var pixelAppIcon: View? = null

            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                when {
                    child.getTag(MediaCardLayoutTags.MUSIC_WAVE) == true -> musicWave = child
                    child.getTag(MediaCardLayoutTags.MIUI_APP_NAME) == true -> miuiAppName = child as? TextView
                    child.getTag(MediaCardLayoutTags.PIXEL_APP_ICON) == true -> pixelAppIcon = child
                    child is SquigglySeekBar -> squigglyProgress = child
                    albumArtId != 0 && child.id == albumArtId -> albumArt = child
                    titleId != 0 && child.id == titleId -> title = child as? TextView
                    artistId != 0 && child.id == artistId -> artist = child as? TextView
                    seamlessId != 0 && child.id == seamlessId -> seamless = child
                    progressId != 0 && child.id == progressId -> nativeProgress = child
                    elapsedId != 0 && child.id == elapsedId -> elapsedTime = child as? TextView
                    totalId != 0 && child.id == totalId -> totalTime = child as? TextView
                    actionsId != 0 && child.id == actionsId -> actionsAnchor = child
                    else -> {
                        val cid = child.id
                        if (cid != View.NO_ID) {
                            for (idx in 0..4) {
                                if (actionIds[idx] != 0 && cid == actionIds[idx]) {
                                    actions[idx] = child
                                    break
                                }
                            }
                        }
                    }
                }
            }

            // 至少要存在标题与进度条，确认是有效媒体卡片容器
            if (title == null || (squigglyProgress == null && nativeProgress == null)) {
                return null
            }

            val activeProgress = squigglyProgress ?: nativeProgress
            val hiddenNative = if (squigglyProgress != null) nativeProgress else null
            val albumArtImage = if (albumArtImageId != 0) {
                albumArt?.findViewById<ImageView>(albumArtImageId)
            } else {
                null
            }
            val coverSource = if (coverSourceId != 0) {
                albumArt?.findViewById<View>(coverSourceId)
            } else {
                null
            }

            return ViewSlots(
                albumArt = albumArt,
                albumArtImage = albumArtImage,
                coverSource = coverSource,
                title = title,
                artist = artist,
                seamless = seamless,
                progressBar = activeProgress,
                hiddenNativeProgressBar = hiddenNative,
                elapsedTime = elapsedTime,
                totalTime = totalTime,
                actionsAnchor = actionsAnchor,
                actions = actions.toList(),
                musicWave = musicWave,
                miuiAppName = miuiAppName,
                pixelAppIcon = pixelAppIcon,
            )
        }
    }
}
