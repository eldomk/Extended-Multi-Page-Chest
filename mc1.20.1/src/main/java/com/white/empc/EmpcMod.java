package com.white.empc;

import com.mojang.logging.LogUtils;
import com.white.empc.block.EmpcBlock;
import com.white.empc.block.entity.EmpcEntity;
import com.white.empc.menu.EmpcMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.white.empc.client.EmpcScreen;
import com.white.empc.network.EmpcNetwork;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.SoundType;

@Mod(EmpcMod.MODID)
public class EmpcMod {
    public static final String MODID = "empc";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final RegistryObject<MenuType<EmpcMenu>> EMPC_MENU = MENUS.register("diamond_multi_page_chest", 
        () -> IForgeMenuType.create(EmpcMenu::new));
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);

    public static final RegistryObject<Block> EMPC_BLOCK = BLOCKS.register("diamond_multi_page_chest", 
            () -> new EmpcBlock(BlockBehaviour.Properties.copy(Blocks.CHEST)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));

    public static final RegistryObject<Item> EMPC_ITEM = ITEMS.register("diamond_multi_page_chest", 
            () -> new BlockItem(EMPC_BLOCK.get(), new Item.Properties()) {
                @Override
                public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
                    consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
                        @Override
                        public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                            return new com.white.empc.client.EmpcItemRenderer();
                        }
                    });
                }
            });

    public static final RegistryObject<BlockEntityType<EmpcEntity>> EMPC_BE = BLOCK_ENTITIES.register("diamond_multi_page_chest", 
            () -> BlockEntityType.Builder.of(EmpcEntity::new, EMPC_BLOCK.get()).build(null));

    // クリエイティブタブの箱を準備
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // 新しいタブ「Multi Page Chests」を作成し、ダイヤチェストを並べる
    public static final RegistryObject<CreativeModeTab> EMPC_TAB = CREATIVE_MODE_TABS.register("empc_tab",
        () -> CreativeModeTab.builder()
            .icon(() -> EMPC_ITEM.get().getDefaultInstance()) // タブのアイコン
            .title(Component.translatable("creativetab.empc_tab")) // タブの名前
            .displayItems((parameters, output) -> {
                output.accept(EMPC_ITEM.get()); // タブの中に並べるアイテム
            }).build());

    public EmpcMod(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::clientSetup);

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void clientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(EMPC_MENU.get(), EmpcScreen::new);
            BlockEntityRenderers.register(
                EMPC_BE.get(),
                com.white.empc.client.EmpcChestRenderer::new
            );
        });
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // ネットワークの登録を実行
            EmpcNetwork.register();
        });
    }
}
