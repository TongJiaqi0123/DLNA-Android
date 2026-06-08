package com.dlna.android.feature.renderer

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.dlna.android.core.lyrics.LyricLine

/**
 * 歌词渲染器入口 Composable。
 *
 * 根据当前播放时间定位到对应的歌词行，计算行内进度（0~1），
 * 然后委托给具体的动画渲染器（[KaraokeRenderer] 或 [FadeRenderer]）。
 *
 * @param lyrics          完整的歌词列表（已按时间排序）
 * @param currentTimeMs   当前播放位置（毫秒）
 * @param animationStyle  动画风格（卡拉OK / 淡入淡出）
 * @param modifier        Compose Modifier
 */
@Composable
fun LyricsRenderer(
    lyrics: List<LyricLine>,
    currentTimeMs: Long,
    animationStyle: AnimationStyle,
    modifier: Modifier = Modifier
) {
    // 将毫秒转为秒（歌词的时间单位是秒）
    val currentTime = currentTimeMs / 1000f

    // 找到当前应显示的歌词行（最后一条 time <= 当前时间的行）
    val currentLine = remember(lyrics, currentTime) { lyrics.lastOrNull { it.time <= currentTime } }

    // 找到下一行歌词（第一条 time > 当前时间的行）
    val nextLine = remember(lyrics, currentTime) { lyrics.firstOrNull { it.time > currentTime } }

    // 计算当前行的进度（0.0 ~ 1.0）
    // 例如：当前行在 10s，下一行在 15s，当前时间 12.5s → progress = 0.5
    val lineProgress = remember(currentLine, nextLine, currentTime) {
        if (currentLine != null && nextLine != null) {
            ((currentTime - currentLine.time) / (nextLine.time - currentLine.time)).coerceIn(0f, 1f)
        } else 0f
    }

    // 根据动画风格分发到具体的渲染器
    when (animationStyle) {
        AnimationStyle.KARAOKE -> KaraokeRenderer(currentLine, lineProgress, modifier)
        AnimationStyle.FADE -> FadeRenderer(currentLine, lineProgress, modifier)
    }
}
