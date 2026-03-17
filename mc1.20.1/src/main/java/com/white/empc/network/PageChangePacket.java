package com.white.empc.network;

import com.white.empc.menu.EmpcMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PageChangePacket {
    private final int page;

    public PageChangePacket(int page) {
        this.page = page;
    }

    public PageChangePacket(FriendlyByteBuf buf) {
        this.page = buf.readInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(this.page);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null && player.containerMenu instanceof EmpcMenu menu) {
                // サーバー側でページ切り替えを実行
                menu.changePage(this.page);
            }
        });
        return true;
    }
}
