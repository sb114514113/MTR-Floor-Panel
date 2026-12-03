package com.pixel.mtrpanel.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pixel.mtrpanel.ModNetwork;
import com.pixel.mtrpanel.block.MachineRoomBlock;
import com.pixel.mtrpanel.block.MachineRoomBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.mtr.core.data.Lift;

/** 机房控制柜的面板直接画在方块正面：楼层键 + 开关门 + 清空，右键点上去就生效，没有 GUI。
 *  楼层和门全部转进 MTR/YTE 自己的通道，清空走服务端一次性清指令表。 */
public final class MachinePanel {
   public static final int OPEN = 1;
   public static final int CLOSE = 2;
   public static final int HOLD = 3;
   public static final int CLEAR = 4;
   public static final int FLOOR = 5;
   public static final int PREV = 6;
   public static final int NEXT = 7;

   private static final int COLS = 4;
   private static final int ROWS = 5;
   private static final int PER_PAGE = 20;
   private static final double MARGIN = 0.024;
   private static final double GAP = 0.014;
   private static final double CELL = (1.0 - 2.0 * MARGIN - (COLS - 1) * GAP) / COLS;
   private static final double TOP_V = 0.846;
   private static final double TOP_H = 0.1;
   private static final double GRID_TOP = 0.812;
   private static final double ROW_H = 0.128;
   private static final int C_PLATE = 1513247;
   private static final int C_FRAME = 2895932;
   private static final int C_OFF = 15987702;
   private static final int C_ON = 16750912;
   private static final int C_INK = 2302755;
   private static final int C_LIT_INK = 1973790;
   private static final int C_DIM = 13160930;
   private static final int C_FACE = 16777215;

   private MachinePanel() {
   }

   private static long lastScan = 0L;
   private static final List<MachinePanel.Spot> SPOTS = new ArrayList<>();
   private static final java.util.Map<Long, Integer> PAGES = new java.util.HashMap<>();

   public static void render(PoseStack pose, Vec3 camera, float partialTick) {
      try {
         if (Minecraft.getInstance().level == null) {
            return;
         }

         long now = System.currentTimeMillis();
         if (now - lastScan > 500L) {
            lastScan = now;
            rescan(camera);
         }

         if (SPOTS.isEmpty()) {
            return;
         }

         MultiBufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
         var quads = buffers.getBuffer(RenderType.debugQuads());

         for (MachinePanel.Spot spot : SPOTS) {
            drawPlate(pose, quads, spot, camera);
         }

         if (buffers instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(RenderType.debugQuads());
         }

         for (MachinePanel.Spot spot : SPOTS) {
            drawTexts(pose, buffers, spot, camera);
         }
      } catch (Throwable var16) {
      }
   }

   private static void rescan(Vec3 camera) {
      SPOTS.clear();
      var level = Minecraft.getInstance().level;
      if (level != null) {
         int cx = (int)Math.floor(camera.x);
         int cy = (int)Math.floor(camera.y);
         int cz = (int)Math.floor(camera.z);
         int radius = 12;

         for (int x = cx - radius; x <= cx + radius; x++) {
            for (int y = Math.max(-64, cy - radius); y <= cy + radius; y++) {
               for (int z = cz - radius; z <= cz + radius; z++) {
                  BlockPos pos = new BlockPos(x, y, z);
                  if (level.getBlockState(pos).getBlock() instanceof MachineRoomBlock) {
                     BlockState state = level.getBlockState(pos);
                     SPOTS.add(new MachinePanel.Spot(pos, facingOf(state)));
                  }
               }
            }
         }
      }
   }

   private static double yawOf(Direction facing) {
      return switch (facing) {
         case SOUTH -> 0.0;
         case NORTH -> 180.0;
         case EAST -> 90.0;
         default -> -90.0;
      };
   }

   private static double[] originOf(BlockPos pos, Direction facing) {
      return switch (facing) {
         case SOUTH -> new double[]{pos.getX(), pos.getY(), pos.getZ() + 1};
         case NORTH -> new double[]{pos.getX() + 1, pos.getY(), pos.getZ()};
         case EAST -> new double[]{pos.getX() + 1, pos.getY(), pos.getZ() + 1};
         default -> new double[]{pos.getX(), pos.getY(), pos.getZ()};
      };
   }

   private static Direction facingOf(BlockState state) {
      return state.hasProperty(MachineRoomBlock.FACING) ? state.getValue(MachineRoomBlock.FACING) : Direction.NORTH;
   }

   private static Lift liftOf(BlockPos pos) {
      try {
         return MtrBridge.liftAt(pos);
      } catch (Throwable var2) {
         return null;
      }
   }

   private static List<String> labelsOf(Lift lift) {
      List<String> labels = new ArrayList<>();
      if (lift != null) {
         lift.iterateFloors(floor -> {
            String number = floor.getNumber();
            labels.add(number != null && !number.isEmpty() ? number : String.valueOf(labels.size() + 1));
         });
      }

      return labels;
   }

   private static List<MachinePanel.Btn> buttons(int page, int floors) {
      List<MachinePanel.Btn> list = new ArrayList<>();
      double[] topKinds = new double[]{OPEN, CLOSE, HOLD, CLEAR};

      for (int i = 0; i < 4; i++) {
         double u0 = MARGIN + (double)i * (CELL + GAP);
         list.add(new MachinePanel.Btn((int)topKinds[i], -1, u0, TOP_V, u0 + CELL, TOP_V + TOP_H, ""));
      }

      for (int i = 0; i < PER_PAGE; i++) {
         int index = page * PER_PAGE + i;
         if (index >= floors) {
            break;
         }

         int col = i % COLS;
         int row = i / COLS;
         double u0 = MARGIN + (double)col * (CELL + GAP);
         double v1 = GRID_TOP - (double)row * ROW_H;
         double v0 = v1 - ROW_H + 0.012;
         list.add(new MachinePanel.Btn(FLOOR, index, u0, v0, u0 + CELL, v1, ""));
      }

      list.add(new MachinePanel.Btn(PREV, -1, 0.024, 0.026, 0.13, 0.108, ""));
      list.add(new MachinePanel.Btn(NEXT, -1, 0.87, 0.026, 0.976, 0.108, ""));
      return list;
   }

   private static void drawPlate(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer quads, MachinePanel.Spot spot, Vec3 camera) {
      BlockPos pos = spot.pos;
      Direction facing = spot.facing;
      double[] origin = originOf(pos, facing);
      Lift lift = liftOf(pos);
      List<String> labels = labelsOf(lift);
      int floors = labels.size();
      if (floors <= 0) {
         floors = 0;
      }

      int pages = Math.max(1, (floors + PER_PAGE - 1) / PER_PAGE);
      int page = pageOf(pos, pages);
      pose.pushPose();
      pose.translate(origin[0] - camera.x, origin[1] - camera.y, origin[2] - camera.z);
      pose.mulPose(Axis.YP.rotationDegrees((float)yawOf(facing)));
      PoseStack.Pose last = pose.last();
      rect(quads, last, 0.004, 0.996, 0.004, 0.996, C_PLATE, 0.002);
      frame(quads, last, 0.004, 0.996, 0.004, 0.996, C_FRAME, 0.0035);

      for (MachinePanel.Btn btn : buttons(page, floors)) {
         boolean lit = btn.kind == FLOOR && lift != null && lift.getId() >= 0 ? isPressed(lift, btn.floor) : false;
         rect(quads, last, btn.u0, btn.u0 + (btn.u1 - btn.u0), btn.v0, btn.v1, C_OFF, 0.0042);
         rect(quads, last, btn.u0 + 0.007, btn.u1 - 0.007, btn.v0 + 0.007, btn.v1 - 0.007, lit ? C_ON : C_FACE, 0.0052);
      }

      pose.popPose();
   }

   private static boolean isPressed(Lift lift, int index) {
      try {
         return LiftSelectionPort.isPressed(lift, index);
      } catch (Throwable var3) {
         return false;
      }
   }

   private static void drawTexts(PoseStack pose, MultiBufferSource buffers, MachinePanel.Spot spot, Vec3 camera) {
      BlockPos pos = spot.pos;
      Direction facing = spot.facing;
      double[] origin = originOf(pos, facing);
      Lift lift = liftOf(pos);
      List<String> labels = labelsOf(lift);
      int floors = labels.size();
      int pages = Math.max(1, (floors + PER_PAGE - 1) / PER_PAGE);
      int page = pageOf(pos, pages);
      pose.pushPose();
      pose.translate(origin[0] - camera.x, origin[1] - camera.y, origin[2] - camera.z);
      pose.mulPose(Axis.YP.rotationDegrees((float)yawOf(facing)));
      for (MachinePanel.Btn btn : buttons(page, floors)) {
         if (btn.kind != FLOOR) {
            text(pose, buffers, (btn.u0 + btn.u1) / 2.0, (btn.v0 + btn.v1) / 2.0, labelOf(btn.kind), 0.04, C_INK);
         }
      }

      for (MachinePanel.Btn btn : buttons(page, floors)) {
         if (btn.kind == FLOOR) {
            boolean lit = lift != null && isPressed(lift, btn.floor);
            String label = btn.floor < labels.size() ? (String)labels.get(btn.floor) : String.valueOf(btn.floor + 1);
            text(pose, buffers, (btn.u0 + btn.u1) / 2.0, (btn.v0 + btn.v1) / 2.0, label, 0.052, lit ? C_LIT_INK : C_INK);
         }
      }

      text(pose, buffers, 0.077, 0.067, "◀", 0.05, C_INK);
      text(pose, buffers, 0.923, 0.067, "▶", 0.05, C_INK);
      String pageText = floors <= 0 ? "无电梯" : page + 1 + "/" + pages;
      text(pose, buffers, 0.5, 0.066, pageText, 0.04, C_DIM);
      pose.popPose();
   }

   private static String labelOf(int kind) {
      return switch (kind) {
         case OPEN -> "◀▶ 开";
         case CLOSE -> "▶| 关";
         case HOLD -> "常开";
         case CLEAR -> "清空";
         default -> "";
      };
   }

   private static void text(PoseStack pose, MultiBufferSource buffers, double u, double v, String s, double size, int color) {
      pose.pushPose();
      pose.translate((float)u, (float)v, 0.009);
      float scale = (float)(size / 9.0);
      pose.scale(scale, -scale, scale);
      Minecraft.getInstance()
         .font
         .drawInBatch(
            Component.literal(s),
            (float)(-Minecraft.getInstance().font.width(s)) / 2.0F,
            -4.0F,
            color,
            false,
            pose.last().pose(),
            buffers,
            net.minecraft.client.gui.Font.DisplayMode.NORMAL,
            15728880,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY
         );
      pose.popPose();
   }

   private static void rect(
      com.mojang.blaze3d.vertex.VertexConsumer consumer,
      PoseStack.Pose pose,
      double u0,
      double u1,
      double v0,
      double v1,
      int rgb,
      double depth
   ) {
      int r = rgb >> 16 & 0xFF;
      int g = rgb >> 8 & 0xFF;
      int b = rgb & 0xFF;
      var m = pose.pose();
      consumer.vertex(m, (float)u0, (float)v0, (float)depth).color(r, g, b, 255).endVertex();
      consumer.vertex(m, (float)u0, (float)v1, (float)depth).color(r, g, b, 255).endVertex();
      consumer.vertex(m, (float)u1, (float)v1, (float)depth).color(r, g, b, 255).endVertex();
      consumer.vertex(m, (float)u1, (float)v0, (float)depth).color(r, g, b, 255).endVertex();
   }

   private static void frame(
      com.mojang.blaze3d.vertex.VertexConsumer consumer, PoseStack.Pose pose, double u0, double u1, double v0, double v1, int rgb, double depth
   ) {
      double t = 0.007;
      rect(consumer, pose, u0, u1, v1 - t, v1, rgb, depth);
      rect(consumer, pose, u0, u1, v0, v0 + t, rgb, depth);
      rect(consumer, pose, u0, u0 + t, v0 + t, v1 - t, rgb, depth);
      rect(consumer, pose, u1 - t, u1, v0 + t, v1 - t, rgb, depth);
   }

   public static void press(BlockPos pos, BlockState state, double hx, double hy, double hz) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         double u;
         double v = hy - pos.getY();
         switch (facingOf(state)) {
            case SOUTH:
               u = hx - pos.getX();
               break;
            case NORTH:
               u = pos.getX() + 1 - hx;
               break;
            case EAST:
               u = pos.getZ() + 1 - hz;
               break;
            default:
               u = hz - pos.getZ();
         }

         if (!(u < 0.0) && !(u > 1.0) && !(v < 0.0) && !(v > 1.0)) {
            Lift lift = liftOf(pos);
            int floors = lift == null ? 0 : Math.max(0, labelsOf(lift).size());
            int pages = Math.max(1, (floors + PER_PAGE - 1) / PER_PAGE);
            int page = pageOf(pos, pages);
            for (MachinePanel.Btn btn : buttons(page, floors)) {
               if (u >= btn.u0 && u <= btn.u1 && v >= btn.v0 && v <= btn.v1) {
                  click(pos, pages, lift, btn);
                  return;
               }
            }
         }
      }
   }

   private static int pageOf(BlockPos pos, int pages) {
      Integer page = PAGES.get(pos.asLong());
      return page == null ? 0 : Math.max(0, Math.min(page, pages - 1));
   }

   private static void click(BlockPos pos, int pages, Lift lift, MachinePanel.Btn btn) {
      long liftId = lift == null ? -1L : lift.getId();
      switch (btn.kind) {
         case OPEN:
            if (lift != null) {
               ZScreenBridge.door(liftId, 0);
            }
            break;
         case CLOSE:
            if (lift != null) {
               ZScreenBridge.door(liftId, 1);
            }
            break;
         case HOLD:
            if (lift != null) {
               ZScreenBridge.door(liftId, 2);
            }
            break;
         case CLEAR:
            if (lift != null) {
               ModNetwork.sendToServer(ModNetwork.KIND_CANCEL_ALL, liftId, 0);
            }
            break;
         case FLOOR:
            if (lift != null && btn.floor >= 0) {
               if (!ZScreenBridge.pressFloor(liftId, btn.floor)) {
                  MtrBridge.pressFloor(lift, btn.floor);
               }
            }
            break;
         case PREV:
            PAGES.put(pos.asLong(), Math.max(0, pageOf(pos, pages) - 1));
            break;
         case NEXT:
            PAGES.put(pos.asLong(), Math.min(pages - 1, pageOf(pos, pages) + 1));
      }
   }

   private static final class Spot {
      final BlockPos pos;
      final Direction facing;

      Spot(BlockPos pos, Direction facing) {
         this.pos = pos;
         this.facing = facing;
      }
   }

   private static final class Btn {
      final int kind;
      final int floor;
      final double u0;
      final double v0;
      final double u1;
      final double v1;
      final String label;

      Btn(int kind, int floor, double u0, double v0, double u1, double v1, String label) {
         this.kind = kind;
         this.floor = floor;
         this.u0 = u0;
         this.v0 = v0;
         this.u1 = u1;
         this.v1 = v1;
         this.label = label;
      }
   }
}
