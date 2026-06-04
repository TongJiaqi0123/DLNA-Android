package com.dlna.android.core.player

interface PlayerController {
    fun setUri(uri: String)
    fun play()
    fun pause()
    fun stop()
    fun seekTo(ms: Long)
    fun next(nextUri: String)
    fun release()
}
