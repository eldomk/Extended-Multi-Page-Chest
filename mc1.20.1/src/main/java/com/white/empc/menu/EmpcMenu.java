package com.white.empc.menu;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class EmpcMenu extends AbstractContainerMenu {
    private final AbstractEmpcEntity blockEntity;
    private final Inventory playerInventory;
    private int currentPage = 0;
    private int usedSlotCount;
    private int totalSlotCount;

    public EmpcMenu(int id, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(id, playerInventory, (AbstractEmpcEntity) playerInventory.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public EmpcMenu(int id, Inventory playerInventory, AbstractEmpcEntity entity) {
        super(EmpcMod.EMPC_MENU.get(), id);
        this.blockEntity = entity;
        this.playerInventory = playerInventory;
        this.usedSlotCount = this.blockEntity.getUsedSlotCount();
        this.totalSlotCount = this.blockEntity.getTotalSlotCount();

        this.blockEntity.startOpen(playerInventory.player);

        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return blockEntity.getUsedSlotCount();
            }

            @Override
            public void set(int value) {
                usedSlotCount = value;
            }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return blockEntity.getTotalSlotCount();
            }

            @Override
            public void set(int value) {
                totalSlotCount = value;
            }
        });

        int startX = 11;
        int startY = 18;
        int slotIndex = 0;

        // ★常に1ページ分（117個）の仮想スロットだけを配置する
        for (int row = 0; row < AbstractEmpcEntity.GUI_ROWS; row++) {
            for (int col = 0; col < AbstractEmpcEntity.GUI_COLS; col++) {
                int x = startX + col * 18;
                int y = startY + row * 18;
                this.addSlot(new PagedSlot(this.blockEntity, this, slotIndex, x, y));
                slotIndex++;
            }
        }

        int playerInvX = 47;
        int playerInvY = 194;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, playerInvX + col * 18, playerInvY + row * 18));
            }
        }

        int hotbarY = 252;
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, playerInvX + col * 18, hotbarY));
        }
    }

    // ★ページに応じて中身をすり替える天才的なスロット
    public class PagedSlot extends Slot {
        private final AbstractEmpcEntity entity;
        private final EmpcMenu menu;
        private final int virtualIndex;

        public PagedSlot(AbstractEmpcEntity entity, EmpcMenu menu, int virtualIndex, int x, int y) {
            super(new SimpleContainer(1), 0, x, y);
            this.entity = entity;
            this.menu = menu;
            this.virtualIndex = virtualIndex;
        }

        private int getRealIndex() {
            return entity.getSlotIndexFor(virtualIndex, menu.getCurrentPage());
        }

        @Override
        public ItemStack getItem() {
            return entity.getItemHandler().getStackInSlot(getRealIndex());
        }

        @Override
        public void set(ItemStack stack) {
            entity.getItemHandler().setStackInSlot(getRealIndex(), stack);
            this.setChanged();
        }

        @Override
        public void setChanged() {
            entity.setChanged();
        }

        @Override
        public int getMaxStackSize() {
            return entity.getItemHandler().getSlotLimit(getRealIndex());
        }

        @Override
        public ItemStack remove(int amount) {
            return entity.getItemHandler().extractItem(getRealIndex(), amount, false);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return entity.getItemHandler().isItemValid(getRealIndex(), stack);
        }
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void changePage(int page) {
        if (page >= 0 && page < blockEntity.getMaxPages()) {
            this.currentPage = page;
        }
    }

    public AbstractEmpcEntity getBlockEntity() {
        return blockEntity;
    }

    public int getUsedSlotCount() {
        return usedSlotCount;
    }

    public int getTotalSlotCount() {
        return totalSlotCount;
    }

    public int getEmptySlotCount() {
        return Math.max(0, totalSlotCount - usedSlotCount);
    }

    public int getUsagePercent() {
        if (totalSlotCount <= 0) {
            return 0;
        }
        return (usedSlotCount * 100) / totalSlotCount;
    }
    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()), player, blockEntity.getBlockState().getBlock());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();
            int containerSlots = AbstractEmpcEntity.SLOTS_PER_PAGE;

            if (index < containerSlots) {
                if (!this.moveItemStackTo(itemstack1, containerSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!this.moveItemStackTo(itemstack1, 0, containerSlots, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (itemstack1.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return itemstack;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            blockEntity.stopOpen(player);
        }
    }
}
