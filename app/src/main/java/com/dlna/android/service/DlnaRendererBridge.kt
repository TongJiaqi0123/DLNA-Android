package com.dlna.android.service

import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.StateFlow

/**
 * DLNA 桥接层。
 * 将 DLNA 投屏指令翻译为 PlayerController 调用，
 * 并将播放器状态转换为 DLNA 协议所需的响应格式。
 */
class DlnaRendererBridge(
    private val playerController: PlayerController,
    private val stateFlow: StateFlow<PlayerState>
) : DlnaTransportCallback {

    override fun onSetUri(uri: String, metadata: String?) {
        playerController.setUri(uri)
    }

    override fun onPlay() {
        playerController.play()
    }

    override fun onPause() {
        playerController.pause()
    }

    override fun onStop() {
        playerController.stop()
    }

    override fun onSeek(targetSeconds: Long) {
        playerController.seekTo(targetSeconds * 1000)
    }

    override fun onNext() {
        // DLNA 的 Next 需要投屏端提供下一首 URI，
        // 首版只处理当前列表内切换，不支持跨列表。
        // 实际场景中网易云会先发 SetAVTransportURI 再发 Play。
        // 这里作为占位，实际集成时需要配合播放列表管理。
    }

    override fun onPrevious() {
        // 同 onNext
    }

    override fun onGetTransportInfo(): TransportInfo {
        val state = stateFlow.value
        return TransportInfo(
            transportState = mapTransportState(state.playbackState),
            transportStatus = if (state.errorMessage != null) "ERROR" else "OK"
        )
    }

    override fun onGetPositionInfo(): PositionInfo {
        val state = stateFlow.value
        return PositionInfo(
            trackDurationSeconds = state.durationMs / 1000,
            relTimeSeconds = state.positionMs / 1000,
            absTimeSeconds = state.positionMs / 1000
        )
    }

    private fun mapTransportState(playbackState: PlaybackState): String {
        return when (playbackState) {
            PlaybackState.PLAYING -> "PLAYING"
            PlaybackState.PAUSED -> "PAUSED_PLAYBACK"
            PlaybackState.STOPPED -> "STOPPED"
            PlaybackState.TRANSITIONING -> "TRANSITIONING"
            PlaybackState.IDLE -> "STOPPED"
            PlaybackState.PREPARING -> "TRANSITIONING"
            PlaybackState.ERROR -> "STOPPED"
        }
    }
}
