package com.dlna.android.player

/**
 * 定时轮询播放位置的调度器抽象。
 *
 * 播放器的位置信息（currentPosition）不是通过事件推送的，需要定时轮询。
 * 此接口抽象了轮询机制，便于测试时替换为可控的 Fake 实现。
 *
 * - 生产环境：[HandlerPositionScheduler] 使用 Android Handler 实现
 * - 测试环境：FakePositionScheduler 手动触发
 */
interface PositionScheduler {
    /**
     * 启动定时轮询。
     * @param action 每次轮询时执行的任务
     * @param intervalMs 轮询间隔（毫秒）
     */
    fun start(action: Runnable, intervalMs: Long)

    /** 停止轮询 */
    fun stop()
}
