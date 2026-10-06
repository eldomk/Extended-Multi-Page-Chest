package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class EmeraldChestEntity extends AbstractEmpcEntity {
    public EmeraldChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.EMERALD_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 16;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.emerald_multi_page_chest";
    }
}
