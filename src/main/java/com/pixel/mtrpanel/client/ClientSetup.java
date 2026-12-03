package com.pixel.mtrpanel.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.pixel.mtrpanel.ModBlocks;
import com.pixel.mtrpanel.MtrPanelMod;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.mtr.core.data.Lift;

@EventBusSubscriber(
   modid = "mtr_floor_panel",
   value = {Dist.CLIENT}
)
public final class ClientSetup {
   private static boolean done = false;
   private static final AtomicBoolean stageLogged = new AtomicBoolean();
   private static final AtomicBoolean warnedRender = new AtomicBoolean();
   private static final AtomicBoolean warnedPress = new AtomicBoolean();

   public ClientSetup() {
   }

   @SubscribeEvent
   public static void onRenderStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_ENTITIES) {
         if (stageLogged.compareAndSet(false, true)) {
            InCarPanel.loadShake();
            MtrPanelMod.LOGGER.info("[mtr_floor_panel] render stage hit, debugCar={}", System.getProperty("mtrpanel.debugCar"));
         }

         try {
            try {
               InCarPanel.render(event.getPoseStack(), event.getCamera().getPosition(), event.getPartialTick());
            } catch (Throwable var4) {
            }

            try {
               MachinePanel.render(event.getPoseStack(), event.getCamera().getPosition(), event.getPartialTick());
            } catch (Throwable var5) {
            }
         } catch (Throwable var2) {
            if (warnedRender.compareAndSet(false, true)) {
               MtrPanelMod.LOGGER.warn("[mtr_floor_panel] in-car render failed", var2);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onInteraction(InteractionKeyMappingTriggered event) {
      if (event.isUseItem()) {
         LocalPlayer player = Minecraft.getInstance().player;
         if (player != null) {
            if (!player.getMainHandItem().is((Item)ModBlocks.PANEL_WRENCH.get()) && !player.getOffhandItem().is((Item)ModBlocks.PANEL_WRENCH.get())) {
               try {
                  InCarPanel.Car car = InCarPanel.findCar(player);
                  if (car == null) {
                     return;
                  }

                  InCarPanel.Hit hit = InCarPanel.raycast(player);
                  if (hit == null) {
                     return;
                  }

                  InCarPanel.press(player, car, hit);
                  event.setSwingHand(false);
                  event.setCanceled(true);
               } catch (Throwable var4) {
                  if (warnedPress.compareAndSet(false, true)) {
                     MtrPanelMod.LOGGER.warn("[mtr_floor_panel] in-car press failed", var4);
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         try {
            InCarPanel.tick();
         } catch (Throwable var3) {
         }

         if (!done) {
            done = true;
            if (ModList.get().isLoaded("mtr")) {
               try {
                  unbindLiftMenu();
               } catch (Throwable var2) {
                  MtrPanelMod.LOGGER.warn("[mtr_floor_panel] unbind failed", var2);
               }
            }
         }
      }
   }

   private static int shake(String mode) {
      if (InCarPanel.setShakeMode(mode)) {
         say("\u9762\u677f\u6296\u52a8\u6a21\u5f0f \u2192 " + mode + "\uff08\u5df2\u5199\u5165 config/mtr_floor_panel-shake.txt\uff09");
         return 1;
      } else {
         say("\u6ca1\u6709\u8fd9\u4e2a\u6a21\u5f0f\uff1a" + mode + "\uff08\u53ef\u9009 raw / lerp / exp\uff09");
         return 0;
      }
   }

   private static void say(String text) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         player.displayClientMessage(Component.literal("[mtrpanel] " + text), false);
      }
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterClientCommandsEvent event) {
      try {
         event.getDispatcher()
            .register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("mtrpanel")
                     .then(
                        ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                      "shake"
                                                   )
                                                   .executes(context -> {
                                                      say("\u5f53\u524d\u6296\u52a8\u6a21\u5f0f\uff1a" + InCarPanel.shakeModeName());
                                                      return 1;
                                                   }))
                                                .then(Commands.literal("raw").executes(context -> shake("raw"))))
                                             .then(Commands.literal("lerp").executes(context -> shake("lerp"))))
                                          .then(Commands.literal("exp").executes(context -> shake("exp"))))
                                       .then(Commands.literal("ride").executes(context -> shake("ride"))))
                                    .then(
                                       Commands.literal("jit")
                                          .executes(
                                             context -> {
                                                boolean started = InCarPanel.toggleJit();
                                                if (started) {
                                                   say(
                                                      "\u5f00\u59cb\u91c7\u6837\uff1a\u5750\u7740\u7535\u68af\u8dd1\u51e0\u79d2\uff0c\u518d\u6572\u4e00\u6b21 /mtrpanel jit \u51fa\u7ed3\u679c"
                                                   );
                                                } else {
                                                   say(InCarPanel.jitReport());
                                                }

                                                return 1;
                                             }
                                          )
                                    ))
                                 .then(Commands.literal("rtau").then(Commands.argument("ms", DoubleArgumentType.doubleArg(20.0, 2000.0)).executes(context -> {
                                    InCarPanel.setRideTau(DoubleArgumentType.getDouble(context, "ms"));
                                    InCarPanel.setShakeMode("ride");
                                    say("ride \u504f\u79fb\u6536\u655b " + InCarPanel.rideTauMs() + " ms");
                                    return 1;
                                 }))))
                              .then(Commands.literal("tau").then(Commands.argument("ms", DoubleArgumentType.doubleArg(5.0, 500.0)).executes(context -> {
                                 InCarPanel.setShakeTau(DoubleArgumentType.getDouble(context, "ms"));
                                 InCarPanel.setShakeMode("exp");
                                 say("exp \u6536\u655b\u65f6\u95f4\u6539\u6210 " + InCarPanel.shakeTauMs() + " ms");
                                 return 1;
                              }))))
                           .then(Commands.literal("next").executes(context -> {
                              String[] order = new String[]{"ride", "raw", "lerp", "exp"};

                              for (int i = 0; i < order.length; i++) {
                                 if (order[i].equals(InCarPanel.shakeModeName())) {
                                    return shake(order[(i + 1) % order.length]);
                                 }
                              }

                              return shake("raw");
                           }))
                     ))
                  .then(
                     Commands.literal("jit")
                        .executes(
                           context -> {
                              boolean started = InCarPanel.toggleJit();
                              if (started) {
                                 say(
                                    "\u5f00\u59cb\u91c7\u6837\uff1a\u5750\u7740\u7535\u68af\u8dd1\u51e0\u79d2\uff0c\u518d\u6572\u4e00\u6b21 /mtrpanel jit \u51fa\u7ed3\u679c"
                                 );
                              } else {
                                 say(InCarPanel.jitReport());
                              }

                              return 1;
                           }
                        )
                  )
            );
         event.getDispatcher()
            .register(
               (LiteralArgumentBuilder)Commands.literal("mtrpanel")
                  .then(
                     Commands.literal("diag")
                        .executes(
                           context -> {
                              LocalPlayer player = Minecraft.getInstance().player;
                              if (player == null) {
                                 return 0;
                              } else {
                                 try {
                                    Lift lift = MtrBridge.nearestLift(player);
                                    if (lift == null) {
                                       player.displayClientMessage(Component.literal("[mtrpanel] \u9644\u8fd1\u6ca1\u6709\u7535\u68af"), false);
                                       return 0;
                                    } else {
                                       long serverCd = DoorControl.readServerCoolDown(lift.getId());
                                       long clientCd = DoorControl.readCoolDown(lift);
                                       player.displayClientMessage(Component.literal("[mtrpanel] \u7535\u68af id=" + lift.getId()), false);
                                       player.displayClientMessage(
                                          Component.literal(
                                             "[mtrpanel] \u5ba2\u6237\u7aef door=" + String.format("%.2f", lift.getDoorValue()) + " cd=" + clientCd
                                          ),
                                          false
                                       );
                                       player.displayClientMessage(
                                          Component.literal(
                                             "[mtrpanel] \u4e91\u7af9 \u5ef6\u65f6\u5173\u95e8\u5f00\u5173="
                                                + yteFlag("isDoorHoldEnabled", lift.getId())
                                                + " \u4fdd\u6301\u4e2d="
                                                + yteFlag("isClientHoldActive", lift.getId())
                                          ),
                                          false
                                       );
                                       player.displayClientMessage(
                                          Component.literal(
                                             "[mtrpanel] \u670d\u52a1\u7aef "
                                                + (
                                                   serverCd == -9223372036854775808L
                                                      ? "\u627e\u4e0d\u5230\u8fd9\u4efd\u7535\u68af\uff08\u53cd\u5c04\u94fe\u8def\u6ca1\u8d70\u901a\uff09"
                                                      : "cd=" + serverCd
                                                )
                                          ),
                                          false
                                       );
                                       return 1;
                                    }
                                 } catch (Throwable var7) {
                                    player.displayClientMessage(Component.literal("[mtrpanel] \u8bca\u65ad\u5931\u8d25: " + var7), false);
                                    return 0;
                                 }
                              }
                           }
                        )
                  )
            );
      } catch (Throwable var2) {
         MtrPanelMod.LOGGER.warn("[mtr_floor_panel] command registration failed", var2);
      }
   }

   private static String yteFlag(String method, long liftId) {
      try {
         Class<?> stateClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState");
         return String.valueOf(stateClass.getMethod(method, long.class).invoke(null, liftId));
      } catch (Throwable var5) {
         try {
            Class<?> storeClass = Class.forName("top.xfunny.mod.config.YteLiftConfigStore");
            return String.valueOf(storeClass.getMethod(method, long.class).invoke(null, liftId));
         } catch (Throwable var4) {
            return "?";
         }
      }
   }

   private static void unbindLiftMenu() {
      Minecraft minecraft = Minecraft.getInstance();

      for (KeyMapping keyMapping : minecraft.options.keyMappings) {
         if ("key.mtr.lift_menu".equals(keyMapping.getName())) {
            keyMapping.setKey(InputConstants.UNKNOWN);
            KeyMapping.resetMapping();
            MtrPanelMod.LOGGER.info("[mtr_floor_panel] MTR lift menu key unbound ({})", keyMapping.getName());
         }
      }
   }
}
