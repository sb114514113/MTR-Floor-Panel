package com.pixel.mtrpanel;

import com.pixel.mtrpanel.client.DoorControl;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.NetworkRegistry.ChannelBuilder;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
   private static final String VERSION = "1";
   public static final SimpleChannel CHANNEL = ChannelBuilder.named(new ResourceLocation("mtr_floor_panel", "door"))
      .networkProtocolVersion(() -> "1")
      .clientAcceptedVersions("1"::equals)
      .serverAcceptedVersions("1"::equals)
      .simpleChannel();

   private ModNetwork() {
   }

   public static void init() {
      CHANNEL.registerMessage(0, ModNetwork.DoorMessage.class, (message, buffer) -> {
         buffer.writeLong(message.liftId);
         buffer.writeLong(message.millis);
      }, buffer -> new ModNetwork.DoorMessage(buffer.readLong(), buffer.readLong()), (message, context) -> {
         ((Context)context.get()).enqueueWork(() -> {
            try {
               DoorControl.applyOnThisJvm(message.liftId, message.millis);
            } catch (Throwable var2) {
            }
         });
         ((Context)context.get()).setPacketHandled(true);
      });
   }

   public static void sendToServer(long liftId, long millis) {
      CHANNEL.sendToServer(new ModNetwork.DoorMessage(liftId, millis));
   }

   public static record DoorMessage(long liftId, long millis) {
   }
}
