package com.pixel.mtrpanel.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;

public final class DoorQueue {
   private static final long ACTION_LIGHT_MS = 6000L;
   private static final Map<String, DoorQueue.Flag> FLAGS = new HashMap<>();

   private DoorQueue() {
   }

   public static int submit(DoorQueue.Doors doors, DoorQueue.Op op, long now) {
      long id = doors.liftId();
      switch (op) {
         case OPEN:
            if (!doors.hasCoolDown()) {
               doors.requestStop();
            } else if (doors.doorValue() > 0.02F) {
               doors.push(DoorControl.openTarget(doors.doorValue()));
            }

            flag(doors, DoorQueue.Op.OPEN, now);
            break;
         case CLOSE:
            FLAGS.remove(key(id, DoorQueue.Op.HOLD));
            if (doors.doorValue() > 0.02F) {
               doors.push(DoorControl.closeTarget(doors.doorValue()));
            }

            flag(doors, DoorQueue.Op.CLOSE, now);
            break;
         case HOLD:
            String k = key(id, DoorQueue.Op.HOLD);
            if (FLAGS.containsKey(k)) {
               FLAGS.remove(k);
            } else {
               FLAGS.put(k, new DoorQueue.Flag(doors, DoorQueue.Op.HOLD, 9223372036854775807L));
            }
      }

      return 1;
   }

   public static void clear() {
      FLAGS.clear();
   }

   public static boolean isBusy() {
      return !FLAGS.isEmpty();
   }

   public static boolean isPending(long liftId, DoorQueue.Op op) {
      return FLAGS.containsKey(key(liftId, op));
   }

   public static void tick(long now) {
      Iterator<Entry<String, DoorQueue.Flag>> iterator = FLAGS.entrySet().iterator();

      while (iterator.hasNext()) {
         DoorQueue.Flag flag = iterator.next().getValue();

         boolean done = switch (flag.op) {
            case OPEN -> flag.doors.doorValue() >= 0.98F;
            case CLOSE -> flag.doors.doorValue() <= 0.02F;
            case HOLD -> false;
         };
         if (done || now > flag.deadline) {
            iterator.remove();
         }
      }
   }

   private static void flag(DoorQueue.Doors doors, DoorQueue.Op op, long now) {
      FLAGS.put(key(doors.liftId(), op), new DoorQueue.Flag(doors, op, now + 6000L));
   }

   private static String key(long liftId, DoorQueue.Op op) {
      return liftId + ":" + op;
   }

   public interface Doors {
      float doorValue();

      boolean hasCoolDown();

      boolean push(long var1);

      void requestStop();

      long liftId();
   }

   private static final class Flag {
      final DoorQueue.Doors doors;
      final DoorQueue.Op op;
      final long deadline;

      Flag(DoorQueue.Doors doors, DoorQueue.Op op, long deadline) {
         this.doors = doors;
         this.op = op;
         this.deadline = deadline;
      }
   }

   public static enum Op {
      OPEN,
      CLOSE,
      HOLD;

      private Op() {
      }
   }
}
