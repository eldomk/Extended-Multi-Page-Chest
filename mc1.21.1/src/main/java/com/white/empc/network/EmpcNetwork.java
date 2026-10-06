package com.white.empc.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class EmpcNetwork {
    private static final String PROTOCOL_VERSION = "1";

    private EmpcNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(PageChangePacket.TYPE, PageChangePacket.STREAM_CODEC, PageChangePacket::handle);
        registrar.playToServer(ToggleLinkCardModePacket.TYPE, ToggleLinkCardModePacket.STREAM_CODEC, ToggleLinkCardModePacket::handle);
    }
}
