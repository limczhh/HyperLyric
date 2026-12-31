// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.DataOutputStream

object ShellUtils {
    private const val DEFAULT_COMMAND_TIMEOUT_MS = 30_000L

    private data class RootCommandResult(
        val exitCode: Int,
        val standardOutput: String,
    ) {
        val isSuccess: Boolean get() = exitCode == 0
    }

    suspend fun restartSystemUI(timeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS): Boolean {
        return killAppProcess("com.android.systemui", timeoutMs = timeoutMs)
    }

    /**
     * 移植HyperCeiler的功能
     */
    suspend fun killAppProcess(
        packageName: String,
        signal: Int = 15,
        timeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS,
    ): Boolean {
        val script = $$"""
            pid=$(pgrep -f "$$packageName" | grep -v $$)
            if [ -z "$pid" ]; then
                pids=""
                pid=$(ps -A -o PID,ARGS=CMD | grep "$$packageName" | grep -v "grep")
                for i in $pid; do
                    case "$i" in
                        ''|*[!0-9]*) ;;
                        *) pids="$pids $i" ;;
                    esac
                done
                pid=$pids
            fi
            
            killed=0
            if [ -n "$pid" ]; then
                for i in $pid; do
                    kill -s $$signal "$i" >/dev/null 2>&1
                    kill -s 9 "$i" >/dev/null 2>&1
                    if [ $? -eq 0 ]; then
                        killed=1
                    fi
                done
            fi
            
            if [ $killed -eq 1 ]; then
                exit 0
            else
                exit 1
            fi
        """.trimIndent()

        return execRootScriptSilent(
            "nsenter --mount=/proc/1/ns/mnt -- sh",
            script,
            timeoutMs = timeoutMs,
        )
    }

    suspend fun execRootScriptSilent(
        cmd: String,
        inputScript: String? = null,
        timeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS,
    ): Boolean {
        return execRootScript(cmd, inputScript, timeoutMs)?.isSuccess == true
    }

    private suspend fun execRootScript(
        cmd: String,
        inputScript: String? = null,
        timeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS,
    ): RootCommandResult? {
        return withContext(Dispatchers.IO) {
            val process = try {
                Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            } catch (_: Exception) {
                return@withContext null
            }
            try {
                withTimeoutOrNull(timeoutMs) {
                    runInterruptible {
                        var os: DataOutputStream? = null
                        try {
                            if (inputScript != null) {
                                os = DataOutputStream(process.outputStream)
                                os.write(inputScript.toByteArray(Charsets.UTF_8))
                                os.writeBytes("\nexit\n")
                                os.flush()
                            }
                            val standardOutput =
                                process.inputStream.bufferedReader().use { it.readText() }
                            val exitCode = process.waitFor()
                            RootCommandResult(exitCode, standardOutput)
                        } catch (_: Exception) {
                            null
                        } finally {
                            try {
                                os?.close()
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            } finally {
                process.destroy()
                try { process.outputStream.close() } catch (_: Throwable) {}
                try { process.inputStream.close() } catch (_: Throwable) {}
                try { process.errorStream.close() } catch (_: Throwable) {}
                process.destroyForcibly()
            }
        }
    }

}
