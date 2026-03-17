package com.white.empc.menu;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.EmpcEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.SlotItemHandler;

public class EmpcMenu extends AbstractContainerMenu {
    public final EmpcEntity blockEntity;
    private int currentPage = 0;
    private static final int SLOTS_PER_PAGE = 117; // 13 * 9
    private static final int TOTAL_PAGES = 5;

    public EmpcMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, playerInventory.player.level().getBlockEntity(extraData.readBlockPos()));
    }

    public EmpcMenu(int containerId, Inventory playerInventory, BlockEntity entity) {
        super(EmpcMod.EMPC_MENU.get(), containerId);
        this.blockEntity = (EmpcEntity) entity;
        this.blockEntity.startOpen(playerInventory.player);
        this.blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
            for (int page = 0; page < TOTAL_PAGES; page++) {
                for (int row = 0; row < 9; row++) { // 縦9行
                    for (int col = 0; col < 13; col++) { // 横13列
                        int index = (page * SLOTS_PER_PAGE) + (row * 13) + col;
                        int x = 11 + col * 18; // 左端の余白11
                        int y = 18 + row * 18;
                        final int slotPage = page;

                        this.addSlot(new SlotItemHandler(handler, index, x, y) {
                            @Override
                            public boolean isActive() {
                                return EmpcMenu.this.currentPage == slotPage;
                            }
                        });
                    }
                }
            }
        });

        // プレイヤーのインベントリは13マスの「中央（横9マス）」に配置するためのX座標オフセット
        int playerInvX = 47; 
        int playerInvY = 194; // ★ 188 から 194 に変更 (+6)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, playerInvX + col * 18, playerInvY + row * 18));
            }
        }

        int hotbarY = 252; // ★ 246 から 252 に変更 (+6)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, playerInvX + col * 18, hotbarY));
        }
    }

    public void changePage(int newPage) {
        if (newPage >= 0 && newPage < TOTAL_PAGES) {
            this.currentPage = newPage;
        }
    }

    public int getCurrentPage() {
        return this.currentPage;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()), player, EmpcMod.EMPC_BLOCK.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem() && slot.isActive()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();

            if (index < 585) { // 270 から 585 に修正
                if (!this.moveItemStackTo(itemstack1, 585, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                int startIndex = currentPage * SLOTS_PER_PAGE;
                int endIndex = startIndex + SLOTS_PER_PAGE;
                if (!this.moveItemStackTo(itemstack1, startIndex, endIndex, false)) {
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
            // 【修正2】Playerを渡すように変更
            blockEntity.stopOpen(player);
        }
    }
}
