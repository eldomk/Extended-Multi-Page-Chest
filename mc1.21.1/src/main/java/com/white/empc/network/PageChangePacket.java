package com.white.empc.network;

import com.white.empc.EmpcMod;
import com.white.empc.menu.EmpcMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * クライアント → サーバー: 表示ページの切り替え要求。
 * 対象メニューを containerId で特定し、別の画面を開いた後に届いた古い要求は無視する。
 */
public record PageChangePacket(int containerId, int page) implements CustomPacketPayload {
    public static final Type<PageChangePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "page_change"));

    public static final StreamCodec<ByteBuf, PageChangePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PageChangePacket::containerId,
            ByteBufCodecs.VAR_INT, PageChangePacket::page,
            PageChangePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PageChangePacket packet, IPayloadContext context) {
        // NeoForge 21.1 の playToServer ハンドラーはメインスレッドで実行される
        if (context.player().containerMenu instanceof EmpcMenu menu && menu.containerId == packet.containerId()) {
            menu.changePageOnServer(packet.page());
        }
    }
}
