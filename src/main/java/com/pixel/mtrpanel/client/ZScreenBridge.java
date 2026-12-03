package com.pixel.mtrpanel.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * 把面板上的点击“转发”进 MTR 真正的 Z 键选层界面（org.mtr.mod.screen.LiftSelectionScreen）：
 * 楼层键 → 该界面的 onPress(item, index)；门键 → YTE 注入进该界面的 yte$sendDoorCommand(Command)。
 * 面板自己不实现任何门/楼层逻辑，只当遥控器。
 */
public final class ZScreenBridge {
   private static final Map<Long, Object> SCREENS = new HashMap<>();

   private ZScreenBridge() {
   }

   private static Object screen(long liftId) {
      Object cached = SCREENS.get(liftId);
      if (cached != null) {
         return cached;
      }

      try {
         Class<?> cls = Class.forName("org.mtr.mod.screen.LiftSelectionScreen");
         Object created = cls.getConstructor(long.class).newInstance(liftId);
         SCREENS.put(liftId, created);
         return created;
      } catch (Throwable var3) {
         return null;
      }
   }

   /** floorIndex 是电梯自己的层号（0 = 第一层），界面里的 index 是倒序 */
   public static boolean pressFloor(long liftId, int floorIndex) {
      Object screen = screen(liftId);
      if (screen == null) {
         return false;
      }

      try {
         int size = floorLevelsSize(screen);
         int index = size - 1 - floorIndex;
         if (index < 0 || index >= size) {
            return false;
         }

         for (Method method : screen.getClass().getDeclaredMethods()) {
            Class<?>[] params = method.getParameterTypes();
            if (method.getName().equals("onPress") && params.length == 2 && params[1] == int.class) {
               method.setAccessible(true);
               method.invoke(screen, null, index);
               return true;
            }
         }
      } catch (Throwable var6) {
      }

      return false;
   }

   /** cmdIndex: 0 开门, 1 关门, 2 长开门 —— 走 YTE 选层界面里那三个按钮的同一条处理 */
   public static boolean door(long liftId, int cmdIndex) {
      Object screen = screen(liftId);
      if (screen == null || !YteBridge.isAvailable()) {
         return false;
      }

      try {
         Class<?> commandClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState$Command");
         String name = cmdIndex == 0 ? "OPEN" : (cmdIndex == 1 ? "CLOSE" : "HOLD_OPEN");
         Object command = Enum.valueOf(commandClass.asSubclass(Enum.class), name);

         for (Method method : screen.getClass().getDeclaredMethods()) {
            if (method.getName().startsWith("yte$sendDoorCommand") && method.getParameterCount() == 1) {
               method.setAccessible(true);
               method.invoke(screen, command);
               return true;
            }
         }
      } catch (Throwable var6) {
      }

      return false;
   }

   private static int floorLevelsSize(Object screen) {
      try {
         Field field = screen.getClass().getDeclaredField("floorLevels");
         field.setAccessible(true);
         Object value = field.get(screen);
         return value instanceof java.util.Collection ? ((java.util.Collection<?>)value).size() : 0;
      } catch (Throwable var3) {
         return 0;
      }
   }

   public static void clear() {
      SCREENS.clear();
   }
}
