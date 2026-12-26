package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A Turcrab's meat with seaweed in a piece of its own carapace: eaten even on a full stomach, it lets one swim fast and breathe under water for two minutes. */
public class StuffedCrabItem extends Item {
    public static final int SWIM_TICKS = 2400;
    public StuffedCrabItem(Properties properties) { super(properties); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) { tooltip.add(Component.translatable("item.ucdm.stuffed_turcrab.desc").withStyle(ChatFormatting.BLUE)); }
}
