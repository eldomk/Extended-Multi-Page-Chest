package com.white.empc.block;

import com.white.empc.block.entity.NetheriteChestEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class NetheriteChestBlock extends AbstractEmpcBlock {
    public NetheriteChestBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NetheriteChestEntity(pos, state);
    }
}
