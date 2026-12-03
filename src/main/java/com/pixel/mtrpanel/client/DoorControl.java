package com.pixel.mtrpanel.client;

import com.pixel.mtrpanel.ModNetwork;
import com.pixel.mtrpanel.lift.DoorKeeper;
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

   // 门指令一律走网络包交给服务端，由服务端在模拟线程里改，客户端只做本地预测动画
   public static boolean push(long liftId, long millis) {
      try {
         ModNetwork.sendToServer(DoorKeeper.HOLD_OPEN, liftId, 0);
         return true;
      } catch (Throwable var5) {
         if (warned.compareAndSet(false, true)) {
            MtrPanelMod.LOGGER.warn("[mtr_floor_panel] door control failed (lift " + liftId + ")", var5);
         }

         return false;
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

   // 立刻写进服务端电梯对象（不进 simulator 队列，抢在下一 tick 的 Lift#tick 之前生效）
   public static boolean pushNow(long liftId, long millis) {
      return push(liftId, millis);
   }

   // 直接删掉服务端这台电梯上指定楼层的指令（无 YTE 时的兜底取消）
   public static boolean cancelFloor(long liftId, int floorIndex) {
      Object lift = findServerLift(liftId);
      if (lift == null) {
         return false;
      } else {
         try {
            Field field = findField(lift.getClass(), "instructions");
            if (field == null) {
               return false;
            } else {
               Object value = field.get(lift);
               if (!(value instanceof java.util.Collection)) {
                  return false;
               } else {
                  boolean removed = false;
                  java.util.Iterator<?> iterator = ((java.util.Collection<?>)value).iterator();

                  while (iterator.hasNext()) {
                     Object instruction = iterator.next();
                     java.lang.reflect.Method floorMethod = instruction.getClass().getMethod("getFloor");
                     java.lang.reflect.Method directionMethod = instruction.getClass().getMethod("getDirection");
                     if ((Integer)floorMethod.invoke(instruction) == floorIndex) {
                        Object direction = directionMethod.invoke(instruction);
                        if (direction == null || direction.toString().equals("NONE")) {
                           iterator.remove();
                           removed = true;
                        }
                     }
                  }

                  if (removed) {
                     setBoolean(lift, "needsUpdate", true);
                  }

                  return removed;
               }
            }
         } catch (Throwable var10) {
            return false;
         }
      }
   }

   // 由 stoppingCoolDown 反算门值，和服务端保持同一口径
   public static float doorValueFromCd(long cd) {
      if (cd < 0L) {
         return -1.0F;
      } else if (cd < 500L) {
         return 0.0F;
      } else if (cd < 2100L) {
         return (float)(cd - 500L) / 1600.0F;
      } else if (cd <= 4100L) {
         return 1.0F;
      } else {
         return (float)(5700L - cd) / 1600.0F;
      }
   }

   // 服务端电梯指令表里还有没有未完成的楼层指令（有 = 门一关就会起步）
   public static boolean hasInstructions(long liftId) {
      Object lift = findServerLift(liftId);
      if (lift == null) {
         return false;
      } else {
         try {
            Field field = findField(lift.getClass(), "instructions");
            if (field == null) {
               return false;
            } else {
               Object value = field.get(lift);
               return value instanceof java.util.Collection && !((java.util.Collection<?>)value).isEmpty();
            }
         } catch (Throwable var3) {
            return false;
         }
      }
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
