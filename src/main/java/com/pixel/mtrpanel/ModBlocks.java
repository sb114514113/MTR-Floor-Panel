package com.pixel.mtrpanel;

import com.pixel.mtrpanel.block.MachineRoomBlock;
import com.pixel.mtrpanel.block.MachineRoomBlockEntity;
import com.pixel.mtrpanel.item.PanelWrenchItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
   public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "mtr_floor_panel");
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "mtr_floor_panel");
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "mtr_floor_panel");
   public static final RegistryObject<Block> MACHINE_ROOM = BLOCKS.register(
      "machine_room",
      () -> new MachineRoomBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.METAL).requiresCorrectToolForDrops())
   );
   public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "mtr_floor_panel");
   public static final RegistryObject<BlockEntityType<MachineRoomBlockEntity>> MACHINE_ROOM_ENTITY = BLOCK_ENTITIES.register(
      "machine_room",
      () -> BlockEntityType.Builder.of(MachineRoomBlockEntity::new, MACHINE_ROOM.get()).build(null)
   );
   public static final RegistryObject<Item> MACHINE_ROOM_ITEM = ITEMS.register(
      "machine_room", () -> new BlockItem(ModBlocks.MACHINE_ROOM.get(), new Item.Properties())
   );
   public static final RegistryObject<Item> PANEL_WRENCH = ITEMS.register("panel_wrench", PanelWrenchItem::new);
   public static final RegistryObject<CreativeModeTab> TAB = TABS.register(
      "main",
      () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mtr_floor_panel"))
            .icon(() -> new ItemStack((ItemLike)PANEL_WRENCH.get()))
            .displayItems((params, output) -> {
               output.accept((ItemLike)PANEL_WRENCH.get());
               output.accept((ItemLike)MACHINE_ROOM_ITEM.get());
            })
            .build()
   );

   public ModBlocks() {
   }
}
