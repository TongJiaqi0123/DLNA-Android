package com.dlna.android.feature.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine

/**
 * 卡拉OK风格歌词渲染器 —— 左右交替唱。
 *
 * - 背景：深蓝黑 #0A0A1E
 * - 奇数句（第1、3、5…）在左侧唱，偶数句（第2、4、6…）在右侧唱
 * - 正在唱的一侧：逐字渐进填充高亮
 * - 另一侧：下一句等待预览（灰色）
 * - 切换时自动交换左右
 */
@Composable
fun KaraokeStyleRenderer(
    currentLine: LyricLine?,
    lineProgress: Float,
    currentIndex: Int,
    nextLines: List<LyricLine>,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val nextLine = nextLines.firstOrNull()

    // 偶数 index（第1、3、5句）→ 左侧唱；奇数 index（第2、4、6句）→ 右侧唱
    val isLeftSinging = currentIndex % 2 == 0

    Column(
        modifier = modifier.background(Color(0xFF0A0A1E)),
        verticalArrangement = Arrangement.Center
    ) {
        // ---- 左侧行（垂直居中） ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(start = 24.dp, end = 24.dp)
        ) {
            if (isLeftSinging && currentLine != null && currentLine.text.isNotEmpty()) {
                KaraokeText(
                    text = currentLine.text,
                    lineProgress = lineProgress,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!isLeftSinging && nextLine != null && nextLine.text.isNotEmpty()) {
                WaitingText(
                    text = nextLine.text,
                    textMeasurer = textMeasurer,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // ---- 右侧行（垂直居中） ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(start = 24.dp, end = 24.dp)
        ) {
            if (!isLeftSinging && currentLine != null && currentLine.text.isNotEmpty()) {
                KaraokeText(
                    text = currentLine.text,
                    lineProgress = lineProgress,
                    textMeasurer = textMeasurer,
                    isRightAligned = true,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isLeftSinging && nextLine != null && nextLine.text.isNotEmpty()) {
                WaitingText(
                    text = nextLine.text,
                    textMeasurer = textMeasurer,
                    isRightAligned = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * 卡拉OK逐字填充文字
 */
@Composable
private fun KaraokeText(
    text: String,
    lineProgress: Float,
    textMeasurer: TextMeasurer,
    isRightAligned: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val textStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
        val highlightColor = Color(0xFF00FFD4)
        val normalColor = Color.White.copy(alpha = 0.6f)

        val charWidths = text.map { char ->
            textMeasurer.measure(char.toString(), textStyle).size.width
        }
        val totalWidth = charWidths.sum()
        val startX = if (isRightAligned) (size.width - totalWidth).coerceAtLeast(0f) else 0f

        val charProgress = lineProgress * text.length
        val fullHighlightIndex = charProgress.toInt()

        val charOffsets = mutableListOf<Float>()
        var offsetX = startX
        for (w in charWidths) {
            charOffsets.add(offsetX)
            offsetX += w
        }

        // 未高亮底层
        text.forEachIndexed { index, char ->
            val tl = textMeasurer.measure(char.toString(), textStyle.copy(color = normalColor))
            val charY = (size.height - tl.size.height) / 2
            drawText(tl, topLeft = Offset(charOffsets[index], charY))
        }

        // 高亮逐字覆盖
        text.forEachIndexed { index, char ->
            val charW = charWidths[index]
            val charX = charOffsets[index]
            when {
                index < fullHighlightIndex -> {
                    val tl = textMeasurer.measure(char.toString(), textStyle.copy(color = highlightColor))
                    val charY = (size.height - tl.size.height) / 2
                    drawText(tl, topLeft = Offset(charX, charY))
                }
                index == fullHighlightIndex -> {
                    val fraction = charProgress - fullHighlightIndex
                    val clipWidth = fraction * charW
                    if (clipWidth > 0f) {
                        val tl = textMeasurer.measure(char.toString(), textStyle.copy(color = highlightColor))
                        val charY = (size.height - tl.size.height) / 2
                        drawContext.canvas.save()
                        drawContext.canvas.clipRect(charX, 0f, charX + clipWidth, size.height)
                        drawText(tl, topLeft = Offset(charX, charY))
                        drawContext.canvas.restore()
                    }
                }
            }
        }
    }
}

/**
 * 等待状态灰色文字
 */
@Composable
private fun WaitingText(
    text: String,
    textMeasurer: TextMeasurer,
    isRightAligned: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val textStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium)
        val previewColor = Color.White.copy(alpha = 0.2f)

        val tl = textMeasurer.measure(text, textStyle.copy(color = previewColor))
        val textX = if (isRightAligned) (size.width - tl.size.width).coerceAtLeast(0f) else 0f
        val textY = (size.height - tl.size.height) / 2
        drawText(tl, topLeft = Offset(textX, textY))
    }
}
