package com.android.cast.dlna.core.http

import android.content.Context
import com.android.cast.dlna.core.Utils

/**
 * 本地 HTTP 服务器接口。
 *
 * DLNA 渲染器需要提供一个 HTTP 服务器来响应控制点的媒体资源请求。
 * 当控制点发送播放指令时，会附带媒体文件的 URI；如果该 URI 指向渲染器本机，
 * 渲染器需要通过 HTTP 服务器将文件内容流式传输给控制点。
 */
interface HttpServer {
    /** 启动 HTTP 服务器（非阻塞，在后台线程运行） */
    fun startServer()

    /** 停止 HTTP 服务器，释放端口和线程资源 */
    fun stopServer()

    /** 服务器是否正在运行 */
    fun isRunning(): Boolean
}

/**
 * 本地 HTTP 服务器的包装类，使用委托模式（by delegation）将实际工作委托给具体实现。
 *
 * 默认使用 Jetty 作为 HTTP 服务器引擎，也支持切换为 NanoHTTPD（更轻量但功能较少）。
 *
 * @param context Android 上下文，用于获取 WiFi IP 地址
 * @param port HTTP 服务器监听端口，默认 8192
 * @param jetty true 使用 Jetty 实现，false 使用 NanoHTTPD 实现
 * @param httpServer 可注入的 HTTP 服务器实现（方便测试时替换）
 *
 * 使用示例：
 * ```
 * val server = LocalServer(context, port = 8192)
 * server.startServer()
 * val baseUrl = server.baseUrl  // "http://192.168.1.100:8192"
 * ```
 */
class LocalServer(
    context: Context,
    private val port: Int = 8192,
    jetty: Boolean = true,
    httpServer: HttpServer = if (jetty) JettyHttpServer(port) else NanoHttpServer(port),
) : HttpServer by httpServer {
    /** 设备在局域网中的 IP 地址，如 "192.168.1.100" */
    val ip: String = Utils.getWiFiIpAddress(context)

    /** HTTP 服务器的基础 URL，如 "http://192.168.1.100:8192" */
    val baseUrl: String = "http://$ip:$port"
}
