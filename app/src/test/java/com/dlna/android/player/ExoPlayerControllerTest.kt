package com.dlna.android.player

import com.dlna.android.core.player.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Test

class ExoPlayerControllerTest {
    @Test
    fun setUri_sets_preparing_state_and_uri() {
        val controller = ExoPlayerController()
        controller.setUri("https://example.com/song.mp3")
        val state = controller.state.value
        assertEquals(PlaybackState.PREPARING, state.playbackState)
        assertEquals("https://example.com/song.mp3", state.uri)
        assertEquals(0L, state.positionMs)
        assertEquals(0L, state.durationMs)
        assertEquals(null, state.errorMessage)
    }

    @Test
    fun play_pause_stop_update_state() {
        val controller = ExoPlayerController()
        controller.setUri("https://example.com/song.mp3")

        controller.play()
        assertEquals(PlaybackState.PLAYING, controller.state.value.playbackState)

        controller.pause()
        assertEquals(PlaybackState.PAUSED, controller.state.value.playbackState)

        controller.stop()
        assertEquals(PlaybackState.STOPPED, controller.state.value.playbackState)
    }

    @Test
    fun seekTo_clamps_negative_position() {
        val controller = ExoPlayerController()
        controller.seekTo(-500L)
        assertEquals(0L, controller.state.value.positionMs)
    }

    @Test
    fun next_switches_to_transitioning_state() {
        val controller = ExoPlayerController()
        controller.setUri("https://example.com/first.mp3")
        controller.play()
        controller.next("https://example.com/second.mp3")
        val state = controller.state.value
        assertEquals(PlaybackState.TRANSITIONING, state.playbackState)
        assertEquals("https://example.com/second.mp3", state.uri)
        assertEquals(0L, state.positionMs)
    }

    @Test
    fun release_sets_idle_state() {
        val controller = ExoPlayerController()
        controller.setUri("https://example.com/song.mp3")
        controller.play()
        controller.release()
        assertEquals(PlaybackState.IDLE, controller.state.value.playbackState)
    }
}
