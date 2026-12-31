// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.utils

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.edit
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.FloatPreferencePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.data.history.ListeningHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 应用全量备份与恢复管理器。
 *
 * 新版采用分区 ZIP 压缩包结构（`version = 2`）：
 * - `manifest.json`：备份元数据与分区计数；
 * - `config.json`：所有应用偏好值（剥离自定义素材 payload，保持配置区轻量可读）；
 * - `assets/<assetId>.asset`：媒体卡片自定义素材（位图 / VectorDrawable XML / SVG / Lottie JSON）；
 * - `fonts/<fileName>`：导入的自定义字体文件（媒体卡片 + 歌词显示共用）。
 *
 * 恢复时自动识别 ZIP 压缩包与旧版纯 JSON 备份文件，保持完全向后兼容。
 */
object BackupRestoreManager {
    private const val BACKUP_VERSION = 2

    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_CONFIG = "config.json"
    private const val DIR_ASSETS = "assets/"
    private const val DIR_FONTS = "fonts/"
    private const val ENTRY_LISTENING_HISTORY_DB = "history/listening_history.db"
    private const val ASSET_FILE_SUFFIX = ".asset"
    private const val MAX_CONFIG_BYTES = 4 * 1024 * 1024
    private const val MAX_ASSET_BYTES = 512 * 1024
    private const val MAX_FONT_BYTES = 32L * 1024 * 1024
    private const val MAX_HISTORY_DB_BYTES = 128L * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 256
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    data class RestoreResult(
        val success: Boolean,
        val empty: Boolean = false,
    )

    suspend fun writeBackupZip(context: Context, outputStream: OutputStream) =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

            val configJson = buildHostConfig(prefs)
            val assetEntries = MediaCustomAssetStore.collectAllLocalPayloads(context)
            val fontFiles = collectLocalFontFiles(context)
            val historySnapshot = File(context.cacheDir, "hl_backup_history_${System.nanoTime()}.db")
            val hasListeningHistory = ListeningHistoryStore.getInstance(context)
                .exportSnapshotTo(historySnapshot)

            val manifest = JSONObject().apply {
                put("version", BACKUP_VERSION)
                put("format", "hyperlyric_backup_zip")
                put("timestamp", timestamp)
                put("assetCount", assetEntries.size)
                put("fontCount", fontFiles.size)
                put("hasListeningHistory", hasListeningHistory)
            }
            val configDoc = JSONObject().apply {
                put("version", BACKUP_VERSION)
                put("timestamp", timestamp)
                put("config", configJson)
            }

            try {
                ZipOutputStream(outputStream).use { zos ->
                    writeTextEntry(zos, ENTRY_MANIFEST, manifest.toString(2))
                    writeTextEntry(zos, ENTRY_CONFIG, configDoc.toString(2))

                    assetEntries.forEach { (assetId, payload) ->
                        writeTextEntry(zos, "$DIR_ASSETS$assetId$ASSET_FILE_SUFFIX", payload)
                    }

                    val buffer = ByteArray(16 * 1024)
                    fontFiles.forEach { fontFile ->
                        zos.putNextEntry(ZipEntry("$DIR_FONTS${fontFile.name}"))
                        fontFile.inputStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                    if (hasListeningHistory && historySnapshot.exists()) {
                        zos.putNextEntry(ZipEntry(ENTRY_LISTENING_HISTORY_DB))
                        historySnapshot.inputStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                    zos.finish()
                }
            } finally {
                historySnapshot.delete()
            }
        }

    suspend fun restoreFromUri(context: Context, uri: Uri): RestoreResult =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { raw ->
                    val buffered = BufferedInputStream(raw)
                    buffered.mark(8)
                    val header = ByteArray(4)
                    val readCount = buffered.read(header)
                    if (readCount <= 0) {
                        return@use RestoreResult(success = false, empty = true)
                    }
                    buffered.reset()

                    val isZip = readCount >= 4 &&
                        header[0] == 0x50.toByte() &&
                        header[1] == 0x4B.toByte() &&
                        header[2] == 0x03.toByte() &&
                        header[3] == 0x04.toByte()

                    if (isZip) {
                        restoreFromZipStream(context, buffered)
                    } else {
                        val json = readBoundedText(buffered, MAX_CONFIG_BYTES)
                            ?: return@use RestoreResult(success = false)
                        if (json.isBlank()) {
                            RestoreResult(success = false, empty = true)
                        } else {
                            val ok = restoreJsonDocument(context, JSONObject(json))
                            if (ok) {
                                MediaCustomAssetStore.clearMemoryCache()
                                CustomFontStore.clearLocalCache()
                            }
                            RestoreResult(ok)
                        }
                    }
                } ?: RestoreResult(false)
            }.getOrDefault(RestoreResult(false))
        }

    private fun restoreFromZipStream(context: Context, inputStream: BufferedInputStream): RestoreResult {
        var configJsonText: String? = null
        val restoredAssets = LinkedHashMap<String, String>()
        val stagedFonts = LinkedHashMap<String, File>()
        var stagedHistoryDb: File? = null
        val stageDir = File(context.cacheDir, "hl_restore_fonts_${System.nanoTime()}").apply { mkdirs() }
        val buffer = ByteArray(16 * 1024)

        try {
            var entryCount = 0
            ZipInputStream(inputStream).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) return RestoreResult(false)
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    if (entry.isDirectory || name.contains("..")) {
                        zis.closeEntry()
                        continue
                    }
                    when {
                        name == ENTRY_CONFIG -> {
                            configJsonText = readEntryText(zis, MAX_CONFIG_BYTES)
                                ?: return RestoreResult(false)
                        }
                        name.startsWith(DIR_ASSETS) && name.endsWith(ASSET_FILE_SUFFIX) -> {
                            val assetId = name.removePrefix(DIR_ASSETS)
                                .removeSuffix(ASSET_FILE_SUFFIX)
                                .substringAfterLast('/')
                                .trim()
                            if (assetId.isNotEmpty() && !assetId.contains('/')) {
                                val payload = readEntryText(zis, MAX_ASSET_BYTES)?.trim()
                                if (!payload.isNullOrEmpty() && MediaCustomAssetStore.isValidEncodedPayload(payload)) {
                                    restoredAssets[assetId] = payload
                                }
                            }
                        }
                        name == ENTRY_LISTENING_HISTORY_DB -> {
                            val staged = File(stageDir, "listening_history.db")
                            var written = 0L
                            var exceeded = false
                            val writeOk = runCatching {
                                FileOutputStream(staged).use { fos ->
                                    while (true) {
                                        val n = zis.read(buffer)
                                        if (n <= 0) break
                                        written += n
                                        if (written > MAX_HISTORY_DB_BYTES) {
                                            exceeded = true
                                            break
                                        }
                                        fos.write(buffer, 0, n)
                                    }
                                }
                                true
                            }.getOrDefault(false)
                            if (!writeOk || exceeded || written < SQLITE_HEADER.size) {
                                staged.delete()
                            } else {
                                val header = ByteArray(SQLITE_HEADER.size)
                                val headerOk = runCatching {
                                    staged.inputStream().use { it.read(header) == SQLITE_HEADER.size }
                                }.getOrDefault(false) && header.contentEquals(SQLITE_HEADER)
                                if (headerOk) {
                                    stagedHistoryDb = staged
                                } else {
                                    staged.delete()
                                }
                            }
                        }
                        name.startsWith(DIR_FONTS) -> {
                            val fontName = name.removePrefix(DIR_FONTS).substringAfterLast('/').trim()
                            if (CustomFontStore.isSafeManagedFontFileName(fontName)) {
                                val staged = File(stageDir, fontName)
                                var written = 0L
                                var exceeded = false
                                runCatching {
                                    FileOutputStream(staged).use { fos ->
                                        while (true) {
                                            val n = zis.read(buffer)
                                            if (n <= 0) break
                                            written += n
                                            if (written > MAX_FONT_BYTES) {
                                                exceeded = true
                                                break
                                            }
                                            fos.write(buffer, 0, n)
                                        }
                                    }
                                }.onFailure {
                                    staged.delete()
                                    exceeded = true
                                }
                                if (exceeded || written <= 0L) {
                                    staged.delete()
                                } else if (runCatching { Typeface.createFromFile(staged) }.getOrNull() != null) {
                                    stagedFonts[fontName] = staged
                                } else {
                                    staged.delete()
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }

            val configText = configJsonText?.takeIf { it.isNotBlank() }
                ?: return RestoreResult(success = false, empty = restoredAssets.isEmpty() && stagedFonts.isEmpty())

            val configOk = runCatching {
                restoreJsonDocument(context, JSONObject(configText))
            }.getOrDefault(false)
            if (!configOk) return RestoreResult(false)

            // 仅在 config.json 校验与写入全部成功后才原子提交暂存字体与素材
            MediaCustomAssetStore.replaceAllLocalAssets(context, restoredAssets)

            val fontsDir = CustomFontStore.localFontsDir(context)
            val fontsDirCanonical = fontsDir.canonicalPath
            var committedFonts = 0
            stagedFonts.forEach { (fontName, stagedFile) ->
                val targetFile = File(fontsDir, fontName)
                if (targetFile.canonicalPath.startsWith(fontsDirCanonical + File.separator)) {
                    stagedFile.copyTo(targetFile, overwrite = true)
                    committedFonts++
                }
            }
            CustomFontStore.clearLocalCache()
            if (committedFonts > 0) {
                CustomFontStore.syncAllLocalFontsToRemote(context, overwrite = true)
            }
            stagedHistoryDb?.let { historyFile ->
                ListeningHistoryStore.getInstance(context).importFromBackupFile(historyFile)
            }

            return RestoreResult(success = true)
        } finally {
            stageDir.deleteRecursively()
        }
    }

    private fun buildHostConfig(
        prefs: android.content.SharedPreferences,
    ): JSONObject {
        return JSONObject().apply {
            prefs.all.forEach { (key, value) ->
                if (isExcludedPreferenceKey(key)) return@forEach
                val normalizedFloat = FloatPreferencePolicy.normalizeStoredFloat(key, value)
                if (normalizedFloat != null) {
                    put(key, normalizedFloat.toDouble())
                    return@forEach
                }
                when (value) {
                    is Boolean -> put(key, value)
                    is Int -> put(key, value)
                    is Float -> put(key, value.toDouble())
                    is Long -> put(key, value)
                    is String -> put(key, value)
                    is Set<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        put(key, (value as Set<String>).joinToString(","))
                    }
                }
            }
        }
    }

    private fun collectLocalFontFiles(context: Context): List<File> {
        val dir = CustomFontStore.localFontsDir(context)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && CustomFontStore.isSafeManagedFontFileName(it.name) }
            .orEmpty()
    }

    private fun writeTextEntry(zos: ZipOutputStream, entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun readEntryText(zis: ZipInputStream, maxBytes: Int): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun readBoundedText(input: BufferedInputStream, maxBytes: Int): String? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun restoreJsonDocument(
        context: Context,
        root: JSONObject,
    ): Boolean {
        if (root.optInt("version", -1) < 1) return false
        val config = root.optJSONObject("config") ?: return false
        restoreHostConfig(context, config)
        return true
    }

    private fun restoreHostConfig(
        context: Context,
        config: JSONObject,
    ) {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            // 清除旧的媒体自定义布局 Spec（若备份中未包含，恢复后不应继续残留）
            if (!config.has(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC)) {
                remove(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC)
            }
            if (!config.has(RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC)) {
                remove(RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC)
            }
            if (!config.has(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC)) {
                remove(RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC)
            }

            val keys = config.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = config.get(key)
                if (key == "key_send_normal_notification" ||
                    key == "key_send_focus_notification" ||
                    key == "key_persistent_foreground" ||
                    isExcludedPreferenceKey(key)
                ) continue
                if (key == ServiceConstants.KEY_NOTIFICATION_WHITELIST) {
                    val raw = value.toString()
                    val set = if (raw.isBlank()) {
                        emptySet()
                    } else {
                        raw.split(",").map { it.trim() }.filter(String::isNotEmpty).toSet()
                    }
                    putStringSet(key, set)
                    continue
                }
                if (key == RootConstants.KEY_HOOK_AI_TRANS_SKIP_LANGUAGES) {
                    val raw = value as? String ?: ""
                    val set = if (raw.isBlank()) {
                        emptySet()
                    } else {
                        raw.split(",").map { it.trim() }.filter(String::isNotEmpty).toSet()
                    }
                    putStringSet(key, set)
                    continue
                }
                if (key == RootConstants.KEY_HOOK_AI_TRANS_MAX_TOKENS) {
                    val maxTokens = (value as? Number)?.toLong()
                        ?: value.toString().toLongOrNull()
                    if (maxTokens != null) putLong(key, maxTokens)
                    continue
                }
                val normalizedFloat = FloatPreferencePolicy.normalizeStoredFloat(key, value)
                if (normalizedFloat != null) {
                    putFloat(key, normalizedFloat)
                    continue
                }
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Double, is Float -> putFloat(key, (value as Number).toFloat())
                    is Long -> putLong(key, value)
                    is String -> putString(key, value)
                }
            }
        }
        val syllableSettings = SyllablePreferencePolicy.read(prefs)
        val syllableEditor = prefs.edit()
        SyllablePreferencePolicy.write(syllableEditor, syllableSettings)
        syllableEditor.apply()
    }

    private fun isExcludedPreferenceKey(key: String): Boolean =
        key == UIConstants.KEY_SEARCH_HISTORY || isSensitivePreferenceKey(key)

    private fun isSensitivePreferenceKey(key: String): Boolean =
        key.equals("api_key", ignoreCase = true) ||
            key.endsWith("_api_key", ignoreCase = true)
}
