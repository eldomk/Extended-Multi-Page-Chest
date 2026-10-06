package com.white.empc.item;

import net.minecraft.ChatFormatting;

public enum ChestLinkStorageMode {
    STORAGE(
            "storage",
            ChatFormatting.LIGHT_PURPLE,
            true,
            true,
            "hud.empc.storage_mode",
            "hud.empc.storage_mode_plain",
            "tooltip.empc.storage_mode",
            "message.empc.chest_linked_storage",
            "message.empc.chest_mode_updated_storage"
    ),
    INSERT_ONLY(
            "insert_only",
            ChatFormatting.GREEN,
            true,
            false,
            "hud.empc.insert_only_mode",
            "hud.empc.insert_only_mode_plain",
            "tooltip.empc.insert_only_mode",
            "message.empc.chest_linked_insert_only",
            "message.empc.chest_mode_updated_insert_only"
    ),
    OUTPUT_ONLY(
            "output_only",
            ChatFormatting.GOLD,
            false,
            true,
            "hud.empc.output_only_mode",
            "hud.empc.output_only_mode_plain",
            "tooltip.empc.output_only_mode",
            "message.empc.chest_linked_output_only",
            "message.empc.chest_mode_updated_output_only"
    );

    private final String serializedName;
    private final ChatFormatting formatting;
    private final boolean allowsInsertion;
    private final boolean allowsExtraction;
    private final String hudTranslationKey;
    private final String hudPlainTranslationKey;
    private final String tooltipTranslationKey;
    private final String linkedMessageTranslationKey;
    private final String updatedMessageTranslationKey;

    ChestLinkStorageMode(
            String serializedName,
            ChatFormatting formatting,
            boolean allowsInsertion,
            boolean allowsExtraction,
            String hudTranslationKey,
            String hudPlainTranslationKey,
            String tooltipTranslationKey,
            String linkedMessageTranslationKey,
            String updatedMessageTranslationKey
    ) {
        this.serializedName = serializedName;
        this.formatting = formatting;
        this.allowsInsertion = allowsInsertion;
        this.allowsExtraction = allowsExtraction;
        this.hudTranslationKey = hudTranslationKey;
        this.hudPlainTranslationKey = hudPlainTranslationKey;
        this.tooltipTranslationKey = tooltipTranslationKey;
        this.linkedMessageTranslationKey = linkedMessageTranslationKey;
        this.updatedMessageTranslationKey = updatedMessageTranslationKey;
    }

    public String getSerializedName() {
        return serializedName;
    }

    public ChatFormatting getFormatting() {
        return formatting;
    }

    public boolean allowsInsertion() {
        return allowsInsertion;
    }

    public boolean allowsExtraction() {
        return allowsExtraction;
    }

    public String getHudTranslationKey() {
        return hudTranslationKey;
    }

    public String getHudPlainTranslationKey() {
        return hudPlainTranslationKey;
    }

    public String getTooltipTranslationKey() {
        return tooltipTranslationKey;
    }

    public String getLinkedMessageTranslationKey() {
        return linkedMessageTranslationKey;
    }

    public String getUpdatedMessageTranslationKey() {
        return updatedMessageTranslationKey;
    }

    public ChestLinkStorageMode cycle(boolean forward) {
        ChestLinkStorageMode[] values = values();
        int index = ordinal();
        int nextIndex = forward ? (index + 1) % values.length : (index - 1 + values.length) % values.length;
        return values[nextIndex];
    }

    public static ChestLinkStorageMode fromSerializedName(String serializedName) {
        for (ChestLinkStorageMode mode : values()) {
            if (mode.serializedName.equals(serializedName)) {
                return mode;
            }
        }
        return STORAGE;
    }
}
