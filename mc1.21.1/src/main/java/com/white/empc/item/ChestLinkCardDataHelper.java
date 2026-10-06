package com.white.empc.item;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.ChestControllerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * チェストリンクカードのデータ操作。
 * 1.20.1 版では ItemStack の NBT（ControllerPos / ControllerDimension / RemoveMode）に保存していたが、
 * 1.21.1 ではデータコンポーネント（empc:linked_controller / empc:remove_mode）に保存する。
 */
public final class ChestLinkCardDataHelper {

    // 1.20.1 版の NBT キー（ワールド移行時の変換用）
    private static final String LEGACY_CONTROLLER_POS_TAG = "ControllerPos";
    private static final String LEGACY_CONTROLLER_DIMENSION_TAG = "ControllerDimension";
    private static final String LEGACY_REMOVE_MODE_TAG = "RemoveMode";

    private ChestLinkCardDataHelper() {
    }

    public static @Nullable GlobalPos getLinkedController(ItemStack stack) {
        return stack.get(EmpcMod.LINKED_CONTROLLER.get());
    }

    public static boolean hasControllerData(ItemStack stack) {
        return getLinkedController(stack) != null;
    }

    public static @Nullable BlockPos getControllerPos(ItemStack stack) {
        GlobalPos linked = getLinkedController(stack);
        return linked == null ? null : linked.pos();
    }

    public static void setLinkedController(ItemStack stack, Level level, BlockPos pos) {
        stack.set(EmpcMod.LINKED_CONTROLLER.get(), GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public static boolean isSameDimension(ItemStack stack, Level level) {
        GlobalPos linked = getLinkedController(stack);
        return linked != null && linked.dimension().equals(level.dimension());
    }

    public static boolean isRemoveMode(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(EmpcMod.REMOVE_MODE.get()));
    }

    public static void setRemoveMode(ItemStack stack, boolean removeMode) {
        if (removeMode) {
            stack.set(EmpcMod.REMOVE_MODE.get(), Boolean.TRUE);
        } else {
            stack.remove(EmpcMod.REMOVE_MODE.get());
        }
    }

    public static boolean isKnownInvalidInLevel(ItemStack stack, Level level) {
        GlobalPos linked = getLinkedController(stack);
        if (linked == null) {
            return false;
        }
        if (!linked.dimension().equals(level.dimension())) {
            return false;
        }
        if (!level.isLoaded(linked.pos())) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(linked.pos());
        return !(blockEntity instanceof ChestControllerEntity);
    }

    public static boolean clearInvalidControllerData(ItemStack stack, Level level) {
        if (!isKnownInvalidInLevel(stack, level)) {
            return false;
        }
        stack.remove(EmpcMod.LINKED_CONTROLLER.get());
        return true;
    }

    /**
     * 1.20.1 から移行したワールドのカード（minecraft:custom_data に旧 NBT が残っている）を
     * データコンポーネントへ変換する。
     */
    public static boolean migrateLegacyData(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        CompoundTag tag = customData.copyTag();
        if (!tag.contains(LEGACY_CONTROLLER_POS_TAG) && !tag.contains(LEGACY_CONTROLLER_DIMENSION_TAG) && !tag.contains(LEGACY_REMOVE_MODE_TAG)) {
            return false;
        }

        if (tag.contains(LEGACY_CONTROLLER_POS_TAG, Tag.TAG_COMPOUND) && tag.contains(LEGACY_CONTROLLER_DIMENSION_TAG, Tag.TAG_STRING)) {
            CompoundTag posTag = tag.getCompound(LEGACY_CONTROLLER_POS_TAG);
            ResourceLocation dimensionId = ResourceLocation.tryParse(tag.getString(LEGACY_CONTROLLER_DIMENSION_TAG));
            if (dimensionId != null && posTag.contains("X") && posTag.contains("Y") && posTag.contains("Z")) {
                BlockPos pos = new BlockPos(posTag.getInt("X"), posTag.getInt("Y"), posTag.getInt("Z"));
                stack.set(EmpcMod.LINKED_CONTROLLER.get(), GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimensionId), pos));
            }
        }
        setRemoveMode(stack, tag.getBoolean(LEGACY_REMOVE_MODE_TAG));

        tag.remove(LEGACY_CONTROLLER_POS_TAG);
        tag.remove(LEGACY_CONTROLLER_DIMENSION_TAG);
        tag.remove(LEGACY_REMOVE_MODE_TAG);
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return true;
    }
}
