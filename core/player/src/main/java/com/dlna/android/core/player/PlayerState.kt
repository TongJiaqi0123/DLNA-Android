package com.dlna.android.core.player

data class PlayerState(
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val uri: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)
