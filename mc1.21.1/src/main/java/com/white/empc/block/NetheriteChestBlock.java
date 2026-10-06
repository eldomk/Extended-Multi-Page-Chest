package com.white.empc.block;

import com.mojang.serialization.MapCodec;
import com.white.empc.block.entity.NetheriteChestEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class NetheriteChestBlock extends AbstractEmpcBlock {
    public static final MapCodec<NetheriteChestBlock> CODEC = simpleCodec(NetheriteChestBlock::new);

    public NetheriteChestBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NetheriteChestEntity(pos, state);
    }
}
