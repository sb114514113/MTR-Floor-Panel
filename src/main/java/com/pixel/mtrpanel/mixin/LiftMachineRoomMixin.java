package com.pixel.mtrpanel.mixin;

import com.pixel.mtrpanel.lift.MachineRoomServer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import org.mtr.core.data.Lift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 机房柜“清空”按钮：在 Lift#tick 最开头一次性清空指令表（不影响门，门仍然是 YTE 的）。 */
@Mixin(value = Lift.class, remap = false)
public class LiftMachineRoomMixin {
   private static Method getId;
   private static Field instructions;

   @Inject(method = "tick", at = @At("HEAD"), remap = false)
   private void mtrpanel$clearInstructions(long millis, CallbackInfo callbackInfo) {
      try {
         Object self = this;
         if (getId == null) {
            getId = Lift.class.getMethod("getId");
            instructions = findField();
         }

         if (MachineRoomServer.consumeCancelAll((Long)getId.invoke(self))) {
            ((List<?>)instructions.get(self)).clear();
         }
      } catch (Throwable var4) {
      }
   }

   private static Field findField() {
      Class<?> type = Lift.class;

      while (type != null) {
         try {
            Field field = type.getDeclaredField("instructions");
            field.setAccessible(true);
            return field;
         } catch (NoSuchFieldException var6) {
            type = type.getSuperclass();
         }
      }

      throw new IllegalStateException("instructions");
   }
}
