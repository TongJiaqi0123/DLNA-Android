package com.dlna.android.feature.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlna.android.core.lyrics.LyricLine
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 自定义字体：站酷小薇体（ZCOOL XiaoWei）。
 */
private val XiaoWeiFont: FontFamily by lazy {
    try {
        FontFamily(Font(R.font.zcool_xiaowei_regular, FontWeight.Normal))
    } catch (_: Exception) {
        FontFamily.Serif
    }
}

/**
 * 根据歌词文本长度计算初始字号（单位 sp）。
 * 公式：fontSize = lerp(72, 28, (length - 4) / 20f).coerceIn(28, 72)
 */
private fun calcInitialFontSize(textLength: Int): Float {
    if (textLength <= 4) return 72f
    val t = (textLength - 4) / 20f
    return (72f + (28f - 72f) * t).coerceIn(28f, 72f)
}

/**
 * 根据歌词文本长度计算字重。
 */
private fun calcFontWeight(textLength: Int): FontWeight = when {
    textLength <= 4 -> FontWeight.Bold
    textLength <= 8 -> FontWeight.SemiBold
    textLength <= 14 -> FontWeight.Medium
    else -> FontWeight.Normal
}

/**
 * 自适应字号：用 TextPaint.measureText() 实测，超出90%屏幕宽则按比例缩小，最小20sp
 */
@Composable
private fun adaptiveFontSize(text: String, screenWidthPx: Float, density: androidx.compose.ui.unit.Density): Float {
    val maxLineWidthPx = screenWidthPx * 0.85f
    val textLength = text.length
    val initialFontSize = calcInitialFontSize(textLength)
    val context = androidx.compose.ui.platform.LocalContext.current
    return with(density) {
        var size = initialFontSize
        val paint = android.text.TextPaint().apply {
            try {
                val res = context.resources
                val fontId = R.font.zcool_xiaowei_regular
                typeface = android.graphics.Typeface.create(
                    res.getFont(fontId),
                    android.graphics.Typeface.NORMAL
                )
            } catch (_: Exception) {
                typeface = android.graphics.Typeface.DEFAULT
            }
            textSize = size.sp.toPx()
        }
        val textWidth = paint.measureText(text)
        if (textWidth > maxLineWidthPx && textWidth > 0) {
            size = size * (maxLineWidthPx / textWidth)
        }
        size.coerceAtLeast(16f)
    }
}

// ==================== 歌词淡入淡出共用组件 ====================

/**
 * 歌词淡入淡出状态。
 */
private class LyricsFadeState {
    var displayedText: String = ""
    var alpha: Float = 0f
    var offsetX: Float = 0f
    var fractionY: Float = 0.4f // 歌词垂直位置比例
}

/**
 * 歌词淡入淡出状态管理。
 * 切换时序：旧句淡出200ms → 空白50ms → 新句淡入
 */
@Composable
private fun rememberLyricsFadeState(
    currentText: String,
    fadeInDuration: Int = 300,
    yRange: ClosedFloatingPointRange<Float> = 0.2f..0.7f // 歌词垂直位置随机范围
): LyricsFadeState {
    val alphaAnim = remember { Animatable(0f) }
    var displayedText by remember { mutableStateOf("") }
    val state = remember { LyricsFadeState() }

    LaunchedEffect(currentText) {
        if (currentText.isNotEmpty()) {
            if (displayedText.isNotEmpty() && displayedText != currentText) {
                alphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 200))
                delay(50)
            }
            displayedText = currentText
            state.fractionY = yRange.start + Random.nextFloat() * (yRange.endInclusive - yRange.start)
            alphaAnim.snapTo(0f)
            alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = fadeInDuration))
        } else {
            alphaAnim.animateTo(0f, animationSpec = tween(durationMillis = 200))
            displayedText = ""
        }
    }

    SideEffect {
        state.displayedText = displayedText
        state.alpha = alphaAnim.value
    }

    return state
}

/**
 * 通用歌词文字 Composable。
 */
@Composable
private fun LyricsText(
    text: String,
    alpha: Float,
    offsetX: Float,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    fractionY: Float = 0.5f // 垂直位置比例，0=顶部，1=安全区底部
) {
    if (text.isEmpty() || alpha <= 0.01f) return

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val fontSize = adaptiveFontSize(text, screenWidthPx, density)
        val fontWeight = calcFontWeight(text.length)

        // 安全高度：底部留12%给信息栏，歌词只在这个区域内定位
        val safeHeightPx = containerHeightPx * 0.88f
        val textHeightPx = with(density) { fontSize.sp.toPx() }
        val yOffsetPx = (safeHeightPx * fractionY - textHeightPx / 2f)
            .coerceIn(0f, (safeHeightPx - textHeightPx).coerceAtLeast(0f))

        Text(
            text = text,
            color = textColor,
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            fontFamily = XiaoWeiFont,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .offset(
                    x = with(density) { offsetX.toDp() },
                    y = with(density) { yOffsetPx.toDp() }
                )
                .graphicsLayer { this.alpha = alpha }
        )
    }
}

// ==================== MORROR ART 场景分发器 ====================

/**
 * MORROR ART 风格歌词场景渲染器。
 * 根据 [LyricsStyle] 分发到独立场景，每个场景有独立的背景动效 + 单句歌词。
 */
@Composable
fun MorrorSceneRenderer(
    currentLine: LyricLine?,
    style: LyricsStyle,
    modifier: Modifier = Modifier
) {
    when (style) {
        LyricsStyle.RIPPLES -> RipplesScene(currentLine = currentLine, modifier = modifier)
        LyricsStyle.FIREPLACE -> FireplaceScene(currentLine = currentLine, modifier = modifier)
        else -> RipplesScene(currentLine = currentLine, modifier = modifier)
    }
}

// ==================== 场景2：水波涟漪 (RIPPLES) ====================

private data class RippleWave(
    val birthTime: Long,
    val speed: Float,
    val maxRadius: Float
)

private data class FloatingDot(
    val x: Float,
    val y: Float,
    val phaseOffset: Float,
    val period: Float,
    val size: Float
)

@Composable
private fun RipplesScene(
    currentLine: LyricLine?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    var time by remember { mutableStateOf(0L) }

    val waves = remember {
        val maxR = min(screenWidthPx, screenHeightPx) * 0.8f
        mutableListOf<RippleWave>().apply {
            for (i in 0 until 4) {
                add(RippleWave(
                    birthTime = i * 750L,
                    speed = 80f + i * 20f,
                    maxRadius = maxR
                ))
            }
        }
    }

    val dots = remember {
        mutableListOf<FloatingDot>().apply {
            for (i in 0 until 18) {
                add(FloatingDot(
                    x = (0.1f + 0.8f * kotlin.random.Random.nextFloat()) * screenWidthPx,
                    y = (0.1f + 0.8f * kotlin.random.Random.nextFloat()) * screenHeightPx,
                    phaseOffset = kotlin.random.Random.nextFloat() * 2 * PI.toFloat(),
                    period = 2000f + kotlin.random.Random.nextFloat() * 2000f,
                    size = 2f + kotlin.random.Random.nextFloat() * 3f
                ))
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            time = System.currentTimeMillis()
            delay(16)
        }
    }

    val currentText = currentLine?.text ?: ""
    val fadeState = rememberLyricsFadeState(currentText, fadeInDuration = 400, yRange = 0.2f..0.6f)

    val waveColor = Color(0xFF1E3A5F)
    val dotColor = Color(0xFFFFD700)

    Box(
        modifier = modifier.background(Color(0xFF0A1628)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2
            val centerY = size.height / 2

            for (wave in waves) {
                val elapsed = (time + wave.birthTime) % 3000L
                val progress = elapsed / 3000f
                val currentRadius = wave.maxRadius * (1f - (1f - progress) * (1f - progress))
                val alpha = 0.3f * (1f - progress)
                if (alpha > 0.01f) {
                    drawCircle(
                        color = waveColor.copy(alpha = alpha),
                        radius = currentRadius,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            for (dot in dots) {
                val alpha = 0.3f + 0.5f * (0.5f + 0.5f * sin(2.0 * PI * time / dot.period + dot.phaseOffset).toFloat())
                drawCircle(
                    color = dotColor.copy(alpha = alpha.coerceIn(0.3f, 0.8f)),
                    radius = dot.size.dp.toPx(),
                    center = Offset(dot.x, dot.y)
                )
            }
        }

        // 歌词：随机位置
        LyricsText(
            text = fadeState.displayedText,
            alpha = fadeState.alpha,
            offsetX = 0f,
            textColor = Color.White,
            fractionY = fadeState.fractionY,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ==================== 场景：壁炉火焰 (FIREPLACE) ====================

private class FillVideoView(context: android.content.Context) : android.widget.VideoView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }
}

@Composable
private fun FireplaceScene(
    currentLine: LyricLine?,
    modifier: Modifier = Modifier
) {
    val currentText = currentLine?.text ?: ""
    val fadeState = rememberLyricsFadeState(currentText, fadeInDuration = 400, yRange = 0.1f..0.45f)

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FillVideoView(ctx).apply {
                    val videoUri = android.net.Uri.parse("android.resource://${ctx.packageName}/${R.raw.fireplace}")
                    setVideoURI(videoUri)
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                    }
                    setOnCompletionListener { start() }
                    start()
                }
            }
        )

        // 歌词：随机位置
        LyricsText(
            text = fadeState.displayedText,
            alpha = fadeState.alpha,
            offsetX = 0f,
            textColor = Color.White,
            fractionY = fadeState.fractionY,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


