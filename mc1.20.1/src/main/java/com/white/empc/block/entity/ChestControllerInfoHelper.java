package com.white.empc.block.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ChestControllerInfoHelper {

    private ChestControllerInfoHelper() {
    }

    public static MutableComponent controllerPosComponent(BlockPos pos) {
        return Component.translatable("info.empc.controller_pos_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()).withStyle(ChatFormatting.WHITE));
    }

    public static MutableComponent linkedCountComponent(int linkedCount) {
        ChatFormatting currentColor = linkedCount >= ChestControllerEntity.MAX_LINKS ? ChatFormatting.GOLD : ChatFormatting.GREEN;
        return Component.translatable("info.empc.link_count_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(linkedCount)).withStyle(currentColor))
                .append(Component.literal("/").withStyle(ChatFormatting.GREEN))
                .append(Component.literal(String.valueOf(ChestControllerEntity.MAX_LINKS)).withStyle(ChatFormatting.GREEN));
    }

    public static MutableComponent linkedCountUnknownComponent() {
        return Component.translatable("info.empc.link_count_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("?").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("/").withStyle(ChatFormatting.GREEN))
                .append(Component.literal(String.valueOf(ChestControllerEntity.MAX_LINKS)).withStyle(ChatFormatting.GREEN));
    }
}
