package com.dlna.android.service

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.feature.renderer.LyricsRenderer
import com.dlna.android.feature.renderer.LyricsStyle
import com.dlna.android.lyrics.LyricsFetcher
import com.dlna.android.ui.theme.DlnaAndroidTheme
import kotlinx.coroutines.launch
import org.xml.sax.InputSource
import java.io.File
import java.io.StringReader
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

    /** 当前歌词展示模式 */
    private var lyricsStyle = mutableStateOf(LyricsStyle.CLASSIC_FLOATING)

    /** 专辑封面 URL（用于 Album Cover 模式） */
    private var albumArtUrl = mutableStateOf<String?>(null)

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

        // 沉浸式状态栏：隐藏状态栏和导航栏
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        // 恢复上次选择的歌词展示模式
        getSharedPreferences("dlna_player", MODE_PRIVATE)
            .getString("lyrics_style", null)
            ?.let { runCatching { LyricsStyle.valueOf(it) }.getOrNull() }
            ?.let { lyricsStyle.value = it }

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
                        lyrics = lyrics.value,
                        lyricsStyle = lyricsStyle.value,
                        albumArtUrl = albumArtUrl.value,
                        onStyleChange = { style ->
                            lyricsStyle.value = style
                            getSharedPreferences("dlna_player", MODE_PRIVATE)
                                .edit().putString("lyrics_style", style.name).apply()
                        }
                    )
                }
            }
        }
        setContentView(composeView)

        // 初始化 ExoPlayer（支持 DASH/HLS/SmoothStreaming 流媒体格式）
        exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(DefaultDataSource.Factory(this))
            )
            .build()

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
            // 设置媒体并准备播放（先不自动播放，等歌词加载完再播放）
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = false
            renderState = RenderState.PREPARING
            lastCommandTime = System.currentTimeMillis()
            // 异步获取歌词，加载完后开始播放
            fetchLyricsAndPlay()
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
            albumArtUrl.value = null
            return
        }
        try {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(InputSource(StringReader(metadata)))
            songTitle.value = doc.getElementsByTagName("dc:title").item(0)?.textContent ?: ""
            songArtist.value = doc.getElementsByTagName("upnp:artist").item(0)?.textContent ?: ""
            // 提取专辑封面 URL
            albumArtUrl.value = doc.getElementsByTagName("upnp:albumArtURI").item(0)?.textContent
                ?: doc.getElementsByTagName("albumArtURI").item(0)?.textContent
        } catch (e: Exception) {
            songTitle.value = ""
            songArtist.value = ""
            albumArtUrl.value = null
        }
    }

    /**
     * 异步获取歌词，加载完后开始播放。超时3秒也强制播放。
     */
    private fun fetchLyricsAndPlay() {
        val title = songTitle.value
        val artist = songArtist.value
        val hasSearchQuery = title.isNotBlank() || artist.isNotBlank()

        kotlinx.coroutines.MainScope().launch {
            try {
                // 并行等歌词和超时，取先到的
                val lrc = if (hasSearchQuery) {
                    kotlinx.coroutines.withTimeoutOrNull(3000L) {
                        try {
                            val musicId = extractMusicId(currentMetadata)
                            if (musicId != null) {
                                LyricsFetcher.fetchByMusicId(musicId)
                            } else if (title.isNotBlank()) {
                                LyricsFetcher.fetch(title, artist)
                            } else {
                                emptyList()
                            }
                        } catch (e: Exception) {
                            emptyList()
                        }
                    } ?: emptyList()
                } else {
                    emptyList()
                }
                lyrics.value = lrc
            } catch (e: Exception) {
                lyrics.value = emptyList()
            } finally {
                // 歌词加载完或超时，开始播放
                exoPlayer.playWhenReady = true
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
        mainHandler.postDelayed(finishAfterEndedRunnable!!, 2000)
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
            mainHandler.post {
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
            mainHandler.post {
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
                try {
                    player.stop()
                } catch (e: Exception) {
                    Log.w("PlayerRenderer", "stop failed: ${e.message}")
                }
                renderState = RenderState.STOPPED
                isPlaying.value = false
                // 延迟关闭：如果 2 秒内收到新 URI（切歌），则取消关闭
                scheduleFinishAfterEnded()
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
 * 支持通过点击歌词区域切换6种歌词展示模式。
 */
@Composable
private fun PlayerScreen(
    title: String,
    artist: String,
    positionMs: Long,
    totalMs: Long,
    playing: Boolean,
    lyrics: List<LyricLine>,
    lyricsStyle: LyricsStyle,
    albumArtUrl: String?,
    onStyleChange: (LyricsStyle) -> Unit
) {
    // 根据当前歌词风格确定背景色和信息栏颜色
    val bgColor = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFFF5F0E8)
        LyricsStyle.FIREPLACE -> Color(0xFF0D0500)
        LyricsStyle.RIPPLES -> Color(0xFF0A1628)
        else -> Color(0xFF0A0A1E)
    }
    val infoBarBg = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFFE8E0D0).copy(alpha = 0.85f)
        else -> bgColor.copy(alpha = 0.85f)
    }
    val infoTextColor = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFF2C2C2C)
        else -> Color.White
    }
    val infoSubTextColor = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFF666666)
        else -> Color.White.copy(alpha = 0.5f)
    }
    val progressBgColor = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFF999999).copy(alpha = 0.2f)
        LyricsStyle.MOOD_LYRIC -> Color(0xFFB388FF).copy(alpha = 0.15f)
        LyricsStyle.RIPPLES -> Color(0xFFFFD700).copy(alpha = 0.15f)
        LyricsStyle.FIREPLACE -> Color(0xFFFF6B35).copy(alpha = 0.15f)
        LyricsStyle.KARAOKE -> Color(0xFF00FFD4).copy(alpha = 0.15f)
        LyricsStyle.ALBUM_COVER -> Color.White.copy(alpha = 0.2f)
        LyricsStyle.CLASSIC_FLOATING -> Color.White.copy(alpha = 0.2f)
    }
    val progressColor = when (lyricsStyle) {
        LyricsStyle.INK_GLASS -> Color(0xFF8B7355)
        LyricsStyle.MOOD_LYRIC -> Color(0xFFB388FF)
        LyricsStyle.RIPPLES -> Color(0xFFFFD700)
        LyricsStyle.FIREPLACE -> Color(0xFFFF6B35)
        LyricsStyle.KARAOKE -> Color(0xFF00FFD4)
        LyricsStyle.ALBUM_COVER -> Color(0xFFFFE0B2)
        LyricsStyle.CLASSIC_FLOATING -> Color.White
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 歌词动效区域（占满屏幕），点击切换模式
        if (lyrics.isNotEmpty()) {
            LyricsRenderer(
                lyrics = lyrics,
                currentTimeMs = positionMs,
                style = lyricsStyle,
                albumArtUrl = albumArtUrl,
                modifier = Modifier.fillMaxSize()
            )

            // 点击歌词区域切换模式
            val allStyles = LyricsStyle.entries
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        val currentIndex = allStyles.indexOf(lyricsStyle)
                        val nextIndex = (currentIndex + 1) % allStyles.size
                        onStyleChange(allStyles[nextIndex])
                    }
            )
        } else {
            // 无歌词时显示时间控件
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().background(bgColor).padding(bottom = 64.dp)
            ) {
                val curSec = (positionMs / 1000).toInt()
                val totalSec = (totalMs / 1000).toInt().coerceAtLeast(1)
                val curMin = curSec / 60
                val curS = curSec % 60
                val totalMin = totalSec / 60
                val totalS = totalSec % 60
                Text(
                    text = "%d:%02d".format(curMin, curS),
                    color = infoTextColor,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "/ %d:%02d".format(totalMin, totalS),
                    color = infoSubTextColor,
                    fontSize = 20.sp
                )
            }
        }

        // 底部信息栏：透明背景，与歌词区域共用背景
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            // 歌名 + 歌手同行
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 10.dp, bottom = 6.dp)
            ) {
                Text(
                    text = title.ifEmpty { "未知歌曲" },
                    color = infoTextColor,
                    fontSize = 16.sp,
                    maxLines = 1
                )
                if (artist.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = artist,
                        color = infoSubTextColor,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
            // 进度条紧贴屏幕底部边缘
            if (totalMs > 0) {
                val cur = (positionMs / 1000).toInt().coerceIn(0, (totalMs / 1000).toInt())
                val total = (totalMs / 1000).toInt().coerceAtLeast(1)
                Box(
                    modifier = Modifier.fillMaxWidth().height(3.dp).background(progressBgColor)
                ) {
                    Box(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(fraction = cur.toFloat() / total)
                            .background(progressColor)
                    )
                }
            }
        }
    }
}
