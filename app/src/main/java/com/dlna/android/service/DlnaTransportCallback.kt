package com.dlna.android.service

/**
 * DLNA 传输层回调接口。
 * 当外部投屏端（如网易云音乐）发送 DLNA 指令时，通过此接口通知应用层。
 *
 * 实现方应将这些回调翻译为 [com.dlna.android.core.player.PlayerController] 调用。
 */
interface DlnaTransportCallback {

    /**
     * 设置播放 URI（SetAVTransportURI）。
     * @param uri 音频/视频地址
     * @param metadata DLNA 协议的元数据 XML（可选，用于提取标题/艺术家等）
     */
    fun onSetUri(uri: String, metadata: String?)

    /** 播放（Play） */
    fun onPlay()

    /** 暂停（Pause） */
    fun onPause()

    /** 停止（Stop） */
    fun onStop()

    /**
     * 跳转（Seek）。
     * @param targetSeconds 目标位置（秒），DLNA 协议用秒为单位
     */
    fun onSeek(targetSeconds: Long)

    /** 下一曲（Next） */
    fun onNext()

    /** 上一曲（Previous） */
    fun onPrevious()

    /** 获取当前播放状态信息（GetTransportInfo / GetPositionInfo 的响应数据） */
    fun onGetTransportInfo(): TransportInfo

    /** 获取当前播放位置信息 */
    fun onGetPositionInfo(): PositionInfo
}

/**
 * DLNA 传输状态信息（对应 GetTransportInfo 响应）。
 */
data class TransportInfo(
    /** 当前播放状态：PLAYING / PAUSED / STOPPED / TRANSITIONING / NO_MEDIA */
    val transportState: String,
    /** 播放状态详情 */
    val transportStatus: String = "OK"
)

/**
 * DLNA 播放位置信息（对应 GetPositionInfo 响应）。
 */
data class PositionInfo(
    /** 当前播放位置（秒） */
    val trackDurationSeconds: Long,
    /** 当前播放位置（秒） */
    val relTimeSeconds: Long,
    /** 绝对时间（秒） */
    val absTimeSeconds: Long = 0
)
