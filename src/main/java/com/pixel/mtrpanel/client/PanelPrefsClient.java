package com.pixel.mtrpanel.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** 面板调校器的客户端入口：算出当前该改哪台电梯，然后开界面。 */
public final class PanelPrefsClient {

    private PanelPrefsClient() {
    }

    public static void open(Player player) {
        final String key = keyFor(player);
        if (player.isShiftKeyDown()) {
            PanelPrefs.reset(key);
            PanelPrefs.save();
            if (player instanceof net.minecraft.client.player.LocalPlayer localPlayer) {
                localPlayer.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("[mtrpanel] 这台电梯的面板已恢复默认（离墙 20cm，100%）"), false);
            }
            return;
        }
        PanelPrefsScreen.open(key);
    }

    /** 站在轿厢里就是这台电梯；不在轿厢里就给最近那台。 */
    public static String keyFor(Player player) {
        try {
            final org.mtr.core.data.Lift lift = MtrBridge.nearestLift(player);
            if (lift != null) {
                return String.valueOf(lift.getId());
            }
        } catch (Throwable ignored) {
        }
        return "debug";
    }
}
