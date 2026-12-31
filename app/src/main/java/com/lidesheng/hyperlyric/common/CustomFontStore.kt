// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.common.media.layout.referencedCustomFontTokens
import com.lidesheng.hyperlyric.root.RootApplication
import io.github.libxposed.api.XposedModule
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 跨进程自定义字体仓库（同时服务于媒体卡片自定义文字字体与状态栏/超级岛歌词自定义字体）。
 *
 * - App 侧通过系统文件选择器导入 `.ttf` / `.otf` / `.ttc` 后，保存在 App 私有目录 `filesDir/custom_fonts/`
 *   并通过 libxposed API `XposedService.openRemoteFile` 同步至模块远程文件，绕过 Binder 1MB 限制与 SELinux 隔离；
 * - SystemUI Hook 侧通过 `XposedModule.openRemoteFile` 获取 `ParcelFileDescriptor`，
 *   直接使用 `Typeface.Builder(fd)` / `Font.Builder(pfd)` 构造字体并做内存缓存；
 * - Token 格式：`remote:<fileName>|<displayName>`，同时完全兼容旧版绝对路径 `/sdcard/...`。
 */
object CustomFontStore {
    const val TOKEN_PREFIX = "remote:"
    const val REMOTE_FILE_PREFIX = "hl_font_"
    private const val LOCAL_DIR_NAME = "custom_fonts"
    private const val MAX_FONT_BYTES = 32L * 1024 * 1024
    private val ALLOWED_EXTENSIONS = setOf("ttf", "otf", "ttc")
    private val SAFE_FILE_NAME_REGEX = Regex("^hl_font_[a-zA-Z0-9_.-]+\\.(ttf|otf|ttc)$")

    private val localTypefaceCache = ConcurrentHashMap<String, Typeface>()
    private val remoteTypefaceCache = ConcurrentHashMap<String, Typeface>()

    fun clearLocalCache() {
        localTypefaceCache.clear()
    }

    fun isRemoteToken(raw: String?): Boolean =
        !raw.isNullOrBlank() && raw.startsWith(TOKEN_PREFIX)

    fun isSafeManagedFontFileName(name: String?): Boolean =
        !name.isNullOrBlank() &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains("..") &&
            SAFE_FILE_NAME_REGEX.matches(name)

    fun extractRemoteFileName(raw: String?): String? {
        if (!isRemoteToken(raw)) return null
        val body = raw!!.removePrefix(TOKEN_PREFIX)
        val sep = body.indexOf('|')
        val name = (if (sep >= 0) body.substring(0, sep) else body).trim()
        return name.takeIf(::isSafeManagedFontFileName)
    }

    fun displayNameOf(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return ""
        if (value.startsWith(TOKEN_PREFIX)) {
            val body = value.removePrefix(TOKEN_PREFIX)
            val sep = body.indexOf('|')
            if (sep >= 0 && sep + 1 < body.length) {
                return body.substring(sep + 1).trim()
            }
            return body
        }
        return File(value).name.ifBlank { value }
    }

    fun localFontsDir(context: Context): File =
        File(context.filesDir, LOCAL_DIR_NAME).apply { mkdirs() }

    /**
     * 从系统文件选择器返回的 [Uri] 导入字体，校验有效后持久化到本地并同步至 Xposed RemoteFile。
     * 返回 token（`remote:<fileName>|<displayName>`），失败返回 `null`。
     */
    fun importFontFromUri(context: Context, uri: Uri): String? {
        val displayName = resolveDisplayName(context, uri)
        val ext = displayName.substringAfterLast('.', "ttf")
            .lowercase()
            .takeIf { it in ALLOWED_EXTENSIONS }
            ?: "ttf"
        val fileName = "$REMOTE_FILE_PREFIX${UUID.randomUUID().toString().replace("-", "").take(10)}.$ext"
        val localFile = File(localFontsDir(context), fileName)

        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(localFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_FONT_BYTES) return@runCatching false
                        output.write(buf, 0, n)
                    }
                    total > 0L
                }
            } ?: false
        }.getOrDefault(false)

        if (!copied) {
            localFile.delete()
            return null
        }

        // 校验是否为可解析的有效字体文件
        val verifiedTf = runCatching { Typeface.createFromFile(localFile) }.getOrNull()
        if (verifiedTf == null) {
            localFile.delete()
            return null
        }

        val token = "$TOKEN_PREFIX$fileName|$displayName"
        localTypefaceCache[token] = verifiedTf
        syncSingleFileToRemote(localFile, fileName)
        return token
    }

    /**
     * 将本地已导入的全部字体文件补同步至 Xposed RemoteFile（例如 XposedService 刚绑定或恢复备份时调用）。
     */
    fun syncAllLocalFontsToRemote(context: Context, overwrite: Boolean = false) {
        val service = RootApplication.xposedService ?: return
        val dir = File(context.filesDir, LOCAL_DIR_NAME)
        if (!dir.isDirectory) return
        val existingRemote = if (overwrite) {
            emptySet()
        } else {
            runCatching { service.listRemoteFiles().toSet() }.getOrDefault(emptySet())
        }
        dir.listFiles()?.forEach { file ->
            if (file.isFile && isSafeManagedFontFileName(file.name) && (overwrite || file.name !in existingRemote)) {
                syncSingleFileToRemote(file, file.name)
            }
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
     * App 侧加载自定义字体（用于预览卡片），带内存缓存。
     */
    fun loadTypefaceLocal(context: Context, tokenOrPath: String?): Typeface? {
        val raw = tokenOrPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        localTypefaceCache[raw]?.let { return it }

        val file = if (isRemoteToken(raw)) {
            val fileName = extractRemoteFileName(raw) ?: return null
            val dir = localFontsDir(context)
            val candidate = File(dir, fileName)
            val dirPath = runCatching { dir.canonicalPath }.getOrNull() ?: return null
            val filePath = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
            if (!filePath.startsWith(dirPath + File.separator)) return null
            candidate
        } else {
            File(raw)
        }
        if (!file.exists() || !file.canRead()) return null
        return runCatching { Typeface.createFromFile(file) }
            .getOrNull()
            ?.also { localTypefaceCache[raw] = it }
    }

    /**
     * SystemUI Hook 侧加载自定义字体：
     * - 导入的 `remote:` 字体通过 `XposedModule.openRemoteFile` 获取 FD 直接构建 `Typeface`；
     * - 兼容旧版直接填写的全局可读绝对文件路径。
     */
    fun loadTypefaceRemote(module: XposedModule?, tokenOrPath: String?): Typeface? {
        val raw = tokenOrPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        remoteTypefaceCache[raw]?.let { return it }

        val tf = if (isRemoteToken(raw)) {
            val fileName = extractRemoteFileName(raw) ?: return null
            val m = module ?: return null
            runCatching {
                m.openRemoteFile(fileName).use { pfd ->
                    Typeface.Builder(pfd.fileDescriptor).build()
                }
            }.getOrNull()
        } else {
            val file = File(raw)
            if (file.exists() && file.canRead()) {
                runCatching { Typeface.createFromFile(file) }.getOrNull()
            } else {
                null
            }
        }

        if (tf != null) {
            remoteTypefaceCache[raw] = tf
        }
        return tf
    }

    /**
     * SystemUI Hook 侧加载为 [FontFamily]（供 `FontHelper` 的小米窄字体 `CustomFallbackBuilder` 使用）。
     */
    fun loadFontFamilyRemote(module: XposedModule?, tokenOrPath: String?): FontFamily? {
        val raw = tokenOrPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (isRemoteToken(raw)) {
            val fileName = extractRemoteFileName(raw) ?: return null
            val m = module ?: return null
            runCatching {
                m.openRemoteFile(fileName).use { pfd ->
                    FontFamily.Builder(Font.Builder(pfd).build()).build()
                }
            }.getOrNull()
        } else {
            val file = File(raw)
            if (file.exists() && file.canRead()) {
                runCatching {
                    FontFamily.Builder(Font.Builder(file).build()).build()
                }.getOrNull()
            } else {
                null
            }
        }
    }

    /**
     * 收集当前全应用正在引用的所有自定义字体 token：
     * - 超级岛歌词自定义字体；
     * - 状态栏歌词独立自定义字体（scoped key）；
     * - 通知中心 / 超级岛 / 息屏显示全部已保存布局预设与当前生效布局 Spec。
     */
    fun collectAllReferencedTokens(
        context: Context,
        extraTokens: Set<String> = emptySet(),
    ): Set<String> {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        val referenced = HashSet<String>(extraTokens)
        listOf(
            UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_PRESETS,
            UIConstants.KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_PRESETS,
            UIConstants.KEY_AOD_MEDIA_LAYOUT_PRESETS,
        ).forEach { key ->
            MediaCardLayoutSpecCodec.decodeList(prefs.getString(key, null)).forEach { preset ->
                referenced.addAll(preset.referencedCustomFontTokens())
            }
        }
        listOf(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC,
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC,
            RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC,
        ).forEach { key ->
            MediaCardLayoutSpecCodec.decode(prefs.getString(key, null))?.let { active ->
                referenced.addAll(active.referencedCustomFontTokens())
            }
        }
        listOf(
            RootConstants.KEY_HOOK_CUSTOM_FONT_PATH,
            StatusBarLyricPreferences.scopedKey(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH),
        ).forEach { key ->
            prefs.getString(key, null)?.takeIf { isRemoteToken(it) }?.let(referenced::add)
        }
        return referenced
    }

    /**
     * 清理不再被任何媒体卡片预设、当前生效 Spec 或歌词设置（含状态栏歌词）引用的孤儿字体文件。
     */
    fun cleanupUnreferencedFonts(
        context: Context,
        extraReferencedTokens: Set<String> = emptySet(),
    ) {
        val referencedTokens = collectAllReferencedTokens(context, extraReferencedTokens)
        val keepNames = referencedTokens.mapNotNull(::extractRemoteFileName).toSet()
        val dir = File(context.filesDir, LOCAL_DIR_NAME)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith(REMOTE_FILE_PREFIX) && file.name !in keepNames) {
                    file.delete()
                }
            }
        }
        localTypefaceCache.keys.removeIf { token ->
            val fileName = extractRemoteFileName(token)
            fileName != null && fileName !in keepNames
        }
        val service = RootApplication.xposedService ?: return
        try {
            service.listRemoteFiles().forEach { name ->
                if (name.startsWith(REMOTE_FILE_PREFIX) && name !in keepNames) {
                    service.deleteRemoteFile(name)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
        return queried?.trim()?.takeIf { it.isNotEmpty() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "custom_font.ttf"
    }
}
