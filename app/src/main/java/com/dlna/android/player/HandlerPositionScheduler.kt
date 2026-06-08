package com.dlna.android.player

import android.os.Handler
import android.os.Looper

/**
 * 使用 Android Handler 实现的定时轮询调度器。
 *
 * 在主线程的 Looper 上调度定时任务，确保播放位置的读取和 UI 更新
 * 都在主线程执行，避免线程安全问题。
 *
 * 实现原理：
 * 1. 首次 post Runnable 到主线程消息队列
 * 2. Runnable 执行后通过 postDelayed 再次调度自己
 * 3. 调用 stop() 时 removeCallbacks 移除待执行的任务
 */
class HandlerPositionScheduler : PositionScheduler {

    private val handler = Handler(Looper.getMainLooper())
    private var scheduledRunnable: Runnable? = null

    override fun start(action: Runnable, intervalMs: Long) {
        stop()  // 先停止之前的轮询，避免重复
        scheduledRunnable = object : Runnable {
            override fun run() {
                action.run()
                handler.postDelayed(this, intervalMs)  // 递归调度
            }
        }
        handler.post(scheduledRunnable!!)
    }

    override fun stop() {
        scheduledRunnable?.let { handler.removeCallbacks(it) }
        scheduledRunnable = null
    }
}
