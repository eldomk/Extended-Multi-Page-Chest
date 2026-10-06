package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class DiamondChestEntity extends AbstractEmpcEntity {
    public DiamondChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.DIAMOND_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 8;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.diamond_multi_page_chest";
    }
}
