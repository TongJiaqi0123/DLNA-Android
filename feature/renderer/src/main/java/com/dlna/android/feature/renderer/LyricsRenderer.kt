package com.dlna.android.feature.renderer

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.dlna.android.core.lyrics.LyricLine

/**
 * 歌词渲染器入口 Composable。
 */
@Composable
fun LyricsRenderer(
    lyrics: List<LyricLine>,
    currentTimeMs: Long,
    style: LyricsStyle,
    modifier: Modifier = Modifier,
    albumArtUrl: String? = null
) {
    val currentTime = currentTimeMs / 1000f

    val currentIndex = remember(lyrics, currentTime) {
        lyrics.indexOfLast { it.time <= currentTime }.let { if (it < 0) -1 else it }
    }

    val currentLine = currentIndex.takeIf { it >= 0 }?.let { lyrics[it] }

    val nextLine = remember(lyrics, currentIndex) {
        if (currentIndex >= 0 && currentIndex < lyrics.lastIndex) lyrics[currentIndex + 1] else null
    }

    val lineProgress = remember(currentLine, nextLine, currentTime) {
        if (currentLine != null && nextLine != null) {
            ((currentTime - currentLine.time) / (nextLine.time - currentLine.time)).coerceIn(0f, 1f)
        } else if (currentLine != null) 1f
        else 0f
    }

    val prevLines = remember(lyrics, currentIndex) {
        if (currentIndex < 0) emptyList()
        else lyrics.subList((currentIndex - 2).coerceAtLeast(0), currentIndex)
    }
    val nextLines = remember(lyrics, currentIndex) {
        if (currentIndex < 0) emptyList()
        else lyrics.subList(currentIndex + 1, (currentIndex + 3).coerceAtMost(lyrics.size))
    }

    when (style) {
        LyricsStyle.CLASSIC_FLOATING -> ClassicFloatingRenderer(
            currentLine = currentLine,
            lineProgress = lineProgress,
            prevLines = prevLines,
            nextLines = nextLines,
            modifier = modifier
        )
        LyricsStyle.MOOD_LYRIC -> MoodLyricRenderer(
            currentLine = currentLine,
            lineProgress = lineProgress,
            prevLines = prevLines,
            nextLines = nextLines,
            modifier = modifier
        )
        LyricsStyle.ALBUM_COVER -> AlbumCoverRenderer(
            currentLine = currentLine,
            lineProgress = lineProgress,
            prevLines = prevLines,
            nextLines = nextLines,
            albumArtUrl = albumArtUrl,
            modifier = modifier
        )
        LyricsStyle.KARAOKE -> KaraokeStyleRenderer(
            currentLine = currentLine,
            lineProgress = lineProgress,
            currentIndex = currentIndex,
            nextLines = nextLines,
            modifier = modifier
        )
        LyricsStyle.RIPPLES -> MorrorSceneRenderer(
            currentLine = currentLine,
            style = LyricsStyle.RIPPLES,
            modifier = modifier
        )
        LyricsStyle.FIREPLACE -> MorrorSceneRenderer(
            currentLine = currentLine,
            style = LyricsStyle.FIREPLACE,
            modifier = modifier
        )
        LyricsStyle.INK_GLASS -> InkGlassRenderer(
            currentLine = currentLine,
            lineProgress = lineProgress,
            modifier = modifier
        )
    }
}
