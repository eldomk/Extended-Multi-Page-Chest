package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class CoreChestEntity extends AbstractEmpcEntity {
    public CoreChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.CORE_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 1;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.multi_page_core_chest";
    }
}
