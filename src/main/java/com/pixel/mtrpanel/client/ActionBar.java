package com.pixel.mtrpanel.client;

import com.pixel.mtrpanel.MtrPanelMod;
import java.lang.reflect.Field;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ActionBar {
   private static Field timeField;
   private static Field messageField;
   private static boolean resolved;
   private static boolean logged;

   private ActionBar() {
   }

   public static void hideLiftHint() {
      Minecraft minecraft = Minecraft.getInstance();
      Object gui = minecraft.gui;
      if (gui != null) {
         try {
            if (!resolved) {
               Class<?> guiClass = gui.getClass();
               timeField = find(guiClass, "overlayMessageTime", "field_7371_");
               messageField = find(guiClass, "overlayMessageString", "overlayMessage", "field_7372_");
               resolved = true;
               if (timeField == null || messageField == null) {
                  log("\u52a8\u4f5c\u680f\u5b57\u6bb5\u6ca1\u627e\u5230\uff0c\u6539\u7528\u76f4\u63a5\u8986\u76d6\u65b9\u5f0f");
               }
            }

            if (timeField == null || messageField == null) {
               minecraft.gui.setOverlayMessage(Component.empty(), false);
               return;
            }

            if (timeField.getInt(gui) <= 0) {
               return;
            }

            if (!(messageField.get(gui) instanceof Component component)) {
               return;
            }

            String text = component.getString().toLowerCase(Locale.ROOT);
            String key = component.toString().toLowerCase(Locale.ROOT);
            if (text.contains("\u9009\u62e9\u697c\u5c42") || text.contains("select floor") || key.contains("press_to_select_floor")) {
               timeField.setInt(gui, 0);
            }
         } catch (Throwable var6) {
            if (!logged) {
               logged = true;
               log("\u6e05\u7406\u52a8\u4f5c\u680f\u63d0\u793a\u5931\u8d25: " + var6);
            }
         }
      }
   }

   private static Field find(Class<?> start, String... names) {
      for (Class<?> current = start; current != null; current = current.getSuperclass()) {
         for (String name : names) {
            try {
               Field field = current.getDeclaredField(name);
               field.setAccessible(true);
               return field;
            } catch (NoSuchFieldException var8) {
            }
         }
      }

      return null;
   }

   private static void log(String message) {
      MtrPanelMod.LOGGER.info("[mtr_floor_panel] actionbar: " + message);
   }
}
