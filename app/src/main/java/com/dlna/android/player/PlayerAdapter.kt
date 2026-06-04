package com.dlna.android.player

/**
 * 播放器抽象接口。
 * 将底层播放器（ExoPlayer）的操作抽象出来，方便测试时用 Fake 实现替换。
 */
interface PlayerAdapter {
    fun setMediaItem(uri: String)
    fun prepare()
    fun play()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun release()

    /** 当前播放位置（毫秒） */
    val currentPosition: Long
    /** 总时长（毫秒），未确定时返回 0 */
    val duration: Long
    /** 是否正在播放 */
    val isPlaying: Boolean

    var listener: Listener?

    interface Listener {
        fun onIsPlayingChanged(isPlaying: Boolean)
        fun onPlaybackStateChanged(playbackState: Int)
        fun onPlayerError(message: String)
    }

    companion object {
        /** ExoPlayer STATE_IDLE */
        const val STATE_IDLE = 1
        /** ExoPlayer STATE_BUFFERING */
        const val STATE_BUFFERING = 2
        /** ExoPlayer STATE_READY */
        const val STATE_READY = 3
        /** ExoPlayer STATE_ENDED */
        const val STATE_ENDED = 4
    }
}
