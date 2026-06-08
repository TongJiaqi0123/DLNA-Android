package com.android.cast.dlna.dmr.service

import org.fourthline.cling.model.types.UnsignedIntegerFourBytes
import org.fourthline.cling.model.types.UnsignedIntegerTwoBytes
import org.fourthline.cling.support.model.Channel
import org.fourthline.cling.support.renderingcontrol.AbstractAudioRenderingControl

/**
 * Cling 框架的音频渲染控制服务实现。
 *
 * 作为 DLNA RenderingControl 服务的桥接层，将 Cling 框架的调用
 * 转发给 [AudioControl] 接口的具体实现（即 [AudioRenderController]）。
 *
 * Cling 框架要求实现 [AbstractAudioRenderingControl] 抽象类，
 * 本类通过委托模式将所有操作转发给 AudioControl，保持代码简洁。
 *
 * @param audioControl 音量控制的具体实现
 */
class AudioRenderServiceImpl(private val audioControl: AudioControl) : AbstractAudioRenderingControl() {
    override fun setMute(instanceId: UnsignedIntegerFourBytes, channelName: String, desiredMute: Boolean) = audioControl.setMute(channelName, desiredMute)
    override fun getMute(instanceId: UnsignedIntegerFourBytes, channelName: String): Boolean = audioControl.getMute(channelName)
    override fun setVolume(instanceId: UnsignedIntegerFourBytes, channelName: String, desiredVolume: UnsignedIntegerTwoBytes) =
        audioControl.setVolume(channelName, desiredVolume)
    override fun getVolume(instanceId: UnsignedIntegerFourBytes, channelName: String): UnsignedIntegerTwoBytes = audioControl.getVolume(channelName)
    /** 当前只支持主声道（Master），DLNA 标准要求返回声道列表 */
    override fun getCurrentChannels(): Array<Channel> = arrayOf(Channel.Master)
    /** 当前只支持实例 ID 0 */
    override fun getCurrentInstanceIds(): Array<UnsignedIntegerFourBytes> = arrayOf(UnsignedIntegerFourBytes(0))
}
