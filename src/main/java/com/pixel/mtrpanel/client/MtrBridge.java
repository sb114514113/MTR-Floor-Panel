package com.pixel.mtrpanel.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import org.mtr.core.data.Lift;
import org.mtr.core.data.LiftDirection;
import org.mtr.core.operation.PressLift;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectIterator;
import org.mtr.mapping.holder.BlockPos;
import org.mtr.mod.Init;
import org.mtr.mod.InitClient;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.packet.PacketPressLiftButton;

public final class MtrBridge {
   private static final double MAX_DISTANCE = 32.0;

   private MtrBridge() {
   }

   public static MtrBridge.LiftFloors resolve(net.minecraft.core.BlockPos panelPos) {
      Lift lift = findNearestLift(panelPos);
      if (lift == null) {
         return null;
      } else {
         List<String> labels = new ArrayList<>();
         lift.iterateFloors(floor -> {
            String number = floor.getNumber();
            labels.add(number != null && !number.isEmpty() ? number : String.valueOf(labels.size() + 1));
         });
         int currentIndex = -1;

         try {
            currentIndex = lift.getFloorIndex(lift.getCurrentFloor().getPosition());
         } catch (Throwable var5) {
         }

         return new MtrBridge.LiftFloors(labels, currentIndex);
      }
   }

   public static String tryPressFloor(Player player, net.minecraft.core.BlockPos panelPos, int index) {
      Lift lift = findNearestLift(panelPos);
      if (lift == null) {
         return null;
      } else {
         List<BlockPos> floors = new ArrayList<>();
         List<String> numbers = new ArrayList<>();
         lift.iterateFloors(floor -> {
            floors.add(Init.positionToBlockPos(floor.getPosition()));
            numbers.add(floor.getNumber());
         });
         if (index >= 0 && index < floors.size()) {
            PressLift pressLift = new PressLift();
            pressLift.add(Init.blockPosToPosition(floors.get(index)), LiftDirection.NONE);
            InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
            String number = numbers.get(index);
            return number != null && !number.isEmpty() ? number : String.valueOf(index + 1);
         } else {
            return "";
         }
      }
   }

   public static void pressFloor(Lift lift, int index) {
      List<BlockPos> floors = new ArrayList<>();
      lift.iterateFloors(floor -> floors.add(Init.positionToBlockPos(floor.getPosition())));
      if (index >= 0 && index < floors.size()) {
         PressLift pressLift = new PressLift();
         pressLift.add(Init.blockPosToPosition(floors.get(index)), LiftDirection.NONE);
         InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
      }
   }

   public static Lift liftAt(net.minecraft.core.BlockPos pos) {
      return findNearestLift(pos);
   }

   public static Lift nearestLift(Player player) {
      return findNearestLift(net.minecraft.core.BlockPos.containing(player.getX(), player.getY(), player.getZ()));
   }

   private static Lift findNearestLift(net.minecraft.core.BlockPos panelPos) {
      MinecraftClientData data = MinecraftClientData.getInstance();
      if (data == null) {
         return null;
      } else {
         Lift bestLift = null;
         double bestDistance = 1.7976931348623157E308;
         ObjectIterator var5 = data.lifts.iterator();

         while (var5.hasNext()) {
            Lift lift = (Lift)var5.next();
            List<BlockPos> floors = new ArrayList<>();
            lift.iterateFloors(floor -> floors.add(Init.positionToBlockPos(floor.getPosition())));
            if (!floors.isEmpty()) {
               double nearest = 1.7976931348623157E308;

               for (BlockPos floorPos : floors) {
                  double dx = (double)(floorPos.getX() - panelPos.getX());
                  double dy = (double)(floorPos.getY() - panelPos.getY());
                  double dz = (double)(floorPos.getZ() - panelPos.getZ());
                  nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
               }

               if (nearest < bestDistance) {
                  bestDistance = nearest;
                  bestLift = lift;
               }
            }
         }

         return bestLift != null && bestDistance <= 1024.0 ? bestLift : null;
      }
   }

   public static record LiftFloors(List<String> labels, int currentIndex) {
   }
}
