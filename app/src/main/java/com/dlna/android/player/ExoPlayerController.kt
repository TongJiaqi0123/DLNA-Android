package com.dlna.android.player

import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 真实接入播放器的控制器，实现 [PlayerController] 接口。
 *
 * 架构设计：
 * - 通过 [PlayerAdapter] 抽象底层播放引擎（可替换为 Fake 用于测试）
 * - 通过 [PositionScheduler] 抽象位置轮询机制（可替换为 Fake 用于测试）
 * - 状态由播放器回调驱动，通过 [StateFlow] 暴露给 UI
 *
 * 状态驱动方式：
 * 1. ExoPlayer 的 Listener 回调 → 更新 _state
 * 2. PositionScheduler 定时轮询 → 更新 positionMs
 * 3. UI 层通过 collect state 自动重组
 *
 * @param adapter   播放器适配器（生产用 ExoPlayerAdapter，测试用 Fake）
 * @param scheduler 位置轮询调度器（生产用 HandlerPositionScheduler，测试用 Fake）
 */
class ExoPlayerController(
    private val adapter: PlayerAdapter,
    private val scheduler: PositionScheduler
) : PlayerController {

    /** 当前播放器状态，UI 层通过 collect 监听 */
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /** 定时轮询任务，每 500ms 读取一次播放位置 */
    private val positionPoller = Runnable { updatePosition() }

    init {
        // 注册播放器事件监听，将 ExoPlayer 的回调转换为状态更新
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

    /** 轮询回调：从播放器读取当前位置并更新状态 */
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

    /**
     * 将 ExoPlayer 的播放状态映射为本项目的 PlaybackState。
     *
     * 映射关系：
     * - STATE_IDLE     → IDLE（空闲）
     * - STATE_BUFFERING → PREPARING（缓冲中）
     * - STATE_READY    → PLAYING 或 PAUSED（取决于 isPlaying）
     * - STATE_ENDED    → STOPPED（播放结束）
     */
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
        /** 位置轮询间隔：500 毫秒 */
        private const val POSITION_POLL_INTERVAL_MS = 500L
    }
}
