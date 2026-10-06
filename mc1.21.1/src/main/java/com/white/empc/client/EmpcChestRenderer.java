package com.white.empc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.block.entity.CoreChestEntity;
import com.white.empc.block.entity.IronChestEntity;
import com.white.empc.block.entity.GoldChestEntity;
import com.white.empc.block.entity.DiamondChestEntity;
import com.white.empc.block.entity.EmeraldChestEntity;
import com.white.empc.block.entity.NetheriteChestEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

// ★ <T extends AbstractEmpcEntity> とすることで、全ティアを受け入れ可能にする
public class EmpcChestRenderer<T extends AbstractEmpcEntity> implements BlockEntityRenderer<T> {

    private final ModelPart lid;
    private final ModelPart bottom;
    private final ModelPart lock;

    // テクスチャを用意
    private static final ResourceLocation CORE_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/core_chest.png");
    private static final ResourceLocation IRON_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/iron_chest.png");
    private static final ResourceLocation GOLD_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/gold_chest.png");
    private static final ResourceLocation DIAMOND_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/diamond_chest.png");
    private static final ResourceLocation EMERALD_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/emerald_chest.png");
    private static final ResourceLocation NETHERITE_TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/model/netherite_chest.png");

    public EmpcChestRenderer(BlockEntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(ModelLayers.CHEST);
        this.lid = root.getChild("lid");
        this.bottom = root.getChild("bottom");
        this.lock = root.getChild("lock");
    }

    @Override
    public void render(T entity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = entity.getBlockState();
        Direction facing = Direction.SOUTH;

        // ブロックから「向き」のデータを取得する
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            facing = state.getValue(HorizontalDirectionalBlock.FACING);
        }

        poseStack.pushPose();

        // ブロックの中心(0.5, 0.5, 0.5)を軸にして、向きに合わせて回転させる
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5D, -0.5D, -0.5D);

        // 蓋のアニメーション処理
        float lidAngle = Mth.lerp(partialTick, entity.prevLidAngle, entity.lidAngle);
        lidAngle = 1.0F - lidAngle;
        lidAngle = 1.0F - lidAngle * lidAngle * lidAngle;

        this.lid.xRot = -(lidAngle * ((float)Math.PI / 2F));
        this.lock.xRot = this.lid.xRot;

        // ここでEntityの種類を判定し、テクスチャを切り替える
        ResourceLocation texture;
        if (entity instanceof CoreChestEntity) {
            texture = CORE_TEXTURE;
        } else if (entity instanceof IronChestEntity) {
            texture = IRON_TEXTURE;
        } else if (entity instanceof GoldChestEntity) {
            texture = GOLD_TEXTURE;
        } else if (entity instanceof DiamondChestEntity) {
            texture = DIAMOND_TEXTURE;
        } else if (entity instanceof EmeraldChestEntity) {
            texture = EMERALD_TEXTURE;
        } else {
            texture = NETHERITE_TEXTURE;
        }

        var vertex = bufferSource.getBuffer(RenderType.entityCutout(texture));

        this.lid.render(poseStack, vertex, packedLight, packedOverlay);
        this.lock.render(poseStack, vertex, packedLight, packedOverlay);
        this.bottom.render(poseStack, vertex, packedLight, packedOverlay);

        poseStack.popPose();
    }
}
