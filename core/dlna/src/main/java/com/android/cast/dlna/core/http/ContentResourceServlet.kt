package com.android.cast.dlna.core.http

import org.eclipse.jetty.servlet.DefaultServlet
import org.eclipse.jetty.util.resource.FileResource
import org.eclipse.jetty.util.resource.Resource
import java.io.File

/**
 * 基于 Jetty 的本地 HTTP 资源服务 Servlet。
 *
 * 将本地文件系统路径映射为 HTTP 资源，供 DLNA 控制点（如音乐 App）通过网络访问
 * 设备上的媒体文件。当控制点请求一个 URI 时，Servlet 将其视为本地文件路径，
 * 如果文件存在则返回对应的 Resource，否则返回 null（Jetty 会自动返回 404）。
 *
 * 用法：注册到 Jetty ServletContextHandler 的根路径 "/"，即可通过
 * http://设备IP:端口/本地文件路径 访问媒体文件。
 */
internal open class ContentResourceServlet : DefaultServlet() {
    override fun getResource(pathInContext: String): Resource? {
        return try {
            // 将请求路径直接当作本地文件路径处理
            // 例如请求 "/storage/emulated/0/Music/song.mp3" → 返回该文件的 Resource
            File(pathInContext).takeIf { it.exists() }?.let { FileResource.newResource(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /** 用于音频资源的 Servlet（目前行为与父类相同，预留扩展点） */
    class VideoResourceServlet : ContentResourceServlet()

    /** 用于视频资源的 Servlet（目前行为与父类相同，预留扩展点） */
    class AudioResourceServlet : ContentResourceServlet()
}
