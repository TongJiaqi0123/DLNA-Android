package com.android.cast.dlna.dmr.service

import android.content.Context
import android.media.AudioManager
import com.android.cast.dlna.core.Logger
import org.fourthline.cling.model.types.UnsignedIntegerTwoBytes

/**
 * 音量控制器，负责将 DLNA 音量控制指令转发给 Android 系统 AudioManager。
 *
 * DLNA 协议中的音量范围是 0-100（百分比），而 Android 系统的音量范围是 0 到 maxVolume
 * （由设备硬件决定）。本类在两者之间进行线性映射转换。
 *
 * @param context Android 上下文，用于获取系统 AudioManager 服务
 */
class AudioRenderController constructor(context: Context) : AudioControl {

    /** 静音时的音量值 */
    private val muteVolume = UnsignedIntegerTwoBytes(0)

    /** Android 系统音频管理器 */
    private val audioManager: AudioManager

    /** 当前音量（0-100 的百分比值），用于静音/取消静音时恢复 */
    private var currentVolume: UnsignedIntegerTwoBytes

    init {
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxMusicVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        // 将系统音量（0 ~ max）映射为百分比（0 ~ 100）
        currentVolume = UnsignedIntegerTwoBytes(volume * 100L / maxMusicVolume)
    }

    override val logger: Logger = Logger.create("AudioRenderController")

    /**
     * 设置静音/取消静音。
     * 静音时将系统音量设为 0，取消静音时恢复到之前保存的音量值。
     */
    override fun setMute(channelName: String, desiredMute: Boolean) {
        super.setMute(channelName, desiredMute)
        setVolume(channelName, if (desiredMute) muteVolume else currentVolume)
    }

    /** 判断是否静音：当前系统音量为 0 即视为静音 */
    override fun getMute(channelName: String): Boolean = getVolume(channelName).value == 0L

    /**
     * 设置音量。
     * 将 DLNA 的百分比音量（0-100）映射为 Android 系统音量，并更新系统音量。
     * 更新时会同时显示系统音量 UI 提示。
     */
    override fun setVolume(channelName: String, desiredVolume: UnsignedIntegerTwoBytes) {
        super.setVolume(channelName, desiredVolume)
        currentVolume = desiredVolume
        val volume = desiredVolume.value.toInt()
        // 百分比 → 系统音量值的线性映射
        val adjustVolume = volume * audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 100
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, adjustVolume, AudioManager.FLAG_PLAY_SOUND or AudioManager.FLAG_SHOW_UI)
    }

    /**
     * 获取当前音量。
     * 将 Android 系统音量映射为 DLNA 的百分比值（0-100）。
     */
    override fun getVolume(channelName: String): UnsignedIntegerTwoBytes =
        UnsignedIntegerTwoBytes(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100L / audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
}
