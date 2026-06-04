package com.dlna.android.service

import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DlnaRendererBridgeTest {

    private lateinit var fakeController: FakePlayerController
    private lateinit var stateFlow: MutableStateFlow<PlayerState>
    private lateinit var bridge: DlnaRendererBridge

    @Before
    fun setup() {
        fakeController = FakePlayerController()
        stateFlow = MutableStateFlow(PlayerState())
        bridge = DlnaRendererBridge(fakeController, stateFlow)
    }

    @Test
    fun onSetUri_calls_playerController_setUri() {
        bridge.onSetUri("https://example.com/song.mp3", null)
        assertEquals("https://example.com/song.mp3", fakeController.lastUri)
    }

    @Test
    fun onPlay_calls_playerController_play() {
        bridge.onPlay()
        assertEquals("play", fakeController.lastAction)
    }

    @Test
    fun onPause_calls_playerController_pause() {
        bridge.onPause()
        assertEquals("pause", fakeController.lastAction)
    }

    @Test
    fun onStop_calls_playerController_stop() {
        bridge.onStop()
        assertEquals("stop", fakeController.lastAction)
    }

    @Test
    fun onSeek_converts_seconds_to_millis() {
        bridge.onSeek(30)
        assertEquals(30000L, fakeController.lastSeekMs)
    }

    @Test
    fun getTransportInfo_returns_playing_when_playing() {
        stateFlow.value = PlayerState(playbackState = PlaybackState.PLAYING)
        val info = bridge.onGetTransportInfo()
        assertEquals("PLAYING", info.transportState)
        assertEquals("OK", info.transportStatus)
    }

    @Test
    fun getTransportInfo_returns_paused_when_paused() {
        stateFlow.value = PlayerState(playbackState = PlaybackState.PAUSED)
        val info = bridge.onGetTransportInfo()
        assertEquals("PAUSED_PLAYBACK", info.transportState)
    }

    @Test
    fun getTransportInfo_returns_stopped_when_stopped() {
        stateFlow.value = PlayerState(playbackState = PlaybackState.STOPPED)
        val info = bridge.onGetTransportInfo()
        assertEquals("STOPPED", info.transportState)
    }

    @Test
    fun getTransportInfo_returns_transitioning_when_preparing() {
        stateFlow.value = PlayerState(playbackState = PlaybackState.PREPARING)
        val info = bridge.onGetTransportInfo()
        assertEquals("TRANSITIONING", info.transportState)
    }

    @Test
    fun getTransportInfo_returns_error_status_when_error() {
        stateFlow.value = PlayerState(playbackState = PlaybackState.ERROR, errorMessage = "fail")
        val info = bridge.onGetTransportInfo()
        assertEquals("ERROR", info.transportStatus)
    }

    @Test
    fun getPositionInfo_returns_correct_seconds() {
        stateFlow.value = PlayerState(positionMs = 45000L, durationMs = 180000L)
        val info = bridge.onGetPositionInfo()
        assertEquals(180L, info.trackDurationSeconds)
        assertEquals(45L, info.relTimeSeconds)
        assertEquals(45L, info.absTimeSeconds)
    }

    // -- 简单的 Fake PlayerController --
    private class FakePlayerController : PlayerController {
        var lastUri: String? = null
        var lastAction: String? = null
        var lastSeekMs: Long = -1L

        override fun setUri(uri: String) { lastUri = uri }
        override fun play() { lastAction = "play" }
        override fun pause() { lastAction = "pause" }
        override fun stop() { lastAction = "stop" }
        override fun seekTo(ms: Long) { lastSeekMs = ms }
        override fun next(nextUri: String) { lastAction = "next" }
        override fun release() { lastAction = "release" }
    }
}
