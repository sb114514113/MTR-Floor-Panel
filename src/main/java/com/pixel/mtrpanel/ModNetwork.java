package com.pixel.mtrpanel;

import io.netty.buffer.ByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * 一个极小的自定义网络包：把「电梯 id + 想设定的门倒计时」从客户端送到服务端。
 * 单人游戏里反照直接就能改到集成服务端；这个包是给多人服务器准备的（服务端也要装本模组）。
 */
public final class ModNetwork {

    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(MtrPanelMod.MODID, "door"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(VERSION::equals)
            .serverAcceptedVersions(VERSION::equals)
            .simpleChannel();

    private ModNetwork() {
    }

    public static void init() {
        CHANNEL.registerMessage(0, DoorMessage.class,
                (message, buffer) -> {
                    buffer.writeLong(message.liftId);
                    buffer.writeLong(message.millis);
                },
                buffer -> new DoorMessage(buffer.readLong(), buffer.readLong()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        try {
                            com.pixel.mtrpanel.client.DoorControl.applyOnThisJvm(message.liftId, message.millis);
                        } catch (Throwable ignored) {
                        }
                    });
                    context.get().setPacketHandled(true);
                });
    }

    public static void sendToServer(long liftId, long millis) {
        CHANNEL.sendToServer(new DoorMessage(liftId, millis));
    }

    public record DoorMessage(long liftId, long millis) {
    }
}
