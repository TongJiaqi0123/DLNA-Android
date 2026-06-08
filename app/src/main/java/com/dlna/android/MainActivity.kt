package com.dlna.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.cast.dlna.dmr.DLNARendererService
import com.dlna.android.ui.theme.DlnaAndroidTheme

/**
 * 应用主 Activity。
 *
 * 职责：
 * 1. 启动 DLNA 渲染器服务（[DLNARendererService]），使设备可被局域网中的 DLNA 控制点发现
 * 2. 显示等待连接的提示界面
 *
 * 注意：此 Activity 不负责实际的播放界面。当 DLNA 控制点发送播放指令时，
 * [DLNARendererService] 会通过 startActivity 启动 [PlayerRendererActivity] 来展示播放界面。
 * 本 Activity 只是应用的入口，显示"等待投送"的提示。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 启动 DLNA 渲染器服务，使设备在局域网中广播为 MediaRenderer
        DLNARendererService.startService(this)

        setContent {
            DlnaAndroidTheme {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("等待连接", color = Color.White.copy(alpha = 0.6f), fontSize = 48.sp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "请在音乐 App 中选择投送到此设备",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 24.sp
                        )
                    }
                }
            }
        }
    }
}
