package com.white.empc;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.white.empc.block.ChestControllerBlock;
import com.white.empc.block.CoreChestBlock;
import com.white.empc.block.DiamondChestBlock;
import com.white.empc.block.EmeraldChestBlock;
import com.white.empc.block.GoldChestBlock;
import com.white.empc.block.IronChestBlock;
import com.white.empc.block.NetheriteChestBlock;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.CoreChestEntity;
import com.white.empc.block.entity.DiamondChestEntity;
import com.white.empc.block.entity.EmeraldChestEntity;
import com.white.empc.block.entity.GoldChestEntity;
import com.white.empc.block.entity.IronChestEntity;
import com.white.empc.block.entity.NetheriteChestEntity;
import com.white.empc.compat.top.EmpcTopCompat;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.menu.EmpcMenu;
import com.white.empc.network.EmpcNetwork;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.List;
import java.util.function.Supplier;

@Mod(EmpcMod.MODID)
public class EmpcMod {
    public static final String MODID = "empc";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    // --- Data Components --- (1.20.1 では ItemStack の NBT に保存していたリンクカードの情報)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINKED_CONTROLLER =
            DATA_COMPONENTS.registerComponentType("linked_controller",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> REMOVE_MODE =
            DATA_COMPONENTS.registerComponentType("remove_mode",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    // --- Menu --- (全ティア共通のMenu)
    public static final DeferredHolder<MenuType<?>, MenuType<EmpcMenu>> EMPC_MENU = MENUS.register("diamond_multi_page_chest",
            () -> IMenuTypeExtension.create(EmpcMenu::new));

    // --- Blocks ---
    public static final DeferredBlock<Block> CORE_CHEST_BLOCK = BLOCKS.register("multi_page_core_chest",
            () -> new CoreChestBlock(chestProperties(SoundType.METAL)));
    public static final DeferredBlock<Block> IRON_CHEST_BLOCK = BLOCKS.register("iron_multi_page_chest",
            () -> new IronChestBlock(chestProperties(SoundType.METAL)));
    public static final DeferredBlock<Block> GOLD_CHEST_BLOCK = BLOCKS.register("gold_multi_page_chest",
            () -> new GoldChestBlock(chestProperties(SoundType.METAL)));
    public static final DeferredBlock<Block> DIAMOND_CHEST_BLOCK = BLOCKS.register("diamond_multi_page_chest",
            () -> new DiamondChestBlock(chestProperties(SoundType.METAL)));
    public static final DeferredBlock<Block> EMERALD_CHEST_BLOCK = BLOCKS.register("emerald_multi_page_chest",
            () -> new EmeraldChestBlock(chestProperties(SoundType.METAL)));
    public static final DeferredBlock<Block> NETHERITE_CHEST_BLOCK = BLOCKS.register("netherite_multi_page_chest",
            () -> new NetheriteChestBlock(chestProperties(SoundType.NETHERITE_BLOCK)));
    public static final DeferredBlock<Block> CHEST_CONTROLLER_BLOCK = BLOCKS.register("chest_controller",
            () -> new ChestControllerBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));

    // --- Items ---
    public static final DeferredItem<BlockItem> CORE_CHEST_ITEM = ITEMS.registerSimpleBlockItem(CORE_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> IRON_CHEST_ITEM = ITEMS.registerSimpleBlockItem(IRON_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> GOLD_CHEST_ITEM = ITEMS.registerSimpleBlockItem(GOLD_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> DIAMOND_CHEST_ITEM = ITEMS.registerSimpleBlockItem(DIAMOND_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> EMERALD_CHEST_ITEM = ITEMS.registerSimpleBlockItem(EMERALD_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> NETHERITE_CHEST_ITEM = ITEMS.registerSimpleBlockItem(NETHERITE_CHEST_BLOCK);
    public static final DeferredItem<BlockItem> CHEST_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(CHEST_CONTROLLER_BLOCK);
    public static final DeferredItem<Item> CHEST_LINK_CARD_ITEM = ITEMS.register("chest_link_card",
            () -> new ChestLinkCardItem(new Item.Properties().stacksTo(1)));

    // --- BlockEntities ---
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreChestEntity>> CORE_CHEST_BE = BLOCK_ENTITIES.register("multi_page_core_chest",
            () -> BlockEntityType.Builder.of(CoreChestEntity::new, CORE_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IronChestEntity>> IRON_CHEST_BE = BLOCK_ENTITIES.register("iron_multi_page_chest",
            () -> BlockEntityType.Builder.of(IronChestEntity::new, IRON_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GoldChestEntity>> GOLD_CHEST_BE = BLOCK_ENTITIES.register("gold_multi_page_chest",
            () -> BlockEntityType.Builder.of(GoldChestEntity::new, GOLD_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiamondChestEntity>> DIAMOND_CHEST_BE = BLOCK_ENTITIES.register("diamond_multi_page_chest",
            () -> BlockEntityType.Builder.of(DiamondChestEntity::new, DIAMOND_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EmeraldChestEntity>> EMERALD_CHEST_BE = BLOCK_ENTITIES.register("emerald_multi_page_chest",
            () -> BlockEntityType.Builder.of(EmeraldChestEntity::new, EMERALD_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NetheriteChestEntity>> NETHERITE_CHEST_BE = BLOCK_ENTITIES.register("netherite_multi_page_chest",
            () -> BlockEntityType.Builder.of(NetheriteChestEntity::new, NETHERITE_CHEST_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChestControllerEntity>> CHEST_CONTROLLER_BE = BLOCK_ENTITIES.register("chest_controller",
            () -> BlockEntityType.Builder.of(ChestControllerEntity::new, CHEST_CONTROLLER_BLOCK.get()).build(null));

    // --- Creative Tab ---
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EMPC_TAB = CREATIVE_MODE_TABS.register("empc_tab",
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

    public EmpcMod(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);

        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(EmpcNetwork::register);
        modEventBus.addListener(this::enqueueIMC);
    }

    /** 全ティアのチェスト BlockEntityType（レンダラー登録などで共通利用） */
    public static List<Supplier<? extends BlockEntityType<? extends AbstractEmpcEntity>>> chestBlockEntityTypes() {
        return List.of(CORE_CHEST_BE, IRON_CHEST_BE, GOLD_CHEST_BE, DIAMOND_CHEST_BE, EMERALD_CHEST_BE, NETHERITE_CHEST_BE);
    }

    private static BlockBehaviour.Properties chestProperties(SoundType sound) {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.CHEST)
                .noOcclusion()
                .requiresCorrectToolForDrops()
                .sound(sound)
                .pushReaction(PushReaction.BLOCK);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Supplier<? extends BlockEntityType<? extends AbstractEmpcEntity>> type : chestBlockEntityTypes()) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type.get(), AbstractEmpcEntity::getItemHandler);
        }
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CHEST_CONTROLLER_BE.get(), ChestControllerEntity::getItemHandler);
    }

    private void enqueueIMC(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("theoneprobe")) {
            EmpcTopCompat.register();
            LOGGER.debug("Registered The One Probe integration");
        }
    }
}
