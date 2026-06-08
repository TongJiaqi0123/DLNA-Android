package com.android.cast.dlna.dmr.service

import org.fourthline.cling.support.model.TransportState
import org.junit.Assert.assertEquals
import org.junit.Test

class DlnaPositionTrackerTest {
    @Test
    fun selectPosition_keepsLastStablePositionWhenPlayerBrieflyReportsZero() {
        val tracker = DlnaPositionTracker()

        assertEquals("00:02:42", tracker.selectPosition(162_000, TransportState.PLAYING))
        assertEquals("00:02:42", tracker.selectPosition(0, TransportState.TRANSITIONING))
        assertEquals("00:02:42", tracker.selectPosition(0, TransportState.PLAYING))
    }

    @Test
    fun reset_allowsNewMediaToStartFromZero() {
        val tracker = DlnaPositionTracker()

        tracker.selectPosition(162_000, TransportState.PLAYING)
        tracker.reset()

        assertEquals("00:00:00", tracker.selectPosition(0, TransportState.PLAYING))
    }
}
