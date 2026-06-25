package com.dlna.android.service

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import android.widget.FrameLayout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.android.cast.dlna.dmr.BaseRendererActivity
import com.android.cast.dlna.dmr.CastAction
import com.android.cast.dlna.dmr.RenderControl
import com.android.cast.dlna.dmr.RenderState
import java.io.File
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * DLNA 视频播放渲染器 Activity。
 *
 * 当 DLNA 控制点推送视频媒体时，由 [DLNARendererService] 通过 startActivity 启动。
 * 纯全屏视频播放，无控制栏，进度由发送端通过 DLNA 协议控制。
 *
 * 职责：
 * 1. 全屏视频播放（SurfaceView + ExoPlayer）
 * 2. DLNA 协议桥接（RenderControl 接口）
 * 3. 状态同步（进度/状态通知给控制点）
 * 4. 超时保护（Watchdog 检测控制点断开）
 */
class VideoRendererActivity : BaseRendererActivity() {

    private lateinit var exoPlayer: ExoPlayer
    private lateinit var surfaceView: SurfaceView

    private var renderState: RenderState = RenderState.IDLE
        set(value) {
            if (field != value) {
                field = value
                if (suppressNextStateNotification) {
                    suppressNextStateNotification = false
                } else {
                    rendererService?.notifyAvTransportLastChange(field)
                }
            }
        }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var lastCommandTime = System.currentTimeMillis()
    private var finishAfterEndedRunnable: Runnable? = null
    private var suppressNextStateNotification = false
    private var currentUri: String? = null
    private var currentMetadata: String? = null
    private var lastNotifiedPositionSecond = -1L
    private var retryCount = 0
    private val maxRetryCount = 2

    private val progressRunnable = object : Runnable {
        override fun run() {
            if (::exoPlayer.isInitialized) {
                val positionMs = exoPlayer.currentPosition
                val duration = exoPlayer.duration.let { if (it == C.TIME_UNSET) 0L else it }
                if (exoPlayer.isPlaying && duration > 0) {
                    val positionSecond = positionMs / 1000
                    if (positionSecond != lastNotifiedPositionSecond) {
                        lastNotifiedPositionSecond = positionSecond
                        rendererService?.notifyAvTransportPositionLastChange(
                            formatDlnaTime(positionMs),
                            formatDlnaTime(duration)
                        )
                    }
                }
                if (exoPlayer.isPlaying) lastCommandTime = System.currentTimeMillis()
            }
            mainHandler.postDelayed(this, 200)
        }
    }

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            val elapsed = System.currentTimeMillis() - lastCommandTime
            if (elapsed > 30_000 && exoPlayer.isPlaying) {
                exoPlayer.stop()
                renderState = RenderState.STOPPED
                finish()
            } else {
                mainHandler.postDelayed(this, 5_000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        surfaceView = SurfaceView(this)
        setContentView(FrameLayout(this).apply {
            addView(surfaceView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        })

        exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(DefaultDataSource.Factory(this))
            )
            .build()
        exoPlayer.setVideoSurfaceView(surfaceView)

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                if (playing) {
                    renderState = RenderState.PLAYING
                    lastCommandTime = System.currentTimeMillis()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> {
                        if (renderState == RenderState.PREPARING) {
                            renderState = RenderState.PLAYING
                        }
                        mainHandler.post(progressRunnable)
                    }
                    Player.STATE_ENDED -> {
                        val dur = formatDlnaTime(exoPlayer.duration.let { if (it == C.TIME_UNSET) 0L else it })
                        rendererService?.markPlaybackEndedAndNotify(dur)
                        renderState = RenderState.STOPPED
                        mainHandler.removeCallbacks(progressRunnable)
                        scheduleFinishAfterEnded()
                    }
                    Player.STATE_BUFFERING -> {
                        if (renderState != RenderState.PAUSED) {
                            renderState = RenderState.PREPARING
                        }
                    }
                    Player.STATE_IDLE -> {}
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (retryCount < maxRetryCount && currentUri != null) {
                    retryCount++
                    // 网络瞬断等临时错误，自动重试
                    mainHandler.postDelayed({
                        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(currentUri)))
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                    }, 1000)
                } else {
                    renderState = RenderState.ERROR
                    rendererService?.notifyAvTransportLastChange(RenderState.ERROR)
                    mainHandler.removeCallbacks(progressRunnable)
                }
            }
        })

        handleCastAction(intent)
        mainHandler.postDelayed(watchdogRunnable, 5_000)
    }

    override fun onServiceConnected() {
        rendererService?.bindRealPlayer(VideoExoPlayerRenderControl(exoPlayer))
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        handleCastAction(newIntent)
    }

    private fun handleCastAction(intent: Intent?) {
        val action = intent?.getParcelableExtra<CastAction>("extra.castAction") ?: return
        action.currentURI?.let { uri ->
            cancelFinishAfterEnded()
            lastNotifiedPositionSecond = -1L
            retryCount = 0
            currentUri = uri
            currentMetadata = action.currentURIMetaData
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            renderState = RenderState.PREPARING
            lastCommandTime = System.currentTimeMillis()
        }
    }

    private fun scheduleFinishAfterEnded() {
        cancelFinishAfterEnded()
        finishAfterEndedRunnable = Runnable { finish() }
        mainHandler.postDelayed(finishAfterEndedRunnable!!, 2000)
    }

    private fun cancelFinishAfterEnded() {
        finishAfterEndedRunnable?.let { mainHandler.removeCallbacks(it) }
        finishAfterEndedRunnable = null
    }

    private fun formatDlnaTime(ms: Long): String {
        val totalSeconds = ms / 1000
        return "%02d:%02d:%02d".format(totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60)
    }

    private fun trace(action: String, message: String) {
        try {
            File(getExternalFilesDir(null), "dlna_trace.txt")
                .appendText("${System.currentTimeMillis()}|video.$action|$message\n")
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(progressRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        cancelFinishAfterEnded()
        renderState = RenderState.STOPPED
        exoPlayer.release()
        super.onDestroy()
    }

    private inner class VideoExoPlayerRenderControl(private val player: ExoPlayer) : RenderControl {
        override val currentPosition: Long get() = player.currentPosition
        override val duration: Long get() = player.duration.let { if (it == C.TIME_UNSET) 0L else it }

        override fun setUri(uri: String) {
            mainHandler.post {
                cancelFinishAfterEnded()
                lastNotifiedPositionSecond = -1L
                lastCommandTime = System.currentTimeMillis()
                renderState = RenderState.PREPARING
                player.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                player.prepare()
                player.playWhenReady = true
            }
        }

        override fun play(speed: Double?) {
            mainHandler.post {
                lastCommandTime = System.currentTimeMillis()
                suppressNextStateNotification = true
                renderState = RenderState.PLAYING
                player.playWhenReady = true
                notifyPlaybackPositionAfterControlAction()
            }
        }

        override fun pause() {
            mainHandler.post {
                lastCommandTime = System.currentTimeMillis()
                player.playWhenReady = false
                suppressNextStateNotification = true
                renderState = RenderState.PAUSED
                notifyPlaybackPositionAfterControlAction()
            }
        }

        override fun seek(millSeconds: Long) {
            mainHandler.post { player.seekTo(millSeconds) }
        }

        override fun stop() {
            mainHandler.post {
                try { player.stop() } catch (e: Exception) {}
                renderState = RenderState.STOPPED
                // 延迟关闭：如果 2 秒内收到新 URI（切歌），则取消关闭
                scheduleFinishAfterEnded()
            }
        }

        override fun getState(): RenderState = renderState
    }

    private fun notifyPlaybackPositionAfterControlAction() {
        if (::exoPlayer.isInitialized) {
            val pos = formatDlnaTime(exoPlayer.currentPosition)
            val dur = formatDlnaTime(exoPlayer.duration.let { if (it == C.TIME_UNSET) 0L else it })
            mainHandler.postDelayed({
                rendererService?.notifyAvTransportStateAndPositionLastChange(renderState, pos, dur)
            }, 100)
        }
    }
}
