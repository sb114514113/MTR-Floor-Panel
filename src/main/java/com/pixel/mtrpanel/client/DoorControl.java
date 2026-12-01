package com.pixel.mtrpanel.client;

import com.pixel.mtrpanel.ModNetwork;
import com.pixel.mtrpanel.MtrPanelMod;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.StreamSupport;

public final class DoorControl {
   public static final long CLOSED = 500L;
   public static final long OPEN_START = 5700L;
   public static final long OPEN_FULL = 4100L;
   public static final long OPEN_HOLD = 3900L;
   public static final float MOVE_TIME = 1600.0F;
   private static volatile long lastLog = 0L;
   private static final AtomicBoolean warned = new AtomicBoolean();

   private DoorControl() {
   }

   public static long reopenTarget(float doorValue) {
      return (long)(5700.0F - doorValue * 1600.0F);
   }

   public static long closeTarget(float doorValue) {
      return (long)(500.0F + doorValue * 1600.0F);
   }

   public static long openTarget(float doorValue) {
      if (doorValue >= 0.98F) {
         return 3900L;
      } else {
         return doorValue <= 0.02F ? 5700L : reopenTarget(doorValue);
      }
   }

   public static boolean push(long liftId, long millis) {
      if (applyOnThisJvm(liftId, millis)) {
         return true;
      } else {
         try {
            ModNetwork.sendToServer(liftId, millis);
            return true;
         } catch (Throwable var5) {
            if (warned.compareAndSet(false, true)) {
               MtrPanelMod.LOGGER.warn("[mtr_floor_panel] door control failed (lift " + liftId + ")", var5);
            }

            return false;
         }
      }
   }

   public static boolean pinLocal(Object lift, long millis) {
      return lift == null ? false : setLong(lift, "stoppingCoolDown", millis);
   }

   public static void logOnce(String message) {
      if (System.currentTimeMillis() - lastLog >= 5000L) {
         lastLog = System.currentTimeMillis();
         MtrPanelMod.LOGGER.info("[mtr_floor_panel] " + message);
      }
   }

   public static long readServerCoolDown(long liftId) {
      Object lift = findServerLift(liftId);
      return lift == null ? -9223372036854775808L : readCoolDown(lift);
   }

   public static long readCoolDown(Object lift) {
      if (lift == null) {
         return -9223372036854775808L;
      } else {
         try {
            Field field = findField(lift.getClass(), "stoppingCoolDown");
            return field == null ? -9223372036854775808L : field.getLong(lift);
         } catch (Throwable var2) {
            return -9223372036854775808L;
         }
      }
   }

   public static Object findServerLift(long liftId) {
      try {
         Class<?> initClass = Class.forName("org.mtr.mod.Init");
         Field mainField = initClass.getDeclaredField("main");
         mainField.setAccessible(true);
         Object main = mainField.get(null);
         if (main == null) {
            return null;
         }

         Field simulatorsField = main.getClass().getDeclaredField("simulators");
         simulatorsField.setAccessible(true);
         Object simulators = simulatorsField.get(main);
         if (!(simulators instanceof Iterable)) {
            return null;
         }

         for (Object simulator : (Iterable)simulators) {
            Object liftIdMap = simulator.getClass().getField("liftIdMap").get(simulator);
            if (liftIdMap != null) {
               Object lift = liftIdMap.getClass().getMethod("get", long.class).invoke(liftIdMap, liftId);
               if (lift != null) {
                  return lift;
               }
            }
         }
      } catch (Throwable var12) {
      }

      return null;
   }

   public static boolean applyOnThisJvm(long liftId, long millis) {
      try {
         Class<?> initClass = Class.forName("org.mtr.mod.Init");
         Field mainField = initClass.getDeclaredField("main");
         mainField.setAccessible(true);
         Object main = mainField.get(null);
         if (main == null) {
            logOnce("door: org.mtr.mod.Init.main \u662f null\uff08\u53ef\u80fd\u8fd8\u6ca1\u8fdb\u4e16\u754c\uff09");
            return false;
         } else {
            Field simulatorsField = main.getClass().getDeclaredField("simulators");
            simulatorsField.setAccessible(true);
            Object simulators = simulatorsField.get(main);
            if (simulators instanceof Iterable<?> list) {
               boolean found = false;

               for (Object simulator : list) {
                  Object liftIdMap = simulator.getClass().getField("liftIdMap").get(simulator);
                  if (liftIdMap != null) {
                     Object lift = liftIdMap.getClass().getMethod("get", long.class).invoke(liftIdMap, liftId);
                     if (lift != null) {
                        simulator.getClass().getMethod("run", Runnable.class).invoke(simulator, (Runnable)() -> apply(lift, millis));
                        found = true;
                     }
                  }
               }

               if (!found) {
                  logOnce(
                     "door: \u5728 "
                        + StreamSupport.stream(list.spliterator(), false).count()
                        + " \u4e2a\u6a21\u62df\u5668\u91cc\u6ca1\u627e\u5230\u7535\u68af "
                        + liftId
                  );
               }

               return found;
            } else {
               logOnce("door: Simulator \u5217\u8868\u8bfb\u4e0d\u5230 (" + (simulators == null ? "null" : simulators.getClass().getName()) + ")");
               return false;
            }
         }
      } catch (Throwable var15) {
         logOnce("door: \u53cd\u5c04\u94fe\u8def\u65ad\u4e86 " + var15);
         return false;
      }
   }

   private static void apply(Object lift, long millis) {
      if (setLong(lift, "stoppingCoolDown", millis)) {
         setBoolean(lift, "needsUpdate", true);
      } else {
         logOnce("door: stoppingCoolDown \u5b57\u6bb5\u5199\u4e0d\u8fdb\u53bb (" + lift.getClass().getName() + ")");
      }
   }

   private static boolean setLong(Object target, String name, long value) {
      try {
         Field field = findField(target.getClass(), name);
         if (field == null) {
            return false;
         } else {
            field.setLong(target, value);
            return true;
         }
      } catch (Throwable var5) {
         return false;
      }
   }

   private static void setBoolean(Object target, String name, boolean value) {
      try {
         Field field = findField(target.getClass(), name);
         if (field != null) {
            field.setBoolean(target, value);
         }
      } catch (Throwable var4) {
      }
   }

   private static Field findField(Class<?> start, String name) {
      for (Class<?> current = start; current != null; current = current.getSuperclass()) {
         try {
            Field field = current.getDeclaredField(name);
            field.setAccessible(true);
            return field;
         } catch (NoSuchFieldException var4) {
         }
      }

      return null;
   }
}
