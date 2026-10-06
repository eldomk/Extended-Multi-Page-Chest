package com.white.empc.block.entity;

import com.white.empc.EmpcMod;
import com.white.empc.storage.StorageBusGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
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
    private final StorageBusGuard storageBusGuard = new StorageBusGuard(this);

    /**
     * リンク先ハンドラーの並び（スロット番号の割り当て）のキャッシュ。
     * 1.20.1 版はスロットへアクセスする度に全リンクを走査・正規化しており、
     * 1 回の走査の途中でもスロット番号の割り当てがずれる可能性があった。
     * ここでは 1 tick の間は同じ割り当てを使い、リンク変更・破壊検知時のみ作り直す。
     */
    private @Nullable Layout layout;

    public ChestControllerEntity(BlockPos pos, BlockState state) {
        super(EmpcMod.CHEST_CONTROLLER_BE.get(), pos, state);
    }

    public Set<BlockPos> getLinkedChests() {
        return Collections.unmodifiableSet(this.linkedChests);
    }

    public void clearLinks() {
        this.linkedChests.clear();
        this.layout = null;
    }

    /** Capability プロバイダー */
    public IItemHandler getItemHandler(@Nullable Direction side) {
        return storageBusGuard.select(side, controllerHandler);
    }

    public void onNeighborChanged() {
        storageBusGuard.validate();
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
        onLinksChanged();
        return LinkResult.ADDED;
    }

    public boolean removeLinkedChest(BlockPos chestPos) {
        if (this.level == null) return false;

        BlockPos normalized = normalizeForRemoval(chestPos);
        if (normalized != null && linkedChests.remove(normalized)) {
            onLinksChanged();
            return true;
        }

        BlockPos equivalent = findEquivalentLinkedPos(chestPos);
        if (equivalent != null && linkedChests.remove(equivalent)) {
            onLinksChanged();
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

        storageBusGuard.validate();

        if (cleanupAndNormalizeLinks()) {
            onLinksChanged();
        }
    }

    private void onLinksChanged() {
        this.layout = null;
        setChanged();
        syncData();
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

        // 保存が片割れ側だった古いデータもここで代表へ統一
        return canonicalDoubleChestPos(storedPos);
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
        return otherPos.relative(reverseDir).equals(pos);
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

    private @Nullable IItemHandler queryItemHandler(BlockPos pos) {
        if (this.level == null || !this.level.isLoaded(pos)) return null;
        if (pos.equals(this.worldPosition)) return null;
        return this.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    private boolean hasItemHandler(BlockPos pos) {
        return queryItemHandler(pos) != null;
    }

    private boolean isChestLike(BlockState state) {
        return state.hasProperty(ChestBlock.TYPE);
    }

    private boolean isBefore(BlockPos a, BlockPos b) {
        if (a.getX() != b.getX()) return a.getX() < b.getX();
        if (a.getY() != b.getY()) return a.getY() < b.getY();
        return a.getZ() < b.getZ();
    }

    // ------------------------------------------------------------------
    // 結合ハンドラー
    // ------------------------------------------------------------------

    private record Segment(IItemHandler handler, @Nullable BlockEntity owner, int start, int size) {
        boolean isStale() {
            return owner != null && owner.isRemoved();
        }
    }

    private record Layout(List<Segment> segments, int totalSlots, long gameTime) {
    }

    private Layout getLayout() {
        Layout current = this.layout;
        long now = this.level == null ? 0L : this.level.getGameTime();
        if (current != null && current.gameTime() == now && !hasStaleSegment(current)) {
            return current;
        }
        current = buildLayout(now);
        this.layout = current;
        return current;
    }

    private static boolean hasStaleSegment(Layout layout) {
        for (Segment segment : layout.segments()) {
            if (segment.isStale()) return true;
        }
        return false;
    }

    private Layout buildLayout(long now) {
        List<Segment> segments = new ArrayList<>();
        if (this.level == null || this.isRemoved()) {
            return new Layout(segments, 0, now);
        }

        IdentityHashMap<IItemHandler, Boolean> seen = new IdentityHashMap<>();
        int cursor = 0;

        for (BlockPos storedPos : linkedChests) {
            if (!this.level.isLoaded(storedPos)) {
                continue;
            }

            BlockPos resolved = resolveLiveRepresentative(storedPos);
            if (resolved == null || !this.level.isLoaded(resolved)) {
                continue; // tick 側で掃除する
            }

            IItemHandler handler = queryItemHandler(resolved);
            if (handler == null || handler instanceof ControllerItemHandler) {
                continue; // コントローラー同士の再帰は許可しない
            }
            if (seen.put(handler, Boolean.TRUE) != null) {
                continue;
            }

            int size = handler.getSlots();
            if (size <= 0) {
                continue;
            }

            segments.add(new Segment(handler, this.level.getBlockEntity(resolved), cursor, size));
            cursor += size;
        }

        return new Layout(segments, cursor, now);
    }

    private @Nullable Segment resolveSegment(int slot) {
        if (slot < 0) return null;

        Layout current = getLayout();
        for (Segment segment : current.segments()) {
            if (slot < segment.start() + segment.size()) {
                if (slot < segment.start()) return null;
                if (segment.isStale()) return null;
                // リンク先のスロット数がこの tick 中に変わった場合の保険
                if (slot - segment.start() >= segment.handler().getSlots()) return null;
                return segment;
            }
        }
        return null;
    }

    private class ControllerItemHandler implements IItemHandlerModifiable {
        private boolean isAlive() {
            return !ChestControllerEntity.this.isRemoved() && ChestControllerEntity.this.level != null;
        }

        @Override
        public int getSlots() {
            return isAlive() ? getLayout().totalSlots() : 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (!isAlive()) return ItemStack.EMPTY;
            Segment segment = resolveSegment(slot);
            // 監視側の差分検出が狂わないよう、常にコピーを返す
            return segment == null ? ItemStack.EMPTY : segment.handler().getStackInSlot(slot - segment.start()).copy();
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) return ItemStack.EMPTY;
            if (!isAlive()) return stack;

            Segment segment = resolveSegment(slot);
            return segment == null ? stack : segment.handler().insertItem(slot - segment.start(), stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || !isAlive()) return ItemStack.EMPTY;

            Segment segment = resolveSegment(slot);
            return segment == null ? ItemStack.EMPTY : segment.handler().extractItem(slot - segment.start(), amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            if (!isAlive()) return 0;
            Segment segment = resolveSegment(slot);
            return segment == null ? 0 : segment.handler().getSlotLimit(slot - segment.start());
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (!isAlive()) return false;
            Segment segment = resolveSegment(slot);
            return segment != null && segment.handler().isItemValid(slot - segment.start(), stack);
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (!isAlive()) return;
            Segment segment = resolveSegment(slot);
            if (segment != null && segment.handler() instanceof IItemHandlerModifiable modifiable) {
                modifiable.setStackInSlot(slot - segment.start(), stack.copy());
            }
        }
    }

    // ------------------------------------------------------------------
    // 同期・保存
    // ------------------------------------------------------------------

    private void syncData() {
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);

        ListTag list = new ListTag();
        for (BlockPos pos : linkedChests) {
            list.add(NbtUtils.writeBlockPos(pos));
        }
        tag.put("LinkedChests", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        linkedChests.clear();
        layout = null;

        if (tag.contains("LinkedChests", Tag.TAG_LIST)) {
            ListTag list = (ListTag) tag.get("LinkedChests");
            if (list != null) {
                for (Tag element : list) {
                    BlockPos pos = readLinkedPos(element);
                    if (pos != null) {
                        linkedChests.add(pos);
                    }
                }
            }
        }
    }

    /** 1.21.1 形式（IntArray）と 1.20.1 形式（{X,Y,Z} Compound）の両方を読む */
    private static @Nullable BlockPos readLinkedPos(Tag element) {
        if (element instanceof IntArrayTag intArray) {
            int[] values = intArray.getAsIntArray();
            return values.length == 3 ? new BlockPos(values[0], values[1], values[2]) : null;
        }
        if (element instanceof CompoundTag compound && compound.contains("X") && compound.contains("Y") && compound.contains("Z")) {
            return new BlockPos(compound.getInt("X"), compound.getInt("Y"), compound.getInt("Z"));
        }
        return null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
