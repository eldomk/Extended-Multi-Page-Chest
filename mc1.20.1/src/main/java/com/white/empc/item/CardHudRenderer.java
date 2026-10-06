package com.white.empc.item;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT)
public class CardHudRenderer {

    private static final int FULL_BRIGHT = 15728880;

    // 常時HUD
    private static List<Component> currentLines = List.of();

    // モード切替ポップアップ
    private static Component popupText = Component.empty();
    private static ChatFormatting popupFormatting = ChatFormatting.WHITE;
    private static long popupStartMillis = 0L;
    private static boolean hasPreviousCardState = false;
    private static boolean previousRemoveMode = false;
    private static ChestLinkStorageMode previousStorageMode = ChestLinkStorageMode.STORAGE;

    // ===== 表示位置 =====
    private static final int HUD_BOTTOM_MARGIN = 104;
    private static final int MODE_POPUP_BOTTOM_MARGIN = 122;
    private static final int HUD_LINE_SPACING = 12;

    // ===== ポップアップ時間 =====
    private static final long POPUP_TOTAL_TIME = 1600L;
    private static final long POPUP_FADE_OUT = 500L; // 最後だけフェードアウト

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;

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

        List<Component> newLines = List.of();
        boolean currentRemoveMode = false;
        ChestLinkStorageMode currentStorageMode = ChestLinkStorageMode.STORAGE;
        boolean hasValidCardData = false;
        boolean hasHeldCard = !stack.isEmpty();

        if (!stack.isEmpty()) {
            currentRemoveMode = ChestLinkCardDataHelper.isRemoveMode(stack);
            currentStorageMode = ChestLinkCardDataHelper.getStorageMode(stack);
        }

        if (stack.hasTag()) {
            CompoundTag tag = stack.getTag();

            if (tag != null && tag.contains(ChestLinkCardDataHelper.CONTROLLER_POS_TAG)) {
                hasValidCardData = true;

                Level level = player.level();
                boolean isRemoveMode = currentRemoveMode;

                BlockPos pos = NbtUtils.readBlockPos(tag.getCompound(ChestLinkCardDataHelper.CONTROLLER_POS_TAG));

                if (ChestLinkCardDataHelper.isKnownInvalidInLevel(stack, level)) {
                    hasValidCardData = false;
                } else {
                    int linkedCount = -1;
                    if (level.dimension().location().toString().equals(tag.getString(ChestLinkCardDataHelper.CONTROLLER_DIMENSION_TAG))) {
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
                    MutableComponent storageModeText = Component.translatable(currentStorageMode.getHudTranslationKey())
                            .withStyle(currentStorageMode.getFormatting());

                    MutableComponent posText = ChestControllerInfoHelper.controllerPosComponent(pos).copy();

                    MutableComponent linkText = linkedCount >= 0
                            ? ChestControllerInfoHelper.linkedCountComponent(linkedCount).copy()
                            : ChestControllerInfoHelper.linkedCountUnknownComponent().copy();

                    Component modeLine = modeText.copy()
                            .append(Component.literal(" "))
                            .append(storageModeText);
                    Component infoLine = posText.copy().append(linkText);
                    newLines = List.of(modeLine, infoLine);
                }
            }
        }

        currentLines = newLines;

        // モード切替検知
        if (hasHeldCard) {
            if (hasPreviousCardState && previousRemoveMode != currentRemoveMode) {
                showPopup(
                        Component.translatable(currentRemoveMode ? "hud.empc.mode_remove_plain" : "hud.empc.mode_add_plain"),
                        currentRemoveMode ? ChatFormatting.GOLD : ChatFormatting.AQUA
                );
            } else if (hasPreviousCardState && previousStorageMode != currentStorageMode) {
                showPopup(
                        Component.translatable(currentStorageMode.getHudPlainTranslationKey()),
                        currentStorageMode.getFormatting()
                );
            }

            previousRemoveMode = currentRemoveMode;
            previousStorageMode = currentStorageMode;
            hasPreviousCardState = true;
        } else {
            hasPreviousCardState = false;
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
        if (currentLines.isEmpty()) return;

        int y = screenHeight - HUD_BOTTOM_MARGIN;
        for (int i = 0; i < currentLines.size(); i++) {
            Component line = currentLines.get(i);
            if (line.getString().isEmpty()) {
                continue;
            }

            int textWidth = mc.font.width(line);
            int x = screenWidth / 2 - textWidth / 2;
            delayedDraws.add(new DelayedString(poseStack, line, x, y + (i * HUD_LINE_SPACING), 0xFFFFFFFF, false));
        }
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
            case LIGHT_PURPLE -> 0xFF55FF;
            case GREEN -> 0x55FF55;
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
