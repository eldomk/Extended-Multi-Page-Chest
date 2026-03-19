package com.white.empc.item;

import com.white.empc.EmpcMod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EmpcMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ChestLinkCardInteractionEvents {

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }

        if (!isMainHandLinkCard(event.getEntity())) {
            return;
        }

        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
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
