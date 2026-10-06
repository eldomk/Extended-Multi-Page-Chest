package com.white.empc.client;

import com.white.empc.EmpcMod;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.network.ToggleLinkCardModePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT)
public class ChestLinkCardClientEvents {

    private static boolean attackHeldWithCard = false;

    @SubscribeEvent
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }

        Player player = Minecraft.getInstance().player;
        if (!isMainHandLinkCard(player)) {
            return;
        }

        tryToggleMode();
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.keyAttack.isDown() || !isMainHandLinkCard(minecraft.player)) {
            attackHeldWithCard = false;
        }
    }

    private static void tryToggleMode() {
        if (attackHeldWithCard) {
            return;
        }

        attackHeldWithCard = true;
        PacketDistributor.sendToServer(ToggleLinkCardModePacket.INSTANCE);
    }

    private static boolean isMainHandLinkCard(Player player) {
        if (player == null) {
            return false;
        }

        if (player != Minecraft.getInstance().player) {
            return false;
        }

        ItemStack stack = player.getMainHandItem();
        return stack.getItem() instanceof ChestLinkCardItem;
    }
}
