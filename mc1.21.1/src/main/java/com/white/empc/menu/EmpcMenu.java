package com.white.empc.menu;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.storage.EmpcItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * マルチページチェストの GUI。
 *
 * <p>表示中のページはサーバー側が正とし、{@link DataSlot} でクライアントへ同期する。
 * 1.20.1 版はクライアントがページ番号を先に書き換え、サーバーの応答を待たずに
 * スロット操作を受け付けていたため、ページ切り替え直後の素早い操作が
 * 「見えているページとは別のページのスロット」に適用され、アイテムが消えた・増えたように
 * 見える（実際に意図しない移動が起こる）原因になっていた。</p>
 *
 * <p>クライアント側のスロットはクライアントの BlockEntity ではなく専用の表示用コンテナを参照する。
 * サーバーからの差分パケットが別ページへ書き込まれて表示が壊れることもない。</p>
 */
public class EmpcMenu extends AbstractContainerMenu {
    private static final int SLOTS_PER_PAGE = AbstractEmpcEntity.SLOTS_PER_PAGE;

    private final @Nullable AbstractEmpcEntity blockEntity; // サーバー側のみ
    private final BlockPos pos;
    private final int maxPages;
    private final DataSlot currentPage = DataSlot.standalone();

    /** クライアント: ページ切り替え要求を送ってから、サーバーの確定応答が届くまでのページ番号（無ければ -1） */
    private int pendingPage = -1;

    // クライアント側コンストラクタ
    public EmpcMenu(int id, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(id, playerInventory, null, extraData.readBlockPos(), extraData.readVarInt());
    }

    // サーバー側コンストラクタ
    public EmpcMenu(int id, Inventory playerInventory, AbstractEmpcEntity entity) {
        this(id, playerInventory, entity, entity.getBlockPos(), entity.getMaxPages());
    }

    private EmpcMenu(int id, Inventory playerInventory, @Nullable AbstractEmpcEntity entity, BlockPos pos, int maxPages) {
        super(EmpcMod.EMPC_MENU.get(), id);
        this.blockEntity = entity;
        this.pos = pos;
        this.maxPages = Math.max(1, maxPages);

        this.addDataSlot(this.currentPage);
        this.currentPage.set(0);

        if (entity != null) {
            entity.startOpen(playerInventory.player);
        }

        Container clientView = entity == null ? new SimpleContainer(SLOTS_PER_PAGE) : null;

        int startX = 11;
        int startY = 18;
        int slotIndex = 0;

        // 常に1ページ分（117個）の仮想スロットだけを配置する
        for (int row = 0; row < AbstractEmpcEntity.GUI_ROWS; row++) {
            for (int col = 0; col < AbstractEmpcEntity.GUI_COLS; col++) {
                int x = startX + col * 18;
                int y = startY + row * 18;
                if (entity != null) {
                    this.addSlot(new PagedSlot(entity, slotIndex, x, y));
                } else {
                    this.addSlot(new Slot(clientView, slotIndex, x, y));
                }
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

    /**
     * サーバー側: 現在のページに応じて実ストレージの該当スロットを直接参照するスロット。
     * バニラの Slot と同様に実体の ItemStack を返す（メニュー処理はそれを直接増減させ setChanged を呼ぶ）。
     */
    private class PagedSlot extends Slot {
        private final AbstractEmpcEntity entity;
        private final int virtualIndex;

        PagedSlot(AbstractEmpcEntity entity, int virtualIndex, int x, int y) {
            super(new SimpleContainer(1), 0, x, y);
            this.entity = entity;
            this.virtualIndex = virtualIndex;
        }

        private EmpcItemStorage storage() {
            return entity.getInternalStorage();
        }

        private int getRealIndex() {
            return entity.getSlotIndexFor(virtualIndex, EmpcMenu.this.getCurrentPage());
        }

        private boolean isUsable() {
            return !entity.isRemoved();
        }

        @Override
        public ItemStack getItem() {
            return isUsable() ? storage().getStackInSlot(getRealIndex()) : ItemStack.EMPTY;
        }

        @Override
        public boolean hasItem() {
            return !getItem().isEmpty();
        }

        @Override
        public void set(ItemStack stack) {
            if (!isUsable()) {
                return;
            }
            storage().setStackInSlot(getRealIndex(), stack);
        }

        @Override
        public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
            set(newStack);
        }

        @Override
        public void setChanged() {
            entity.setChanged();
        }

        @Override
        public int getMaxStackSize() {
            return storage().getSlotLimit(getRealIndex());
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }

        @Override
        public ItemStack remove(int amount) {
            if (!isUsable()) {
                return ItemStack.EMPTY;
            }
            int realIndex = getRealIndex();
            ItemStack current = storage().getStackInSlot(realIndex);
            if (current.isEmpty() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack removed = current.split(amount);
            if (current.isEmpty()) {
                storage().setStackInSlot(realIndex, ItemStack.EMPTY);
            } else {
                entity.setChanged();
            }
            return removed;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isUsable() && storage().isItemValid(getRealIndex(), stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return isUsable();
        }
    }

    public int getCurrentPage() {
        return Math.max(0, Math.min(this.currentPage.get(), this.maxPages - 1));
    }

    public int getMaxPages() {
        return maxPages;
    }

    public BlockPos getBlockPos() {
        return pos;
    }

    /** サーバー側: ページを切り替え、新しいページの内容とページ番号をクライアントへ送る */
    public void changePageOnServer(int page) {
        if (page >= 0 && page < this.maxPages) {
            this.currentPage.set(page);
        }
        // ページが変わらなかった場合も応答して、クライアントの「切り替え待ち」を解除させる
        this.broadcastFullState();
    }

    /** クライアント側: ページ切り替えを要求した */
    public void markPageChangeRequested(int page) {
        this.pendingPage = page;
    }

    /** クライアント側: サーバーの確定応答を待っている間はスロット操作を受け付けない */
    public boolean isPageChangePending() {
        return this.pendingPage >= 0;
    }

    /** クライアント側: 次に要求すべきページの基準（未確定の要求があればそれを使う） */
    public int getDisplayedOrPendingPage() {
        return this.pendingPage >= 0 ? this.pendingPage : getCurrentPage();
    }

    @Override
    public void setData(int id, int data) {
        super.setData(id, data);
        // DataSlot はページ内容（SetContent）の後に届くため、ここで切り替え完了とみなせる
        this.pendingPage = -1;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.blockEntity == null) {
            return true; // クライアント側はサーバーの判定に従う
        }
        return this.blockEntity.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();
            int containerSlots = SLOTS_PER_PAGE;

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
                slot.setByPlayer(ItemStack.EMPTY, itemstack);
            } else {
                slot.setChanged();
            }
        }
        return itemstack;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.blockEntity != null && !player.level().isClientSide()) {
            this.blockEntity.stopOpen(player);
        }
    }
}
