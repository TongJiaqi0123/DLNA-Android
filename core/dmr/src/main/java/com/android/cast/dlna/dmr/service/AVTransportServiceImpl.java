package com.android.cast.dlna.dmr.service;

import java.io.File;
import java.io.FileWriter;
import org.fourthline.cling.model.types.UnsignedIntegerFourBytes;
import org.fourthline.cling.support.avtransport.AVTransportException;
import org.fourthline.cling.support.avtransport.impl.AVTransportService;
import org.fourthline.cling.support.lastchange.LastChange;
import org.fourthline.cling.support.model.AVTransport;
import org.fourthline.cling.support.model.DeviceCapabilities;
import org.fourthline.cling.support.model.MediaInfo;
import org.fourthline.cling.support.model.PositionInfo;
import org.fourthline.cling.support.model.TransportAction;
import org.fourthline.cling.support.model.TransportInfo;
import org.fourthline.cling.support.model.TransportSettings;

/**
 * Cling 框架的 AVTransport 服务实现。
 *
 * 这是 Cling UPnP 框架与本项目的 [AVTransportController] 之间的桥接层。
 * Cling 框架通过此类的实例来响应 DLNA 控制点的查询和控制请求。
 *
 * 架构关系：
 * DLNA 控制点（QQ音乐）→ Cling 框架（UPnP 协议层）→ 本类（服务桥接）→ AVTransportController（业务逻辑）→ RenderControl（播放器）
 *
 * 注意：本类使用 Java 编写，因为 Cling 框架是 Java 库，
 * 泛型继承体系在 Kotlin 中表达较为复杂。
 */
public class AVTransportServiceImpl extends AVTransportService<DmrTransport> {
    private final AVTransportController avTransportControl;

    public AVTransportServiceImpl(AVTransportController avTransportControl) {
        // 注册状态机相关的状态类，Cling 框架用它们管理传输状态转换
        super(DmrAVTransportStateMachine.class, DmrNoMediaPresent.class, DmrTransport.class);
        this.avTransportControl = avTransportControl;
    }

    /** 创建 AVTransport 实例，每个实例绑定一个 DmrTransport 控制对象 */
    @Override
    protected AVTransport createTransport(UnsignedIntegerFourBytes instanceId, LastChange lastChange) {
        return new DmrTransport(instanceId, lastChange, avTransportControl);
    }

    /** 查询媒体信息（URI、时长等），转发给 AVTransportController */
    @Override
    public MediaInfo getMediaInfo(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        MediaInfo mediaInfo = avTransportControl.getMediaInfo();
        trace("getMediaInfo", "duration=" + mediaInfo.getMediaDuration() + ",uri=" + take(mediaInfo.getCurrentURI()));
        return mediaInfo;
    }

    /** 查询播放位置信息（当前位置、总时长等） */
    @Override
    public PositionInfo getPositionInfo(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        return avTransportControl.getPositionInfo();
    }

    /** 查询传输信息（当前状态、状态描述等） */
    @Override
    public TransportInfo getTransportInfo(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        TransportInfo transportInfo = avTransportControl.getTransportInfo();
        trace("getTransportInfo", "state=" + transportInfo.getCurrentTransportState() + ",status=" + transportInfo.getCurrentTransportStatus());
        return transportInfo;
    }

    /** 查询设备能力（支持的存储介质等） */
    @Override
    public DeviceCapabilities getDeviceCapabilities(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        return avTransportControl.getDeviceCapabilities();
    }

    /** 查询传输设置（播放模式等） */
    @Override
    public TransportSettings getTransportSettings(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        return avTransportControl.getTransportSettings();
    }

    /** 获取当前可用的传输操作（play/pause/stop/seek 等） */
    @Override
    protected TransportAction[] getCurrentTransportActions(UnsignedIntegerFourBytes instanceId) throws Exception {
        TransportAction[] actions = avTransportControl.getCurrentTransportActions();
        trace("getCurrentTransportActions", org.fourthline.cling.model.ModelUtil.toCommaSeparatedList(actions));
        return actions;
    }

    /** DLNA pause 指令入口 */
    @Override
    public void pause(UnsignedIntegerFourBytes instanceId) throws AVTransportException {
        trace("action.pause", "");
        super.pause(instanceId);
        trace("action.pause.done", "");
    }

    /** DLNA play 指令入口 */
    @Override
    public void play(UnsignedIntegerFourBytes instanceId, String speed) throws AVTransportException {
        trace("action.play speed=" + speed, "");
        super.play(instanceId, speed);
        trace("action.play.done", "");
    }

    /** 截断过长的字符串（URI），避免日志过长 */
    private String take(String value) {
        if (value == null) return "";
        return value.length() > 120 ? value.substring(0, 120) : value;
    }

    /** 写入调试日志到外部存储文件 */
    private void trace(String action, String message) {
        try {
            File file = new File(avTransportControl.getApplicationContext().getExternalFilesDir(null), "dlna_trace.txt");
            try (FileWriter writer = new FileWriter(file, true)) {
                writer.append(System.currentTimeMillis() + "|service." + action + "|" + message + "\n");
            }
        } catch (Exception ignored) {
        }
    }
}
