package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import com.white.empc.menu.EmpcMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

public class NetheriteChestEntity extends AbstractEmpcEntity {
    public NetheriteChestEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.NETHERITE_CHEST_BE.get(), pos, state);
    }

    @Override
    public int getMaxPages() {
        return 16;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.empc.netherite_multi_page_chest");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new EmpcMenu(id, inventory, this);
    }
}
