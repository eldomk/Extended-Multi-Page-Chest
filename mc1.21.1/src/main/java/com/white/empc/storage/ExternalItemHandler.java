package com.white.empc.storage;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 外部 Mod（AE2 / RS / ホッパー / パイプ等）へ公開する IItemHandler。
 *
 * <ul>
 *   <li>{@link #getStackInSlot} は常にコピーを返す。AE2・RS などのストレージ監視は
 *       前回値と比較して差分を計算するため、内部の実体を返すと
 *       「チェスト側で数が増減しても参照先ごと変わってしまい差分が検出されない」
 *       状態になり、端末上の数が実数とずれて取り出し時の消失・増殖に繋がる。</li>
 *   <li>所有 BlockEntity が既に破壊済みなら一切の入出力を拒否する。
 *       コントローラー経由などで古い参照が残っていても、
 *       破壊後（中身はドロップ済み）のストレージへ挿入して消失させたり、
 *       ドロップ済みの中身を再度取り出して増殖させたりしない。</li>
 * </ul>
 */
public class ExternalItemHandler implements IItemHandlerModifiable {
    private final IItemHandlerModifiable delegate;
    private final BlockEntity owner;

    public ExternalItemHandler(IItemHandlerModifiable delegate, BlockEntity owner) {
        this.delegate = delegate;
        this.owner = owner;
    }

    private boolean isAlive() {
        return !owner.isRemoved();
    }

    @Override
    public int getSlots() {
        return delegate.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (!isAlive()) {
            return ItemStack.EMPTY;
        }
        return delegate.getStackInSlot(slot).copy();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isAlive()) {
            return stack;
        }
        return delegate.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!isAlive() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        return delegate.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return delegate.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return isAlive() && delegate.isItemValid(slot, stack);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (!isAlive()) {
            return;
        }
        delegate.setStackInSlot(slot, stack.copy());
    }
}
