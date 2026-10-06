package com.white.empc.compat.top;

import com.white.empc.EmpcMod;
import com.white.empc.block.entity.AbstractEmpcEntity;
import com.white.empc.block.entity.ChestControllerEntity;
import com.white.empc.block.entity.ChestControllerInfoHelper;
import com.white.empc.block.entity.EmpcStorageInfoHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.InterModComms;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Function;

public final class EmpcTopCompat {

    private EmpcTopCompat() {
    }

    public static void register() {
        InterModComms.sendTo("theoneprobe", "getTheOneProbe", () -> (Function<Object, Void>) top -> {
            registerProvider(top);
            return null;
        });
    }

    private static void registerProvider(Object top) {
        try {
            ClassLoader classLoader = top.getClass().getClassLoader();
            Class<?> providerInterface = Class.forName("mcjty.theoneprobe.api.IProbeInfoProvider", true, classLoader);
            Object provider = Proxy.newProxyInstance(classLoader, new Class<?>[]{providerInterface}, new ControllerInfoProviderHandler());
            Method registerProvider = top.getClass().getMethod("registerProvider", providerInterface);
            registerProvider.invoke(top, provider);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException("Failed to register The One Probe integration", exception);
        }
    }

    private static final class ControllerInfoProviderHandler implements InvocationHandler {

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            return switch (method.getName()) {
                case "getID" -> EmpcMod.MODID + ":controller_info";
                case "addProbeInfo" -> {
                    appendProbeInfo(args);
                    yield null;
                }
                case "toString" -> "EmpcTopControllerInfoProvider";
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> null;
            };
        }

        private void appendProbeInfo(Object[] args) throws ReflectiveOperationException {
            if (args == null || args.length < 6 || !(args[3] instanceof Level level)) {
                return;
            }

            Object hitData = args[5];
            if (hitData == null) {
                return;
            }

            Method getPos = hitData.getClass().getMethod("getPos");
            Object posObject = getPos.invoke(hitData);
            if (!(posObject instanceof BlockPos pos)) {
                return;
            }

            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ChestControllerEntity controller) {
                Object probeInfo = args[1];
                appendLine(probeInfo, ChestControllerInfoHelper.controllerPosComponent(pos));
                appendLine(probeInfo, ChestControllerInfoHelper.linkedCountComponent(controller.getLinkedChests().size()));
                return;
            }
            if (!(blockEntity instanceof AbstractEmpcEntity chest)) {
                return;
            }

            Object probeInfo = args[1];
            appendLine(probeInfo, EmpcStorageInfoHelper.usageComponent(chest));
            appendLine(probeInfo, EmpcStorageInfoHelper.usedSlotsComponent(chest));
            appendLine(probeInfo, EmpcStorageInfoHelper.emptySlotsComponent(chest));
            appendLine(probeInfo, EmpcStorageInfoHelper.totalSlotsComponent(chest));
        }

        private void appendLine(Object probeInfo, Component component) throws ReflectiveOperationException {
            for (Method candidate : probeInfo.getClass().getMethods()) {
                if (!candidate.getName().equals("text") || candidate.getParameterCount() != 1) {
                    continue;
                }

                Class<?> parameterType = candidate.getParameterTypes()[0];
                if (parameterType.isAssignableFrom(component.getClass())) {
                    candidate.invoke(probeInfo, component);
                    return;
                }
                if (parameterType == String.class) {
                    candidate.invoke(probeInfo, component.getString());
                    return;
                }
            }
        }
    }
}
