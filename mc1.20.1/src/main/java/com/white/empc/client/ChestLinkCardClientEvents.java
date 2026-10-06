package com.white.empc.client;

import com.white.empc.EmpcMod;
import com.white.empc.item.ChestLinkCardItem;
import com.white.empc.network.CycleLinkCardStorageModePacket;
import com.white.empc.network.EmpcNetwork;
import com.white.empc.network.ToggleLinkCardModePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EmpcMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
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
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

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
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        ItemStack stack = player.getMainHandItem();
        if (!ChestLinkCardItem.hasLinkedController(stack, player.level())) {
            ChestLinkCardItem.showMissingControllerMessage(player);
            return;
        }

        EmpcNetwork.CHANNEL.sendToServer(new ToggleLinkCardModePacket());
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.screen != null) {
            return;
        }
        if (!player.isShiftKeyDown() || !isMainHandLinkCard(player)) {
            return;
        }
        if (event.getScrollDelta() == 0.0D) {
            return;
        }

        EmpcNetwork.CHANNEL.sendToServer(new CycleLinkCardStorageModePacket(event.getScrollDelta() > 0.0D));
        event.setCanceled(true);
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
