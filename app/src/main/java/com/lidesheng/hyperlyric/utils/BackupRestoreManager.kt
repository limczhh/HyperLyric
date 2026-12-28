package com.lidesheng.hyperlyric.utils

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.lidesheng.hyperlyric.common.FloatPreferencePolicy
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.ServiceConstants
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.UIConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object BackupRestoreManager {
    private const val BACKUP_VERSION = 1

    data class RestoreResult(
        val success: Boolean,
        val empty: Boolean = false,
    )

    suspend fun buildBackupJson(context: Context): String = withContext(Dispatchers.IO) {
        buildBackupDocument(context).toString(2)
    }

    suspend fun restoreFromUri(context: Context, uri: Uri): RestoreResult =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val json = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    if (json.isBlank()) {
                        RestoreResult(success = false, empty = true)
                    } else {
                        RestoreResult(restoreJsonDocument(context, JSONObject(json)))
                    }
                } ?: RestoreResult(false)
            }.getOrDefault(RestoreResult(false))
        }

    private fun buildBackupDocument(context: Context): JSONObject = JSONObject().apply {
        put("version", BACKUP_VERSION)
        put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
        put("config", buildHostConfig(context))
    }

    private fun buildHostConfig(context: Context): JSONObject {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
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

    suspend fun restoreFromJson(context: Context, json: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { restoreJsonDocument(context, JSONObject(json)) }.getOrDefault(false)
    }

    private fun restoreJsonDocument(context: Context, root: JSONObject): Boolean {
        if (root.optInt("version", -1) < 1) return false
        val config = root.optJSONObject("config") ?: return false
        restoreHostConfig(context, config)
        return true
    }

    private fun restoreHostConfig(context: Context, config: JSONObject) {
        val prefs = context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit {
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
