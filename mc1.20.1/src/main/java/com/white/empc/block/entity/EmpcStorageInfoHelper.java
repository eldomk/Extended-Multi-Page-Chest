package com.white.empc.block.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class EmpcStorageInfoHelper {

    private EmpcStorageInfoHelper() {
    }

    public static MutableComponent usageComponent(AbstractEmpcEntity chest) {
        int usagePercent = chest.getUsagePercent();
        return Component.translatable("info.empc.usage_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(usagePercent + "%").withStyle(getUsageColor(usagePercent)));
    }

    public static MutableComponent usedSlotsComponent(AbstractEmpcEntity chest) {
        return Component.translatable("info.empc.used_slots_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(chest.getUsedSlotCount())).withStyle(ChatFormatting.GREEN));
    }

    public static MutableComponent emptySlotsComponent(AbstractEmpcEntity chest) {
        return Component.translatable("info.empc.empty_slots_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(chest.getEmptySlotCount())).withStyle(ChatFormatting.AQUA));
    }

    public static MutableComponent totalSlotsComponent(AbstractEmpcEntity chest) {
        return Component.translatable("info.empc.total_slots_label").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.valueOf(chest.getTotalSlotCount())).withStyle(ChatFormatting.GRAY));
    }

    private static ChatFormatting getUsageColor(int usagePercent) {
        if (usagePercent >= 100) {
            return ChatFormatting.DARK_RED;
        }
        if (usagePercent >= 90) {
            return ChatFormatting.RED;
        }
        if (usagePercent >= 80) {
            return ChatFormatting.YELLOW;
        }
        return ChatFormatting.GREEN;
    }
}
