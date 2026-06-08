package com.dlna.android.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * [PlayerAdapter] 的真实实现，内部持有 ExoPlayer 实例。
 *
 * 职责：将 [PlayerAdapter] 接口的方法调用转发给 ExoPlayer，
 * 并将 ExoPlayer 的事件回调转换为 [PlayerAdapter.Listener] 事件。
 *
 * 生命周期：创建后通过 setMediaItem + prepare 加载媒体，play/pause 控制播放，
 * 最终调用 release() 释放资源。
 *
 * @param context Android 上下文，ExoPlayer 需要它来访问系统资源
 */
class ExoPlayerAdapter(context: Context) : PlayerAdapter {

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    override var listener: PlayerAdapter.Listener? = null
        set(value) {
            field = value
            // 切换 listener 时，先移除旧的再注册新的，避免重复回调
            exoPlayer.removeListener(internalListener)
            if (value != null) {
                exoPlayer.addListener(internalListener)
            }
        }

    /**
     * 内部监听器：桥接 ExoPlayer 的 Player.Listener 到 PlayerAdapter.Listener。
     * 使用匿名对象实现，避免暴露 ExoPlayer 的类型给上层。
     */
    private val internalListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            listener?.onIsPlayingChanged(isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            listener?.onPlaybackStateChanged(playbackState)
        }

        override fun onPlayerError(error: PlaybackException) {
            listener?.onPlayerError(error.message ?: "Unknown playback error")
        }
    }

    override fun setMediaItem(uri: String) {
        val mediaItem = MediaItem.fromUri(Uri.parse(uri))
        exoPlayer.setMediaItem(mediaItem)
    }

    override fun prepare() {
        exoPlayer.prepare()
    }

    override fun play() {
        exoPlayer.playWhenReady = true
    }

    override fun pause() {
        exoPlayer.playWhenReady = false
    }

    override fun stop() {
        exoPlayer.stop()
    }

    override fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs)
    }

    override fun release() {
        exoPlayer.removeListener(internalListener)
        exoPlayer.release()
    }

    override val currentPosition: Long
        get() = exoPlayer.currentPosition

    override val duration: Long
        get() {
            val d = exoPlayer.duration
            // ExoPlayer 在未准备好时返回 TIME_UNSET，将其转换为 0
            return if (d == androidx.media3.common.C.TIME_UNSET) 0L else d
        }

    override val isPlaying: Boolean
        get() = exoPlayer.isPlaying
}
