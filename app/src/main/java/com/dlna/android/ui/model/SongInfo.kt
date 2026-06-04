package com.dlna.android.ui.model

/** 歌曲信息 */
data class SongInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val duration: Long = 0L,
    val albumArt: String? = null
)
