package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ChestControllerEntity extends BlockEntity {

    public enum LinkResult {
        ADDED,
        ALREADY_LINKED,
        LIMIT_REACHED,
        INVALID_TARGET
    }

    public static final int MAX_LINKS = 16;
    public static final int LINK_RANGE = 10;

    // ここに入るのは「正規化済みの代表座標」だけ
    private final Set<BlockPos> linkedChests = new LinkedHashSet<>();

    // 常に現在の有効リンク先を参照する動的 handler
    private final ControllerItemHandler controllerHandler = new ControllerItemHandler();
    private final LazyOptional<IItemHandlerModifiable> combinedHandler = LazyOptional.of(() -> controllerHandler);

    public ChestControllerEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.CHEST_CONTROLLER_BE.get(), pos, state);
    }

    public Set<BlockPos> getLinkedChests() {
        return this.linkedChests;
    }

    public static AABB getLinkRangeBox(BlockPos controllerPos) {
        return new AABB(controllerPos).inflate(LINK_RANGE + 0.001D);
    }

    public static boolean isWithinLinkRange(BlockPos controllerPos, AABB targetBox) {
        AABB rangeBox = getLinkRangeBox(controllerPos);
        double epsilon = 1.0E-4D;

        return targetBox.minX >= rangeBox.minX - epsilon
                && targetBox.minY >= rangeBox.minY - epsilon
                && targetBox.minZ >= rangeBox.minZ - epsilon
                && targetBox.maxX <= rangeBox.maxX + epsilon
                && targetBox.maxY <= rangeBox.maxY + epsilon
                && targetBox.maxZ <= rangeBox.maxZ + epsilon;
    }

    public static AABB getChestBounds(Level level, BlockPos chestPos) {
        BlockState chestState = level.getBlockState(chestPos);
        if (!(chestState.getBlock() instanceof ChestBlock) || !chestState.hasProperty(ChestBlock.TYPE)) {
            return new AABB(chestPos);
        }

        ChestType type = chestState.getValue(ChestBlock.TYPE);
        if (type == ChestType.SINGLE) {
            return new AABB(chestPos);
        }

        Direction otherHalfDir = ChestBlock.getConnectedDirection(chestState);
        BlockPos otherHalfPos = chestPos.relative(otherHalfDir);
        if (!level.isLoaded(otherHalfPos)) {
            return new AABB(chestPos);
        }

        BlockState otherHalfState = level.getBlockState(otherHalfPos);
        if (!otherHalfState.is(chestState.getBlock()) || !otherHalfState.hasProperty(ChestBlock.TYPE)) {
            return new AABB(chestPos);
        }

        return new AABB(chestPos).minmax(new AABB(otherHalfPos));
    }

    public LinkResult addLinkedChest(BlockPos chestPos) {
        if (this.level == null) return LinkResult.INVALID_TARGET;

        BlockPos normalized = normalizeForLink(chestPos);
        if (normalized == null) return LinkResult.INVALID_TARGET;

        if (containsEquivalentLink(normalized)) {
            return LinkResult.ALREADY_LINKED;
        }

        if (linkedChests.size() >= MAX_LINKS) {
            return LinkResult.LIMIT_REACHED;
        }

        linkedChests.add(normalized);
        setChanged();
        syncData();
        return LinkResult.ADDED;
    }

    public boolean removeLinkedChest(BlockPos chestPos) {
        if (this.level == null) return false;

        BlockPos normalized = normalizeForRemoval(chestPos);
        if (normalized != null && linkedChests.remove(normalized)) {
            setChanged();
            syncData();
            return true;
        }

        BlockPos equivalent = findEquivalentLinkedPos(chestPos);
        if (equivalent != null && linkedChests.remove(equivalent)) {
            setChanged();
            syncData();
            return true;
        }

        return false;
    }

    public boolean isLinkedChest(BlockPos chestPos) {
        if (this.level == null) return false;

        BlockPos normalized = normalizeForRemoval(chestPos);
        if (normalized != null && linkedChests.contains(normalized)) {
            return true;
        }

        return findEquivalentLinkedPos(chestPos) != null;
    }

    public void tick() {
        if (this.level == null || this.level.isClientSide) return;
        if (this.level.getGameTime() % 20L != 0L) return;

        boolean changed = cleanupAndNormalizeLinks();
        if (changed) {
            setChanged();
            syncData();
        }
    }

    private boolean cleanupAndNormalizeLinks() {
        if (this.level == null) return false;

        boolean changed = false;
        Set<BlockPos> rebuilt = new LinkedHashSet<>();

        for (BlockPos storedPos : linkedChests) {
            BlockPos resolved = resolveLiveRepresentative(storedPos);
            if (resolved == null) {
                changed = true;
                continue;
            }

            if (!storedPos.equals(resolved)) {
                changed = true;
            }

            if (!rebuilt.add(resolved)) {
                // 古いデータや二重登録を統一
                changed = true;
            }
        }

        if (changed) {
            linkedChests.clear();
            linkedChests.addAll(rebuilt);
        }

        return changed;
    }

    private boolean containsEquivalentLink(BlockPos pos) {
        if (linkedChests.contains(pos)) return true;

        for (BlockPos stored : linkedChests) {
            BlockPos normalizedStored = normalizeForRemoval(stored);
            if (normalizedStored != null && normalizedStored.equals(pos)) {
                return true;
            }
        }
        return false;
    }

    private @Nullable BlockPos findEquivalentLinkedPos(BlockPos pos) {
        BlockPos normalized = normalizeForRemoval(pos);
        if (normalized == null) return null;

        if (linkedChests.contains(normalized)) {
            return normalized;
        }

        for (BlockPos stored : linkedChests) {
            BlockPos normalizedStored = normalizeForRemoval(stored);
            if (normalizedStored != null && normalizedStored.equals(normalized)) {
                return stored;
            }
        }

        return null;
    }

    /**
     * 登録時の正規化。
     * ラージチェストなら左右どちらを押しても同じ代表座標へ寄せる。
     * 成立していないラージチェストは無効。
     */
    private @Nullable BlockPos normalizeForLink(BlockPos pos) {
        if (this.level == null) return null;
        if (!this.level.isLoaded(pos)) return null;

        BlockState state = this.level.getBlockState(pos);

        if (!hasItemHandler(pos)) {
            return null;
        }

        if (!isChestLike(state)) {
            return pos.immutable();
        }

        ChestType type = state.getValue(ChestBlock.TYPE);
        if (type == ChestType.SINGLE) {
            return pos.immutable();
        }

        if (!isValidDoubleChest(pos)) {
            return null;
        }

        return canonicalDoubleChestPos(pos);
    }

    /**
     * 削除・照会時の正規化。
     * 片割れが壊れていても、現在存在する側から旧代表座標を導ける範囲では導く。
     * ただし移動後追跡はしない。
     */
    private @Nullable BlockPos normalizeForRemoval(BlockPos pos) {
        if (this.level == null) return pos.immutable();
        if (!this.level.isLoaded(pos)) return pos.immutable();

        BlockState state = this.level.getBlockState(pos);

        if (!isChestLike(state)) {
            return pos.immutable();
        }

        ChestType type = state.getValue(ChestBlock.TYPE);
        if (type == ChestType.SINGLE) {
            return pos.immutable();
        }

        Direction otherHalfDir = ChestBlock.getConnectedDirection(state);
        BlockPos otherPos = pos.relative(otherHalfDir);

        if (!this.level.isLoaded(otherPos)) {
            return pos.immutable();
        }

        BlockState otherState = this.level.getBlockState(otherPos);
        if (!otherState.is(state.getBlock()) || !isChestLike(otherState)) {
            return pos.immutable();
        }

        return isBefore(pos, otherPos) ? pos.immutable() : otherPos.immutable();
    }

    /**
     * 現在の保存座標が、まだ同じ対象として成立しているか厳格に判定する。
     *
     * 安全性重視:
     * - ラージチェストは「両半分がその場で正しく成立している時だけ有効」
     * - 片割れ破壊、別位置へ移動、向き崩れは全て null
     * - 移動先の追跡はしない
     */
    private @Nullable BlockPos resolveLiveRepresentative(BlockPos storedPos) {
        if (this.level == null) return null;
        if (!this.level.isLoaded(storedPos)) {
            // 未読込 chunk の時は即削除せず、そのまま保持
            return storedPos.immutable();
        }

        BlockState state = this.level.getBlockState(storedPos);

        if (!hasItemHandler(storedPos)) {
            return null;
        }

        if (!isChestLike(state)) {
            return storedPos.immutable();
        }

        ChestType type = state.getValue(ChestBlock.TYPE);

        if (type == ChestType.SINGLE) {
            return storedPos.immutable();
        }

        if (!isValidDoubleChest(storedPos)) {
            return null;
        }

        BlockPos canonical = canonicalDoubleChestPos(storedPos);

        // 保存が片割れ側だった古いデータもここで代表へ統一
        return canonical;
    }

    private boolean isValidDoubleChest(BlockPos pos) {
        if (this.level == null || !this.level.isLoaded(pos)) return false;

        BlockState state = this.level.getBlockState(pos);
        if (!isChestLike(state)) return false;
        if (!hasItemHandler(pos)) return false;

        ChestType type = state.getValue(ChestBlock.TYPE);
        if (type == ChestType.SINGLE) return false;

        Direction otherHalfDir = ChestBlock.getConnectedDirection(state);
        BlockPos otherPos = pos.relative(otherHalfDir);

        if (!this.level.isLoaded(otherPos)) return false;

        BlockState otherState = this.level.getBlockState(otherPos);
        if (!otherState.is(state.getBlock())) return false;
        if (!isChestLike(otherState)) return false;
        if (!hasItemHandler(otherPos)) return false;

        ChestType otherType = otherState.getValue(ChestBlock.TYPE);
        if (otherType == ChestType.SINGLE) return false;
        if (otherType == type) return false; // LEFT/RIGHT が逆になっていないとおかしい

        Direction reverseDir = ChestBlock.getConnectedDirection(otherState);
        if (!otherPos.relative(reverseDir).equals(pos)) return false;

        return true;
    }

    private BlockPos canonicalDoubleChestPos(BlockPos pos) {
        if (this.level == null || !this.level.isLoaded(pos)) {
            return pos.immutable();
        }

        BlockState state = this.level.getBlockState(pos);
        Direction otherHalfDir = ChestBlock.getConnectedDirection(state);
        BlockPos otherPos = pos.relative(otherHalfDir);

        return isBefore(pos, otherPos) ? pos.immutable() : otherPos.immutable();
    }

    private boolean hasItemHandler(BlockPos pos) {
        if (this.level == null || !this.level.isLoaded(pos)) return false;

        BlockEntity be = this.level.getBlockEntity(pos);
        return be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent();
    }

    private boolean isChestLike(BlockState state) {
        return state.hasProperty(ChestBlock.TYPE);
    }

    private boolean isBefore(BlockPos a, BlockPos b) {
        if (a.getX() != b.getX()) return a.getX() < b.getX();
        if (a.getY() != b.getY()) return a.getY() < b.getY();
        return a.getZ() < b.getZ();
    }

    private List<IItemHandlerModifiable> getLiveHandlers() {
        List<IItemHandlerModifiable> handlers = new ArrayList<>();
        if (this.level == null) return handlers;

        boolean changed = cleanupAndNormalizeLinks();

        IdentityHashMap<IItemHandlerModifiable, Boolean> seen = new IdentityHashMap<>();

        for (BlockPos storedPos : linkedChests) {
            BlockPos resolved = resolveLiveRepresentative(storedPos);
            if (resolved == null) {
                changed = true;
                continue;
            }

            if (!this.level.isLoaded(resolved)) {
                continue;
            }

            BlockEntity be = this.level.getBlockEntity(resolved);
            if (be == null) {
                changed = true;
                continue;
            }

            be.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
                if (handler instanceof IItemHandlerModifiable modifiable) {
                    if (!seen.containsKey(modifiable)) {
                        seen.put(modifiable, Boolean.TRUE);
                        handlers.add(modifiable);
                    }
                }
            });
        }

        if (changed) {
            setChanged();
            syncData();
        }

        return handlers;
    }

    private static final class SlotRef {
        private final IItemHandlerModifiable handler;
        private final int localSlot;

        private SlotRef(IItemHandlerModifiable handler, int localSlot) {
            this.handler = handler;
            this.localSlot = localSlot;
        }
    }

    private @Nullable SlotRef resolveSlot(int slot) {
        if (slot < 0) return null;

        List<IItemHandlerModifiable> handlers = getLiveHandlers();
        int cursor = slot;

        for (IItemHandlerModifiable handler : handlers) {
            int slots = handler.getSlots();
            if (cursor < slots) {
                return new SlotRef(handler, cursor);
            }
            cursor -= slots;
        }

        return null;
    }

    private class ControllerItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            int total = 0;
            for (IItemHandlerModifiable handler : getLiveHandlers()) {
                total += handler.getSlots();
            }
            return total;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            SlotRef ref = resolveSlot(slot);
            return ref == null ? ItemStack.EMPTY : ref.handler.getStackInSlot(ref.localSlot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return ItemStack.EMPTY;

            SlotRef ref = resolveSlot(slot);
            return ref == null ? stack : ref.handler.insertItem(ref.localSlot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;

            SlotRef ref = resolveSlot(slot);
            return ref == null ? ItemStack.EMPTY : ref.handler.extractItem(ref.localSlot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            SlotRef ref = resolveSlot(slot);
            return ref == null ? 0 : ref.handler.getSlotLimit(ref.localSlot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            SlotRef ref = resolveSlot(slot);
            return ref != null && ref.handler.isItemValid(ref.localSlot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            SlotRef ref = resolveSlot(slot);
            if (ref != null) {
                ref.handler.setStackInSlot(ref.localSlot, stack);
            }
        }
    }

    private void syncData() {
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return combinedHandler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        ListTag list = new ListTag();
        for (BlockPos pos : linkedChests) {
            list.add(NbtUtils.writeBlockPos(pos));
        }
        tag.put("LinkedChests", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        linkedChests.clear();

        if (tag.contains("LinkedChests", Tag.TAG_LIST)) {
            ListTag list = tag.getList("LinkedChests", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                linkedChests.add(NbtUtils.readBlockPos(list.getCompound(i)));
            }
        }

        cleanupAndNormalizeLinks();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        combinedHandler.invalidate();
    }
}
