package com.white.empc.network;

import com.white.empc.item.ChestLinkCardItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ToggleLinkCardModePacket {

    public ToggleLinkCardModePacket() {
    }

    public ToggleLinkCardModePacket(FriendlyByteBuf buf) {
    }

    public void toBytes(FriendlyByteBuf buf) {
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

            CompoundTag tag = stack.getOrCreateTag();
            boolean isRemoveMode = tag.getBoolean("RemoveMode");
            tag.putBoolean("RemoveMode", !isRemoveMode);
        });
        context.setPacketHandled(true);
        return true;
    }
}
