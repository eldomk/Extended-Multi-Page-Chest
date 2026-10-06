package com.white.empc.block.entity;

import com.white.empc.menu.EmpcMenu;
import com.white.empc.storage.EmpcItemStorage;
import com.white.empc.storage.ExternalItemHandler;
import com.white.empc.storage.StorageBusGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractEmpcEntity extends BlockEntity implements MenuProvider {
    public static final int SLOTS_PER_PAGE = 117;
    public static final int GUI_ROWS = 9;
    public static final int GUI_COLS = 13;

    private static final int STORAGE_BUS_CHECK_INTERVAL = 10;

    // Renderer 用アニメーション変数
    public float lidAngle = 0.0F;
    public float prevLidAngle = 0.0F;
    public int openCount = 0;

    private final EmpcItemStorage itemHandler;
    private final ExternalItemHandler externalHandler;
    private final StorageBusGuard storageBusGuard = new StorageBusGuard(this);

    public abstract int getMaxPages();

    protected abstract String getTranslationKey();

    protected AbstractEmpcEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.itemHandler = new EmpcItemStorage(SLOTS_PER_PAGE * getMaxPages(), this::setChanged);
        this.externalHandler = new ExternalItemHandler(this.itemHandler, this);
    }

    public int getSlotIndexFor(int virtualSlot, int page) {
        return (page * SLOTS_PER_PAGE) + virtualSlot;
    }

    /** GUI 専用: 内部ストレージそのもの（スロットは実体を参照する） */
    public EmpcItemStorage getInternalStorage() {
        return itemHandler;
    }

    /** 外部公開用（コピーを返す安全なビュー）。面を問わない用途（コントローラー等）向け */
    public IItemHandler getExternalHandler() {
        return externalHandler;
    }

    /** Capability プロバイダー */
    public IItemHandler getItemHandler(@Nullable Direction side) {
        return storageBusGuard.select(side, externalHandler);
    }

    public void onNeighborChanged() {
        storageBusGuard.validate();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getTranslationKey());
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EmpcMenu(id, inventory, this);
    }

    public void openMenu(ServerPlayer player) {
        player.openMenu(this, buf -> {
            buf.writeBlockPos(this.worldPosition);
            buf.writeVarInt(getMaxPages());
        });
    }

    public boolean stillValid(Player player) {
        if (this.level == null || this.isRemoved() || this.level.getBlockEntity(this.worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D, this.worldPosition.getZ() + 0.5D) <= 64.0D;
    }

    // --- セーブとロード ---
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        itemHandler.deserializeNBT(registries, tag.getCompound("Inventory"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", itemHandler.serializeNBT(registries));
    }

    // --- アニメーションと開閉処理 ---
    public void startOpen(Player player) {
        if (this.level != null && !this.remove && !player.isSpectator()) {
            if (this.openCount == 0) {
                this.level.playSound(null, this.worldPosition, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, this.level.random.nextFloat() * 0.1F + 0.9F);
            }
            this.openCount++;
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), 1, this.openCount);
        }
    }

    public void stopOpen(Player player) {
        if (this.level != null && !this.remove && !player.isSpectator()) {
            this.openCount = Math.max(0, this.openCount - 1);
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

    public static void clientTick(Level level, BlockPos pos, BlockState state, AbstractEmpcEntity entity) {
        entity.prevLidAngle = entity.lidAngle;
        if (entity.openCount > 0) {
            entity.lidAngle += 0.1F;
        } else {
            entity.lidAngle -= 0.1F;
        }
        entity.lidAngle = Math.max(0.0F, Math.min(1.0F, entity.lidAngle));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbstractEmpcEntity entity) {
        if (level.getGameTime() % STORAGE_BUS_CHECK_INTERVAL == 0L) {
            entity.storageBusGuard.validate();
        }
    }
}
