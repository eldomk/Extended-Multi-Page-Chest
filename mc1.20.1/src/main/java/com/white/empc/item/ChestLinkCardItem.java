package com.white.empc.item;

import com.white.empc.block.ChestControllerBlock;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class ChestLinkCardItem extends Item {
    public ChestLinkCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!hasLinkedController(stack, level)) {
            if (level.isClientSide) {
                showMissingControllerMessage(player);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide) {
            ChestLinkCardDataHelper.clearInvalidControllerData(stack, level);
        }
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return handleBlockInteraction(context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return handleBlockInteraction(context);
    }

    private InteractionResult handleBlockInteraction(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();

        if (player == null) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            ChestLinkCardDataHelper.clearInvalidControllerData(stack, level);
        }

        BlockEntity be = level.getBlockEntity(pos);

        // コントローラー登録
        if (level.getBlockState(pos).getBlock() instanceof ChestControllerBlock) {
            if (level.isClientSide) {
                return InteractionResult.sidedSuccess(true);
            }

            CompoundTag tag = stack.getOrCreateTag();
            tag.put(ChestLinkCardDataHelper.CONTROLLER_POS_TAG, NbtUtils.writeBlockPos(pos));
            tag.putString(ChestLinkCardDataHelper.CONTROLLER_DIMENSION_TAG, level.dimension().location().toString());

            player.displayClientMessage(
                    Component.translatable("message.empc.link_set").withStyle(ChatFormatting.GREEN),
                    true
            );
            return InteractionResult.SUCCESS;
        }

        // チェストリンク処理
        if (be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()) {
            if (level.isClientSide) {
                return InteractionResult.sidedSuccess(true);
            }

            CompoundTag tag = stack.getTag();

            if (tag != null && tag.contains(ChestLinkCardDataHelper.CONTROLLER_POS_TAG)) {

                if (!level.dimension().location().toString().equals(tag.getString(ChestLinkCardDataHelper.CONTROLLER_DIMENSION_TAG))) {
                    player.displayClientMessage(
                            Component.translatable("message.empc.wrong_dimension").withStyle(ChatFormatting.RED),
                            true
                    );
                    return InteractionResult.FAIL;
                }

                BlockPos controllerPos = NbtUtils.readBlockPos(tag.getCompound(ChestLinkCardDataHelper.CONTROLLER_POS_TAG));
                BlockEntity controllerBe = level.getBlockEntity(controllerPos);

                if (controllerBe instanceof ChestControllerEntity controller) {
                    boolean isRemoveMode = ChestLinkCardDataHelper.isRemoveMode(stack);
                    ChestLinkStorageMode storageMode = ChestLinkCardDataHelper.getStorageMode(stack);

                    if (isRemoveMode) {
                        if (controller.removeLinkedChest(pos)) {
                            player.displayClientMessage(
                                    Component.translatable("message.empc.chest_removed").withStyle(ChatFormatting.GOLD),
                                    true
                            );
                        } else {
                            player.displayClientMessage(
                                    Component.translatable("message.empc.chest_not_linked").withStyle(ChatFormatting.RED),
                                    true
                            );
                        }
                    } else {
                        if (!ChestControllerEntity.isWithinLinkRange(controllerPos, ChestControllerEntity.getChestBounds(level, pos))) {
                            player.displayClientMessage(
                                    Component.translatable("message.empc.out_of_range").withStyle(ChatFormatting.RED),
                                    true
                            );
                            return InteractionResult.FAIL;
                        }

                        ChestControllerEntity.LinkResult result = controller.addLinkedChest(pos, storageMode);

                        switch (result) {
                            case ADDED -> player.displayClientMessage(
                                    Component.translatable(storageMode.getLinkedMessageTranslationKey()).withStyle(storageMode.getFormatting()),
                                    true
                            );
                            case MODE_UPDATED -> player.displayClientMessage(
                                    Component.translatable(storageMode.getUpdatedMessageTranslationKey()).withStyle(storageMode.getFormatting()),
                                    true
                            );
                            case ALREADY_LINKED -> player.displayClientMessage(
                                    Component.translatable("message.empc.chest_already_linked").withStyle(ChatFormatting.YELLOW),
                                    true
                            );
                            case LIMIT_REACHED -> player.displayClientMessage(
                                    Component.translatable("message.empc.chest_limit").withStyle(ChatFormatting.RED),
                                    true
                            );
                            case INVALID_TARGET -> player.displayClientMessage(
                                    Component.translatable("message.empc.chest_not_linked").withStyle(ChatFormatting.RED),
                                    true
                            );
                        }
                    }

                    return InteractionResult.SUCCESS;
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.empc.controller_not_found").withStyle(ChatFormatting.RED),
                            true
                    );
                }

            } else {
                player.displayClientMessage(
                        Component.translatable("message.empc.card_not_linked").withStyle(ChatFormatting.RED),
                        true
                );
            }
        }

        return InteractionResult.PASS;
    }

    public static boolean hasLinkedController(ItemStack stack, @Nullable Level level) {
        if (!ChestLinkCardDataHelper.hasControllerData(stack)) {
            return false;
        }
        return level == null || !ChestLinkCardDataHelper.isKnownInvalidInLevel(stack, level);
    }

    public static void showMissingControllerMessage(Player player) {
        player.displayClientMessage(
                Component.translatable("message.empc.card_not_linked").withStyle(ChatFormatting.RED),
                true
        );
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();

        if (level != null && ChestLinkCardDataHelper.isKnownInvalidInLevel(stack, level)) {
            tooltip.add(Component.translatable("tooltip.empc.unlinked").withStyle(ChatFormatting.GRAY));
            return;
        }

        if (tag != null && tag.contains(ChestLinkCardDataHelper.CONTROLLER_POS_TAG)) {
            BlockPos pos = NbtUtils.readBlockPos(tag.getCompound(ChestLinkCardDataHelper.CONTROLLER_POS_TAG));
            boolean isRemoveMode = ChestLinkCardDataHelper.isRemoveMode(stack);
            ChestLinkStorageMode storageMode = ChestLinkCardDataHelper.getStorageMode(stack);

            tooltip.add(
                    (isRemoveMode
                            ? Component.translatable("tooltip.empc.mode_remove")
                            : Component.translatable("tooltip.empc.mode_add"))
                            .withStyle(isRemoveMode ? ChatFormatting.GOLD : ChatFormatting.AQUA)
            );
            tooltip.add(
                    Component.translatable(storageMode.getTooltipTranslationKey())
                            .withStyle(storageMode.getFormatting())
            );

            tooltip.add(
                    ChestControllerInfoHelper.controllerPosComponent(pos).copy()
            );

            int linkedCount = -1;

            if (level != null && level.dimension().location().toString().equals(tag.getString(ChestLinkCardDataHelper.CONTROLLER_DIMENSION_TAG))) {
                if (level.isLoaded(pos)) {
                    BlockEntity controllerBe = level.getBlockEntity(pos);
                    if (controllerBe instanceof ChestControllerEntity controller) {
                        linkedCount = controller.getLinkedChests().size();
                    }
                }
            }

            tooltip.add(
                    (linkedCount >= 0
                            ? ChestControllerInfoHelper.linkedCountComponent(linkedCount).copy()
                            : ChestControllerInfoHelper.linkedCountUnknownComponent().copy())
            );
        } else {
            tooltip.add(Component.translatable("tooltip.empc.unlinked").withStyle(ChatFormatting.GRAY));
        }
    }
}
