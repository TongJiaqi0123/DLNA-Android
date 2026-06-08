package com.android.cast.dlna.dmr.service;

import java.net.URI;
import org.fourthline.cling.support.avtransport.impl.state.AbstractState;
import org.fourthline.cling.support.avtransport.impl.state.PausedPlay;

public class DmrPaused extends PausedPlay<DmrTransport> {
    public DmrPaused(DmrTransport transport) {
        super(transport);
    }

    @Override
    public void onEntry() {
        super.onEntry();
        getTransport().control.pause();
    }

    @Override
    public Class<? extends AbstractState<?>> setTransportURI(URI uri, String metaData) {
        DmrNoMediaPresent.setUri(getTransport(), uri, metaData);
        return DmrStopped.class;
    }

    @Override
    public Class<? extends AbstractState<?>> stop() {
        getTransport().control.stop();
        return DmrStopped.class;
    }

    @Override
    public Class<? extends AbstractState<?>> play(String speed) {
        return DmrPlaying.class;
    }
}
