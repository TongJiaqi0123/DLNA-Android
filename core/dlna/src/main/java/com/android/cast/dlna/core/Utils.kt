package com.android.cast.dlna.core

import android.Manifest.permission
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.ConnectivityManager
import android.net.Uri
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore.MediaColumns
import android.provider.MediaStore.Video
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * DLNA 模块通用工具类。
 *
 * 提供 WiFi 网络信息获取、URI 转文件路径等基础能力。
 */
object Utils {
    // ---- WiFi 状态常量 ----
    private const val UNKNOWN = "<unknown>"
    private const val WIFI_DISABLED = "<disabled>"
    private const val WIFI_NO_CONNECT = "<not connect>"
    private const val PERMISSION_DENIED = "<permission denied>"

    /**
     * 获取设备在 WiFi 网络中的 IPv4 地址。
     *
     * 根据 Android 版本使用不同的 API：
     * - Android Q（API 29）以下：通过 WifiManager.connectionInfo 获取
     * - Android Q 及以上：通过 ConnectivityManager 获取（新 API，不需要位置权限）
     *
     * @return IP 地址字符串，如 "192.168.1.100"；未连接 WiFi 时返回空字符串
     */
    fun getWiFiIpAddress(context: Context): String {
        var ipAddress = 0
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            ipAddress = wifiManager.connectionInfo.ipAddress
        } else {
            val connectivityManager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            connectivityManager.run {
                activeNetwork?.let { network ->
                    (getNetworkCapabilities(network)?.transportInfo as? WifiInfo)?.let { wifiInfo ->
                        ipAddress = wifiInfo.ipAddress
                    }
                }
            }
        }
        if (ipAddress == 0) return getNetworkInterfaceIpAddress()
        // Android 的 ipAddress 是一个 32 位整数，需要按字节拆分为点分十进制
        return (ipAddress and 0xFF).toString() + "." + (ipAddress shr 8 and 0xFF) + "." + (ipAddress shr 16 and 0xFF) + "." + (ipAddress shr 24 and 0xFF)
    }

    private fun getNetworkInterfaceIpAddress(): String {
        val candidates = NetworkInterface.getNetworkInterfaces().toList().flatMap { networkInterface ->
            networkInterface.inetAddresses.toList().mapNotNull { address ->
                if (!address.isLoopbackAddress && address is Inet4Address) {
                    networkInterface.name to address.hostAddress
                } else {
                    null
                }
            }
        }
        return candidates.firstOrNull { it.first.startsWith("wlan") }?.second
            ?: candidates.firstOrNull()?.second
            ?: ""
    }

    /**
     * 获取当前连接的 WiFi 网络名称（SSID）。
     *
     * 权限要求：
     * - Android O 及以上需要 ACCESS_FINE_LOCATION 和 ACCESS_WIFI_STATE
     *
     * @return WiFi 名称，或状态描述字符串（如 "<disabled>"、"<not connect>"、"<permission denied>"）
     */
    fun getWiFiName(context: Context): String {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!wifiManager.isWifiEnabled) return WIFI_DISABLED
        val wifiInfo = wifiManager.connectionInfo ?: return WIFI_NO_CONNECT
        return if (wifiInfo.ssid == WifiManager.UNKNOWN_SSID) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (context.checkSelfPermission(permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    if (wifiManager.configuredNetworks != null) {
                        for (config in wifiManager.configuredNetworks) {
                            if (config.networkId == wifiInfo.networkId) {
                                return config.SSID.replace("\"".toRegex(), "")
                            }
                        }
                    }
                } else {
                    PERMISSION_DENIED
                }
            } else {
                return WIFI_NO_CONNECT
            }
            UNKNOWN
        } else {
            wifiInfo.ssid.replace("\"".toRegex(), "")
        }
    }

    /**
     * 构造本地 HTTP 服务器的基础 URL。
     * @param port 端口号，默认 9091
     * @return 如 "http://192.168.1.100:9091/"
     */
    fun getHttpBaseUrl(context: Context, port: Int = 9091) = "http://${getWiFiIpAddress(context)}:$port/"

    // ---- URI / 文件路径转换 ----

    /**
     * 将 Android Content URI 或文件 URI 转换为本地文件对象。
     *
     * 支持三种 URI 格式：
     * 1. DocumentProvider URI（content://com.android.providers.downloads.documents/...）
     * 2. 普通 Content URI（content://media/external/...）
     * 3. 文件 URI（file:///storage/emulated/0/...）
     *
     * @return 本地文件对象，无法转换时返回 null
     */
    fun parseUri2File(context: Context, uri: Uri): File? {
        return if (DocumentsContract.isDocumentUri(context, uri)) {
            // DocumentProvider URI：先提取 document ID，再判断存储类型
            val docId = DocumentsContract.getDocumentId(uri)
            val split = docId.split(":".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            val type = split[0]
            val path = if ("primary".equals(type, ignoreCase = true)) {
                // 主存储（内部存储）
                Environment.getExternalStorageDirectory().toString() + "/" + split[1]
            } else if ("raw".equals(type, ignoreCase = true)) {
                // 原始路径（某些文件管理器直接返回完整路径）
                split[1]
            } else {
                // 其他存储类型，通过 ContentResolver 查询实际路径
                getDataColumn(context, Video.Media.EXTERNAL_CONTENT_URI, "${MediaColumns._ID}=?", arrayOf(split[1]))
            }
            path?.let { File(it) }
        } else if ("content".equals(uri.scheme, ignoreCase = true)) {
            // 普通 Content URI：通过 ContentResolver 查询 DATA 列获取文件路径
            getDataColumn(context, uri)?.let { File(it) }
        } else if ("file".equals(uri.scheme, ignoreCase = true)) {
            // 文件 URI：直接提取路径
            uri.path?.let { File(it) }
        } else {
            null
        }
    }

    /**
     * 从 ContentResolver 查询结果中提取文件路径（DATA 列）。
     *
     * @return 文件路径字符串，查询失败时返回 null
     */
    private fun getDataColumn(context: Context, uri: Uri, selection: String? = null, selectionArgs: Array<String>? = null): String? {
        val projection = arrayOf(MediaColumns.DATA)
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, projection, selection, selectionArgs, null)
            if (cursor != null && cursor.moveToFirst()) {
                val columnIndex = cursor.getColumnIndexOrThrow(projection[0])
                return cursor.getString(columnIndex)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                cursor?.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }
}
