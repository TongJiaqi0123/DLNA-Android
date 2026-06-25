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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine
import kotlin.math.sin
import kotlin.random.Random

/**
 * 水墨琉璃风格歌词渲染器。
 *
 * - 背景：浅色半透明渐变，如宣纸/琉璃质感
 * - 歌词：墨色大字，带微弱呼吸缩放
 * - 装饰：缓慢流动的淡墨水渍圆斑
 */
@Composable
fun InkGlassRenderer(
    currentLine: LyricLine?,
    @Suppress("UNUSED_PARAMETER") lineProgress: Float,
    modifier: Modifier = Modifier
) {
    // 呼吸缩放
    val infiniteTransition = rememberInfiniteTransition()
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.015f,
        animationSpec = infiniteRepeatable(
            tween(2000, easing = EaseInOut),
            RepeatMode.Reverse
        )
    )

    // 流动偏移
    val flowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(12000, easing = LinearEasing),
            RepeatMode.Reverse
        )
    )

    // 墨渍装饰位置（固定随机）
    val inkSpots = remember {
        mutableListOf<Triple<Float, Float, Float>>().apply {
            for (i in 0 until 6) {
                add(Triple(
                    Random.nextFloat(),
                    Random.nextFloat(),
                    0.08f + Random.nextFloat() * 0.12f
                ))
            }
        }
    }

    val currentText = currentLine?.text ?: ""
    val currentFontSize = when {
        currentText.length <= 8 -> 36.sp
        currentText.length <= 15 -> 32.sp
        currentText.length <= 20 -> 26.sp
        else -> 22.sp
    }

    Box(
        modifier = modifier.background(Color(0xFFF5F0E8)),
        contentAlignment = Alignment.Center
    ) {
        // 浅色渐变背景 + 流动墨渍
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 宣纸底色渐变
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFF5F0E8),
                        Color(0xFFEDE5D8),
                        Color(0xFFF0EAE0)
                    ),
                    start = Offset(0f, size.height * flowOffset * 0.2f),
                    end = Offset(size.width, size.height * (1f - flowOffset * 0.2f))
                )
            )

            // 淡墨水渍
            for ((fx, fy, fr) in inkSpots) {
                val cx = fx * size.width + size.width * 0.05f * sin(flowOffset * 2 * Math.PI).toFloat()
                val cy = fy * size.height + size.height * 0.03f * sin(flowOffset * 1.5 * Math.PI + fx * 3).toFloat()
                val radius = size.minDimension * fr
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8B7355).copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }
        }

        // 歌词文字
        if (currentText.isNotEmpty()) {
            Text(
                text = currentText,
                color = Color(0xFF2C2C2C),
                fontSize = currentFontSize,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Visible,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .graphicsLayer {
                        scaleX = breathScale
                        scaleY = breathScale
                    }
            )
        }
    }
}
