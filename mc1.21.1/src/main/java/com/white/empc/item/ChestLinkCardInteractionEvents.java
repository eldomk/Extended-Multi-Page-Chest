package com.white.empc.item;

import com.white.empc.EmpcMod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = EmpcMod.MODID)
public class ChestLinkCardInteractionEvents {

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }

        if (!isMainHandLinkCard(event.getEntity())) {
            return;
        }

        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!isMainHandLinkCard(event.getEntity())) {
            return;
        }

        event.setCanceled(true);
    }

    private static boolean isMainHandLinkCard(Player player) {
        if (player == null) {
            return false;
        }

        ItemStack stack = player.getMainHandItem();
        return stack.getItem() instanceof ChestLinkCardItem;
    }
}
