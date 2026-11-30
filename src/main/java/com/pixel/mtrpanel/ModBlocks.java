package com.pixel.mtrpanel;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.pixel.mtrpanel.item.PanelWrenchItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MtrPanelMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MtrPanelMod.MODID);

    /** 面板调校器：改操作盘大小 / 位置 / 离墙距离。 */
    public static final RegistryObject<Item> PANEL_WRENCH = ITEMS.register("panel_wrench", PanelWrenchItem::new);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mtr_floor_panel"))
            .icon(() -> new ItemStack(PANEL_WRENCH.get()))
            .displayItems((params, output) -> output.accept(PANEL_WRENCH.get()))
            .build());
}
