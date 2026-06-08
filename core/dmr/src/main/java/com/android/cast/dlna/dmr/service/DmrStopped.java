package com.android.cast.dlna.dmr.service;

import java.net.URI;
import org.fourthline.cling.support.avtransport.impl.state.AbstractState;
import org.fourthline.cling.support.avtransport.impl.state.Stopped;
import org.fourthline.cling.support.model.SeekMode;

public class DmrStopped extends Stopped<DmrTransport> {
    public DmrStopped(DmrTransport transport) {
        super(transport);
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

    @Override
    public Class<? extends AbstractState<?>> next() {
        getTransport().control.next();
        return null;
    }

    @Override
    public Class<? extends AbstractState<?>> previous() {
        getTransport().control.previous();
        return null;
    }

    @Override
    public Class<? extends AbstractState<?>> seek(SeekMode unit, String target) {
        getTransport().control.seek(unit.name(), target);
        return null;
    }
}
