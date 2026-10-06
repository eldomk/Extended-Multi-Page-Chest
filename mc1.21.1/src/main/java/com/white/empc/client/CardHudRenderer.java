package com.white.empc.client;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
import com.white.empc.item.ChestLinkCardDataHelper;
import com.white.empc.item.ChestLinkCardItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT)
public class CardHudRenderer {

    private static final int FULL_BRIGHT = 15728880;

    // 常時HUD
    private static Component currentText = Component.empty();

    // モード切替ポップアップ
    private static Component popupText = Component.empty();
    private static ChatFormatting popupFormatting = ChatFormatting.WHITE;
    private static long popupStartMillis = 0L;
    private static boolean hasPreviousMode = false;
    private static boolean previousRemoveMode = false;

    // ===== 表示位置 =====
    private static final int HUD_BOTTOM_MARGIN = 104;
    private static final int MODE_POPUP_BOTTOM_MARGIN = 122;

    // ===== ポップアップ時間 =====
    private static final long POPUP_TOTAL_TIME = 1600L;
    private static final long POPUP_FADE_OUT = 500L; // 最後だけフェードアウト

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;

        if (player == null) return;

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        ItemStack stack = ItemStack.EMPTY;

        if (main.getItem() instanceof ChestLinkCardItem) {
            stack = main;
        } else if (off.getItem() instanceof ChestLinkCardItem) {
            stack = off;
        }

        Component newText = Component.empty();
        boolean currentRemoveMode = false;
        boolean hasValidCardData = false;

        GlobalPos linked = stack.isEmpty() ? null : ChestLinkCardDataHelper.getLinkedController(stack);

        if (linked != null) {
            hasValidCardData = true;

            Level level = player.level();
            boolean isRemoveMode = ChestLinkCardDataHelper.isRemoveMode(stack);
            currentRemoveMode = isRemoveMode;

            BlockPos pos = linked.pos();

            if (ChestLinkCardDataHelper.isKnownInvalidInLevel(stack, level)) {
                hasValidCardData = false;
            } else {
                int linkedCount = -1;
                if (linked.dimension().equals(level.dimension())) {
                    if (level.isLoaded(pos)) {
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof ChestControllerEntity controller) {
                            linkedCount = controller.getLinkedChests().size();
                        }
                    }
                }

                MutableComponent modeText = Component.translatable(
                        isRemoveMode ? "hud.empc.mode_remove" : "hud.empc.mode_add"
                ).withStyle(isRemoveMode ? ChatFormatting.GOLD : ChatFormatting.AQUA);

                MutableComponent posText = ChestControllerInfoHelper.controllerPosComponent(pos).copy();

                MutableComponent linkText = linkedCount >= 0
                        ? ChestControllerInfoHelper.linkedCountComponent(linkedCount).copy()
                        : ChestControllerInfoHelper.linkedCountUnknownComponent().copy();

                newText = modeText.copy().append(posText).append(linkText);
            }
        }

        currentText = newText;

        // モード切替検知
        if (hasValidCardData) {
            if (hasPreviousMode && previousRemoveMode != currentRemoveMode) {
                showPopup(
                        Component.translatable(currentRemoveMode ? "hud.empc.mode_remove_plain" : "hud.empc.mode_add_plain"),
                        currentRemoveMode ? ChatFormatting.GOLD : ChatFormatting.AQUA
                );
            }

            previousRemoveMode = currentRemoveMode;
            hasPreviousMode = true;
        } else {
            hasPreviousMode = false;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        List<DelayedString> delayedDraws = new ArrayList<>(2);

        // 一番上: モード切替ポップアップ
        renderModePopup(delayedDraws, guiGraphics.pose(), mc, screenWidth, screenHeight);

        // その下: displayClientMessage(true) のアクションバー

        // 一番下: 常時HUD
        renderMainHud(delayedDraws, guiGraphics.pose(), mc, screenWidth, screenHeight);

        if (!delayedDraws.isEmpty()) {
            Font font = mc.font;
            for (DelayedString delayedDraw : delayedDraws) {
                delayedDraw.draw(guiGraphics, font);
            }
            guiGraphics.flush();
        }
    }

    private static void renderMainHud(List<DelayedString> delayedDraws, PoseStack poseStack, Minecraft mc, int screenWidth, int screenHeight) {
        if (currentText.getString().isEmpty()) return;

        int textWidth = mc.font.width(currentText);
        int x = screenWidth / 2 - textWidth / 2;
        int y = screenHeight - HUD_BOTTOM_MARGIN;

        delayedDraws.add(new DelayedString(poseStack, currentText, x, y, 0xFFFFFFFF, false));
    }

    private static void showPopup(Component text, ChatFormatting formatting) {
        popupText = text;
        popupFormatting = formatting;
        popupStartMillis = System.currentTimeMillis();
    }

    private static void renderModePopup(List<DelayedString> delayedDraws, PoseStack poseStack, Minecraft mc, int screenWidth, int screenHeight) {
        if (popupText.getString().isEmpty()) return;

        long elapsed = System.currentTimeMillis() - popupStartMillis;
        if (elapsed >= POPUP_TOTAL_TIME) {
            popupText = Component.empty();
            popupFormatting = ChatFormatting.WHITE;
            return;
        }

        float alphaProgress = 1.0f;

        long fadeStart = POPUP_TOTAL_TIME - POPUP_FADE_OUT;
        if (elapsed > fadeStart) {
            float fade = 1.0f - ((float) (elapsed - fadeStart) / (float) POPUP_FADE_OUT);
            alphaProgress = Mth.clamp(fade, 0.0f, 1.0f);
        }

        int alpha = (int) (255.0f * alphaProgress);
        int baseRgb = switch (popupFormatting) {
            case GOLD -> 0xFFAA00;
            case AQUA -> 0x55FFFF;
            default -> 0xFFFFFF;
        };
        int color = (alpha << 24) | baseRgb;

        int textWidth = mc.font.width(popupText);
        int x = screenWidth / 2 - textWidth / 2;
        int y = screenHeight - MODE_POPUP_BOTTOM_MARGIN;

        delayedDraws.add(new DelayedString(poseStack, popupText, x, y, color, false));
    }

    private record DelayedString(Matrix4f matrix, Component component, float x, float y, int color, boolean dropShadow) {

        private DelayedString(PoseStack poseStack, Component component, float x, float y, int color, boolean dropShadow) {
            this(new Matrix4f(poseStack.last().pose()), component, x, y, color, dropShadow);
        }

        private void draw(GuiGraphics graphics, Font font) {
            font.drawInBatch(component, x, y, color, dropShadow, matrix, graphics.bufferSource(), Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
        }
    }
}
