package com.white.empc.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.white.empc.EmpcMod;
import com.white.empc.block.AbstractEmpcBlock;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.item.ChestLinkCardDataHelper;
import com.white.empc.item.ChestLinkStorageMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class EmpcClientEvents {

    private static final float RANGE_RED = 0.35F;
    private static final float RANGE_GREEN = 1.0F;
    private static final float RANGE_BLUE = 0.35F;
    private static final float RANGE_LINE_ALPHA = 1.0F;
    private static final float RANGE_FACE_ALPHA = 0.2F;
    private static final double CONDENSED_DROP_SEARCH_RANGE = 32.0D;
    private static final double CONDENSED_DROP_NEAR_RANGE_SQR = 64.0D;
    private static final double CONDENSED_DROP_CLUSTER_DISTANCE_SQR = 0.25D;
    private static final int CONDENSED_DROP_GROUPED_TEXT_COLOR = 0xC86CFF;
    private static final int CONDENSED_DROP_NEAR_TEXT_COLOR = 0x55FF55;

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
                                PoseStack modelViewStack = RenderSystem.getModelViewStack();
                                modelViewStack.pushPose();
                                modelViewStack.scale(0.99975586F, 0.99975586F, 0.99975586F);
                                RenderSystem.applyModelViewMatrix();
                            },
                            () -> {
                                PoseStack modelViewStack = RenderSystem.getModelViewStack();
                                modelViewStack.popPose();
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
        if (mc.level == null) {
            return;
        }

        renderCondensedDropHolograms(event, mc);

        Player player = mc.player;
        if (player == null) {
            return;
        }

        ItemStack card = getHeldCard(player);
        if (card.isEmpty() || !card.hasTag()) {
            return;
        }

        CompoundTag tag = card.getTag();
        if (tag == null || !tag.contains("ControllerPos")) {
            return;
        }

        Level level = player.level();
        if (ChestLinkCardDataHelper.isKnownInvalidInLevel(card, level)) {
            return;
        }
        if (!level.dimension().location().toString().equals(tag.getString("ControllerDimension"))) {
            return;
        }

        BlockPos controllerPos = NbtUtils.readBlockPos(tag.getCompound("ControllerPos"));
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

    private static void renderCondensedDropHolograms(RenderLevelStageEvent event, Minecraft mc) {
        Level level = mc.level;
        if (level == null) {
            return;
        }

        Vec3 cameraPos = event.getCamera().getPosition();
        AABB searchBox = new AABB(cameraPos, cameraPos).inflate(CONDENSED_DROP_SEARCH_RANGE);
        List<ItemEntity> condensedDrops = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, searchBox, EmpcClientEvents::isCondensedDrop));
        if (condensedDrops.isEmpty()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        boolean[] clustered = new boolean[condensedDrops.size()];
        Vec3 displayOrigin = mc.player != null ? mc.player.position() : cameraPos;

        for (int i = 0; i < condensedDrops.size(); i++) {
            if (clustered[i]) {
                continue;
            }

            ItemEntity baseDrop = condensedDrops.get(i);
            clustered[i] = true;
            int totalCount = baseDrop.getItem().getCount();
            int clusterSize = 1;

            for (int j = i + 1; j < condensedDrops.size(); j++) {
                if (clustered[j]) {
                    continue;
                }

                ItemEntity otherDrop = condensedDrops.get(j);
                if (baseDrop.distanceToSqr(otherDrop) > CONDENSED_DROP_CLUSTER_DISTANCE_SQR) {
                    continue;
                }
                if (!canClusterCondensedDrops(baseDrop, otherDrop)) {
                    continue;
                }

                clustered[j] = true;
                clusterSize++;
                totalCount += otherDrop.getItem().getCount();
            }

            boolean isNearSingleDrop = clusterSize == 1 && baseDrop.position().distanceToSqr(displayOrigin) <= CONDENSED_DROP_NEAR_RANGE_SQR;
            renderCondensedDropLabel(
                    poseStack,
                    bufferSource,
                    mc,
                    cameraPos,
                    baseDrop,
                    totalCount,
                    isNearSingleDrop ? CONDENSED_DROP_NEAR_TEXT_COLOR : CONDENSED_DROP_GROUPED_TEXT_COLOR
            );
        }

        bufferSource.endBatch();
    }

    private static boolean isCondensedDrop(ItemEntity itemEntity) {
        return AbstractEmpcBlock.isCondensedDrop(itemEntity);
    }

    private static boolean canClusterCondensedDrops(ItemEntity firstDrop, ItemEntity secondDrop) {
        return ItemStack.isSameItemSameTags(firstDrop.getItem(), secondDrop.getItem());
    }

    private static void renderCondensedDropLabel(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Minecraft mc,
            Vec3 cameraPos,
            ItemEntity itemEntity,
            int totalCount,
            int textColor
    ) {
        Component text = Component.literal("x" + totalCount);
        float xOffset = -mc.font.width(text) / 2.0F;
        float backgroundOpacity = mc.options.getBackgroundOpacity(0.25F);
        int backgroundColor = (int) (backgroundOpacity * 255.0F) << 24;

        poseStack.pushPose();
        poseStack.translate(
                itemEntity.getX() - cameraPos.x,
                itemEntity.getY() - cameraPos.y + itemEntity.getBbHeight() + 0.8D,
                itemEntity.getZ() - cameraPos.z
        );
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(-0.025F, -0.025F, 0.025F);

        Matrix4f matrix = poseStack.last().pose();
        mc.font.drawInBatch(
                text.getVisualOrderText(),
                xOffset,
                0.0F,
                textColor,
                false,
                matrix,
                bufferSource,
                Font.DisplayMode.NORMAL,
                backgroundColor,
                LightTexture.FULL_BRIGHT
        );
        poseStack.popPose();
    }

    private static void renderEspBoxes(PoseStack poseStack, BlockPos controllerPos, BlockEntity controllerBlockEntity, Level level) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(2.5F);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder bufferBuilder = tesselator.getBuilder();

        bufferBuilder.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        LevelRenderer.renderLineBox(poseStack, bufferBuilder, new AABB(controllerPos).inflate(0.005D), 0.0F, 1.0F, 1.0F, 1.0F);

        if (controllerBlockEntity instanceof ChestControllerEntity controller) {
            for (BlockPos chestPos : controller.getLinkedChests()) {
                AABB chestBox = ChestControllerEntity.getChestBounds(level, chestPos).inflate(0.005D);
                ChestLinkStorageMode storageMode = controller.getLinkedChestMode(chestPos);
                float red;
                float green;
                float blue;
                switch (storageMode) {
                    case INSERT_ONLY -> {
                        red = 0.35F;
                        green = 1.0F;
                        blue = 0.35F;
                    }
                    case OUTPUT_ONLY -> {
                        red = 1.0F;
                        green = 0.55F;
                        blue = 0.0F;
                    }
                    default -> {
                        red = 1.0F;
                        green = 0.4F;
                        blue = 0.8F;
                    }
                }
                LevelRenderer.renderLineBox(poseStack, bufferBuilder, chestBox, red, green, blue, 1.0F);
            }
        }

        tesselator.end();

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

            vertexConsumer.vertex(
                            pose.pose(),
                            (float) (x1 + xOffset),
                            (float) (y1 + yOffset),
                            (float) (z1 + zOffset)
                    )
                    .color(red, green, blue, alpha)
                    .normal(pose.normal(), normalX, normalY, normalZ)
                    .endVertex();
            vertexConsumer.vertex(
                            pose.pose(),
                            (float) (x2 + xOffset),
                            (float) (y2 + yOffset),
                            (float) (z2 + zOffset)
                    )
                    .color(red, green, blue, alpha)
                    .normal(pose.normal(), normalX, normalY, normalZ)
                    .endVertex();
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

        buffer.vertex(matrix, x1, y1, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y2, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y1, z1).color(red, green, blue, alpha).endVertex();

        buffer.vertex(matrix, x1, y1, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y1, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y2, z2).color(red, green, blue, alpha).endVertex();

        buffer.vertex(matrix, x1, y1, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y1, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y2, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y2, z1).color(red, green, blue, alpha).endVertex();

        buffer.vertex(matrix, x2, y1, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y1, z2).color(red, green, blue, alpha).endVertex();

        buffer.vertex(matrix, x1, y1, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y1, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y1, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y1, z2).color(red, green, blue, alpha).endVertex();

        buffer.vertex(matrix, x1, y2, z1).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x1, y2, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z2).color(red, green, blue, alpha).endVertex();
        buffer.vertex(matrix, x2, y2, z1).color(red, green, blue, alpha).endVertex();
    }
}
