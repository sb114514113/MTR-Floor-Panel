package com.pixel.mtrpanel;

import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod("mtr_floor_panel")
public class MtrPanelMod {
   public static final String MODID = "mtr_floor_panel";
   public static final Logger LOGGER = LogUtils.getLogger();

   public MtrPanelMod() {
      IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
      ModBlocks.BLOCKS.register(bus);
      ModBlocks.BLOCK_ENTITIES.register(bus);
      ModBlocks.ITEMS.register(bus);
      ModBlocks.TABS.register(bus);
      ModNetwork.init();
   }
}
