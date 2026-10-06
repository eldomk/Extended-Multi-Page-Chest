package com.white.empc.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * 1 つのチェスト / コントローラーに複数のストレージバス（AE2 ME Storage Bus、
 * Refined Storage External Storage 等）が接続された場合に、中身を公開するバスを 1 つに限定する。
 *
 * <p>AE2・RS はストレージバスごとに独立したストレージとしてネットワークへマウントし、
 * 同一インベントリかどうかの重複排除を行わない。そのため同じチェストに N 個のバスを付けると
 * 端末上のアイテム数が N 倍になり、存在しない分を取り出そうとして搬出・クラフトが失敗する。</p>
 *
 * <p>最初に問い合わせてきたバスの面を「担当面」として記録し、他の面のストレージバスには
 * 空のハンドラーを返す。担当バスが撤去されたら capability を無効化し、
 * 残っているバスが再取得した時点で次の担当が決まる。
 * ホッパー・パイプ等ストレージバス以外からの問い合わせには常に通常のハンドラーを返す。</p>
 */
public final class StorageBusGuard {
    /** ストレージバスとして扱うクラス名（単純名に含まれる文字列） */
    private static final String[] STORAGE_BUS_CLASS_KEYWORDS = {
            "StorageBus",      // AE2: appeng.parts.storagebus.StorageBusPart
            "ExternalStorage"  // Refined Storage: ExternalStorageBlockEntity 等
    };

    private static final ClassValue<Method> GET_PART_METHOD = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                Method method = type.getMethod("getPart", Direction.class);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException | RuntimeException e) {
                return null;
            }
        }
    };

    private static final ClassValue<Boolean> IS_STORAGE_BUS_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                String name = c.getSimpleName();
                for (String keyword : STORAGE_BUS_CLASS_KEYWORDS) {
                    if (name.contains(keyword)) {
                        return true;
                    }
                }
            }
            return false;
        }
    };

    private final BlockEntity owner;
    private @Nullable Direction claimedSide;

    public StorageBusGuard(BlockEntity owner) {
        this.owner = owner;
    }

    /**
     * capability 問い合わせ時に呼ぶ。問い合わせ元の面に応じて公開するハンドラーを選ぶ。
     */
    public IItemHandler select(@Nullable Direction side, IItemHandler handler) {
        Level level = owner.getLevel();
        if (side == null || level == null || level.isClientSide) {
            return handler;
        }

        BlockPos pos = owner.getBlockPos();
        if (!isStorageBusAt(level, pos, side)) {
            return handler;
        }

        if (claimedSide != null && claimedSide != side && isStorageBusAt(level, pos, claimedSide)) {
            return EmptyItemHandler.INSTANCE;
        }

        claimedSide = side;
        return handler;
    }

    /**
     * 担当バスがまだ存在するか確認する。撤去されていれば担当を解放し、
     * 他のバスが capability を取り直せるよう無効化を通知する。
     */
    public void validate() {
        Level level = owner.getLevel();
        if (claimedSide == null || level == null || level.isClientSide) {
            return;
        }

        BlockPos pos = owner.getBlockPos();
        if (!level.isLoaded(pos.relative(claimedSide)) || !isStorageBusAt(level, pos, claimedSide)) {
            claimedSide = null;
            level.invalidateCapabilities(pos);
        }
    }

    public static boolean isStorageBusAt(Level level, BlockPos pos, Direction side) {
        BlockPos neighborPos = pos.relative(side);
        if (!level.isLoaded(neighborPos)) {
            return false;
        }

        BlockEntity neighbor = level.getBlockEntity(neighborPos);
        if (neighbor == null) {
            return false;
        }

        if (IS_STORAGE_BUS_CLASS.get(neighbor.getClass())) {
            return true;
        }

        // AE2 などのケーブルバス: こちらを向いている面に付いているパーツを調べる
        Method getPart = GET_PART_METHOD.get(neighbor.getClass());
        if (getPart == null) {
            return false;
        }

        try {
            Object part = getPart.invoke(neighbor, side.getOpposite());
            return part != null && IS_STORAGE_BUS_CLASS.get(part.getClass());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
