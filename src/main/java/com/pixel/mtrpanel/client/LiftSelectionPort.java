package com.pixel.mtrpanel.client;

import org.mtr.core.data.Lift;
import org.mtr.core.data.LiftDirection;
import org.mtr.core.operation.PressLift;
import org.mtr.mod.Init;
import org.mtr.mod.InitClient;
import org.mtr.mod.packet.PacketPressLiftButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 原版「按 Z 弹出选层界面」那段代码的 1:1 移植。
 *
 * 原版 LiftSelectionScreen 里跟选层有关的东西只有两处，这里照抄：
 * 1) 列表构建：按 iterateFloors 的先后顺序把每层的位置记下来（index 大的在上面）；
 * 2) onPress：点第 index 项 = 取 floorLevels[size - index - 1] 的位置，
 *    组一个 PressLift，塞进 LiftDirection.NONE，用 PacketPressLiftButton 发给服务端，然后关界面。
 *
 * 本模组不发 GUI，所以第 2 步之后那句"关界面"省掉，其余完全一样。
 */
public final class LiftSelectionPort {

    private LiftSelectionPort() {
    }

    /** 原版 selectionList 里的 floorLevels：按 iterateFloors 顺序，自下往上。 */
    public static List<org.mtr.mapping.holder.BlockPos> floorLevels(Lift lift) {
        final List<org.mtr.mapping.holder.BlockPos> levels = new ArrayList<>();
        lift.iterateFloors(floor -> levels.add(Init.positionToBlockPos(floor.getPosition())));
        return levels;
    }

    /** 原版 onPress 的等价实现：按下第 index 层（0 = 最底层）。 */
    public static boolean press(Lift lift, int index) {
        final List<org.mtr.mapping.holder.BlockPos> levels = floorLevels(lift);
        if (index < 0 || index >= levels.size()) {
            return false;
        }
        final PressLift pressLift = new PressLift();
        pressLift.add(Init.blockPosToPosition(levels.get(index)), LiftDirection.NONE);
        InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
        return true;
    }

    /**
     * 原版 tick2 里决定"这一层是否标红"的判定：
     * lift.hasInstruction(lift.getFloorIndex(该层位置)).contains(LiftDirection.NONE)
     */
    public static boolean isPressed(Lift lift, int index) {
        try {
            final Set<LiftDirection> directions = lift.hasInstruction(index);
            return directions != null && directions.contains(LiftDirection.NONE);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
