package com.dlna.android.feature.renderer

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.dlna.android.core.lyrics.LyricLine


@Composable
fun LyricsRenderer(
    lyrics: List<LyricLine>,
    currentTimeMs: Long,
    animationStyle: AnimationStyle,
    modifier: Modifier = Modifier
) {
    val currentTime = currentTimeMs / 1000f
    val currentLine = remember(lyrics, currentTime) { lyrics.lastOrNull { it.time <= currentTime } }
    val nextLine = remember(lyrics, currentTime) { lyrics.firstOrNull { it.time > currentTime } }
    val lineProgress = remember(currentLine, nextLine, currentTime) {
        if (currentLine != null && nextLine != null) {
            ((currentTime - currentLine.time) / (nextLine.time - currentLine.time)).coerceIn(0f, 1f)
        } else 0f
    }

    when (animationStyle) {
        AnimationStyle.KARAOKE -> KaraokeRenderer(currentLine, lineProgress, modifier)
        AnimationStyle.FADE -> FadeRenderer(currentLine, lineProgress, modifier)
    }
}

