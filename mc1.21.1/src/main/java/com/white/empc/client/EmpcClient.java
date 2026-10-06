package com.white.empc.client;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.function.Supplier;

@EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT)
public final class EmpcClient {

    private EmpcClient() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(EmpcMod.EMPC_MENU.get(), EmpcScreen::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // 全ティアの Entity にレンダラー（描画処理）を割り当てる
        for (Supplier<? extends BlockEntityType<? extends AbstractEmpcEntity>> type : EmpcMod.chestBlockEntityTypes()) {
            registerChestRenderer(event, type.get());
        }
    }

    private static <T extends AbstractEmpcEntity> void registerChestRenderer(EntityRenderersEvent.RegisterRenderers event, BlockEntityType<T> type) {
        event.registerBlockEntityRenderer(type, EmpcChestRenderer::new);
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        // アイテムの見た目をチェストモデルにする（レンダラーは初回使用時に 1 つだけ生成）
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new EmpcItemRenderer();
                }
                return renderer;
            }
        }, EmpcMod.CORE_CHEST_ITEM.get(), EmpcMod.IRON_CHEST_ITEM.get(), EmpcMod.GOLD_CHEST_ITEM.get(),
                EmpcMod.DIAMOND_CHEST_ITEM.get(), EmpcMod.EMERALD_CHEST_ITEM.get(), EmpcMod.NETHERITE_CHEST_ITEM.get());
    }
}
