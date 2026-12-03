package com.pixel.mtrpanel.item;

import com.pixel.mtrpanel.client.PanelPrefsClient;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public class PanelWrenchItem extends Item {
   public PanelWrenchItem() {
      super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
   }

   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (level.isClientSide) {
         PanelWrenchItem.PanelPrefsScreenOpener.open(player);
         return InteractionResultHolder.success(stack);
      } else {
         return InteractionResultHolder.pass(stack);
      }
   }

   public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(
         Component.literal(
            "\u7ad9\u5728\u8f7f\u53a2\u91cc\u53f3\u952e \u2192 \u8c03\u6574\u64cd\u4f5c\u76d8\uff08\u4e00\u53f0\u7535\u68af\u6700\u591a 4 \u5757\uff09"
         )
      );
      tooltip.add(Component.literal("Shift \u53f3\u952e \u2192 \u6062\u590d\u9ed8\u8ba4\uff0820cm / 100%\uff09"));
      super.appendHoverText(stack, level, tooltip, flag);
   }

   public static final class PanelPrefsScreenOpener {
      public PanelPrefsScreenOpener() {
      }

      public static void open(Player player) {
         PanelPrefsClient.open(player);
      }
   }
}
