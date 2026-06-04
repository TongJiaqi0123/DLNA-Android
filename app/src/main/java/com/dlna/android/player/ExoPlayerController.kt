package com.dlna.android.player

import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 真实接入播放器的控制器。
 *
 * 通过 [PlayerAdapter] 抽象底层播放引擎，状态由播放器回调驱动，
 * 位置信息通过 [PositionScheduler] 定时轮询获取。
 *
 * @param adapter 播放器适配器（真实 ExoPlayer 或测试 Fake）
 * @param scheduler 位置轮询调度器（生产用 HandlerPositionScheduler，测试用 Fake）
 */
class ExoPlayerController(
    private val adapter: PlayerAdapter,
    private val scheduler: PositionScheduler
) : PlayerController {

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val positionPoller = Runnable { updatePosition() }

    init {
        adapter.listener = object : PlayerAdapter.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    _state.value = _state.value.copy(playbackState = PlaybackState.PLAYING)
                    startPolling()
                } else {
                    if (_state.value.playbackState == PlaybackState.PLAYING) {
                        _state.value = _state.value.copy(playbackState = PlaybackState.PAUSED)
                        stopPolling()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val newState = mapPlaybackState(playbackState, adapter.isPlaying)
                _state.value = _state.value.copy(
                    playbackState = newState,
                    durationMs = if (playbackState == PlayerAdapter.STATE_READY) adapter.duration else _state.value.durationMs
                )
                if (playbackState == PlayerAdapter.STATE_READY && adapter.isPlaying) {
                    startPolling()
                }
                if (playbackState == PlayerAdapter.STATE_ENDED || playbackState == PlayerAdapter.STATE_IDLE) {
                    stopPolling()
                }
            }

            override fun onPlayerError(message: String) {
                _state.value = _state.value.copy(
                    playbackState = PlaybackState.ERROR,
                    errorMessage = message
                )
                stopPolling()
            }
        }
    }

    override fun setUri(uri: String) {
        stopPolling()
        _state.value = _state.value.copy(
            uri = uri,
            playbackState = PlaybackState.PREPARING,
            positionMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )
        adapter.setMediaItem(uri)
        adapter.prepare()
    }

    override fun play() {
        adapter.play()
    }

    override fun pause() {
        adapter.pause()
    }

    override fun stop() {
        stopPolling()
        adapter.stop()
        _state.value = _state.value.copy(playbackState = PlaybackState.STOPPED)
    }

    override fun seekTo(ms: Long) {
        val safeMs = ms.coerceAtLeast(0L)
        adapter.seekTo(safeMs)
        _state.value = _state.value.copy(positionMs = safeMs)
    }

    override fun next(nextUri: String) {
        stopPolling()
        _state.value = _state.value.copy(
            uri = nextUri,
            playbackState = PlaybackState.TRANSITIONING,
            positionMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )
        adapter.stop()
        adapter.setMediaItem(nextUri)
        adapter.prepare()
    }

    override fun release() {
        stopPolling()
        adapter.listener = null
        adapter.release()
        _state.value = PlayerState()
    }

    private fun updatePosition() {
        val pos = adapter.currentPosition
        _state.value = _state.value.copy(positionMs = pos)
    }

    private fun startPolling() {
        scheduler.start(positionPoller, POSITION_POLL_INTERVAL_MS)
    }

    private fun stopPolling() {
        scheduler.stop()
    }

    private fun mapPlaybackState(exoState: Int, isPlaying: Boolean): PlaybackState {
        return when (exoState) {
            PlayerAdapter.STATE_IDLE -> PlaybackState.IDLE
            PlayerAdapter.STATE_BUFFERING -> PlaybackState.PREPARING
            PlayerAdapter.STATE_READY -> if (isPlaying) PlaybackState.PLAYING else PlaybackState.PAUSED
            PlayerAdapter.STATE_ENDED -> PlaybackState.STOPPED
            else -> PlaybackState.ERROR
        }
    }

    companion object {
        private const val POSITION_POLL_INTERVAL_MS = 500L
    }
}
