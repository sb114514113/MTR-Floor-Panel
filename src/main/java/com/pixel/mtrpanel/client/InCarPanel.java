package com.pixel.mtrpanel.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pixel.mtrpanel.ModNetwork;
import com.pixel.mtrpanel.MtrPanelMod;
import com.pixel.mtrpanel.lift.DoorKeeper;
import com.pixel.mtrpanel.PanelLayout;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.mtr.core.data.Lift;
import org.mtr.core.tool.Vector;
import org.mtr.libraries.it.unimi.dsi.fastutil.ints.IntObjectImmutablePair;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectIterator;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectObjectImmutablePair;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mapping.holder.World;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.client.VehicleRidingMovement;
import org.mtr.mod.client.MinecraftClientData.LiftWrapper;
import org.mtr.mod.item.ItemLiftRefresher;

public final class InCarPanel {
   private static final boolean DEBUG_CAR = Boolean.getBoolean("mtrpanel.debugCar");
   private static final double PLATE_W = 0.3;
   private static final double WALL_GAP = 0.2;
   private static final double BASE_Y = 0.78;
   private static final double BOTTOM_MARGIN = 0.05;
   private static final double BTN_D = 0.108;
   private static final double BTN_PITCH = 0.132;
   private static final double COL_PITCH = 0.15;
   private static final double AUX_GAP = 0.017;
   private static final double DISPLAY_H = 0.15;
   private static final double DISPLAY_W = 0.235;
   private static final int PLATE = 12765134;
   private static final int PLATE_EDGE = 8028295;
   private static final int PLATE_LINE = 11844289;
   private static final int BTN_RING = 9738913;
   private static final int BTN_FACE = 3027512;
   private static final int BTN_FACE_LIT = 16755243;
   private static final int BTN_TEXT = 15922681;
   private static final int BTN_TEXT_LIT = 3810048;
   private static final int DISP_BG = 526346;
   private static final int DISP_EDGE = 3487805;
   private static final int DISP_DIGIT = 16726558;
   private static final Map<Long, InCarPanel.Hold> HOLDS = new HashMap<>();
   private static final long HOLD_PUSH_INTERVAL = 100L;
   private static final long HOLD_PUSH_INTERVAL_SLOW = 250L;
   private static final Map<String, double[]> MOTION = new HashMap<>();
   private static final int MODE_RIDE = 3;
   private static final int MODE_MED = 4;
   private static final int MODE_RAW = 0;
   private static final int MODE_LERP = 1;
   private static final int MODE_EXP = 2;
   private static int shakeMode = 0;
   private static double shakeTau = 0.045;
   private static double rideTau = 0.12;
   private static final Map<String, double[][]> TRACK = new HashMap<>();
   private static final Map<String, double[]> TRACK_POS = new HashMap<>();
   private static final Map<String, Long> TRACK_AT = new HashMap<>();
   private static final Map<String, double[]> RIDE_OFF = new HashMap<>();
   private static final Map<String, double[][]> MED = new HashMap<>();
   private static final double MED_DEADBAND = 0.01;
   private static final double MED_STEP = 0.0045;
   private static final Map<String, double[]> LATCH = new HashMap<>();
   private static final Map<String, Long> RIDE_AT = new HashMap<>();
   private static boolean jitOn = false;
   private static int jitFrames = 0;
   private static int jitLiftChanges = 0;
   private static double jitSum = 0.0;
   private static double jitMax = 0.0;
   private static double[] jitLastAnchor = null;
   private static double jitLastYaw = 0.0 / 0.0;
   private static double jitMaxYaw = 0.0;
   private static double jitPxSum = 0.0;
   private static double jitPxMax = 0.0;
   private static double jitCamLagMax = 0.0;
   private static double jitCamLagSum = 0.0;
   private static double[] jitLastRaw = null;

   private InCarPanel() {
   }

   public static InCarPanel.Car findCar(LocalPlayer player) {
      if (DEBUG_CAR) {
         return fakeCar(player);
      } else if (!ModList.get().isLoaded("mtr")) {
         return null;
      } else {
         try {
            MinecraftClientData data = MinecraftClientData.getInstance();
            if (data == null) {
               return null;
            }

            ObjectIterator var2 = data.liftWrapperList.values().iterator();

            while (var2.hasNext()) {
               LiftWrapper wrapper = (LiftWrapper)var2.next();
               Lift lift = wrapper.getLift();
               if (lift != null && !(lift.getWidth() < 1.0) && !(lift.getDepth() < 1.0)) {
                  List<String> labels = new ArrayList<>();
                  lift.iterateFloors(floor -> {
                     String number = floor.getNumber();
                     labels.add(number != null && !number.isEmpty() ? number : String.valueOf(labels.size() + 1));
                  });
                  if (!labels.isEmpty()) {
                     Vector carPos = lift.getPosition((a, b) -> ItemLiftRefresher.findPath(new World(player.level()), a, b));
                     double cx = carPos.x + lift.getOffsetX();
                     double cy = carPos.y + lift.getOffsetY();
                     double cz = carPos.z + lift.getOffsetZ();
                     float yawDeg = (float)Math.toDegrees(-1.5707963267948966 - lift.getAngle().angleRadians);
                     if (inside(player, cx, cy, cz, yawDeg, lift.getWidth(), lift.getDepth(), lift.getHeight())) {
                        int currentIndex = -1;

                        try {
                           currentIndex = lift.getFloorIndex(lift.getCurrentFloor().getPosition());
                        } catch (Throwable var16) {
                        }

                        return new InCarPanel.Car(lift, cx, cy, cz, yawDeg, lift.getWidth(), lift.getDepth(), lift.getHeight(), labels, currentIndex);
                     }
                  }
               }
            }
         } catch (Throwable var17) {
            MtrPanelMod.LOGGER.debug("[mtr_floor_panel] in-car resolve failed: {}", var17.toString());
         }

         return null;
      }
   }

   private static boolean inside(LocalPlayer player, double cx, double cy, double cz, float yawDeg, double width, double depth, double height) {
      double[] local = toLocal(player.getX(), player.getZ(), cx, cz, yawDeg);
      return Math.abs(local[0]) <= width / 2.0 + 0.5
         && Math.abs(local[1]) <= depth / 2.0 + 0.5
         && player.getY() >= cy - 3.0
         && player.getY() <= cy + height + 2.0;
   }

   private static InCarPanel.Car fakeCar(LocalPlayer player) {
      double t = (double)System.currentTimeMillis() / 1000.0;
      double bob = Double.parseDouble(System.getProperty("mtrpanel.bob", "0.10"));
      int floors = Integer.parseInt(System.getProperty("mtrpanel.floors", "8"));
      List<String> labels = new ArrayList<>();

      for (int i = 1; i <= floors; i++) {
         labels.add(String.valueOf(i));
      }

      return new InCarPanel.Car(null, 112.0, 37.0 + Math.sin(t * 1.4) * bob, 110.0, 0.0F, 2.6, 2.6, 2.9, labels, Math.min(floors - 1, 4));
   }

   public static double[] toLocal(double wx, double wz, double cx, double cz, float yawDeg) {
      double yaw = Math.toRadians((double)yawDeg);
      double dx = wx - cx;
      double dz = wz - cz;
      return new double[]{Math.cos(yaw) * dx - Math.sin(yaw) * dz, Math.sin(yaw) * dx + Math.cos(yaw) * dz};
   }

   public static double[] toWorld(double lx, double lz, double cx, double cz, float yawDeg) {
      double yaw = Math.toRadians((double)yawDeg);
      return new double[]{cx + Math.cos(yaw) * lx + Math.sin(yaw) * lz, cz - Math.sin(yaw) * lx + Math.cos(yaw) * lz};
   }

   public static List<InCarPanel.Geometry> geometries(InCarPanel.Car car) {
      List<PanelPrefs.Panel> panels = PanelPrefs.get(key(car));
      List<InCarPanel.Geometry> result = new ArrayList<>();

      for (PanelPrefs.Panel panel : panels) {
         result.add(geometry(car, panel));
      }

      return result;
   }

   private static InCarPanel.Geometry geometry(InCarPanel.Car car, PanelPrefs.Panel cfg) {
      int total = countOf(car, cfg);
      int columns = PanelLayout.columns(total);
      int rows = PanelLayout.rowsPerColumn(total, columns);
      if (rows <= 0) {
         return new InCarPanel.Geometry(1.0, 0.0, 0.0, 0.0, 0.0, List.of(), new double[]{0.0, 0.0, 0.0, 0.0}, 0.78, 0.0, cfg);
      } else {
         double s = cfg.scale;
         double gap = cfg.gapCm / 100.0;
         boolean rotated = cfg.mount == 2 || cfg.mount == 3;
         double sign = cfg.mount == 1 || cfg.mount == 3 ? -1.0 : 1.0;
         double spin = rotated ? 90.0 : 0.0;
         double planeW = rotated ? car.depth() : car.width();
         double planeD = rotated ? car.width() : car.depth();
         double wallX = sign * (planeW / 2.0 - gap);
         double columnPitch = (columns <= 1 ? 0.132 : 0.15) * s;
         double btnWidth = 0.108 * s;
         double plateW = columns <= 1 ? 0.3 * s : (double)columns * columnPitch + 0.16 * s;
         double maxPlateW = Math.max(0.3, planeD - 0.06);
         if (plateW > maxPlateW) {
            double f = Math.max(0.45, (maxPlateW - 0.1) / ((double)columns * columnPitch));
            columnPitch *= f;
            btnWidth *= f;
            plateW = (double)columns * columnPitch + 0.1;
         }

         double depthHalf = planeD / 2.0;
         double z0 = depthHalf - 0.95 * s - cfg.offZ;
         z0 = Math.max(z0, -depthHalf + 0.03);
         if (z0 + plateW > depthHalf - 0.03) {
            z0 = depthHalf - 0.03 - plateW;
         }

         double baseY = Math.max(0.0, 0.78 + cfg.offY);
         double auxTop = 0.05 * s;
         double auxBottom = auxTop + 0.108 * s;
         double auxSecondTop = auxBottom + 0.017 * s;
         double auxSecondBottom = auxSecondTop + 0.108 * s;
         double colV0 = auxSecondBottom + 0.017 * s + 0.012 * s;
         double dispV0 = colV0 + (double)rows * 0.132 * s + 0.04 * s;
         double plateH = dispV0 + 0.15 * s + 0.035 * s;
         double maxH = Math.max(0.8, car.height() - baseY - 0.1);
         double k = plateH > maxH ? maxH / plateH : 1.0;
         double d = 0.108 * s;
         List<InCarPanel.Btn> buttons = new ArrayList<>();
         double c = plateW / 2.0;
         double off = d / 2.0 + 0.008 * s;
         buttons.add(new InCarPanel.Btn(InCarPanel.Kind.OPEN, -1, c - off - d / 2.0, c - off + d / 2.0, auxTop * k, auxBottom * k));
         buttons.add(new InCarPanel.Btn(InCarPanel.Kind.CLOSE, -1, c + off - d / 2.0, c + off + d / 2.0, auxTop * k, auxBottom * k));
         buttons.add(new InCarPanel.Btn(InCarPanel.Kind.HOLD, -1, c - off - d / 2.0, c - off + d / 2.0, auxSecondTop * k, auxSecondBottom * k));
         buttons.add(new InCarPanel.Btn(InCarPanel.Kind.ALARM, -1, c + off - d / 2.0, c + off + d / 2.0, auxSecondTop * k, auxSecondBottom * k));
         double gridW = (double)columns * columnPitch;
         double gx0 = (plateW - gridW) / 2.0 + (columnPitch - btnWidth) / 2.0;

         for (int floorIndex = 0; floorIndex < total; floorIndex++) {
            int col = PanelLayout.floorToColumn(floorIndex, rows);
            int fromBottom = PanelLayout.floorToRowFromBottom(floorIndex, rows);
            double u0 = gx0 + (double)col * columnPitch;
            double u1 = u0 + btnWidth;
            double v0 = (colV0 + (double)fromBottom * 0.132 * s) * k;
            double v1 = v0 + d * k;
            buttons.add(new InCarPanel.Btn(InCarPanel.Kind.FLOOR, floorIndex, u0, u1, v0, v1));
         }

         double dispW = Math.min(0.26 * s, plateW - 0.06 * s);
         double[] display = new double[]{c - dispW / 2.0, c + dispW / 2.0, dispV0 * k, (dispV0 + 0.15 * s) * k};
         return new InCarPanel.Geometry(sign, wallX, z0, plateH * k, plateW, buttons, display, baseY, spin, cfg);
      }
   }

   public static int countOf(InCarPanel.Car car, PanelPrefs.Panel cfg) {
      return cfg != null && cfg.buttons != null ? cfg.buttons.size() : car.labels().size();
   }

   public static int floorOf(PanelPrefs.Panel cfg, int slot) {
      return cfg != null && cfg.buttons != null && slot >= 0 && slot < cfg.buttons.size() ? cfg.buttons.get(slot).floor : slot;
   }

   public static String labelOf(InCarPanel.Car car, PanelPrefs.Panel cfg, int slot) {
      if (cfg != null && cfg.buttons != null && slot >= 0 && slot < cfg.buttons.size()) {
         return cfg.buttons.get(slot).label;
      } else {
         return slot >= 0 && slot < car.labels().size() ? car.labels().get(slot) : "?";
      }
   }

   private static String key(InCarPanel.Car car) {
      return car.lift() == null ? "debug" : String.valueOf(car.lift().getId());
   }

   private static java.lang.reflect.Field SPEED_FIELD;
   private static boolean SPEED_RESOLVED;
   private static final Map<Long, double[]> RUN = new HashMap<>();

   // 电梯是否在运行：MTR 轿厢有 speed 字段（LiftSchema，protected double），|speed| > 0 就是在跑；
   // 取不到时退回"最近 500ms 内轿厢位置变过"的判断。
   public static boolean isLiftRunning(Lift lift) {
      if (lift == null) {
         return false;
      }

      try {
         if (!SPEED_RESOLVED) {
            SPEED_RESOLVED = true;

            for (Class<?> type = lift.getClass(); type != null && SPEED_FIELD == null; type = type.getSuperclass()) {
               try {
                  java.lang.reflect.Field field = type.getDeclaredField("speed");
                  field.setAccessible(true);
                  SPEED_FIELD = field;
               } catch (NoSuchFieldException ignored) {
               }
            }
         }

         if (SPEED_FIELD != null && Math.abs(SPEED_FIELD.getDouble(lift)) > 5.0E-4) {
            return true;
         }
      } catch (Throwable ignored) {
      }

      double[] mark = RUN.get(lift.getId());
      return mark != null && (double)System.currentTimeMillis() - mark[1] < 500.0;
   }

   private static final Map<Long, double[]> DOOR = new HashMap<>();
   private static final Map<Long, InCarPanel.FloorQueue> FLOOR_QUEUE = new HashMap<>();
   // 抢在起步前重开门的补写：短时间内每 tick 再写一次服务端冷却，确保赢下和 Lift#tick 的竞速
   private static final Map<Long, long[]> REPUSH = new HashMap<>();
   // 楼层键点击记录 {楼层下标, 时间}：照 YTE 选层界面，选中状态下 400ms 内连点两次 = 取消该层
   private static final Map<Long, long[]> LAST_FLOOR_CLICK = new HashMap<>();

   // 门没关严时按的楼层先进这里，等门自己关完（门值回到 0）再真正下发，期间按键照样亮
   private static void enqueueFloor(Lift lift, int floor) {
      if (lift != null) {
         InCarPanel.FloorQueue queue = FLOOR_QUEUE.computeIfAbsent(lift.getId(), id -> new InCarPanel.FloorQueue(lift));
         if (!queue.floors.contains(floor)) {
            queue.floors.add(floor);
         }

         queue.at = System.currentTimeMillis();
      }
   }

   private static boolean isQueuedFloor(Lift lift, int floor) {
      if (lift == null) {
         return false;
      }

      InCarPanel.FloorQueue queue = FLOOR_QUEUE.get(lift.getId());
      return queue != null && queue.floors.contains(floor);
   }

   private static void flushFloorQueue() {
      if (!FLOOR_QUEUE.isEmpty()) {
         Iterator<Entry<Long, InCarPanel.FloorQueue>> iterator = FLOOR_QUEUE.entrySet().iterator();
         while (iterator.hasNext()) {
            InCarPanel.FloorQueue queue = iterator.next().getValue();
            if (queue.lift == null || isLiftRunning(queue.lift)) {
               iterator.remove();
            } else {
               long serverCd = DoorControl.readServerCoolDown(queue.lift.getId());
               boolean closed = serverCd != -9223372036854775808L ? serverCd <= 500L : queue.lift.getDoorValue() <= 0.02F;
               if (closed) {
                  for (int floor : queue.floors) {
                     LiftSelectionPort.press(queue.lift, floor);
                  }

                  iterator.remove();
               }
            }
         }
      }
   }
   // 记录门值，以及"门刚好完全关上"的时刻：MTR 的门值 1.0 = 全开、0.0 = 全关
   private static void trackDoor(InCarPanel.Car car) {
      if (car != null && car.lift() != null) {
         long id = car.lift().getId();
         double value = (double)car.lift().getDoorValue();
         double now = (double)System.currentTimeMillis();
         double[] mark = DOOR.get(id);
         if (mark == null) {
            DOOR.put(id, new double[]{value, value <= 0.02 ? now : 0.0});
         } else {
            if (value <= 0.02 && mark[0] > 0.02) {
               mark[1] = now;
            } else if (value > 0.02) {
               mark[1] = 0.0;
            }

            mark[0] = value;
         }
      }
   }

   // 门是否"刚刚"完全关上（1 秒以内）：真实的电梯这时候也不吃开门键
   public static boolean isDoorJustClosed(Lift lift) {
      if (lift == null) {
         return false;
      }

      double[] mark = DOOR.get(lift.getId());
      return mark != null && mark[1] > 0.0 && (double)System.currentTimeMillis() - mark[1] < 1000.0;
   }

   // 轿厢最近 windowMs 内有没有动过（速度、Y 变化都算）
   private static boolean movedRecently(Lift lift, long windowMs) {
      if (lift == null) {
         return false;
      } else if (isLiftRunning(lift)) {
         return true;
      } else {
         double[] mark = RUN.get(lift.getId());
         return mark != null && System.currentTimeMillis() - (long)mark[1] < windowMs;
      }
   }

   private static void trackRun(InCarPanel.Car car) {
      if (car != null && car.lift() != null) {
         long id = car.lift().getId();
         double[] mark = RUN.get(id);
         double now = (double)System.currentTimeMillis();
         if (mark == null) {
            RUN.put(id, new double[]{car.cy(), now});
         } else if (Math.abs(mark[0] - car.cy()) > 1.0E-3) {
            mark[0] = car.cy();
            mark[1] = now;
         }
      }
   }

   private static boolean isFloorLit(InCarPanel.Car car, int floorIndex) {
      Lift lift = car.lift();
      return lift != null && LiftSelectionPort.isPressed(lift, floorIndex);
   }

   private static boolean doorLit(InCarPanel.Car car, InCarPanel.Kind kind) {
      Lift lift = car.lift();
      if (lift == null) {
         return false;
      } else if (MixinBridge.isActive()) {
         DoorQueue.Op op = opOf(kind);
         int code = op == null ? DoorKeeper.CLOSE : switch (op) {
            case OPEN -> DoorKeeper.OPEN;
            case CLOSE -> DoorKeeper.CLOSE;
            case HOLD -> DoorKeeper.HOLD_OPEN;
         };
         return DoorKeeper.isLit(lift.getId(), code) || (code == DoorKeeper.HOLD_OPEN && DoorKeeper.isHoldActive(lift.getId()));
      } else if (!YteBridge.isAvailable()) {
         return DoorQueue.isPending(lift.getId(), opOf(kind));
      } else {
         return switch (kind) {
            case OPEN -> YteBridge.isLit(lift.getId(), YteBridge.Cmd.OPEN);
            case CLOSE -> YteBridge.isLit(lift.getId(), YteBridge.Cmd.CLOSE);
            case HOLD -> HOLDS.containsKey(lift.getId()) || YteBridge.isHoldActive(lift.getId()) || YteBridge.isLit(lift.getId(), YteBridge.Cmd.HOLD);
            default -> false;
         };
      }
   }

   public static void tick() {
      long now = System.currentTimeMillis();
      DoorQueue.tick(now);
      YteBridge.tick(now);
      // 门与长开门全部由 Lift#tick 里的注入执行，这里不再做任何本地门泵
   }

   private static void serviceRepush(long now) {
      if (!REPUSH.isEmpty() && !YteBridge.isAvailable() && !MixinBridge.isActive()) {
         Iterator<Entry<Long, long[]>> iterator = REPUSH.entrySet().iterator();

         while (iterator.hasNext()) {
            Entry<Long, long[]> entry = iterator.next();
            if (now > entry.getValue()[1]) {
               iterator.remove();
            } else {
               DoorControl.push(entry.getKey(), entry.getValue()[0]);
            }
         }
      }
   }

   private static void serviceHolds(long now) {
      if (!HOLDS.isEmpty() && !YteBridge.isAvailable() && !MixinBridge.isActive()) {
         Iterator<Entry<Long, InCarPanel.Hold>> iterator = HOLDS.entrySet().iterator();

         while (iterator.hasNext()) {
            InCarPanel.Hold hold = iterator.next().getValue();
            Lift lift = hold.lift;
            if (lift == null) {
               iterator.remove();
            } else if (isLiftRunning(lift)) {
               // 电梯在运行：不推开门指令，避免半路开门走梯
            } else {
               long serverCd = DoorControl.readServerCoolDown(lift.getId());
               long cd = serverCd == -9223372036854775808L ? DoorControl.readCoolDown(lift) : serverCd;
               if (cd != -9223372036854775808L) {
                  if (cd <= 500L) {
                     if (now >= hold.nextPush) {
                        DoorControl.push(lift.getId(), 5700L);
                        hold.nextPush = now + 100L;
                     }
                  } else if (cd <= 4100L && cd > 500L) {
                     if (cd <= 2100L) {
                        if (now >= hold.nextPush) {
                           long target = 6200L - cd;
                           DoorControl.push(lift.getId(), target);
                           hold.nextPush = now + 100L;
                        }
                     } else if (now >= hold.nextPush) {
                        DoorControl.push(lift.getId(), 3900L);
                        hold.nextPush = now + 250L;
                     }
                  }
               }
            }
         }
      }
   }

   private static int direction(InCarPanel.Car car) {
      String k = key(car);
      long now = System.currentTimeMillis();
      double[] memo = MOTION.get(k);
      if (memo == null) {
         MOTION.put(k, new double[]{car.cy(), 0.0, 0.0});
         return 0;
      } else {
         double dy = car.cy() - memo[0];
         memo[0] = car.cy();
         if (Math.abs(dy) > 8.0E-4) {
            memo[1] = Math.signum(dy);
            memo[2] = (double)now;
         }

         return now - (long)memo[2] < 1200L ? (int)memo[1] : 0;
      }
   }

   public static String shakeModeName() {
      return shakeMode == 3 ? "ride" : (shakeMode == 4 ? "med" : (shakeMode == 1 ? "lerp" : (shakeMode == 2 ? "exp" : "raw")));
   }

   public static boolean setShakeMode(String name) {
      String var1 = name.toLowerCase(Locale.ROOT);
      switch (var1) {
         case "ride":
         case "3":
            shakeMode = 3;
            break;
         case "raw":
         case "0":
            shakeMode = 0;
            break;
         case "lerp":
         case "1":
            shakeMode = 1;
            break;
         case "exp":
         case "2":
            shakeMode = 2;
            break;
         case "med":
         case "4":
            shakeMode = 4;
            break;
         default:
            return false;
      }

      TRACK.clear();
      TRACK_POS.clear();
      TRACK_AT.clear();
      RIDE_OFF.clear();
      MED.clear();
      LATCH.clear();
      RIDE_AT.clear();
      saveShake();
      return true;
   }

   public static void setShakeTau(double ms) {
      shakeTau = Math.max(0.005, ms / 1000.0);
      saveShake();
   }

   public static double shakeTauMs() {
      return shakeTau * 1000.0;
   }

   public static void setRideTau(double ms) {
      rideTau = Math.max(0.05, ms / 1000.0);
      saveShake();
   }

   public static double rideTauMs() {
      return rideTau * 1000.0;
   }

   private static Path shakeFile() {
      return FMLPaths.CONFIGDIR.get().resolve("mtr_floor_panel-shake.txt");
   }

   public static void loadShake() {
      try {
         Path file = shakeFile();
         if (!Files.exists(file)) {
            return;
         }

         for (String line : Files.readAllLines(file)) {
            String[] kv = line.split("=", 2);
            if (kv.length == 2) {
               String var4 = kv[0].trim();
               switch (var4) {
                  case "mode":
                     setShakeMode(kv[1].trim());
                     break;
                  case "tau":
                     try {
                        shakeTau = Math.max(0.005, Double.parseDouble(kv[1].trim()) / 1000.0);
                     } catch (NumberFormatException var8) {
                     }
                     break;
                  case "ride":
                     try {
                        rideTau = Math.max(0.05, Double.parseDouble(kv[1].trim()) / 1000.0);
                     } catch (NumberFormatException var7) {
                     }
               }
            }
         }
      } catch (Throwable var9) {
      }
   }

   private static void saveShake() {
      try {
         Files.createDirectories(shakeFile().getParent());
         Files.write(
            shakeFile(),
            List.of(
               "mode=" + shakeModeName(),
               "tau=" + String.format(Locale.ROOT, "%.1f", shakeTau * 1000.0),
               "ride=" + String.format(Locale.ROOT, "%.1f", rideTau * 1000.0)
            )
         );
      } catch (Throwable var1) {
      }
   }

   private static double mid(double a, double b, double c) {
      return Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
   }

   private static InCarPanel.Car smooth(InCarPanel.Car car, float partialTick, Vec3 camera) {
      if (car == null) {
         return null;
      } else {
         String k = key(car);
         double[] now = new double[]{car.cx(), car.cy(), car.cz()};
         if (shakeMode == 4) {
            double[] t = new double[]{car.cx() - camera.x, car.cy() - camera.y, car.cz() - camera.z};
            double[][] h = MED.get(k);
            if (h == null) {
               h = new double[5][3];

               for (double[] row : h) {
                  System.arraycopy(t, 0, row, 0, 3);
               }

               MED.put(k, h);
               return car;
            } else {
               for (int i = 0; i < 4; i++) {
                  System.arraycopy(h[i + 1], 0, h[i], 0, 3);
               }

               System.arraycopy(t, 0, h[4], 0, 3);
               double[][] col = new double[3][5];

               for (int a = 0; a < 5; a++) {
                  for (int b = 0; b < 3; b++) {
                     col[b][a] = h[a][b];
                  }
               }

               double[] m = new double[3];

               for (int b = 0; b < 3; b++) {
                  Arrays.sort(col[b]);
                  m[b] = col[b][2];
               }

               double[] latch = LATCH.get(k);
               if (latch == null) {
                  LATCH.put(k, (double[])m.clone());
               } else {
                  for (int i = 0; i < 3; i++) {
                     double dd = m[i] - latch[i];
                     double ad = Math.abs(dd);
                     if (ad > 0.01) {
                        latch[i] += Math.signum(dd) * 0.0045;
                     }
                  }
               }

               double[] l = LATCH.get(k);
               return new InCarPanel.Car(
                  car.lift(),
                  camera.x + l[0],
                  camera.y + l[1],
                  camera.z + l[2],
                  car.yawDeg(),
                  car.width(),
                  car.depth(),
                  car.height(),
                  car.labels(),
                  car.currentIndex()
               );
            }
         } else if (shakeMode == 3) {
            double[] target = new double[]{car.cx() - camera.x, car.cy() - camera.y, car.cz() - camera.z};
            long at = System.nanoTime();
            Long prevAt = RIDE_AT.get(k);
            double dt = prevAt == null ? 0.0 : Math.min(0.1, Math.max(0.0, (double)(at - prevAt) / 1.0E9));
            RIDE_AT.put(k, at);
            double[] off = RIDE_OFF.get(k);
            if (off == null) {
               RIDE_OFF.put(k, (double[])target.clone());
               return car;
            } else {
               double err = Math.max(Math.abs(off[0] - target[0]), Math.max(Math.abs(off[1] - target[1]), Math.abs(off[2] - target[2])));
               if (err > 0.25) {
                  RIDE_OFF.put(k, (double[])target.clone());
                  return car;
               } else {
                  float f = (float)(1.0 - Math.exp(-dt / rideTau));

                  for (int ix = 0; ix < 3; ix++) {
                     off[ix] += (target[ix] - off[ix]) * (double)f;
                  }

                  return new InCarPanel.Car(
                     car.lift(),
                     camera.x + off[0],
                     camera.y + off[1],
                     camera.z + off[2],
                     car.yawDeg(),
                     car.width(),
                     car.depth(),
                     car.height(),
                     car.labels(),
                     car.currentIndex()
                  );
               }
            }
         } else if (shakeMode == 0) {
            return car;
         } else if (shakeMode == 1) {
            double[][] track = TRACK.get(k);
            if (track == null || Math.abs(track[1][0] - now[0]) + Math.abs(track[1][1] - now[1]) + Math.abs(track[1][2] - now[2]) > 1.2) {
               track = new double[][]{(double[])now.clone(), (double[])now.clone()};
               TRACK.put(k, track);
            } else if (Math.abs(track[1][0] - now[0]) + Math.abs(track[1][1] - now[1]) + Math.abs(track[1][2] - now[2]) > 1.0E-6) {
               track[0] = track[1];
               track[1] = (double[])now.clone();
            }

            float f = Math.max(0.0F, Math.min(1.0F, partialTick));
            return new InCarPanel.Car(
               car.lift(),
               track[0][0] + (track[1][0] - track[0][0]) * (double)f,
               track[0][1] + (track[1][1] - track[0][1]) * (double)f,
               track[0][2] + (track[1][2] - track[0][2]) * (double)f,
               car.yawDeg(),
               car.width(),
               car.depth(),
               car.height(),
               car.labels(),
               car.currentIndex()
            );
         } else {
            double[] last = TRACK_POS.get(k);
            long at = System.nanoTime();
            Long prevAt = TRACK_AT.get(k);
            double dt = prevAt == null ? 0.0 : Math.min(0.05, Math.max(0.0, (double)(at - prevAt) / 1.0E9));
            TRACK_AT.put(k, at);
            if (last == null) {
               TRACK_POS.put(k, (double[])now.clone());
               return car;
            } else {
               double err = Math.max(Math.abs(last[0] - now[0]), Math.max(Math.abs(last[1] - now[1]), Math.abs(last[2] - now[2])));
               if (err > 0.12) {
                  TRACK_POS.put(k, (double[])now.clone());
                  return car;
               } else {
                  float f = (float)(1.0 - Math.exp(-dt / shakeTau));

                  for (int ix = 0; ix < 3; ix++) {
                     last[ix] += (now[ix] - last[ix]) * (double)f;
                  }

                  return new InCarPanel.Car(
                     car.lift(), last[0], last[1], last[2], car.yawDeg(), car.width(), car.depth(), car.height(), car.labels(), car.currentIndex()
                  );
               }
            }
         }
      }
   }

   public static boolean toggleJit() {
      if (!jitOn) {
         jitOn = true;
         jitFrames = 0;
         jitLiftChanges = 0;
         jitSum = 0.0;
         jitMax = 0.0;
         jitLastAnchor = null;
         jitLastRaw = null;
         jitLastYaw = 0.0 / 0.0;
         jitMaxYaw = 0.0;
         jitPxSum = 0.0;
         jitPxMax = 0.0;
         jitCamLagMax = 0.0;
         jitCamLagSum = 0.0;
         return true;
      } else {
         jitOn = false;
         return false;
      }
   }

   public static String jitReport() {
      if (jitFrames <= 1) {
         return "\u6ca1\u91c7\u5230\u5e27\uff08\u7ad9\u8fdb\u8f7f\u53a2\u518d\u6572\u4e00\u6b21\uff09";
      } else {
         double mean = jitSum / (double)jitFrames;
         return String.format(
            Locale.ROOT,
            "\u5e27\u6570 %d\uff0c\u8f7f\u53a2\u4f4d\u79fb %d \u6b21\uff0c\u5c4f\u5e55 %.2f \u50cf\u7d20/\u5e27\uff08\u5cf0\u503c %.1f\uff09\uff0c\u76f8\u673a\u843d\u540e\u73a9\u5bb6 \u5e73\u5747 %.3f \u683c\uff08\u5cf0\u503c %.3f\uff09\uff0c\u89d2\u5ea6 %.3f \u5ea6",
            jitFrames,
            jitLiftChanges,
            jitPxSum / (double)jitFrames,
            jitPxMax,
            jitCamLagSum / (double)Math.max(1, jitFrames),
            jitCamLagMax,
            jitMaxYaw
         );
      }
   }

   private static double[] rideOffset(InCarPanel.Car car) {
      try {
         Object pair = VehicleRidingMovement.getRidingVehicleCarNumberAndOffset(car.lift().getId());
         if (pair == null) {
            return null;
         } else {
            Object inner = ((IntObjectImmutablePair)pair).right();
            Vector3d off = (Vector3d)((ObjectObjectImmutablePair)inner).left();
            Vector v = new Vector(-off.getXMapped(), -off.getYMapped(), -off.getZMapped()).rotateX(0.0).rotateY(Math.toRadians((double)car.yawDeg()));
            return new double[]{v.x, v.y, v.z};
         }
      } catch (Throwable var5) {
         return null;
      }
   }

   private static double snapPixels(Vec3 camera, double cx, double cy, double cz) {
      Minecraft mc = Minecraft.getInstance();
      double dx = cx - camera.x;
      double dy = cy - camera.y;
      double dz = cz - camera.z;
      double dist = Math.max(0.2, Math.sqrt(dx * dx + dy * dy + dz * dz));
      double fov = (double)((Integer)mc.options.fov().get()).intValue();
      double h = (double)Math.max(240, mc.getWindow().getHeight());
      double px = 2.0 * dist * Math.tan(Math.toRadians(fov) / 2.0) / h;
      return Math.max(1.0E-5, px * 0.5);
   }

   private static double snapTo(double v, double grid) {
      return (double)Math.round(v / grid) * grid;
   }

   public static void render(PoseStack pose, Vec3 camera, float partialTick) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         InCarPanel.Car rawCar = findCar(player);
         InCarPanel.Car car = smooth(rawCar, partialTick, camera);
         if (car != null) {
            trackRun(car);
            trackDoor(car);
            double grid = snapPixels(camera, car.cx(), car.cy(), car.cz());
            // 垂直：跟轿厢壁同源（玩家当前位置 + 眼睛高度），只杀上下抖。
            double sy = car.cy() - (player.getY() + (double)player.getEyeHeight());
            // 水平：钉在世界坐标上，人走动人也不滑，只有相机这点滞后。
            double sx = snapTo(car.cx() - camera.x, grid);
            double sz = snapTo(car.cz() - camera.z, grid);
            if (jitOn && rawCar != null) {
               double[] raw = new double[]{rawCar.cx(), rawCar.cy(), rawCar.cz()};
               if (jitLastRaw != null && Math.abs(jitLastRaw[0] - raw[0]) + Math.abs(jitLastRaw[1] - raw[1]) + Math.abs(jitLastRaw[2] - raw[2]) > 1.0E-7) {
                  jitLiftChanges++;
               }

               jitLastRaw = raw;
               double[] anchorNow = new double[]{sx, sy, sz};
               double yawNow = (double)rawCar.yawDeg();
               if (!Double.isNaN(jitLastYaw)) {
                  jitMaxYaw = Math.max(jitMaxYaw, Math.abs(yawNow - jitLastYaw));
               }

               jitLastYaw = yawNow;
               if (jitLastAnchor != null) {
                  double d = Math.abs(jitLastAnchor[0] - anchorNow[0]) + Math.abs(jitLastAnchor[1] - anchorNow[1]) + Math.abs(jitLastAnchor[2] - anchorNow[2]);
                  jitFrames++;
                  jitSum += d;
                  jitMax = Math.max(jitMax, d);
                  double dist = Math.max(
                     0.2,
                     Math.sqrt(
                        (car.cx() - camera.x) * (car.cx() - camera.x)
                           + (car.cy() - camera.y) * (car.cy() - camera.y)
                           + (car.cz() - camera.z) * (car.cz() - camera.z)
                     )
                  );
                  double pxPerBlock = (double)Math.max(240, Minecraft.getInstance().getWindow().getHeight())
                     / (2.0 * Math.tan(Math.toRadians((double)((Integer)Minecraft.getInstance().options.fov().get()).intValue()) / 2.0) * dist);
                  double px = d * pxPerBlock;
                  jitPxSum += px;
                  jitPxMax = Math.max(jitPxMax, px);
                  LocalPlayer pl = Minecraft.getInstance().player;
                  if (pl != null) {
                     double lag = Math.sqrt(
                        (pl.getEyePosition().x - camera.x) * (pl.getEyePosition().x - camera.x)
                           + (pl.getEyePosition().y - camera.y) * (pl.getEyePosition().y - camera.y)
                           + (pl.getEyePosition().z - camera.z) * (pl.getEyePosition().z - camera.z)
                     );
                     jitCamLagSum += lag;
                     jitCamLagMax = Math.max(jitCamLagMax, lag);
                  }
               }

               jitLastAnchor = anchorNow;
            }

            List<InCarPanel.Geometry> geos = geometries(car);
            if (!geos.isEmpty()) {
               ActionBar.hideLiftHint();
               int dir = direction(car);
               String shownText = displayText(car);
               MultiBufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
               VertexConsumer quads = buffers.getBuffer(RenderType.debugQuads());

               for (InCarPanel.Geometry geo : geos) {
                  if (!(geo.height() <= 0.0)) {
                     pose.pushPose();
                     pose.translate(sx, sy, sz);
                     pose.mulPose(Axis.YP.rotationDegrees(car.yawDeg() + (float)geo.spin()));
                     pose.translate(0.0, geo.baseY(), 0.0);
                     quad(pose, quads, geo, 0.0, 0.0, geo.plateWidth(), geo.height(), 12765134, 255, 0.0);
                     frame(pose, quads, geo, 0.0, 0.0, geo.plateWidth(), geo.height(), 0.008, 8028295, 0.0022);
                     double[] d = geo.display();
                     quad(pose, quads, geo, d[0], d[2], d[1] - d[0], d[3] - d[2], 526346, 255, 0.003);
                     frame(pose, quads, geo, d[0], d[2], d[1] - d[0], d[3] - d[2], 0.008, 3487805, 0.0038);
                     drawDisplay(pose, quads, geo, d, shownText, car, dir);

                     for (InCarPanel.Btn btn : geo.buttons()) {
                        boolean isLit = btn.kind() == InCarPanel.Kind.FLOOR ? isFloorLit(car, floorOf(geo.cfg(), btn.floorIndex())) : doorLit(car, btn.kind());
                        double cx = (btn.u0() + btn.u1()) / 2.0;
                        double cy = (btn.v0() + btn.v1()) / 2.0;
                        double side = btn.u1() - btn.u0();
                        octagon(pose, quads, geo, cx, cy, side, side * 0.28, 0.0, 9738913, 255, 0.0045);
                        octagon(pose, quads, geo, cx, cy, side - 0.012, side * 0.26, 0.003, isLit ? 16755243 : 3027512, 255, 0.0062);
                        int ink = isLit ? 3810048 : 15922681;
                        if (btn.kind() != InCarPanel.Kind.FLOOR) {
                           icon(pose, quads, geo, btn.kind(), cx, cy, ink);
                        }
                     }

                     pose.popPose();
                  }
               }

               if (buffers instanceof BufferSource bufferSource) {
                  bufferSource.endBatch(RenderType.debugQuads());
               }

               for (InCarPanel.Geometry geox : geos) {
                  if (!(geox.height() <= 0.0)) {
                     pose.pushPose();
                     pose.translate(sx, sy, sz);
                     pose.mulPose(Axis.YP.rotationDegrees(car.yawDeg() + (float)geox.spin()));
                     pose.translate(0.0, geox.baseY(), 0.0);

                     for (InCarPanel.Btn btnx : geox.buttons()) {
                        if (btnx.kind() == InCarPanel.Kind.FLOOR) {
                           boolean isLit = isFloorLit(car, floorOf(geox.cfg(), btnx.floorIndex()));
                           String label = labelOf(car, geox.cfg(), btnx.floorIndex());
                           String ink = label != null && !label.isEmpty() ? label : String.valueOf(floorOf(geox.cfg(), btnx.floorIndex()) + 1);
                           drawText(
                              pose,
                              buffers,
                              geox,
                              (btnx.u0() + btnx.u1()) / 2.0,
                              (btnx.v0() + btnx.v1()) / 2.0,
                              ink,
                              isLit ? 3810048 : 15922681,
                              (btnx.v1() - btnx.v0()) * 0.46,
                              (btnx.u1() - btnx.u0()) * 0.84
                           );
                        }
                     }

                     double[] d = geox.display();
                     if (shownText != null) {
                        drawText(pose, buffers, geox, (d[0] + d[1]) / 2.0, (d[2] + d[3]) / 2.0, shownText, 16726558, 0.058, (d[1] - d[0]) * 0.86);
                     }

                     pose.popPose();
                  }
               }
            }
         }
      }
   }

   private static String displayText(InCarPanel.Car car) {
      int index = car.currentIndex();
      String text = index >= 0 && index < car.labels().size() ? car.labels().get(index) : "--";
      return text.length() <= 3 && !text.isEmpty() && text.chars().allMatch(Character::isDigit) ? null : text;
   }

   private static void drawDisplay(PoseStack pose, VertexConsumer quads, InCarPanel.Geometry geo, double[] d, String shownText, InCarPanel.Car car, int dir) {
      double cx = (d[0] + d[1]) / 2.0;
      double cy = (d[2] + d[3]) / 2.0;
      if (dir != 0) {
         double s = (d[3] - d[2]) * 0.16;
         double x = d[0] + 0.038;
         double y = cy + (dir > 0 ? -0.004 : 0.004);
         arrowVertical(pose, quads, geo, x, y, dir, s, 16726558, 0.0048);
      }

      if (shownText == null) {
         int index = car.currentIndex();
         String text = index >= 0 && index < car.labels().size() ? car.labels().get(index) : "--";
         double h = (d[3] - d[2]) * 0.56;
         double w = h * 0.58;
         double t = h * 0.13;
         double totalW = (double)text.length() * w + (double)(text.length() - 1) * t * 1.3;
         double x = cx - totalW / 2.0 + (dir != 0 ? 0.022 : 0.0);

         for (int i = 0; i < text.length(); i++) {
            sevenSeg(pose, quads, geo, x, cy - h / 2.0, w, h, t, text.charAt(i) - '0', 0.0048);
            x += w + t * 1.3;
         }
      }
   }

   private static void icon(PoseStack pose, VertexConsumer quads, InCarPanel.Geometry geo, InCarPanel.Kind kind, double cx, double cy, int ink) {
      double dep = 0.009;
      double halfH = 0.023;
      switch (kind) {
         case OPEN:
            triHorizontal(pose, quads, geo, cx - 0.011, cy, -0.04, 0.023, -0.014, ink, 0.009);
            triHorizontal(pose, quads, geo, cx + 0.011, cy, 0.04, 0.023, 0.014, ink, 0.009);
            break;
         case CLOSE:
            triHorizontal(pose, quads, geo, cx - 0.022, cy, -0.008, 0.023, -0.04, ink, 0.009);
            triHorizontal(pose, quads, geo, cx + 0.022, cy, 0.008, 0.023, 0.04, ink, 0.009);
            break;
         case HOLD:
            triHorizontal(pose, quads, geo, cx - 0.011, cy + 0.007, -0.04, 0.019549999999999998, -0.014, ink, 0.009);
            triHorizontal(pose, quads, geo, cx + 0.011, cy + 0.007, 0.04, 0.019549999999999998, 0.014, ink, 0.009);
            quad(pose, quads, geo, cx - 0.026, cy - 0.023, 0.052, 0.005, ink, 255, 0.009);
            break;
         case ALARM:
            Matrix4f m = pose.last().pose();
            float x = sx(geo, 0.009);
            float a0 = (float)(geo.z0() + geo.u(cx + 0.015));
            float a1 = (float)(geo.z0() + geo.u(cx - 0.015));
            float b0 = (float)(geo.z0() + geo.u(cx + 0.024));
            float b1 = (float)(geo.z0() + geo.u(cx - 0.024));
            int r = ink >> 16 & 0xFF;
            int g = ink >> 8 & 0xFF;
            int b = ink & 0xFF;
            trapezoid(quads, m, x, b0, b1, (float)(cy - 0.014), a0, a1, (float)(cy + 0.017), r, g, b, 255);
            rectRaw(quads, m, x, b0 - 0.002F, b1 + 0.002F, (float)(cy - 0.02), (float)(cy - 0.014), r, g, b, 255);
            float c0 = (float)(geo.z0() + geo.u(cx + 0.005));
            float c1 = (float)(geo.z0() + geo.u(cx - 0.005));
            rectRaw(quads, m, x, Math.min(c0, c1), Math.max(c0, c1), (float)(cy + 0.017), (float)(cy + 0.024), r, g, b, 255);
      }
   }

   private static void drawText(
      PoseStack pose, MultiBufferSource buffers, InCarPanel.Geometry geo, double cx, double cy, String text, int color, double size, double maxWidth
   ) {
      pose.pushPose();
      pose.translate(geo.wallX() - geo.sign() * 0.0105, cy, geo.z0() + geo.u(cx));
      pose.mulPose(Axis.YP.rotationDegrees(-90.0F * (float)geo.sign()));
      Font font = Minecraft.getInstance().font;
      float scale = (float)(size / 9.0);
      double rawWidth = (double)((float)font.width(text) * scale);
      if (maxWidth > 0.0 && rawWidth > maxWidth) {
         scale *= (float)(maxWidth / rawWidth);
      }

      pose.scale(scale, -scale, scale);
      font.drawInBatch(
         Component.literal(text),
         (float)(-font.width(text)) / 2.0F,
         -4.0F,
         color,
         false,
         pose.last().pose(),
         buffers,
         DisplayMode.NORMAL,
         0,
         15728880
      );
      pose.popPose();
   }

   private static float sx(InCarPanel.Geometry geo, double depth) {
      return (float)(geo.wallX() - geo.sign() * depth);
   }

   private static void quad(PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double uMin, double vMin, double w, double h, int rgb, int alpha) {
      quad(pose, consumer, geo, uMin, vMin, w, h, rgb, alpha, 0.0);
   }

   private static void quad(
      PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double uMin, double vMin, double w, double h, int rgb, int alpha, double depth
   ) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      double ua = geo.u(uMin);
      double ub = geo.u(uMin + w);
      rectRaw(
         consumer,
         pose.last().pose(),
         sx(geo, depth),
         (float)(geo.z0() + Math.min(ua, ub)),
         (float)(geo.z0() + Math.max(ua, ub)),
         (float)vMin,
         (float)(vMin + h),
         r,
         g,
         b,
         alpha
      );
   }

   private static void rectRaw(VertexConsumer consumer, Matrix4f m, float x, float u0, float u1, float v0, float v1, int r, int g, int b, int alpha) {
      consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, u1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, u1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
   }

   private static void frame(
      PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double uMin, double vMin, double w, double h, double t, int rgb, double depth
   ) {
      quad(pose, consumer, geo, uMin, vMin, w, t, rgb, 255, depth);
      quad(pose, consumer, geo, uMin, vMin + h - t, w, t, rgb, 255, depth);
      quad(pose, consumer, geo, uMin, vMin + t, t, h - 2.0 * t, rgb, 255, depth);
      quad(pose, consumer, geo, uMin + w - t, vMin + t, t, h - 2.0 * t, rgb, 255, depth);
   }

   private static void octagon(
      PoseStack pose,
      VertexConsumer consumer,
      InCarPanel.Geometry geo,
      double cx,
      double cy,
      double side,
      double cut,
      double inset,
      int rgb,
      int alpha,
      double depth
   ) {
      double half = (side - inset) / 2.0;
      double c = Math.min(cut, half * 0.92);
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      Matrix4f m = pose.last().pose();
      float x = sx(geo, depth);
      float zc = (float)(geo.z0() + geo.u(cx));
      float yc = (float)cy;
      float lo = (float)((double)zc - half);
      float hi = (float)((double)zc + half);
      float vLo = (float)((double)yc - half);
      float vHi = (float)((double)yc + half);
      float cuff = (float)c;
      rectRaw(consumer, m, x, lo, hi, vLo + cuff, vHi - cuff, r, g, b, alpha);
      trapezoid(consumer, m, x, lo, hi, vHi - cuff, lo + cuff, hi - cuff, vHi, r, g, b, alpha);
      trapezoid(consumer, m, x, lo + cuff, hi - cuff, vLo, lo, hi, vLo + cuff, r, g, b, alpha);
   }

   private static void trapezoid(
      VertexConsumer consumer, Matrix4f m, float x, float u0, float u1, float v0, float t0, float t1, float v1, int r, int g, int b, int alpha
   ) {
      consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, t1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, t0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, t0).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v1, t1).color(r, g, b, alpha).endVertex();
      consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
   }

   private static void triHorizontal(
      PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double cx, double cy, double tip, double halfH, double back, int rgb, double depth
   ) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      Matrix4f m = pose.last().pose();
      float x = sx(geo, depth);
      float zTip = (float)(geo.z0() + geo.u(cx + tip));
      float zBack = (float)(geo.z0() + geo.u(cx + back));
      float yTop = (float)(cy + halfH);
      float yBot = (float)(cy - halfH);
      float yMid = (float)cy;
      consumer.vertex(m, x, yMid, zTip).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yTop, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBot, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yMid, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yMid, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yTop, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBot, zBack).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yMid, zTip).color(r, g, b, 255).endVertex();
   }

   private static void arrowVertical(
      PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double cx, double cy, int dir, double size, int rgb, double depth
   ) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      Matrix4f m = pose.last().pose();
      float x = sx(geo, depth);
      float zc = (float)(geo.z0() + geo.u(cx));
      float yTip = (float)(cy + (double)dir * size);
      float yBase = (float)(cy - (double)dir * size);
      float zl = (float)(geo.z0() + geo.u(cx - size * 0.85));
      float zr = (float)(geo.z0() + geo.u(cx + size * 0.85));
      consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBase, zr).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBase, zr).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
      consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
   }

   private static void sevenSeg(
      PoseStack pose, VertexConsumer consumer, InCarPanel.Geometry geo, double x0, double y0, double w, double h, double t, int digit, double depth
   ) {
      boolean[][] map = new boolean[][]{
         {true, true, true, true, true, true, false},
         {false, true, true, false, false, false, false},
         {true, true, false, true, true, false, true},
         {true, true, true, true, false, false, true},
         {false, true, true, false, false, true, true},
         {true, false, true, true, false, true, true},
         {true, false, true, true, true, true, true},
         {true, true, true, false, false, false, false},
         {true, true, true, true, true, true, true},
         {true, true, true, true, false, true, true}
      };
      if (digit >= 0 && digit <= 9) {
         boolean[] s = map[digit];
         int r = 255;
         int g = 58;
         int bb = 30;
         Matrix4f m = pose.last().pose();
         float z0f = (float)(geo.z0() + geo.u(x0));
         float z1f = (float)(geo.z0() + geo.u(x0 + w));
         float y0f = (float)y0;
         float y1f = (float)(y0 + h);
         float tf = (float)t;
         float x = sx(geo, depth);
         if (s[0]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y1f - tf, y1f, 255, 58, 30, 255);
         }

         if (s[3]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y0f, y0f + tf, 255, 58, 30, 255);
         }

         if (s[6]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y0f + (float)h / 2.0F - tf / 2.0F, y0f + (float)h / 2.0F + tf / 2.0F, 255, 58, 30, 255);
         }

         if (s[5]) {
            rectRaw(consumer, m, x, z0f, z0f + tf, y0f + (float)h / 2.0F, y1f - tf, 255, 58, 30, 255);
         }

         if (s[1]) {
            rectRaw(consumer, m, x, z1f - tf, z1f, y0f + (float)h / 2.0F, y1f - tf, 255, 58, 30, 255);
         }

         if (s[4]) {
            rectRaw(consumer, m, x, z0f, z0f + tf, y0f + tf, y0f + (float)h / 2.0F, 255, 58, 30, 255);
         }

         if (s[2]) {
            rectRaw(consumer, m, x, z1f - tf, z1f, y0f + tf, y0f + (float)h / 2.0F, 255, 58, 30, 255);
         }
      }
   }

   public static InCarPanel.Hit raycast(LocalPlayer player) {
      InCarPanel.Car car = smooth(findCar(player), Minecraft.getInstance().getFrameTime(), Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
      if (car == null) {
         return null;
      } else {
         Vec3 eye = player.getEyePosition();
         Vec3 look = player.getViewVector(1.0F);
         InCarPanel.Hit best = null;
         double bestDist = 1.7976931348623157E308;

         for (InCarPanel.Geometry geo : geometries(car)) {
            if (!(geo.height() <= 0.0)) {
               float totalYawDeg = car.yawDeg() + (float)geo.spin();
               double[] eyeLocal = toLocal(eye.x, eye.z, car.cx(), car.cz(), totalYawDeg);
               double yaw = Math.toRadians((double)totalYawDeg);
               double dlx = Math.cos(yaw) * look.x - Math.sin(yaw) * look.z;
               double dlz = Math.sin(yaw) * look.x + Math.cos(yaw) * look.z;
               if (!(Math.abs(dlx) < 1.0E-4)) {
                  double dist = (geo.wallX() - eyeLocal[0]) / dlx;
                  if (!(dist < 0.0) && !(dist > 4.5) && !(dist >= bestDist)) {
                     double hitV = eye.y + look.y * dist - car.cy() - geo.baseY();
                     double rawU = eyeLocal[1] + dlz * dist - geo.z0();
                     double hitU = geo.flip() ? geo.plateWidth() - rawU : rawU;
                     if (!(hitU < 0.0) && !(hitU > geo.plateWidth()) && !(hitV < 0.0) && !(hitV > geo.height())) {
                        for (InCarPanel.Btn btn : geo.buttons()) {
                           if (hitU >= btn.u0() && hitU <= btn.u1() && hitV >= btn.v0() && hitV <= btn.v1()) {
                              best = new InCarPanel.Hit(
                                 btn.kind(),
                                 btn.floorIndex(),
                                 btn.kind() == InCarPanel.Kind.FLOOR ? floorOf(geo.cfg(), btn.floorIndex()) : -1,
                                 btn.kind() == InCarPanel.Kind.FLOOR ? labelOf(car, geo.cfg(), btn.floorIndex()) : ""
                              );
                              bestDist = dist;
                              break;
                           }
                        }
                     }
                  }
               }
            }
         }

         return best;
      }
   }

   public static void press(LocalPlayer player, InCarPanel.Car car, InCarPanel.Hit hit) {
      boolean demo = car.lift() == null;
      switch (hit.kind()) {
         case OPEN:
            submitDoor(player, car, DoorQueue.Op.OPEN, demo);
            break;
         case CLOSE:
            submitDoor(player, car, DoorQueue.Op.CLOSE, demo);
            break;
         case HOLD:
            submitDoor(player, car, DoorQueue.Op.HOLD, demo);
            break;
         case ALARM:
            player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_BELL.get(), 1.0F, 1.0F);
            msg(player, "\u8b66\u94c3\uff01");
            break;
         case FLOOR:
            int floor = hit.floor();
            String label = hit.label();
            if (floor < 0 || floor >= car.labels().size()) {
               msg(
                  player,
                  "\u8fd9\u4e2a\u952e\u6ca1\u5bf9\u5230\u7535\u68af\u7684\u697c\u5c42\uff08\u7535\u68af\u53ea\u6709 " + car.labels().size() + " \u5c42\uff09"
               );
               return;
            }

            if (demo) {
               msg(player, "已按下 " + label + " 层（演示）");
               return;
            }

            Lift lift = car.lift();
            long liftId = lift.getId();
            long now = System.currentTimeMillis();
            long[] last = LAST_FLOOR_CLICK.get(liftId);
            if (isFloorLit(car, floor)) {
               if (last != null && (int)last[0] == floor && now - last[1] <= 400L) {
                  boolean ok;
                  if (MixinBridge.isActive()) {
                     ModNetwork.sendToServer(ModNetwork.KIND_CANCEL_FLOOR, liftId, floor);
                     ok = true;
                  } else if (YteBridge.isAvailable()) {
                     ok = YteBridge.cancelFloor(liftId, floor);
                  } else {
                     ok = DoorControl.cancelFloor(liftId, floor);
                  }
                  LAST_FLOOR_CLICK.remove(liftId);
                  if (ok) {
                     msg(player, "已取消 " + label + " 层");
                  } else {
                     msgGray(player, "取消失败：" + label + " 层");
                  }

                  return;
               }

               LAST_FLOOR_CLICK.put(liftId, new long[]{floor, now});
               msgGray(player, label + " 层已按下，连点两次可取消");
            } else {
               LAST_FLOOR_CLICK.put(liftId, new long[]{floor, now});
               if (!ZScreenBridge.pressFloor(liftId, floor)) {
                  LiftSelectionPort.press(lift, floor);
               }
               msg(player, "已按下 " + label + " 层");
            }
      }
   }

   // 门控完全交给 YTE：客户端预测 + PacketLiftDoorControl，和 Z 键选层界面里的三个门按钮同一套
   private static void submitDoor(LocalPlayer player, InCarPanel.Car car, DoorQueue.Op op, boolean demo) {
      if (demo) {
         msg(player, switch (op) {
            case OPEN -> "开门（演示）";
            case CLOSE -> "关门（演示）";
            case HOLD -> "长开门（演示）";
         });
         return;
      }

      Lift lift = car.lift();
      if (lift == null) {
         msgGray(player, "找不到这台电梯");
         return;
      }

      YteBridge.Cmd cmd = switch (op) {
         case OPEN -> YteBridge.Cmd.OPEN;
         case CLOSE -> YteBridge.Cmd.CLOSE;
         case HOLD -> YteBridge.Cmd.HOLD;
      };
      int cmdIndex = switch (op) {
         case OPEN -> 0;
         case CLOSE -> 1;
         case HOLD -> 2;
      };
      if (ZScreenBridge.door(lift.getId(), cmdIndex)) {
         YteBridge.mark(lift.getId(), cmd, op == DoorQueue.Op.HOLD ? 6000L : 1500L);
         msg(player, switch (op) {
            case OPEN -> "开门";
            case CLOSE -> "关门";
            case HOLD -> "长开门：一直保持，按关门结束";
         });
         return;
      }

      if (YteBridge.isAvailable() && YteBridge.send(lift, lift.getId(), cmd)) {
         msg(player, switch (cmd) {
            case OPEN -> "开门";
            case CLOSE -> "关门";
            case HOLD -> "长开门：一直保持，按关门结束";
         });
         return;
      }

      // 没有 YTE 时的兜底：仍然走自家门控
      if (MixinBridge.isActive()) {
         int kind = switch (op) {
            case OPEN -> DoorKeeper.OPEN;
            case CLOSE -> DoorKeeper.CLOSE;
            case HOLD -> DoorKeeper.HOLD_OPEN;
         };
         ModNetwork.sendToServer(kind, lift.getId(), 0);
         DoorKeeper.markLight(lift.getId(), kind);
         if (kind != DoorKeeper.CLOSE) {
            DoorKeeper.beginClientPrediction(lift.getId(), lift.getDoorValue());
         }

         msg(player, switch (op) {
            case OPEN -> "开门";
            case CLOSE -> "关门";
            case HOLD -> "长开门：一直保持，按关门结束";
         });
         return;
      }

      DoorQueue.submit(doorsFor(lift, car.currentIndex()), op, System.currentTimeMillis());
      msg(player, switch (op) {
         case OPEN -> "开门";
         case CLOSE -> "关门";
         case HOLD -> "长开门";
      });
   }

   private static DoorQueue.Op opOf(InCarPanel.Kind kind) {
      return switch (kind) {
         case OPEN -> DoorQueue.Op.OPEN;
         case CLOSE -> DoorQueue.Op.CLOSE;
         case HOLD -> DoorQueue.Op.HOLD;
         default -> null;
      };
   }

   private static DoorQueue.Doors doorsFor(final Lift lift, final int floorIndex) {
      return new DoorQueue.Doors() {
         @Override
         public float doorValue() {
            long cd = DoorControl.readServerCoolDown(lift.getId());
            return cd == -9223372036854775808L ? lift.getDoorValue() : DoorControl.doorValueFromCd(cd);
         }

         @Override
         public boolean hasCoolDown() {
            return lift.hasCoolDown();
         }

         @Override
         public boolean push(long millis) {
            return DoorControl.push(lift.getId(), millis);
         }

         @Override
         public void requestStop() {
            MtrBridge.pressFloor(lift, floorIndex);
         }

         @Override
         public long liftId() {
            return lift.getId();
         }
      };
   }

   private static void msg(LocalPlayer player, String text) {
      player.displayClientMessage(
         Component.literal("[\u7535\u68af] ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.GREEN)), true
      );
   }

   private static void msgGray(LocalPlayer player, String text) {
      player.displayClientMessage(
         Component.literal("[\u7535\u68af] ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.GRAY)), true
      );
   }

   public static record Btn(InCarPanel.Kind kind, int floorIndex, double u0, double u1, double v0, double v1) {
   }

   public static record Car(
      Lift lift, double cx, double cy, double cz, float yawDeg, double width, double depth, double height, List<String> labels, int currentIndex
   ) {
   }

   public static record Geometry(
      double sign,
      double wallX,
      double z0,
      double height,
      double plateWidth,
      List<InCarPanel.Btn> buttons,
      double[] display,
      double baseY,
      double spin,
      PanelPrefs.Panel cfg
   ) {
      public boolean flip() {
         return this.cfg != null && (this.cfg.mount == 1 || this.cfg.mount == 3);
      }

      public double u(double local) {
         return this.flip() ? this.plateWidth - local : local;
      }
   }

   public static record Hit(InCarPanel.Kind kind, int slot, int floor, String label) {
   }

   private static final class FloorQueue {
      final Lift lift;
      final List<Integer> floors = new ArrayList<>();
      long at = System.currentTimeMillis();

      FloorQueue(Lift lift) {
         this.lift = lift;
      }
   }

   private static final class Hold {
      final Lift lift;
      long nextPush;

      Hold(Lift lift) {
         this.lift = lift;
      }
   }

   public static enum Kind {
      FLOOR,
      OPEN,
      CLOSE,
      HOLD,
      ALARM;

      private Kind() {
      }
   }
}
