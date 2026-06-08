package com.android.cast.dlna.dmr.service;

import org.fourthline.cling.support.avtransport.impl.AVTransportStateMachine;
import org.seamless.statemachine.States;

@States({
        DmrNoMediaPresent.class,
        DmrStopped.class,
        DmrPlaying.class,
        DmrPaused.class
})
public interface DmrAVTransportStateMachine extends AVTransportStateMachine {
}
