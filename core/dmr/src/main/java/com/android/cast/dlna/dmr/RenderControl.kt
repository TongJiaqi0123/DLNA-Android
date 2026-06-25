package com.android.cast.dlna.dmr

import android.os.Parcel
import android.os.Parcelable
import android.os.Parcelable.Creator
import org.fourthline.cling.support.model.TransportState

/**
 * 渲染器播放控制接口。
 *
 * 定义了播放器最基本的操作，由 app 模块的 [PlayerRendererActivity.ExoPlayerRenderControl] 实现。
 * 与 [core:player] 模块的 [PlayerController] 不同，此接口是 DLNA 协议层专用，
 * 直接面向 Cling 框架的状态机调用，参数和语义更贴近 DLNA 协议规范。
 */
interface RenderControl {
    /** 当前播放位置（毫秒） */
    val currentPosition: Long
    /** 媒体总时长（毫秒） */
    val duration: Long

    /** 设置并准备播放指定 URI 的媒体 */
    fun setUri(uri: String)
    /**
     * 开始播放
     * @param speed 播放速率，默认 1.0（正常速度），部分控制点可能发送其他值
     */
    fun play(speed: Double? = 1.0)
    /** 暂停播放 */
    fun pause()
    /** 跳转到指定位置 */
    fun seek(millSeconds: Long)
    /** 停止播放 */
    fun stop()
    /** 获取当前渲染状态 */
    fun getState(): RenderState
}

/**
 * 渲染器状态枚举。
 *
 * 与 [PlaybackState] 类似但更简化，专注于 DLNA 协议需要的状态。
 * 通过 [toTransportState] 转换为 Cling 框架的 [TransportState]。
 */
enum class RenderState {
    IDLE, PREPARING, PLAYING, PAUSED, STOPPED, ERROR;

    /**
     * 转换为 DLNA 协议的传输状态。
     * Cling 框架使用 TransportState 来报告给控制点。
     */
    fun toTransportState(): TransportState {
        return when (this) {
            PLAYING -> TransportState.PLAYING
            PREPARING -> TransportState.TRANSITIONING
            PAUSED -> TransportState.PAUSED_PLAYBACK
            STOPPED, ERROR -> TransportState.STOPPED
            else -> TransportState.NO_MEDIA_PRESENT
        }
    }
}

/**
 * 投屏指令数据类，通过 Intent 在组件间传递。
 *
 * 当 DLNA 控制点发送播放指令时，[AvTransportControl] 将指令打包为 CastAction，
 * 通过 Intent extra 传递给 [BaseRendererActivity] 的子类。
 *
 * @property currentURI      当前要播放的媒体 URI
 * @property currentURIMetaData 当前媒体的元数据（DIDL-Lite XML）
 * @property nextURI         下一首的媒体 URI（可选，用于预加载）
 * @property nextURIMetaData 下一首的元数据
 * @property stop            非空时表示停止指令，Activity 收到后直接 finish
 */
class CastAction(
    var currentURI: String? = null,
    var currentURIMetaData: String? = null,
    var nextURI: String? = null,
    var nextURIMetaData: String? = null,
    var stop: String? = null,
    var isVideo: Boolean = false,
) : Parcelable {
    constructor(parcel: Parcel) : this(
        parcel.readString(),
        parcel.readString(),
        parcel.readString(),
        parcel.readString(),
        parcel.readString(),
        parcel.readInt() == 1
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(currentURI)
        parcel.writeString(currentURIMetaData)
        parcel.writeString(nextURI)
        parcel.writeString(nextURIMetaData)
        parcel.writeString(stop)
        parcel.writeInt(if (isVideo) 1 else 0)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Creator<CastAction> {
        override fun createFromParcel(parcel: Parcel): CastAction {
            return CastAction(parcel)
        }

        override fun newArray(size: Int): Array<CastAction?> {
            return arrayOfNulls(size)
        }
    }
}
