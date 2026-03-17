package com.white.empc.network;

import com.white.empc.menu.EmpcMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PageChangePacket {
    private final int newPage;

    // 送信する側がパケットを作るとき
    public PageChangePacket(int newPage) {
        this.newPage = newPage;
    }

    // 受け取った側がデータを読み解くとき
    public PageChangePacket(FriendlyByteBuf buf) {
        this.newPage = buf.readInt();
    }

    // データをバイト列にして送信するとき
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(this.newPage);
    }

    // サーバーがパケットを受け取ったときの処理
    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            // 誰が送ってきたか（どのプレイヤーか）を取得
            ServerPlayer player = context.getSender();
            // そのプレイヤーが開いている画面がEmpcMenuなら、ページを切り替える
            if (player != null && player.containerMenu instanceof EmpcMenu menu) {
                menu.changePage(this.newPage);
            }
        });
        return true;
    }
}
