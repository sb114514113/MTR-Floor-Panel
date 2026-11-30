package com.pixel.mtrpanel.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 门键执行层（1.6.2 起"按了就做"，不排队）。
 *
 * 只做两件事：一次性动作（开门 / 关门）立刻下发倒计时；给按钮亮灯。
 * "长开门"的持续保持统一由 {@link InCarPanel#serviceHolds} 驱动——
 * 两处同时推同一台电梯的倒计时，会让门在快关上时来回抽。
 */
public final class DoorQueue {

    public interface Doors {
        /** 当前门位 0（关死）~1（全开）。 */
        float doorValue();

        /** 电梯现在有没有在停站倒计时（false = 在跑或待命且门已关）。 */
        boolean hasCoolDown();

        /** 下发倒计时，返回是否送到。 */
        boolean push(long millis);

        /** 让 MTR 在本层停一次（它自己会走开门动画）。 */
        void requestStop();

        /** 这个电梯的 id，用来让操作盘上的按钮亮灯。 */
        long liftId();
    }

    public enum Op { OPEN, CLOSE, HOLD }

    /** 一次性动作（开门/关门）亮灯最多亮多久，到点自动熄灭，防止灯一直亮着。 */
    private static final long ACTION_LIGHT_MS = 6_000L;

    private static final class Flag {
        final Doors doors;
        final Op op;
        final long deadline;

        Flag(Doors doors, Op op, long deadline) {
            this.doors = doors;
            this.op = op;
            this.deadline = deadline;
        }
    }

    /** 进行中的动作，只用来亮灯。 */
    private static final Map<String, Flag> FLAGS = new HashMap<>();

    private DoorQueue() {
    }

    /** 按一下门键：立刻执行，不排队。 */
    public static int submit(Doors doors, Op op, long now) {
        final long id = doors.liftId();
        switch (op) {
            case OPEN -> {
                // 门已经关死：走原版那条路，让 MTR 重新到站、自己开门
                if (!doors.hasCoolDown()) {
                    doors.requestStop();
                } else if (doors.doorValue() > 0.02F) {
                    // 门正在动：顺着开的方向续，不让它先弹回去
                    doors.push(DoorControl.openTarget(doors.doorValue()));
                }
                flag(doors, Op.OPEN, now);
            }
            case CLOSE -> {
                FLAGS.remove(key(id, Op.HOLD));
                if (doors.doorValue() > 0.02F) {
                    doors.push(DoorControl.closeTarget(doors.doorValue()));
                }
                flag(doors, Op.CLOSE, now);
            }
            case HOLD -> {
                // 长开门由 InCarPanel.serviceHolds 统一驱动，这里只管亮灯
                final String k = key(id, Op.HOLD);
                if (FLAGS.containsKey(k)) {
                    FLAGS.remove(k);
                } else {
                    FLAGS.put(k, new Flag(doors, Op.HOLD, Long.MAX_VALUE));
                }
            }
        }
        return 1;
    }

    public static void clear() {
        FLAGS.clear();
    }

    public static boolean isBusy() {
        return !FLAGS.isEmpty();
    }

    /** 这条电梯这个动作是不是还在进行（用来给按钮亮灯；做完自动变暗）。 */
    public static boolean isPending(long liftId, Op op) {
        return FLAGS.containsKey(key(liftId, op));
    }

    /** 每 tick 调一次（客户端 tick）：只负责熄灭做完的灯，门动作本身不在这里推。 */
    public static void tick(long now) {
        final Iterator<Map.Entry<String, Flag>> iterator = FLAGS.entrySet().iterator();
        while (iterator.hasNext()) {
            final Flag flag = iterator.next().getValue();
            final boolean done = switch (flag.op) {
                case OPEN -> flag.doors.doorValue() >= 0.98F;
                case CLOSE -> flag.doors.doorValue() <= 0.02F;
                case HOLD -> false;
            };
            if (done || now > flag.deadline) {
                iterator.remove();
            }
        }
    }

    private static void flag(Doors doors, Op op, long now) {
        FLAGS.put(key(doors.liftId(), op), new Flag(doors, op, now + ACTION_LIGHT_MS));
    }

    private static String key(long liftId, Op op) {
        return liftId + ":" + op;
    }
}
