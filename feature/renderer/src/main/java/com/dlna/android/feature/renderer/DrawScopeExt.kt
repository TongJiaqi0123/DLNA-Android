package com.dlna.android.feature.renderer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.dlna.android.feature.renderer.ParticleColor
import kotlin.random.Random

/**
 * 在 Canvas 上绘制背景粒子效果。
 *
 * 使用固定种子（42）的随机数生成器，确保每次绘制的粒子位置一致，
 * 避免界面重绘时粒子闪烁跳动。
 *
 * 生成 50 个随机大小、随机透明度的白色半透明圆点，
 * 营造星空/气泡的背景氛围效果。
 */
fun DrawScope.drawParticles() {
    val random = Random(42)  // 固定种子保证粒子位置稳定
    repeat(50) {
        drawCircle(
            color = ParticleColor.copy(alpha = random.nextFloat() * 0.3f + 0.1f),  // 透明度 0.1~0.4
            radius = random.nextFloat() * 3 + 1,  // 半径 1~4 像素
            center = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
        )
    }
}
