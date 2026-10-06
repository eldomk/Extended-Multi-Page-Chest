package com.white.empc.network;

import com.white.empc.item.ChestLinkCardDataHelper;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.item.ChestLinkStorageMode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CycleLinkCardStorageModePacket {

    private final boolean forward;

    public CycleLinkCardStorageModePacket(boolean forward) {
        this.forward = forward;
    }

    public CycleLinkCardStorageModePacket(FriendlyByteBuf buf) {
        this.forward = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeBoolean(forward);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }

            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof ChestLinkCardItem)) {
                return;
            }

            ChestLinkStorageMode currentMode = ChestLinkCardDataHelper.getStorageMode(stack);
            ChestLinkCardDataHelper.setStorageMode(stack, currentMode.cycle(forward));
        });
        context.setPacketHandled(true);
        return true;
    }
}
