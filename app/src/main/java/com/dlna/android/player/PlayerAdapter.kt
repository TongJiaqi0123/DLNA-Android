package com.dlna.android.player

/**
 * 播放器抽象接口。
 *
 * 将底层播放器（ExoPlayer）的操作抽象出来，使 [ExoPlayerController] 不直接依赖 ExoPlayer。
 * 这样做的好处：
 * 1. 测试时可以用 FakePlayerAdapter 替换，无需真实的 Android 播放器
 * 2. 未来如果要更换播放引擎（如 MediaPlayer），只需实现新的 PlayerAdapter
 *
 * 生命周期：setMediaItem → prepare → play/pause → stop → release
 */
interface PlayerAdapter {
    /** 设置要播放的媒体资源 URI */
    fun setMediaItem(uri: String)

    /** 准备播放器（加载媒体资源、缓冲等） */
    fun prepare()

    /** 开始播放 */
    fun play()

    /** 暂停播放 */
    fun pause()

    /** 停止播放（释放媒体资源但保留播放器实例） */
    fun stop()

    /**
     * 跳转到指定位置
     * @param positionMs 目标位置，单位毫秒
     */
    fun seekTo(positionMs: Long)

    /** 释放播放器资源（不可逆操作，释放后需重新创建） */
    fun release()

    /** 当前播放位置（毫秒） */
    val currentPosition: Long

    /** 总时长（毫秒），未确定时返回 0 */
    val duration: Long

    /** 是否正在播放 */
    val isPlaying: Boolean

    /** 播放器事件监听器 */
    var listener: Listener?

    /**
     * 播放器事件监听接口。
     * ExoPlayer 通过此接口将播放状态变化通知给上层。
     */
    interface Listener {
        /** 播放/暂停状态变化 */
        fun onIsPlayingChanged(isPlaying: Boolean)
        /** 播放状态变化（对应 ExoPlayer 的 STATE_IDLE/BUFFERING/READY/ENDED） */
        fun onPlaybackStateChanged(playbackState: Int)
        /** 播放器出错 */
        fun onPlayerError(message: String)
    }

    companion object {
        /** ExoPlayer 状态：空闲 */
        const val STATE_IDLE = 1
        /** ExoPlayer 状态：缓冲中 */
        const val STATE_BUFFERING = 2
        /** ExoPlayer �状态：就绪（可以播放） */
        const val STATE_READY = 3
        /** ExoPlayer 状态：播放结束 */
        const val STATE_ENDED = 4
    }
}
