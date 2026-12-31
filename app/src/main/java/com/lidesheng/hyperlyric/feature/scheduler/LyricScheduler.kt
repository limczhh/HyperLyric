// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.feature.scheduler

import android.os.SystemClock
import com.lidesheng.hyperlyric.lyric.model.RichLyricLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 轻量播放时间锚点，替代原全局 DynamicLyricData 单例。
 */
data class PlaybackAnchor(
    val positionMs: Long = 0L,
    val timestampElapsedMs: Long = 0L,
    val speed: Float = 1f,
    val isPlaying: Boolean = false
) {
    fun currentPositionMs(): Long {
        if (!isPlaying) return positionMs.coerceAtLeast(0L)
        val elapsed = (SystemClock.elapsedRealtime() - timestampElapsedMs).coerceAtLeast(0L)
        return (positionMs + (elapsed * speed).toLong()).coerceAtLeast(0L)
    }
}

interface LyricSchedulerListener {
    fun onLyricLineChanged(text: String)
    fun onProgressTick(progressPercent: Int)
}

/**
 * 事件驱动的歌词与进度调度器。
 *
 * - 歌词：二分查找当前行，精确 delay 到下一句起始时间，消除 150ms 固定轮询。
 * - 进度：仅在需要进度条且处于播放中时按 1s 粒度更新。
 */
class LyricScheduler(
    private val scope: CoroutineScope,
    private val listener: LyricSchedulerListener
) {
    private var lyricJob: Job? = null
    private var progressJob: Job? = null

    @Volatile
    private var lines: List<RichLyricLine> = emptyList()
    @Volatile
    private var anchor: PlaybackAnchor = PlaybackAnchor()
    @Volatile
    private var durationMs: Long = 0L
    @Volatile
    private var showProgress: Boolean = false
    @Volatile
    private var lastDispatchedText: String = ""
    @Volatile
    private var lastDispatchedPercent: Int = -1

    fun updateAnchor(positionMs: Long, isPlaying: Boolean, speed: Float = 1f) {
        val safeSpeed = if (speed > 0f && !speed.isNaN()) speed else 1f
        anchor = PlaybackAnchor(
            positionMs = positionMs.coerceAtLeast(0L),
            timestampElapsedMs = SystemClock.elapsedRealtime(),
            speed = safeSpeed,
            isPlaying = isPlaying
        )
    }

    fun currentPositionMs(): Long = anchor.currentPositionMs()

    fun setTimeline(newLines: List<RichLyricLine>, newDurationMs: Long, resetText: Boolean) {
        lines = newLines
        durationMs = newDurationMs.coerceAtLeast(0L)
        if (resetText) {
            lastDispatchedText = ""
            lastDispatchedPercent = -1
        }
    }

    fun setDuration(newDurationMs: Long) {
        if (newDurationMs > 0L) durationMs = newDurationMs
    }

    fun setShowProgress(enabled: Boolean) {
        if (showProgress == enabled) return
        showProgress = enabled
        if (!enabled) {
            progressJob?.cancel()
            progressJob = null
        } else if (anchor.isPlaying) {
            restartProgressJob()
        }
    }

    fun restart() {
        restartLyricJob()
        restartProgressJob()
    }

    fun stop() {
        lyricJob?.cancel()
        lyricJob = null
        progressJob?.cancel()
        progressJob = null
        lines = emptyList()
        durationMs = 0L
        anchor = PlaybackAnchor()
        lastDispatchedText = ""
        lastDispatchedPercent = -1
    }

    private fun restartLyricJob() {
        lyricJob?.cancel()
        lyricJob = null
        val currentLines = lines
        if (currentLines.isEmpty()) return

        lyricJob = scope.launch {
            while (true) {
                val nowPos = anchor.currentPositionMs()
                val idx = findCurrentLineIndex(currentLines, nowPos)
                if (idx >= 0) {
                    val text = currentLines[idx].text?.trim().orEmpty()
                    if (text.isNotEmpty() && text != lastDispatchedText) {
                        lastDispatchedText = text
                        listener.onLyricLineChanged(text)
                    }
                }

                if (!anchor.isPlaying) break

                val nextLine = currentLines.getOrNull(idx + 1) ?: break
                val speed = anchor.speed.coerceAtLeast(0.1f)
                val waitRealMs = ((nextLine.begin - nowPos) / speed).toLong().coerceIn(50L, 10_000L)
                delay(waitRealMs)
            }
        }
    }

    private fun restartProgressJob() {
        progressJob?.cancel()
        progressJob = null
        if (!showProgress || !anchor.isPlaying || durationMs <= 1_000L) return

        progressJob = scope.launch {
            while (anchor.isPlaying && showProgress && durationMs > 1_000L) {
                val pos = anchor.currentPositionMs().coerceIn(0L, durationMs)
                val percent = ((pos.toDouble() / durationMs.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                if (percent != lastDispatchedPercent) {
                    lastDispatchedPercent = percent
                    listener.onProgressTick(percent)
                }
                delay(1_000L)
            }
        }
    }

    private fun findCurrentLineIndex(list: List<RichLyricLine>, posMs: Long): Int {
        var low = 0
        var high = list.size - 1
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (list[mid].begin <= posMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
