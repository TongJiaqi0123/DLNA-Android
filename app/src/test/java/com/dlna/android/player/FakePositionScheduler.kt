package com.dlna.android.player

/**
 * 测试用的 PositionScheduler 实现。
 * 不真正定时，只记录状态供测试验证。
 */
class FakePositionScheduler : PositionScheduler {

    var started = false
    var stopped = false
    var startCount = 0
    var stopCount = 0
    private var lastAction: Runnable? = null
    private var lastIntervalMs: Long = 0L

    override fun start(action: Runnable, intervalMs: Long) {
        started = true
        startCount++
        lastAction = action
        lastIntervalMs = intervalMs
    }

    override fun stop() {
        stopped = true
        stopCount++
    }

    /** 手动触发一次轮询（测试用） */
    fun triggerPoll() {
        lastAction?.run()
    }
}
