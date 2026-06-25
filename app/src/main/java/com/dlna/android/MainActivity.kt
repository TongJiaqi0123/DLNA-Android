package com.dlna.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.android.cast.dlna.dmr.DLNARendererService
import com.dlna.android.ui.theme.DlnaAndroidTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 应用主 Activity。
 *
 * 职责：
 * 1. 启动 DLNA 渲染器服务（[DLNARendererService]），使设备可被局域网中的 DLNA 控制点发现
 * 2. 显示当前日期和时间（无投屏任务时的待机界面）
 *
 * 注意：此 Activity 不负责实际的播放界面。当 DLNA 控制点发送播放指令时，
 * [DLNARendererService] 会通过 startActivity 启动 [PlayerRendererActivity] 来展示播放界面。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        DLNARendererService.startService(this)

        setContent {
            DlnaAndroidTheme {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A1E)),
                    contentAlignment = Alignment.Center
                ) {
                    val currentTime by produceState(initialValue = Calendar.getInstance()) {
                        while (true) {
                            value = Calendar.getInstance()
                            delay(1000)
                        }
                    }
                    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd EEEE", Locale.getDefault()) }

                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val minDim = if (maxWidth < maxHeight) maxWidth else maxHeight
                        val timeFontSize = (minDim.value * 0.45f).sp
                        val dateFontSize = (minDim.value * 0.07f).sp
                        val gap = (minDim.value * 0.06f).dp

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = timeFormat.format(currentTime.time),
                                color = Color.White,
                                fontSize = timeFontSize,
                                letterSpacing = (minDim.value * 0.04f).sp
                            )
                            Spacer(Modifier.height(gap))
                            Text(
                                text = dateFormat.format(currentTime.time),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = dateFontSize
                            )
                        }
                    }
                }
            }
        }
    }
}
