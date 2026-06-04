package com.dlna.android.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * PlayerAdapter 的真实实现，内部持有 ExoPlayer 实例。
 */
class ExoPlayerAdapter(context: Context) : PlayerAdapter {

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    override var listener: PlayerAdapter.Listener? = null
        set(value) {
            field = value
            // 移除旧 listener，重新注册
            exoPlayer.removeListener(internalListener)
            if (value != null) {
                exoPlayer.addListener(internalListener)
            }
        }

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
            return if (d == androidx.media3.common.C.TIME_UNSET) 0L else d
        }

    override val isPlaying: Boolean
        get() = exoPlayer.isPlaying
}
