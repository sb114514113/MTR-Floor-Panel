package com.pixel.mtrpanel.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.mtr.core.data.Lift;
import org.mtr.core.data.LiftDirection;
import org.mtr.core.operation.PressLift;
import org.mtr.mod.Init;
import org.mtr.mod.InitClient;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.packet.PacketPressLiftButton;

import java.util.ArrayList;
import java.util.List;

/**
 * 唯一直接接触 MTR 类的桥接层：找最近的一台升降机、读它的楼层表、按楼层发 PressLift 包。
 */
public final class MtrBridge {
    private static final double MAX_DISTANCE = 32.0;

    private MtrBridge() {
    }

    public record LiftFloors(List<String> labels, int currentIndex) {
    }

    /** 面板上要显示的楼层（自下往上）+ 轿厢当前所在的那一层序号。没有电梯就返回 null。 */
    public static LiftFloors resolve(BlockPos panelPos) {
        final Lift lift = findNearestLift(panelPos);
        if (lift == null) {
            return null;
        }
        final List<String> labels = new ArrayList<>();
        lift.iterateFloors(floor -> {
            final String number = floor.getNumber();
            labels.add(number == null || number.isEmpty() ? String.valueOf(labels.size() + 1) : number);
        });
        int currentIndex = -1;
        try {
            currentIndex = lift.getFloorIndex(lift.getCurrentFloor().getPosition());
        } catch (Throwable ignored) {
        }
        return new LiftFloors(labels, currentIndex);
    }

    /** 返回按下后的楼层号；null = 附近没有电梯；空串 = 电梯没有这一层。 */
    public static String tryPressFloor(Player player, BlockPos panelPos, int index) {
        final Lift lift = findNearestLift(panelPos);
        if (lift == null) {
            return null;
        }
        final List<org.mtr.mapping.holder.BlockPos> floors = new ArrayList<>();
        final List<String> numbers = new ArrayList<>();
        lift.iterateFloors(floor -> {
            floors.add(Init.positionToBlockPos(floor.getPosition()));
            numbers.add(floor.getNumber());
        });
        if (index < 0 || index >= floors.size()) {
            return "";
        }
        final PressLift pressLift = new PressLift();
        pressLift.add(Init.blockPosToPosition(floors.get(index)), LiftDirection.NONE);
        InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
        final String number = numbers.get(index);
        return number == null || number.isEmpty() ? String.valueOf(index + 1) : number;
    }

    /** 直接对某台升降机按某一层（轿厢内面板用）。 */
    public static void pressFloor(Lift lift, int index) {
        final List<org.mtr.mapping.holder.BlockPos> floors = new ArrayList<>();
        lift.iterateFloors(floor -> floors.add(Init.positionToBlockPos(floor.getPosition())));
        if (index < 0 || index >= floors.size()) {
            return;
        }
        final PressLift pressLift = new PressLift();
        pressLift.add(Init.blockPosToPosition(floors.get(index)), LiftDirection.NONE);
        InitClient.REGISTRY_CLIENT.sendPacketToServer(new PacketPressLiftButton(pressLift));
    }

    /** 离玩家最近的电梯（诊断命令用）。 */
    public static Lift nearestLift(Player player) {
        return findNearestLift(BlockPos.containing(player.getX(), player.getY(), player.getZ()));
    }

    private static Lift findNearestLift(BlockPos panelPos) {
        final MinecraftClientData data = MinecraftClientData.getInstance();
        if (data == null) {
            return null;
        }
        Lift bestLift = null;
        double bestDistance = Double.MAX_VALUE;
        for (Lift lift : data.lifts) {
            final List<org.mtr.mapping.holder.BlockPos> floors = new ArrayList<>();
            lift.iterateFloors(floor -> floors.add(Init.positionToBlockPos(floor.getPosition())));
            if (floors.isEmpty()) {
                continue;
            }
            double nearest = Double.MAX_VALUE;
            for (org.mtr.mapping.holder.BlockPos floorPos : floors) {
                final double dx = floorPos.getX() - panelPos.getX();
                final double dy = floorPos.getY() - panelPos.getY();
                final double dz = floorPos.getZ() - panelPos.getZ();
                nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
            }
            if (nearest < bestDistance) {
                bestDistance = nearest;
                bestLift = lift;
            }
        }
        return bestLift != null && bestDistance <= MAX_DISTANCE * MAX_DISTANCE ? bestLift : null;
    }
}
