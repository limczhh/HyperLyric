// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.lyricenhancement.translation

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal object TranslationKey {
    private const val CACHE_SCHEMA_VERSION = 3

    fun calculate(
        lines: List<String>,
        targetLanguage: String,
    ): String {
        val source = buildString {
            appendPart("schema", CACHE_SCHEMA_VERSION.toString())
            appendPart("target", targetLanguage)
            lines.forEachIndexed { index, line ->
                appendPart("line_$index", line)
            }
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun StringBuilder.appendPart(name: String, value: String) {
        append(name).append('=').append(value.length).append(':').append(value).append('\u0000')
    }
}
