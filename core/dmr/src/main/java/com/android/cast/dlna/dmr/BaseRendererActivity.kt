package com.android.cast.dlna.dmr

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.appcompat.app.AppCompatActivity
import com.android.cast.dlna.dmr.service.keyExtraCastAction

/**
 * 渲染器 Activity 基类，负责与 [DLNARendererService] 的生命周期绑定。
 *
 * 所有需要访问 DLNA 渲染器服务的 Activity 都应继承此类。
 * 它自动处理：
 * 1. 通过 ServiceConnection 绑定到 DLNARendererService
 * 2. 接收并解析 CastAction（播放指令）
 * 3. 在 Activity 销毁时自动解绑并清理播放器引用
 *
 * 子类通过 [rendererService] 访问服务实例，通过 [onServiceConnected] 回调
 * 在服务就绪后执行初始化逻辑。
 *
 * 注意：如果收到的是 stop 指令（CastAction.stop 不为空），Activity 会直接 finish。
 */
abstract class BaseRendererActivity : AppCompatActivity() {
    /** 已绑定的 DLNA 渲染器服务实例，未绑定时为 null */
    protected var rendererService: DLNARendererService? = null
        private set

    /** 服务连接回调 */
    private val serviceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            // 从 Binder 中提取服务实例
            rendererService = (service as RendererServiceBinder).service
            onServiceConnected()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            rendererService = null
        }
    }

    /**
     * 服务连接成功后的回调，子类可覆写以执行初始化。
     * 此时 [rendererService] 已可用。
     */
    open fun onServiceConnected() {}

    /** 从 Intent 中提取 CastAction（投屏指令） */
    protected val castAction: CastAction?
        get() = intent.getParcelableExtra(keyExtraCastAction)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 如果是 stop 指令，直接关闭 Activity
        if (!castAction?.stop.isNullOrBlank()) {
            finish()
            return
        }
        // 绑定 DLNA 渲染器服务
        bindService(Intent(this, DLNARendererService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)
        intent = newIntent
        // 收到新的 stop 指令时关闭
        if (!castAction?.stop.isNullOrBlank()) {
            finish()
        }
    }

    override fun onDestroy() {
        unbindService(serviceConnection)
        // 解除播放器绑定，让服务知道当前没有活跃的播放器
        rendererService?.bindRealPlayer(null)
        super.onDestroy()
    }
}
