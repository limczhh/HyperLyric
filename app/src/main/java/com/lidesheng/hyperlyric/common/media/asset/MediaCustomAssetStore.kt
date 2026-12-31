// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.media.asset

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.LruCache
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.common.media.layout.referencedCustomAssetIds
import com.lidesheng.hyperlyric.root.RootApplication
import io.github.libxposed.api.XposedModule
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 媒体卡片外部自定义素材跨进程仓库（基于本地文件 + libxposed `RemoteFile`）。
 *
 * 与 [com.lidesheng.hyperlyric.common.CustomFontStore] 采用同一套跨进程文件通道，彻底规避
 * `RemotePreferences` 的 Binder 1MB 限制：
 * - App 侧将素材保存在 `filesDir/custom_media_assets/<assetId>.asset`，并通过
 *   `XposedService.openRemoteFile("hl_asset_<assetId>.asset")` 同步至模块远程文件；
 * - SystemUI Hook 侧通过 `XposedModule.openRemoteFile` 获取 FD 读取并做内存缓存；
 * - 支持 4 类素材格式：位图（Base64）、Android VectorDrawable XML（`vec:`）、SVG（`svg:`）、Lottie JSON（`lottie:`）。
 */
object MediaCustomAssetStore {
    private const val LOCAL_DIR_NAME = "custom_media_assets"
    private const val REMOTE_FILE_PREFIX = "hl_asset_"
    private const val ASSET_FILE_SUFFIX = ".asset"

    private const val PREFIX_VECTOR = "vec:"
    private const val PREFIX_SVG = "svg:"
    private const val PREFIX_LOTTIE = "lottie:"

    private const val MAX_ICON_EDGE_PX = 256
    private const val MAX_COVER_EDGE_PX = 512
    private const val MAX_RAW_IMPORT_BYTES = 8 * 1024 * 1024
    private const val MAX_ENCODED_BYTES = 256 * 1024
    private const val MAX_TEXT_ASSET_BYTES = 512 * 1024

    private val SAFE_ASSET_ID_REGEX = Regex("^ma_[a-zA-Z0-9]+$")

    private val bitmapCache = object : LruCache<String, Bitmap>(32) {}
    private val lottieCache = ConcurrentHashMap<String, String>()

    fun isSafeAssetId(assetId: String?): Boolean =
        !assetId.isNullOrBlank() && SAFE_ASSET_ID_REGEX.matches(assetId)

    private fun remoteFileNameOf(assetId: String): String = "$REMOTE_FILE_PREFIX$assetId$ASSET_FILE_SUFFIX"

    private fun localAssetsDir(context: Context): File =
        File(context.filesDir, LOCAL_DIR_NAME).apply { mkdirs() }

    private fun localAssetFile(context: Context, assetId: String): File? {
        if (!isSafeAssetId(assetId)) return null
        val dir = localAssetsDir(context)
        val file = File(dir, "$assetId$ASSET_FILE_SUFFIX")
        val dirPath = runCatching { dir.canonicalPath }.getOrNull() ?: return null
        val filePath = runCatching { file.canonicalPath }.getOrNull() ?: return null
        return if (filePath.startsWith(dirPath + File.separator)) file else null
    }

    fun clearMemoryCache() {
        bitmapCache.evictAll()
        lottieCache.clear()
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        isLargeSurface: Boolean = false,
        allowLottie: Boolean = false,
    ): String? {
        val rawBytes = readBoundedBytes(context, uri, MAX_RAW_IMPORT_BYTES) ?: return null
        return importFromBytes(
            context = context,
            rawBytes = rawBytes,
            isLargeSurface = isLargeSurface,
            allowLottie = allowLottie,
        )
    }

    private fun readBoundedBytes(context: Context, uri: Uri, maxBytes: Int): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return@use null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }.getOrNull()

    private fun importFromBytes(
        context: Context,
        rawBytes: ByteArray,
        isLargeSurface: Boolean = false,
        allowLottie: Boolean = false,
    ): String? {
        if (rawBytes.isEmpty()) return null

        if (rawBytes.size <= MAX_TEXT_ASSET_BYTES) {
            val text = runCatching { rawBytes.toString(Charsets.UTF_8).trimStart('\uFEFF').trim() }.getOrNull()
            if (!text.isNullOrEmpty()) {
                if (MediaVectorAssetRenderer.looksLikeVectorXml(text)) {
                    val preview = MediaVectorAssetRenderer.renderVectorXml(text, 192) ?: return null
                    return saveEncodedAsset(context, "$PREFIX_VECTOR$text", preview, cacheTargetPx = 192)
                }
                if (MediaVectorAssetRenderer.looksLikeSvg(text)) {
                    val preview = MediaVectorAssetRenderer.renderSvg(text, 192) ?: return null
                    return saveEncodedAsset(context, "$PREFIX_SVG$text", preview, cacheTargetPx = 192)
                }
                if (allowLottie && isValidLottieJson(text)) {
                    return saveEncodedAsset(context, "$PREFIX_LOTTIE$text", null, cacheTargetPx = 0)
                }
            }
        }

        val maxEdge = if (isLargeSurface) MAX_COVER_EDGE_PX else MAX_ICON_EDGE_PX
        val decoded = decodeScaledBitmap(rawBytes, maxEdge) ?: return null
        return importFromBitmap(context, decoded)
    }

    private fun importFromBitmap(context: Context, bitmap: Bitmap): String? {
        val encodedBytes = compressForTransport(bitmap) ?: return null
        val base64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
        return saveEncodedAsset(context, base64, bitmap, cacheTargetPx = 0)
    }

    /**
     * 导出指定 assetId 集合对应的原始持久化 payload（Base64 位图 / `vec:` / `svg:` / `lottie:`），
     * 用于随预设 JSON 一并导出。
     */
    fun exportPayloads(context: Context, assetIds: Set<String>): Map<String, String> {
        if (assetIds.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        assetIds.forEach { id ->
            val payload = readLocalPayload(context, id)
            if (!payload.isNullOrBlank()) {
                out[id] = payload
            }
        }
        return out
    }

    /**
     * 收集本地目录中所有有效素材 payload，供全量备份 ZIP 使用。
     */
    fun collectAllLocalPayloads(context: Context): Map<String, String> {
        val dir = File(context.filesDir, LOCAL_DIR_NAME)
        if (!dir.isDirectory) return emptyMap()
        val out = LinkedHashMap<String, String>()
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(ASSET_FILE_SUFFIX)) {
                val assetId = file.name.removeSuffix(ASSET_FILE_SUFFIX)
                if (isSafeAssetId(assetId)) {
                    val payload = runCatching { file.readText(Charsets.UTF_8).trim() }.getOrNull()
                    if (!payload.isNullOrEmpty()) {
                        out[assetId] = payload
                    }
                }
            }
        }
        return out
    }

    /**
     * 用备份恢复的素材集合替换本地素材目录并同步至远程文件。
     */
    fun replaceAllLocalAssets(context: Context, assets: Map<String, String>) {
        val dir = localAssetsDir(context)
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(ASSET_FILE_SUFFIX)) {
                file.delete()
            }
        }
        assets.forEach { (assetId, payload) ->
            val target = localAssetFile(context, assetId) ?: return@forEach
            try { target.writeText(payload, Charsets.UTF_8) } catch (_: Throwable) {}
        }
        clearMemoryCache()
        syncAllLocalAssetsToRemote(context, overwrite = true)
    }

    /**
     * 校验编码后的素材 payload 是否合法（含大小上限与格式校验），供预设导入与备份恢复共用。
     */
    fun isValidEncodedPayload(payload: String?): Boolean {
        val clean = payload?.trim().orEmpty()
        if (clean.isEmpty() || clean.length > MAX_TEXT_ASSET_BYTES + 16) return false
        return when {
            clean.startsWith(PREFIX_VECTOR) ->
                MediaVectorAssetRenderer.looksLikeVectorXml(clean.removePrefix(PREFIX_VECTOR))
            clean.startsWith(PREFIX_SVG) ->
                MediaVectorAssetRenderer.looksLikeSvg(clean.removePrefix(PREFIX_SVG))
            clean.startsWith(PREFIX_LOTTIE) ->
                isValidLottieJson(clean.removePrefix(PREFIX_LOTTIE))
            else -> runCatching {
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                if (bytes.isEmpty() || bytes.size > MAX_ENCODED_BYTES * 2) return@runCatching false
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                opts.outWidth > 0 && opts.outHeight > 0
            }.getOrDefault(false)
        }
    }

    /**
     * 从导出的预设 JSON 中恢复单个自定义素材 payload，并持久化到本地与 Xposed RemoteFile。
     * 返回新分配的 `assetId`。
     */
    fun importEncodedPayload(context: Context, payload: String?): String? {
        val clean = payload?.trim().orEmpty()
        if (!isValidEncodedPayload(clean)) return null
        return saveEncodedAsset(context, clean, null, cacheTargetPx = 0)
    }

    private fun saveEncodedAsset(
        context: Context,
        encodedPayload: String,
        preRenderedBitmap: Bitmap?,
        cacheTargetPx: Int,
    ): String? {
        val assetId = "ma_" + UUID.randomUUID().toString().replace("-", "").take(12)
        val localFile = localAssetFile(context, assetId) ?: return null
        val written = runCatching {
            localFile.writeText(encodedPayload, Charsets.UTF_8)
            true
        }.getOrDefault(false)
        if (!written) {
            localFile.delete()
            return null
        }

        syncSingleFileToRemote(localFile, remoteFileNameOf(assetId))

        if (preRenderedBitmap != null) {
            bitmapCache.put(cacheKeyOf(assetId, encodedPayload, cacheTargetPx), preRenderedBitmap)
        }
        return assetId
    }

    /**
     * 将本地已导入的全部自定义素材补同步至 Xposed RemoteFile（XposedService 绑定或恢复备份时调用）。
     */
    fun syncAllLocalAssetsToRemote(context: Context, overwrite: Boolean = false) {
        val service = RootApplication.xposedService ?: return
        val dir = File(context.filesDir, LOCAL_DIR_NAME)
        val localFiles = if (dir.isDirectory) {
            dir.listFiles()?.filter { it.isFile && it.name.endsWith(ASSET_FILE_SUFFIX) }.orEmpty()
        } else {
            emptyList()
        }
        val keepRemoteNames = HashSet<String>()
        val existingRemote = if (overwrite) {
            emptySet()
        } else {
            runCatching { service.listRemoteFiles().toSet() }.getOrDefault(emptySet())
        }
        localFiles.forEach { file ->
            val assetId = file.name.removeSuffix(ASSET_FILE_SUFFIX)
            if (isSafeAssetId(assetId)) {
                val remoteName = remoteFileNameOf(assetId)
                keepRemoteNames.add(remoteName)
                if (overwrite || remoteName !in existingRemote) {
                    syncSingleFileToRemote(file, remoteName)
                }
            }
        }
        if (overwrite) {
            try {
                service.listRemoteFiles().forEach { name ->
                    if (name.startsWith(REMOTE_FILE_PREFIX) && name !in keepRemoteNames) {
                        service.deleteRemoteFile(name)
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun syncSingleFileToRemote(localFile: File, remoteName: String): Boolean {
        val service = RootApplication.xposedService ?: return false
        val ok = runCatching {
            service.openRemoteFile(remoteName).use { pfd ->
                ParcelFileDescriptor.AutoCloseOutputStream(pfd).use { out ->
                    FileInputStream(localFile).use { input ->
                        input.copyTo(out)
                    }
                }
            }
            true
        }.getOrDefault(false)
        if (!ok) {
            try { service.deleteRemoteFile(remoteName) } catch (_: Throwable) {}
        }
        return ok
    }

    /**
     * SystemUI Hook 侧加载 Lottie 动效 JSON（带内存缓存）。
     */
    fun loadLottieJsonRemote(module: XposedModule?, assetId: String?): String? {
        val id = assetId?.takeIf(::isSafeAssetId) ?: return null
        lottieCache[id]?.let { return it }
        val raw = readRemotePayload(module, id) ?: return null
        if (!raw.startsWith(PREFIX_LOTTIE)) return null
        val json = raw.removePrefix(PREFIX_LOTTIE)
        lottieCache[id] = json
        return json
    }

    /**
     * SystemUI Hook 侧加载自定义素材 [Bitmap]（通过 `XposedModule.openRemoteFile` 跨进程读取）。
     */
    fun loadBitmapRemote(module: XposedModule?, assetId: String?, targetSizePx: Int = 192): Bitmap? {
        val id = assetId?.takeIf(::isSafeAssetId) ?: return null
        val encoded = readRemotePayload(module, id) ?: return null
        return decodeAndCacheBitmap(id, encoded, targetSizePx)
    }

    /**
     * App 侧加载自定义素材 [Bitmap]（直接读取 App 私有目录文件）。
     */
    fun loadBitmapFromContext(context: Context, assetId: String?, targetSizePx: Int = 192): Bitmap? {
        val id = assetId?.takeIf(::isSafeAssetId) ?: return null
        val encoded = readLocalPayload(context, id) ?: return null
        return decodeAndCacheBitmap(id, encoded, targetSizePx)
    }

    private fun decodeAndCacheBitmap(id: String, encoded: String, targetSizePx: Int): Bitmap? {
        if (encoded.startsWith(PREFIX_LOTTIE)) return null

        val quantizedSize = if (encoded.startsWith(PREFIX_VECTOR) || encoded.startsWith(PREFIX_SVG)) {
            targetSizePx.coerceIn(64, 384)
        } else {
            0
        }
        val cacheKey = cacheKeyOf(id, encoded, quantizedSize)
        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return it }

        val decoded = when {
            encoded.startsWith(PREFIX_VECTOR) ->
                MediaVectorAssetRenderer.renderVectorXml(encoded.removePrefix(PREFIX_VECTOR), quantizedSize)
            encoded.startsWith(PREFIX_SVG) ->
                MediaVectorAssetRenderer.renderSvg(encoded.removePrefix(PREFIX_SVG), quantizedSize)
            else -> runCatching {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } ?: return null

        bitmapCache.put(cacheKey, decoded)
        return decoded
    }

    fun cleanupUnreferencedAssets(
        context: Context,
        extraReferencedIds: Set<String> = emptySet(),
    ): Int {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val referenced = HashSet<String>(extraReferencedIds)
        val presetKeys = listOf(
            UIConstants.KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_PRESETS,
            UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_PRESETS,
            UIConstants.KEY_AOD_MEDIA_LAYOUT_PRESETS,
        )
        presetKeys.forEach { key ->
            MediaCardLayoutSpecCodec.decodeList(prefs.getString(key, null)).forEach { preset ->
                referenced.addAll(preset.referencedCustomAssetIds())
            }
        }
        val activeSpecKeys = listOf(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC,
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC,
            RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC,
        )
        activeSpecKeys.forEach { key ->
            MediaCardLayoutSpecCodec.decode(prefs.getString(key, null))?.let { active ->
                referenced.addAll(active.referencedCustomAssetIds())
            }
        }

        val keepRemoteNames = referenced.filter(::isSafeAssetId).map(::remoteFileNameOf).toSet()
        var deletedCount = 0
        val dir = File(context.filesDir, LOCAL_DIR_NAME)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(ASSET_FILE_SUFFIX)) {
                    val assetId = file.name.removeSuffix(ASSET_FILE_SUFFIX)
                    if (assetId !in referenced && file.delete()) {
                        deletedCount++
                    }
                }
            }
        }

        val service = RootApplication.xposedService
        if (service != null) {
            try {
                service.listRemoteFiles().forEach { name ->
                    if (name.startsWith(REMOTE_FILE_PREFIX) && name !in keepRemoteNames) {
                        service.deleteRemoteFile(name)
                    }
                }
            } catch (_: Throwable) {}
        }

        if (deletedCount > 0) {
            clearMemoryCache()
        }
        return deletedCount
    }

    private fun readLocalPayload(context: Context, assetId: String): String? {
        val file = localAssetFile(context, assetId) ?: return null
        if (!file.isFile || !file.canRead()) return null
        return runCatching { file.readText(Charsets.UTF_8).trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun readRemotePayload(module: XposedModule?, assetId: String): String? {
        val m = module ?: return null
        if (!isSafeAssetId(assetId)) return null
        return runCatching {
            m.openRemoteFile(remoteFileNameOf(assetId)).use { pfd ->
                ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader(Charsets.UTF_8).use {
                    it.readText().trim()
                }
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun isValidLottieJson(text: String): Boolean {
        if (!text.startsWith("{")) return false
        return runCatching {
            val obj = JSONObject(text)
            obj.has("layers") && (obj.has("fr") || obj.has("v") || obj.has("w"))
        }.getOrDefault(false)
    }

    private fun cacheKeyOf(assetId: String, encoded: String, targetPx: Int): String =
        "$assetId#$targetPx#${encoded.length}#${encoded.hashCode()}"

    private fun decodeScaledBitmap(rawBytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sample = 1
        while (max(srcW / sample, srcH / sample) > maxEdge * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
        val edge = max(raw.width, raw.height)
        if (edge <= maxEdge) return raw

        val scale = maxEdge.toFloat() / edge.toFloat()
        val dstW = (raw.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (raw.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    private fun compressForTransport(bitmap: Bitmap): ByteArray? {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        if (out.size() <= MAX_ENCODED_BYTES) {
            return out.toByteArray()
        }
        var current = bitmap
        var ownedCurrent = false
        try {
            repeat(3) {
                for (quality in intArrayOf(88, 76, 62, 48)) {
                    out.reset()
                    current.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, out)
                    if (out.size() <= MAX_ENCODED_BYTES) {
                        return out.toByteArray()
                    }
                }
                val nextW = (current.width * 0.7f).roundToInt().coerceAtLeast(32)
                val nextH = (current.height * 0.7f).roundToInt().coerceAtLeast(32)
                if (nextW == current.width && nextH == current.height) return null
                val shrunk = Bitmap.createScaledBitmap(current, nextW, nextH, true)
                if (ownedCurrent && shrunk !== current) current.recycle()
                current = shrunk
                ownedCurrent = true
            }
            return out.toByteArray().takeIf { it.isNotEmpty() && it.size <= MAX_ENCODED_BYTES }
        } finally {
            if (ownedCurrent && current !== bitmap) current.recycle()
        }
    }
}
