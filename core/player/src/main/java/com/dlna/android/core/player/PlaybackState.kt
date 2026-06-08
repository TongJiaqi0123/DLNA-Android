package com.dlna.android.core.player

/**
 * 播放状态枚举，表示播放器的完整生命周期状态。
 *
 * 状态流转示例：
 * - 正常播放：IDLE → PREPARING → PLAYING → PAUSED → PLAYING → STOPPED → IDLE
 * - 切歌：PLAYING → TRANSITIONING → PREPARING → PLAYING
 * - 出错：任意状态 → ERROR
 *
 * 各状态含义：
 * - [IDLE]           空闲，未加载任何媒体
 * - [PREPARING]      正在加载/缓冲媒体资源
 * - [PLAYING]        正在播放
 * - [PAUSED]         已暂停
 * - [STOPPED]        已停止（播放完毕或主动停止）
 * - [TRANSITIONING]  正在切换到下一首（中间过渡状态）
 * - [ERROR]          播放出错，errorMessage 中包含错误详情
 */
enum class PlaybackState {
    IDLE, PREPARING, PLAYING, PAUSED, STOPPED, TRANSITIONING, ERROR
}
