package com.dlna.android.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dlna.android.core.player.PlaybackState
import com.dlna.android.core.player.PlayerState
import com.dlna.android.feature.renderer.LyricsRenderer
import com.dlna.android.viewmodel.LyricsViewModel

@Composable
fun LyricsScreen(
    playerState: PlayerState,
    viewModel: LyricsViewModel = hiltViewModel()
) {
    val songInfo by viewModel.songInfo.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val animationStyle by viewModel.animationStyle.collectAsState()

    // 从 PlayerState 同步到 ViewModel
    LaunchedEffect(playerState) {
        viewModel.syncFromPlayerState(playerState)
    }

    var showStyleHint by remember { mutableStateOf(false) }
    var styleHintText by remember { mutableStateOf("") }

    LaunchedEffect(showStyleHint) {
        if (showStyleHint) {
            kotlinx.coroutines.delay(2000)
            showStyleHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    if (dragAmount < -50) {
                        viewModel.nextAnimationStyle()
                        styleHintText = viewModel.animationStyle.value.displayName
                        showStyleHint = true
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (playbackState) {
                PlaybackState.IDLE -> {
                    Text(
                        "等待连接",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 48.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "请在音乐 App 中选择投送到此设备",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 24.sp
                    )
                }
                PlaybackState.PLAYING, PlaybackState.PAUSED -> {
                    LyricsRenderer(
                        lyrics = lyrics,
                        currentTimeMs = playerState.positionMs,
                        animationStyle = animationStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                PlaybackState.STOPPED -> {
                    Text(
                        "播放已停止",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 36.sp
                    )
                }
                PlaybackState.PREPARING, PlaybackState.TRANSITIONING -> {
                    Text(
                        "加载中...",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 32.sp
                    )
                }
                PlaybackState.ERROR -> {
                    Text(
                        "播放出错: ",
                        color = Color.Red.copy(alpha = 0.7f),
                        fontSize = 24.sp
                    )
                }
            }

            // 底部信息栏：歌曲名、歌手、进度条
            if (songInfo.title.isNotEmpty() || playerState.uri.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            songInfo.title.ifEmpty { "未知歌曲" },
                            color = Color.White,
                            fontSize = 18.sp
                        )
                        Text(
                            songInfo.artist.ifEmpty { "未知歌手" },
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                    }
                    if (playerState.durationMs > 0) {
                        val total = (playerState.durationMs / 1000).toInt().coerceAtLeast(1)
                        val cur = (playerState.positionMs / 1000).toInt().coerceIn(0, total)
                        Text(
                            "%02d:%02d / %02d:%02d".format(cur / 60, cur % 60, total / 60, total % 60),
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // 动画风格切换提示
        if (showStyleHint) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    styleHintText,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 32.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 32.dp, vertical = 16.dp)
                )
            }
        }
    }
}

