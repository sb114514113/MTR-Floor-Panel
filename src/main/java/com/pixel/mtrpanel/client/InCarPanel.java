package com.pixel.mtrpanel.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pixel.mtrpanel.MtrPanelMod;
import com.pixel.mtrpanel.PanelLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.mtr.core.data.Lift;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.item.ItemLiftRefresher;
import org.mtr.mapping.holder.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 轿厢操作盘（COP）：不用放方块，站进 MTR 轿厢就在侧墙上立起来，跟着轿厢走。
 * 盘面照真电梯做：顶部黑底红色数码管层显（带运行方向箭头），中间一列楼层按钮（按过才亮，
 * 到站灭），底下四个辅助键：开门、关门、长开门、警铃。
 */
public final class InCarPanel {
    private static final boolean DEBUG_CAR = Boolean.getBoolean("mtrpanel.debugCar");

    // ---- 尺寸（单位：格）
    private static final double PLATE_W = 0.30;
    /** 盘体离侧墙的距离：太小会跟墙面贴合到 Z 冲突、被墙吃掉看不见，这里往轿厢里让出 5 cm。 */
    private static final double WALL_GAP = 0.20;
    private static final double BASE_Y = 0.78;
    private static final double BOTTOM_MARGIN = 0.05;
    private static final double BTN_D = 0.108;
    private static final double BTN_PITCH = 0.132;
    /** 多列时列与列之间的距离（比单列的 BTN_PITCH 稍宽，两列不至于挤在一起）。 */
    private static final double COL_PITCH = 0.15;
    private static final double AUX_GAP = 0.017;
    private static final double DISPLAY_H = 0.15;
    private static final double DISPLAY_W = 0.235;

    // ---- 颜色
    private static final int PLATE = 0xC2C7CE;
    private static final int PLATE_EDGE = 0x7A8087;
    private static final int PLATE_LINE = 0xB4BAC1;
    private static final int BTN_RING = 0x949AA1;
    private static final int BTN_FACE = 0x2E3238;
    private static final int BTN_FACE_LIT = 0xFFAA2B;
    private static final int BTN_TEXT = 0xF2F5F9;
    private static final int BTN_TEXT_LIT = 0x3A2300;
    private static final int DISP_BG = 0x08080A;
    private static final int DISP_EDGE = 0x35383D;
    private static final int DISP_DIGIT = 0xFF3A1E;

    /** 按钮种类。 */
    public enum Kind { FLOOR, OPEN, CLOSE, HOLD, ALARM }

    private InCarPanel() {
    }

    public record Car(Lift lift, double cx, double cy, double cz, float yawDeg,
                      double width, double depth, double height, List<String> labels, int currentIndex) {
    }

    public record Btn(Kind kind, int floorIndex, double u0, double u1, double v0, double v1) {
    }

    public record Geometry(double sign, double wallX, double z0, double height,
                           double plateWidth, List<Btn> buttons, double[] display, double baseY,
                           double spin, PanelPrefs.Panel cfg) {
        /** 左墙是从背面看整块盘，所有横向坐标（数字、箭头、图标）都要沿盘宽翻一下才不镜像。 */
        public boolean flip() {
            return cfg != null && cfg.mount == 1;
        }

        public double u(double local) {
            return flip() ? plateWidth - local : local;
        }
    }

    /** 一次点击的结果：dir 表示运行方向（1 上 / -1 下 / 0 未知）。 */
    /** slot = 盘上第几个键（从下往上，0 起）；floor = 实际电梯楼层；label = 键面文字。 */
    public record Hit(Kind kind, int slot, int floor, String label) {
    }

    // ---- 选层灯：直接读 MTR 自己的"这一层有没有挂指令"（跟原版 Z 界面高亮同一份数据）

    // ---- 长开门保持（自己兜底的那一层：YTE 的保持开关没开时也能一直开着）
    private static final Map<Long, Hold> HOLDS = new HashMap<>();
    private static final long HOLD_PUSH_INTERVAL = 100L;
    private static final long HOLD_PUSH_INTERVAL_SLOW = 250L;

    private static final class Hold {
        final Lift lift;
        long nextPush;

        Hold(Lift lift) {
            this.lift = lift;
        }
    }

    // ---- 方向箭头
    private static final Map<String, double[]> MOTION = new HashMap<>();

    // ---------------------------------------------------------------- 找轿厢

    public static Car findCar(LocalPlayer player) {
        if (DEBUG_CAR) {
            return fakeCar(player);
        }
        if (!net.minecraftforge.fml.ModList.get().isLoaded("mtr")) {
            return null;
        }
        try {
            final MinecraftClientData data = MinecraftClientData.getInstance();
            if (data == null) {
                return null;
            }
            for (MinecraftClientData.LiftWrapper wrapper : data.liftWrapperList.values()) {
                final Lift lift = wrapper.getLift();
                if (lift == null || lift.getWidth() < 1.0 || lift.getDepth() < 1.0) {
                    continue;
                }
                final List<String> labels = new ArrayList<>();
                lift.iterateFloors(floor -> {
                    final String number = floor.getNumber();
                    labels.add(number == null || number.isEmpty() ? String.valueOf(labels.size() + 1) : number);
                });
                if (labels.isEmpty()) {
                    continue;
                }
                final org.mtr.core.tool.Vector carPos = lift.getPosition(
                        (a, b) -> ItemLiftRefresher.findPath(new World(player.level()), a, b));
                final double cx = carPos.x + lift.getOffsetX();
                final double cy = carPos.y + lift.getOffsetY();
                final double cz = carPos.z + lift.getOffsetZ();
                final float yawDeg = (float) Math.toDegrees((-Math.PI / 2) - lift.getAngle().angleRadians);
                if (!inside(player, cx, cy, cz, yawDeg, lift.getWidth(), lift.getDepth(), lift.getHeight())) {
                    continue;
                }
                int currentIndex = -1;
                try {
                    currentIndex = lift.getFloorIndex(lift.getCurrentFloor().getPosition());
                } catch (Throwable ignored) {
                }
                return new Car(lift, cx, cy, cz, yawDeg, lift.getWidth(), lift.getDepth(), lift.getHeight(), labels, currentIndex);
            }
        } catch (Throwable throwable) {
            MtrPanelMod.LOGGER.debug("[mtr_floor_panel] in-car resolve failed: {}", throwable.toString());
        }
        return null;
    }

    private static boolean inside(LocalPlayer player, double cx, double cy, double cz, float yawDeg,
                                  double width, double depth, double height) {
        final double[] local = toLocal(player.getX(), player.getZ(), cx, cz, yawDeg);
        return Math.abs(local[0]) <= width / 2.0 + 0.5
                && Math.abs(local[1]) <= depth / 2.0 + 0.5
                && player.getY() >= cy - 3.0 && player.getY() <= cy + height + 2.0;
    }

    private static Car fakeCar(LocalPlayer player) {
        final double t = System.currentTimeMillis() / 1000.0;
        final double bob = Double.parseDouble(System.getProperty("mtrpanel.bob", "0.10"));
        final int floors = Integer.parseInt(System.getProperty("mtrpanel.floors", "8"));
        final List<String> labels = new ArrayList<>();
        for (int i = 1; i <= floors; i++) {
            labels.add(String.valueOf(i));
        }
        return new Car(null, 112, 37 + Math.sin(t * 1.4) * bob, 110, 0.0F, 2.6, 2.6, 2.9,
                labels, Math.min(floors - 1, 4));
    }

    // ---------------------------------------------------------------- 坐标换算

    public static double[] toLocal(double wx, double wz, double cx, double cz, float yawDeg) {
        final double yaw = Math.toRadians(yawDeg);
        final double dx = wx - cx;
        final double dz = wz - cz;
        return new double[]{Math.cos(yaw) * dx - Math.sin(yaw) * dz,
                Math.sin(yaw) * dx + Math.cos(yaw) * dz};
    }

    public static double[] toWorld(double lx, double lz, double cx, double cz, float yawDeg) {
        final double yaw = Math.toRadians(yawDeg);
        return new double[]{cx + Math.cos(yaw) * lx + Math.sin(yaw) * lz,
                cz - Math.sin(yaw) * lx + Math.cos(yaw) * lz};
    }

    // ---------------------------------------------------------------- 布局

    /** 这台电梯上所有面板（可以挂多块，每块各调各的）。 */
    public static List<Geometry> geometries(Car car) {
        final List<PanelPrefs.Panel> panels = PanelPrefs.get(key(car));
        final List<Geometry> result = new ArrayList<>();
        for (PanelPrefs.Panel panel : panels) {
            result.add(geometry(car, panel));
        }
        return result;
    }

    private static Geometry geometry(Car car, PanelPrefs.Panel cfg) {
        final int total = countOf(car, cfg);
        final int columns = PanelLayout.columns(total);
        final int rows = PanelLayout.rowsPerColumn(total, columns);
        if (rows <= 0) {
            return new Geometry(1, 0, 0, 0, 0, List.of(), new double[]{0, 0, 0, 0}, BASE_Y, 0, cfg);
        }
        final double s = cfg.scale;
        final double gap = cfg.gapCm / 100.0;
        // 贴墙位置：右墙 / 左墙 / 正面（正面就是把整个盘坐标系转 90°，盘面沿轿厢宽度展开）
        final boolean front = cfg.mount == 2;
        final double sign = cfg.mount == 1 ? -1.0 : 1.0;
        final double spin = front ? 90.0 : 0.0;
        final double planeW = front ? car.depth() : car.width();
        final double planeD = front ? car.width() : car.depth();
        final double wallX = sign * (planeW / 2.0 - gap);
        // 一层楼一列时就是原来那块窄盘；超过 8 层就往横向展成多列（列数不封顶，全部楼层都画出来、不滚动）
        double columnPitch = (columns <= 1 ? BTN_PITCH : COL_PITCH) * s;
        double btnWidth = BTN_D * s;
        double plateW = columns <= 1 ? PLATE_W * s : columns * columnPitch + 0.16 * s;
        // 列太多、盘比轿厢还深时，把网格按比例缩一缩，保证整块盘都在轿厢里
        final double maxPlateW = Math.max(0.30, planeD - 0.06);
        if (plateW > maxPlateW) {
            final double f = Math.max(0.45, (maxPlateW - 0.10) / (columns * columnPitch));
            columnPitch *= f;
            btnWidth *= f;
            plateW = columns * columnPitch + 0.10;
        }
        final double depthHalf = planeD / 2.0;
        double z0 = depthHalf - 0.95 * s - cfg.offZ;
        z0 = Math.max(z0, -depthHalf + 0.03);
        if (z0 + plateW > depthHalf - 0.03) {
            z0 = depthHalf - 0.03 - plateW;
        }

        final double baseY = Math.max(0.0, BASE_Y + cfg.offY);
        final double auxTop = BOTTOM_MARGIN * s;
        final double auxBottom = auxTop + BTN_D * s;
        final double auxSecondTop = auxBottom + AUX_GAP * s;
        final double auxSecondBottom = auxSecondTop + BTN_D * s;
        final double colV0 = auxSecondBottom + AUX_GAP * s + 0.012 * s;
        final double dispV0 = colV0 + rows * BTN_PITCH * s + 0.04 * s;
        final double plateH = dispV0 + DISPLAY_H * s + 0.035 * s;

        final double maxH = Math.max(0.8, car.height() - baseY - 0.10);
        final double k = plateH > maxH ? maxH / plateH : 1.0;

        final double d = BTN_D * s;
        final List<Btn> buttons = new ArrayList<>();
        final double c = plateW / 2.0;
        final double off = d / 2.0 + 0.008 * s;
        buttons.add(new Btn(Kind.OPEN, -1, c - off - d / 2, c - off + d / 2,
                auxTop * k, auxBottom * k));
        buttons.add(new Btn(Kind.CLOSE, -1, c + off - d / 2, c + off + d / 2,
                auxTop * k, auxBottom * k));
        buttons.add(new Btn(Kind.HOLD, -1, c - off - d / 2, c - off + d / 2,
                auxSecondTop * k, auxSecondBottom * k));
        buttons.add(new Btn(Kind.ALARM, -1, c + off - d / 2, c + off + d / 2,
                auxSecondTop * k, auxSecondBottom * k));

        final double gridW = columns * columnPitch;
        final double gx0 = (plateW - gridW) / 2.0 + (columnPitch - btnWidth) / 2.0;
        for (int floorIndex = 0; floorIndex < total; floorIndex++) {
            final int col = PanelLayout.floorToColumn(floorIndex, rows);
            final int fromBottom = PanelLayout.floorToRowFromBottom(floorIndex, rows);
            final double u0 = gx0 + col * columnPitch;
            final double u1 = u0 + btnWidth;
            final double v0 = (colV0 + fromBottom * BTN_PITCH * s) * k;
            final double v1 = v0 + d * k;
            buttons.add(new Btn(Kind.FLOOR, floorIndex, u0, u1, v0, v1));
        }
        final double dispW = Math.min(0.26 * s, plateW - 0.06 * s);
        final double[] display = new double[]{
                c - dispW / 2.0, c + dispW / 2.0, dispV0 * k, (dispV0 + DISPLAY_H * s) * k};
        return new Geometry(sign, wallX, z0, plateH * k, plateW, buttons, display, baseY, spin, cfg);
    }

    /** 这块盘上有几个楼层键（自定义过就用自定义那套）。 */
    public static int countOf(Car car, PanelPrefs.Panel cfg) {
        if (cfg != null && cfg.buttons != null) {
            return cfg.buttons.size();
        }
        return car.labels().size();
    }

    /** 盘上第 slot 个键实际去第几层。 */
    public static int floorOf(PanelPrefs.Panel cfg, int slot) {
        if (cfg != null && cfg.buttons != null && slot >= 0 && slot < cfg.buttons.size()) {
            return cfg.buttons.get(slot).floor;
        }
        return slot;
    }

    /** 盘上第 slot 个键上面印的字。 */
    public static String labelOf(Car car, PanelPrefs.Panel cfg, int slot) {
        if (cfg != null && cfg.buttons != null && slot >= 0 && slot < cfg.buttons.size()) {
            return cfg.buttons.get(slot).label;
        }
        return slot >= 0 && slot < car.labels().size() ? car.labels().get(slot) : "?";
    }

    // ---------------------------------------------------------------- 状态

    private static String key(Car car) {
        return car.lift() == null ? "debug" : String.valueOf(car.lift().getId());
    }

    /**
     * 这一层的灯亮不亮：直接问 MTR 的电梯"这一层还有没有排着的指令"，
     * 和原版 Z 界面把已选楼层标红用的是同一份数据——服务端一服务完就自动清掉，不用自己维护。
     */
    private static boolean isFloorLit(Car car, int floorIndex) {
        final Lift lift = car.lift();
        return lift != null && LiftSelectionPort.isPressed(lift, floorIndex);
    }

    /** 门键灯：装了 YTE 就跟它的状态走，没装就用自己队列的进行中标记。 */
    private static boolean doorLit(Car car, Kind kind) {
        final Lift lift = car.lift();
        if (lift == null) {
            return false;
        }
        if (YteBridge.isAvailable()) {
            return switch (kind) {
                case OPEN -> YteBridge.isLit(lift.getId(), YteBridge.Cmd.OPEN);
                case CLOSE -> YteBridge.isLit(lift.getId(), YteBridge.Cmd.CLOSE);
                case HOLD -> HOLDS.containsKey(lift.getId())
                        || YteBridge.isHoldActive(lift.getId())
                        || YteBridge.isLit(lift.getId(), YteBridge.Cmd.HOLD);
                default -> false;
            };
        }
        return DoorQueue.isPending(lift.getId(), opOf(kind));
    }

    /** 每 tick 推进门指令队列（开门 / 关门 / 长开门 一个接一个）。 */
    public static void tick() {
        final long now = System.currentTimeMillis();
        DoorQueue.tick(now);
        YteBridge.tick(now);
        serviceHolds(now);
    }

    /**
     * 长开门兜底：不管 YTE 那边"延时关门"开关开没开，只要玩家按了长开门，
     * 就每 250 ms 把服务端那份电梯的倒计时钉在全开区间，门位一直保持到按关门。
     */
    private static void serviceHolds(long now) {
        if (HOLDS.isEmpty()) {
            return;
        }
        final java.util.Iterator<Map.Entry<Long, Hold>> iterator = HOLDS.entrySet().iterator();
        while (iterator.hasNext()) {
            final Hold hold = iterator.next().getValue();
            final Lift lift = hold.lift;
            if (lift == null) {
                iterator.remove();
                continue;
            }
            // 一律以服务端那份倒计时为准：客户端那份可能刚被同步包拽回去，拿它算会来回跳
            final long serverCd = DoorControl.readServerCoolDown(lift.getId());
            final long cd = serverCd == Long.MIN_VALUE ? DoorControl.readCoolDown(lift) : serverCd;
            if (cd == Long.MIN_VALUE) {
                continue;
            }
            if (cd <= DoorControl.CLOSED) {
                // 门已经关死：从头开始开
                if (now >= hold.nextPush) {
                    DoorControl.push(lift.getId(), DoorControl.OPEN_START);
                    DoorControl.pinLocal(lift, DoorControl.OPEN_START);
                    hold.nextPush = now + HOLD_PUSH_INTERVAL;
                }
            } else if (cd > DoorControl.OPEN_FULL) {
                // 正在开：让它自己开完，别插一脚
            } else if (cd > DoorControl.CLOSED) {
                if (cd <= 2100L) {
                    // 正在关（500~2100 是关门段）：同一个门位换算回"开门段"的倒计时，平滑原路返回
                    if (now >= hold.nextPush) {
                        final long target = 6200L - cd;
                        DoorControl.push(lift.getId(), target);
                        DoorControl.pinLocal(lift, target);
                        hold.nextPush = now + HOLD_PUSH_INTERVAL;
                    }
                } else if (now >= hold.nextPush) {
                    // 已经全开（2100~4100）：每 250 ms 把倒计时钉回全开区间中段，门就一直开着
                    DoorControl.push(lift.getId(), DoorControl.OPEN_HOLD);
                    DoorControl.pinLocal(lift, DoorControl.OPEN_HOLD);
                    hold.nextPush = now + HOLD_PUSH_INTERVAL_SLOW;
                }
            }
        }
    }

    /** 运行方向：靠两帧之间的轿厢高度差判断，停下 1.2 秒后箭头消失。 */
    private static int direction(Car car) {
        final String k = key(car);
        final long now = System.currentTimeMillis();
        final double[] memo = MOTION.get(k);
        if (memo == null) {
            MOTION.put(k, new double[]{car.cy(), 0.0, 0.0});
            return 0;
        }
        final double dy = car.cy() - memo[0];
        memo[0] = car.cy();
        if (Math.abs(dy) > 0.0008) {
            memo[1] = Math.signum(dy);
            memo[2] = now;
        }
        return now - (long) memo[2] < 1200L ? (int) memo[1] : 0;
    }

    // ---- 轿厢位置跟随：面板必须钉在轿厢上，任何"慢慢追"都会变成相对滑动（看着就是抖）
    //      这里用连续指数收敛（跟帧率无关，不会出现"追到就停、下个 tick 再跳"），
    //      一旦偏差超过 SNAP 就直接瞬移归位，宁可跳一下也不要拖一段。
    private static final Map<String, double[]> SMOOTH = new HashMap<>();
    private static final Map<String, Long> SMOOTH_AT = new HashMap<>();
    private static final double SNAP = 0.12;
    private static final double TAU = 0.045;

    private static Car smooth(Car car, float partialTick) {
        if (car == null) {
            return null;
        }
        final String k = key(car);
        final double[] now = {car.cx(), car.cy(), car.cz()};
        final long at = System.nanoTime();
        final double[] last = SMOOTH.get(k);
        final Long prevAt = SMOOTH_AT.get(k);
        final double dt = prevAt == null ? 0.0 : Math.min(0.05, Math.max(0.0, (at - prevAt) / 1e9));
        SMOOTH_AT.put(k, at);

        if (last == null) {
            SMOOTH.put(k, now.clone());
            return car;
        }
        final double err = Math.max(Math.abs(last[0] - now[0]),
                Math.max(Math.abs(last[1] - now[1]), Math.abs(last[2] - now[2])));
        if (err > SNAP) {
            SMOOTH.put(k, now.clone());
            return car;
        }
        final float f = (float) (1.0 - Math.exp(-dt / TAU));
        for (int i = 0; i < 3; i++) {
            last[i] += (now[i] - last[i]) * f;
        }
        return new Car(car.lift(), last[0], last[1], last[2], car.yawDeg(),
                car.width(), car.depth(), car.height(), car.labels(), car.currentIndex());
    }

    // ---------------------------------------------------------------- 渲染

    public static void render(PoseStack pose, Vec3 camera, float partialTick) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        final Car car = smooth(findCar(player), partialTick);
        if (car == null) {
            return;
        }
        final List<Geometry> geos = geometries(car);
        if (geos.isEmpty()) {
            return;
        }
        ActionBar.hideLiftHint();
        final int dir = direction(car);
        final String shownText = displayText(car);

        final MultiBufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        final VertexConsumer quads = buffers.getBuffer(RenderType.debugQuads());

        for (Geometry geo : geos) {
            if (geo.height() <= 0) {
                continue;
            }
            pose.pushPose();
            pose.translate(car.cx() - camera.x, car.cy() - camera.y, car.cz() - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(car.yawDeg() + (float) geo.spin()));
            pose.translate(0, geo.baseY(), 0);

            quad(pose, quads, geo, 0, 0, geo.plateWidth(), geo.height(), PLATE, 255, 0.0);
            frame(pose, quads, geo, 0, 0, geo.plateWidth(), geo.height(), 0.008, PLATE_EDGE, 0.0022);

            final double[] d = geo.display();
            quad(pose, quads, geo, d[0], d[2], d[1] - d[0], d[3] - d[2], DISP_BG, 255, 0.0030);
            frame(pose, quads, geo, d[0], d[2], d[1] - d[0], d[3] - d[2], 0.008, DISP_EDGE, 0.0038);
            drawDisplay(pose, quads, geo, d, shownText, car, dir);

            for (Btn btn : geo.buttons()) {
                final boolean isLit = btn.kind() == Kind.FLOOR
                        ? isFloorLit(car, floorOf(geo.cfg(), btn.floorIndex()))
                        : doorLit(car, btn.kind());
                final double cx = (btn.u0() + btn.u1()) / 2.0;
                final double cy = (btn.v0() + btn.v1()) / 2.0;
                final double side = btn.u1() - btn.u0();
                octagon(pose, quads, geo, cx, cy, side, side * 0.28, 0.0, BTN_RING, 255, 0.0045);
                octagon(pose, quads, geo, cx, cy, side - 0.012, side * 0.26, 0.003,
                        isLit ? BTN_FACE_LIT : BTN_FACE, 255, 0.0062);
                final int ink = isLit ? BTN_TEXT_LIT : BTN_TEXT;
                if (btn.kind() != Kind.FLOOR) {
                    icon(pose, quads, geo, btn.kind(), cx, cy, ink);
                }
            }

            pose.popPose();
        }
        if (buffers instanceof MultiBufferSource.BufferSource bufferSource) {
            bufferSource.endBatch(RenderType.debugQuads());
        }

        // 第二遍：文字（逐块面板）
        for (Geometry geo : geos) {
            if (geo.height() <= 0) {
                continue;
            }
            pose.pushPose();
            pose.translate(car.cx() - camera.x, car.cy() - camera.y, car.cz() - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(car.yawDeg() + (float) geo.spin()));
            pose.translate(0, geo.baseY(), 0);
            for (Btn btn : geo.buttons()) {
                if (btn.kind() != Kind.FLOOR) {
                    continue;
                }
                final boolean isLit = isFloorLit(car, floorOf(geo.cfg(), btn.floorIndex()));
                final String label = labelOf(car, geo.cfg(), btn.floorIndex());
                final String ink = label == null || label.isEmpty()
                        ? String.valueOf(floorOf(geo.cfg(), btn.floorIndex()) + 1) : label;
                drawText(pose, buffers, geo, (btn.u0() + btn.u1()) / 2.0, (btn.v0() + btn.v1()) / 2.0,
                        ink, isLit ? BTN_TEXT_LIT : BTN_TEXT,
                        (btn.v1() - btn.v0()) * 0.46, (btn.u1() - btn.u0()) * 0.84);
            }
            final double[] d = geo.display();
            if (shownText != null) {
                drawText(pose, buffers, geo, (d[0] + d[1]) / 2.0, (d[2] + d[3]) / 2.0, shownText, DISP_DIGIT,
                        0.058, (d[1] - d[0]) * 0.86);
            }
            pose.popPose();
        }
    }

    private static String displayText(Car car) {
        final int index = car.currentIndex();
        final String text = index >= 0 && index < car.labels().size() ? car.labels().get(index) : "--";
        if (text.length() <= 3 && !text.isEmpty() && text.chars().allMatch(Character::isDigit)) {
            return null;
        }
        return text;
    }

    private static void drawDisplay(PoseStack pose, VertexConsumer quads, Geometry geo, double[] d,
                                    String shownText, Car car, int dir) {
        final double cx = (d[0] + d[1]) / 2.0;
        final double cy = (d[2] + d[3]) / 2.0;
        if (dir != 0) {
            final double s = (d[3] - d[2]) * 0.16;
            final double x = d[0] + 0.038;
            final double y = cy + (dir > 0 ? -0.004 : 0.004);
            arrowVertical(pose, quads, geo, x, y, dir, s, DISP_DIGIT, 0.0048);
        }
        if (shownText != null) {
            return;
        }
        final int index = car.currentIndex();
        final String text = index >= 0 && index < car.labels().size() ? car.labels().get(index) : "--";
        final double h = (d[3] - d[2]) * 0.56;
        final double w = h * 0.58;
        final double t = h * 0.13;
        final double totalW = text.length() * w + (text.length() - 1) * t * 1.3;
        double x = cx - totalW / 2.0 + (dir != 0 ? 0.022 : 0.0);
        for (int i = 0; i < text.length(); i++) {
            sevenSeg(pose, quads, geo, x, cy - h / 2.0, w, h, t, text.charAt(i) - '0', 0.0048);
            x += w + t * 1.3;
        }
    }

    /** 按钮上的图标。 */
    private static void icon(PoseStack pose, VertexConsumer quads, Geometry geo, Kind kind,
                             double cx, double cy, int ink) {
        final double dep = 0.0090;
        final double halfH = 0.023;
        switch (kind) {
            case OPEN -> {
                triHorizontal(pose, quads, geo, cx - 0.011, cy, -0.040, halfH, -0.014, ink, dep);
                triHorizontal(pose, quads, geo, cx + 0.011, cy, 0.040, halfH, 0.014, ink, dep);
            }
            case CLOSE -> {
                triHorizontal(pose, quads, geo, cx - 0.022, cy, -0.008, halfH, -0.040, ink, dep);
                triHorizontal(pose, quads, geo, cx + 0.022, cy, 0.008, halfH, 0.040, ink, dep);
            }
            case HOLD -> {
                triHorizontal(pose, quads, geo, cx - 0.011, cy + 0.007, -0.040, halfH * 0.85, -0.014, ink, dep);
                triHorizontal(pose, quads, geo, cx + 0.011, cy + 0.007, 0.040, halfH * 0.85, 0.014, ink, dep);
                quad(pose, quads, geo, cx - 0.026, cy - 0.023, 0.052, 0.005, ink, 255, dep);
            }
            case ALARM -> {
                // 铃：梯形铃身 + 底边 + 小锤
                final Matrix4f m = pose.last().pose();
                final float x = sx(geo, dep);
                final float a0 = (float) (geo.z0() + geo.u(cx + 0.015));
                final float a1 = (float) (geo.z0() + geo.u(cx - 0.015));
                final float b0 = (float) (geo.z0() + geo.u(cx + 0.024));
                final float b1 = (float) (geo.z0() + geo.u(cx - 0.024));
                final int r = (ink >> 16) & 0xFF, g = (ink >> 8) & 0xFF, b = ink & 0xFF;
                trapezoid(quads, m, x, b0, b1, (float) (cy - 0.014), a0, a1, (float) (cy + 0.017), r, g, b, 255);
                rectRaw(quads, m, x, b0 - 0.002f, b1 + 0.002f, (float) (cy - 0.020), (float) (cy - 0.014), r, g, b, 255);
                final float c0 = (float) (geo.z0() + geo.u(cx + 0.005));
                final float c1 = (float) (geo.z0() + geo.u(cx - 0.005));
                rectRaw(quads, m, x, Math.min(c0, c1), Math.max(c0, c1),
                        (float) (cy + 0.017), (float) (cy + 0.024), r, g, b, 255);
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- 文字

    private static void drawText(PoseStack pose, MultiBufferSource buffers, Geometry geo,
                                 double cx, double cy, String text, int color, double size, double maxWidth) {
        pose.pushPose();
        pose.translate(geo.wallX() - geo.sign() * 0.0105, cy, geo.z0() + geo.u(cx));
        // sign=+1（右墙/正面）→ -90°；sign=-1（左墙）→ +90°，这样盘上的字永远正对轿厢内部
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F * (float) geo.sign()));
        final Font font = Minecraft.getInstance().font;
        float scale = (float) (size / font.lineHeight);
        // 位数多了（比如 100 层）就按宽度缩一缩，别顶出按钮外面
        final double rawWidth = font.width(text) * scale;
        if (maxWidth > 0 && rawWidth > maxWidth) {
            scale *= (float) (maxWidth / rawWidth);
        }
        pose.scale(scale, -scale, scale);
        font.drawInBatch(Component.literal(text), -font.width(text) / 2.0F, -4.0F, color, false,
                pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        pose.popPose();
    }

    // ---------------------------------------------------------------- 图元

    private static float sx(Geometry geo, double depth) {
        return (float) (geo.wallX() - geo.sign() * depth);
    }

    private static void quad(PoseStack pose, VertexConsumer consumer, Geometry geo,
                             double uMin, double vMin, double w, double h, int rgb, int alpha) {
        quad(pose, consumer, geo, uMin, vMin, w, h, rgb, alpha, 0.0);
    }

    private static void quad(PoseStack pose, VertexConsumer consumer, Geometry geo,
                             double uMin, double vMin, double w, double h, int rgb, int alpha, double depth) {
        final int r = (rgb >> 16) & 0xFF;
        final int g = (rgb >> 8) & 0xFF;
        final int b = rgb & 0xFF;
        final double ua = geo.u(uMin);
        final double ub = geo.u(uMin + w);
        rectRaw(consumer, pose.last().pose(), sx(geo, depth),
                (float) (geo.z0() + Math.min(ua, ub)), (float) (geo.z0() + Math.max(ua, ub)),
                (float) vMin, (float) (vMin + h), r, g, b, alpha);
    }

    private static void rectRaw(VertexConsumer consumer, Matrix4f m, float x,
                                float u0, float u1, float v0, float v1, int r, int g, int b, int alpha) {
        consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, u1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, u1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
    }

    private static void frame(PoseStack pose, VertexConsumer consumer, Geometry geo,
                              double uMin, double vMin, double w, double h, double t, int rgb, double depth) {
        quad(pose, consumer, geo, uMin, vMin, w, t, rgb, 255, depth);
        quad(pose, consumer, geo, uMin, vMin + h - t, w, t, rgb, 255, depth);
        quad(pose, consumer, geo, uMin, vMin + t, t, h - 2 * t, rgb, 255, depth);
        quad(pose, consumer, geo, uMin + w - t, vMin + t, t, h - 2 * t, rgb, 255, depth);
    }

    private static void octagon(PoseStack pose, VertexConsumer consumer, Geometry geo,
                                double cx, double cy, double side, double cut, double inset,
                                int rgb, int alpha, double depth) {
        final double half = (side - inset) / 2.0;
        final double c = Math.min(cut, half * 0.92);
        final int r = (rgb >> 16) & 0xFF;
        final int g = (rgb >> 8) & 0xFF;
        final int b = rgb & 0xFF;
        final Matrix4f m = pose.last().pose();
        final float x = sx(geo, depth);
        final float zc = (float) (geo.z0() + geo.u(cx));
        final float yc = (float) cy;
        final float lo = (float) (zc - half);
        final float hi = (float) (zc + half);
        final float vLo = (float) (yc - half);
        final float vHi = (float) (yc + half);
        final float cuff = (float) c;
        rectRaw(consumer, m, x, lo, hi, vLo + cuff, vHi - cuff, r, g, b, alpha);
        trapezoid(consumer, m, x, lo, hi, vHi - cuff, lo + cuff, hi - cuff, vHi, r, g, b, alpha);
        trapezoid(consumer, m, x, lo + cuff, hi - cuff, vLo, lo, hi, vLo + cuff, r, g, b, alpha);
    }

    private static void trapezoid(VertexConsumer consumer, Matrix4f m, float x,
                                  float u0, float u1, float v0, float t0, float t1, float v1,
                                  int r, int g, int b, int alpha) {
        consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, t1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, t0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, t0).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v1, t1).color(r, g, b, alpha).endVertex();
        consumer.vertex(m, x, v0, u1).color(r, g, b, alpha).endVertex();
    }

    /** 横向三角（尖在 cx+tip，后缘在 cx+back，半高 halfH）。 */
    private static void triHorizontal(PoseStack pose, VertexConsumer consumer, Geometry geo,
                                      double cx, double cy, double tip, double halfH, double back,
                                      int rgb, double depth) {
        final int r = (rgb >> 16) & 0xFF;
        final int g = (rgb >> 8) & 0xFF;
        final int b = rgb & 0xFF;
        final Matrix4f m = pose.last().pose();
        final float x = sx(geo, depth);
        final float zTip = (float) (geo.z0() + geo.u(cx + tip));
        final float zBack = (float) (geo.z0() + geo.u(cx + back));
        final float yTop = (float) (cy + halfH);
        final float yBot = (float) (cy - halfH);
        final float yMid = (float) cy;
        consumer.vertex(m, x, yMid, zTip).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yTop, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBot, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yMid, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yMid, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yTop, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBot, zBack).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yMid, zTip).color(r, g, b, 255).endVertex();
    }

    /** 竖向三角（dir > 0 朝上）。 */
    private static void arrowVertical(PoseStack pose, VertexConsumer consumer, Geometry geo,
                                      double cx, double cy, int dir, double size, int rgb, double depth) {
        final int r = (rgb >> 16) & 0xFF;
        final int g = (rgb >> 8) & 0xFF;
        final int b = rgb & 0xFF;
        final Matrix4f m = pose.last().pose();
        final float x = sx(geo, depth);
        final float zc = (float) (geo.z0() + geo.u(cx));
        final float yTip = (float) (cy + dir * size);
        final float yBase = (float) (cy - dir * size);
        final float zl = (float) (geo.z0() + geo.u(cx - size * 0.85));
        final float zr = (float) (geo.z0() + geo.u(cx + size * 0.85));
        consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBase, zr).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBase, zr).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yTip, zc).color(r, g, b, 255).endVertex();
        consumer.vertex(m, x, yBase, zl).color(r, g, b, 255).endVertex();
    }

    private static void sevenSeg(PoseStack pose, VertexConsumer consumer, Geometry geo,
                                 double x0, double y0, double w, double h, double t, int digit, double depth) {
        final boolean[][] map = {
                {true, true, true, true, true, true, false},
                {false, true, true, false, false, false, false},
                {true, true, false, true, true, false, true},
                {true, true, true, true, false, false, true},
                {false, true, true, false, false, true, true},
                {true, false, true, true, false, true, true},
                {true, false, true, true, true, true, true},
                {true, true, true, false, false, false, false},
                {true, true, true, true, true, true, true},
                {true, true, true, true, false, true, true}};
        if (digit < 0 || digit > 9) {
            return;
        }
        final boolean[] s = map[digit];
        final int r = (DISP_DIGIT >> 16) & 0xFF;
        final int g = (DISP_DIGIT >> 8) & 0xFF;
        final int bb = DISP_DIGIT & 0xFF;
        final Matrix4f m = pose.last().pose();
        final float z0f = (float) (geo.z0() + geo.u(x0));
        final float z1f = (float) (geo.z0() + geo.u(x0 + w));
        final float y0f = (float) y0;
        final float y1f = (float) (y0 + h);
        final float tf = (float) t;
        final float x = sx(geo, depth);
        if (s[0]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y1f - tf, y1f, r, g, bb, 255);
        }
        if (s[3]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y0f, y0f + tf, r, g, bb, 255);
        }
        if (s[6]) {
            rectRaw(consumer, m, x, z0f + tf, z1f - tf, y0f + (float) h / 2 - tf / 2,
                    y0f + (float) h / 2 + tf / 2, r, g, bb, 255);
        }
        if (s[5]) {
            rectRaw(consumer, m, x, z0f, z0f + tf, y0f + (float) h / 2, y1f - tf, r, g, bb, 255);
        }
        if (s[1]) {
            rectRaw(consumer, m, x, z1f - tf, z1f, y0f + (float) h / 2, y1f - tf, r, g, bb, 255);
        }
        if (s[4]) {
            rectRaw(consumer, m, x, z0f, z0f + tf, y0f + tf, y0f + (float) h / 2, r, g, bb, 255);
        }
        if (s[2]) {
            rectRaw(consumer, m, x, z1f - tf, z1f, y0f + tf, y0f + (float) h / 2, r, g, bb, 255);
        }
    }

    // ---------------------------------------------------------------- 点击

    public static Hit raycast(LocalPlayer player) {
        final Car car = smooth(findCar(player), Minecraft.getInstance().getFrameTime());
        if (car == null) {
            return null;
        }
        final Vec3 eye = player.getEyePosition();
        final Vec3 look = player.getViewVector(1.0F);
        Hit best = null;
        double bestDist = Double.MAX_VALUE;
        for (Geometry geo : geometries(car)) {
            if (geo.height() <= 0) {
                continue;
            }
            final float totalYawDeg = car.yawDeg() + (float) geo.spin();
            final double[] eyeLocal = toLocal(eye.x, eye.z, car.cx(), car.cz(), totalYawDeg);
            final double yaw = Math.toRadians(totalYawDeg);
            final double dlx = Math.cos(yaw) * look.x - Math.sin(yaw) * look.z;
            final double dlz = Math.sin(yaw) * look.x + Math.cos(yaw) * look.z;
            if (Math.abs(dlx) < 1e-4) {
                continue;
            }
            final double dist = (geo.wallX() - eyeLocal[0]) / dlx;
            if (dist < 0.0 || dist > 4.5 || dist >= bestDist) {
                continue;
            }
            final double hitV = eye.y + look.y * dist - car.cy() - geo.baseY();
            final double rawU = (eyeLocal[1] + dlz * dist) - geo.z0();
            final double hitU = geo.flip() ? geo.plateWidth() - rawU : rawU;
            if (hitU < 0 || hitU > geo.plateWidth() || hitV < 0 || hitV > geo.height()) {
                continue;
            }
            for (Btn btn : geo.buttons()) {
                if (hitU >= btn.u0() && hitU <= btn.u1() && hitV >= btn.v0() && hitV <= btn.v1()) {
                    best = new Hit(btn.kind(), btn.floorIndex(),
                            btn.kind() == Kind.FLOOR ? floorOf(geo.cfg(), btn.floorIndex()) : -1,
                            btn.kind() == Kind.FLOOR ? labelOf(car, geo.cfg(), btn.floorIndex()) : "");
                    bestDist = dist;
                    break;
                }
            }
        }
        return best;
    }

    public static void press(LocalPlayer player, Car car, Hit hit) {
        final boolean demo = car.lift() == null;
        switch (hit.kind()) {
            case FLOOR -> {
                final int floor = hit.floor();
                final String label = hit.label();
                if (floor < 0 || floor >= car.labels().size()) {
                    msg(player, "这个键没对到电梯的楼层（电梯只有 " + car.labels().size() + " 层）");
                    return;
                }
                if (isFloorLit(car, floor)) {
                    msgGray(player, label + " 层已经排上了（原版：同层指令只登记一次）");
                } else {
                    if (!demo) {
                        LiftSelectionPort.press(car.lift(), floor);
                    }
                    msg(player, "已按下 " + label + " 层" + (demo ? "（演示）" : ""));
                }
            }
            case OPEN -> submitDoor(player, car, DoorQueue.Op.OPEN, demo);
            case CLOSE -> submitDoor(player, car, DoorQueue.Op.CLOSE, demo);
            case HOLD -> submitDoor(player, car, DoorQueue.Op.HOLD, demo);
            case ALARM -> {
                player.playSound(SoundEvents.NOTE_BLOCK_BELL.get(), 1.0F, 1.0F);
                msg(player, "警铃！");
            }
            default -> {
            }
        }
    }

    /**
     * 门指令统一入口：全部进队列，一个做完才做下一个。
     */
    private static void submitDoor(LocalPlayer player, Car car, DoorQueue.Op op, boolean demo) {
        if (demo) {
            msg(player, switch (op) {
                case OPEN -> "开门（演示）";
                case CLOSE -> "关门（演示）";
                case HOLD -> "长开门（演示）";
            });
            return;
        }
        if (car.currentIndex() < 0) {
            msg(player, "电梯不在停站层");
            return;
        }
        final Lift lift = car.lift();
        if (op == DoorQueue.Op.HOLD) {
            HOLDS.put(lift.getId(), new Hold(lift));
            // 撤掉正在关门的预测时间线，否则它会把门往回拽，造成"关到一半按长开门门在抽搐"
            YteBridge.abort(lift.getId());
        } else if (op == DoorQueue.Op.CLOSE || op == DoorQueue.Op.OPEN) {
            // 关门/开门都会先结束之前的保持
            HOLDS.remove(lift.getId());
            YteBridge.abort(lift.getId());
        }
        if (YteBridge.isAvailable()) {
            // 跟原版 Z 界面那三个门键做同一件事：发 PacketLiftDoorControl
            final YteBridge.Cmd cmd = switch (op) {
                case OPEN -> YteBridge.Cmd.OPEN;
                case CLOSE -> YteBridge.Cmd.CLOSE;
                case HOLD -> YteBridge.Cmd.HOLD;
            };
            if (YteBridge.send(lift, lift.getId(), cmd)) {
                msg(player, switch (cmd) {
                    case OPEN -> "开门（云竹门控）";
                    case CLOSE -> "关门（云竹门控）";
                    case HOLD -> "长开门（云竹门控）：一直保持，按关门结束";
                });
                return;
            }
        }
        DoorQueue.submit(doorsFor(lift, car.currentIndex()), op, System.currentTimeMillis());
        final String verb = switch (op) {
            case OPEN -> "开门";
            case CLOSE -> "关门";
            case HOLD -> DoorQueue.isPending(lift.getId(), DoorQueue.Op.HOLD)
                    ? "长开门：一直保持，按关门结束" : "长开门已放开";
        };
        msg(player, verb);
    }

    private static DoorQueue.Op opOf(Kind kind) {
        return switch (kind) {
            case OPEN -> DoorQueue.Op.OPEN;
            case CLOSE -> DoorQueue.Op.CLOSE;
            case HOLD -> DoorQueue.Op.HOLD;
            default -> null;
        };
    }

    private static DoorQueue.Doors doorsFor(Lift lift, int floorIndex) {
        return new DoorQueue.Doors() {
            @Override
            public float doorValue() {
                return lift.getDoorValue();
            }

            @Override
            public boolean hasCoolDown() {
                return lift.hasCoolDown();
            }

            @Override
            public boolean push(long millis) {
                // 先改本地这份（玩家眼前的门会立刻跟着走），再改服务端那份（决定车走不走）
                final boolean local = DoorControl.pinLocal(lift, millis);
                final boolean server = DoorControl.push(lift.getId(), millis);
                return local || server;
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
        player.displayClientMessage(Component.literal("[电梯] ").withStyle(net.minecraft.ChatFormatting.GOLD)
                .append(Component.literal(text).withStyle(net.minecraft.ChatFormatting.GREEN)), true);
    }

    private static void msgGray(LocalPlayer player, String text) {
        player.displayClientMessage(Component.literal("[电梯] ").withStyle(net.minecraft.ChatFormatting.GOLD)
                .append(Component.literal(text).withStyle(net.minecraft.ChatFormatting.GRAY)), true);
    }
}
