package com.dlna.android.service

/**
 * DLNA MediaRenderer 服务的桥接接口。
 * 负责启动/停止 DLNA 设备发现和指令接收。
 */
interface DlnaRenderer {
    /** 启动 DLNA 渲染器，开始监听投屏指令 */
    fun start()

    /** 停止 DLNA 渲染器 */
    fun stop()

    /** 当前是否正在运行 */
    val isRunning: Boolean
}
