package com.pixel.mtrpanel.lift;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 机房柜的“清空”是一次性的服务端动作：在 Lift#tick 开头把指令表清掉。 */
public final class MachineRoomServer {
   private static final Set<Long> CANCEL_ALL = ConcurrentHashMap.newKeySet();

   private MachineRoomServer() {
   }

   public static void cancelAll(long liftId) {
      CANCEL_ALL.add(liftId);
   }

   public static boolean consumeCancelAll(long liftId) {
      return CANCEL_ALL.remove(liftId);
   }
}
