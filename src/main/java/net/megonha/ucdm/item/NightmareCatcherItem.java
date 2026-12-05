package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Right-click the dream Kakareko with it to drag the boss out of the nightmare and into the real world. Consumed on use. */
public class NightmareCatcherItem extends Item {
    public NightmareCatcherItem(Properties properties) { super(properties); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.nightmare_catcher.tooltip").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
