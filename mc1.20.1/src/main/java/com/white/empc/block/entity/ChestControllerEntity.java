package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import com.white.empc.item.ChestLinkStorageMode;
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
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChestControllerEntity extends BlockEntity {

    public enum LinkResult {
        ADDED,
        MODE_UPDATED,
        ALREADY_LINKED,
        LIMIT_REACHED,
        INVALID_TARGET
    }

    public static final int MAX_LINKS = 16;
    public static final int LINK_RANGE = 10;
    private static final int MIRROR_REFRESH_SLOTS_PER_TICK = 1024;
    private static final String LINKED_CHESTS_TAG = "LinkedChests";
    private static final String LINKED_CHEST_MODES_TAG = "LinkedChestModes";
    private static final String LINKED_CHEST_POS_TAG = "Pos";
    private static final String LINKED_CHEST_MODE_TAG = "Mode";

    // ここに入るのは「正規化済みの代表座標」だけ
    private final Set<BlockPos> linkedChests = new LinkedHashSet<>();
    private final Map<BlockPos, ChestLinkStorageMode> linkedChestModes = new HashMap<>();

    // 常に現在の有効リンク先を参照する動的 handler
    private final ControllerItemHandler controllerHandler = new ControllerItemHandler();
    private final LazyOptional<IItemHandlerModifiable> combinedHandler = LazyOptional.of(() -> controllerHandler);
    private boolean cacheDirty = true;
    private final List<IItemHandler> cachedHandlers = new ArrayList<>();
    private final List<Integer> cachedHandlerBaseSlots = new ArrayList<>();
    private final List<Integer> cachedHandlerSlotCounts = new ArrayList<>();
    private final List<ChestLinkStorageMode> cachedHandlerModes = new ArrayList<>();
    private final List<ItemStack> cachedSlotStacks = new ArrayList<>();
    private final List<VirtualSlot> cachedVirtualSlots = new ArrayList<>();
    private int cachedTotalSlots = 0;
    private int mirrorRefreshHandlerIndex = 0;
    private int mirrorRefreshLocalSlot = 0;

    public ChestControllerEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.CHEST_CONTROLLER_BE.get(), pos, state);
    }

    public Set<BlockPos> getLinkedChests() {
        return this.linkedChests;
    }

    public ChestLinkStorageMode getLinkedChestMode(BlockPos chestPos) {
        BlockPos equivalent = findEquivalentLinkedPos(chestPos);
        if (equivalent != null) {
            return getStoredLinkMode(equivalent);
        }
        return ChestLinkStorageMode.STORAGE;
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

    public LinkResult addLinkedChest(BlockPos chestPos, ChestLinkStorageMode storageMode) {
        if (this.level == null) return LinkResult.INVALID_TARGET;

        BlockPos normalized = normalizeForLink(chestPos);
        if (normalized == null) return LinkResult.INVALID_TARGET;

        BlockPos equivalent = findEquivalentLinkedPos(normalized);
        if (equivalent != null) {
            if (getStoredLinkMode(equivalent) == storageMode) {
                return LinkResult.ALREADY_LINKED;
            }

            linkedChestModes.put(equivalent, storageMode);
            markCacheDirty();
            setChanged();
            syncData();
            return LinkResult.MODE_UPDATED;
        }

        if (linkedChests.size() >= MAX_LINKS) {
            return LinkResult.LIMIT_REACHED;
        }

        linkedChests.add(normalized);
        linkedChestModes.put(normalized, storageMode);
        markCacheDirty();
        setChanged();
        syncData();
        return LinkResult.ADDED;
    }

    public boolean removeLinkedChest(BlockPos chestPos) {
        if (this.level == null) return false;

        BlockPos normalized = normalizeForRemoval(chestPos);
        if (normalized != null && linkedChests.remove(normalized)) {
            linkedChestModes.remove(normalized);
            markCacheDirty();
            setChanged();
            syncData();
            return true;
        }

        BlockPos equivalent = findEquivalentLinkedPos(chestPos);
        if (equivalent != null && linkedChests.remove(equivalent)) {
            linkedChestModes.remove(equivalent);
            markCacheDirty();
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
        if (this.level.getGameTime() % 20L == 0L) {
            boolean changed = cleanupAndNormalizeLinks();
            if (changed) {
                setChanged();
                syncData();
            }
        }

        rebuildCacheIfDirty();
        refreshMirrorSlice(MIRROR_REFRESH_SLOTS_PER_TICK);
    }

    private boolean cleanupAndNormalizeLinks() {
        if (this.level == null) return false;

        boolean changed = false;
        Set<BlockPos> rebuilt = new LinkedHashSet<>();
        Map<BlockPos, ChestLinkStorageMode> rebuiltModes = new HashMap<>();

        for (BlockPos storedPos : linkedChests) {
            BlockPos resolved = resolveLiveRepresentative(storedPos);
            if (resolved == null) {
                changed = true;
                continue;
            }

            ChestLinkStorageMode mode = getStoredLinkMode(storedPos);
            if (!storedPos.equals(resolved)) {
                changed = true;
            }

            if (!rebuilt.add(resolved)) {
                // 古いデータや二重登録を統一
                changed = true;
                continue;
            }

            rebuiltModes.put(resolved, mode);
        }

        if (changed) {
            linkedChests.clear();
            linkedChests.addAll(rebuilt);
            linkedChestModes.clear();
            linkedChestModes.putAll(rebuiltModes);
            markCacheDirty();
        } else if (linkedChestModes.size() != linkedChests.size()) {
            linkedChestModes.clear();
            linkedChestModes.putAll(rebuiltModes);
            markCacheDirty();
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

    private ChestLinkStorageMode getStoredLinkMode(BlockPos pos) {
        return linkedChestModes.getOrDefault(pos, ChestLinkStorageMode.STORAGE);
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

    private void markCacheDirty() {
        cacheDirty = true;
        mirrorRefreshHandlerIndex = 0;
        mirrorRefreshLocalSlot = 0;
    }

    private void rebuildCacheIfDirty() {
        if (!cacheDirty) {
            return;
        }
        if (this.level == null) {
            return;
        }

        cacheDirty = false;
        cachedHandlers.clear();
        cachedHandlerBaseSlots.clear();
        cachedHandlerSlotCounts.clear();
        cachedHandlerModes.clear();
        cachedSlotStacks.clear();
        cachedVirtualSlots.clear();
        cachedTotalSlots = 0;
        IdentityHashMap<IItemHandler, Boolean> seen = new IdentityHashMap<>();

        for (BlockPos storedPos : linkedChests) {
            BlockPos resolved = resolveLiveRepresentative(storedPos);
            if (resolved == null) {
                continue;
            }

            if (!this.level.isLoaded(resolved)) {
                continue;
            }

            BlockEntity be = this.level.getBlockEntity(resolved);
            if (be == null) {
                continue;
            }

            ChestLinkStorageMode mode = getStoredLinkMode(storedPos);
            be.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
                if (!seen.containsKey(handler)) {
                    seen.put(handler, Boolean.TRUE);
                    cachedHandlerBaseSlots.add(cachedTotalSlots);
                    cachedHandlers.add(handler);
                    int slotCount = handler.getSlots();
                    cachedHandlerSlotCounts.add(slotCount);
                    cachedHandlerModes.add(mode);
                    for (int localSlot = 0; localSlot < slotCount; localSlot++) {
                        ItemStack stack = handler.getStackInSlot(localSlot).copy();
                        cachedSlotStacks.add(stack);
                        if (mode.allowsExtraction() && !stack.isEmpty()) {
                            cachedVirtualSlots.add(VirtualSlot.real(handlerIndexOfLast(), localSlot));
                        }
                    }
                    if (mode.allowsInsertion()) {
                        cachedVirtualSlots.add(VirtualSlot.insertProxy(handlerIndexOfLast()));
                    }
                    cachedTotalSlots += slotCount;
                }
            });
        }
    }

    private void refreshMirrorSlice(int budgetSlots) {
        if (budgetSlots <= 0) {
            return;
        }

        rebuildCacheIfDirty();
        if (cacheDirty || cachedHandlers.isEmpty()) {
            return;
        }

        int remaining = budgetSlots;
        while (remaining > 0 && !cachedHandlers.isEmpty()) {
            if (mirrorRefreshHandlerIndex >= cachedHandlers.size()) {
                mirrorRefreshHandlerIndex = 0;
                mirrorRefreshLocalSlot = 0;
            }

            IItemHandler handler = cachedHandlers.get(mirrorRefreshHandlerIndex);
            int expectedSlotCount = cachedHandlerSlotCounts.get(mirrorRefreshHandlerIndex);
            int actualSlotCount = handler.getSlots();
            if (actualSlotCount != expectedSlotCount) {
                markCacheDirty();
                return;
            }

            int baseSlot = cachedHandlerBaseSlots.get(mirrorRefreshHandlerIndex);
            while (remaining > 0 && mirrorRefreshLocalSlot < expectedSlotCount) {
                int globalSlot = baseSlot + mirrorRefreshLocalSlot;
                boolean wasEmpty = cachedSlotStacks.get(globalSlot).isEmpty();
                ItemStack refreshedStack = handler.getStackInSlot(mirrorRefreshLocalSlot);
                updateCachedSlot(globalSlot, refreshedStack);
                if (wasEmpty != refreshedStack.isEmpty()) {
                    markCacheDirty();
                    return;
                }
                mirrorRefreshLocalSlot++;
                remaining--;
            }

            if (mirrorRefreshLocalSlot >= expectedSlotCount) {
                mirrorRefreshHandlerIndex++;
                mirrorRefreshLocalSlot = 0;
                if (mirrorRefreshHandlerIndex >= cachedHandlers.size()) {
                    mirrorRefreshHandlerIndex = 0;
                    break;
                }
            }
        }
    }

    private void refreshHandlerMirror(int handlerIndex) {
        rebuildCacheIfDirty();
        if (cacheDirty || handlerIndex < 0 || handlerIndex >= cachedHandlers.size()) {
            return;
        }

        IItemHandler handler = cachedHandlers.get(handlerIndex);
        int expectedSlotCount = cachedHandlerSlotCounts.get(handlerIndex);
        int actualSlotCount = handler.getSlots();
        if (actualSlotCount != expectedSlotCount) {
            markCacheDirty();
            return;
        }

        int baseSlot = cachedHandlerBaseSlots.get(handlerIndex);
        for (int localSlot = 0; localSlot < expectedSlotCount; localSlot++) {
            updateCachedSlot(baseSlot + localSlot, handler.getStackInSlot(localSlot));
        }
    }

    private void updateCachedSlot(int globalSlot, ItemStack stack) {
        if (globalSlot < 0 || globalSlot >= cachedSlotStacks.size()) {
            return;
        }
        cachedSlotStacks.set(globalSlot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    private void refreshSingleSlot(int handlerIndex, int localSlot) {
        rebuildCacheIfDirty();
        if (cacheDirty || handlerIndex < 0 || handlerIndex >= cachedHandlers.size()) {
            return;
        }

        int expectedSlotCount = cachedHandlerSlotCounts.get(handlerIndex);
        if (localSlot < 0 || localSlot >= expectedSlotCount) {
            return;
        }

        IItemHandler handler = cachedHandlers.get(handlerIndex);
        if (handler.getSlots() != expectedSlotCount) {
            markCacheDirty();
            return;
        }

        int globalSlot = cachedHandlerBaseSlots.get(handlerIndex) + localSlot;
        boolean wasEmpty = cachedSlotStacks.get(globalSlot).isEmpty();
        ItemStack refreshedStack = handler.getStackInSlot(localSlot);
        updateCachedSlot(globalSlot, refreshedStack);
        if (wasEmpty != refreshedStack.isEmpty()) {
            markCacheDirty();
        }
    }

    private int handlerIndexOfLast() {
        return cachedHandlers.size() - 1;
    }

    private ChestLinkStorageMode getHandlerMode(int handlerIndex) {
        if (handlerIndex < 0 || handlerIndex >= cachedHandlerModes.size()) {
            return ChestLinkStorageMode.STORAGE;
        }
        return cachedHandlerModes.get(handlerIndex);
    }

    private static final class SlotRef {
        private final int handlerIndex;
        private final int localSlot;
        private final boolean insertProxy;

        private SlotRef(int handlerIndex, int localSlot, boolean insertProxy) {
            this.handlerIndex = handlerIndex;
            this.localSlot = localSlot;
            this.insertProxy = insertProxy;
        }
    }

    private record VirtualSlot(int handlerIndex, int localSlot, boolean insertProxy) {
        private static VirtualSlot real(int handlerIndex, int localSlot) {
            return new VirtualSlot(handlerIndex, localSlot, false);
        }

        private static VirtualSlot insertProxy(int handlerIndex) {
            return new VirtualSlot(handlerIndex, -1, true);
        }
    }

    private @Nullable SlotRef resolveSlot(int slot) {
        if (slot < 0) return null;
        rebuildCacheIfDirty();
        if (slot >= cachedVirtualSlots.size()) {
            return null;
        }
        VirtualSlot virtualSlot = cachedVirtualSlots.get(slot);
        return new SlotRef(virtualSlot.handlerIndex(), virtualSlot.localSlot(), virtualSlot.insertProxy());
    }

    private @Nullable IItemHandler getResolvedHandler(int handlerIndex) {
        rebuildCacheIfDirty();
        if (handlerIndex < 0 || handlerIndex >= cachedHandlers.size()) {
            return null;
        }
        return cachedHandlers.get(handlerIndex);
    }

    private int toGlobalSlot(int handlerIndex, int localSlot) {
        if (handlerIndex < 0 || handlerIndex >= cachedHandlerBaseSlots.size()) {
            return -1;
        }
        return cachedHandlerBaseSlots.get(handlerIndex) + localSlot;
    }

    private @NotNull ItemStack insertIntoHandler(int handlerIndex, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (!getHandlerMode(handlerIndex).allowsInsertion()) {
            return stack;
        }

        IItemHandler handler = getResolvedHandler(handlerIndex);
        if (handler == null) {
            return stack;
        }

        int slotCount = cachedHandlerSlotCounts.get(handlerIndex);
        ItemStack remainder = stack;
        for (int localSlot = 0; localSlot < slotCount && !remainder.isEmpty(); localSlot++) {
            int beforeCount = remainder.getCount();
            remainder = handler.insertItem(localSlot, remainder, simulate);
            if (!simulate && remainder.getCount() != beforeCount) {
                refreshSingleSlot(handlerIndex, localSlot);
            }
        }

        return remainder;
    }

    private boolean canInsertIntoHandler(int handlerIndex, @NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (!getHandlerMode(handlerIndex).allowsInsertion()) {
            return false;
        }

        IItemHandler handler = getResolvedHandler(handlerIndex);
        if (handler == null) {
            return false;
        }

        int slotCount = cachedHandlerSlotCounts.get(handlerIndex);
        for (int localSlot = 0; localSlot < slotCount; localSlot++) {
            if (!handler.isItemValid(localSlot, stack)) {
                continue;
            }
            ItemStack remainder = handler.insertItem(localSlot, stack, true);
            if (remainder.getCount() < stack.getCount()) {
                return true;
            }
        }

        return false;
    }

    private class ControllerItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            rebuildCacheIfDirty();
            return cachedVirtualSlots.size();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            SlotRef ref = resolveSlot(slot);
            if (ref == null || ref.insertProxy) {
                return ItemStack.EMPTY;
            }
            int globalSlot = toGlobalSlot(ref.handlerIndex, ref.localSlot);
            if (globalSlot < 0 || globalSlot >= cachedSlotStacks.size()) {
                return ItemStack.EMPTY;
            }
            return cachedSlotStacks.get(globalSlot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return ItemStack.EMPTY;

            SlotRef ref = resolveSlot(slot);
            if (ref == null) {
                return stack;
            }

            if (ref.insertProxy) {
                return insertIntoHandler(ref.handlerIndex, stack, simulate);
            }

            IItemHandler handler = getResolvedHandler(ref.handlerIndex);
            if (handler == null) {
                return stack;
            }
            if (!getHandlerMode(ref.handlerIndex).allowsInsertion()) {
                return stack;
            }

            ItemStack remainder = handler.insertItem(ref.localSlot, stack, simulate);
            if (!simulate) {
                refreshSingleSlot(ref.handlerIndex, ref.localSlot);
            }
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) return ItemStack.EMPTY;

            SlotRef ref = resolveSlot(slot);
            if (ref == null || ref.insertProxy) {
                return ItemStack.EMPTY;
            }
            if (!getHandlerMode(ref.handlerIndex).allowsExtraction()) {
                return ItemStack.EMPTY;
            }

            IItemHandler handler = getResolvedHandler(ref.handlerIndex);
            if (handler == null) {
                return ItemStack.EMPTY;
            }

            ItemStack extracted = handler.extractItem(ref.localSlot, amount, simulate);
            if (!simulate) {
                refreshSingleSlot(ref.handlerIndex, ref.localSlot);
            }
            return extracted;
        }

        @Override
        public int getSlotLimit(int slot) {
            SlotRef ref = resolveSlot(slot);
            if (ref == null) {
                return 0;
            }
            if (ref.insertProxy) {
                return 64;
            }

            IItemHandler handler = getResolvedHandler(ref.handlerIndex);
            return handler == null ? 0 : handler.getSlotLimit(ref.localSlot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            SlotRef ref = resolveSlot(slot);
            if (ref == null) {
                return false;
            }
            if (ref.insertProxy) {
                return canInsertIntoHandler(ref.handlerIndex, stack);
            }
            if (!getHandlerMode(ref.handlerIndex).allowsInsertion()) {
                return false;
            }

            IItemHandler handler = getResolvedHandler(ref.handlerIndex);
            return handler != null && handler.isItemValid(ref.localSlot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            SlotRef ref = resolveSlot(slot);
            if (ref == null || ref.insertProxy || getHandlerMode(ref.handlerIndex) != ChestLinkStorageMode.STORAGE) {
                return;
            }

            IItemHandler handler = getResolvedHandler(ref.handlerIndex);
            if (handler instanceof IItemHandlerModifiable modifiable) {
                modifiable.setStackInSlot(ref.localSlot, stack);
                refreshSingleSlot(ref.handlerIndex, ref.localSlot);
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
        tag.put(LINKED_CHESTS_TAG, list);

        ListTag modeList = new ListTag();
        for (BlockPos pos : linkedChests) {
            CompoundTag entry = new CompoundTag();
            entry.put(LINKED_CHEST_POS_TAG, NbtUtils.writeBlockPos(pos));
            entry.putString(LINKED_CHEST_MODE_TAG, getStoredLinkMode(pos).getSerializedName());
            modeList.add(entry);
        }
        tag.put(LINKED_CHEST_MODES_TAG, modeList);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        linkedChests.clear();
        linkedChestModes.clear();

        if (tag.contains(LINKED_CHESTS_TAG, Tag.TAG_LIST)) {
            ListTag list = tag.getList(LINKED_CHESTS_TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                BlockPos pos = NbtUtils.readBlockPos(list.getCompound(i));
                linkedChests.add(pos);
                linkedChestModes.put(pos, ChestLinkStorageMode.STORAGE);
            }
        }

        if (tag.contains(LINKED_CHEST_MODES_TAG, Tag.TAG_LIST)) {
            ListTag modeList = tag.getList(LINKED_CHEST_MODES_TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < modeList.size(); i++) {
                CompoundTag entry = modeList.getCompound(i);
                if (!entry.contains(LINKED_CHEST_POS_TAG, Tag.TAG_COMPOUND)) {
                    continue;
                }

                BlockPos pos = NbtUtils.readBlockPos(entry.getCompound(LINKED_CHEST_POS_TAG));
                if (!linkedChests.contains(pos)) {
                    continue;
                }

                linkedChestModes.put(
                        pos,
                        ChestLinkStorageMode.fromSerializedName(entry.getString(LINKED_CHEST_MODE_TAG))
                );
            }
        }

        markCacheDirty();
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
