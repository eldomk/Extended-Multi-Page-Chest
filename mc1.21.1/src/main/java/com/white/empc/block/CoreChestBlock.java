package com.white.empc.block;

import com.mojang.serialization.MapCodec;
import com.white.empc.block.entity.CoreChestEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class CoreChestBlock extends AbstractEmpcBlock {
    public static final MapCodec<CoreChestBlock> CODEC = simpleCodec(CoreChestBlock::new);

    public CoreChestBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoreChestEntity(pos, state);
    }
}
