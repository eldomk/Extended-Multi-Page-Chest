package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class IronChestEntity extends AbstractEmpcEntity {
    public IronChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.IRON_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 2;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.iron_multi_page_chest";
    }
}
