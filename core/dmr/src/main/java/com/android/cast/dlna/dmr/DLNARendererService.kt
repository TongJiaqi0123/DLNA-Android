package com.android.cast.dlna.dmr

import android.content.Context
import android.content.Intent
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.IBinder
import com.android.cast.dlna.core.Utils
import com.android.cast.dlna.core.getLogger
import com.android.cast.dlna.dmr.service.AVTransportController
import com.android.cast.dlna.dmr.service.AVTransportServiceImpl
import com.android.cast.dlna.dmr.service.AudioControl
import com.android.cast.dlna.dmr.service.AudioRenderController
import com.android.cast.dlna.dmr.service.AudioRenderServiceImpl
import com.android.cast.dlna.dmr.service.AvTransportControl
import org.fourthline.cling.UpnpServiceConfiguration
import org.fourthline.cling.android.AndroidUpnpServiceConfiguration
import org.fourthline.cling.android.AndroidUpnpServiceImpl
import org.fourthline.cling.binding.annotations.AnnotationLocalServiceBinder
import org.fourthline.cling.model.DefaultServiceManager
import org.fourthline.cling.model.action.ActionException
import org.fourthline.cling.model.ValidationException
import org.fourthline.cling.model.meta.DeviceDetails
import org.fourthline.cling.model.meta.DeviceIdentity
import org.fourthline.cling.model.meta.LocalDevice
import org.fourthline.cling.model.meta.LocalService
import org.fourthline.cling.model.meta.ManufacturerDetails
import org.fourthline.cling.model.meta.ModelDetails
import org.fourthline.cling.model.types.UDADeviceType
import org.fourthline.cling.model.types.UDAServiceId
import org.fourthline.cling.model.types.UDN
import org.fourthline.cling.model.types.UnsignedIntegerFourBytes
import org.fourthline.cling.support.avtransport.lastchange.AVTransportLastChangeParser
import org.fourthline.cling.support.avtransport.lastchange.AVTransportVariable
import org.fourthline.cling.support.connectionmanager.ConnectionManagerService
import org.fourthline.cling.support.lastchange.LastChangeAwareServiceManager
import org.fourthline.cling.support.model.Channel
import org.fourthline.cling.support.model.ConnectionInfo
import org.fourthline.cling.support.model.ProtocolInfo
import org.fourthline.cling.support.model.ProtocolInfos
import org.fourthline.cling.support.model.TransportStatus
import org.fourthline.cling.model.types.csv.CSV
import org.fourthline.cling.model.types.csv.CSVUnsignedIntegerFourBytes
import org.fourthline.cling.support.renderingcontrol.lastchange.ChannelVolume
import org.fourthline.cling.support.renderingcontrol.lastchange.RenderingControlLastChangeParser
import org.fourthline.cling.support.renderingcontrol.lastchange.RenderingControlVariable.Volume
import java.io.IOException
import java.util.UUID

/**
 * DLNA 渲染器 Android 服务。
 *
 * 这是整个 DLNA 投屏功能的核心服务，继承自 Cling 的 [AndroidUpnpServiceImpl]，
 * 负责：
 *
 * 1. **UPnP 设备注册**：创建一个 MediaRenderer 类型的 UPnP 设备，注册到局域网中，
 *    使 DLNA 控制点（如 QQ 音乐、网易云音乐）能够发现本设备。
 *
 * 2. **服务注册**：注册三个 UPnP 服务：
 *    - ConnectionManager（连接管理，DLNA 标准必须）
 *    - AVTransport（媒体传输控制：播放/暂停/停止/跳转/切歌）
 *    - RenderingControl（渲染控制：音量/静音）
 *
 * 3. **播放器绑定**：管理 [RenderControl] 的绑定/解绑，将 DLNA 指令转发给真实播放器。
 *
 * 4. **状态通知**：通过 LastChange 机制主动向控制点推送播放状态变化。
 *
 * 服务通过 [startService] 静态方法启动，返回 START_STICKY 确保系统不会轻易杀死。
 */
open class DLNARendererService : AndroidUpnpServiceImpl() {
    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "dlna_renderer_service"
        private const val NOTIFICATION_ID = 1001

        fun supportedSinkProtocolInfo(): ProtocolInfos = ProtocolInfos(
            ProtocolInfo("http-get:*:audio/mpeg:*"),
            ProtocolInfo("http-get:*:audio/mp4:*"),
            ProtocolInfo("http-get:*:audio/aac:*"),
            ProtocolInfo("http-get:*:audio/flac:*"),
            ProtocolInfo("http-get:*:audio/x-flac:*"),
            ProtocolInfo("http-get:*:audio/wav:*"),
            ProtocolInfo("http-get:*:audio/x-wav:*"),
            ProtocolInfo("http-get:*:application/octet-stream:*")
        )

        fun defaultConnectionInfo(): ConnectionInfo = ConnectionInfo(
            0,
            0,
            0,
            null,
            null,
            -1,
            ConnectionInfo.Direction.Input,
            ConnectionInfo.Status.Unknown
        )

        fun createConnectionManagerService(): ConnectionManagerService =
            object : ConnectionManagerService(
                ProtocolInfos(),
                supportedSinkProtocolInfo()
            ) {
                override fun getCurrentConnectionIDs(): CSV<UnsignedIntegerFourBytes> =
                    CSVUnsignedIntegerFourBytes()

                @Throws(ActionException::class)
                override fun getCurrentConnectionInfo(connectionID: Int): ConnectionInfo =
                    if (connectionID == 0) defaultConnectionInfo() else super.getCurrentConnectionInfo(connectionID)
            }

        /**
         * 启动 DLNA 渲染器服务。
         * 通常在 MainActivity.onCreate() 中调用。
         */
        fun startService(context: Context) {
            val intent = Intent(context, DLNARendererService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.applicationContext.startForegroundService(intent)
            } else {
                context.applicationContext.startService(intent)
            }
        }
    }

    private val logger = getLogger("RendererService")
    private val serviceBinder = RendererServiceBinderWrapper()

    /** AV 传输控制（播放/暂停/停止/跳转/切歌） */
    private lateinit var avTransportControl: AvTransportControl

    /** 音频控制（音量/静音） */
    private lateinit var audioControl: AudioControl

    /** 本机创建的 UPnP 设备，用于在局域网中广播和注销 */
    private var localDevice: LocalDevice? = null

    override fun createConfiguration(): UpnpServiceConfiguration {
        return object : AndroidUpnpServiceConfiguration() {
            // UPnP 设备存活通知间隔：每 5 秒向局域网广播一次"我还活着"
            override fun getAliveIntervalMillis(): Int = 5 * 1000
        }
    }

    override fun onCreate() {
        logger.i("DLNARendererService create.")
        startForeground(NOTIFICATION_ID, createNotification())
        super.onCreate()
        avTransportControl = AVTransportController(applicationContext)
        audioControl = AudioRenderController(applicationContext)
        try {
            localDevice = createRendererDevice(Utils.getHttpBaseUrl(applicationContext))
            upnpService.registry.addDevice(localDevice)
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
        }
    }

    /** START_STICKY：服务被系统杀死后会自动重启 */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "DLNA 接收服务",
                NotificationManager.IMPORTANCE_LOW
            )
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
        val icon = applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.stat_sys_data_bluetooth
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(icon)
            .setContentTitle("DLNA 接收服务运行中")
            .setContentText("等待音乐 App 投送到此设备")
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent): IBinder? = serviceBinder

    override fun onDestroy() {
        logger.w("DLNARendererService destroy.")
        localDevice?.also { device ->
            upnpService.registry.removeDevice(device)
        }
        // 清除播放器绑定，避免内存泄漏
        (avTransportControl as? AVTransportController)?.mediaControl = null
        super.onDestroy()
    }

    /**
     * 创建 DLNA MediaRenderer 本地设备。
     *
     * 设备信息包括：
     * - UDN（唯一设备名）：基于设备型号和 IP 生成，确保同一设备重启后 UDN 不变
     * - 设备类型：MediaRenderer v1（DLNA 标准设备类型）
     * - 三个 UPnP 服务：ConnectionManager、AVTransport、RenderingControl
     */
    @Throws(ValidationException::class, IOException::class)
    protected fun createRendererDevice(baseUrl: String): LocalDevice {
        // 生成确定性 UDN：相同设备信息始终生成相同 UUID
        val info = "DLNA_MediaPlayer-$baseUrl-${Build.MODEL}-${Build.MANUFACTURER}"
        val udn = try {
            UDN(UUID.nameUUIDFromBytes(info.toByteArray()))
        } catch (ex: Exception) {
            UDN(UUID.randomUUID())
        }
        logger.i("create local device: [MediaRenderer][${udn.identifierString.split("-").last()}]($baseUrl)")

        return LocalDevice(
            DeviceIdentity(udn),
            UDADeviceType("MediaRenderer", 1),
            DeviceDetails(
                "DMR (${Build.MODEL})",  // 设备友好名称
                ManufacturerDetails(Build.MANUFACTURER),
                ModelDetails("DLNA-Android", "DLNA Media Renderer", "1.0")
            ),
            createServices()
        )
    }

    /**
     * 创建并注册三个 UPnP 服务。
     *
     * - ConnectionManager：管理 UPnP 连接（DLNA 标准必须的服务）
     * - AVTransport：媒体传输控制，使用 LastChange 机制推送状态变化
     * - RenderingControl：渲染控制（音量/静音），同样使用 LastChange 机制
     */
    private fun createServices(): Array<LocalService<*>> {
        val binder = AnnotationLocalServiceBinder()

        // ConnectionManager 服务（连接管理，功能简单）
        @Suppress("UNCHECKED_CAST")
        val connectionManager = binder.read(ConnectionManagerService::class.java) as LocalService<ConnectionManagerService>
        connectionManager.manager = object : DefaultServiceManager<ConnectionManagerService>(
            connectionManager,
            ConnectionManagerService::class.java
        ) {
            override fun createServiceInstance(): ConnectionManagerService =
                createConnectionManagerService()
        }

        // AVTransport 服务（核心：播放/暂停/停止/跳转/切歌）
        @Suppress("UNCHECKED_CAST")
        val avTransport = binder.read(AVTransportServiceImpl::class.java) as LocalService<AVTransportServiceImpl>
        avTransport.manager = object : LastChangeAwareServiceManager<AVTransportServiceImpl>(
            avTransport,
            AVTransportServiceImpl::class.java,
            AVTransportLastChangeParser()
        ) {
            override fun createServiceInstance(): AVTransportServiceImpl = AVTransportServiceImpl(avTransportControl as AVTransportController)
        }

        // RenderingControl 服务（音量/静音控制）
        @Suppress("UNCHECKED_CAST")
        val renderingControl = binder.read(AudioRenderServiceImpl::class.java) as LocalService<AudioRenderServiceImpl>
        renderingControl.manager = object : DefaultServiceManager<AudioRenderServiceImpl>(
            renderingControl,
            AudioRenderServiceImpl::class.java
        ) {
            override fun createServiceInstance(): AudioRenderServiceImpl = AudioRenderServiceImpl(audioControl)
        }

        return arrayOf(connectionManager, avTransport, renderingControl)
    }

    /**
     * 绑定真实播放器。
     *
     * 由 [BaseRendererActivity] 的子类在 Activity 启动后调用，
     * 将 ExoPlayer 的控制接口注入到 AVTransportController 中。
     * 传 null 表示解绑（Activity 销毁时）。
     */
    fun bindRealPlayer(control: RenderControl?) {
        (avTransportControl as? AVTransportController)?.mediaControl = control
    }

    /**
     * 向 DLNA 控制点通知 AVTransport 的状态变化（完整快照）。
     *
     * 通过 LastChange 机制将 TransportState、MediaInfo、PositionInfo 等
     * 一次性推送给控制点。控制点收到后会更新 UI（如显示当前播放状态）。
     *
     * @param state 要通知的渲染状态，null 时不更新状态（只推送当前状态快照）
     */
    fun notifyAvTransportLastChange(state: RenderState? = null) {
        val service = localDevice?.findService(UDAServiceId("AVTransport")) ?: return
        val manager = service.manager
        val implementation = manager?.implementation as? AVTransportServiceImpl ?: return
        val lastChangeManager = manager as? LastChangeAwareServiceManager ?: return
        try {
            implementation.lastChange.reset()
            implementation.appendCurrentState(implementation.lastChange, UnsignedIntegerFourBytes(0))
            state?.let {
                implementation.lastChange.setEventedValue(
                    0,
                    AVTransportVariable.TransportState(it.toTransportState())
                )
            }
            lastChangeManager.fireLastChange()
        } catch (ex: Exception) {
            logger.w("notify AVTransport LastChange failed: $ex")
        }
    }

    /**
     * 向控制点同时通知播放状态和播放位置。
     *
     * 与 [notifyAvTransportLastChange] 不同，此方法额外携带 Position 信息，
     * 用于播放/暂停等操作后立即同步位置，避免控制点位置显示延迟。
     */
    fun notifyAvTransportStateAndPositionLastChange(state: RenderState? = null, position: String? = null, duration: String? = null) {
        val service = localDevice?.findService(UDAServiceId("AVTransport")) ?: return
        val manager = service.manager
        val implementation = manager?.implementation as? AVTransportServiceImpl ?: return
        val lastChangeManager = manager as? LastChangeAwareServiceManager ?: return
        try {
            implementation.lastChange.reset()
            implementation.appendCurrentState(implementation.lastChange, UnsignedIntegerFourBytes(0))
            state?.let {
                implementation.lastChange.setEventedValue(
                    0,
                    AVTransportVariable.TransportState(it.toTransportState())
                )
            }
            if (position != null && duration != null) {
                (avTransportControl as? AVTransportController)?.updatePosition(position, duration)
                implementation.lastChange.setEventedValue(
                    0,
                    AVTransportVariable.RelativeTimePosition(position),
                    AVTransportVariable.AbsoluteTimePosition(position),
                    AVTransportVariable.CurrentTrackDuration(duration),
                    AVTransportVariable.CurrentMediaDuration(duration)
                )
            }
            lastChangeManager.fireLastChange()
        } catch (ex: Exception) {
            logger.w("notify AVTransport state with position LastChange failed: $ex")
        }
    }

    /** 标记播放结束，并把 STOPPED + 最终位置一次性同步给控制点 */
    fun markPlaybackEndedAndNotify(duration: String) {
        (avTransportControl as? AVTransportController)?.markPlaybackEnded(duration)
        notifyAvTransportStateAndPositionLastChange(RenderState.STOPPED, duration, duration)
    }

    /** 仅通知传输状态变化（不携带位置信息） */
    private fun notifyAvTransportTransportStateLastChange(state: RenderState? = null) {
        val service = localDevice?.findService(UDAServiceId("AVTransport")) ?: return
        val manager = service.manager
        val implementation = manager?.implementation as? AVTransportServiceImpl ?: return
        val lastChangeManager = manager as? LastChangeAwareServiceManager ?: return
        val transportState = state?.toTransportState() ?: avTransportControl.transportInfo.currentTransportState
        try {
            implementation.lastChange.reset()
            implementation.lastChange.setEventedValue(
                0,
                AVTransportVariable.TransportState(transportState),
                AVTransportVariable.TransportStatus(TransportStatus.OK),
                AVTransportVariable.TransportPlaySpeed("1"),
                AVTransportVariable.CurrentTransportActions(avTransportControl.currentTransportActions)
            )
            lastChangeManager.fireLastChange()
        } catch (ex: Exception) {
            logger.w("notify AVTransport transport state LastChange failed: $ex")
        }
    }

    /** 仅通知播放位置变化（不携带传输状态） */
    fun notifyAvTransportPositionLastChange(position: String, duration: String) {
        val service = localDevice?.findService(UDAServiceId("AVTransport")) ?: return
        val manager = service.manager
        val implementation = manager?.implementation as? AVTransportServiceImpl ?: return
        val lastChangeManager = manager as? LastChangeAwareServiceManager ?: return
        try {
            (avTransportControl as? AVTransportController)?.updatePosition(position, duration)
            implementation.lastChange.reset()
            implementation.appendCurrentState(implementation.lastChange, UnsignedIntegerFourBytes(0))
            implementation.lastChange.setEventedValue(
                0,
                AVTransportVariable.TransportState(avTransportControl.transportInfo.currentTransportState),
                AVTransportVariable.TransportStatus(TransportStatus.OK),
                AVTransportVariable.TransportPlaySpeed("1"),
                AVTransportVariable.CurrentTransportActions(avTransportControl.currentTransportActions),
                AVTransportVariable.RelativeTimePosition(position),
                AVTransportVariable.AbsoluteTimePosition(position),
                AVTransportVariable.CurrentTrackDuration(duration),
                AVTransportVariable.CurrentMediaDuration(duration)
            )
            lastChangeManager.fireLastChange()
        } catch (ex: Exception) {
            logger.w("notify AVTransport position LastChange failed: $ex")
        }
    }

    /** 通知当前完整状态（供控制点主动查询后刷新用） */
    private fun notifyAvTransportCurrentState() {
        val service = localDevice?.findService(UDAServiceId("AVTransport")) ?: return
        val manager = service.manager
        val implementation = manager?.implementation as? AVTransportServiceImpl ?: return
        val lastChangeManager = manager as? LastChangeAwareServiceManager ?: return
        try {
            implementation.lastChange.reset()
            implementation.appendCurrentState(implementation.lastChange, UnsignedIntegerFourBytes(0))
            lastChangeManager.fireLastChange()
        } catch (ex: Exception) {
            logger.w("notify AVTransport LastChange failed: $ex")
        }
    }

    /** 通知音量变化给控制点 */
    fun notifyRenderControlLastChange(volume: Int) {
        val manager = localDevice?.findService(UDAServiceId("RenderingControl"))?.manager
        (manager?.implementation as? AudioRenderServiceImpl)?.lastChange?.setEventedValue(0, Volume(ChannelVolume(Channel.Master, volume)))
        (manager as? LastChangeAwareServiceManager)?.fireLastChange()
    }

    // ---- Binder 包装器 ----

    /**
     * 服务 Binder 包装器，继承 Cling 的 Binder 并实现 [RendererServiceBinder] 接口。
     * Activity 通过此 Binder 获取 [DLNARendererService] 实例的引用。
     */
    protected inner class RendererServiceBinderWrapper : AndroidUpnpServiceImpl.Binder(), RendererServiceBinder {
        override val service: DLNARendererService
            get() = this@DLNARendererService
    }
}

/** 服务 Binder 接口，供 BaseRendererActivity 获取服务实例 */
interface RendererServiceBinder {
    val service: DLNARendererService
}
