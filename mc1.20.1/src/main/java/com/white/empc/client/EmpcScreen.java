package com.white.empc.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.menu.EmpcMenu;
import com.white.empc.network.EmpcNetwork;
import com.white.empc.network.PageChangePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class EmpcScreen extends AbstractContainerScreen<EmpcMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(EmpcMod.MODID, "textures/gui/multi_page_chest.png");
    private static final float RIGHT_INFO_SCALE = 0.7F;
    private static final int USED_COLOR = 0x35C91C;
    private static final int EMPTY_COLOR = 0x2DBAD6;
    private static final int TOTAL_COLOR = 0x6B6B6B;
    private static final int PAGE_COLOR = 0x404040;
    private static final int USAGE_LABEL_COLOR = 0x505050;
    private static final int BAR_WIDTH = 34;
    private static final int BAR_HEIGHT = 6;
    private static final int BAR_BORDER_COLOR = 0xFF555555;
    private static final int BAR_BACKGROUND_COLOR = 0xFFCECECE;
    private final AbstractEmpcEntity entity;

    public EmpcScreen(EmpcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.entity = menu.getBlockEntity();
        this.imageWidth = 256; 
        this.imageHeight = 276; 
        this.inventoryLabelY = 183;
        this.inventoryLabelX = 47; 
    }

    @Override
    protected void init() {
        super.init();

        if (entity.getMaxPages() > 1) {
            this.addRenderableWidget(Button.builder(Component.literal("<"), button -> {
                int prevPage = this.menu.getCurrentPage() - 1;
                if (prevPage >= 0) {
                    EmpcNetwork.CHANNEL.sendToServer(new PageChangePacket(prevPage));
                    this.menu.changePage(prevPage);
                }
                this.setFocused(null);
                button.setFocused(false);
            }).bounds(this.leftPos + 20, this.topPos + 194, 20, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal(">"), button -> {
                int nextPage = this.menu.getCurrentPage() + 1;
                // ★修正：5ではなく、各チェストの最大ページ数まで進めるようにする
                if (nextPage < entity.getMaxPages()) {
                    EmpcNetwork.CHANNEL.sendToServer(new PageChangePacket(nextPage));
                    this.menu.changePage(nextPage);
                }
                this.setFocused(null);
                button.setFocused(false);
            }).bounds(this.leftPos + 216, this.topPos + 194, 20, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderPageIndicator(guiGraphics);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 512, 512);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);

        drawUsageInfo(guiGraphics);

        drawRightInfoLine(guiGraphics, Component.translatable("screen.empc.used_slots", this.menu.getUsedSlotCount()), 230, USED_COLOR);
        drawRightInfoLine(guiGraphics, Component.translatable("screen.empc.empty_slots", this.menu.getEmptySlotCount()), 238, EMPTY_COLOR);
        drawRightInfoLine(guiGraphics, Component.translatable("screen.empc.total_slots", this.menu.getTotalSlotCount()), 246, TOTAL_COLOR);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean result = super.mouseClicked(mouseX, mouseY, button);
        if (this.getFocused() instanceof Button) {
            this.setFocused(null);
        }
        return result;
    }

    private void drawRightInfoLine(GuiGraphics guiGraphics, Component text, int y, int color) {
        int scaledRightEdge = Math.round(248 / RIGHT_INFO_SCALE);
        int scaledX = scaledRightEdge - this.font.width(text);
        int scaledY = Math.round(y / RIGHT_INFO_SCALE);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(RIGHT_INFO_SCALE, RIGHT_INFO_SCALE, 1.0F);
        guiGraphics.drawString(this.font, text, scaledX, scaledY, color, false);
        guiGraphics.pose().popPose();
    }

    private void drawUsageInfo(GuiGraphics guiGraphics) {
        Component label = Component.translatable("screen.empc.usage_label");
        int usagePercent = this.menu.getUsagePercent();
        int usageColor = getUsageColor(usagePercent);
        MutableComponent value = Component.literal(usagePercent + "%").withStyle(style -> style.withColor(usageColor));
        int labelWidth = this.font.width(label);
        int valueWidth = this.font.width(value);
        int totalWidth = labelWidth + valueWidth + 4 + BAR_WIDTH;
        int usageX = this.imageWidth - 8 - totalWidth;
        int valueX = usageX + labelWidth;
        int barX = valueX + valueWidth + 4;
        int barY = this.titleLabelY + 1;
        int filledWidth = Math.min(BAR_WIDTH, Math.max(0, (usagePercent * BAR_WIDTH) / 100));

        guiGraphics.drawString(this.font, label, usageX, this.titleLabelY, USAGE_LABEL_COLOR, false);
        guiGraphics.drawString(this.font, value, valueX, this.titleLabelY, 0xFFFFFF, false);
        guiGraphics.fill(barX - 1, barY - 1, barX + BAR_WIDTH + 1, barY + BAR_HEIGHT + 1, BAR_BORDER_COLOR);
        guiGraphics.fill(barX, barY, barX + BAR_WIDTH, barY + BAR_HEIGHT, BAR_BACKGROUND_COLOR);
        if (filledWidth > 0) {
            guiGraphics.fill(barX, barY, barX + filledWidth, barY + BAR_HEIGHT, 0xFF000000 | usageColor);
        }
    }

    private void renderPageIndicator(GuiGraphics guiGraphics) {
        if (entity.getMaxPages() <= 1) {
            return;
        }

        String pageText = (this.menu.getCurrentPage() + 1) + " / " + entity.getMaxPages();
        int pageX = this.leftPos + 230 - (this.font.width(pageText) / 2);
        int pageY = this.topPos + 220;
        guiGraphics.drawString(this.font, pageText, pageX, pageY, PAGE_COLOR, false);
    }

    private int getUsageColor(int usagePercent) {
        if (usagePercent >= 100) {
            return 0x7A1E1E;
        }
        if (usagePercent >= 90) {
            return 0xB04A4A;
        }
        if (usagePercent >= 80) {
            return 0xB89A28;
        }
        return 0x3E8F3E;
    }
}
