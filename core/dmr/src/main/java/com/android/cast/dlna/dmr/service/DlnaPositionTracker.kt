package com.android.cast.dlna.dmr.service

import org.fourthline.cling.model.ModelUtil
import org.fourthline.cling.support.model.TransportState

/**
 * DLNA 播放位置追踪器。
 *
 * 解决一个常见的 DLNA 兼容性问题：播放器在切歌瞬间会将 position 重置为 0，
 * 但此时控制点正在查询位置信息，读到 0 会导致进度条闪跳。
 *
 * 策略：
 * - 正常播放时：直接使用播放器返回的真实 position
 * - position 为 0 且播放器处于播放/暂停/过渡状态时：返回上一次记录的有效位置
 * - 播放结束后：锁定到最终的 duration 值
 *
 * 此外，部分控制点（如网易云音乐）会通过协议层的 seek 查询来更新位置，
 * [update] 方法用于同步这些外部位置信息。
 */
internal class DlnaPositionTracker {
    /** 上一次记录的稳定位置（秒） */
    private var lastStableSeconds: Long = 0

    /** 重置追踪器（切歌时调用） */
    fun reset() {
        lastStableSeconds = 0
    }

    /**
     * 选择合适的播放位置返回给控制点。
     *
     * @param playerPositionMs 播放器返回的当前位置（毫秒）
     * @param transportState 当前的 DLNA 传输状态
     * @return DLNA 格式的时间字符串（如 "00:01:30"）
     */
    fun selectPosition(playerPositionMs: Long, transportState: TransportState): String {
        val playerSeconds = (playerPositionMs / 1000).coerceAtLeast(0)
        if (playerSeconds > 0) {
            // 播放器返回了有效位置，更新并直接使用
            lastStableSeconds = playerSeconds
            return ModelUtil.toTimeString(playerSeconds)
        }
        // position 为 0 时的处理：如果正在播放/暂停/过渡中，保持上一次的有效位置
        return if (transportState == TransportState.PLAYING || transportState == TransportState.PAUSED_PLAYBACK || transportState == TransportState.TRANSITIONING) {
            ModelUtil.toTimeString(lastStableSeconds)
        } else {
            // 非活跃状态（如停止、无媒体），返回 0
            "00:00:00"
        }
    }

    /**
     * 更新追踪器的位置（当控制点通过 seek 指令设置了新位置时调用）。
     * @param position DLNA 格式的时间字符串（如 "00:01:30"）
     */
    fun update(position: String) {
        lastStableSeconds = runCatching { ModelUtil.fromTimeString(position) }.getOrDefault(lastStableSeconds)
    }

    /**
     * 标记播放结束，将位置锁定到最终的 duration。
     * @param duration DLNA 格式的时长字符串
     */
    fun markEnded(duration: String) {
        update(duration)
    }
}
