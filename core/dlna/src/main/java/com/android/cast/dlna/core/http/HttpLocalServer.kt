package com.android.cast.dlna.core.http

import android.text.TextUtils
import com.android.cast.dlna.core.Logger
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Response.Status.BAD_REQUEST
import fi.iki.elonen.NanoHTTPD.Response.Status.NOT_FOUND
import fi.iki.elonen.NanoHTTPD.Response.Status.OK
import fi.iki.elonen.NanoHTTPD.Response.Status.SERVICE_UNAVAILABLE
import org.eclipse.jetty.server.Server
import org.eclipse.jetty.servlet.ServletContextHandler
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException

// ------------------------------------------------
// ---- Jetty Http 实现（功能完整，推荐使用）
// ------------------------------------------------

/**
 * 基于 Eclipse Jetty 的 HTTP 服务器实现。
 *
 * Jetty 是一个成熟的 Java HTTP 服务器，支持 Servlet 规范，
 * 适合需要完整 HTTP 功能的场景。内部使用 QueuedThreadPool 管理线程。
 *
 * @param port 监听端口号
 */
internal class JettyHttpServer(port: Int) : HttpServer {
    private val logger = Logger.create("JettyHttpServer")
    private val server: Server = Server(port) // Jetty 内部有自带的 QueuedThreadPool

    init {
        // 优雅关闭：等待最多 1 秒让进行中的传输完成
        server.gracefulShutdown = 1000
    }

    @Synchronized
    override fun startServer() {
        if (!server.isStarted && !server.isStarting) {
            Thread {
                val context = ServletContextHandler()
                context.contextPath = "/"
                // 关闭 Jetty 内置的 gzip 压缩（媒体文件不需要压缩传输）
                context.setInitParameter("org.eclipse.jetty.servlet.Default.gzip", "false")
                // 将 ContentResourceServlet 注册到根路径，处理所有资源请求
                context.addServlet(ContentResourceServlet::class.java, "/")
                server.handler = context
                logger.i("JettyServer start.")
                try {
                    server.start()
                    server.join() // 阻塞当前线程直到服务器停止
                } catch (ex: Exception) {
                    ex.printStackTrace()
                    logger.e("Error", ex)
                } finally {
                    logger.i("JettyServer complete.")
                }
            }.start()
        }
    }

    @Synchronized
    override fun stopServer() {
        if (!server.isStopped && !server.isStopping) {
            try {
                server.stop()
            } catch (ex: Exception) {
                logger.e("Error", ex)
                ex.printStackTrace()
            } finally {
                logger.i("JettyServer stop.")
            }
        }
    }

    override fun isRunning(): Boolean = server.isRunning
}

// ------------------------------------------------
// ---- Nano Http 实现（轻量级备选方案）
// ------------------------------------------------

/**
 * 基于 NanoHTTPD 的轻量级 HTTP 服务器实现。
 *
 * NanoHTTPD 是一个单文件、零依赖的嵌入式 HTTP 服务器，
 * 适合资源受限或不需要完整 Servlet 功能的场景。
 *
 * 注意：NanoHTTPD 的 MIME 类型映射较为简单，如果遇到播放异常
 * 可考虑切换为 Jetty 实现。
 *
 * @param port 监听端口号
 */
internal class NanoHttpServer(port: Int) : NanoHTTPD(port), HttpServer {

    /** 文件扩展名到 MIME 类型的映射表 */
    private val mimeType = mutableMapOf(
        "jpg" to "image/*",
        "jpeg" to "image/*",
        "png" to "image/*",
        "mp3" to "audio/*",
        "mp4" to "video/*",
        "wav" to "video/*",
    )
    private val textPlain = "text/plain"

    override fun serve(session: IHTTPSession): Response {
        println("uri: " + session.uri)
        println("header: " + session.headers.toString())
        println("params: " + session.parms.toString())
        val uri = session.uri
        if (TextUtils.isEmpty(uri) || !uri.startsWith("/")) {
            return newChunkedResponse(BAD_REQUEST, textPlain, null)
        }
        val file = File(uri)
        if (!file.exists() || file.isDirectory) {
            return newChunkedResponse(NOT_FOUND, textPlain, null)
        }
        // 从文件路径中提取扩展名，查 MIME 映射表
        val type = uri.substring(uri.length.coerceAtMost(uri.lastIndexOf(".") + 1)).lowercase()
        var mimeType = mimeType[type]
        if (TextUtils.isEmpty(mimeType)) {
            mimeType = textPlain
        }
        return try {
            newChunkedResponse(OK, mimeType, FileInputStream(file))
        } catch (e: FileNotFoundException) {
            e.printStackTrace()
            newChunkedResponse(SERVICE_UNAVAILABLE, mimeType, null)
        }
    }

    override fun startServer() {
        try {
            if (!wasStarted()) start()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun stopServer() {
        stop()
    }

    override fun isRunning(): Boolean = wasStarted()
}
