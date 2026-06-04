package com.dlna.android.service

import com.android.cast.dlna.dmr.RenderControl
import com.android.cast.dlna.dmr.RenderState
import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.StateFlow

/**
 * 将 ExoPlayerController 桥接为 DLNA-Cast 的 RenderControl 接口。
 *
 * DLNA-Cast 的 DLNARendererService 通过此接口控制播放器：
 * - 投屏端发送 play/pause/stop/seek 指令 → RenderControl 对应方法
 * - 投屏端查询 position/duration/state → RenderControl 对应属性
 */
class ExoPlayerRenderControl(
    private val playerController: PlayerController,
    private val stateFlow: StateFlow<PlayerState>
) : RenderControl {

    override val currentPosition: Long
        get() = stateFlow.value.positionMs

    override val duration: Long
        get() = stateFlow.value.durationMs

    override fun play(speed: Double?) {
        playerController.play()
    }

    override fun pause() {
        playerController.pause()
    }

    override fun seek(millSeconds: Long) {
        playerController.seekTo(millSeconds)
    }

    override fun stop() {
        playerController.stop()
    }

    override fun getState(): RenderState {
        return when (stateFlow.value.playbackState) {
            PlaybackState.PLAYING -> RenderState.PLAYING
            PlaybackState.PAUSED -> RenderState.PAUSED
            PlaybackState.STOPPED -> RenderState.STOPPED
            PlaybackState.PREPARING -> RenderState.PREPARING
            PlaybackState.TRANSITIONING -> RenderState.PREPARING
            PlaybackState.ERROR -> RenderState.ERROR
            PlaybackState.IDLE -> RenderState.IDLE
        }
    }
}
