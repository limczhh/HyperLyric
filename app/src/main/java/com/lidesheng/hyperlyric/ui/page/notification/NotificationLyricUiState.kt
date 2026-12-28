package com.lidesheng.hyperlyric.ui.page.notification

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.service.LiveLyricService
import com.lidesheng.hyperlyric.utils.shizuku.ShizukuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState

@Immutable
data class NotificationLyricUiState(
    val dynamicIslandEnabled: Boolean = RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND,
    val notificationType: Int = ServiceConstants.DEFAULT_NOTIFICATION_TYPE,
    val lyricSource: Int = ServiceConstants.DEFAULT_SERVICE_LYRIC_SOURCE,
    val islandLeftIconStyle: Int = ServiceConstants.DEFAULT_ISLAND_LEFT_ICON,
    val disableLyricSplitEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT,
    val limitWidthEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH,
    val maxWidth: Int = ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_MAX_WIDTH,
    val highlightColorEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR,
    val songInfoHighlightColorEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR,
    val notificationClickAction: Int = ServiceConstants.DEFAULT_NOTIFICATION_CLICK_ACTION,
    val showProgressEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_SHOW_PROGRESS,
    val progressColorEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_COLOR,
    val showAlbumArtEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_ALBUM,
    val focusNotificationType: Int = ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_STYLE,
    val focusShowNotificationEnabled: Boolean = ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_SHOW,
    val normalNotificationTitleStyle: Int = ServiceConstants.DEFAULT_NOTIFICATION_TITLE_STYLE,
    val bypassFocusLimitEnabled: Boolean = ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT
)

@Immutable
data class NotificationLyricMessages(
    val autostartFailed: String,
    val batteryIgnored: String,
    val batteryFailed: String,
    val shizukuNotRunning: String,
    val shizukuPermissionRequired: String,
    val permissionNotGranted: String,
    val openSettingsFailed: String
)

@Stable
interface NotificationLyricActions {
    fun onDynamicIslandToggle(checked: Boolean)
    fun onNotificationTypeChange(index: Int)
    fun onLyricSourceChange(value: Int)
    fun onIslandLeftIconStyleChange(index: Int)
    fun onDisableLyricSplitToggle(checked: Boolean)
    fun onLimitWidthToggle(checked: Boolean)
    fun onMaxWidthChange(value: Int)
    fun onHighlightColorToggle(checked: Boolean)
    fun onSongInfoHighlightColorToggle(checked: Boolean)
    fun onNotificationClickActionChange(index: Int)
    fun onShowProgressToggle(checked: Boolean)
    fun onProgressColorToggle(checked: Boolean)
    fun onShowAlbumArtToggle(checked: Boolean)
    fun onFocusNotificationTypeChange(index: Int)
    fun onFocusShowNotificationToggle(checked: Boolean)
    fun onNormalNotificationTitleStyleChange(index: Int)
    fun onBypassFocusLimitToggle(checked: Boolean)
    fun onAutostartClick()
    fun onBatteryOptimizationClick()
}

@Stable
class NotificationLyricStateHolder(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val coroutineScope: CoroutineScope,
    private val snackbarHostState: SnackbarHostState,
    private val sheetSnackbarHostState: SnackbarHostState,
    private val messages: NotificationLyricMessages
) : NotificationLyricActions {

    var uiState by mutableStateOf(readInitialState(prefs))
        private set

    var showPermissionSheet by mutableStateOf(false)
        private set

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
        when (key) {
            RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND -> {
                uiState = uiState.copy(
                    dynamicIslandEnabled = sharedPreferences.getBoolean(
                        RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
                        RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
                    )
                )
            }

            ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT -> {
                uiState = uiState.copy(
                    bypassFocusLimitEnabled = sharedPreferences.getBoolean(
                        ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT,
                        ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT
                    )
                )
            }
        }
    }

    fun registerListener() {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    fun unregisterListener() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
    }

    fun dismissPermissionSheet() {
        showPermissionSheet = false
    }

    fun confirmPermissionSheet() {
        if (hasRequiredNotificationPermissions()) {
            showPermissionSheet = false
            setDynamicIslandEnabled(true)
            LiveLyricService.ensureListenerBound(context)
        } else {
            showSheetSnackbar(messages.permissionNotGranted)
        }
    }

    fun openNotificationListenerSettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            context.startActivity(intent)
        } catch (_: Exception) {
            showSheetSnackbar(messages.openSettingsFailed)
        }
    }

    override fun onDynamicIslandToggle(checked: Boolean) {
        if (checked) {
            if (hasRequiredNotificationPermissions()) {
                setDynamicIslandEnabled(true)
                LiveLyricService.ensureListenerBound(context)
            } else {
                showPermissionSheet = true
            }
        } else {
            setDynamicIslandEnabled(false)
        }
    }

    override fun onNotificationTypeChange(index: Int) {
        val current = uiState
        val oldTypeKey = iconStyleKeyForType(current.notificationType)
        prefs.edit { putInt(oldTypeKey, current.islandLeftIconStyle) }
        prefs.edit { putInt(ServiceConstants.KEY_NOTIFICATION_TYPE, index) }
        val newTypeKey = iconStyleKeyForType(index)
        val newIconStyle = prefs.getInt(newTypeKey, ServiceConstants.DEFAULT_ISLAND_LEFT_ICON)
        prefs.edit { putInt(ServiceConstants.KEY_ISLAND_LEFT_ICON, newIconStyle) }
        uiState = current.copy(
            notificationType = index,
            islandLeftIconStyle = newIconStyle
        )
    }

    override fun onLyricSourceChange(value: Int) {
        val normalized = ServiceConstants.normalizeLyricSource(value)
        uiState = uiState.copy(lyricSource = normalized)
        prefs.edit { putInt(ServiceConstants.KEY_SERVICE_LYRIC_SOURCE, normalized) }
    }

    override fun onIslandLeftIconStyleChange(index: Int) {
        val current = uiState
        prefs.edit {
            putInt(iconStyleKeyForType(current.notificationType), index)
            putInt(ServiceConstants.KEY_ISLAND_LEFT_ICON, index)
        }
        val nextDisableSplit = if (index !in 0..2) {
            prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT, false) }
            false
        } else {
            current.disableLyricSplitEnabled
        }
        uiState = current.copy(
            islandLeftIconStyle = index,
            disableLyricSplitEnabled = nextDisableSplit
        )
    }

    override fun onDisableLyricSplitToggle(checked: Boolean) {
        uiState = uiState.copy(disableLyricSplitEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT, checked) }
    }

    override fun onLimitWidthToggle(checked: Boolean) {
        uiState = uiState.copy(limitWidthEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH, checked) }
    }

    override fun onMaxWidthChange(value: Int) {
        uiState = uiState.copy(maxWidth = value)
        prefs.edit { putInt(ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH, value) }
    }

    override fun onHighlightColorToggle(checked: Boolean) {
        uiState = uiState.copy(highlightColorEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR, checked) }
    }

    override fun onSongInfoHighlightColorToggle(checked: Boolean) {
        uiState = uiState.copy(songInfoHighlightColorEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR, checked) }
    }

    override fun onNotificationClickActionChange(index: Int) {
        uiState = uiState.copy(notificationClickAction = index)
        prefs.edit { putInt(ServiceConstants.KEY_NOTIFICATION_CLICK_ACTION, index) }
    }

    override fun onShowProgressToggle(checked: Boolean) {
        uiState = uiState.copy(showProgressEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_SHOW_PROGRESS, checked) }
    }

    override fun onProgressColorToggle(checked: Boolean) {
        uiState = uiState.copy(progressColorEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_PROGRESS_COLOR, checked) }
    }

    override fun onShowAlbumArtToggle(checked: Boolean) {
        uiState = uiState.copy(showAlbumArtEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_ALBUM, checked) }
    }

    override fun onFocusNotificationTypeChange(index: Int) {
        uiState = uiState.copy(focusNotificationType = index)
        prefs.edit { putInt(ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE, index) }
    }

    override fun onFocusShowNotificationToggle(checked: Boolean) {
        uiState = uiState.copy(focusShowNotificationEnabled = checked)
        prefs.edit { putBoolean(ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW, checked) }
    }

    override fun onNormalNotificationTitleStyleChange(index: Int) {
        uiState = uiState.copy(normalNotificationTitleStyle = index)
        prefs.edit { putInt(ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE, index) }
    }

    override fun onBypassFocusLimitToggle(checked: Boolean) {
        if (!checked) {
            setBypassFocusLimit(false)
            return
        }
        coroutineScope.launch {
            if (!ShizukuManager.isShizukuServiceRunning()) {
                setBypassFocusLimit(false)
                showSnackbar(messages.shizukuNotRunning)
                return@launch
            }
            if (ShizukuManager.checkShizukuPermission()) {
                setBypassFocusLimit(true)
            } else {
                setBypassFocusLimit(false)
                showSnackbar(messages.shizukuPermissionRequired)
            }
        }
    }

    override fun onAutostartClick() {
        try {
            val intent = Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = "package:${context.packageName}".toUri()
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                showSnackbar(messages.autostartFailed)
            }
        }
    }

    @SuppressLint("BatteryLife")
    override fun onBatteryOptimizationClick() {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = "package:${context.packageName}".toUri()
                }
                context.startActivity(intent)
            } else {
                showSnackbar(messages.batteryIgnored)
            }
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                showSnackbar(messages.batteryFailed)
            }
        }
    }

    private fun hasRequiredNotificationPermissions(): Boolean {
        val hasPostNotification = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        val hasListenerPermission = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
        return hasPostNotification && hasListenerPermission
    }

    private fun setDynamicIslandEnabled(enabled: Boolean) {
        uiState = uiState.copy(dynamicIslandEnabled = enabled)
        prefs.edit { putBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, enabled) }
        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND, enabled)
    }

    private fun setBypassFocusLimit(enabled: Boolean) {
        uiState = uiState.copy(bypassFocusLimitEnabled = enabled)
        prefs.edit { putBoolean(ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT, enabled) }
    }

    private fun showSnackbar(message: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Custom(2000L)
            )
        }
    }

    private fun showSheetSnackbar(message: String) {
        coroutineScope.launch {
            sheetSnackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Custom(2000L)
            )
        }
    }

    companion object {
        private fun iconStyleKeyForType(notificationType: Int): String =
            if (notificationType == 1) {
                ServiceConstants.KEY_ISLAND_LEFT_ICON_FOCUS
            } else {
                ServiceConstants.KEY_ISLAND_LEFT_ICON_NORMAL
            }

        private fun readInitialState(prefs: SharedPreferences): NotificationLyricUiState {
            val notificationType = prefs.getInt(
                ServiceConstants.KEY_NOTIFICATION_TYPE,
                ServiceConstants.DEFAULT_NOTIFICATION_TYPE
            )
            return NotificationLyricUiState(
                dynamicIslandEnabled = prefs.getBoolean(
                    RootConstants.KEY_HOOK_ENABLE_DYNAMIC_ISLAND,
                    RootConstants.DEFAULT_HOOK_ENABLE_DYNAMIC_ISLAND
                ),
                notificationType = notificationType,
                lyricSource = ServiceConstants.normalizeLyricSource(
                    prefs.getInt(
                        ServiceConstants.KEY_SERVICE_LYRIC_SOURCE,
                        ServiceConstants.DEFAULT_SERVICE_LYRIC_SOURCE
                    )
                ),
                islandLeftIconStyle = prefs.getInt(
                    iconStyleKeyForType(notificationType),
                    ServiceConstants.DEFAULT_ISLAND_LEFT_ICON
                ),
                disableLyricSplitEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT,
                    ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_DISABLE_LYRIC_SPLIT
                ),
                limitWidthEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_ISLAND_LIMIT_WIDTH,
                    ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_LIMIT_WIDTH
                ),
                maxWidth = prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_ISLAND_MAX_WIDTH,
                    ServiceConstants.DEFAULT_NOTIFICATION_ISLAND_MAX_WIDTH
                ),
                highlightColorEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_HIGHLIGHT_COLOR,
                    ServiceConstants.DEFAULT_NOTIFICATION_HIGHLIGHT_COLOR
                ),
                songInfoHighlightColorEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR,
                    ServiceConstants.DEFAULT_NOTIFICATION_SONG_INFO_HIGHLIGHT_COLOR
                ),
                notificationClickAction = prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_CLICK_ACTION,
                    ServiceConstants.DEFAULT_NOTIFICATION_CLICK_ACTION
                ),
                showProgressEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_SHOW_PROGRESS,
                    ServiceConstants.DEFAULT_NOTIFICATION_SHOW_PROGRESS
                ),
                progressColorEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_PROGRESS_COLOR,
                    ServiceConstants.DEFAULT_NOTIFICATION_PROGRESS_COLOR
                ),
                showAlbumArtEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_ALBUM,
                    ServiceConstants.DEFAULT_NOTIFICATION_ALBUM
                ),
                focusNotificationType = prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_FOCUS_STYLE,
                    ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_STYLE
                ),
                focusShowNotificationEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_NOTIFICATION_FOCUS_SHOW,
                    ServiceConstants.DEFAULT_NOTIFICATION_FOCUS_SHOW
                ),
                normalNotificationTitleStyle = prefs.getInt(
                    ServiceConstants.KEY_NOTIFICATION_TITLE_STYLE,
                    ServiceConstants.DEFAULT_NOTIFICATION_TITLE_STYLE
                ),
                bypassFocusLimitEnabled = prefs.getBoolean(
                    ServiceConstants.KEY_BYPASS_FOCUS_NOTIFICATION_LIMIT,
                    ServiceConstants.DEFAULT_BYPASS_FOCUS_NOTIFICATION_LIMIT
                )
            )
        }
    }
}

@Composable
fun rememberNotificationLyricStateHolder(
    snackbarHostState: SnackbarHostState,
    sheetSnackbarHostState: SnackbarHostState
): NotificationLyricStateHolder {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }
    val coroutineScope = rememberCoroutineScope()
    val messages = NotificationLyricMessages(
        autostartFailed = stringResource(R.string.toast_autostart_failed),
        batteryIgnored = stringResource(R.string.toast_battery_ignored),
        batteryFailed = stringResource(R.string.toast_battery_failed),
        shizukuNotRunning = stringResource(R.string.toast_shizuku_not_running),
        shizukuPermissionRequired = stringResource(R.string.toast_shizuku_permission_required),
        permissionNotGranted = stringResource(R.string.toast_permission_not_granted),
        openSettingsFailed = stringResource(R.string.toast_open_settings_failed)
    )
    val holder = remember(context, prefs, coroutineScope, snackbarHostState, sheetSnackbarHostState, messages) {
        NotificationLyricStateHolder(
            context = context,
            prefs = prefs,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            sheetSnackbarHostState = sheetSnackbarHostState,
            messages = messages
        )
    }
    DisposableEffect(holder) {
        holder.registerListener()
        onDispose { holder.unregisterListener() }
    }
    return holder
}
