package com.white.empc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.block.entity.CoreChestEntity;
import com.white.empc.block.entity.IronChestEntity;
import com.white.empc.block.entity.GoldChestEntity;
import com.white.empc.block.entity.DiamondChestEntity;
import com.white.empc.block.entity.EmeraldChestEntity;
import com.white.empc.block.entity.NetheriteChestEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class EmpcItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final CoreChestEntity coreEntity;
    private final IronChestEntity ironEntity;
    private final GoldChestEntity goldEntity;
    private final DiamondChestEntity diamondEntity;
    private final EmeraldChestEntity emeraldEntity;
    private final NetheriteChestEntity netheriteEntity;

    public EmpcItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

        this.coreEntity = new CoreChestEntity(BlockPos.ZERO, EmpcMod.CORE_CHEST_BLOCK.get().defaultBlockState());
        this.ironEntity = new IronChestEntity(BlockPos.ZERO, EmpcMod.IRON_CHEST_BLOCK.get().defaultBlockState());
        this.goldEntity = new GoldChestEntity(BlockPos.ZERO, EmpcMod.GOLD_CHEST_BLOCK.get().defaultBlockState());
        this.diamondEntity = new DiamondChestEntity(BlockPos.ZERO, EmpcMod.DIAMOND_CHEST_BLOCK.get().defaultBlockState());
        this.emeraldEntity = new EmeraldChestEntity(BlockPos.ZERO, EmpcMod.EMERALD_CHEST_BLOCK.get().defaultBlockState());
        this.netheriteEntity = new NetheriteChestEntity(BlockPos.ZERO, EmpcMod.NETHERITE_CHEST_BLOCK.get().defaultBlockState());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        AbstractEmpcEntity entityToRender = diamondEntity;

        if (stack.getItem() == EmpcMod.CORE_CHEST_ITEM.get()) {
        entityToRender = coreEntity;
        } else if (stack.getItem() == EmpcMod.IRON_CHEST_ITEM.get()) {
            entityToRender = ironEntity;
        } else if (stack.getItem() == EmpcMod.GOLD_CHEST_ITEM.get()) {
            entityToRender = goldEntity;
        } else if (stack.getItem() == EmpcMod.DIAMOND_CHEST_ITEM.get()) {
            entityToRender = diamondEntity;
        } else if (stack.getItem() == EmpcMod.EMERALD_CHEST_ITEM.get()) { // ★ここに追加
            entityToRender = emeraldEntity;
        } else if (stack.getItem() == EmpcMod.NETHERITE_CHEST_ITEM.get()) {
            entityToRender = netheriteEntity;
        }

        Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(
                entityToRender,
                poseStack,
                buffer,
                packedLight,
                packedOverlay
        );

        poseStack.popPose();
    }
}
