package com.white.empc;

import com.mojang.logging.LogUtils;
import com.white.empc.block.CoreChestBlock;
import com.white.empc.block.IronChestBlock;
import com.white.empc.block.GoldChestBlock;
import com.white.empc.block.DiamondChestBlock;
import com.white.empc.block.EmeraldChestBlock;
import com.white.empc.block.NetheriteChestBlock;
import com.white.empc.block.entity.CoreChestEntity;
import com.white.empc.block.entity.IronChestEntity;
import com.white.empc.block.entity.GoldChestEntity;
import com.white.empc.block.entity.DiamondChestEntity;
import com.white.empc.block.entity.EmeraldChestEntity;
import com.white.empc.block.entity.NetheriteChestEntity;
import com.white.empc.block.ChestControllerBlock;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.item.ChestLinkCardItem;
import net.minecraft.world.item.ItemNameBlockItem;
import com.white.empc.client.EmpcScreen;
import com.white.empc.client.EmpcChestRenderer;
import com.white.empc.client.EmpcItemRenderer;
import com.white.empc.compat.top.EmpcTopCompat;
import com.white.empc.network.EmpcNetwork;
import com.white.empc.menu.EmpcMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.util.function.Consumer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;

@Mod(EmpcMod.MODID)
public class EmpcMod {
    public static final String MODID = "empc";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // --- Menu --- (全ティア共通のMenu)
    public static final RegistryObject<MenuType<EmpcMenu>> EMPC_MENU = MENUS.register("diamond_multi_page_chest",
        () -> IForgeMenuType.create(EmpcMenu::new));

    // --- Blocks ---
    public static final RegistryObject<Block> CORE_CHEST_BLOCK = BLOCKS.register("multi_page_core_chest",
            () -> new CoreChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<Block> IRON_CHEST_BLOCK = BLOCKS.register("iron_multi_page_chest",
            () -> new IronChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<Block> GOLD_CHEST_BLOCK = BLOCKS.register("gold_multi_page_chest",
            () -> new GoldChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<Block> DIAMOND_CHEST_BLOCK = BLOCKS.register("diamond_multi_page_chest",
            () -> new DiamondChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<Block> EMERALD_CHEST_BLOCK = BLOCKS.register("emerald_multi_page_chest",
            () -> new EmeraldChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final RegistryObject<Block> NETHERITE_CHEST_BLOCK = BLOCKS.register("netherite_multi_page_chest",
            () -> new NetheriteChestBlock(BlockBehaviour.Properties.copy(Blocks.CHEST).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK)));
    public static final RegistryObject<Block> CHEST_CONTROLLER_BLOCK = BLOCKS.register("chest_controller",
            () -> new ChestControllerBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).requiresCorrectToolForDrops()));

    // --- Items --- (CustomBlockItemを使うことで短く記述)
    public static final RegistryObject<Item> CORE_CHEST_ITEM = ITEMS.register("multi_page_core_chest",
            () -> new CustomBlockItem(CORE_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> IRON_CHEST_ITEM = ITEMS.register("iron_multi_page_chest",
            () -> new CustomBlockItem(IRON_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> GOLD_CHEST_ITEM = ITEMS.register("gold_multi_page_chest",
            () -> new CustomBlockItem(GOLD_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> DIAMOND_CHEST_ITEM = ITEMS.register("diamond_multi_page_chest",
            () -> new CustomBlockItem(DIAMOND_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> EMERALD_CHEST_ITEM = ITEMS.register("emerald_multi_page_chest",
            () -> new CustomBlockItem(EMERALD_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> NETHERITE_CHEST_ITEM = ITEMS.register("netherite_multi_page_chest",
            () -> new CustomBlockItem(NETHERITE_CHEST_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> CHEST_CONTROLLER_ITEM = ITEMS.register("chest_controller",
            () -> new BlockItem(CHEST_CONTROLLER_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> CHEST_LINK_CARD_ITEM = ITEMS.register("chest_link_card",
            () -> new ChestLinkCardItem(new Item.Properties().stacksTo(1)));

    // --- BlockEntities ---
    public static final RegistryObject<BlockEntityType<CoreChestEntity>> CORE_CHEST_BE = BLOCK_ENTITIES.register("multi_page_core_chest",
            () -> BlockEntityType.Builder.of(CoreChestEntity::new, CORE_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<IronChestEntity>> IRON_CHEST_BE = BLOCK_ENTITIES.register("iron_multi_page_chest",
            () -> BlockEntityType.Builder.of(IronChestEntity::new, IRON_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<GoldChestEntity>> GOLD_CHEST_BE = BLOCK_ENTITIES.register("gold_multi_page_chest",
            () -> BlockEntityType.Builder.of(GoldChestEntity::new, GOLD_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<DiamondChestEntity>> DIAMOND_CHEST_BE = BLOCK_ENTITIES.register("diamond_multi_page_chest",
            () -> BlockEntityType.Builder.of(DiamondChestEntity::new, DIAMOND_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<EmeraldChestEntity>> EMERALD_CHEST_BE = BLOCK_ENTITIES.register("emerald_multi_page_chest",
            () -> BlockEntityType.Builder.of(EmeraldChestEntity::new, EMERALD_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<NetheriteChestEntity>> NETHERITE_CHEST_BE = BLOCK_ENTITIES.register("netherite_multi_page_chest",
            () -> BlockEntityType.Builder.of(NetheriteChestEntity::new, NETHERITE_CHEST_BLOCK.get()).build(null));
    public static final RegistryObject<BlockEntityType<ChestControllerEntity>> CHEST_CONTROLLER_BE = BLOCK_ENTITIES.register("chest_controller",
            () -> BlockEntityType.Builder.of(ChestControllerEntity::new, CHEST_CONTROLLER_BLOCK.get()).build(null));

    // --- Creative Tab ---
    public static final RegistryObject<CreativeModeTab> EMPC_TAB = CREATIVE_MODE_TABS.register("empc_tab",
        () -> CreativeModeTab.builder()
            .icon(() -> NETHERITE_CHEST_ITEM.get().getDefaultInstance())
            .title(Component.translatable("creativetab.empc_tab"))
            .displayItems((parameters, output) -> {
                output.accept(CORE_CHEST_ITEM.get());
                output.accept(IRON_CHEST_ITEM.get());
                output.accept(GOLD_CHEST_ITEM.get());
                output.accept(DIAMOND_CHEST_ITEM.get());
                output.accept(EMERALD_CHEST_ITEM.get());
                output.accept(NETHERITE_CHEST_ITEM.get());
                output.accept(CHEST_CONTROLLER_ITEM.get());
                output.accept(CHEST_LINK_CARD_ITEM.get());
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
            // 全5種類のEntityにレンダラー（描画処理）を割り当てる
            BlockEntityRenderers.register(CORE_CHEST_BE.get(), EmpcChestRenderer::new);
            BlockEntityRenderers.register(IRON_CHEST_BE.get(), EmpcChestRenderer::new);
            BlockEntityRenderers.register(GOLD_CHEST_BE.get(), EmpcChestRenderer::new);
            BlockEntityRenderers.register(DIAMOND_CHEST_BE.get(), EmpcChestRenderer::new);
            BlockEntityRenderers.register(EMERALD_CHEST_BE.get(), EmpcChestRenderer::new);
            BlockEntityRenderers.register(NETHERITE_CHEST_BE.get(), EmpcChestRenderer::new);
        });
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            EmpcNetwork.register();
            if (ModList.get().isLoaded("theoneprobe")) {
                EmpcTopCompat.register();
            }
        });
    }

    // ★追加：アイテムの見た目を専用のRendererにするための魔法のクラス
    public static class CustomBlockItem extends BlockItem {
        public CustomBlockItem(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public void initializeClient(Consumer<IClientItemExtensions> consumer) {
            consumer.accept(new IClientItemExtensions() {
                @Override
                public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    return new EmpcItemRenderer();
                }
            });
        }
    }
}
