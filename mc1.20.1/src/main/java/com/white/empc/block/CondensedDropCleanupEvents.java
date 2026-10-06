package com.white.empc.block;

import com.white.empc.EmpcMod;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = EmpcMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CondensedDropCleanupEvents {

    private CondensedDropCleanupEvents() {
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof ItemEntity itemEntity) {
            AbstractEmpcBlock.migrateLegacyCondensedDrop(itemEntity);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) {
            return;
        }
        if (event.player.tickCount % 10 != 0) {
            return;
        }

        if (clearLegacyMarkers(event.player)) {
            event.player.getInventory().setChanged();
        }
    }

    private static boolean clearLegacyMarkers(Player player) {
        Inventory inventory = player.getInventory();
        boolean changed = false;
        changed |= clearLegacyMarkers(inventory.items);
        changed |= clearLegacyMarkers(inventory.armor);
        changed |= clearLegacyMarkers(inventory.offhand);
        return changed;
    }

    private static boolean clearLegacyMarkers(List<ItemStack> stacks) {
        boolean changed = false;
        for (ItemStack stack : stacks) {
            changed |= AbstractEmpcBlock.clearCondensedDropMarker(stack);
        }
        return changed;
    }
}
