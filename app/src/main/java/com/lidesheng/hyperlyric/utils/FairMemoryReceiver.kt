// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Parcel
import com.lidesheng.hyperlyric.utils.LogManager

/**
 * 公平运行内存适配
 */
object FairMemoryReceiver {
    private const val TAG = "FairMemory"
    private const val ACTION_TRIM = "itgsa.intent.action.TRIM"
    private const val ACTION_KILL = "itgsa.intent.action.KILL"
    private const val TRANSACTION_EXCEPTION_REPLY = IBinder.FIRST_CALL_TRANSACTION

    private var registered = false

    fun register(context: Context) {
        if (registered) return
        registered = true
        val thread = HandlerThread(TAG).apply { start() }
        val handler = Handler(thread.looper)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != ACTION_TRIM && intent.action != ACTION_KILL) return
                val common = intent.getBundleExtra("common") ?: return
                val notifyType = common.getInt("notifyType")
                val notifyId = common.getInt("notifyId")
                val callback = common.getBinder("callback")
                LogManager.d(TAG, "fair memory notify type=$notifyType id=$notifyId")
                releaseMemory(context)
                if (callback != null) reply(callback, notifyType, notifyId)
            }
        }
        val filter = IntentFilter().apply { addAction(ACTION_TRIM); addAction(ACTION_KILL) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, null, handler, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter, null, handler)
        }
    }

    private fun releaseMemory(context: Context) {
        System.gc()
    }

    private fun reply(remote: IBinder, notifyType: Int, notifyId: Int) {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInt(notifyType)
            data.writeInt(notifyId)
            data.writeInt(0)
            data.writeBundle(Bundle())
            remote.transact(TRANSACTION_EXCEPTION_REPLY, data, reply, IBinder.FLAG_ONEWAY)
            reply.readException()
        } catch (e: Exception) {
            LogManager.w(TAG, "fair memory reply failed", e)
        } finally {
            reply.recycle()
            data.recycle()
        }
    }
}

