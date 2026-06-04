package com.dlna.android.player

import android.os.Handler
import android.os.Looper

/**
 * 使用 Android Handler 实现的定时轮询调度器。
 */
class HandlerPositionScheduler : PositionScheduler {

    private val handler = Handler(Looper.getMainLooper())
    private var scheduledRunnable: Runnable? = null

    override fun start(action: Runnable, intervalMs: Long) {
        stop()
        scheduledRunnable = object : Runnable {
            override fun run() {
                action.run()
                handler.postDelayed(this, intervalMs)
            }
        }
        handler.post(scheduledRunnable!!)
    }

    override fun stop() {
        scheduledRunnable?.let { handler.removeCallbacks(it) }
        scheduledRunnable = null
    }
}
