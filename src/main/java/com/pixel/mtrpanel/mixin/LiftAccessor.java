package com.pixel.mtrpanel.mixin;

import org.mtr.core.data.Lift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Lift.class, remap = false)
public interface LiftAccessor {
   @Accessor("isClientside")
   boolean mtrpanel$isClientside();

   @Accessor("needsUpdate")
   void mtrpanel$setNeedsUpdate(boolean value);

   @Invoker("getProgress")
   long mtrpanel$invokeGetProgress(int floorIndex);
}
