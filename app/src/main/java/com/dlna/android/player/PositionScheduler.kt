package com.dlna.android.player

/**
 * 定时轮询播放位置的调度器抽象。
 * 生产环境用 Handler 实现，测试环境用 Fake 实现。
 */
interface PositionScheduler {
    fun start(action: Runnable, intervalMs: Long)
    fun stop()
}
