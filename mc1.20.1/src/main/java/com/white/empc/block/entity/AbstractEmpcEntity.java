package com.white.empc.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractEmpcEntity extends BaseContainerBlockEntity {
    public static final int SLOTS_PER_PAGE = 117;
    public static final int GUI_ROWS = 9;
    public static final int GUI_COLS = 13;

    // ★Rendererが探していたアニメーション用変数
    public float lidAngle = 0.0F;
    public float prevLidAngle = 0.0F;
    public int openCount = 0;

    private final ItemStackHandler itemHandler;
    private final LazyOptional<IItemHandler> handler;

    public abstract int getMaxPages();

    protected AbstractEmpcEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.itemHandler = new ItemStackHandler(SLOTS_PER_PAGE * getMaxPages()) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        this.handler = LazyOptional.of(() -> itemHandler);
    }

    public int getSlotIndexFor(int virtualSlot, int page) {
        return (page * SLOTS_PER_PAGE) + virtualSlot;
    }

    public ItemStackHandler getItemHandler() {
        return itemHandler;
    }

    // --- Container の必須メソッド実装 ---
    @Override
    public int getContainerSize() {
        return SLOTS_PER_PAGE;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return itemHandler.getStackInSlot(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return itemHandler.extractItem(slot, amount, false);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        itemHandler.setStackInSlot(slot, stack);
    }

    // ★システムが探していた stillValid メソッド
    @Override
    public boolean stillValid(Player player) {
        if (this.level.getBlockEntity(this.worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr((double)this.worldPosition.getX() + 0.5D, (double)this.worldPosition.getY() + 0.5D, (double)this.worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    // --- セーブとロード ---
    @Override
    public void load(CompoundTag pTag) {
        super.load(pTag);
        itemHandler.deserializeNBT(pTag.getCompound("Inventory"));
    }

    @Override
    protected void saveAdditional(CompoundTag pTag) {
        super.saveAdditional(pTag);
        pTag.put("Inventory", itemHandler.serializeNBT());
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return handler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handler.invalidate();
    }

    // --- アニメーションと開閉処理 ---
    public void startOpen(Player player) {
        if (!this.remove && !player.isSpectator()) {
            if (this.openCount == 0) {
                this.level.playSound(null, this.worldPosition, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, this.level.random.nextFloat() * 0.1F + 0.9F);
            }
            this.openCount++;
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), 1, this.openCount);
        }
    }

    public void stopOpen(Player player) {
        if (!this.remove && !player.isSpectator()) {
            this.openCount--;
            if (this.openCount == 0) {
                this.level.playSound(null, this.worldPosition, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, this.level.random.nextFloat() * 0.1F + 0.9F);
            }
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), 1, this.openCount);
        }
    }

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == 1) {
            this.openCount = type;
            return true;
        }
        return super.triggerEvent(id, type);
    }

    // ★Blockが探していた tick メソッド
    public static void tick(Level level, BlockPos pos, BlockState state, AbstractEmpcEntity entity) {
        entity.prevLidAngle = entity.lidAngle;
        if (entity.openCount > 0) {
            entity.lidAngle += 0.1F;
        } else {
            entity.lidAngle -= 0.1F;
        }
        entity.lidAngle = Math.max(0.0F, Math.min(1.0F, entity.lidAngle));
    }
}
