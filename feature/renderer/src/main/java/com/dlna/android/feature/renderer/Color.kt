package com.dlna.android.feature.renderer

import androidx.compose.ui.graphics.Color

// ---- 主题色 ----
val Primary = Color(0xFF00FFD4)       // 青绿色（主强调色）
val Secondary = Color(0xFF6C63FF)     // 紫色（辅助色）
val Background = Color(0xFF0A0A1E)    // 深蓝黑（页面背景）
val Surface = Color(0xFF1A1A2E)       // 深蓝灰（面板背景）
val OnPrimary = Color.Black           // 主色上的文字
val OnSecondary = Color.White         // 辅助色上的文字
val OnBackground = Color.White        // 背景上的文字
val OnSurface = Color.White           // 面板上的文字

// ---- 卡拉 OK 模式专用色 ----
val KaraokeHighlight = Color(0xFF00FFD4)  // 已唱过的歌词高亮色（青绿）
val KaraokeNormal = Color(0xFF666666)     // 未唱到的歌词颜色（灰色）
val KaraokeGlow = Color(0x4000FFD4)       // 歌词发光效果色（半透明青绿）

// ---- 淡入淡出模式专用色 ----
val FadeText = Color(0xFFFFFFFF)          // 歌词文本色（白色）

// ---- 预留的其他动画模式颜色 ----
val WaveText = Color(0xFF00BFFF)          // 波浪模式文本色
val TypewriterText = Color(0xFF32CD32)    // 打字机模式文本色
val BounceText = Color(0xFFFF69B4)        // 弹跳模式文本色
val FloatText = Color(0xFF87CEEB)         // 漂浮模式文本色
val GradientStart = Color(0xFFFF6B6B)     // 渐变起始色
val GradientEnd = Color(0xFF4ECDC4)       // 渐变结束色
val ParticleColor = Color(0x40FFFFFF)     // 背景粒子色（半透明白色）
