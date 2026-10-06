package com.white.empc.block;

import com.white.empc.block.entity.AbstractEmpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.material.PushReaction;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public abstract class AbstractEmpcBlock extends BaseEntityBlock {
    public static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);
    public static final String CONDENSED_DROP_TAG = "empc_condensed_drop";
    private static final int MAX_ITEMS_PER_DROP_ENTITY = 2_048;

    protected AbstractEmpcBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof AbstractEmpcEntity entity) {
                NetworkHooks.openScreen((ServerPlayer) player, entity, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!level.isClientSide && blockEntity instanceof AbstractEmpcEntity chest) {
                dropContentsAsCondensedEntities(level, pos, chest);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    private void dropContentsAsCondensedEntities(Level level, BlockPos pos, AbstractEmpcEntity chest) {
        Map<ItemStackKey, ItemStack> mergedDrops = new LinkedHashMap<>();

        for (int slot = 0; slot < chest.getItemHandler().getSlots(); slot++) {
            ItemStack stack = chest.getItemHandler().getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }

            ItemStackKey key = new ItemStackKey(stack);
            ItemStack merged = mergedDrops.get(key);
            if (merged == null) {
                mergedDrops.put(key, stack.copy());
            } else {
                merged.grow(stack.getCount());
            }

            chest.getItemHandler().setStackInSlot(slot, ItemStack.EMPTY);
        }

        for (ItemStack mergedStack : mergedDrops.values()) {
            spawnMergedDrop(level, pos, mergedStack);
        }
    }

    private void spawnMergedDrop(Level level, BlockPos pos, ItemStack mergedStack) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;

        while (!mergedStack.isEmpty()) {
            int dropCount = Math.min(MAX_ITEMS_PER_DROP_ENTITY, mergedStack.getCount());
            ItemStack drop = mergedStack.copy();
            drop.setCount(dropCount);
            mergedStack.shrink(dropCount);

            ItemEntity itemEntity = new ItemEntity(level, x, y, z, drop);
            if (dropCount > drop.getMaxStackSize()) {
                markCondensedDrop(itemEntity);
            }
            itemEntity.setDeltaMovement(0.0D, 0.0D, 0.0D);
            itemEntity.setDefaultPickUpDelay();
            level.addFreshEntity(itemEntity);
        }
    }

    public static void markCondensedDrop(ItemEntity itemEntity) {
        itemEntity.getPersistentData().putBoolean(CONDENSED_DROP_TAG, true);
    }

    public static boolean isCondensedDrop(ItemEntity itemEntity) {
        if (!itemEntity.isAlive()) {
            return false;
        }

        ItemStack stack = itemEntity.getItem();
        return !stack.isEmpty()
                && stack.getCount() > stack.getMaxStackSize()
                && (itemEntity.getPersistentData().getBoolean(CONDENSED_DROP_TAG) || hasLegacyCondensedDropTag(stack));
    }

    public static boolean migrateLegacyCondensedDrop(ItemEntity itemEntity) {
        if (!itemEntity.isAlive()) {
            return false;
        }

        ItemStack stack = itemEntity.getItem();
        if (!hasLegacyCondensedDropTag(stack)) {
            return false;
        }

        markCondensedDrop(itemEntity);
        clearCondensedDropMarker(stack);
        itemEntity.setItem(stack);
        return true;
    }

    public static boolean clearCondensedDropMarker(ItemStack stack) {
        if (!hasLegacyCondensedDropTag(stack)) {
            return false;
        }

        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return false;
        }

        tag.remove(CONDENSED_DROP_TAG);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
        return true;
    }

    private static boolean hasLegacyCondensedDropTag(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(CONDENSED_DROP_TAG);
    }

    private static final class ItemStackKey {
        private final Item item;
        private final CompoundTag tag;

        private ItemStackKey(ItemStack stack) {
            this.item = stack.getItem();
            this.tag = stack.hasTag() ? stack.getTag().copy() : null;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof ItemStackKey other)) {
                return false;
            }
            return this.item == other.item && Objects.equals(this.tag, other.tag);
        }

        @Override
        public int hashCode() {
            return Objects.hash(item, tag);
        }
    }

    // ★追加：蓋の開閉アニメーションを動かすためのシステム
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return (lvl, pos, st, be) -> {
            if (be instanceof AbstractEmpcEntity chest) {
                AbstractEmpcEntity.tick(lvl, pos, st, chest);
            }
        };
    }
}
