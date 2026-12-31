// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.common.enhancement

import com.lidesheng.hyperlyric.common.RootConstants

import android.content.SharedPreferences
import java.util.Locale

object AiTranslationLanguageSettings {
    const val LANGUAGE_CHINESE = "zh"
    const val LANGUAGE_ENGLISH = "en"
    const val LANGUAGE_JAPANESE = "ja"
    const val LANGUAGE_KOREAN = "ko"
    const val LANGUAGE_SPANISH = "es"

    fun getSkipLanguages(prefs: SharedPreferences): Set<String> {
        val storedLanguages = runCatching {
            prefs.getStringSet(
                RootConstants.KEY_HOOK_AI_TRANS_SKIP_LANGUAGES,
                RootConstants.DEFAULT_HOOK_AI_TRANS_SKIP_LANGUAGES
            )
        }.getOrNull().orEmpty()

        val normalizedLanguages = storedLanguages
            .mapNotNullTo(linkedSetOf(), ::normalizeLanguageCode)
        val enabled = prefs.getBoolean(
            RootConstants.KEY_HOOK_AI_TRANS_SKIP_LANGUAGES_ENABLED,
            false
        )
        return if (enabled) normalizedLanguages else emptySet()
    }

    private fun normalizeLanguageCode(languageCode: String): String? {
        val normalized = Locale.forLanguageTag(languageCode.trim().replace('_', '-'))
            .language
            .lowercase(Locale.ROOT)
        return normalized.takeIf { it.isNotBlank() }
    }
}
