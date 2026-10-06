package com.white.empc.storage;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.function.Consumer;

/**
 * マルチページチェストの実体ストレージ。
 *
 * <p>NeoForge 標準の {@link ItemStackHandler#insertItem} は空きスロットへ挿入する際に
 * 呼び出し元から渡された ItemStack インスタンスをそのまま内部に保持する。
 * 呼び出し元（搬送 Mod 等）が挿入後にその ItemStack を再利用・変更すると
 * チェスト内のアイテムも一緒に書き換わり、高速搬入時の消失・増殖の原因になるため、
 * ここでは必ずコピーを保持する。</p>
 *
 * <p>このクラスの {@link #getStackInSlot} は内部の実体を返す（GUI のスロット用）。
 * 外部 Mod へは必ず {@link ExternalItemHandler} 経由で公開すること。</p>
 */
public class EmpcItemStorage extends ItemStackHandler {
    private final Runnable changeListener;

    public EmpcItemStorage(int size, Runnable changeListener) {
        super(size);
        this.changeListener = changeListener;
    }

    @Override
    protected void onContentsChanged(int slot) {
        changeListener.run();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!isItemValid(slot, stack)) {
            return stack;
        }

        validateSlotIndex(slot);

        ItemStack existing = this.stacks.get(slot);
        int limit = getStackLimit(slot, stack);

        if (!existing.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(stack, existing)) {
                return stack;
            }
            limit -= existing.getCount();
        }

        if (limit <= 0) {
            return stack;
        }

        int accepted = Math.min(limit, stack.getCount());

        if (!simulate) {
            if (existing.isEmpty()) {
                // 呼び出し元のインスタンスは絶対に保持しない
                this.stacks.set(slot, stack.copyWithCount(accepted));
            } else {
                existing.grow(accepted);
            }
            onContentsChanged(slot);
        }

        return accepted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - accepted);
    }

    /** ページ内の全スロットが空か（GUI・ドロップ用の高速判定） */
    public boolean isEmpty() {
        for (ItemStack stack : this.stacks) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** ブロック破壊時のドロップ用: 全スロットを空にしつつ中身を順に渡す */
    public void drainTo(Consumer<ItemStack> consumer) {
        for (int i = 0; i < this.stacks.size(); i++) {
            ItemStack stack = this.stacks.get(i);
            if (!stack.isEmpty()) {
                this.stacks.set(i, ItemStack.EMPTY);
                consumer.accept(stack);
            }
        }
        changeListener.run();
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        int expectedSize = this.stacks.size();
        LegacyItemFixer.upgradeItemList(nbt.getList("Items", Tag.TAG_COMPOUND));
        super.deserializeNBT(provider, nbt);

        // ティアごとのスロット数はコードで決まる。保存データ側のサイズで縮めない。
        if (this.stacks.size() != expectedSize) {
            var loaded = this.stacks;
            setSize(expectedSize);
            for (int i = 0; i < Math.min(loaded.size(), expectedSize); i++) {
                this.stacks.set(i, loaded.get(i));
            }
        }
    }
}
