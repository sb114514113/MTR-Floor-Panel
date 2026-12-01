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

   private static void applyClientOpen(Object lift, long liftId) {
      try {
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
