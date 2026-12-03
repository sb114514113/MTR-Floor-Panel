package com.pixel.mtrpanel.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraftforge.fml.ModList;

public final class YteBridge {
   private static Boolean available;
   private static final Map<Long, Map<YteBridge.Cmd, Long>> LIT = new HashMap<>();
   private static final Map<Long, YteBridge.Prediction> PREDICTIONS = new HashMap<>();

   private YteBridge() {
   }

   public static boolean isAvailable() {
      if (available == null) {
         boolean result;
         try {
            result = ModList.get().isLoaded("yte")
               && Class.forName("top.xfunny.mod.lift.LiftDoorControlState") != null
               && Class.forName("top.xfunny.mod.packet.PacketLiftDoorControl") != null;
         } catch (Throwable var2) {
            result = false;
         }

         available = result;
      }

      return available;
   }

   public static boolean send(Object lift, long liftId, YteBridge.Cmd cmd) {
      if (lift != null && (cmd == YteBridge.Cmd.OPEN || cmd == YteBridge.Cmd.HOLD)) {
         applyClientOpen(lift, liftId);
      }

      return sendPacket(liftId, cmd);
   }

   private static boolean sendPacket(long liftId, YteBridge.Cmd cmd) {
      try {
         Class<?> commandClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState$Command");
         Object command = Enum.valueOf(commandClass.asSubclass(Enum.class), cmd.yteName);
         Class<?> packetClass = Class.forName("top.xfunny.mod.packet.PacketLiftDoorControl");
         Object packet = packetClass.getConstructor(long.class, commandClass).newInstance(liftId, command);
         Class<?> initClient = Class.forName("org.mtr.mod.InitClient");
         Field registryField = initClient.getField("REGISTRY_CLIENT");
         Object registry = registryField.get(null);

         for (Method method : registry.getClass().getMethods()) {
            if (method.getName().equals("sendPacketToServer") && method.getParameterCount() == 1 && method.getParameterTypes()[0].isInstance(packet)) {
               method.invoke(registry, packet);
               mark(liftId, cmd, 2000L);
               return true;
            }
         }
      } catch (Throwable var14) {
      }

      return false;
   }

   // 照 YTE 的 PacketLiftFloorCancel：双击已按下的楼层取消它
   public static boolean cancelFloor(long liftId, int floorIndex) {
      try {
         Class<?> packetClass = Class.forName("top.xfunny.mod.packet.PacketLiftFloorCancel");
         Object packet = packetClass.getConstructor(long.class, int.class).newInstance(liftId, floorIndex);
         Class<?> initClient = Class.forName("org.mtr.mod.InitClient");
         Field registryField = initClient.getField("REGISTRY_CLIENT");
         Object registry = registryField.get(null);

         for (Method method : registry.getClass().getMethods()) {
            if (method.getName().equals("sendPacketToServer") && method.getParameterCount() == 1 && method.getParameterTypes()[0].isInstance(packet)) {
               method.invoke(registry, packet);
               return true;
            }
         }
      } catch (Throwable var10) {
      }

      return false;
   }

   // 照 YTE：只有"停稳且正对楼层"时才在客户端做开门预测，否则服务端会忽略指令，客户端却先把门画开
   private static boolean stoppedAtFloor(Object lift) {
      try {
         Field speedField = field(lift.getClass(), "speed");
         if (speedField != null && speedField.getDouble(lift) != 0.0) {
            return false;
         }

         Field railField = field(lift.getClass(), "railProgress");
         Field floorsField = field(lift.getClass(), "floors");
         if (railField == null || floorsField == null) {
            return false;
         }

         double rail = railField.getDouble(lift);
         Object floors = floorsField.get(lift);
         int size = floors instanceof java.util.Collection ? ((java.util.Collection<?>)floors).size() : 0;
         Method progress = lift.getClass().getDeclaredMethod("getProgress", int.class);
         progress.setAccessible(true);

         for (int i = 0; i < size; i++) {
            long target = (Long)progress.invoke(lift, i);
            if (Math.abs(rail - (double)target) < 1.0E-6) {
               return true;
            }
         }
      } catch (Throwable var11) {
      }

      return false;
   }

   private static Field field(Class<?> type, String name) {
      for (Class<?> current = type; current != null; current = current.getSuperclass()) {
         try {
            Field f = current.getDeclaredField(name);
            f.setAccessible(true);
            return f;
         } catch (Throwable var6) {
         }
      }

      return null;
   }

   private static void applyClientOpen(Object lift, long liftId) {
      try {
         if (!stoppedAtFloor(lift)) {
            return;
         }

         float door = Math.max(0.0F, Math.min(readDoor(lift), 1.0F));
         long coolDown = DoorControl.readCoolDown(lift);
         long target;
         if (door >= 1.0F) {
            target = 4100L;
         } else if (door > 0.0F && coolDown <= 2100L) {
            target = 5700L - (long)Math.round(door * 1600.0F);
         } else {
            if (!(door <= 0.0F) || coolDown > 500L) {
               return;
            }

            target = 5700L;
         }

         DoorControl.pinLocal(lift, target);
         PREDICTIONS.put(liftId, new YteBridge.Prediction(System.currentTimeMillis(), door));
      } catch (Throwable var8) {
      }
   }

   public static void tick(long now) {
      if (isAvailable() && !PREDICTIONS.isEmpty()) {
         Iterator<Entry<Long, YteBridge.Prediction>> iterator = PREDICTIONS.entrySet().iterator();

         while (iterator.hasNext()) {
            Entry<Long, YteBridge.Prediction> entry = iterator.next();
            long liftId = entry.getKey();
            YteBridge.Prediction prediction = entry.getValue();
            float wanted = Math.min(1.0F, prediction.startDoor + (float)(now - prediction.startAt) / 1600.0F);
            Object lift = clientLift(liftId);
            if (lift == null) {
               iterator.remove();
            } else {
               float current = readDoor(lift);
               if (wanted >= 1.0F) {
                  if (current >= 0.98F) {
                     DoorControl.pinLocal(lift, 4100L);
                     iterator.remove();
                  } else {
                     DoorControl.pinLocal(lift, 4100L);
                  }
               } else {
                  if (current < wanted - 0.01F) {
                     DoorControl.pinLocal(lift, 5700L - (long)Math.round(wanted * 1600.0F));
                  }

                  if (now - prediction.startAt > 4000L) {
                     iterator.remove();
                  }
               }
            }
         }
      }
   }

   private static Object clientLift(long liftId) {
      try {
         Class<?> dataClass = Class.forName("org.mtr.mod.client.MinecraftClientData");
         Method getLift = dataClass.getMethod("getLift", long.class);
         return getLift.invoke(null, liftId);
      } catch (Throwable var4) {
         return null;
      }
   }

   private static float readDoor(Object lift) {
      try {
         return (Float)lift.getClass().getMethod("getDoorValue").invoke(lift);
      } catch (Throwable var2) {
         return 0.0F;
      }
   }

   public static boolean isHoldActive(long liftId) {
      try {
         Class<?> stateClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState");
         Method method = stateClass.getMethod("isClientHoldActive", long.class);
         return (Boolean)method.invoke(null, liftId);
      } catch (Throwable var4) {
         return isLit(liftId, YteBridge.Cmd.HOLD);
      }
   }

   public static void abort(long liftId) {
      PREDICTIONS.remove(liftId);
   }

   public static void mark(long liftId, YteBridge.Cmd cmd, long millis) {
      LIT.computeIfAbsent(liftId, k -> new HashMap<>()).put(cmd, System.currentTimeMillis() + millis);
   }

   public static boolean isLit(long liftId, YteBridge.Cmd cmd) {
      Map<YteBridge.Cmd, Long> map = LIT.get(liftId);
      if (map == null) {
         return false;
      } else {
         Long until = map.get(cmd);
         if (until == null) {
            return false;
         } else if (System.currentTimeMillis() > until) {
            map.remove(cmd);
            return false;
         } else {
            return true;
         }
      }
   }

   public static enum Cmd {
      OPEN("OPEN"),
      CLOSE("CLOSE"),
      HOLD("HOLD_OPEN");

      final String yteName;

      private Cmd(String yteName) {
         this.yteName = yteName;
      }
   }

   private static final class Prediction {
      final long startAt;
      final float startDoor;

      Prediction(long startAt, float startDoor) {
         this.startAt = startAt;
         this.startDoor = startDoor;
      }
   }
}
