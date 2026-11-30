package com.pixel.mtrpanel.client;

import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 云竹交通拓展（YTE）电梯门控直通桥。
 *
 * 玩家截图里"延时关门 / ◀▶ / ▶◀"那三个键是 YTE 给原版 Z 界面加上的，它按下时做三件事：
 *   1. 客户端先把本地这份电梯的倒计时按门位改掉（门立刻在眼前动起来）；
 *   2. beginClientOpenPrediction —— 之后服务端同步包带着旧倒计时回来时别把门弹回去；
 *   3. new PacketLiftDoorControl(liftId, Command.XXX) → sendPacketToServer。
 *
 * 只发第 3 步的话，如果服务端那边的条件不满足（YTE 的 OPEN 分支要求"速度 0 + 正好停在楼层"），
 * 命令就被静默丢掉、门一点反应都没有——这正是"关门可以、开门没反应"的原因。
 * 所以这里三步都照着做。
 */
public final class YteBridge {

    public enum Cmd {
        OPEN("OPEN"),
        CLOSE("CLOSE"),
        HOLD("HOLD_OPEN");

        final String yteName;

        Cmd(String yteName) {
            this.yteName = yteName;
        }
    }

    private static Boolean available;
    private static final Map<Long, Map<Cmd, Long>> LIT = new HashMap<>();
    private static final Map<Long, Prediction> PREDICTIONS = new HashMap<>();

    private YteBridge() {
    }

    public static boolean isAvailable() {
        if (available == null) {
            boolean result;
            try {
                result = ModList.get().isLoaded("yte")
                        && Class.forName("top.xfunny.mod.lift.LiftDoorControlState") != null
                        && Class.forName("top.xfunny.mod.packet.PacketLiftDoorControl") != null;
            } catch (Throwable ignored) {
                result = false;
            }
            available = result;
        }
        return available;
    }

    /** 跟 YTE 的 GUI 完全同一条路：先动本地，再发包。 */
    public static boolean send(Object lift, long liftId, Cmd cmd) {
        if (lift != null && (cmd == Cmd.OPEN || cmd == Cmd.HOLD)) {
            applyClientOpen(lift, liftId);
        }
        return sendPacket(liftId, cmd);
    }

    private static boolean sendPacket(long liftId, Cmd cmd) {
        try {
            final Class<?> commandClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState$Command");
            final Object command = Enum.valueOf(commandClass.asSubclass(Enum.class), cmd.yteName);
            final Class<?> packetClass = Class.forName("top.xfunny.mod.packet.PacketLiftDoorControl");
            final Object packet = packetClass.getConstructor(long.class, commandClass).newInstance(liftId, command);
            final Class<?> initClient = Class.forName("org.mtr.mod.InitClient");
            final Field registryField = initClient.getField("REGISTRY_CLIENT");
            final Object registry = registryField.get(null);
            for (Method method : registry.getClass().getMethods()) {
                if (method.getName().equals("sendPacketToServer")
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isInstance(packet)) {
                    method.invoke(registry, packet);
                    mark(liftId, cmd, 2_000L);
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 照抄 YTE 的 yte$applyClientOpenCommand：
     * 门已全开 → 钉 4100；半开且在关 → 5700 - 门位×1600；关死且没在倒计时 → 5700 重新开。
     */
    private static void applyClientOpen(Object lift, long liftId) {
        try {
            final float door = Math.max(0F, Math.min(readDoor(lift), 1F));
            final long coolDown = DoorControl.readCoolDown(lift);
            final long target;
            if (door >= 1F) {
                target = 4100L;
            } else if (door > 0F && coolDown <= 2100L) {
                target = 5700L - Math.round(door * 1600.0F);
            } else if (door <= 0F && coolDown <= 500L) {
                target = 5700L;
            } else {
                return;
            }
            DoorControl.pinLocal(lift, target);
            PREDICTIONS.put(liftId, new Prediction(System.currentTimeMillis(), door));
        } catch (Throwable ignored) {
        }
    }

    /**
     * 每客户端 tick 维护本地这份门位：服务端同步包可能带着旧倒计时把门拽回去，
     * 这里按"从按下那一刻起 1.6 秒开完"的时间线重新按回去，直到门真的全开。
     */
    public static void tick(long now) {
        if (!isAvailable() || PREDICTIONS.isEmpty()) {
            return;
        }
        final Iterator<Map.Entry<Long, Prediction>> iterator = PREDICTIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            final Map.Entry<Long, Prediction> entry = iterator.next();
            final long liftId = entry.getKey();
            final Prediction prediction = entry.getValue();
            final float wanted = Math.min(1F, prediction.startDoor + (float) (now - prediction.startAt) / 1600.0F);
            final Object lift = clientLift(liftId);
            if (lift == null) {
                iterator.remove();
                continue;
            }
            final float current = readDoor(lift);
            if (wanted >= 1F) {
                if (current >= 0.98F) {
                    DoorControl.pinLocal(lift, 4100L);
                    iterator.remove();
                } else {
                    DoorControl.pinLocal(lift, 4100L);
                }
                continue;
            }
            if (current < wanted - 0.01F) {
                DoorControl.pinLocal(lift, 5700L - Math.round(wanted * 1600.0F));
            }
            if (now - prediction.startAt > 4_000L) {
                iterator.remove();
            }
        }
    }

    private static Object clientLift(long liftId) {
        try {
            final Class<?> dataClass = Class.forName("org.mtr.mod.client.MinecraftClientData");
            final Method getLift = dataClass.getMethod("getLift", long.class);
            return getLift.invoke(null, liftId);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static float readDoor(Object lift) {
        try {
            return (Float) lift.getClass().getMethod("getDoorValue").invoke(lift);
        } catch (Throwable ignored) {
            return 0F;
        }
    }

    /** YTE 那边的"长开门保持中"状态（GUI 上那个键就是靠它亮灯的）。 */
    public static boolean isHoldActive(long liftId) {
        try {
            final Class<?> stateClass = Class.forName("top.xfunny.mod.lift.LiftDoorControlState");
            final Method method = stateClass.getMethod("isClientHoldActive", long.class);
            return (Boolean) method.invoke(null, liftId);
        } catch (Throwable ignored) {
            return isLit(liftId, Cmd.HOLD);
        }
    }

    /**
     * 停掉这台电梯的"开门预测时间线"。
     * 关门途中去按长开门（或反过来）时，两边的时间线会各拽一把，门就会抖/抽搐，必须先把旧的撤掉。
     */
    public static void abort(long liftId) {
        PREDICTIONS.remove(liftId);
    }

    public static void mark(long liftId, Cmd cmd, long millis) {
        LIT.computeIfAbsent(liftId, k -> new HashMap<>()).put(cmd, System.currentTimeMillis() + millis);
    }

    public static boolean isLit(long liftId, Cmd cmd) {
        final Map<Cmd, Long> map = LIT.get(liftId);
        if (map == null) {
            return false;
        }
        final Long until = map.get(cmd);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() > until) {
            map.remove(cmd);
            return false;
        }
        return true;
    }

    private static final class Prediction {
        final long startAt;
        final float startDoor;

        Prediction(long startAt, float startDoor) {
            this.startAt = startAt;
            this.startDoor = startDoor;
        }
    }
}
