package com.dlna.android.service

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.cast.dlna.dmr.BaseRendererActivity
import com.android.cast.dlna.dmr.CastAction
import com.android.cast.dlna.dmr.RenderControl
import com.android.cast.dlna.dmr.RenderState
import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.feature.renderer.LyricsRenderer
import com.dlna.android.feature.renderer.AnimationStyle
import com.dlna.android.lyrics.LyricsFetcher
import com.dlna.android.ui.theme.DlnaAndroidTheme
import kotlinx.coroutines.launch
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

/**
 * DLNA 播放渲染器 Activity。
 *
 * 这是 DLNA 投屏播放的核心界面，当 DLNA 控制点（如 QQ 音乐）发送播放指令时，
 * 由 [DLNARendererService] 通过 startActivity 启动。
 *
 * 职责：
 * 1. **播放器管理**：创建并管理 ExoPlayer 实例，执行播放/暂停/停止/跳转等操作
 * 2. **DLNA 协议桥接**：通过内部类 [ExoPlayerRenderControl] 将 ExoPlayer 操作
 *    包装为 [RenderControl] 接口，供 [DLNARendererService] 调用
 * 3. **UI 渲染**：使用 Compose 展示播放界面，包括歌词动效、歌名歌手、进度条
 * 4. **歌词获取**：从元数据中提取歌曲信息，通过 [LyricsFetcher] 获取歌词
 * 5. **状态同步**：定时将播放进度通知给 DLNA 控制点
 * 6. **超时保护**：通过 Watchdog 检测控制点是否断开，30 秒无指令自动停止播放
 *
 * 继承自 [BaseRendererActivity]，自动处理与 [DLNARendererService] 的绑定。
 */
class PlayerRendererActivity : BaseRendererActivity() {

    /** ExoPlayer 实例，在 onCreate 中延迟初始化 */
    private lateinit var exoPlayer: ExoPlayer

    /** 当前渲染状态，setter 中自动同步给 DLNA 控制点 */
    private var renderState: RenderState = RenderState.IDLE
        set(value) {
            if (field != value) {
                field = value
                if (suppressNextStateNotification) {
                    // 跳过本次状态通知（play/pause 内部已自行通知位置）
                    suppressNextStateNotification = false
                } else {
                    // 状态变化时通知控制点
                    rendererService?.notifyAvTransportLastChange(field)
                }
            }
        }

    private val mainHandler = Handler(Looper.getMainLooper())

    // ---- Compose State：驱动 UI 更新的可观察状态 ----
    private var songTitle = mutableStateOf("")
    private var songArtist = mutableStateOf("")
    private var currentPositionMs = mutableStateOf(0L)
    private var durationMs = mutableStateOf(0L)
    private var isPlaying = mutableStateOf(false)
    private var lyrics = mutableStateOf<List<LyricLine>>(emptyList())

    /** 上次收到 DLNA 指令的时间戳，用于 Watchdog 超时检测 */
    private var lastCommandTime = System.currentTimeMillis()

    /** 媒体资源代数计数器（防止旧的媒体回调影响新媒体） */
    private var mediaGeneration = 0

    /** 播放结束后延迟关闭 Activity 的 Runnable */
    private var finishAfterEndedRunnable: Runnable? = null

    /** 是否跳过下一次状态变化通知 */
    private var suppressNextStateNotification = false

    /** 当前播放的媒体 URI */
    private var currentUri: String? = null

    /** 当前媒体的 DIDL-Lite 元数据 */
    private var currentMetadata: String? = null

    /** 上次通知给控制点的播放位置（秒），避免重复通知 */
    private var lastNotifiedPositionSecond = -1L

    /**
     * 进度更新定时任务。
     * 每 200ms 从 ExoPlayer 读取当前位置和时长，更新 Compose State 驱动 UI。
     * 同时将进度变化通知给 DLNA 控制点（每秒最多通知一次，避免过于频繁）。
     */
    private val progressRunnable = object : Runnable {
        override fun run() {
            if (::exoPlayer.isInitialized) {
                currentPositionMs.value = exoPlayer.currentPosition
                durationMs.value = exoPlayer.duration.let { if (it == C.TIME_UNSET) 0L else it }
                if (exoPlayer.isPlaying && durationMs.value > 0) {
                    // 每秒通知一次位置变化给控制点（DLNA 协议精度为秒）
                    val positionSecond = currentPositionMs.value / 1000
                    if (positionSecond != lastNotifiedPositionSecond) {
                        lastNotifiedPositionSecond = positionSecond
                        rendererService?.notifyAvTransportPositionLastChange(
                            formatDlnaTime(currentPositionMs.value),
                            formatDlnaTime(durationMs.value)
                        )
                        trace("notifyPosition", "position=${formatDlnaTime(currentPositionMs.value)},duration=${formatDlnaTime(durationMs.value)}")
                    }
                }
                // 播放中持续更新时间戳，防止 Watchdog 误判为断开
                if (exoPlayer.isPlaying) lastCommandTime = System.currentTimeMillis()
            }
            mainHandler.postDelayed(this, 200)
        }
    }

    /**
     * 超时检测（Watchdog）。
     * 每 5 秒检查一次，如果超过 30 秒没收到任何 DLNA 指令且正在播放，
     * 认为控制点已断开，自动停止播放并关闭 Activity。
     * 这是防止"投屏后手机离开 WiFi 导致无限播放"的保护机制。
     */
    private val watchdogRunnable = object : Runnable {
        override fun run() {
            val elapsed = System.currentTimeMillis() - lastCommandTime
            if (elapsed > 30_000 && isPlaying.value) {
                Log.d("DLNA_WATCHDOG", "No command for ${elapsed}ms, auto-stopping")
                exoPlayer.stop()
                renderState = RenderState.STOPPED
                isPlaying.value = false
                finish()
            } else {
                mainHandler.postDelayed(this, 5_000)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 使用 ComposeView 嵌入 Compose UI 到传统 Activity 中
        val composeView = ComposeView(this).apply {
            setContent {
                DlnaAndroidTheme {
                    PlayerScreen(
                        title = songTitle.value,
                        artist = songArtist.value,
                        positionMs = currentPositionMs.value,
                        totalMs = durationMs.value,
                        playing = isPlaying.value,
                        lyrics = lyrics.value
                    )
                }
            }
        }
        setContentView(composeView)

        // 初始化 ExoPlayer
        exoPlayer = ExoPlayer.Builder(this).build()

        // 注册 ExoPlayer 事件监听器
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying.value = playing
                if (playing) {
                    renderState = RenderState.PLAYING
                    lastCommandTime = System.currentTimeMillis()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> {
                        durationMs.value = exoPlayer.duration.let { if (it == C.TIME_UNSET) 0L else it }
                        if (renderState == RenderState.PREPARING) {
                            renderState = RenderState.PLAYING
                        }
                        // 开始进度轮询
                        mainHandler.post(progressRunnable)
                    }
                    Player.STATE_ENDED -> {
                        val dur = formatDlnaTime(durationMs.value)
                        rendererService?.markPlaybackEndedAndNotify(dur)
                        renderState = RenderState.STOPPED
                        isPlaying.value = false
                        mainHandler.removeCallbacks(progressRunnable)
                        // 播放结束后延迟 3 秒关闭（给控制点时间读取最终状态）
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
                Log.e("PlayerRenderer", "ExoPlayer error: ${error.message}")
                renderState = RenderState.ERROR
                isPlaying.value = false
                mainHandler.removeCallbacks(progressRunnable)
            }
        })

        // 处理来自 DLNA 控制点的播放指令
        handleCastAction(intent)

        // 启动 Watchdog 超时检测
        mainHandler.postDelayed(watchdogRunnable, 5_000)
    }

    override fun onServiceConnected() {
        // 服务连接后，将 ExoPlayer 的控制接口注入到服务中
        rendererService?.bindRealPlayer(ExoPlayerRenderControl(exoPlayer))
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        // 收到新的播放指令（如切歌），重新处理
        handleCastAction(newIntent)
    }

    /**
     * 解析并执行 CastAction 中的播放指令。
     *
     * @param intent 包含 CastAction 的 Intent
     */
    private fun handleCastAction(intent: Intent?) {
        val action = intent?.getParcelableExtra<CastAction>("extra.castAction") ?: return
        action.currentURI?.let { uri ->
            cancelFinishAfterEnded()
            lastNotifiedPositionSecond = -1L
            currentUri = uri
            currentMetadata = action.currentURIMetaData
            // 从 DIDL-Lite 元数据中提取歌名和歌手
            parseMetadata(action.currentURIMetaData)
            // 设置媒体并开始播放
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            renderState = RenderState.PREPARING
            lastCommandTime = System.currentTimeMillis()
            // 异步获取歌词
            fetchLyrics()
        }
    }

    /**
     * 从 DIDL-Lite XML 元数据中提取歌曲标题和歌手名。
     *
     * DIDL-Lite 是 DLNA 协议的元数据格式，包含在控制点发送的 currentURIMetaData 中。
     * 使用 XML DOM 解析器提取 dc:title 和 upnp:artist 标签。
     */
    private fun parseMetadata(metadata: String?) {
        if (metadata.isNullOrBlank()) {
            songTitle.value = ""
            songArtist.value = ""
            return
        }
        try {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(InputSource(StringReader(metadata)))
            songTitle.value = doc.getElementsByTagName("dc:title").item(0)?.textContent ?: ""
            songArtist.value = doc.getElementsByTagName("upnp:artist").item(0)?.textContent ?: ""
        } catch (e: Exception) {
            songTitle.value = ""
            songArtist.value = ""
        }
    }

    /**
     * 异步获取歌词。
     * 优先通过网易云音乐 ID 获取，如果没有 ID 则通过标题+歌手搜索。
     */
    private fun fetchLyrics() {
        val title = songTitle.value
        val artist = songArtist.value
        if (title.isBlank() && artist.isBlank()) return

        kotlinx.coroutines.MainScope().launch {
            try {
                val musicId = extractMusicId(currentMetadata)
                val lrc = if (musicId != null) {
                    LyricsFetcher.fetchByMusicId(musicId)
                } else if (title.isNotBlank()) {
                    LyricsFetcher.fetch(title, artist)
                } else {
                    emptyList()
                }
                lyrics.value = lrc
            } catch (e: Exception) {
            }
        }
    }

    /**
     * 从元数据中提取网易云音乐 ID（如果控制点提供了的话）。
     * 部分控制点会在元数据中包含第三方音乐平台的 ID。
     */
    private fun extractMusicId(metadata: String?): String? {
        if (metadata.isNullOrBlank()) return null
        return try {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(InputSource(StringReader(metadata)))
            // 尝试从 custom metadata 字段中提取 musicId
            doc.getElementsByTagName("song_id").item(0)?.textContent
                ?: doc.getElementsByTagName("musicId").item(0)?.textContent
        } catch (e: Exception) {
            null
        }
    }

    /** 播放结束后延迟关闭 Activity */
    private fun scheduleFinishAfterEnded() {
        cancelFinishAfterEnded()
        finishAfterEndedRunnable = Runnable { finish() }
        mainHandler.postDelayed(finishAfterEndedRunnable!!, 3000)
    }

    private fun cancelFinishAfterEnded() {
        finishAfterEndedRunnable?.let { mainHandler.removeCallbacks(it) }
        finishAfterEndedRunnable = null
    }

    /** 将毫秒转换为 DLNA 时间格式 "HH:MM:SS" */
    private fun formatDlnaTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }

    /**
     * 调试用文件追踪。
     * 将关键操作写入外部存储，方便排查 DLNA 协议交互问题。
     */
    private fun trace(action: String, message: String) {
        try {
            File(getExternalFilesDir(null), "dlna_trace.txt")
                .appendText("${System.currentTimeMillis()}|activity.$action|$message\n")
        } catch (_: Exception) {
        }
    }

    /**
     * 在主线程上同步执行操作。
     * DLNA 指令可能从 Cling 的后台线程调用，但播放器操作必须在主线程执行。
     * 使用 CountDownLatch 阻塞调用线程直到主线程任务完成。
     */
    private fun runOnMainBlocking(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            val latch = CountDownLatch(1)
            mainHandler.post {
                block()
                latch.countDown()
            }
            latch.await(5, TimeUnit.SECONDS)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(progressRunnable)
        mainHandler.removeCallbacks(watchdogRunnable)
        cancelFinishAfterEnded()
        renderState = RenderState.STOPPED
        isPlaying.value = false
        exoPlayer.release()
        super.onDestroy()
    }

    /**
     * ExoPlayer 的 [RenderControl] 实现。
     *
     * 将 ExoPlayer 的操作包装为 DLNA 协议层需要的 [RenderControl] 接口。
     * 所有操作都通过 Handler post 到主线程执行，确保线程安全。
     * 每次操作都更新 lastCommandTime，防止 Watchdog 误触发。
     */
    private inner class ExoPlayerRenderControl(private val player: ExoPlayer) : RenderControl {
        override val currentPosition: Long get() = player.currentPosition
        override val duration: Long get() = player.duration.let { if (it == C.TIME_UNSET) 0L else it }

        override fun setUri(uri: String) {
            mainHandler.post {
                cancelFinishAfterEnded()
                lastNotifiedPositionSecond = -1L
                lastCommandTime = System.currentTimeMillis()
                trace("control.setUri", "uri=${uri.take(120)},player=${player.currentPosition}")
                renderState = RenderState.PREPARING
                player.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                player.prepare()
                player.playWhenReady = true
            }
        }

        override fun play(speed: Double?) {
            runOnMainBlocking {
                lastCommandTime = System.currentTimeMillis()
                trace("control.play.before", "player=${player.currentPosition},state=$renderState")
                suppressNextStateNotification = true
                renderState = RenderState.PLAYING
                isPlaying.value = true
                player.playWhenReady = true
                notifyPlaybackPositionAfterControlAction()
                trace("control.play.after", "player=${player.currentPosition},state=$renderState")
            }
        }

        override fun pause() {
            runOnMainBlocking {
                lastCommandTime = System.currentTimeMillis()
                trace("control.pause.before", "player=${player.currentPosition},state=$renderState")
                player.playWhenReady = false
                suppressNextStateNotification = true
                renderState = RenderState.PAUSED
                isPlaying.value = false
                notifyPlaybackPositionAfterControlAction()
                trace("control.pause.after", "player=${player.currentPosition},state=$renderState")
            }
        }

        override fun seek(millSeconds: Long) {
            mainHandler.post {
                trace("control.seek", "target=$millSeconds,player=${player.currentPosition}")
                player.seekTo(millSeconds)
            }
        }

        override fun stop() {
            mainHandler.post {
                player.stop()
                renderState = RenderState.STOPPED
                isPlaying.value = false
            }
        }

        override fun getState(): RenderState = renderState
    }

    /**
     * play/pause 操作后立即通知控制点当前的播放位置。
     * 这样控制点可以立即更新进度条，不必等到下次定时通知。
     */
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

/**
 * 播放界面 Composable。
 *
 * 全屏深色背景，底部显示歌名、歌手和进度条，中间区域由 [LyricsRenderer] 渲染歌词动效。
 */
@Composable
private fun PlayerScreen(
    title: String,
    artist: String,
    positionMs: Long,
    totalMs: Long,
    playing: Boolean,
    lyrics: List<LyricLine>
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A1E))
    ) {
        // 歌词动效区域（占满屏幕）
        if (lyrics.isNotEmpty()) {
            LyricsRenderer(
                lyrics = lyrics,
                currentTimeMs = positionMs,
                animationStyle = AnimationStyle.KARAOKE,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 底部信息栏：歌名、歌手、进度条
        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(24.dp)
        ) {
            Text(
                text = title.ifEmpty { "未知歌曲" },
                color = Color.White,
                fontSize = 20.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = artist.ifEmpty { "未知歌手" },
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 14.sp
            )
            Spacer(Modifier.height(12.dp))
            if (totalMs > 0) {
                val cur = (positionMs / 1000).toInt().coerceIn(0, (totalMs / 1000).toInt())
                val total = (totalMs / 1000).toInt().coerceAtLeast(1)
                // 进度条背景
                Box(
                    modifier = Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.2f))
                ) {
                    // 进度条前景（青绿色）
                    Box(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(fraction = cur.toFloat() / total)
                            .background(Color(0xFF00FFD4))
                    )
                }
                Spacer(Modifier.height(4.dp))
                // 时间文本：当前位置 / 总时长
                Text(
                    "%02d:%02d / %02d:%02d".format(cur / 60, cur % 60, total / 60, total % 60),
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
