package com.white.empc.item;

import com.white.empc.block.entity.ChestControllerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public final class ChestLinkCardDataHelper {

    public static final String CONTROLLER_POS_TAG = "ControllerPos";
    public static final String CONTROLLER_DIMENSION_TAG = "ControllerDimension";

    private ChestLinkCardDataHelper() {
    }

    public static boolean hasControllerData(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(CONTROLLER_POS_TAG) && tag.contains(CONTROLLER_DIMENSION_TAG);
    }

    public static @Nullable BlockPos getControllerPos(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CONTROLLER_POS_TAG)) {
            return null;
        }
        return NbtUtils.readBlockPos(tag.getCompound(CONTROLLER_POS_TAG));
    }

    public static @Nullable String getControllerDimension(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CONTROLLER_DIMENSION_TAG)) {
            return null;
        }
        return tag.getString(CONTROLLER_DIMENSION_TAG);
    }

    public static boolean isKnownInvalidInLevel(ItemStack stack, Level level) {
        BlockPos pos = getControllerPos(stack);
        String dimension = getControllerDimension(stack);
        if (pos == null || dimension == null) {
            return false;
        }
        if (!level.dimension().location().toString().equals(dimension)) {
            return false;
        }
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return !(blockEntity instanceof ChestControllerEntity);
    }

    public static boolean clearInvalidControllerData(ItemStack stack, Level level) {
        if (!isKnownInvalidInLevel(stack, level)) {
            return false;
        }

        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return false;
        }

        tag.remove(CONTROLLER_POS_TAG);
        tag.remove(CONTROLLER_DIMENSION_TAG);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
        return true;
    }
}
