package com.white.empc.compat.jade;

import com.white.empc.EmpcMod;
import com.white.empc.block.AbstractEmpcBlock;
import com.white.empc.block.ChestControllerBlock;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
import com.white.empc.block.entity.EmpcStorageInfoHelper;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.ITooltip;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public class EmpcJadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(ChestControllerComponentProvider.INSTANCE, ChestControllerBlock.class);
        registration.registerBlockComponent(MultiPageChestComponentProvider.INSTANCE, AbstractEmpcBlock.class);
    }

    public enum ChestControllerComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = new ResourceLocation(EmpcMod.MODID, "controller_info");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof ChestControllerEntity controller)) {
                return;
            }

            tooltip.add(ChestControllerInfoHelper.controllerPosComponent(controller.getBlockPos()));
            tooltip.add(ChestControllerInfoHelper.linkedCountComponent(controller.getLinkedChests().size()));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    public enum MultiPageChestComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = new ResourceLocation(EmpcMod.MODID, "storage_info");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof AbstractEmpcEntity chest)) {
                return;
            }

            tooltip.add(EmpcStorageInfoHelper.usageComponent(chest));
            tooltip.add(EmpcStorageInfoHelper.usedSlotsComponent(chest));
            tooltip.add(EmpcStorageInfoHelper.emptySlotsComponent(chest));
            tooltip.add(EmpcStorageInfoHelper.totalSlotsComponent(chest));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
