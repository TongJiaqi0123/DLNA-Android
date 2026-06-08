package com.android.cast.dlna.dmr.service;

import java.net.URI;
import org.fourthline.cling.support.avtransport.impl.state.AbstractState;
import org.fourthline.cling.support.avtransport.impl.state.NoMediaPresent;
import org.fourthline.cling.support.avtransport.lastchange.AVTransportVariable;
import org.fourthline.cling.support.model.MediaInfo;
import org.fourthline.cling.support.model.PositionInfo;

public class DmrNoMediaPresent extends NoMediaPresent<DmrTransport> {
    public DmrNoMediaPresent(DmrTransport transport) {
        super(transport);
    }

    @Override
    public Class<? extends AbstractState> setTransportURI(URI uri, String metaData) {
        setUri(getTransport(), uri, metaData);
        return DmrStopped.class;
    }

    static void setUri(DmrTransport transport, URI uri, String metaData) {
        transport.setMediaInfo(new MediaInfo(uri.toString(), metaData));
        transport.setPositionInfo(new PositionInfo(1, metaData, uri.toString()));
        transport.getLastChange().setEventedValue(
                transport.getInstanceId(),
                new AVTransportVariable.AVTransportURI(uri),
                new AVTransportVariable.CurrentTrackURI(uri),
                new AVTransportVariable.AVTransportURIMetaData(metaData),
                new AVTransportVariable.CurrentTrackMetaData(metaData)
        );
        try {
            transport.control.setAVTransportURI(uri.toString(), metaData);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
