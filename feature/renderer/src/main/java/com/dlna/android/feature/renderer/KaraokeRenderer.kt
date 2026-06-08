package com.dlna.android.feature.renderer

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.feature.renderer.*

/**
 * 卡拉 OK 风格歌词渲染器。
 *
 * 效果特点：
 * - 逐字高亮：歌词按字符逐一变色，模拟卡拉 OK 的逐字跟唱效果
 * - 发光效果：已高亮的字符背后有青绿色光晕
 * - 背景粒子：50 个随机分布的半透明圆点营造氛围
 * - 呼吸动画：光晕透明度在 0.3~0.8 之间周期性变化
 *
 * 实现原理：
 * 1. 在 Canvas 上绘制背景粒子
 * 2. 将歌词拆分为单个字符
 * 3. 根据 lineProgress 计算哪些字符应高亮
 * 4. 逐字符绘制，高亮字符额外绘制光晕圆
 *
 * @param currentLine  当前歌词行，null 时不显示
 * @param lineProgress 当前行的进度（0.0~1.0），决定高亮到第几个字符
 * @param modifier     Compose Modifier
 */
@Composable
fun KaraokeRenderer(currentLine: LyricLine?, lineProgress: Float, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()

    // 呼吸动画：光晕透明度周期性变化
    val infiniteTransition = rememberInfiniteTransition()
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(1000, easing = EaseInOut), RepeatMode.Reverse)
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        // 绘制背景粒子
        drawParticles()

        currentLine?.let { line ->
            val text = line.text
            // 计算每个字符的可用宽度（均匀分配）
            val charW = size.width / text.length.coerceAtLeast(1)
            // 居中起始 X 坐标
            val startX = (size.width - charW * text.length) / 2
            val centerY = size.height / 2

            // 逐字符绘制
            text.forEachIndexed { index, char ->
                // 判断当前字符是否应高亮
                val isHighlighted = (index.toFloat() / text.length) <= lineProgress
                val color = if (isHighlighted) KaraokeHighlight else KaraokeNormal

                // 高亮字符绘制发光圆
                if (isHighlighted) {
                    drawCircle(KaraokeGlow, radius = 20f, center = Offset(startX + charW * index + charW / 2, centerY))
                }

                // 测量并绘制单个字符
                val tl = textMeasurer.measure(
                    char.toString(),
                    TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Bold, color = color)
                )
                drawText(tl, topLeft = Offset(
                    startX + charW * index + (charW - tl.size.width) / 2,  // 水平居中
                    centerY - tl.size.height / 2                           // 垂直居中
                ))
            }
        }
    }
}
