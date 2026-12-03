package com.pixel.mtrpanel.block;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.pixel.mtrpanel.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 机房控制柜方块实体：只挂位置和面板翻页，没有别的状态 */
public class MachineRoomBlockEntity extends BlockEntity {
   public static final Set<MachineRoomBlockEntity> LIVE = ConcurrentHashMap.newKeySet();
   public int page = 0;

   public MachineRoomBlockEntity(BlockPos pos, BlockState state) {
      super(ModBlocks.MACHINE_ROOM_ENTITY.get(), pos, state);
   }

   public void onLoad() {
      super.onLoad();
      LIVE.add(this);
   }

   public void setRemoved() {
      LIVE.remove(this);
      super.setRemoved();
   }
}
