package com.white.empc.network;

import com.white.empc.EmpcMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class EmpcNetwork {
    private static final String PROTOCOL_VERSION = "1";

    // 通信チャンネル（専用の郵便局）を設立
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(EmpcMod.MODID + ":main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public static void register() {
        int id = 0;
        // 先ほど作ったお手紙（PageChangePacket）の取り扱いを開始
        CHANNEL.registerMessage(id++, PageChangePacket.class, PageChangePacket::toBytes, PageChangePacket::new, PageChangePacket::handle);
        CHANNEL.registerMessage(id++, ToggleLinkCardModePacket.class, ToggleLinkCardModePacket::toBytes, ToggleLinkCardModePacket::new, ToggleLinkCardModePacket::handle);
        CHANNEL.registerMessage(id++, CycleLinkCardStorageModePacket.class, CycleLinkCardStorageModePacket::toBytes, CycleLinkCardStorageModePacket::new, CycleLinkCardStorageModePacket::handle);
    }
}
