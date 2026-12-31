// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.settings.log

import androidx.compose.ui.graphics.Color
import com.lidesheng.hyperlyric.common.LogEntry

val LogEntry.levelColorBg: Color
    get() = when (level) {
        "C" -> Color(0xFFD32F2F)
        "E" -> Color(0x40F44336)
        "W" -> Color(0x40FFC107)
        "I" -> Color(0x404CAF50)
        "D" -> Color(0x402196F3)
        else -> Color(0x40909090)
    }

val LogEntry.levelColorText: Color
    get() = when (level) {
        "C" -> Color(0xFFFFFFFF)
        "E" -> Color(0xFFF44336)
        "W" -> Color(0xFFFF8F00)
        "I" -> Color(0xFF388E3C)
        "D" -> Color(0xFF1976D2)
        else -> Color(0xFF757575)
    }
