package com.white.empc.storage;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

/**
 * 1.20.1 版（empc 1.0.4 以前）で保存されたチェストの中身を 1.21.1 形式へ変換する。
 *
 * <p>Mod の BlockEntity はバニラのワールド変換対象外なので、
 * 旧形式（{@code Count} + {@code tag}）のアイテムはそのままだと読み込みに失敗して消えてしまう。</p>
 */
public final class LegacyItemFixer {
    /** Minecraft 1.20.1 の DataVersion */
    private static final int DATA_VERSION_1_20_1 = 3465;

    private LegacyItemFixer() {
    }

    public static boolean isLegacyItem(CompoundTag itemTag) {
        return itemTag.contains("Count", Tag.TAG_ANY_NUMERIC) && !itemTag.contains("count");
    }

    public static void upgradeItemList(ListTag items) {
        int currentVersion = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
        for (int i = 0; i < items.size(); i++) {
            CompoundTag itemTag = items.getCompound(i);
            if (!isLegacyItem(itemTag)) {
                continue;
            }

            int slot = itemTag.getInt("Slot");
            CompoundTag stackTag = itemTag.copy();
            stackTag.remove("Slot");

            Tag fixed = DataFixers.getDataFixer()
                    .update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, stackTag), DATA_VERSION_1_20_1, currentVersion)
                    .getValue();

            if (fixed instanceof CompoundTag fixedTag) {
                fixedTag.putInt("Slot", slot);
                items.set(i, fixedTag);
            }
        }
    }
}
