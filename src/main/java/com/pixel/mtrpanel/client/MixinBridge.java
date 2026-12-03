package com.pixel.mtrpanel.client;

import java.lang.reflect.Method;

/** 检测本模组的 mixin 是否真的注入进了 MTR 的 Lift（没注入就退回 YTE / 旧路径） */
public final class MixinBridge {
   private static Boolean active;

   private MixinBridge() {
   }

   public static boolean isActive() {
      if (active == null) {
         boolean found = false;

         try {
            for (Method method : Class.forName("org.mtr.core.data.Lift").getDeclaredMethods()) {
               if (method.getName().startsWith("mtrpanel$")) {
                  found = true;
                  break;
               }
            }
         } catch (Throwable var5) {
         }

         active = found;
      }

      return active;
   }
}
