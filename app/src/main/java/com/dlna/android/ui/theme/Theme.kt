package com.dlna.android.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** 暗色主题配色方案 */
private val DarkColorScheme = darkColorScheme(
    primary = Primary,          // 青绿色强调色
    background = Background,    // 深蓝黑背景
    surface = Surface,          // 深蓝灰面板
    onPrimary = Color.Black,    // 强调色上的文字颜色
    onBackground = Color.White, // 背景上的文字颜色
    onSurface = Color.White     // 面板上的文字颜色
)

/**
 * DLNA Android 应用主题。
 *
 * 全局暗色主题，配合深色背景营造沉浸式歌词显示效果。
 * 自动将状态栏颜色设为背景色，使用浅色状态栏图标。
 */
@Composable
fun DlnaAndroidTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // 状态栏颜色与背景色一致
            window.statusBarColor = Background.toArgb()
            // 使用浅色状态栏图标（白色），适配深色背景
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }
    MaterialTheme(colorScheme = DarkColorScheme, content = content)
}
