package com.pixel.mtrpanel.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.mtr.core.data.Lift;

public final class PanelPrefsClient {
   private PanelPrefsClient() {
   }

   public static void open(Player player) {
      String key = keyFor(player);
      if (player.isShiftKeyDown()) {
         PanelPrefs.reset(key);
         PanelPrefs.save();
         if (player instanceof LocalPlayer localPlayer) {
            localPlayer.displayClientMessage(
               Component.literal("[mtrpanel] \u8fd9\u53f0\u7535\u68af\u7684\u9762\u677f\u5df2\u6062\u590d\u9ed8\u8ba4\uff08\u79bb\u5899 20cm\uff0c100%\uff09"),
               false
            );
         }
      } else {
         PanelPrefsScreen.open(key);
      }
   }

   public static String keyFor(Player player) {
      try {
         Lift lift = MtrBridge.nearestLift(player);
         if (lift != null) {
            return String.valueOf(lift.getId());
         }
      } catch (Throwable var2) {
      }

      return "debug";
   }
}
