package com.dlna.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerState
import com.dlna.android.feature.renderer.AnimationStyle
import com.dlna.android.ui.model.SongInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LyricsViewModel @Inject constructor() : ViewModel() {

    private val _songInfo = MutableStateFlow(SongInfo())
    val songInfo: StateFlow<SongInfo> = _songInfo.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    private val _currentTimeMs = MutableStateFlow(0L)
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _currentDurationMs = MutableStateFlow(0L)
    val currentDurationMs: StateFlow<Long> = _currentDurationMs.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _animationStyle = MutableStateFlow(AnimationStyle.KARAOKE)
    val animationStyle: StateFlow<AnimationStyle> = _animationStyle.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    /**
     * 从 PlayerState 同步播放状态到 ViewModel。
     * 由 UI 层定时调用，或通过 collect 驱动。
     */
    fun syncFromPlayerState(state: PlayerState) {
        _currentTimeMs.value = state.positionMs
        _currentDurationMs.value = state.durationMs
        _playbackState.value = state.playbackState
    }

    /**
     * 更新歌曲信息（DLNA 投屏时由服务回调触发）。
     * 同时尝试请求歌词。
     */
    fun updateSongInfo(info: SongInfo) {
        _songInfo.value = info
        _playbackState.value = PlaybackState.PLAYING
        _currentTimeMs.value = 0L
    }

    /**
     * 更新歌词列表（由歌词获取完成后调用）。
     */
    fun updateLyrics(lines: List<LyricLine>) {
        _lyrics.value = lines
    }

    fun updateConnectionState(connected: Boolean) {
        _isConnected.value = connected
        if (!connected) {
            _playbackState.value = PlaybackState.IDLE
            _songInfo.value = SongInfo()
            _lyrics.value = emptyList()
        }
    }

    fun nextAnimationStyle() {
        val styles = AnimationStyle.values()
        _animationStyle.value = styles[(styles.indexOf(_animationStyle.value) + 1) % styles.size]
    }
}

