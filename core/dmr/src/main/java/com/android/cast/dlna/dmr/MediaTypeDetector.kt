package com.android.cast.dlna.dmr

import java.util.Locale

enum class MediaType(val wireValue: String) {
    AUDIO("audio"),
    VIDEO("video"),
    UNKNOWN("unknown");

    companion object {
        fun fromWireValue(value: String?): MediaType =
            entries.firstOrNull { it.wireValue == value } ?: UNKNOWN
    }
}

object MediaTypeDetector {
    private val videoExtensions = setOf("mp4", "mkv", "webm", "m3u8", "mov", "avi")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg")

    fun detect(uri: String, metadata: String?): MediaType {
        val metadataText = metadata.orEmpty().lowercase(Locale.US)
        return when {
            metadataText.contains("object.item.videoitem") -> MediaType.VIDEO
            metadataText.contains("video/") -> MediaType.VIDEO
            metadataText.contains("application/x-mpegurl") -> MediaType.VIDEO
            metadataText.contains("vnd.apple.mpegurl") -> MediaType.VIDEO
            metadataText.contains("object.item.audioitem") -> MediaType.AUDIO
            metadataText.contains("audio/") -> MediaType.AUDIO
            else -> detectFromUri(uri)
        }
    }

    private fun detectFromUri(uri: String): MediaType {
        val normalized = uri.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val extension = normalized.substringAfterLast('.', missingDelimiterValue = "")
        return when {
            extension in videoExtensions -> MediaType.VIDEO
            extension in audioExtensions -> MediaType.AUDIO
            else -> MediaType.UNKNOWN
        }
    }
}
