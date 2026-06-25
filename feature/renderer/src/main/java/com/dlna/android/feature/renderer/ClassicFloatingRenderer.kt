package com.dlna.android.feature.renderer

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine

/**
 * 模式1：悬浮透明歌词（Classic Floating）
 *
 * - 背景：纯黑 #000000
 * - 当前歌词行居中，白色 #FFFFFF 36sp Bold，上下各1行预览 18sp Regular alpha 0.35
 * - 切换动画：当前行淡出上移，新行从下方淡入（300ms）
 */
@Composable
fun ClassicFloatingRenderer(
    currentLine: LyricLine?,
    lineProgress: Float,
    prevLines: List<LyricLine>,
    nextLines: List<LyricLine>,
    modifier: Modifier = Modifier
) {
    // 淡入淡出动画
    val alpha by animateFloatAsState(
        targetValue = if (lineProgress < 0.1f) lineProgress * 10f
        else if (lineProgress > 0.9f) (1f - lineProgress) * 10f
        else 1f,
        animationSpec = tween(300)
    )

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            // 上方预览行（只取最近1行）
            prevLines.lastOrNull()?.let { line ->
                val previewFontSize = if (line.text.length > 15) 14.sp else 18.sp
                Text(
                    text = line.text,
                    color = Color.White.copy(alpha = 0.35f),
                    fontSize = previewFontSize,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
                Spacer(Modifier.height(8.dp))
            }

            // 当前行
            currentLine?.let {
                val currentFontSize = if (it.text.length > 20) 28.sp else 36.sp
                Text(
                    text = it.text,
                    color = Color.White.copy(alpha = alpha),
                    fontSize = currentFontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
            }

            // 下方预览行（只取最近1行）
            nextLines.firstOrNull()?.let { line ->
                Spacer(Modifier.height(8.dp))
                val previewFontSize = if (line.text.length > 15) 14.sp else 18.sp
                Text(
                    text = line.text,
                    color = Color.White.copy(alpha = 0.35f),
                    fontSize = previewFontSize,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
            }
        }
    }
}
