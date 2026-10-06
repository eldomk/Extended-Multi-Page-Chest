package com.white.empc.network;

import com.white.empc.EmpcMod;
import com.white.empc.item.ChestLinkCardDataHelper;
import com.white.empc.item.ChestLinkCardItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ToggleLinkCardModePacket() implements CustomPacketPayload {
    public static final ToggleLinkCardModePacket INSTANCE = new ToggleLinkCardModePacket();

    public static final Type<ToggleLinkCardModePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "toggle_link_card_mode"));

    public static final StreamCodec<ByteBuf, ToggleLinkCardModePacket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ToggleLinkCardModePacket packet, IPayloadContext context) {
        ItemStack stack = context.player().getMainHandItem();
        if (!(stack.getItem() instanceof ChestLinkCardItem)) {
            return;
        }

        ChestLinkCardDataHelper.setRemoveMode(stack, !ChestLinkCardDataHelper.isRemoveMode(stack));
    }
}
