package com.white.empc.compat.jade;

import com.white.empc.EmpcMod;
import com.white.empc.block.ChestControllerBlock;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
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
    }

    public enum ChestControllerComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(EmpcMod.MODID, "controller_info");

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
}
