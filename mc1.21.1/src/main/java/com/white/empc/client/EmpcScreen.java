package com.white.empc.client;

import com.white.empc.EmpcMod;
import com.white.empc.menu.EmpcMenu;
import com.white.empc.network.PageChangePacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class EmpcScreen extends AbstractContainerScreen<EmpcMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "textures/gui/multi_page_chest.png");

    public EmpcScreen(EmpcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 256;
        this.imageHeight = 276;
        this.inventoryLabelY = 183;
        this.inventoryLabelX = 47;
    }

    @Override
    protected void init() {
        super.init();

        if (this.menu.getMaxPages() > 1) {
            this.addRenderableWidget(Button.builder(Component.literal("<"), button -> {
                requestPage(this.menu.getDisplayedOrPendingPage() - 1);
                this.setFocused(null);
                button.setFocused(false);
            }).bounds(this.leftPos + 20, this.topPos + 194, 20, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal(">"), button -> {
                requestPage(this.menu.getDisplayedOrPendingPage() + 1);
                this.setFocused(null);
                button.setFocused(false);
            }).bounds(this.leftPos + 216, this.topPos + 194, 20, 20).build());
        }
    }

    private void requestPage(int page) {
        if (page < 0 || page >= this.menu.getMaxPages()) {
            return;
        }
        // ページはサーバーが確定させる。応答が届くまではスロット操作を止める。
        this.menu.markPageChangeRequested(page);
        PacketDistributor.sendToServer(new PageChangePacket(this.menu.containerId, page));
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, ClickType type) {
        if (this.menu.isPageChangePending()) {
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 1.21 では背景描画は super.render 内で行われる（二重に呼ぶとブラーでクラッシュする）
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);

        if (this.menu.getMaxPages() > 1) {
            String pageText = (this.menu.getCurrentPage() + 1) + " / " + this.menu.getMaxPages();
            int textWidth = this.font.width(pageText);
            guiGraphics.drawString(this.font, pageText, this.leftPos + 226 - (textWidth / 2), this.topPos + 218, 0x404040, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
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
