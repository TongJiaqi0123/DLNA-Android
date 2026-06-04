package com.dlna.android.player

import com.dlna.android.core.player.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ExoPlayerControllerTest {

    private lateinit var fakeAdapter: FakePlayerAdapter
    private lateinit var fakeScheduler: FakePositionScheduler
    private lateinit var controller: ExoPlayerController

    @Before
    fun setup() {
        fakeAdapter = FakePlayerAdapter()
        fakeScheduler = FakePositionScheduler()
        controller = ExoPlayerController(fakeAdapter, fakeScheduler)
    }

    @Test
    fun setUri_sets_preparing_then_ready_state() {
        controller.setUri("https://example.com/song.mp3")

        // FakePlayerAdapter.prepare() 会依次触发 BUFFERING → READY
        val state = controller.state.value
        assertEquals(PlaybackState.PLAYING, state.playbackState)
        assertEquals("https://example.com/song.mp3", state.uri)
        assertEquals(0L, state.positionMs)
        assertEquals(0L, state.durationMs)
        assertNull(state.errorMessage)
    }

    @Test
    fun play_sets_playing_state() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.pause()
        controller.play()
        assertEquals(PlaybackState.PLAYING, controller.state.value.playbackState)
    }

    @Test
    fun pause_sets_paused_state() {
        controller.setUri("https://example.com/song.mp3")
        controller.pause()
        assertEquals(PlaybackState.PAUSED, controller.state.value.playbackState)
    }

    @Test
    fun stop_sets_stopped_state() {
        controller.setUri("https://example.com/song.mp3")
        controller.stop()
        assertEquals(PlaybackState.STOPPED, controller.state.value.playbackState)
    }

    @Test
    fun seekTo_clamps_negative_position() {
        controller.setUri("https://example.com/song.mp3")
        controller.seekTo(-500L)
        assertEquals(0L, controller.state.value.positionMs)
        assertEquals(0L, fakeAdapter.seekToPosition)
    }

    @Test
    fun seekTo_updates_position() {
        controller.setUri("https://example.com/song.mp3")
        controller.seekTo(30000L)
        assertEquals(30000L, controller.state.value.positionMs)
        assertEquals(30000L, fakeAdapter.seekToPosition)
    }

    @Test
    fun next_switches_to_transitioning_then_preparing() {
        controller.setUri("https://example.com/first.mp3")
        controller.next("https://example.com/second.mp3")

        val state = controller.state.value
        assertEquals(PlaybackState.PLAYING, state.playbackState)
        assertEquals("https://example.com/second.mp3", state.uri)
        assertEquals(0L, state.positionMs)
    }

    @Test
    fun release_sets_idle_state_and_releases_adapter() {
        controller.setUri("https://example.com/song.mp3")
        controller.release()
        assertEquals(PlaybackState.IDLE, controller.state.value.playbackState)
        assertEquals(true, fakeAdapter.releaseCalled)
    }

    @Test
    fun error_state_from_adapter() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.simulateError("Network timeout")
        val state = controller.state.value
        assertEquals(PlaybackState.ERROR, state.playbackState)
        assertEquals("Network timeout", state.errorMessage)
    }

    @Test
    fun duration_updates_when_ready() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.simulateDuration(180000L)
        fakeAdapter.simulateStateChange(PlayerAdapter.STATE_READY)
        assertEquals(180000L, controller.state.value.durationMs)
    }

    @Test
    fun ended_state_from_adapter() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.simulateEnded()
        assertEquals(PlaybackState.STOPPED, controller.state.value.playbackState)
    }

    @Test
    fun position_updates_via_polling() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.simulatePosition(15000L)
        fakeScheduler.triggerPoll()
        assertEquals(15000L, controller.state.value.positionMs)
    }

    @Test
    fun polling_starts_on_play() {
        controller.setUri("https://example.com/song.mp3")
        fakeAdapter.play()
        assertEquals(true, fakeScheduler.started)
    }

    @Test
    fun polling_stops_on_stop() {
        controller.setUri("https://example.com/song.mp3")
        controller.stop()
        // stopPolling 被调用
        assertEquals(true, fakeScheduler.stopCount > 0)
    }
}
