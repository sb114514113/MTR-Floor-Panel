package com.pixel.mtrpanel.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pixel.mtrpanel.MtrPanelMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * 关键改造点 1：把 MTR 的「按 Z 弹出楼层选择 GUI」直接解绑。
 * 这样玩家在轿厢里不会再有快捷键弹窗，只能走实体按钮（右键）。
 */
@Mod.EventBusSubscriber(modid = MtrPanelMod.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private static boolean done = false;
    private static final java.util.concurrent.atomic.AtomicBoolean stageLogged = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean warnedRender = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean warnedPress = new java.util.concurrent.atomic.AtomicBoolean();

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (stageLogged.compareAndSet(false, true)) {
            MtrPanelMod.LOGGER.info("[mtr_floor_panel] render stage hit, debugCar={}", System.getProperty("mtrpanel.debugCar"));
        }
        try {
            InCarPanel.render(event.getPoseStack(), event.getCamera().getPosition(), event.getPartialTick());
        } catch (Throwable throwable) {
            // 渲染异常不能刷屏，也不能把游戏搞崩
            if (warnedRender.compareAndSet(false, true)) {
                MtrPanelMod.LOGGER.warn("[mtr_floor_panel] in-car render failed", throwable);
            }
        }
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) {
            return;
        }
        final net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // 手里拿着面板调校器时不抢右键：右键要留给调校器开设置界面
        if (player.getMainHandItem().is(com.pixel.mtrpanel.ModBlocks.PANEL_WRENCH.get())
                || player.getOffhandItem().is(com.pixel.mtrpanel.ModBlocks.PANEL_WRENCH.get())) {
            return;
        }
        try {
            final InCarPanel.Car car = InCarPanel.findCar(player);
            if (car == null) {
                return;
            }
            final InCarPanel.Hit hit = InCarPanel.raycast(player);
            if (hit == null) {
                return;
            }
            InCarPanel.press(player, car, hit);
            event.setSwingHand(false);
            event.setCanceled(true);
        } catch (Throwable throwable) {
            if (warnedPress.compareAndSet(false, true)) {
                MtrPanelMod.LOGGER.warn("[mtr_floor_panel] in-car press failed", throwable);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            InCarPanel.tick();
        } catch (Throwable ignored) {
        }
        if (done) {
            return;
        }
        done = true;
        if (!ModList.get().isLoaded("mtr")) {
            return;
        }
        try {
            unbindLiftMenu();
        } catch (Throwable throwable) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] unbind failed", throwable);
        }
    }

    /**
     * 诊断命令：/mtrpanel diag
     * 把"客户端这份电梯"和"服务端那份电梯"的倒计时一起打出来，一眼看出门的指令到底有没有落到服务端。
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mtrpanel").then(Commands.literal("diag").executes(context -> {
            final net.minecraft.client.player.LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return 0;
            }
            try {
                final org.mtr.core.data.Lift lift = MtrBridge.nearestLift(player);
                if (lift == null) {
                    player.displayClientMessage(Component.literal("[mtrpanel] 附近没有电梯"), false);
                    return 0;
                }
                final long serverCd = DoorControl.readServerCoolDown(lift.getId());
                final long clientCd = DoorControl.readCoolDown(lift);
                player.displayClientMessage(Component.literal("[mtrpanel] 电梯 id=" + lift.getId()), false);
                player.displayClientMessage(Component.literal("[mtrpanel] 客户端 door=" + String.format("%.2f", lift.getDoorValue())
                        + " cd=" + clientCd), false);
                player.displayClientMessage(Component.literal("[mtrpanel] 云竹 延时关门开关=" + yteFlag("isDoorHoldEnabled", lift.getId())
                        + " 保持中=" + yteFlag("isClientHoldActive", lift.getId())), false);
                player.displayClientMessage(Component.literal("[mtrpanel] 服务端 " + (serverCd == Long.MIN_VALUE
                        ? "找不到这份电梯（反射链路没走通）"
                        : "cd=" + serverCd)), false);
                return 1;
            } catch (Throwable throwable) {
                player.displayClientMessage(Component.literal("[mtrpanel] 诊断失败: " + throwable), false);
                return 0;
            }
        })));
    }

    private static String yteFlag(String method, long liftId) {
        try {
            final Class<?> stateClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState");
            return String.valueOf(stateClass.getMethod(method, long.class).invoke(null, liftId));
        } catch (Throwable ignored) {
        }
        try {
            final Class<?> storeClass = Class.forName("top.xfunny.mod.config.YteLiftConfigStore");
            return String.valueOf(storeClass.getMethod(method, long.class).invoke(null, liftId));
        } catch (Throwable ignored) {
            return "?";
        }
    }

    private static void unbindLiftMenu() {
        final Minecraft minecraft = Minecraft.getInstance();
        for (KeyMapping keyMapping : minecraft.options.keyMappings) {
            if ("key.mtr.lift_menu".equals(keyMapping.getName())) {
                keyMapping.setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
                MtrPanelMod.LOGGER.info("[mtr_floor_panel] MTR lift menu key unbound ({})", keyMapping.getName());
            }
        }
    }
}
