package com.white.empc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.white.empc.block.entity.EmpcEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import com.white.empc.block.EmpcBlock;

public class EmpcChestRenderer implements BlockEntityRenderer<EmpcEntity> {

    private final ModelPart lid;
    private final ModelPart bottom;
    private final ModelPart lock;

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("empc", "textures/model/diamond_chest.png");

    public EmpcChestRenderer(BlockEntityRendererProvider.Context context) {

        ModelPart root = context.bakeLayer(ModelLayers.CHEST);

        this.lid = root.getChild("lid");
        this.bottom = root.getChild("bottom");
        this.lock = root.getChild("lock");
    }

    @Override
    public void render(EmpcEntity entity, float partialTick,
                       PoseStack poseStack,
                       MultiBufferSource buffer,
                       int light,
                       int overlay) {

        // ブロックから「向き」のデータを取得する
        Direction facing = entity.getBlockState().hasProperty(EmpcBlock.FACING) 
                           ? entity.getBlockState().getValue(EmpcBlock.FACING) 
                           : Direction.SOUTH;

        // 描画設定のセーブポイントを作成（他のブロックの描画に影響を与えないため）
        poseStack.pushPose();

        // ブロックの中心(0.5, 0.5, 0.5)を軸にして、向きに合わせて回転させる
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5D, -0.5D, -0.5D);

        // --- ここから下は元からあった蓋のアニメーション処理 ---
        float lidAngle = Mth.lerp(partialTick, entity.prevLidAngle, entity.lidAngle);
        lidAngle = 1.0F - lidAngle;
        lidAngle = 1.0F - lidAngle * lidAngle * lidAngle;

        this.lid.xRot = -(lidAngle * ((float)Math.PI / 2F));
        this.lock.xRot = this.lid.xRot;

        var vertex = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityCutout(TEXTURE));

        lid.render(poseStack, vertex, light, overlay);
        lock.render(poseStack, vertex, light, overlay);
        bottom.render(poseStack, vertex, light, overlay);

        // 描画設定をロードして元に戻す
        poseStack.popPose();
    }
}
