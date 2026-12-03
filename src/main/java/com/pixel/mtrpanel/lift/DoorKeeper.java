package com.pixel.mtrpanel.lift;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 服务端待执行的门指令 / 取消楼层 / 长开门状态，和客户端开门预测。
 *  完全照 YTE 的 LiftDoorControlState：指令在 Lift#tick 开头被消费，永远抢在起步判定之前。 */
public final class DoorKeeper {
   public static final int OPEN = 0;
   public static final int CLOSE = 1;
   public static final int HOLD_OPEN = 2;

   private static final long HOLD_TIMEOUT = 60000L;
   private static final long PREDICT_TIMEOUT = 3000L;

   private static final Map<Long, Integer> PENDING = new ConcurrentHashMap<>();
   private static final Map<Long, Integer> CANCEL = new ConcurrentHashMap<>();
   private static final Set<Long> HOLDS = ConcurrentHashMap.newKeySet();
   private static final Map<Long, Long> HOLD_START = new ConcurrentHashMap<>();
   private static final Map<String, Long> LIGHT = new ConcurrentHashMap<>();
   private static final Map<Long, float[]> PREDICT = new ConcurrentHashMap<>();

   private DoorKeeper() {
   }

   public static void request(long liftId, int command) {
      PENDING.put(liftId, command);
   }

   public static Integer consume(long liftId) {
      return PENDING.remove(liftId);
   }

   public static void requestCancel(long liftId, int floorIndex) {
      CANCEL.put(liftId, floorIndex);
   }

   public static Integer consumeCancel(long liftId) {
      return CANCEL.remove(liftId);
   }

   public static void beginHold(long liftId) {
      HOLDS.add(liftId);
      HOLD_START.put(liftId, System.currentTimeMillis());
   }

   public static void endHold(long liftId) {
      HOLDS.remove(liftId);
      HOLD_START.remove(liftId);
   }

   public static boolean isHoldActive(long liftId) {
      return HOLDS.contains(liftId);
   }

   public static boolean isHoldExpired(long liftId) {
      Long start = HOLD_START.get(liftId);
      return start != null && System.currentTimeMillis() - start >= HOLD_TIMEOUT;
   }

   public static void markLight(long liftId, int kind) {
      LIGHT.put(liftId + ":" + kind, System.currentTimeMillis() + 1500L);
   }

   public static boolean isLit(long liftId, int kind) {
      Long until = LIGHT.get(liftId + ":" + kind);
      if (until == null) {
         return false;
      } else if (System.currentTimeMillis() > until) {
         LIGHT.remove(liftId + ":" + kind);
         return false;
      } else {
         return true;
      }
   }

   public static void beginClientPrediction(long liftId, float doorValue) {
      PREDICT.put(liftId, new float[]{Math.max(0.0F, Math.min(doorValue, 1.0F)), (float)(System.currentTimeMillis() + PREDICT_TIMEOUT)});
   }

   /** 客户端门值预测：服务端还没同步回来之前，门不要显示成关上了 */
   public static float preserveClient(long liftId, float doorValue) {
      float[] p = PREDICT.get(liftId);
      if (p == null) {
         return doorValue;
      } else if ((float)System.currentTimeMillis() > p[1]) {
         PREDICT.remove(liftId);
         return doorValue;
      } else {
         p[0] = Math.max(p[0], doorValue);
         return p[0];
      }
   }
}
