package com.white.empc.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.white.empc.EmpcMod;
import com.white.empc.menu.EmpcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import com.white.empc.network.EmpcNetwork;
import com.white.empc.network.PageChangePacket;

public class EmpcScreen extends AbstractContainerScreen<EmpcMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(EmpcMod.MODID + ":textures/gui/multi_page_chest.png");

    public EmpcScreen(EmpcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 256; // 横13マスが入る幅
        this.imageHeight = 276; // 縦9マス＋インベントリが入る高さ
        this.inventoryLabelY = 183;
        this.inventoryLabelX = 47; // インベントリの文字も中央に寄せる
    }

    @Override
    protected void init() {
        super.init();

        // 「前へ」ボタン
        this.addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            int prevPage = this.menu.getCurrentPage() - 1;
            if (prevPage >= 0) {
                EmpcNetwork.CHANNEL.sendToServer(new PageChangePacket(prevPage));
                this.menu.changePage(prevPage);
            }
            // ★追加：フォーカスを外して、白く光りっぱなしになるのを防ぐ
            this.setFocused(null);
            button.setFocused(false);
        }).bounds(this.leftPos + 20, this.topPos + 194, 20, 20).build());

        // 「次へ」ボタン
        this.addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            int nextPage = this.menu.getCurrentPage() + 1;
            if (nextPage < 5) {
                EmpcNetwork.CHANNEL.sendToServer(new PageChangePacket(nextPage));
                this.menu.changePage(nextPage);
            }
            // ★追加：フォーカスを外して、白く光りっぱなしになるのを防ぐ
            this.setFocused(null);
            button.setFocused(false);
        }).bounds(this.leftPos + 216, this.topPos + 194, 20, 20).build());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);

        String pageText = (this.menu.getCurrentPage() + 1) + " / 5";
        int textWidth = this.font.width(pageText);
        // ページテキストを右側の「次へ」ボタンの下に配置
        guiGraphics.drawString(this.font, pageText, this.leftPos + 226 - (textWidth / 2), this.topPos + 218, 0x404040, false);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        // 今回は 256x256 より少し高さがあるので、テクスチャサイズを明示的に指定して描画します
        // (実際の画像ファイルは 256x256 ではなく、余裕を持って 512x512 等で作るのがおすすめです)
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 512, 512);
    }

    // ★これを追加：画面内をクリックした直後の処理を上書き
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // まずは通常のクリック処理（ボタンの実行など）を行わせる
        boolean result = super.mouseClicked(mouseX, mouseY, button);
        // その直後、もしフォーカス（白枠）が当たっているのが「ボタン」だったら、強制的にフォーカスを消去する
        if (this.getFocused() instanceof Button) {
            this.setFocused(null);
        }
        return result;
    }
}
