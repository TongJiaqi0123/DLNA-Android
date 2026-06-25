package com.android.cast.dlna.dmr.service

import android.content.Context
import com.android.cast.dlna.core.Logger
import com.android.cast.dlna.dmr.RenderControl
import java.io.File
import org.fourthline.cling.model.ModelUtil
import org.fourthline.cling.model.types.UnsignedIntegerFourBytes
import org.fourthline.cling.support.avtransport.AVTransportException
import org.fourthline.cling.support.model.*
import org.fourthline.cling.support.model.TransportAction.*

/**
 * AVTransport 传输控制器，DLNA 投屏播放的核心逻辑层。
 *
 * 职责：
 * 1. 接收来自 DLNA 控制点（如 QQ 音乐、网易云音乐）的播放控制指令
 * 2. 管理当前媒体的 URI、元数据、播放状态、位置信息
 * 3. 将控制指令转发给 [RenderControl]（即真正的播放器，如 ExoPlayer）
 * 4. 维护 DLNA 协议要求的 TransportState 状态机
 * 5. 将播放器的实际状态转换为 DLNA 协议格式，供控制点查询
 *
 * @param applicationContext Android 应用上下文
 */
class AVTransportController(override val applicationContext: Context) : AvTransportControl {
    companion object {
        /** 停止状态下的可用传输操作 */
        private val TRANSPORT_ACTION_STOPPED = arrayOf(Play, Next, Previous)
        /** 播放状态下的可用传输操作 */
        private val TRANSPORT_ACTION_PLAYING = arrayOf(Stop, Pause, Seek, Next, Previous)
        /** 暂停状态下的可用传输操作 */
        private val TRANSPORT_ACTION_PAUSE_PLAYBACK = arrayOf(Play, Seek, Stop, Next, Previous)
    }

    /**
     * 当前绑定的真实播放器控制接口。
     * 由 [BaseRendererActivity] 的子类在 Activity 启动时注入。
     * 设为 null 时表示没有活跃的播放器。
     */
    var mediaControl: RenderControl? = null
        set(value) {
            if (value != null) {
                // 绑定播放器时，从元数据中提取时长并更新媒体信息
                val duration = metadataDuration(currentURIMetaData)
                updateMediaInfo(duration)
                _positionInfo = PositionInfo(1, duration, currentURIMetaData, currentURI, "00:00:00", "00:00:00", -1, -1)
            } else {
                // 解绑播放器时，停止播放并清空媒体信息
                mediaControl?.stop()
                if (forcedRelTime == null) {
                    _mediaInfo = MediaInfo()
                    _positionInfo = PositionInfo()
                }
            }
            field = value
    }

    /** DLNA 协议要求的 PositionInfo（播放位置信息） */
    private var _positionInfo = PositionInfo()

    /** DLNA 协议要求的 MediaInfo（媒体信息） */
    private var _mediaInfo = MediaInfo()

    /**
     * 强制设定的相对时间。
     * 播放结束时需要将 position 锁定到 duration，
     * 避免控制点查询时读到播放器返回的 0 值。
     */
    private var forcedRelTime: String? = null

    /** DLNA 协议层的传输状态（与播放器的实际状态可能略有差异） */
    private var protocolTransportState = TransportState.NO_MEDIA_PRESENT

    /** 位置追踪器，用于在播放器 position 为 0 时保持上一次的有效位置 */
    private val positionTracker = DlnaPositionTracker()

    override val logger = Logger.create("AVTransportController")
    override val transportSettings = TransportSettings()
    override val deviceCapabilities: DeviceCapabilities = DeviceCapabilities(arrayOf(StorageMedium.UNKNOWN))

    override val transportInfo
        get() = TransportInfo(protocolTransportState, TransportStatus.OK, "1")

    override val mediaInfo
        get() = _mediaInfo

    /**
     * 获取当前播放位置信息。
     *
     * 这是 DLNA 控制点最频繁查询的方法之一（通常每秒查询一次）。
     * 逻辑：
     * 1. 优先从真实播放器获取当前位置和时长
     * 2. 如果播放器 position 为 0（如切歌瞬间），使用 positionTracker 保持上一次的有效值
     * 3. 如果有 forcedRelTime（播放结束后），使用强制值
     */
    override val positionInfo: PositionInfo
        get() {
            val state = transportInfo.currentTransportState
            val cached = forcedRelTime?.let {
                PositionInfo(1, _positionInfo.trackDuration, currentURIMetaData, currentURI, it, it, -1, -1)
            } ?: _positionInfo
            logger.i("getPositionInfo: relTime=${cached.relTime}, duration=${cached.trackDuration}, state=$state")
            trace("getPositionInfo", "rel=${cached.relTime},duration=${cached.trackDuration},state=$state")
            return cached
        }

    /**
     * 获取当前状态下可用的传输操作列表。
     * DLNA 控制点根据此列表决定 UI 上显示哪些操作按钮。
     */
    override val currentTransportActions: Array<TransportAction>
        get() = when (transportInfo.currentTransportState) {
            TransportState.PLAYING -> TRANSPORT_ACTION_PLAYING
            TransportState.PAUSED_PLAYBACK -> TRANSPORT_ACTION_PAUSE_PLAYBACK
            else -> TRANSPORT_ACTION_STOPPED
        }

    /** 当前播放的媒体 URI */
    private var currentURI: String? = null

    /** 当前播放的媒体元数据（DLNA DIDL-Lite XML 格式） */
    private var currentURIMetaData: String? = null

    /**
     * 设置 AV 传输 URI（DLNA setAVTransportURI 指令）。
     *
     * 当控制点（如 QQ 音乐）发送播放指令时，首先调用此方法设置媒体 URI，
     * 然后再调用 play() 开始播放。这是 DLNA 协议的标准两步播放流程。
     *
     * @param currentURI 媒体资源的 URI
     * @param currentURIMetaData 媒体元数据（DIDL-Lite XML），可为 null
     */
    @Throws(AVTransportException::class)
    override fun setAVTransportURI(currentURI: String, currentURIMetaData: String?) {
        this.currentURI = currentURI
        this.currentURIMetaData = currentURIMetaData
        val duration = metadataDuration(currentURIMetaData)
        forcedRelTime = null
        protocolTransportState = TransportState.STOPPED
        positionTracker.reset()
        updateMediaInfo(duration)
        _positionInfo = PositionInfo(1, duration, currentURIMetaData, currentURI, "00:00:00", "00:00:00", -1, -1)
        trace("setAVTransportURI", "duration=$duration,uri=${currentURI.take(120)}")
        super.setAVTransportURI(currentURI, currentURIMetaData)
    }

    /**
     * 从 DIDL-Lite 元数据 XML 中提取媒体时长。
     *
     * 解析格式：duration="HH:MM:SS" 或 duration="HH:MM:SS.xxx"
     * 只取整秒部分，返回 "HH:MM:SS" 格式；解析失败返回 "00:00:00"。
     */
    private fun metadataDuration(metadata: String?): String {
        return metadata
            ?.let { Regex("""duration=['"]([^'"]+)['"]""").find(it)?.groupValues?.getOrNull(1) }
            ?.substringBefore(".")
            ?.takeIf { it.matches(Regex("""\d{2}:\d{2}:\d{2}""")) }
            ?: "00:00:00"
    }

    /** 下一首的 URI 和元数据 */
    private var nextURI: String? = null
    private var nextURIMetaData: String? = null

    /**
     * 设置下一首的传输 URI（用于无缝切歌预加载）。
     * 部分控制点会在播放当前歌曲时提前设置下一首的 URI。
     */
    override fun setNextAVTransportURI(nextURI: String, nextURIMetaData: String?) {
        super.setNextAVTransportURI(nextURI, nextURIMetaData)
        this.nextURI = nextURI
        this.nextURIMetaData = nextURIMetaData
        updateMediaInfo(_mediaInfo.mediaDuration ?: metadataDuration(currentURIMetaData))
        trace("setNextAVTransportURI", "uri=${nextURI.take(120)}")
    }

    /** 更新媒体时长（当播放器加载完成获取到真实时长时调用） */
    fun updateDuration(duration: String) {
        updateMediaInfo(duration)
        _positionInfo = PositionInfo(1, duration, currentURIMetaData, currentURI, _positionInfo.relTime, _positionInfo.absTime, -1, -1)
        trace("updateDuration", "duration=$duration,rel=${_positionInfo.relTime}")
    }

    /** 更新播放位置（由 PlayerRendererActivity 的进度回调定时调用） */
    fun updatePosition(position: String, duration: String) {
        val effectiveDuration = keepKnownDurationIfIncomingIsEmpty(duration)
        positionTracker.update(position)
        updateMediaInfo(effectiveDuration)
        _positionInfo = PositionInfo(1, effectiveDuration, currentURIMetaData, currentURI, position, position, -1, -1)
        trace("updatePosition", "position=$position,duration=$effectiveDuration")
    }

    /**
     * 标记播放结束。
     * 将 position 锁定到 duration，防止控制点读到 0 值。
     */
    fun markPlaybackEnded(duration: String) {
        forcedRelTime = duration
        protocolTransportState = TransportState.STOPPED
        positionTracker.markEnded(duration)
        updateMediaInfo(duration)
        _positionInfo = PositionInfo(1, duration, currentURIMetaData, currentURI, duration, duration, -1, -1)
        trace("markPlaybackEnded", "duration=$duration")
    }

    /** 重建 MediaInfo 对象 */
    private fun updateMediaInfo(duration: String) {
        _mediaInfo = MediaInfo(
            currentURI.orEmpty(),
            currentURIMetaData.orEmpty(),
            nextURI.orEmpty(),
            nextURIMetaData.orEmpty(),
            UnsignedIntegerFourBytes(1),
            duration,
            StorageMedium.NETWORK
        )
    }

    private fun keepKnownDurationIfIncomingIsEmpty(duration: String): String {
        if (duration != "00:00:00") return duration
        return listOf(
            _positionInfo.trackDuration,
            _mediaInfo.mediaDuration,
            metadataDuration(currentURIMetaData)
        ).firstOrNull { !it.isNullOrBlank() && it != "00:00:00" } ?: duration
    }

    /** DLNA play 指令：开始播放 */
    override fun play(speed: String?) {
        logger.i("play: speed=$speed")
        trace("play", "speed=$speed")
        protocolTransportState = TransportState.PLAYING
        super.play(speed)
        forcedRelTime = null
        mediaControl?.play()
    }

    /** DLNA pause 指令：暂停播放 */
    override fun pause() {
        handlePauseFromService()
    }

    /** 从 Service 层调用的暂停（供内部使用，避免 super.pause() 的副作用） */
    fun handlePauseFromService() {
        logger.i("pause")
        trace("pause", "")
        protocolTransportState = TransportState.PAUSED_PLAYBACK
        super.pause()
        mediaControl?.pause()
    }

    /**
     * DLNA seek 指令：跳转到指定位置。
     * @param unit 时间单位（如 "REL_TIME" 表示相对时间）
     * @param target 目标时间字符串（如 "00:01:30"）
     */
    override fun seek(unit: String?, target: String?) {
        logger.i("seek: unit=$unit, target=$target")
        trace("seek", "unit=$unit,target=$target")
        super.seek(unit, target)
        try {
            mediaControl?.seek(ModelUtil.fromTimeString(target) * 1000)
        } catch (e: Exception) {
            logger.w("seek failed: $e")
        }
    }

    /** DLNA next 指令：切换到下一首 */
    override fun next() {
        super.next()
        val uri = nextURI
        val metadata = nextURIMetaData
        val stateBeforeNext = protocolTransportState
        if (uri != null) {
            previousURI = currentURI
            previousURIMetaData = currentURIMetaData
            setAVTransportURI(uri, metadata)
            if (stateBeforeNext == TransportState.PLAYING || stateBeforeNext == TransportState.PAUSED_PLAYBACK) {
                protocolTransportState = stateBeforeNext
            }
            mediaControl?.setUri(uri)
        }
        nextURI = null
        nextURIMetaData = null
        updateMediaInfo(_positionInfo.trackDuration ?: metadataDuration(currentURIMetaData))
    }

    /** 上一首的 URI 和元数据（用于 previous 操作） */
    private var previousURI: String? = null
    private var previousURIMetaData: String? = null

    /** DLNA previous 指令：切换到上一首 */
    override fun previous() {
        super.previous()
        val uri = previousURI
        val metadata = previousURIMetaData
        val stateBeforePrevious = protocolTransportState
        if (uri != null) {
            nextURI = currentURI
            nextURIMetaData = currentURIMetaData
            setAVTransportURI(uri, metadata)
            if (stateBeforePrevious == TransportState.PLAYING || stateBeforePrevious == TransportState.PAUSED_PLAYBACK) {
                protocolTransportState = stateBeforePrevious
            }
            mediaControl?.setUri(uri)
        }
        previousURI = null
        previousURIMetaData = null
    }

    /** DLNA stop 指令：停止播放，清空所有状态 */
    override fun stop() {
        logger.i("stop")
        trace("stop", "")
        protocolTransportState = TransportState.STOPPED
        super.stop()
        mediaControl?.stop()
        positionTracker.reset()
        forcedRelTime = null
        val duration = keepKnownDurationIfIncomingIsEmpty("00:00:00")
        updateMediaInfo(duration)
        _positionInfo = PositionInfo(1, duration, currentURIMetaData, currentURI, "00:00:00", "00:00:00", -1, -1)
    }

    /**
     * 调试用的文件追踪。
     * 将关键操作日志写入外部存储文件，方便离线分析 DLNA 协议交互问题。
     * 格式：时间戳|操作名|参数
     */
    private fun trace(action: String, message: String) {
        try {
            File(applicationContext.getExternalFilesDir(null), "dlna_trace.txt")
                .appendText("${System.currentTimeMillis()}|$action|$message\n")
        } catch (_: Exception) {
        }
    }
}
