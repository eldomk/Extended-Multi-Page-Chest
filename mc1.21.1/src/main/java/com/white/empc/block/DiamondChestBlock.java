package com.white.empc.block;

import com.mojang.serialization.MapCodec;
import com.white.empc.block.entity.DiamondChestEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class DiamondChestBlock extends AbstractEmpcBlock {
    public static final MapCodec<DiamondChestBlock> CODEC = simpleCodec(DiamondChestBlock::new);

    public DiamondChestBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DiamondChestEntity(pos, state);
    }
}
