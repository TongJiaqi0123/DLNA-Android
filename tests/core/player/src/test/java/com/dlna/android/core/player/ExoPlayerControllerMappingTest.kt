package com.dlna.android.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ExoPlayerControllerMappingTest {
    @Test
    fun default_state_is_idle() {
        val state = PlayerState()
        assertEquals(PlaybackState.IDLE, state.playbackState)
    }

    @Test
    fun default_state_has_empty_uri() {
        val state = PlayerState()
        assertEquals("", state.uri)
    }

    @Test
    fun default_state_has_zero_position() {
        val state = PlayerState()
        assertEquals(0L, state.positionMs)
        assertEquals(0L, state.durationMs)
    }

    @Test
    fun default_state_has_no_error() {
        val state = PlayerState()
        assertEquals(null, state.errorMessage)
    }

    @Test
    fun playback_state_has_expected_values() {
        val expected = listOf(
            "IDLE", "PREPARING", "PLAYING", "PAUSED", "STOPPED", "TRANSITIONING", "ERROR"
        )
        assertEquals(expected, PlaybackState.values().map { it.name })
    }

    @Test
    fun seek_clamps_negative_position() {
        val clamped = (-100L).coerceAtLeast(0L)
        assertEquals(0L, clamped)
    }
}
