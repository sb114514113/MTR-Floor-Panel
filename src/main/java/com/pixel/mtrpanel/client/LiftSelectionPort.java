package com.pixel.mtrpanel.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.mtr.core.data.Lift;
import org.mtr.core.data.LiftDirection;
import org.mtr.core.operation.PressLift;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mod.Init;
import org.mtr.mod.InitClient;
import org.mtr.mod.packet.PacketPressLiftButton;

public final class LiftSelectionPort {
   private LiftSelectionPort() {
   }

   public static List<BlockPos> floorLevels(Lift lift) {
      List<BlockPos> levels = new ArrayList<>();
      lift.iterateFloors(floor -> levels.add(Init.positionToBlockPos(floor.getPosition())));
      return levels;
   }

   public static boolean press(Lift lift, int index) {
      List<BlockPos> levels = floorLevels(lift);
      if (index >= 0 && index < levels.size()) {
         PressLift pressLift = new PressLift();
         pressLift.add(Init.blockPosToPosition(levels.get(index)), LiftDirection.NONE);
         InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
         return true;
      } else {
         return false;
      }
   }

   public static boolean isPressed(Lift lift, int index) {
      try {
         Set<LiftDirection> directions = lift.hasInstruction(index);
         return directions != null && directions.contains(LiftDirection.NONE);
      } catch (Throwable var3) {
         return false;
      }
   }
}
