package com.pixel.mtrpanel;

import com.pixel.mtrpanel.lift.DoorKeeper;
import com.pixel.mtrpanel.lift.MachineRoomServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.NetworkRegistry.ChannelBuilder;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
   private static final String VERSION = "3";
   public static final SimpleChannel CHANNEL = ChannelBuilder.named(new ResourceLocation("mtr_floor_panel", "door"))
      .networkProtocolVersion(() -> "3")
      .clientAcceptedVersions("3"::equals)
      .serverAcceptedVersions("3"::equals)
      .simpleChannel();

   private ModNetwork() {
   }

   public static void init() {
      CHANNEL.registerMessage(0, ModNetwork.DoorMessage.class, (message, buffer) -> {
         buffer.writeInt(message.kind);
         buffer.writeLong(message.liftId);
         buffer.writeInt(message.param);
      }, buffer -> new ModNetwork.DoorMessage(buffer.readInt(), buffer.readLong(), buffer.readInt()), (message, context) -> {
         ((Context)context.get()).enqueueWork(() -> {
            try {
               if (message.kind == ModNetwork.KIND_CANCEL_ALL) {
                  MachineRoomServer.cancelAll(message.liftId);
               } else if (message.kind == ModNetwork.KIND_CANCEL_FLOOR) {
                  DoorKeeper.requestCancel(message.liftId, message.param);
               } else {
                  DoorKeeper.request(message.liftId, message.kind);
               }
            } catch (Throwable var2) {
            }
         });
         ((Context)context.get()).setPacketHandled(true);
      });
   }

   public static final int KIND_CANCEL_FLOOR = 3;
   public static final int KIND_CANCEL_ALL = 12;

   public static void sendToServer(int kind, long liftId, int param) {
      CHANNEL.sendToServer(new ModNetwork.DoorMessage(kind, liftId, param));
   }

   public static record DoorMessage(int kind, long liftId, int param) {
   }
}
