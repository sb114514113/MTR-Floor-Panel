package com.pixel.mtrpanel.item;

import com.pixel.mtrpanel.client.PanelPrefs;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 面板调校器：站在轿厢里右键，弹出操作盘设置界面（大小 / 上下 / 前后 / 离墙 cm / 贴哪侧墙）。
 * 设置按电梯 id 保存，只影响当前客户端看到的面板。
 */
public class PanelWrenchItem extends Item {

    public PanelWrenchItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        final ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            PanelPrefsScreenOpener.open(player);
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("站在轿厢里右键 → 调整操作盘（一台电梯最多 4 块）"));
        tooltip.add(Component.literal("Shift 右键 → 恢复默认（20cm / 100%）"));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    /** 单独拆一个类，只有客户端才会被真正加载。 */
    public static final class PanelPrefsScreenOpener {
        public static void open(Player player) {
            com.pixel.mtrpanel.client.PanelPrefsClient.open(player);
        }
    }
}
