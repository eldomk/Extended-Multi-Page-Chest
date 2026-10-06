package com.white.empc.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.white.empc.EmpcMod;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.item.ChestLinkCardDataHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

@EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT)
public class EmpcClientEvents {

    private static final float RANGE_RED = 0.35F;
    private static final float RANGE_GREEN = 1.0F;
    private static final float RANGE_BLUE = 0.35F;
    private static final float RANGE_LINE_ALPHA = 1.0F;
    private static final float RANGE_FACE_ALPHA = 0.2F;

    private static final RenderType RANGE_LINE_TYPE = RenderType.create(
            "empc_range_lines",
            DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeLinesShader))
                    .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                            "translucent_transparency",
                            () -> {
                                RenderSystem.enableBlend();
                                RenderSystem.defaultBlendFunc();
                            },
                            () -> {
                                RenderSystem.disableBlend();
                                RenderSystem.defaultBlendFunc();
                            }
                    ))
                    .setDepthTestState(new RenderStateShard.DepthTestStateShard("always", 519))
                    .setLayeringState(new RenderStateShard.LayeringStateShard(
                            "view_offset_z_layering",
                            () -> {
                                Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
                                modelViewStack.pushMatrix();
                                modelViewStack.scale(0.99975586F, 0.99975586F, 0.99975586F);
                                RenderSystem.applyModelViewMatrix();
                            },
                            () -> {
                                Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
                                modelViewStack.popMatrix();
                                RenderSystem.applyModelViewMatrix();
                            }
                    ))
                    .setCullState(new RenderStateShard.CullStateShard(false))
                    .createCompositeState(false)
    );

    private static final RenderType RANGE_FACE_TYPE = RenderType.create(
            "empc_range_faces",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                            "translucent_transparency",
                            () -> {
                                RenderSystem.enableBlend();
                                RenderSystem.blendFuncSeparate(
                                        GlStateManager.SourceFactor.SRC_ALPHA,
                                        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                                        GlStateManager.SourceFactor.ONE,
                                        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA
                                );
                            },
                            () -> {
                                RenderSystem.disableBlend();
                                RenderSystem.defaultBlendFunc();
                            }
                    ))
                    .setDepthTestState(new RenderStateShard.DepthTestStateShard("<=", 515))
                    .setCullState(new RenderStateShard.CullStateShard(false))
                    .createCompositeState(true)
    );

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }

        ItemStack card = getHeldCard(player);
        if (card.isEmpty()) {
            return;
        }

        GlobalPos linked = ChestLinkCardDataHelper.getLinkedController(card);
        if (linked == null) {
            return;
        }

        Level level = player.level();
        if (ChestLinkCardDataHelper.isKnownInvalidInLevel(card, level)) {
            return;
        }
        if (!linked.dimension().equals(level.dimension())) {
            return;
        }

        BlockPos controllerPos = linked.pos();
        BlockEntity controllerBlockEntity = level.getBlockEntity(controllerPos);

        PoseStack poseStack = event.getPoseStack();
        Vec3 cameraPos = event.getCamera().getPosition();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        try {
            AABB placementRange = ChestControllerEntity.getLinkRangeBox(controllerPos);

            renderShape(
                    poseStack,
                    bufferSource.getBuffer(RANGE_LINE_TYPE),
                    Shapes.create(placementRange),
                    0.0D,
                    0.0D,
                    0.0D,
                    RANGE_RED,
                    RANGE_GREEN,
                    RANGE_BLUE,
                    RANGE_LINE_ALPHA
            );
            renderFaces(
                    poseStack,
                    bufferSource,
                    placementRange,
                    0.0D,
                    0.0D,
                    0.0D,
                    RANGE_RED,
                    RANGE_GREEN,
                    RANGE_BLUE,
                    RANGE_FACE_ALPHA
            );

            bufferSource.endBatch(RANGE_FACE_TYPE);
            bufferSource.endBatch(RANGE_LINE_TYPE);

            renderEspBoxes(poseStack, controllerPos, controllerBlockEntity, level);
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderEspBoxes(PoseStack poseStack, BlockPos controllerPos, BlockEntity controllerBlockEntity, Level level) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(2.5F);

        BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        LevelRenderer.renderLineBox(poseStack, bufferBuilder, new AABB(controllerPos).inflate(0.005D), 0.0F, 1.0F, 1.0F, 1.0F);

        if (controllerBlockEntity instanceof ChestControllerEntity controller) {
            for (BlockPos chestPos : controller.getLinkedChests()) {
                AABB chestBox = ChestControllerEntity.getChestBounds(level, chestPos).inflate(0.005D);
                LevelRenderer.renderLineBox(poseStack, bufferBuilder, chestBox, 1.0F, 0.4F, 0.8F, 1.0F);
            }
        }

        MeshData mesh = bufferBuilder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.lineWidth(1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static ItemStack getHeldCard(Player player) {
        ItemStack mainHand = player.getMainHandItem();
        if (mainHand.getItem() instanceof ChestLinkCardItem) {
            return mainHand;
        }

        ItemStack offHand = player.getOffhandItem();
        if (offHand.getItem() instanceof ChestLinkCardItem) {
            return offHand;
        }

        return ItemStack.EMPTY;
    }

    private static void renderShape(
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            VoxelShape shape,
            double xOffset,
            double yOffset,
            double zOffset,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        PoseStack.Pose pose = poseStack.last();
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float normalX = (float) (x2 - x1);
            float normalY = (float) (y2 - y1);
            float normalZ = (float) (z2 - z1);
            float length = Mth.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);

            if (length == 0.0F) {
                return;
            }

            normalX /= length;
            normalY /= length;
            normalZ /= length;

            vertexConsumer.addVertex(pose.pose(), (float) (x1 + xOffset), (float) (y1 + yOffset), (float) (z1 + zOffset))
                    .setColor(red, green, blue, alpha)
                    .setNormal(pose, normalX, normalY, normalZ);
            vertexConsumer.addVertex(pose.pose(), (float) (x2 + xOffset), (float) (y2 + yOffset), (float) (z2 + zOffset))
                    .setColor(red, green, blue, alpha)
                    .setNormal(pose, normalX, normalY, normalZ);
        });
    }

    private static void renderFaces(
            PoseStack poseStack,
            MultiBufferSource renderTypeBuffer,
            AABB box,
            double xOffset,
            double yOffset,
            double zOffset,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        float x1 = (float) (box.minX + xOffset);
        float x2 = (float) (box.maxX + xOffset);
        float y1 = (float) (box.minY + yOffset);
        float y2 = (float) (box.maxY + yOffset);
        float z1 = (float) (box.minZ + zOffset);
        float z2 = (float) (box.maxZ + zOffset);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer buffer = renderTypeBuffer.getBuffer(RANGE_FACE_TYPE);

        buffer.addVertex(matrix, x1, y1, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y2, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y1, z1).setColor(red, green, blue, alpha);

        buffer.addVertex(matrix, x1, y1, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y1, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y2, z2).setColor(red, green, blue, alpha);

        buffer.addVertex(matrix, x1, y1, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y1, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y2, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y2, z1).setColor(red, green, blue, alpha);

        buffer.addVertex(matrix, x2, y1, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y1, z2).setColor(red, green, blue, alpha);

        buffer.addVertex(matrix, x1, y1, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y1, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y1, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y1, z2).setColor(red, green, blue, alpha);

        buffer.addVertex(matrix, x1, y2, z1).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x1, y2, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z2).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x2, y2, z1).setColor(red, green, blue, alpha);
    }
}
