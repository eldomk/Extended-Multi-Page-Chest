package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class GoldChestEntity extends AbstractEmpcEntity {
    public GoldChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.GOLD_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 4;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.gold_multi_page_chest";
    }
}
