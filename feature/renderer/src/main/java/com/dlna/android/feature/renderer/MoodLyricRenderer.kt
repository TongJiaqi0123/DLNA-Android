package com.dlna.android.feature.renderer

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine
import kotlin.random.Random

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    return Color(
        red = start.red + (end.red - start.red) * fraction,
        green = start.green + (end.green - start.green) * fraction,
        blue = start.blue + (end.blue - start.blue) * fraction,
        alpha = start.alpha + (end.alpha - start.alpha) * fraction
    )
}

/**
 * 模式2：情绪歌词（MoodLyric）
 *
 * - 背景：深色渐变，颜色随情绪循环流动（舒缓→激昂→舒缓）
 * - 歌词白色带发光效果（shadow 模拟）
 * - 当前歌词行带呼吸动画（scale 1.0→1.02 循环，周期2s）
 * - 背景有缓慢流动的渐变色块
 */
@Composable
fun MoodLyricRenderer(
    currentLine: LyricLine?,
    @Suppress("UNUSED_PARAMETER") lineProgress: Float,
    prevLines: List<LyricLine>,
    nextLines: List<LyricLine>,
    modifier: Modifier = Modifier
) {
    // 呼吸动画：scale 1.0→1.02 循环，周期2s
    val infiniteTransition = rememberInfiniteTransition()
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            tween(1000, easing = EaseInOut),
            RepeatMode.Reverse
        )
    )

    // 发光透明度呼吸
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            tween(1000, easing = EaseInOut),
            RepeatMode.Reverse
        )
    )

    // 流动渐变偏移动画
    val gradientOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(8000, easing = LinearEasing),
            RepeatMode.Reverse
        )
    )

    // 4个颜色关键帧：calmStart → calmEnd → intenseStart → intenseEnd → calmStart
    val calmStart = Color(0xFF1A1A3E)
    val calmEnd = Color(0xFF2D1B69)
    val intenseStart = Color(0xFF3E1A1A)
    val intenseEnd = Color(0xFF692D1B)

    // 用 gradientOffset 驱动4段循环插值
    val cycleT = gradientOffset // 0→1
    val bgColorStart: Color
    val bgColorEnd: Color
    when {
        cycleT < 0.25f -> {
            val t = cycleT / 0.25f
            bgColorStart = lerpColor(calmStart, calmEnd, t)
            bgColorEnd = lerpColor(calmEnd, intenseStart, t)
        }
        cycleT < 0.5f -> {
            val t = (cycleT - 0.25f) / 0.25f
            bgColorStart = lerpColor(calmEnd, intenseStart, t)
            bgColorEnd = lerpColor(intenseStart, intenseEnd, t)
        }
        cycleT < 0.75f -> {
            val t = (cycleT - 0.5f) / 0.25f
            bgColorStart = lerpColor(intenseStart, intenseEnd, t)
            bgColorEnd = lerpColor(intenseEnd, calmStart, t)
        }
        else -> {
            val t = (cycleT - 0.75f) / 0.25f
            bgColorStart = lerpColor(intenseEnd, calmStart, t)
            bgColorEnd = lerpColor(calmStart, calmEnd, t)
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // 背景流动渐变色块
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawMoodGradient(bgColorStart, bgColorEnd, gradientOffset)
        }

        // 歌词内容
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            prevLines.lastOrNull()?.let { line ->
                Text(
                    text = line.text,
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
                Spacer(Modifier.height(8.dp))
            }

            currentLine?.let {
                // 单层歌词 + shadow 模拟发光
                Text(
                    text = it.text,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Visible,
                    style = androidx.compose.ui.text.TextStyle(
                        shadow = Shadow(
                            color = Color.White.copy(alpha = glowAlpha * 0.6f),
                            offset = Offset(0f, 0f),
                            blurRadius = 12f
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .graphicsLayer {
                            scaleX = breathScale
                            scaleY = breathScale
                        }
                )
            }

            nextLines.firstOrNull()?.let { line ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = line.text,
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
            }
        }
    }
}

private fun DrawScope.drawMoodGradient(startColor: Color, endColor: Color, offset: Float) {
    val width = size.width
    val height = size.height
    val offsetY = height * offset * 0.3f

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(startColor, endColor, startColor),
            start = Offset(0f, offsetY),
            end = Offset(width, height + offsetY)
        )
    )

    // 流动的渐变色块
    val random = Random(7)
    repeat(5) {
        val cx = random.nextFloat() * width
        val cy = random.nextFloat() * height + offsetY * 0.5f
        val radius = size.minDimension * 0.3f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(endColor.copy(alpha = 0.3f), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius
            ),
            radius = radius,
            center = Offset(cx, cy)
        )
    }
}
