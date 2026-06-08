package com.android.cast.dlna.dmr.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.android.cast.dlna.dmr.RenderControl
import com.android.cast.dlna.dmr.RenderState
import org.fourthline.cling.model.types.UnsignedIntegerFourBytes
import org.fourthline.cling.support.model.TransportState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AVTransportSyncTest {
    @Test
    fun serviceGetTransportInfo_usesControllerProtocolState() {
        val controller = AVTransportController(testContext())
        val service = AVTransportServiceImpl(controller)

        controller.play("1")

        val info = service.getTransportInfo(UnsignedIntegerFourBytes(0))

        assertEquals(TransportState.PLAYING, info.currentTransportState)
    }

    @Test
    fun markPlaybackEnded_locksPositionAtDurationAndStopsTransport() {
        val controller = AVTransportController(testContext())
        controller.mediaControl = FakeRenderControl(currentPosition = 0, duration = 0)

        controller.markPlaybackEnded("00:03:40")

        assertEquals(TransportState.STOPPED, controller.transportInfo.currentTransportState)
        assertEquals("00:03:40", controller.positionInfo.relTime)
        assertEquals("00:03:40", controller.positionInfo.trackDuration)
    }

    @Test
    fun markPlaybackEnded_keepsFinalDurationAfterPlayerUnbinds() {
        val controller = AVTransportController(testContext())
        controller.setAVTransportURI("https://example.com/song.mp3", """<res duration="00:04:15" />""")
        controller.mediaControl = FakeRenderControl()

        controller.markPlaybackEnded("00:04:15")
        controller.mediaControl = null

        assertEquals(TransportState.STOPPED, controller.transportInfo.currentTransportState)
        assertEquals("00:04:15", controller.positionInfo.relTime)
        assertEquals("00:04:15", controller.positionInfo.trackDuration)
    }

    @Test
    fun next_withPreloadedUriUpdatesProtocolAndDrivesBoundPlayer() {
        val controller = AVTransportController(testContext())
        val renderControl = FakeRenderControl()
        controller.mediaControl = renderControl
        controller.setNextAVTransportURI("https://example.com/next.mp3", "<meta duration=\"00:01:05\" />")

        controller.next()

        assertEquals("https://example.com/next.mp3", controller.mediaInfo.currentURI)
        assertEquals("https://example.com/next.mp3", renderControl.lastSetUri)
    }

    @Test
    fun next_clearsPreloadedUriAfterSwitchingTracks() {
        val controller = AVTransportController(testContext())
        controller.setAVTransportURI("https://example.com/current.mp3", """<res duration="00:03:00" />""")
        controller.setNextAVTransportURI("https://example.com/next.mp3", """<res duration="00:02:00" />""")

        controller.next()

        assertEquals("", controller.mediaInfo.nextURI)
        assertEquals("", controller.mediaInfo.nextURIMetaData)
    }

    @Test
    fun next_preservesPausedStateWhenSwitchingFromPausedTrack() {
        val controller = AVTransportController(testContext())
        val renderControl = FakeRenderControl()
        controller.mediaControl = renderControl
        controller.setAVTransportURI("https://example.com/current.mp3", """<res duration="00:03:00" />""")
        controller.play("1")
        controller.handlePauseFromService()
        controller.setNextAVTransportURI("https://example.com/next.mp3", """<res duration="00:02:00" />""")

        controller.next()

        assertEquals(TransportState.PAUSED_PLAYBACK, controller.transportInfo.currentTransportState)
        assertEquals("https://example.com/next.mp3", renderControl.lastSetUri)
    }

    @Test
    fun stop_clearsUriAndPositionToNoMediaSnapshot() {
        val controller = AVTransportController(testContext())
        controller.setAVTransportURI("https://example.com/song.mp3", """<res duration="00:02:58" />""")
        controller.play("1")
        controller.updatePosition("00:00:20", "00:02:58")

        controller.stop()

        assertEquals(TransportState.STOPPED, controller.transportInfo.currentTransportState)
        assertEquals("", controller.mediaInfo.currentURI)
        assertEquals("00:00:00", controller.positionInfo.relTime)
        assertEquals("00:00:00", controller.positionInfo.trackDuration)
    }

    @Test
    fun setAVTransportURI_resetsPositionAndUsesMetadataDuration() {
        val controller = AVTransportController(testContext())
        controller.updatePosition("00:01:35", "00:03:23")

        controller.setAVTransportURI("https://example.com/new.mp3", """<res duration="00:02:58.000" />""")

        assertEquals("https://example.com/new.mp3", controller.mediaInfo.currentURI)
        assertEquals("00:02:58", controller.positionInfo.trackDuration)
        assertEquals("00:00:00", controller.positionInfo.relTime)
        assertEquals(TransportState.STOPPED, controller.transportInfo.currentTransportState)
    }

    @Test
    fun positionUpdatesAfterManualTrackChangeStartFromNewTrack() {
        val controller = AVTransportController(testContext())
        controller.setAVTransportURI("https://example.com/old.mp3", """<res duration="00:03:23" />""")
        controller.play("1")
        controller.updatePosition("00:01:35", "00:03:23")

        controller.setAVTransportURI("https://example.com/new.mp3", """<res duration="00:02:58" />""")
        controller.play("1")
        controller.updatePosition("00:00:10", "00:02:58")

        assertEquals("https://example.com/new.mp3", controller.positionInfo.trackURI)
        assertEquals("00:02:58", controller.positionInfo.trackDuration)
        assertEquals("00:00:10", controller.positionInfo.relTime)
        assertEquals(TransportState.PLAYING, controller.transportInfo.currentTransportState)
    }

    @Test
    fun pauseAndResumeKeepCachedProgressStableThenContinue() {
        val controller = AVTransportController(testContext())
        controller.setAVTransportURI("https://example.com/song.mp3", """<res duration="00:02:58" />""")
        controller.play("1")
        controller.updatePosition("00:00:39", "00:02:58")

        controller.handlePauseFromService()
        controller.updatePosition("00:00:39", "00:02:58")

        assertEquals(TransportState.PAUSED_PLAYBACK, controller.transportInfo.currentTransportState)
        assertEquals("00:00:39", controller.positionInfo.relTime)

        controller.play("1")
        controller.updatePosition("00:00:43", "00:02:58")

        assertEquals(TransportState.PLAYING, controller.transportInfo.currentTransportState)
        assertEquals("00:00:43", controller.positionInfo.relTime)
    }

    private fun testContext(): Context = ApplicationProvider.getApplicationContext()

    private class FakeRenderControl(
        override var currentPosition: Long = 0,
        override var duration: Long = 0,
    ) : RenderControl {
        var lastSetUri: String? = null
        var lastAction: String? = null

        override fun setUri(uri: String) {
            lastSetUri = uri
        }

        override fun play(speed: Double?) {
            lastAction = "play"
        }

        override fun pause() {
            lastAction = "pause"
        }

        override fun seek(millSeconds: Long) {
            currentPosition = millSeconds
        }

        override fun stop() {
            lastAction = "stop"
        }

        override fun getState(): RenderState = RenderState.IDLE
    }
}
