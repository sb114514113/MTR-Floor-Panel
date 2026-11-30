package com.pixel.mtrpanel.client;

/**
 * 直接控制电梯门的开/关。
 *
 * MTR 4.0.5 的电梯门值不是独立状态，而是由 Lift 里的 stoppingCoolDown 倒计时算出来的
 * （getDoorValue() 按 5700→0 的时间轴分四段：5700~4100 开门、4100~2100 全开、2100~500 关门、500~0 关死）。
 * 这个字段是核心库里的普通字段、并且会被同步给客户端，所以只要在集成服务端把倒计时改掉，
 * 门的动作立刻就是真的。核心库（org.mtr.core）里没有 MC 混淆名，用反射改字段跨版本也稳。
 */
public final class DoorControl {

    /** 门关死（倒计时落在这个值以下即视为门已关）。 */
    public static final long CLOSED = 500L;
    /** 从关死开始开门。 */
    public static final long OPEN_START = 5700L;
    /** 完全打开。 */
    public static final long OPEN_FULL = 4100L;
    /** 保持开门（全开区间里偏中间，反复重置即可一直开着）。 */
    public static final long OPEN_HOLD = 3900L;
    /** 开门/关门动画时长（毫秒），对应 getDoorValue 里的 1600。 */
    public static final float MOVE_TIME = 1600.0F;

    private static volatile long lastLog = 0L;
    private static final java.util.concurrent.atomic.AtomicBoolean warned = new java.util.concurrent.atomic.AtomicBoolean();

    private DoorControl() {
    }

    /** 把门值反推到倒计时上：让门从当前位置继续朝"开门"方向走，且不跳帧。 */
    public static long reopenTarget(float doorValue) {
        return (long) (OPEN_START - doorValue * MOVE_TIME);
    }

    /** 让门从当前位置继续朝"关门"方向走（门已经开着一半也不会跳回全开）。 */
    public static long closeTarget(float doorValue) {
        return (long) (CLOSED + doorValue * MOVE_TIME);
    }

    /** 开门：全开就续时、关死就从头开、半开就反着开回去。 */
    public static long openTarget(float doorValue) {
        if (doorValue >= 0.98F) {
            return OPEN_HOLD;
        }
        if (doorValue <= 0.02F) {
            return OPEN_START;
        }
        return reopenTarget(doorValue);
    }

    /**
     * 让电梯的门按 millis 这个倒计时走。
     * 单人游戏直接改到集成服务端；多人服务器走自定义网络包交给服务端。
     */
    public static boolean push(long liftId, long millis) {
        if (applyOnThisJvm(liftId, millis)) {
            return true;
        }
        try {
            com.pixel.mtrpanel.ModNetwork.sendToServer(liftId, millis);
            return true;
        } catch (Throwable throwable) {
            if (warned.compareAndSet(false, true)) {
                com.pixel.mtrpanel.MtrPanelMod.LOGGER.warn("[mtr_floor_panel] door control failed (lift " + liftId + ")", throwable);
            }
            return false;
        }
    }

    /**
     * 直接把"本地这份电梯对象"的倒计时改掉。
     * 客户端渲染门开合读的就是客户端这份 Lift，所以这里一改，门在屏幕上立刻跟着走，
     * 不用等服务端下一个同步包——即使服务端那边没改成功，也不至于看起来门没反应。
     */
    public static boolean pinLocal(Object lift, long millis) {
        if (lift == null) {
            return false;
        }
        return setLong(lift, "stoppingCoolDown", millis);
    }

    /**
     * 诊断用：把服务端定位链路每一步的结果打到日志里（有节流，不会刷屏）。
     */
    public static void logOnce(String message) {
        if (System.currentTimeMillis() - lastLog < 5000L) {
            return;
        }
        lastLog = System.currentTimeMillis();
        com.pixel.mtrpanel.MtrPanelMod.LOGGER.info("[mtr_floor_panel] " + message);
    }

    /** 诊断用：读出服务端那份电梯的倒计时（找不到返回 Long.MIN_VALUE）。 */
    public static long readServerCoolDown(long liftId) {
        final Object lift = findServerLift(liftId);
        return lift == null ? Long.MIN_VALUE : readCoolDown(lift);
    }

    /** 诊断用：读出某份电梯对象的倒计时。 */
    public static long readCoolDown(Object lift) {
        if (lift == null) {
            return Long.MIN_VALUE;
        }
        try {
            final java.lang.reflect.Field field = findField(lift.getClass(), "stoppingCoolDown");
            return field == null ? Long.MIN_VALUE : field.getLong(lift);
        } catch (Throwable throwable) {
            return Long.MIN_VALUE;
        }
    }

    /** 在本 JVM 的服务端里找电梯对象（找不到 = null）。 */
    public static Object findServerLift(long liftId) {
        try {
            final Class<?> initClass = Class.forName("org.mtr.mod.Init");
            final java.lang.reflect.Field mainField = initClass.getDeclaredField("main");
            mainField.setAccessible(true);
            final Object main = mainField.get(null);
            if (main == null) {
                return null;
            }
            final java.lang.reflect.Field simulatorsField = main.getClass().getDeclaredField("simulators");
            simulatorsField.setAccessible(true);
            final Object simulators = simulatorsField.get(main);
            if (!(simulators instanceof Iterable<?> list)) {
                return null;
            }
            for (Object simulator : list) {
                final Object liftIdMap = simulator.getClass().getField("liftIdMap").get(simulator);
                if (liftIdMap == null) {
                    continue;
                }
                final Object lift = liftIdMap.getClass().getMethod("get", long.class).invoke(liftIdMap, liftId);
                if (lift != null) {
                    return lift;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * 在本 JVM 里找到服务端那份电梯并改倒计时（单人游戏的集成服务端、或者专用服务端都适用）。
     */
    public static boolean applyOnThisJvm(long liftId, long millis) {
        try {
            final Class<?> initClass = Class.forName("org.mtr.mod.Init");
            final java.lang.reflect.Field mainField = initClass.getDeclaredField("main");
            mainField.setAccessible(true);
            final Object main = mainField.get(null);
            if (main == null) {
                logOnce("door: org.mtr.mod.Init.main 是 null（可能还没进世界）");
                return false;
            }
            final java.lang.reflect.Field simulatorsField = main.getClass().getDeclaredField("simulators");
            simulatorsField.setAccessible(true);
            final Object simulators = simulatorsField.get(main);
            if (!(simulators instanceof Iterable<?> list)) {
                logOnce("door: Simulator 列表读不到 (" + (simulators == null ? "null" : simulators.getClass().getName()) + ")");
                return false;
            }
            boolean found = false;
            for (Object simulator : list) {
                final Object liftIdMap = simulator.getClass().getField("liftIdMap").get(simulator);
                if (liftIdMap == null) {
                    continue;
                }
                final Object lift = liftIdMap.getClass().getMethod("get", long.class).invoke(liftIdMap, liftId);
                if (lift == null) {
                    continue;
                }
                simulator.getClass().getMethod("run", Runnable.class)
                        .invoke(simulator, (Runnable) () -> apply(lift, millis));
                found = true;
            }
            if (!found) {
                logOnce("door: 在 " + java.util.stream.StreamSupport.stream(list.spliterator(), false).count()
                        + " 个模拟器里没找到电梯 " + liftId);
            }
            return found;
        } catch (Throwable throwable) {
            logOnce("door: 反射链路断了 " + throwable);
            return false;
        }
    }

    private static void apply(Object lift, long millis) {
        if (setLong(lift, "stoppingCoolDown", millis)) {
            setBoolean(lift, "needsUpdate", true);
        } else {
            logOnce("door: stoppingCoolDown 字段写不进去 (" + lift.getClass().getName() + ")");
        }
    }

    private static boolean setLong(Object target, String name, long value) {
        try {
            final java.lang.reflect.Field field = findField(target.getClass(), name);
            if (field == null) {
                return false;
            }
            field.setLong(target, value);
            return true;
        } catch (Throwable throwable) {
            return false;
        }
    }

    private static void setBoolean(Object target, String name, boolean value) {
        try {
            final java.lang.reflect.Field field = findField(target.getClass(), name);
            if (field != null) {
                field.setBoolean(target, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static java.lang.reflect.Field findField(Class<?> start, String name) {
        Class<?> current = start;
        while (current != null) {
            try {
                final java.lang.reflect.Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
