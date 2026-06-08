package com.dlna.android.feature.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.feature.renderer.FadeText

/**
 * 淡入淡出风格歌词渲染器。
 *
 * 效果特点：
 * - 整行歌词渐显渐隐，不在逐字级别做动画
 * - 行首 10% 进度内：从透明渐变到不透明（淡入）
 * - 行中 10%~90%：保持完全不透明
 * - 行尾 10% 进度内：从不透明渐变到透明（淡出）
 *
 * 动画使用 Compose 的 animateFloatAsState 实现 300ms 的平滑过渡。
 *
 * @param currentLine  当前歌词行，null 时不显示
 * @param lineProgress 当前行的进度（0.0~1.0）
 * @param modifier     Compose Modifier
 */
@Composable
fun FadeRenderer(currentLine: LyricLine?, lineProgress: Float, modifier: Modifier = Modifier) {
    // 根据进度计算透明度：首尾渐变，中间保持
    val alpha by animateFloatAsState(
        targetValue = if (lineProgress < 0.1f) lineProgress * 10f else if (lineProgress > 0.9f) (1f - lineProgress) * 10f else 1f,
        animationSpec = tween(300)
    )
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        currentLine?.let {
            Text(it.text, color = FadeText.copy(alpha = alpha), fontSize = 64.sp, fontWeight = FontWeight.Bold)
        }
    }
}
