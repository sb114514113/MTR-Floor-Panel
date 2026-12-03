package com.pixel.mtrpanel.mixin;

import org.mtr.core.data.LiftFloor;
import org.mtr.core.data.LiftInstruction;
import org.mtr.core.generated.data.LiftSchema;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = LiftSchema.class, remap = false)
public interface LiftSchemaAccessor {
   @Accessor("speed")
   double mtrpanel$getSpeed();

   @Accessor("railProgress")
   double mtrpanel$getRailProgress();

   @Accessor("stoppingCoolDown")
   long mtrpanel$getStoppingCoolDown();

   @Accessor("stoppingCoolDown")
   void mtrpanel$setStoppingCoolDown(long millis);

   @Accessor("instructions")
   ObjectArrayList<LiftInstruction> mtrpanel$getInstructions();

   @Accessor("floors")
   ObjectArrayList<LiftFloor> mtrpanel$getFloors();
}
