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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class EmpcScreen extends AbstractContainerScreen<EmpcMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(EmpcMod.MODID, "textures/gui/multi_page_chest.png");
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
        // 最大ページが1より大きい（コアチェスト以外）場合のみボタンを配置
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
        this.renderTooltip(guiGraphics, mouseX, mouseY);

        // 最大ページが1より大きい場合のみページ数を描画
        if (entity.getMaxPages() > 1) {
            String pageText = (this.menu.getCurrentPage() + 1) + " / " + entity.getMaxPages();
            int textWidth = this.font.width(pageText);
            guiGraphics.drawString(this.font, pageText, this.leftPos + 226 - (textWidth / 2), this.topPos + 218, 0x404040, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 512, 512);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean result = super.mouseClicked(mouseX, mouseY, button);
        if (this.getFocused() instanceof Button) {
            this.setFocused(null);
        }
        return result;
    }
}
