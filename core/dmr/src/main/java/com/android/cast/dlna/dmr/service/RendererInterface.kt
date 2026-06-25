package com.android.cast.dlna.dmr.service

import android.content.Context
import android.content.Intent
import com.android.cast.dlna.core.Logger
import com.android.cast.dlna.dmr.CastAction
import org.fourthline.cling.model.types.UnsignedIntegerTwoBytes
import org.fourthline.cling.support.avtransport.AVTransportException
import org.fourthline.cling.model.types.ErrorCode.INVALID_ARGS
import org.fourthline.cling.support.model.DeviceCapabilities
import org.fourthline.cling.support.model.MediaInfo
import org.fourthline.cling.support.model.PositionInfo
import org.fourthline.cling.support.model.TransportAction
import org.fourthline.cling.support.model.TransportInfo
import org.fourthline.cling.support.model.TransportSettings

/** DLNA Action 常量：设置 AV 传输 URI 的广播 Action（音频） */
const val actionSetAvTransport = "com.dlna.action.SetAvTransport"

/** DLNA Action 常量：设置 AV 传输 URI 的广播 Action（视频） */
const val actionSetAvTransportVideo = "com.dlna.action.SetAvTransportVideo"

/** 从 DIDL-Lite 元数据中判断是否为视频 */
fun isVideoMetadata(metadata: String?): Boolean {
    if (metadata.isNullOrBlank()) return false
    // 检查 protocolInfo 中的 MIME 类型
    if (Regex("""protocolInfo="[^"]*:[^"]*:(video/[^"]*):[^"]*"""").find(metadata) != null) return true
    // 检查 upnp:class
    if (Regex("""<upnp:class>[^<]*videoItem[^<]*</upnp:class>""", RegexOption.IGNORE_CASE).find(metadata) != null) return true
    return false
}

/** Intent extra key：携带 CastAction 对象 */
const val keyExtraCastAction = "extra.castAction"

/** 渲染器控制标记接口，AvTransportControl 和 AudioControl 的共同父接口 */
interface RendererControl

/**
 * AVTransport 控制接口，定义了 DLNA 媒体传输的全部控制操作。
 *
 * 默认实现提供了基本的日志记录和启动 CastActivity 的逻辑。
 * [AVTransportController] 覆写这些方法，添加真实的播放器控制逻辑。
 *
 * 工作流程：
 * 1. 控制点（QQ音乐）通过 UPnP 协议发送 setAVTransportURI 指令
 * 2. Cling 框架调用 [setAVTransportURI] 方法
 * 3. 默认实现通过 startActivity 启动 [PlayerRendererActivity]
 * 4. Activity 启动后注入真实的 [RenderControl]，后续指令直接操作播放器
 */
interface AvTransportControl : RendererControl {
    val logger: Logger
    val applicationContext: Context

    /**
     * 设置媒体 URI。
     * 如果当前没有活跃的播放 Activity，会通过 startActivity 启动一个。
     */
    fun setAVTransportURI(currentURI: String, currentURIMetaData: String?) {
        logger.i("setAVTransportURI: currentURI=$currentURI")
        currentURIMetaData?.let { logger.i("setAVTransportURI: currentURIMetaData=$it") }
        if (currentURI.isBlank()) {
            throw AVTransportException(INVALID_ARGS, "CurrentURI can not be null or empty")
        }
        startCastActivity {
            this.currentURI = currentURI
            this.currentURIMetaData = currentURIMetaData
        }
    }

    /** 设置下一首的媒体 URI（用于预加载） */
    fun setNextAVTransportURI(nextURI: String, nextURIMetaData: String?) {
        logger.i("setNextAVTransportURI: nextURI=$nextURI")
        nextURIMetaData?.let { logger.i("setNextAVTransportURI: nextURIMetaData=$it") }
        startCastActivity {
            this.nextURI = nextURI
            this.nextURIMetaData = nextURIMetaData
        }
    }

    /**
     * 启动投屏 Activity。
     * 将播放指令打包为 [CastAction]，通过 Intent 传递给 BaseRendererActivity 的子类。
     */
    private fun startCastActivity(content: CastAction.() -> Unit) {
        val castAction = CastAction()
        content(castAction)
        val isVideo = isVideoMetadata(castAction.currentURIMetaData)
        val action = if (isVideo) actionSetAvTransportVideo else actionSetAvTransport
        castAction.isVideo = isVideo
        applicationContext.startActivity(Intent(action).apply {
            putExtra(keyExtraCastAction, castAction)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun setPlayMode(newPlayMode: String?) {
        logger.i("setPlayMode: newPlayMode=$newPlayMode")
    }

    fun play(speed: String?) {
        logger.i("play: speed=$speed")
    }

    fun pause() {
        logger.i("pause")
    }

    fun seek(unit: String?, target: String?) {
        logger.i("seek: unit=$unit, target=$target")
    }

    fun previous() {
        logger.i("previous")
    }

    fun next() {
        logger.i("next")
    }

    fun stop() {
        logger.i("stop")
    }

    val currentTransportActions: Array<TransportAction>
    val deviceCapabilities: DeviceCapabilities
    val mediaInfo: MediaInfo
    val positionInfo: PositionInfo
    val transportInfo: TransportInfo
    val transportSettings: TransportSettings
}

/**
 * 音频控制接口，定义了 DLNA 音量/静音控制操作。
 *
 * 默认实现只记录日志，[AudioRenderController] 提供真实的系统音量控制。
 */
interface AudioControl : RendererControl {
    val logger: Logger
    fun setMute(channelName: String, desiredMute: Boolean) {
        logger.i("setMute: $desiredMute")
    }
    fun getMute(channelName: String): Boolean
    fun setVolume(channelName: String, desiredVolume: UnsignedIntegerTwoBytes) {
        logger.i("setVolume: ${desiredVolume.value}")
    }
    fun getVolume(channelName: String): UnsignedIntegerTwoBytes
}
