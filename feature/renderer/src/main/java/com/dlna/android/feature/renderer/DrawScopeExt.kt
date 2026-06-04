package com.dlna.android.feature.renderer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.dlna.android.feature.renderer.ParticleColor
import kotlin.random.Random

fun DrawScope.drawParticles() {
    val random = Random(42)
    repeat(50) {
        drawCircle(
            color = ParticleColor.copy(alpha = random.nextFloat() * 0.3f + 0.1f),
            radius = random.nextFloat() * 3 + 1,
            center = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
        )
    }
}

