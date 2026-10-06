package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class NetheriteChestEntity extends AbstractEmpcEntity {
    public NetheriteChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.NETHERITE_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 32;
    }

    @Override
    protected String getTranslationKey() {
        return "block.empc.netherite_multi_page_chest";
    }
}
