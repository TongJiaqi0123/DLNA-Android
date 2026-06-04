package com.dlna.android.player

import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ExoPlayerController : PlayerController {

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    override fun setUri(uri: String) {
        _state.value = _state.value.copy(
            uri = uri,
            playbackState = PlaybackState.PREPARING,
            positionMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )
    }

    override fun play() {
        _state.value = _state.value.copy(playbackState = PlaybackState.PLAYING)
    }

    override fun pause() {
        _state.value = _state.value.copy(playbackState = PlaybackState.PAUSED)
    }

    override fun stop() {
        _state.value = _state.value.copy(playbackState = PlaybackState.STOPPED)
    }

    override fun seekTo(ms: Long) {
        val safeMs = ms.coerceAtLeast(0L)
        _state.value = _state.value.copy(positionMs = safeMs)
    }

    override fun next(nextUri: String) {
        _state.value = _state.value.copy(
            uri = nextUri,
            playbackState = PlaybackState.TRANSITIONING,
            positionMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )
    }

    override fun release() {
        _state.value = _state.value.copy(playbackState = PlaybackState.IDLE)
    }
}
