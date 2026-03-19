package com.white.empc.network;

import com.white.empc.menu.EmpcMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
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
                // ① サーバー側のページを切り替える
                menu.changePage(this.page);
                // ② ★超重要：切り替えた後の「新しいページの全アイテム」を強制的に画面に送りつける！
                // これにより、Mekanism等で裏から搬入されていても透明化バグが絶対に起きなくなります。
                player.connection.send(new ClientboundContainerSetContentPacket(
                        menu.containerId,
                        menu.incrementStateId(),
                        menu.getItems(),
                        menu.getCarried()
                ));
            }
        });
        context.setPacketHandled(true);
        return true;
    }
}
