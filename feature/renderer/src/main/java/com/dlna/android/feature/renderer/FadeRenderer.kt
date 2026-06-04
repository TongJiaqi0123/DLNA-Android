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

@Composable
fun FadeRenderer(currentLine: LyricLine?, lineProgress: Float, modifier: Modifier = Modifier) {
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

