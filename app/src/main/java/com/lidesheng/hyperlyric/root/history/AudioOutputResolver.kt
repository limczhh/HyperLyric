// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.history

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.lidesheng.hyperlyric.common.history.ListeningAudioOutput

/**
 * 解析当前音频输出设备（耳机/蓝牙/USB/外放）。
 * minSdk = 33，直接使用 AudioManager.getDevices(GET_DEVICES_OUTPUTS)，无需额外权限。
 */
internal object AudioOutputResolver {
    private val BLUETOOTH_TYPES = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    )

    private val WIRED_TYPES = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
    )

    private val USB_TYPES = setOf(
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
    )

    fun resolve(context: Context): ListeningAudioOutput {
        val audioManager = runCatching {
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull() ?: return ListeningAudioOutput()

        val devices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull() ?: return ListeningAudioOutput()

        var bestPriority = Int.MAX_VALUE
        var bestOutput = ListeningAudioOutput()

        for (device in devices) {
            val (priority, type, includeName) = when (device.type) {
                in BLUETOOTH_TYPES -> Triple(1, ListeningAudioOutput.TYPE_BLUETOOTH, true)
                in WIRED_TYPES -> Triple(2, ListeningAudioOutput.TYPE_WIRED, true)
                in USB_TYPES -> Triple(3, ListeningAudioOutput.TYPE_USB, true)
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC,
                AudioDeviceInfo.TYPE_HDMI_EARC -> Triple(4, ListeningAudioOutput.TYPE_OTHER, true)
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> Triple(5, ListeningAudioOutput.TYPE_SPEAKER, false)
                else -> Triple(6, ListeningAudioOutput.TYPE_OTHER, false)
            }
            if (priority < bestPriority) {
                bestPriority = priority
                val name = if (includeName) {
                    device.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                bestOutput = ListeningAudioOutput(type = type, name = name)
            }
        }
        return bestOutput
    }
}
