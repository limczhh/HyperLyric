// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.state

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.hchen.superlyricapi.SuperLyric
import com.lidesheng.hyperlyric.common.source.ConfigRepository
import com.lidesheng.hyperlyric.common.source.SuperLyricSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import java.util.zip.ZipFile

@Immutable
data class SuperLyricApp(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: String,
    val lastUpdateTime: Long,
    val apiVersionName: String? = null,
    val apiVersionCode: String? = null
)

@Immutable
data class SuperLyricAppUiState(
    val apiApps: List<SuperLyricApp> = emptyList(),
    val detectedApps: List<SuperLyricApp> = emptyList(),
    val hasLoaded: Boolean = false,
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val serviceStatus: SuperLyric.ServiceStatus = SuperLyric.ServiceStatus.UNAVAILABLE,
    val serverApiVersion: Int = 0
) {
    val isEnvironmentReady: Boolean
        get() = SuperLyricSource.isServiceStatusReady(serviceStatus)
}

object SuperLyricAppManager {

    private data class ApiVersion(
        val name: String,
        val code: String
    )

    private data class ScanResult(
        val apiApps: List<SuperLyricApp>,
        val detectedApps: List<SuperLyricApp>,
        val serviceStatus: SuperLyric.ServiceStatus,
        val serverApiVersion: Int
    )

    private const val ICON_CACHE_SIZE_KB = 8 * 1024
    private val scanMutex = Mutex()
    private val mutableUiState = MutableStateFlow(SuperLyricAppUiState())
    val uiState: StateFlow<SuperLyricAppUiState> = mutableUiState.asStateFlow()
    private val collator = Collator.getInstance(Locale.getDefault())
    private val iconCache = object : LruCache<String, ImageBitmap>(ICON_CACHE_SIZE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 4 / 1024).coerceAtLeast(1)
        }
    }

    fun getCachedIcon(app: SuperLyricApp, targetSizePx: Int): ImageBitmap? {
        return iconCache.get(iconCacheKey(app, targetSizePx))
    }

    suspend fun loadIcon(
        context: Context,
        app: SuperLyricApp,
        targetSizePx: Int
    ): ImageBitmap? {
        getCachedIcon(app, targetSizePx)?.let { return it }
        return withContext(Dispatchers.IO) {
            getCachedIcon(app, targetSizePx)?.let { return@withContext it }
            try {
                val bitmap = context.packageManager.getApplicationIcon(app.packageName)
                    .toBitmap(
                        width = targetSizePx,
                        height = targetSizePx,
                        config = Bitmap.Config.ARGB_8888
                    )
                    .apply { prepareToDraw() }
                bitmap.asImageBitmap().also {
                    iconCache.put(iconCacheKey(app, targetSizePx), it)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun loadApps(context: Context, forceRefresh: Boolean = false) {
        scanMutex.withLock {
            val hasCachedData = mutableUiState.value.hasLoaded
            mutableUiState.update { state ->
                when {
                    forceRefresh -> state.copy(isRefreshing = true)
                    !hasCachedData -> state.copy(isInitialLoading = true)
                    else -> state
                }
            }

            try {
                val apps = scanApps(context)
                mutableUiState.update { state ->
                    state.copy(
                        apiApps = apps.apiApps,
                        detectedApps = apps.detectedApps,
                        serviceStatus = apps.serviceStatus,
                        serverApiVersion = apps.serverApiVersion,
                        hasLoaded = true,
                        isInitialLoading = false,
                        isRefreshing = false
                    )
                }
            } catch (e: CancellationException) {
                mutableUiState.update {
                    it.copy(isInitialLoading = false, isRefreshing = false)
                }
                throw e
            } catch (_: Exception) {
                mutableUiState.update {
                    it.copy(isInitialLoading = false, isRefreshing = false)
                }
            }
        }
    }

    private suspend fun scanApps(context: Context): ScanResult {
        return withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val packageManager = appContext.packageManager
            val serviceStatus = runCatching { SuperLyric.status() }
                .getOrDefault(SuperLyric.ServiceStatus.UNAVAILABLE)
            val serverApiVersion = if (SuperLyricSource.isServiceStatusReady(serviceStatus)) {
                runCatching { SuperLyric.serverApiVersion() }.getOrDefault(0)
            } else {
                0
            }

            ConfigRepository.init(appContext)
            ConfigRepository.pruneUninstalledSuperLyricPackages(appContext)
            val detectedPackages = ConfigRepository.detectedSuperLyricPackagesState.value

            @Suppress("DEPRECATION")
            val packageInfos = packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
            val installedByPackage = HashMap<String, PackageInfo>(packageInfos.size)
            val apiApps = mutableListOf<SuperLyricApp>()
            val apiPackageNames = HashSet<String>()

            packageInfos.forEach { packageInfo ->
                installedByPackage[packageInfo.packageName] = packageInfo
                getApiVersion(packageInfo)?.let { apiVersion ->
                    processPackage(
                        packageManager = packageManager,
                        packageInfo = packageInfo,
                        apiVersion = apiVersion
                    )?.let { app ->
                        apiApps.add(app)
                        apiPackageNames.add(app.packageName)
                    }
                }
            }

            // 原生支持 API 的应用只出现在「API 支持列表」里，避免重复展示
            val detectedApps = mutableListOf<SuperLyricApp>()
            detectedPackages.forEach { pkg ->
                if (pkg in apiPackageNames) return@forEach
                val packageInfo = installedByPackage[pkg] ?: runCatching {
                    packageManager.getPackageInfo(pkg, 0)
                }.getOrNull() ?: return@forEach
                processPackage(
                    packageManager = packageManager,
                    packageInfo = packageInfo
                )?.let(detectedApps::add)
            }

            ScanResult(
                apiApps = apiApps.sortedWith { first, second ->
                    collator.compare(first.label, second.label)
                },
                detectedApps = detectedApps.sortedWith { first, second ->
                    collator.compare(first.label, second.label)
                },
                serviceStatus = serviceStatus,
                serverApiVersion = serverApiVersion
            )
        }
    }

    private fun processPackage(
        packageManager: PackageManager,
        packageInfo: PackageInfo,
        apiVersion: ApiVersion? = null
    ): SuperLyricApp? {
        return try {
            val appInfo = packageInfo.applicationInfo ?: return null
            SuperLyricApp(
                packageName = packageInfo.packageName,
                label = appInfo.loadLabel(packageManager).toString(),
                versionName = packageInfo.versionName,
                versionCode = PackageInfoCompat.getLongVersionCode(packageInfo).toString(),
                apiVersionName = apiVersion?.name,
                apiVersionCode = apiVersion?.code,
                lastUpdateTime = packageInfo.lastUpdateTime
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun getApiVersion(packageInfo: PackageInfo): ApiVersion? {
        val appInfo = packageInfo.applicationInfo ?: return null
        val metaData = appInfo.metaData ?: return null
        if (!metaData.getBoolean("superlyricapi") ||
            metaData.getBoolean("xposedmodule") ||
            hasXposedModule(appInfo.sourceDir)
        ) {
            return null
        }
        val versionName = readMetaDataString(metaData, "superlyricapi_version_name") ?: "0"
        val versionCode = readMetaDataString(metaData, "superlyricapi_version_code") ?: "0"
        return ApiVersion(
            name = versionName,
            code = versionCode
        )
    }

    @Suppress("DEPRECATION")
    private fun readMetaDataString(metaData: Bundle, key: String): String? {
        if (!metaData.containsKey(key)) return null
        val value = metaData.get(key) ?: return null
        return value.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun hasXposedModule(apkPath: String): Boolean {
        return try {
            ZipFile(apkPath).use { zipFile ->
                zipFile.entries().asSequence().any { entry ->
                    entry.name.startsWith("META-INF/xposed")
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun iconCacheKey(app: SuperLyricApp, targetSizePx: Int): String {
        return "${app.packageName}:${app.lastUpdateTime}:$targetSizePx"
    }
}
