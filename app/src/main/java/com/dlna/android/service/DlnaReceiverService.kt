package com.dlna.android.service

import com.android.cast.dlna.dmr.DLNARendererService
import com.dlna.android.core.player.PlayerController
import kotlinx.coroutines.flow.StateFlow
import com.dlna.android.core.player.PlayerState

/**
 * 应用自定义的 DLNA 接收端服务。
 *
 * 继承 DLNA-Cast 的 DLNARendererService，在 onBind 时自动绑定
 * ExoPlayerRenderControl，使 DLNA 投屏指令能驱动 ExoPlayer 播放。
 */
class DlnaReceiverService : DLNARendererService() {

    companion object {
        private var pendingPlayerController: PlayerController? = null
        private var pendingStateFlow: StateFlow<PlayerState>? = null

        /**
         * 在服务启动前设置播放器引用。
         * 必须在 startService 之前调用。
         */
        fun configure(playerController: PlayerController, stateFlow: StateFlow<PlayerState>) {
            pendingPlayerController = playerController
            pendingStateFlow = stateFlow
        }
    }

    override fun onCreate() {
        super.onCreate()
        // 绑定真实播放器
        val controller = pendingPlayerController
        val flow = pendingStateFlow
        if (controller != null && flow != null) {
            val renderControl = ExoPlayerRenderControl(controller, flow)
            bindRealPlayer(renderControl)
        }
    }

    override fun onDestroy() {
        bindRealPlayer(null)
        super.onDestroy()
    }
}
