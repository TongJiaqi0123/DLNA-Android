package com.dlna.android.core.player

/**
 * 播放控制器接口，定义了播放器的全部控制操作。
 *
 * 这是播放模块的核心抽象，app 模块通过 [ExoPlayerController] 提供真实实现，
 * 测试时可以用 Fake 实现替换，实现播放逻辑与 UI 的完全解耦。
 *
 * 线程安全：所有方法应在主线程调用。
 */
interface PlayerController {
    /** 设置要播放的媒体 URI（自动触发准备流程） */
    fun setUri(uri: String)

    /** 开始/恢复播放 */
    fun play()

    /** 暂停播放 */
    fun pause()

    /** 停止播放并释放媒体资源 */
    fun stop()

    /**
     * 跳转到指定位置
     * @param ms 目标位置，单位毫秒
     */
    fun seekTo(ms: Long)

    /**
     * 切换到下一首
     * @param nextUri 下一首的媒体 URI
     */
    fun next(nextUri: String)

    /** 释放播放器资源，调用后不可再使用此控制器 */
    fun release()
}
