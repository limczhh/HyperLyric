package com.lidesheng.hyperlyric.common

data class LogEntry(
    val timestamp: String,
    val level: String,
    val tag: String,
    val message: String,
    val isSystemInfo: Boolean = false,
    val source: String = "com.lidesheng.hyperlyric",
    val rawLog: String = "",
    val id: String = ""
) {
    val displaySource: String
        get() = when {
            source == "com.lidesheng.hyperlyric" || source == "HyperLyric" -> "HyperLyric"
            else -> source
        }

    val displayLevel: String
        get() = when (level) {
            "C" -> "CRASH"
            "E" -> "ERROR"
            "W" -> "WARN"
            "I" -> "INFO"
            "D" -> "DEBUG"
            else -> level
        }
}
