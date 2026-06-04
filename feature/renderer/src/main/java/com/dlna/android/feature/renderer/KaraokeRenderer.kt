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

@Composable
fun KaraokeRenderer(currentLine: LyricLine?, lineProgress: Float, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition()
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(1000, easing = EaseInOut), RepeatMode.Reverse)
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawParticles()
        currentLine?.let { line ->
            val text = line.text
            val charW = size.width / text.length.coerceAtLeast(1)
            val startX = (size.width - charW * text.length) / 2
            val centerY = size.height / 2

            text.forEachIndexed { index, char ->
                val isHighlighted = (index.toFloat() / text.length) <= lineProgress
                val color = if (isHighlighted) KaraokeHighlight else KaraokeNormal
                if (isHighlighted) {
                    drawCircle(KaraokeGlow, radius = 20f, center = Offset(startX + charW * index + charW / 2, centerY))
                }
                val tl = textMeasurer.measure(
                    char.toString(),
                    TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Bold, color = color)
                )
                drawText(tl, topLeft = Offset(
                    startX + charW * index + (charW - tl.size.width) / 2,
                    centerY - tl.size.height / 2
                ))
            }
        }
    }
}

