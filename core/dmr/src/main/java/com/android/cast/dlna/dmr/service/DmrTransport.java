package com.android.cast.dlna.dmr.service;

import org.fourthline.cling.model.types.UnsignedIntegerFourBytes;
import org.fourthline.cling.support.lastchange.LastChange;
import org.fourthline.cling.support.model.AVTransport;
import org.fourthline.cling.support.model.StorageMedium;

/**
 * DLNA 传输对象，Cling 框架状态机的载体。
 *
 * 继承自 Cling 的 [AVTransport]，携带本项目的 [AVTransportController] 引用，
 * 使 Cling 状态机的状态转换能够调用到实际的播放控制逻辑。
 *
 * 每个实例对应一个 DLNA AVTransport 实例 ID（通常为 0），
 * 通过 [control] 引用将 Cling 框架的状态转换事件转发给播放控制层。
 */
public class DmrTransport extends AVTransport {
    /** 播放控制逻辑的引用，由状态机中的状态类（如 DmrPlaying、DmrStopped）调用 */
    final AVTransportController control;

    public DmrTransport(
            UnsignedIntegerFourBytes instanceId,
            LastChange lastChange,
            AVTransportController control
    ) {
        super(instanceId, lastChange, StorageMedium.NETWORK);
        this.control = control;
    }
}
