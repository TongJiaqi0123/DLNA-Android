package com.dlna.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.dlna.android.core.player.PlayerController
import com.dlna.android.core.player.PlayerState
import com.dlna.android.player.ExoPlayerAdapter
import com.dlna.android.player.ExoPlayerController
import com.dlna.android.player.HandlerPositionScheduler
import com.dlna.android.service.DlnaReceiverService
import com.dlna.android.ui.screen.LyricsScreen
import com.dlna.android.ui.theme.DlnaAndroidTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private lateinit var playerController: ExoPlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化播放器
        val adapter = ExoPlayerAdapter(applicationContext)
        val scheduler = HandlerPositionScheduler()
        playerController = ExoPlayerController(adapter, scheduler)

        // 配置 DLNA 服务使用此播放器
        DlnaReceiverService.configure(playerController, playerController.state)

        setContent {
            DlnaAndroidTheme {
                val playerState by playerController.state.collectAsState()
                LyricsScreen(playerState = playerState)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::playerController.isInitialized) {
            playerController.release()
        }
    }
}
