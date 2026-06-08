package com.android.cast.dlna.dmr

import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionManagerProtocolInfoTest {
    @Test
    fun supportedSinkProtocolInfo_advertisesCommonAudioFormats() {
        val sinkProtocolInfo = DLNARendererService.supportedSinkProtocolInfo().toString()

        assertTrue(sinkProtocolInfo.contains("http-get:*:audio/mpeg:"))
        assertTrue(sinkProtocolInfo.contains("http-get:*:audio/mp4:"))
        assertTrue(sinkProtocolInfo.contains("http-get:*:audio/flac:"))
    }

    @Test
    fun defaultConnectionInfo_reportsUsableInputConnection() {
        val connectionInfo = DLNARendererService.defaultConnectionInfo()

        assertTrue(connectionInfo.connectionStatus.toString() == "Unknown")
        assertTrue(connectionInfo.avTransportID == 0)
    }

    @Test
    fun connectionManager_doesNotAdvertiseActiveConnectionByDefault() {
        val connectionManager = DLNARendererService.createConnectionManagerService()

        assertTrue(connectionManager.currentConnectionIDs.isEmpty())
        assertTrue(connectionManager.getCurrentConnectionInfo(0).connectionStatus.toString() == "Unknown")
    }
}
